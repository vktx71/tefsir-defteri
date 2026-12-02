package com.vktx71.tefsirdefteri.cekirdek

import kotlin.time.Duration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** İndirilecek tek öğe. [tefsirAdi] yalnız gösterim içindir. */
data class IndirmeOgesi(
    val kaynak: String,
    val tefsir: String,
    val ayet: AyetRef,
    val tefsirAdi: String? = null,
) {
    val anahtar: OnbellekAnahtari get() = OnbellekAnahtari(kaynak, tefsir, ayet)
}

/** Başarısızlık sebebi; arayüz kendi diliyle iletiye çevirir. */
sealed interface IndirmeSebebi {
    /** Kaynakta bu ayetin tefsiri yok. */
    data object KaynaktaYok : IndirmeSebebi
    data object BaglantiYok : IndirmeSebebi
    /** Ağ var ama sunucuya ulaşılamadı (ad çözülemedi, bağlantı kurulamadı). */
    data class SunucuyaUlasilamadi(val ayrinti: String) : IndirmeSebebi
    /** SSL/TLS ya da sertifika hatası. */
    data class GuvenliBaglantiHatasi(val ayrinti: String) : IndirmeSebebi
    /** Diğer bağlantı hataları; gerçek ileti [ayrinti]'dadır. */
    data class BaglantiHatasi(val ayrinti: String) : IndirmeSebebi
    data object ZamanAsimi : IndirmeSebebi
    data class SunucuHatasi(val durumKodu: Int) : IndirmeSebebi
    /** Sayfa indi ama tefsir metni ayıklanamadı. */
    data object IcerikAyiklanamadi : IndirmeSebebi
    data class Diger(val ayrinti: String) : IndirmeSebebi
}

/** Tek öğenin sonucu; masaüstündeki RESULT_DOWNLOADED, NOT_FOUND, ERROR. İptal özetteki iptalEdildi ile bildirilir. */
sealed interface OgeSonucu {
    data object Indirildi : OgeSonucu
    data class Bulunamadi(val sebep: IndirmeSebebi = IndirmeSebebi.KaynaktaYok) : OgeSonucu
    data class Hata(val sebep: IndirmeSebebi) : OgeSonucu
}

/** Bir kaynağın tek öğe için yanıtı; [Indirici] bunu döndürür. */
sealed interface IndiriciYaniti {
    data class Metin(val html: String) : IndiriciYaniti
    /** Kaynak açıkça "tefsir yok" dedi; önbelleğe işaretçi yazılır, yeniden denenmez. */
    data object Yok : IndiriciYaniti
    /** Geçici hata; önbelleğe yazılmaz, yeniden denenebilir. */
    data class Hata(val sebep: IndirmeSebebi) : IndiriciYaniti
}

/** Kaynak indiricisi; kaynak bağdaştırıcıları Aşama 2'de yazılır. */
fun interface Indirici {
    suspend fun indir(oge: IndirmeOgesi): IndiriciYaniti
}

data class BasarisizOge(val oge: IndirmeOgesi, val sebep: IndirmeSebebi)

/**
 * İndirme özeti: indirilenler, kaynakta bulunamayanlar ve hata alanlar
 * ayrı tutulur. Önbellekten gelen "tefsir yok" işaretçileri de
 * bulunamayan sayılır; aksi halde ikinci çalıştırmada liste boş görünür.
 */
data class IndirmeOzeti(
    val onbellekte: Int = 0,
    val indirilen: Int = 0,
    val bulunamayanlar: List<BasarisizOge> = emptyList(),
    val hataAlanlar: List<BasarisizOge> = emptyList(),
    val iptalEdildi: Boolean = false,
) {
    val bulunamayan: Int get() = bulunamayanlar.size
    val hataAlan: Int get() = hataAlanlar.size
    val islenen: Int get() = onbellekte + indirilen + bulunamayan + hataAlan
    val basarili: Boolean get() = hataAlanlar.isEmpty() && !iptalEdildi

    /** "Hata alanları yeniden dene" düğmesi için. Bulunamayanlar yeniden denenmez. */
    fun yenidenDenenecekler(): List<IndirmeOgesi> = hataAlanlar.map { it.oge }
}

/** İlerleme bildirimi; [sonOge] o an biten öğe, önbellek taramasında null. */
data class IndirmeIlerlemesi(val ozet: IndirmeOzeti, val kalan: Int, val toplam: Int, val sonOge: IndirmeOgesi?)

/**
 * İndirme yöneticisi; masaüstündeki DownloadManager.download_all akışı:
 * önce önbellek taranır, eksikler kaynak başına kuyruğa girer, her kaynak
 * kendi kuyruğunu kendi bekleme aralığıyla sıralı indirir, kaynaklar
 * birbirini beklemez. Hatadan sonra bekleme iki katına çıkar.
 */
class IndirmeYoneticisi(
    private val onbellek: OnbellekYoneticisi,
    private val indiriciBul: (kaynak: String) -> Indirici?,
    private val bekleme: (kaynak: String) -> Duration = { Duration.ZERO },
) {
    suspend fun indir(
        ogeler: List<IndirmeOgesi>,
        ilerleme: (IndirmeIlerlemesi) -> Unit = {},
        ogeBitti: (IndirmeOgesi, OgeSonucu) -> Unit = { _, _ -> },
        iptalIstendi: () -> Boolean = { false },
    ): IndirmeOzeti {
        val tekil = ogeler.distinctBy { it.anahtar }
        val toplam = tekil.size
        val kilit = Mutex()
        var ozet = IndirmeOzeti()
        var kalan = toplam

        val eksikler = mutableListOf<IndirmeOgesi>()
        for (oge in tekil) {
            when {
                !onbellek.varMi(oge.anahtar) -> eksikler += oge
                onbellek.bulunamadiIsaretliMi(oge.anahtar) || onbellek.oku(oge.anahtar) == OnbellekIcerigi.Bulunamadi -> {
                    ozet = ozet.copy(bulunamayanlar = ozet.bulunamayanlar + BasarisizOge(oge, IndirmeSebebi.KaynaktaYok))
                    ogeBitti(oge, OgeSonucu.Bulunamadi())
                    kalan--
                }
                else -> {
                    ozet = ozet.copy(onbellekte = ozet.onbellekte + 1)
                    kalan--
                }
            }
        }
        ilerleme(IndirmeIlerlemesi(ozet, kalan, toplam, null))

        var iptal = false
        coroutineScope {
            for ((kaynak, kuyruk) in eksikler.groupBy { it.kaynak }) {
                launch {
                    for ((i, oge) in kuyruk.withIndex()) {
                        if (iptalIstendi()) {
                            iptal = true
                            break
                        }
                        // Sayfa tabanlı kaynakta önceki indirme surenin tüm ayetlerini yazmış olabilir
                        val zatenVardi = onbellek.varMi(oge.anahtar)
                        val sonuc = when {
                            !zatenVardi -> tekOge(oge)
                            onbellek.bulunamadiIsaretliMi(oge.anahtar) -> OgeSonucu.Bulunamadi()
                            else -> OgeSonucu.Indirildi
                        }
                        kilit.withLock {
                            ozet = when (sonuc) {
                                OgeSonucu.Indirildi -> ozet.copy(indirilen = ozet.indirilen + 1)
                                is OgeSonucu.Bulunamadi -> ozet.copy(bulunamayanlar = ozet.bulunamayanlar + BasarisizOge(oge, sonuc.sebep))
                                is OgeSonucu.Hata -> ozet.copy(hataAlanlar = ozet.hataAlanlar + BasarisizOge(oge, sonuc.sebep))
                            }
                            kalan--
                            ilerleme(IndirmeIlerlemesi(ozet, kalan, toplam, oge))
                            // Kilit içinde: dinleyiciler kaynaklar arası yarışa girmesin
                            ogeBitti(oge, sonuc)
                        }
                        if (i < kuyruk.lastIndex && !zatenVardi) {
                            val b = bekleme(kaynak)
                            delay(if (sonuc is OgeSonucu.Hata) b * 2 else b)
                        }
                    }
                }
            }
        }
        return if (iptal) ozet.copy(iptalEdildi = true) else ozet
    }

    /** Hata alanları yeniden dener; önceki özetin önbellek ve indirilen sayıları korunur. */
    suspend fun yenidenDene(
        onceki: IndirmeOzeti,
        ilerleme: (IndirmeIlerlemesi) -> Unit = {},
        ogeBitti: (IndirmeOgesi, OgeSonucu) -> Unit = { _, _ -> },
    ): IndirmeOzeti {
        val yeni = indir(onceki.yenidenDenenecekler(), ilerleme, ogeBitti)
        return yeni.copy(
            onbellekte = onceki.onbellekte + yeni.onbellekte,
            indirilen = onceki.indirilen + yeni.indirilen,
            bulunamayanlar = onceki.bulunamayanlar + yeni.bulunamayanlar,
        )
    }

    /** Tek öğe kendi hata sınırı içinde işlenir; beklenmeyen istisna hata sayılır. */
    private suspend fun tekOge(oge: IndirmeOgesi): OgeSonucu {
        val indirici = indiriciBul(oge.kaynak)
            ?: return OgeSonucu.Hata(IndirmeSebebi.Diger("Kaynak tanımlı değil: ${oge.kaynak}"))
        val yanit = try {
            indirici.indir(oge)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return OgeSonucu.Hata(IndirmeSebebi.Diger(e.message ?: e::class.simpleName.orEmpty()))
        }
        return try {
            when (yanit) {
                is IndiriciYaniti.Metin -> {
                    if (yanit.html.isBlank()) {
                        OgeSonucu.Hata(IndirmeSebebi.IcerikAyiklanamadi)
                    } else {
                        onbellek.kaydet(oge.anahtar, yanit.html)
                        OgeSonucu.Indirildi
                    }
                }
                IndiriciYaniti.Yok -> {
                    onbellek.bulunamadiOlarakIsaretle(oge.anahtar)
                    OgeSonucu.Bulunamadi(IndirmeSebebi.KaynaktaYok)
                }
                is IndiriciYaniti.Hata -> OgeSonucu.Hata(yanit.sebep)
            }
        } catch (e: okio.IOException) {
            OgeSonucu.Hata(IndirmeSebebi.Diger("Önbelleğe yazılamadı: ${e.message}"))
        }
    }
}
