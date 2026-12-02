package com.vktx71.tefsirdefteri.disaaktarma

import com.fleeksoft.ksoup.nodes.Element
import com.vktx71.tefsirdefteri.html.Html

/**
 * Arapça metne Latin çeviri yazı ekler (sesli okuyucu uyumu); masaüstü
 * src/utils/arabic_transliterator.py portu. Harekeli metin akademik
 * transliterasyona, harekesiz metin Türkçe harf adlarına çevrilir.
 */
object ArapcaCeviriYazi {
    private val HAREKELER: Set<Char> = (0x064B..0x065F).map { it.toChar() }.toSet()
    private const val SEDDE = 'ّ'

    private val UNLULER = mapOf(
        'َ' to "a", 'ِ' to "i", 'ُ' to "u", 'ْ' to "",
        'ً' to "an", 'ٍ' to "in", 'ٌ' to "un",
    )

    private val UNSUZLER = mapOf(
        'ا' to "a", 'أ' to "ʾ", 'إ' to "ʾi", 'آ' to "ʾā", 'ب' to "b",
        'ة' to "h", 'ت' to "t", 'ث' to "ṯ", 'ج' to "ǧ", 'ح' to "ḥ",
        'خ' to "ḫ", 'د' to "d", 'ذ' to "ḏ", 'ر' to "r", 'ز' to "z",
        'س' to "s", 'ش' to "š", 'ص' to "ṣ", 'ض' to "ḍ", 'ط' to "ṭ",
        'ظ' to "ẓ", 'ع' to "ʿ", 'غ' to "ġ", 'ف' to "f", 'ق' to "q",
        'ك' to "k", 'ل' to "l", 'م' to "m", 'ن' to "n", 'ه' to "h",
        'و' to "w", 'ي' to "y", 'ى' to "ā", 'ء' to "ʾ",
        'ﻻ' to "lā", 'ﻼ' to "lā", 'ﻵ' to "lā", 'ﻶ' to "lā",
        'ﻷ' to "lā", 'ﻸ' to "lā", 'ﻹ' to "lā", 'ﻺ' to "lā",
    )

    private val HARF_ADLARI = mapOf(
        'ا' to "elif", 'أ' to "elif", 'إ' to "elif", 'آ' to "elif", 'ب' to "be",
        'ة' to "te", 'ت' to "te", 'ث' to "se", 'ج' to "cim", 'ح' to "ha",
        'خ' to "hı", 'د' to "dal", 'ذ' to "zel", 'ر' to "ra", 'ز' to "ze",
        'س' to "sin", 'ش' to "şın", 'ص' to "sad", 'ض' to "dad", 'ط' to "tı",
        'ظ' to "zı", 'ع' to "ayın", 'غ' to "gayın", 'ف' to "fe", 'ق' to "kaf",
        'ك' to "kef", 'ل' to "lam", 'م' to "mim", 'ن' to "nun", 'ه' to "he",
        'و' to "vav", 'ي' to "ye", 'ى' to "elif", 'ء' to "hemze",
    )

    private val UCLU_TEKRAR = Regex("(.)\\1{2,}")

    internal fun harekeliCevir(metin: String): String {
        val sonuc = StringBuilder()
        var i = 0
        var sonUnsuz = ""
        while (i < metin.length) {
            val c = metin[i]
            when {
                c in UNLULER -> {
                    if (i + 1 < metin.length && metin[i + 1] == SEDDE) {
                        sonuc.append(sonUnsuz).append(UNLULER.getValue(c)); i += 2
                    } else {
                        sonuc.append(UNLULER.getValue(c)); i += 1
                    }
                }
                c == SEDDE -> { sonuc.append(sonUnsuz); i += 1 }
                c in UNSUZLER -> { sonUnsuz = UNSUZLER.getValue(c); sonuc.append(sonUnsuz); i += 1 }
                c == ' ' -> { sonuc.append(' '); i += 1 }
                else -> i += 1
            }
        }
        return UCLU_TEKRAR.replace(sonuc.toString().trim(), "$1$1")
    }

    internal fun harfAdlariylaYaz(metin: String): String =
        metin.mapNotNull { HARF_ADLARI[it] }.joinToString(", ")

    internal fun parcayiCevir(metin: String): String {
        if (metin.none { it !in HAREKELER && it != ' ' }) return ""
        return if (metin.any { it in HAREKELER }) harekeliCevir(metin) else harfAdlariylaYaz(metin)
    }

    /** Görünür metindeki Arapça harf oranı (boşluklar hariç). */
    fun arapcaOrani(html: String): Double {
        val metin = Html.ayristir(html).wholeText()
        var toplam = 0
        var arapca = 0
        for (c in metin) {
            if (c.isWhitespace()) continue
            toplam++
            if (HtmlIsleyici.ARAPCA.matches(c.toString())) arapca++
        }
        return if (toplam == 0) 0.0 else arapca.toDouble() / toplam
    }

    /**
     * Her Arapça parçanın ardına parantez içinde çeviri yazısını ekler.
     * İçerik ağırlıklı Arapçaysa ([esik] ve üstü) dokunulmaz; bu işlem
     * Latin harfli metinde gömülü Arapça içindir.
     */
    fun cevir(html: String, esik: Double = 0.9): String {
        if (html.isEmpty()) return ""
        if (arapcaOrani(html) >= esik) return html
        val belge = Html.ayristir(html)
        for (tn in HtmlIsleyici.metinDugumleri(belge.body())) {
            val ebeveyn = tn.parent() as? Element
            if (ebeveyn != null && (ebeveyn.normalName() == "script" || ebeveyn.normalName() == "style")) continue
            val metin = tn.getWholeText()
            if (!HtmlIsleyici.ARAPCA.containsMatchIn(metin)) continue
            val yeni = StringBuilder()
            var son = 0
            for (m in HtmlIsleyici.ARAPCA.findAll(metin)) {
                yeni.append(metin, son, m.range.first)
                yeni.append(m.value)
                val c = parcayiCevir(m.value)
                if (c.isNotEmpty()) yeni.append(" (").append(c).append(')')
                son = m.range.last + 1
            }
            yeni.append(metin.substring(son))
            tn.text(yeni.toString())
        }
        return Html.govde(belge)
    }
}
