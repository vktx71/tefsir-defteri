package com.vktx71.tefsirdefteri.ui.defter

/** Okuma metninde bir eşleşme: blok sırası ve blok metnindeki [bas, son) aralığı. */
data class MetinEslesmesi(val blok: Int, val bas: Int, val son: Int)

/**
 * Okuma metni içinde arama (masaüstü Ctrl+F). Büyük-küçük harfe ve Arapça
 * harekeye duyarsızdır: "الرحمن" araması harekeli "الرَّحْمَٰنِ" metnini de bulur.
 * Saf işlevdir; arayüzden bağımsız birim testle sınanır.
 */
object MetinArayici {
    /** Eşleşmede yok sayılan işaretler: hareke, şedde, sükun, üstün elif, tatvil ve birleşen aksanlar (şapka). */
    fun yokSayilirMi(c: Char): Boolean =
        c in 'ً'..'ٟ' || c == 'ٰ' || c == 'ـ' || c in 'ۖ'..'ۭ' || c in '\u0300'..'\u036F'

    /**
     * Karşılaştırma biçimi: küçük harf, şapkalı ünlüler sade (â→a, î→i,
     * û→u, ê→e, ô→o), Türkçe ı/İ ile i aynı sayılır (Python text_utils).
     */
    fun katla(c: Char): Char = when (c) {
        'â', 'Â', 'à', 'á', 'ä', 'À', 'Á', 'Ä' -> 'a'
        'î', 'Î', 'ì', 'í', 'ï', 'Ì', 'Í', 'Ï', 'ı', 'I', 'İ' -> 'i'
        'û', 'Û', 'ù', 'ú', 'Ù', 'Ú' -> 'u'
        'ê', 'Ê', 'è', 'é', 'È', 'É' -> 'e'
        'ô', 'Ô', 'ò', 'ó', 'Ò', 'Ó' -> 'o'
        // Arapça yazım farkları (Opus Ç10): hemzeli ve medli elifler elif,
        // elif maksure ye, te merbuta he sayılır ("احمد" "أحمد"yi bulur)
        'أ', 'إ', 'آ', 'ٱ' -> 'ا'
        'ى' -> 'ي'
        'ة' -> 'ه'
        else -> c.lowercaseChar()
    }

    /**
     * Metni yok sayılan işaretlerden ve [atlanan] aralıklardan (Arapça
     * ibarenin ardına eklenen çeviriyazı) arındırır; arınmış her karakterin
     * özgün konumu da döner.
     */
    private fun arindir(metin: String, atlanan: List<IntRange> = emptyList()): Pair<String, IntArray> {
        val sb = StringBuilder(metin.length)
        val konum = IntArray(metin.length)
        var n = 0
        var a = 0
        for (i in metin.indices) {
            while (a < atlanan.size && atlanan[a].last < i) a++
            val c = if (a < atlanan.size && i in atlanan[a]) ' ' else metin[i]
            if (yokSayilirMi(c)) continue
            // Boşluklar (atlanan çeviriyazı dahil) tek boşluğa iner: "بسم (bismi) الله" ↔ "بسم الله"
            if (c.isWhitespace()) {
                if (n == 0 || sb[n - 1] == ' ') continue
                sb.append(' ')
            } else {
                sb.append(katla(c))
            }
            konum[n++] = i
        }
        return sb.toString() to konum.copyOf(n)
    }

    /**
     * [bloklar] metinlerinde [sorgu]yu arar. [atlanan] her blok için
     * aramaya katılmayan aralıklardır (sıralı); çeviriyazı parçaları
     * böylece çok kelimeli Arapça ibarenin arasına girmez.
     */
    fun bul(bloklar: List<String>, sorgu: String, atlanan: List<List<IntRange>> = emptyList()): List<MetinEslesmesi> {
        val aranan = arindir(sorgu.trim()).first
        if (aranan.isEmpty()) return emptyList()
        val sonuc = ArrayList<MetinEslesmesi>()
        bloklar.forEachIndexed { b, metin ->
            val (arinmis, konum) = arindir(metin, atlanan.getOrNull(b).orEmpty())
            var i = 0
            while (i + aranan.length <= arinmis.length) {
                if (arinmis.regionMatches(i, aranan, 0, aranan.length)) {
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

    /**
     * Uzun paragrafta eşleşmenin görünür olması için kaydırma payı:
     * eşleşmenin satır üstü görünüm yüksekliğinin [ust] oranından aşağıdaysa,
     * öğe başından bu kadar aşağı kaydırılır; değilse 0.
     */
    fun icKaydirma(eslesmeUstu: Float, gorunumYuksekligi: Int, ust: Float = 0.3f): Int {
        val pay = gorunumYuksekligi * ust
        return if (eslesmeUstu > pay) (eslesmeUstu - pay).toInt() else 0
    }
}
