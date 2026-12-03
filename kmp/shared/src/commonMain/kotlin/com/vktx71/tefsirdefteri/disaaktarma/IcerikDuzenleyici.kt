package com.vktx71.tefsirdefteri.disaaktarma

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.cekirdek.IcerikOkuyucu
import com.vktx71.tefsirdefteri.cekirdek.OnbellekYoneticisi
import com.vktx71.tefsirdefteri.cekirdek.Sure
import com.vktx71.tefsirdefteri.cekirdek.Sureler
import com.vktx71.tefsirdefteri.kaynak.KaynakKatalogu
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Bölüm içeriğinin nereden geldiği. Kaynakta bulunmayan ayet gerçek bir
 * sonuçtur; indirilmemiş ya da okunamamış içerik ise eksik kitap demektir
 * ve çağıran kullanıcıya ayrıca bildirmelidir.
 */
enum class OgeDurumu {
    /** Önbellekte içerik var. */
    VAR,

    /** Kaynak bu ayet için içerik sunmuyor (indirme "bulunamadı" kaydetti). */
    KAYNAKTA_YOK,

    /** Önbellekte hiç kayıt yok: indirilmemiş ya da indirme hata vermiş. */
    INDIRILMEMIS,

    /** Tefsir katalogda yok ya da önbellek okunurken hata oluştu. */
    OKUNAMADI,
}

/**
 * Dışa aktarılacak tek bölüm: bir tefsirin bir ayeti ya da (ardışık
 * ayetlerde metin birebir aynıysa) bir ayet aralığı.
 */
data class DisaAktarmaOgesi(
    val sure: Int,
    val sureAdi: String,
    val ayet: Int,
    val ayetSonu: Int = ayet,
    val tefsir: String,
    val tefsirAdi: String,
    val dil: String,
    val icerik: String,
    val durum: OgeDurumu = if (icerik.isNotEmpty() && icerik.trim() != OnbellekYoneticisi.BULUNAMADI_ISARETI) {
        OgeDurumu.VAR
    } else {
        OgeDurumu.KAYNAKTA_YOK
    },
) {
    /** İçerik var ve "kaynakta yok" işaretçisi değil. */
    val icerikVar: Boolean get() = durum == OgeDurumu.VAR && icerik.isNotEmpty() && icerik.trim() != OnbellekYoneticisi.BULUNAMADI_ISARETI
}

/**
 * Üretilen bölümlerin durum sayıları. [eksik] ve [hatali] sıfır değilse
 * kitap eksiktir; çağıran bunu başarı iletisinde açıkça göstermelidir.
 */
data class IcerikOzeti(
    val toplam: Int,
    val icerikli: Int,
    val kaynaktaYok: Int,
    /** İndirilmemiş bölümler (yeniden indirmeyle tamamlanabilir). */
    val eksik: Int,
    /** Okunamayan ya da katalogda bulunmayan bölümler. */
    val hatali: Int,
) {
    val tam: Boolean get() = eksik == 0 && hatali == 0

    companion object {
        fun hesapla(ogeler: List<DisaAktarmaOgesi>): IcerikOzeti = IcerikOzeti(
            toplam = ogeler.size,
            icerikli = ogeler.count { it.durum == OgeDurumu.VAR },
            kaynaktaYok = ogeler.count { it.durum == OgeDurumu.KAYNAKTA_YOK },
            eksik = ogeler.count { it.durum == OgeDurumu.INDIRILMEMIS },
            hatali = ogeler.count { it.durum == OgeDurumu.OKUNAMADI },
        )
    }
}

/**
 * Çıktılardaki sabit metinler ve belgenin dili. [dil] çıktının kök
 * lang/dir değeridir; metinler o dilde olmalıdır. Hazır çeviriler
 * [dilIcin] ile alınır.
 */
data class DisaAktarmaMetinleri(
    val icerikYok: String = "Bu tefsirde ilgili ayet bulunmamaktadır.",
    val icindekiler: String = "İçindekiler",
    val kapak: String = "Kapak",
    val devam: String = "(devam)",
    val ayet: String = "Ayet",
    /** İndirilmemiş ya da okunamamış bölümün yer tutucusu. */
    val icerikEksik: String = "Bu bölümün içeriği indirilemedi ya da okunamadı.",
    val dil: String = "tr",
) {
    /** "Ayet 5" ya da "Ayet 38-40". */
    fun ayetEtiketi(o: DisaAktarmaOgesi): String =
        if (o.ayetSonu != o.ayet) "$ayet ${o.ayet}-${o.ayetSonu}" else "$ayet ${o.ayet}"

    /** Bölüm başlığı: "Bakara - Ayet 255 - Beydavi Tefsiri". */
    fun baslik(o: DisaAktarmaOgesi): String = "${o.sureAdi} - ${ayetEtiketi(o)} - ${o.tefsirAdi}"

    fun icerikYokHtml(): String = "<p>${com.vktx71.tefsirdefteri.html.Html.kacis(icerikYok)}</p>"

    /** İçeriği olmayan bölümün gövdesi; eksik ve hatalı bölüm "kaynakta yok" diye gösterilmez. */
    fun yerTutucuHtml(o: DisaAktarmaOgesi): String = when (o.durum) {
        OgeDurumu.INDIRILMEMIS, OgeDurumu.OKUNAMADI ->
            "<p>${com.vktx71.tefsirdefteri.html.Html.kacis(icerikEksik)}</p>"
        else -> icerikYokHtml()
    }

    companion object {
        /** Arayüz diline göre hazır metinler; bilinmeyen dil Türkçeye düşer. */
        fun dilIcin(dil: String): DisaAktarmaMetinleri = when (DilBilgisi.kod(dil)) {
            "en" -> DisaAktarmaMetinleri(
                icerikYok = "This tafsir has no commentary for this verse.",
                icindekiler = "Contents",
                kapak = "Cover",
                devam = "(continued)",
                ayet = "Verse",
                icerikEksik = "The content of this section could not be downloaded or read.",
                dil = "en",
            )
            "ar" -> DisaAktarmaMetinleri(
                icerikYok = "لا يوجد في هذا التفسير كلام على هذه الآية.",
                icindekiler = "المحتويات",
                kapak = "الغلاف",
                devam = "(تابع)",
                ayet = "الآية",
                icerikEksik = "تعذر تنزيل محتوى هذا القسم أو قراءته.",
                dil = "ar",
            )
            else -> DisaAktarmaMetinleri()
        }
    }
}

/** İlerleme adımı; arayüz kendi diliyle iletiye çevirir. */
enum class DisaAktarmaAdimi { HAZIRLANIYOR, ISLENIYOR, YAZILIYOR, TAMAMLANDI }

typealias DisaAktarmaIlerlemesi = (yuzde: Int, adim: DisaAktarmaAdimi) -> Unit

/** Gömülü yazı tipi dosyası (Amiri). */
class YaziTipi(val dosyaAdi: String, val agirlik: String, val bayt: ByteArray) {
    companion object {
        const val AILE = "Amiri"
        const val MIME = "font/ttf"
        /** Paketle gelen kesitler: dosya adı ve font-weight. */
        val KESITLER = listOf("Amiri-Regular.ttf" to "normal", "Amiri-Bold.ttf" to "bold")

        /** Her kesit için @font-face kuralı; [adres] yazı tipinden URL üretir. */
        fun fontFaceCss(yaziTipleri: List<YaziTipi>, adres: (YaziTipi) -> String): String =
            yaziTipleri.joinToString("") { y ->
                "@font-face {\n" +
                    "    font-family: \"$AILE\";\n" +
                    "    font-style: normal;\n" +
                    "    font-weight: ${y.agirlik};\n" +
                    "    src: url(\"${adres(y)}\") format(\"truetype\");\n" +
                    "}\n"
            }

        @OptIn(ExperimentalEncodingApi::class)
        fun veriAdresi(y: YaziTipi): String = "data:$MIME;base64," + Base64.encode(y.bayt)
    }
}

/** Çıktıya gömülecek hazır kapak görseli. */
class KapakGorseli(val bayt: ByteArray, val uzanti: String, val mime: String) {
    @OptIn(ExperimentalEncodingApi::class)
    fun veriAdresi(): String = "data:$mime;base64," + Base64.encode(bayt)
}

/**
 * Gruplama moduna göre sıralı içerik listesi; masaüstü
 * ExportManager.build_ordered_content ve merge_repeated_content portu.
 */
object IcerikDuzenleyici {
    fun duzenle(
        defter: Defter,
        katalog: KaynakKatalogu,
        okuyucu: IcerikOkuyucu,
        tekrarlariBirlestir: Boolean = true,
        sureAdi: (Sure) -> String = { it.masaustuAdi },
    ): List<DisaAktarmaOgesi> {
        fun oge(tefsirKimligi: String, ayet: AyetRef): DisaAktarmaOgesi {
            val t = katalog.tefsir(tefsirKimligi)
            // Bulunamayan (kaynakta yok), indirilmemiş ve okunamayan içerik ayrı tutulur
            val (icerik, durum) = when {
                t == null -> "" to OgeDurumu.OKUNAMADI
                else -> runCatching { okuyucu.oku(t.kaynak, t.kaynakTefsirKimligi, ayet) }
                    .fold(
                        onSuccess = { m ->
                            when {
                                m == null -> "" to OgeDurumu.INDIRILMEMIS
                                m.isEmpty() || m.trim() == OnbellekYoneticisi.BULUNAMADI_ISARETI -> m to OgeDurumu.KAYNAKTA_YOK
                                else -> m to OgeDurumu.VAR
                            }
                        },
                        onFailure = { "" to OgeDurumu.OKUNAMADI },
                    )
            }
            return DisaAktarmaOgesi(
                sure = ayet.sure,
                sureAdi = Sureler.bul(ayet.sure)?.let(sureAdi) ?: "",
                ayet = ayet.ayet,
                tefsir = tefsirKimligi,
                tefsirAdi = t?.ad ?: "",
                dil = t?.dil ?: "",
                icerik = icerik,
                durum = durum,
            )
        }

        val sonuc = mutableListOf<DisaAktarmaOgesi>()
        when (defter.gruplama) {
            Gruplama.TEFSIRE_GORE -> for (tefsir in defter.tefsirSirasi) {
                for (a in defter.ayetler) {
                    if (defter.yokSayildiMi(tefsir, a.sure, a.ayet)) continue
                    sonuc += oge(tefsir, a)
                }
            }
            Gruplama.AYETE_GORE -> for (a in defter.ayetler) {
                for (tefsir in defter.tefsirSirasi) {
                    if (defter.yokSayildiMi(tefsir, a.sure, a.ayet)) continue
                    sonuc += oge(tefsir, a)
                }
            }
        }
        return if (tekrarlariBirlestir) tekrarlariBirlestir(sonuc) else sonuc
    }

    /**
     * Ardışık ayetlerde birebir aynı tefsir metnini tek bölümde toplar.
     * "Kaynakta yok" ve boş içerik birleştirilmez.
     */
    fun tekrarlariBirlestir(ogeler: List<DisaAktarmaOgesi>): List<DisaAktarmaOgesi> {
        val birlesik = mutableListOf<DisaAktarmaOgesi>()
        for (o in ogeler) {
            val onceki = birlesik.lastOrNull()
            if (onceki != null && o.icerikVar &&
                onceki.tefsir == o.tefsir && onceki.sure == o.sure &&
                onceki.ayetSonu + 1 == o.ayet && onceki.icerik == o.icerik
            ) {
                birlesik[birlesik.lastIndex] = onceki.copy(ayetSonu = o.ayet)
                continue
            }
            birlesik += o.copy(ayetSonu = o.ayet)
        }
        return birlesik
    }
}
