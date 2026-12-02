package com.vktx71.tefsirdefteri.kapak

import com.vktx71.tefsirdefteri.disaaktarma.KapakGorseli
import okio.FileSystem
import okio.Path

/** Yazının mürekkep kutusu ölçüsü (piksel); masaüstü PIL textbbox genişlik ve yüksekliği. */
interface YaziOlcer {
    fun genislik(metin: String, boyut: Int): Float
    fun yukseklik(metin: String, boyut: Int): Float
}

/** Yerleştirilmiş tek satır: [x], [y] mürekkep kutusunun sol üst köşesidir. */
data class YerlesikSatir(val metin: String, val x: Int, val y: Int)

data class KapakYerlesimi(val boyut: Int, val satirlar: List<YerlesikSatir>)

/**
 * Otomatik kapak yerleşimi; masaüstü src/utils/cover_generator.py.
 * Metin şablonun ortasındaki yazı alanına (ROI) sığan en büyük boyutla
 * satırlara bölünür, yatayda ve dikeyde ortalanır.
 */
object KapakDuzeni {
    const val ROI_SOL = 0.30
    const val ROI_SAG = 0.70
    const val ROI_UST = 0.30
    const val ROI_ALT = 0.68
    const val EN_BUYUK_BOYUT = 72
    const val EN_KUCUK_BOYUT = 16
    const val SATIR_ARALIGI = 4

    /** Yazı rengi: koyu sepya (62, 39, 35). */
    const val YAZI_RENGI: Int = (0xFF shl 24) or (62 shl 16) or (39 shl 8) or 35

    /** Şablon yoksa kullanılan boş kapak. */
    const val BOS_GENISLIK = 600
    const val BOS_YUKSEKLIK = 900
    const val BOS_ZEMIN: Int = (0xFF shl 24) or (245 shl 16) or (235 shl 8) or 220

    fun metin(ad: String, aciklama: String): String = if (aciklama.isNotEmpty()) "$ad\n\n$aciklama" else ad

    fun yerlestir(genislik: Int, yukseklik: Int, ad: String, aciklama: String, olcer: YaziOlcer): KapakYerlesimi {
        val sol = (genislik * ROI_SOL).toInt()
        val sag = (genislik * ROI_SAG).toInt()
        val ust = (yukseklik * ROI_UST).toInt()
        val alt = (yukseklik * ROI_ALT).toInt()
        val enGenis = sag - sol
        val enYuksek = alt - ust
        val metin = metin(ad, aciklama)

        var boyut = EN_KUCUK_BOYUT
        var satirlar: List<String>? = null
        for (b in EN_BUYUK_BOYUT downTo EN_KUCUK_BOYUT) {
            val sarili = satirlaraBol(metin, maxOf(10, enGenis / (b / 2))).ifEmpty { listOf(metin) }
            var toplam = 0f
            var sigdi = true
            for (s in sarili) {
                toplam += olcer.yukseklik(s, b) + SATIR_ARALIGI
                if (olcer.genislik(s, b) > enGenis) { sigdi = false; break }
            }
            if (sigdi && toplam <= enYuksek) {
                boyut = b; satirlar = sarili; break
            }
        }
        val son = satirlar ?: satirlaraBol(metin, 30).ifEmpty { listOf(metin) }

        val yukseklikler = son.map { olcer.yukseklik(it, boyut).toInt() }
        val toplam = yukseklikler.sumOf { it + SATIR_ARALIGI }
        var y = ust + (enYuksek - toplam).floorDiv(2)
        val yerlesik = son.mapIndexed { i, s ->
            val x = sol + (enGenis - olcer.genislik(s, boyut).toInt()).floorDiv(2)
            YerlesikSatir(s, x, y).also { y += yukseklikler[i] + SATIR_ARALIGI }
        }
        return KapakYerlesimi(boyut, yerlesik)
    }

    /**
     * Python textwrap.wrap karşılığı: boşluklar (yeni satır dahil) tek
     * boşluk sayılır, satırlar [genislik] karakteri aşmaz, daha uzun
     * kelimeler bölünür.
     */
    fun satirlaraBol(metin: String, genislik: Int): List<String> {
        val kelimeler = metin.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val satirlar = mutableListOf<String>()
        val simdiki = StringBuilder()
        for (k0 in kelimeler) {
            var k = k0
            while (true) {
                val gereken = if (simdiki.isEmpty()) k.length else simdiki.length + 1 + k.length
                if (gereken <= genislik) {
                    if (simdiki.isNotEmpty()) simdiki.append(' ')
                    simdiki.append(k)
                    break
                }
                if (simdiki.isNotEmpty()) {
                    // Uzun kelime satırın kalanını doldurur (textwrap break_long_words)
                    if (k.length > genislik) {
                        val kalan = genislik - simdiki.length - 1
                        if (kalan > 0) {
                            simdiki.append(' ').append(k, 0, kalan)
                            k = k.substring(kalan)
                        }
                    }
                    satirlar += simdiki.toString(); simdiki.clear()
                    continue
                }
                satirlar += k.substring(0, genislik)
                k = k.substring(genislik)
                if (k.isEmpty()) break
            }
        }
        if (simdiki.isNotEmpty()) satirlar += simdiki.toString()
        return satirlar
    }
}

/** Kapağın nereden geleceği. */
sealed interface KapakKaynagi {
    /** Defter adı ve açıklamasıyla şablon üzerine otomatik kapak. */
    data class Otomatik(val ad: String, val aciklama: String = "") : KapakKaynagi

    /** Dışarıdan gelen görsel baytları (galeriden seçilen). */
    class Bayt(val veri: ByteArray) : KapakKaynagi

    /** Dışarıdan gelen görsel dosyası. */
    data class Dosya(val yol: Path) : KapakKaynagi
}

/** Platform kapak çizicisi: şablon üzerine yerleşimi çizer, PNG döndürür. */
interface KapakCizici {
    /** [sablon] null ya da çözülemezse boş kapak kullanılır. */
    fun ciz(sablon: ByteArray?, ad: String, aciklama: String, yaziTipi: ByteArray?): ByteArray
}

/** Platform görsel işleyicisi; masaüstü prepare_cover_image. */
interface GorselIsleyici {
    /**
     * Kapağı çıktıya gömmek için küçültür: saydamlık beyaza yatırılır,
     * yükseklik [EN_BUYUK_YUKSEKLIK] pikseli aşıyorsa oran korunarak
     * küçültülür, JPEG'e çevrilir. Görsel çözülemezse ya da JPEG daha
     * büyük çıkarsa özgün veri döner.
     */
    fun gommeIcinHazirla(veri: ByteArray): KapakGorseli

    companion object {
        const val EN_BUYUK_YUKSEKLIK = 1600
        const val JPEG_KALITESI = 85

        /** Özgün veri; PNG imzası taşıyorsa PNG, değilse JPEG sayılır. */
        fun ozgun(veri: ByteArray): KapakGorseli =
            if (pngMi(veri)) KapakGorseli(veri, ".png", "image/png") else KapakGorseli(veri, ".jpg", "image/jpeg")

        fun pngMi(veri: ByteArray): Boolean =
            veri.size >= 8 && veri[0] == 0x89.toByte() && veri[1] == 'P'.code.toByte() &&
                veri[2] == 'N'.code.toByte() && veri[3] == 'G'.code.toByte()

        fun jpegMi(veri: ByteArray): Boolean =
            veri.size >= 3 && veri[0] == 0xFF.toByte() && veri[1] == 0xD8.toByte() && veri[2] == 0xFF.toByte()
    }
}

/** Kapak kaynağını çıktıya gömülecek görsele çevirir. */
class KapakUretici(
    private val cizici: KapakCizici,
    private val gorsel: GorselIsleyici,
    private val fs: FileSystem,
) {
    /** Otomatik kapağın PNG'si (önizleme ve deftere kaydetme için). */
    fun otomatikPng(ad: String, aciklama: String, sablon: ByteArray?, yaziTipi: ByteArray?): ByteArray =
        cizici.ciz(sablon, ad, aciklama, yaziTipi)

    fun hazirla(kaynak: KapakKaynagi, sablon: ByteArray? = null, yaziTipi: ByteArray? = null): KapakGorseli {
        val ham = when (kaynak) {
            is KapakKaynagi.Otomatik -> cizici.ciz(sablon, kaynak.ad, kaynak.aciklama, yaziTipi)
            is KapakKaynagi.Bayt -> kaynak.veri
            is KapakKaynagi.Dosya -> fs.read(kaynak.yol) { readByteArray() }
        }
        return gorsel.gommeIcinHazirla(ham)
    }
}
