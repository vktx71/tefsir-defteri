package com.vktx71.tefsirdefteri.cekirdek

/**
 * Türkçe sayı ekleri: sayının okunuşundaki son ünlüye ve son sese göre
 * kesme işaretli ek üretir ("20'ye", "100'e").
 */
object SayiEki {

    // Okunuşun son ünlüsü ve ünlüyle bitip bitmediği
    private fun son(n: Long): Pair<Char, Boolean> {
        val m = if (n < 0) -n else n
        if (m == 0L) return 'ı' to false // sıfır
        val okunus = when {
            m % 1_000_000_000_000L == 0L -> "trilyon"
            m % 1_000_000_000L == 0L -> "milyar"
            m % 1_000_000L == 0L -> "milyon"
            m % 1000L == 0L -> "bin"
            m % 100L == 0L -> "yüz"
            m % 10L == 0L -> arrayOf("", "on", "yirmi", "otuz", "kırk", "elli", "altmış", "yetmiş", "seksen", "doksan")[(m / 10 % 10).toInt()]
            else -> arrayOf("", "bir", "iki", "üç", "dört", "beş", "altı", "yedi", "sekiz", "dokuz")[(m % 10).toInt()]
        }
        val unlu = okunus.last { it in "aeıioöuü" }
        return unlu to (okunus.last() in "aeıioöuü")
    }

    private fun kalin(c: Char) = c in "aıou"

    /** Yönelme: 1'e, 2'ye, 6'ya, 9'a, 20'ye, 100'e. */
    fun yonelme(n: Long): String {
        val (u, unluyleBiter) = son(n)
        return "$n'" + (if (unluyleBiter) "y" else "") + (if (kalin(u)) "a" else "e")
    }

    /** Bulunma: 1'de, 3'te, 6'da, 40'ta. */
    fun bulunma(n: Long): String = "$n'" + sertMi(n).let { if (it) "t" else "d" } + (if (kalin(son(n).first)) "a" else "e")

    /** Ayrılma: 1'den, 3'ten, 6'dan, 40'tan. */
    fun ayrilma(n: Long): String = bulunma(n) + "n"

    // Okunuşu sert ünsüzle (ç, f, h, k, p, s, ş, t) bitiyor mu
    private fun sertMi(n: Long): Boolean {
        val m = if (n < 0) -n else n
        return when {
            m % 1000L == 0L && m != 0L -> false // bin, milyon, milyar, trilyon
            m % 100L == 0L && m != 0L -> false // yüz
            m % 10L == 0L && m != 0L -> (m / 10 % 10).toInt() in setOf(4, 6, 7) // kırk, altmış, yetmiş
            else -> (m % 10).toInt() in setOf(3, 4, 5) // üç, dört, beş
        }
    }

    fun yonelme(n: Int) = yonelme(n.toLong())
    fun bulunma(n: Int) = bulunma(n.toLong())
    fun ayrilma(n: Int) = ayrilma(n.toLong())
}
