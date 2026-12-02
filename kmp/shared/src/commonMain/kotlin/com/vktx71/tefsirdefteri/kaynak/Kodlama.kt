package com.vktx71.tefsirdefteri.kaynak

/**
 * Bayt dizisini metne çevirir; masaüstündeki detect_encoding ve
 * _decode_content ile aynı sıra ve kurallar. Platform kod sayfalarına
 * bağlı kalmamak için tek baytlık tablolar ortak kodda durur.
 */
object Kodlama {
    const val UTF8 = "utf-8"
    private val DENEME_SIRASI = listOf("utf-8", "windows-1254", "iso-8859-9", "windows-1256", "latin-1")
    private val TURKCE_HARFLER = "şğıöüçŞĞİÖÜÇ".toSet()
    private const val TANIMSIZ = '￿'

    /** Desteklenen kodlama adı mı (yerel kaynak künyesi denetimi). */
    fun destekleniyor(ad: String): Boolean = olagan(ad) != null

    private fun olagan(ad: String): String? = when (ad.trim().lowercase().replace('_', '-')) {
        "utf-8", "utf8", "u8" -> "utf-8"
        "windows-1254", "cp1254", "1254" -> "windows-1254"
        "iso-8859-9", "iso8859-9", "latin5", "l5" -> "iso-8859-9"
        "windows-1256", "cp1256", "1256" -> "windows-1256"
        "latin-1", "latin1", "iso-8859-1", "iso8859-1", "l1" -> "latin-1"
        else -> null
    }

    private fun tablo(ad: String): String? = when (ad) {
        "windows-1254" -> KodTablolari.WINDOWS_1254
        "iso-8859-9" -> KodTablolari.ISO_8859_9
        "windows-1256" -> KodTablolari.WINDOWS_1256
        else -> null
    }

    /**
     * Katı çözme; geçersiz bayt varsa null (Python decode strict).
     * Bilinmeyen kodlama adı da null döner.
     */
    fun katiCoz(bayt: ByteArray, ad: String): String? {
        val k = olagan(ad) ?: return null
        return when (k) {
            "utf-8" -> try {
                bayt.decodeToString(throwOnInvalidSequence = true)
            } catch (_: CharacterCodingException) {
                null
            }
            "latin-1" -> latin1(bayt)
            else -> {
                val t = tablo(k)!!
                val sb = StringBuilder(bayt.size)
                for (b in bayt) {
                    val i = b.toInt() and 0xFF
                    if (i < 0x80) sb.append(i.toChar()) else {
                        val c = t[i - 0x80]
                        if (c == TANIMSIZ) return null
                        sb.append(c)
                    }
                }
                sb.toString()
            }
        }
    }

    /** Bozuk baytları U+FFFD ile değiştirerek çözer (errors="replace"). Bilinmeyen ad UTF-8 sayılır. */
    fun coz(bayt: ByteArray, ad: String): String {
        return when (val k = olagan(ad) ?: UTF8) {
            "utf-8" -> bayt.decodeToString()
            "latin-1" -> latin1(bayt)
            else -> {
                val t = tablo(k)!!
                val sb = StringBuilder(bayt.size)
                for (b in bayt) {
                    val i = b.toInt() and 0xFF
                    if (i < 0x80) sb.append(i.toChar()) else {
                        val c = t[i - 0x80]
                        sb.append(if (c == TANIMSIZ) '�' else c)
                    }
                }
                sb.toString()
            }
        }
    }

    private fun latin1(bayt: ByteArray): String {
        val sb = StringBuilder(bayt.size)
        for (b in bayt) sb.append((b.toInt() and 0xFF).toChar())
        return sb.toString()
    }

    /**
     * Kodlama tespiti: katı UTF-8 geçerliyse UTF-8; değilse sırayla
     * denenir, Türkçeye özgü harf içeren ilk kodlama seçilir; hiçbiri
     * değilse UTF-8.
     */
    fun tani(bayt: ByteArray): String {
        if (katiCoz(bayt, UTF8) != null) return UTF8
        for (ad in DENEME_SIRASI) {
            val metin = katiCoz(bayt, ad) ?: continue
            if (metin.any { it in TURKCE_HARFLER }) return ad
        }
        return UTF8
    }
}
