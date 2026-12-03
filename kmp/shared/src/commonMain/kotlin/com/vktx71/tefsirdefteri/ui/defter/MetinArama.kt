package com.vktx71.tefsirdefteri.ui.defter

/** Okuma metninde bir eşleşme: blok sırası ve blok metnindeki [bas, son) aralığı. */
data class MetinEslesmesi(val blok: Int, val bas: Int, val son: Int)

/**
 * Okuma metni içinde arama (masaüstü Ctrl+F). Büyük-küçük harfe ve Arapça
 * harekeye duyarsızdır: "الرحمن" araması harekeli "الرَّحْمَٰنِ" metnini de bulur.
 * Saf işlevdir; arayüzden bağımsız birim testle sınanır.
 */
object MetinArayici {
    /** Eşleşmede yok sayılan işaretler: hareke, şedde, sükun, üstün elif ve tatvil. */
    fun yokSayilirMi(c: Char): Boolean =
        c in 'ً'..'ٟ' || c == 'ٰ' || c == 'ـ' || c in 'ۖ'..'ۭ'

    /** Metni yok sayılan işaretlerden arındırır; arınmış her karakterin özgün konumu da döner. */
    private fun arindir(metin: String): Pair<String, IntArray> {
        val sb = StringBuilder(metin.length)
        val konum = IntArray(metin.length)
        var n = 0
        for (i in metin.indices) {
            val c = metin[i]
            if (yokSayilirMi(c)) continue
            sb.append(c)
            konum[n++] = i
        }
        return sb.toString() to konum.copyOf(n)
    }

    fun bul(bloklar: List<String>, sorgu: String): List<MetinEslesmesi> {
        val aranan = arindir(sorgu.trim()).first
        if (aranan.isEmpty()) return emptyList()
        val sonuc = ArrayList<MetinEslesmesi>()
        bloklar.forEachIndexed { b, metin ->
            val (arinmis, konum) = arindir(metin)
            var i = 0
            while (i + aranan.length <= arinmis.length) {
                if (arinmis.regionMatches(i, aranan, 0, aranan.length, ignoreCase = true)) {
                    val bas = konum[i]
                    // Son harfin ardındaki harekeler de vurguya girer
                    var son = konum[i + aranan.length - 1] + 1
                    while (son < metin.length && yokSayilirMi(metin[son])) son++
                    sonuc += MetinEslesmesi(b, bas, son)
                    i += aranan.length
                } else {
                    i++
                }
            }
        }
        return sonuc
    }

    /** Sonraki (yon = 1) ya da önceki (yon = -1) eşleşme; uçlarda başa ya da sona döner. */
    fun komsu(simdiki: Int, sayi: Int, yon: Int): Int = if (sayi <= 0) 0 else (simdiki + yon).mod(sayi)
}
