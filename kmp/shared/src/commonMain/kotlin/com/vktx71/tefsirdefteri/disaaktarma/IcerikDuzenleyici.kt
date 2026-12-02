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
) {
    /** İçerik var ve "kaynakta yok" işaretçisi değil. */
    val icerikVar: Boolean get() = icerik.isNotEmpty() && icerik.trim() != OnbellekYoneticisi.BULUNAMADI_ISARETI
}

/** Çıktılardaki sabit metinler; arayüz dili değişince başka değerlerle verilir. */
data class DisaAktarmaMetinleri(
    val icerikYok: String = "Bu tefsirde ilgili ayet bulunmamaktadır.",
    val icindekiler: String = "İçindekiler",
    val kapak: String = "Kapak",
    val devam: String = "(devam)",
    val ayet: String = "Ayet",
) {
    /** "Ayet 5" ya da "Ayet 38-40". */
    fun ayetEtiketi(o: DisaAktarmaOgesi): String =
        if (o.ayetSonu != o.ayet) "$ayet ${o.ayet}-${o.ayetSonu}" else "$ayet ${o.ayet}"

    /** Bölüm başlığı: "Bakara - Ayet 255 - Beydavi Tefsiri". */
    fun baslik(o: DisaAktarmaOgesi): String = "${o.sureAdi} - ${ayetEtiketi(o)} - ${o.tefsirAdi}"

    fun icerikYokHtml(): String = "<p>${com.vktx71.tefsirdefteri.html.Html.kacis(icerikYok)}</p>"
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
            val icerik = t?.let { runCatching { okuyucu.oku(it.kaynak, it.kaynakTefsirKimligi, ayet) }.getOrNull() }
            return DisaAktarmaOgesi(
                sure = ayet.sure,
                sureAdi = Sureler.bul(ayet.sure)?.let(sureAdi) ?: "",
                ayet = ayet.ayet,
                tefsir = tefsirKimligi,
                tefsirAdi = t?.ad ?: "",
                dil = t?.dil ?: "",
                icerik = icerik ?: "",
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
