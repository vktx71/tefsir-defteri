package com.vktx71.tefsirdefteri.cekirdek

/**
 * Görünen addan güvenli dosya ya da klasör adı; masaüstündeki
 * safe_filename (src/utils/path_utils.py) ile aynı kurallar.
 * Sonuç her zaman tek bir yol parçasıdır.
 */
object DosyaAdi {
    const val EN_UZUN_AD = 80

    private val AYRILMIS = buildSet {
        addAll(listOf("CON", "PRN", "AUX", "NUL"))
        for (i in 1..9) { add("COM$i"); add("LPT$i") }
    }

    private val HARF_ESLEMESI: Map<Char, String> = buildMap {
        // Türkçe harfler
        put('ş', "s"); put('Ş', "S"); put('ğ', "g"); put('Ğ', "G"); put('ı', "i"); put('İ', "I")
        put('ö', "o"); put('Ö', "O"); put('ü', "u"); put('Ü', "U"); put('ç', "c"); put('Ç', "C")
        // Şapkalı ve aksanlı Latin harfler (masaüstünde NFKD ile atılan işaretler)
        for (c in "âàáäãåā") put(c, "a"); for (c in "ÂÀÁÄÃÅĀ") put(c, "A")
        for (c in "îìíïī") put(c, "i"); for (c in "ÎÌÍÏĪ") put(c, "I")
        for (c in "ûùúū") put(c, "u"); for (c in "ÛÙÚŪ") put(c, "U")
        for (c in "êèéëē") put(c, "e"); for (c in "ÊÈÉËĒ") put(c, "E")
        for (c in "ôòóõō") put(c, "o"); for (c in "ÔÒÓÕŌ") put(c, "O")
        put('ñ', "n"); put('Ñ', "N"); put('ḥ', "h"); put('Ḥ', "H"); put('ṣ', "s"); put('Ṣ', "S")
        put('ṭ', "t"); put('Ṭ', "T"); put('ẓ', "z"); put('Ẓ', "Z"); put('ḍ', "d"); put('Ḍ', "D")
        // Çeviriyazı ve öteki Latin harfler (NFKD + ASCII karşılığı)
        put('ḫ', "h"); put('Ḫ', "H"); put('ẖ', "h"); put('ḥ', "h"); put('ṯ', "t"); put('Ṯ', "T"); put('ḏ', "d"); put('Ḏ', "D")
        put('ǧ', "g"); put('Ǧ', "G"); put('ġ', "g"); put('Ġ', "G"); put('š', "s"); put('Š', "S"); put('ś', "s"); put('Ś', "S")
        put('č', "c"); put('Č', "C"); put('ć', "c"); put('Ć', "C"); put('ž', "z"); put('Ž', "Z"); put('ż', "z"); put('Ż', "Z")
        put('ź', "z"); put('Ź', "Z"); put('ṛ', "r"); put('Ṛ', "R"); put('ṇ', "n"); put('Ṇ', "N"); put('ń', "n"); put('Ń', "N")
        put('ṃ', "m"); put('Ṃ', "M"); put('ý', "y"); put('Ý', "Y"); put('ÿ', "y"); put('ȳ', "y"); put('Ȳ', "Y")
        put('ē', "e"); put('ǝ', "e"); put('ı', "i")
    }

    /** Birleşik (NFD) işaretler: taban harf kalır, işaret atılır (Python NFKD). */
    private fun birlesikIsaretMi(ch: Char): Boolean =
        ch in '\u0300'..'\u036F' || ch in '\u1AB0'..'\u1AFF' || ch in '\u1DC0'..'\u1DFF' || ch in '\u20D0'..'\u20FF' || ch in '\uFE20'..'\uFE2F'


    private val KESME = setOf('\'', '‘', '’', 'ʼ', 'ʿ', 'ʾ', '`', '´')

    fun guvenli(ad: String, yedek: String = "defter"): String {
        val sb = StringBuilder()
        for (ch in ad) {
            if (ch in KESME || birlesikIsaretMi(ch)) continue
            val e = HARF_ESLEMESI[ch]
            when {
                e != null -> sb.append(e)
                ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '.' || ch == '_' || ch == ' ' || ch == '-' -> sb.append(ch)
                ch.isLowSurrogate() -> Unit // vekil çifti tek "_" olur
                else -> sb.append('_')
            }
        }
        var metin = sb.toString()
            .replace(Regex("""\.{2,}"""), ".")
            .trim(' ', '.')
            .replace(Regex("""[_ ]{2,}"""), " ")
            .trim()
        if (metin.isEmpty()) return yedek
        if (metin.substringBefore('.').trimEnd(' ').uppercase() in AYRILMIS) metin = "_$metin"
        return metin.take(EN_UZUN_AD).trim(' ', '.').ifEmpty { yedek }
    }

    /** Yol parçası olarak güvenli kimlik mi (kaynak ve tefsir kimlikleri için). */
    fun kimlikGuvenliMi(kimlik: String): Boolean =
        kimlik.isNotEmpty() && kimlik.length <= 64 && kimlik != "." && kimlik != ".." &&
            kimlik.all { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '_' || it == '-' || it == '.' }
}
