package com.vktx71.tefsirdefteri.okuma

import com.vktx71.tefsirdefteri.ui.defter.MetinArayici
import com.vktx71.tefsirdefteri.ui.defter.MetinEslesmesi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MetinAramaTest {
    @Test fun bosSorguEslesmez() {
        assertTrue(MetinArayici.bul(listOf("rahmet"), "  ").isEmpty())
    }

    @Test fun harfDuyarsizVeBloklaraYayilir() {
        val e = MetinArayici.bul(listOf("Rahmet ve rahmet", "yok", "RAHMET"), "rahmet")
        assertEquals(listOf(MetinEslesmesi(0, 0, 6), MetinEslesmesi(0, 10, 16), MetinEslesmesi(2, 0, 6)), e)
    }

    @Test fun ustUsteBinmez() {
        assertEquals(2, MetinArayici.bul(listOf("aaaa"), "aa").size)
    }

    @Test fun arapcaHarekeYokSayilir() {
        val metin = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ"
        val e = MetinArayici.bul(listOf(metin), "الرحمن")
        assertEquals(1, e.size)
        // Vurgu kelimenin son harekesine kadar uzanır
        assertEquals("الرَّحْمَٰنِ", metin.substring(e[0].bas, e[0].son))
        // Harekeli sorgu da harekesiz metni bulur
        assertEquals(1, MetinArayici.bul(listOf("الرحمن"), "الرَّحْمَٰنِ").size)
    }

    @Test fun komsuDoner() {
        assertEquals(0, MetinArayici.komsu(2, 3, 1))
        assertEquals(2, MetinArayici.komsu(0, 3, -1))
        assertEquals(0, MetinArayici.komsu(0, 0, 1))
    }

    /** Opus Ç10: elif-hemze, elif maksure ve te merbuta yazım farkları eşlenir. */
    @Test fun arapcaYazimFarklariEslenir() {
        val bloklar = listOf("قال أحمد: إن الصلاة على الهدى")
        kotlin.test.assertEquals(1, com.vktx71.tefsirdefteri.ui.defter.MetinArayici.bul(bloklar, "احمد").size)
        kotlin.test.assertEquals(1, com.vktx71.tefsirdefteri.ui.defter.MetinArayici.bul(bloklar, "الصلاه").size)
        kotlin.test.assertEquals(1, com.vktx71.tefsirdefteri.ui.defter.MetinArayici.bul(bloklar, "الهدي").size)
        kotlin.test.assertEquals(1, com.vktx71.tefsirdefteri.ui.defter.MetinArayici.bul(bloklar, "ان").count { it.bas == bloklar[0].indexOf("إن") })
    }
}
