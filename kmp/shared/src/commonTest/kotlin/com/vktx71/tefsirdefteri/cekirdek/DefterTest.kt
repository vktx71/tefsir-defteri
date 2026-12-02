package com.vktx71.tefsirdefteri.cekirdek

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class DefterTest {
    @Test fun ayetEklemeSiralarVeGecersizleriAtar() {
        val d = Defter().ayetEkle(listOf(AyetRef(2, 255), AyetRef(1, 1), AyetRef(1, 9), AyetRef(2, 255), AyetRef(0, 1)))
        assertEquals(listOf(AyetRef(1, 1), AyetRef(2, 255)), d.ayetler)
        assertEquals(listOf(AyetRef(2, 255)), d.ayetCikar(listOf(AyetRef(1, 1))).ayetler)
    }

    @Test fun tefsirEklemeVeCikarma() {
        val d = Defter().tefsirEkle(listOf("a", "b", "a", " "))
        assertEquals(listOf("a", "b"), d.tefsirler)
        assertEquals(listOf("a", "b"), d.tefsirSirasi)
        val y = d.yokSay("a", 1, listOf(1)).tefsirCikar(listOf("a"))
        assertEquals(listOf("b"), y.tefsirler)
        assertEquals(listOf("b"), y.tefsirSirasi)
        assertTrue(y.yokSayilanlar.isEmpty())
    }

    @Test fun tefsirSirasi() {
        val d = Defter().tefsirEkle(listOf("a", "b", "c"))
        assertEquals(listOf("c", "a", "b"), d.tefsirSirasiniAyarla(listOf("c", "x", "a", "c")).tefsirSirasi)
    }

    @Test fun ayetYokSayma() {
        var d = Defter().yokSay("a", 2, listOf(5, 3, 3, 999))
        assertEquals(SureYokSayma.Ayetler(setOf(3, 5)), d.yokSayilanlar["a"]!![2])
        assertTrue(d.yokSayildiMi("a", 2, 3))
        assertFalse(d.yokSayildiMi("a", 2, 4))
        assertFalse(d.yokSayildiMi("b", 2, 3))
        d = d.yokSay("a", 2, listOf(4))
        assertEquals(SureYokSayma.Ayetler(setOf(3, 4, 5)), d.yokSayilanlar["a"]!![2])
        d = d.yokSaymayiKaldir("a", 2, listOf(3, 4, 5))
        assertTrue(d.yokSayilanlar.isEmpty(), "boş kayıt temizlenmeli")
        // Geçersiz girdiler değişiklik yapmaz
        val bos = Defter()
        assertSame(bos, bos.yokSay("a", 115, listOf(1)))
        assertSame(bos, bos.yokSay("a", 1, listOf(9)))
        assertSame(bos, bos.yokSay("", 1, listOf(1)))
    }

    @Test fun sureYokSayma() {
        var d = Defter().sureyiYokSay("a", 1)
        assertTrue((1..7).all { d.yokSayildiMi("a", 1, it) })
        // Tüm sure yok sayılmışken ayet eklemek değiştirmez
        assertSame(d, d.yokSay("a", 1, listOf(2)))
        // Tek ayet geri alınınca kalanlar açık liste olur
        d = d.yokSaymayiKaldir("a", 1, listOf(2))
        assertEquals(SureYokSayma.Ayetler(setOf(1, 3, 4, 5, 6, 7)), d.yokSayilanlar["a"]!![1])
        assertFalse(d.yokSayildiMi("a", 1, 2))
        d = d.yokSaymayiKaldir("a", 1)
        assertTrue(d.yokSayilanlar.isEmpty())
    }

    @Test fun yonlendirmeler() {
        var d = Defter().yonlendirmeyiYokSay("k1").yonlendirmeyiYokSay("k1")
        assertEquals(listOf("k1"), d.yokSayilanYonlendirmeler)
        assertTrue(d.yonlendirmeYokSayildiMi("k1"))
        d = d.yonlendirmeyiYokSay("k1", yokSay = false)
        assertTrue(d.yokSayilanYonlendirmeler.isEmpty())

        d = d.yonlendirmeKelimesiAyarla("001", "  bkz ").yonlendirmeKelimesiAyarla("002", "")
        assertEquals(mapOf("001" to "bkz", "002" to ""), d.yonlendirmeKelimeleri)
        assertEquals(mapOf("002" to ""), d.yonlendirmeKelimesiAyarla("001", null).yonlendirmeKelimeleri)

        val ayetli = Defter().ayetEkle(listOf(AyetRef(2, 255))).yonlendirmeyiYokSay("y2")
        val bulunan = listOf(
            Yonlendirme("y1", AyetRef(2, 255)), // defterde var
            Yonlendirme("y2", AyetRef(3, 2)),   // yok sayılmış
            Yonlendirme("y3", AyetRef(3, 3)),   // çözülmemiş
        )
        assertEquals(1, ayetli.cozulmemisYonlendirmeSayisi(bulunan))
    }
}
