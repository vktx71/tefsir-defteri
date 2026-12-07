package com.vktx71.tefsirdefteri.cekirdek

import kotlin.time.Duration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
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
    /** İndirme başlarken önbellekte hazırdı; ağa gidilmedi ama ilerlemede sayılır. */
    data object Onbellekte : OgeSonucu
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

/**
 * İlerleme bildirimi; [sonOge] o an biten öğe, önbellek taramasında null.
 * Yalnız sayılar taşınır: büyük listelerde her bildirimde listeler
 * kopyalanmaz, tam özet [IndirmeYoneticisi.indir] sonucundadır.
 */
data class IndirmeIlerlemesi(
    val onbellekte: Int,
    val indirilen: Int,
    val bulunamayan: Int,
    val hataAlan: Int,
    val kalan: Int,
    val toplam: Int,
    val sonOge: IndirmeOgesi?,
)

/**
 * İndirme yöneticisi; masaüstündeki DownloadManager.download_all akışı:
 * önce önbellek taranır, eksikler kaynak başına kuyruğa girer, her kaynak
 * kendi kuyruğunu kendi bekleme aralığıyla sıralı indirir, kaynaklar
 * birbirini beklemez. Hatadan sonra bekleme iki katına çıkar.
 *
 * Aynı yönetici Hızlı Belge, sihirbaz ve defter tarafından paylaşılır;
 * aynı anahtar için aynı anda tek ağ işi yürür, ikinci istek onun
 * sonucunu bekler (önbellek dosyası iki kez yazılmaz).
 */
class IndirmeYoneticisi(
    private val onbellek: OnbellekYoneticisi,
    private val indiriciBul: (kaynak: String) -> Indirici?,
    private val bekleme: (kaynak: String) -> Duration = { Duration.ZERO },
) {
    private val surenlerKilidi = Mutex()
    private val surenler = mutableMapOf<OnbellekAnahtari, CompletableDeferred<OgeSonucu>>()

    /** Önbellekteki gerçek içeriğe göre sınıflama; okunamayan dosya eksik sayılır. */
    private enum class OnbellekHali { EKSIK, BULUNAMADI, HAZIR }

    private fun onbellekHali(a: OnbellekAnahtari): OnbellekHali = when (onbellek.oku(a)) {
        OnbellekIcerigi.Yok -> OnbellekHali.EKSIK
        OnbellekIcerigi.Bulunamadi -> OnbellekHali.BULUNAMADI
        is OnbellekIcerigi.Metin -> OnbellekHali.HAZIR
    }

    /**
     * [zorla] açıksa önbellekte olan öğeler de kaynaktan yeniden indirilir
     * (masaüstündeki "Yeniden indir"). Eski kayıt yeni içerik başarıyla
     * gelene kadar yerinde durur: hata ya da iptalde eski içerik kaybolmaz,
     * başarıda atomik olarak yenisiyle değişir. Kaynak açıkça "tefsir yok"
     * derse eski kayıt işaretçiyle değişir (bozuk eski HTML temizlenir).
     * Yerel kaynaklar zorlanmaz: dosya depodan okunur, önbellekteki
     * haliyle sayılır; depoda yoksa "kaynakta yok" olur.
     */
    suspend fun indir(
        ogeler: List<IndirmeOgesi>,
        ilerleme: (IndirmeIlerlemesi) -> Unit = {},
        ogeBitti: (IndirmeOgesi, OgeSonucu) -> Unit = { _, _ -> },
        iptalIstendi: () -> Boolean = { false },
        zorla: Boolean = false,
        /**
         * Tamamlanınca süren öğeler de hemen durdurulur (sayfalı kaynağın alt
         * sayfa döngüsü, yeniden deneme beklemesi, HTTP akışı). Verilmezse
         * iptal yalnız öğeler arasında [iptalIstendi] ile denetlenir.
         */
        iptalOlayi: kotlinx.coroutines.Deferred<Unit>? = null,
    ): IndirmeOzeti {
        val tekil = ogeler.distinctBy { it.anahtar }
        val toplam = tekil.size
        val kilit = Mutex()
        var onbellekte = 0
        var indirilen = 0
        val bulunamayanlar = ArrayList<BasarisizOge>()
        val hataAlanlar = ArrayList<BasarisizOge>()
        var kalan = toplam
        fun bildir(son: IndirmeOgesi?) =
            ilerleme(IndirmeIlerlemesi(onbellekte, indirilen, bulunamayanlar.size, hataAlanlar.size, kalan, toplam, son))

        val eksikler = mutableListOf<IndirmeOgesi>()
        // Zorla indirmede her öğenin başlangıçtaki yazılma damgası: sayfa
        // tabanlı kaynak bir ayeti indirirken surenin öteki ayetlerini de
        // yazar; damgası değişen öğe bu çalıştırmada tazelenmiş sayılır.
        val ilkDamga = HashMap<OnbellekAnahtari, Long?>()
        for (oge in tekil) {
            currentCoroutineContext().ensureActive()
            if (zorla && indiriciBul(oge.kaynak) != null && !onbellek.yerelKaynakMi(oge.kaynak)) {
                ilkDamga[oge.anahtar] = onbellek.damga(oge.anahtar)
                eksikler += oge
                continue
            }
            when (onbellekHali(oge.anahtar)) {
                OnbellekHali.EKSIK -> eksikler += oge
                OnbellekHali.BULUNAMADI -> {
                    bulunamayanlar += BasarisizOge(oge, IndirmeSebebi.KaynaktaYok)
                    ogeBitti(oge, OgeSonucu.Bulunamadi())
                    kalan--
                }
                OnbellekHali.HAZIR -> {
                    onbellekte++
                    kalan--
                    // İlerlemede sayılan her öğe dinleyiciye de bildirilir: kütükteki sayılar başlıkla tutar
                    ogeBitti(oge, OgeSonucu.Onbellekte)
                }
            }
        }
        bildir(null)

        var iptal = false
        coroutineScope {
            val isler = mutableListOf<Job>()
            for ((kaynak, kuyruk) in eksikler.groupBy { it.kaynak }) {
                isler += launch {
                    for ((i, oge) in kuyruk.withIndex()) {
                        if (iptalIstendi()) {
                            iptal = true
                            break
                        }
                        // Sayfa tabanlı kaynakta önceki indirme surenin tüm ayetlerini yazmış olabilir
                        val zatenVardi: Boolean
                        val sonuc: OgeSonucu
                        if (oge.anahtar in ilkDamga) {
                            val simdi = onbellek.damga(oge.anahtar)
                            zatenVardi = simdi != null && simdi != ilkDamga[oge.anahtar]
                            sonuc = if (zatenVardi) OgeSonucu.Indirildi else ortakTekOge(oge, zorla = true)
                        } else {
                            val hal = onbellekHali(oge.anahtar)
                            zatenVardi = hal != OnbellekHali.EKSIK
                            sonuc = when (hal) {
                                OnbellekHali.EKSIK -> ortakTekOge(oge)
                                OnbellekHali.BULUNAMADI -> OgeSonucu.Bulunamadi()
                                OnbellekHali.HAZIR -> OgeSonucu.Indirildi
                            }
                        }
                        kilit.withLock {
                            when (sonuc) {
                                OgeSonucu.Indirildi -> indirilen++
                                OgeSonucu.Onbellekte -> onbellekte++
                                is OgeSonucu.Bulunamadi -> bulunamayanlar += BasarisizOge(oge, sonuc.sebep)
                                is OgeSonucu.Hata -> hataAlanlar += BasarisizOge(oge, sonuc.sebep)
                            }
                            kalan--
                            bildir(oge)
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
            // İptal bekçisi: iptal istenince kaynak işleri öğenin ortasında da durur
            // (sayfalı kaynağın alt sayfa döngüsü, yeniden deneme beklemesi, HTTP akışı).
            // Yarıda kalan öğe önbelleğe yazılmaz; eski içerik atomik yazma sayesinde yerinde kalır.
            val bekci = iptalOlayi?.let { olay ->
                launch {
                    olay.await()
                    iptal = true
                    isler.forEach { it.cancel() }
                }
            }
            isler.joinAll()
            bekci?.cancel()
        }
        return IndirmeOzeti(onbellekte, indirilen, bulunamayanlar.toList(), hataAlanlar.toList(), iptal)
    }

    /** Hata alanları yeniden dener; önceki özetin önbellek ve indirilen sayıları korunur. */
    suspend fun yenidenDene(
        onceki: IndirmeOzeti,
        ilerleme: (IndirmeIlerlemesi) -> Unit = {},
        ogeBitti: (IndirmeOgesi, OgeSonucu) -> Unit = { _, _ -> },
        iptalIstendi: () -> Boolean = { false },
        iptalOlayi: kotlinx.coroutines.Deferred<Unit>? = null,
    ): IndirmeOzeti {
        val yeni = indir(onceki.yenidenDenenecekler(), ilerleme, ogeBitti, iptalIstendi, iptalOlayi = iptalOlayi)
        return yeni.copy(
            onbellekte = onceki.onbellekte + yeni.onbellekte,
            indirilen = onceki.indirilen + yeni.indirilen,
            bulunamayanlar = onceki.bulunamayanlar + yeni.bulunamayanlar,
        )
    }

    /**
     * Aynı anahtarı başka bir çağrı indiriyorsa onun sonucunu bekler;
     * yoksa indirmeyi kendisi yapar ve sonucu bekleyenlerle paylaşır.
     * Sahip iptal edilirse bekleyen kendi işi sürüyorsa indirmeyi devralır.
     */
    private suspend fun ortakTekOge(oge: IndirmeOgesi, zorla: Boolean = false): OgeSonucu {
        while (true) {
            var sahip = false
            val is_ = surenlerKilidi.withLock {
                surenler[oge.anahtar] ?: CompletableDeferred<OgeSonucu>().also {
                    surenler[oge.anahtar] = it
                    sahip = true
                }
            }
            if (!sahip) {
                try {
                    return is_.await()
                } catch (e: CancellationException) {
                    // Kendi işimiz iptal edildiyse dur; yalnız sahip iptal edildiyse yeniden dene
                    currentCoroutineContext().ensureActive()
                    continue
                }
            }
            try {
                val sonuc = tekOge(oge, zorla)
                is_.complete(sonuc)
                return sonuc
            } catch (e: Throwable) {
                is_.completeExceptionally(e)
                throw e
            } finally {
                withContext(NonCancellable) { surenlerKilidi.withLock { if (surenler[oge.anahtar] === is_) surenler.remove(oge.anahtar) } }
            }
        }
    }

    /** Tek öğe kendi hata sınırı içinde işlenir; beklenmeyen istisna hata sayılır. */
    private suspend fun tekOge(oge: IndirmeOgesi, zorla: Boolean = false): OgeSonucu {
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
                    // Kaynak açıkça "yok" dedi: zorla indirmede eski (çoğu zaman eski sürümden
                    // kalma bozuk) HTML silinip yerine işaretçi yazılır (Python cache NOT_FOUND)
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
