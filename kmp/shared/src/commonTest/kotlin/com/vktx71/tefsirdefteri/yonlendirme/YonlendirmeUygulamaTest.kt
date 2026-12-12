package com.vktx71.tefsirdefteri.yonlendirme

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.SureYokSayma
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class YonlendirmeUygulamaTest {
    private val tefsirler = listOf("A", "B", "C")
    private val defter = Defter(ayetler = listOf(AyetRef(2, 1)), tefsirler = tefsirler, tefsirSirasi = tefsirler)

    private fun atif(tefsir: String, hedef: Int, n: Int = 1, supheli: Boolean = false) = BulunanYonlendirme(
        kaynak = "001", tefsir = tefsir, tefsirAdi = tefsir, sure = 2, ayet = 1, hedefAyet = hedef,
        defterdeMi = false, kimlik = "$tefsir/2:1->$hedef#$n",
        supheSebebi = if (supheli) SupheSebebi.KITAP_ADI else null,
    )

    @Test fun tekEklemeYalnizAtifVerenTefsirdeGorunur() {
        val r = atif("B", 5)
        val d = defter.yonlendirmeAyetiniEkle(r)
        assertTrue(AyetRef(2, 5) in d.ayetler)
        assertTrue(d.yokSayildiMi("A", 2, 5))
        assertFalse(d.yokSayildiMi("B", 2, 5))
        assertTrue(d.yokSayildiMi("C", 2, 5))
        assertTrue(d.yonlendirmeGorunurMu(r))
        assertFalse(d.yonlendirmeGorunurMu(atif("A", 5)))
    }

    @Test fun kaldirmaYokSaymaKayitlariniTemizler() {
        val r = atif("B", 5)
        val d = defter.yonlendirmeAyetiniEkle(r).yonlendirmeAyetiniKaldir(r)
        assertFalse(AyetRef(2, 5) in d.ayetler)
        assertTrue(d.yokSayilanlar.isEmpty())
        // Değiştir düğmesi iki yönde çalışır
        assertEquals(defter.yonlendirmeAyetiniEkle(r), defter.yonlendirmeAyetiniDegistir(r))
        assertEquals(d, defter.yonlendirmeAyetiniDegistir(r).yonlendirmeAyetiniDegistir(r))
    }

    @Test fun topluUygulamaGruplarVeSupheliyiAtlar() {
        val atiflar = listOf(atif("A", 5), atif("B", 5), atif("C", 7, supheli = true), atif("C", 1))
        val s = defter.yonlendirmeleriUygula(atiflar)
        val d = s.defter
        assertEquals(listOf(AyetRef(2, 5)), s.eklenenAyetler)
        assertEquals(listOf("C/2:1->7#1"), s.atlananSupheliler.map { it.kimlik })
        assertFalse(d.yokSayildiMi("A", 2, 5))
        assertFalse(d.yokSayildiMi("B", 2, 5))
        assertTrue(d.yokSayildiMi("C", 2, 5))
        assertFalse(AyetRef(2, 7) in d.ayetler)
        // Defterde zaten olan ayete (2:1) dokunulmaz
        assertFalse(d.yokSayildiMi("A", 2, 1))
    }

    @Test fun seciliSupheliEklenirVeOncekiYokSaymaKalkar() {
        // Önceki koşuda A'nın atfıyla eklenmiş: B'de yok sayılı
        val once = defter.yonlendirmeAyetiniEkle(atif("A", 5))
        assertTrue(once.yokSayildiMi("B", 2, 5))
        val s = once.yonlendirmeleriUygula(emptyList(), secilenler = listOf(atif("A", 5), atif("B", 5), atif("C", 9, supheli = true)))
        assertEquals(listOf("A/2:1->5#1"), s.zatenGorunenler.map { it.kimlik })
        assertFalse(s.defter.yokSayildiMi("B", 2, 5))
        assertTrue(s.defter.yokSayildiMi("C", 2, 5))
        assertTrue(AyetRef(2, 9) in s.defter.ayetler)
        // A 5'in atfını zaten veriyor; yalnız C'nin yeni eklenen 9'u A'da yok sayılır
        assertEquals(SureYokSayma.Ayetler(sortedSetOf(9)), s.defter.yokSayilanlar["A"]!![2])
        assertFalse(s.defter.yokSayildiMi("C", 2, 9))
    }

    @Test fun yokSayilanAtifUygulanmazVeSayilmaz() {
        val r = atif("A", 5)
        val d = defter.yonlendirmeYokSaymayiDegistir(r)
        assertTrue(d.yonlendirmeYokSayildiMi(r.kimlik))
        assertTrue(d.yonlendirmeleriUygula(listOf(r)).eklenenAyetler.isEmpty())
        assertEquals(1, d.yonlendirmeleriUygula(listOf(r), yokSayilanlariDahilEt = true).eklenenAyetler.size)
        assertEquals(0, d.cozulmemisYonlendirmeSayisi(listOf(r)))
        assertEquals(1, defter.cozulmemisYonlendirmeSayisi(listOf(r)))
        assertTrue(d.yokSayilmayanYonlendirmeler(listOf(r)).isEmpty())
        assertFalse(d.yonlendirmeYokSaymayiDegistir(r).yonlendirmeYokSayildiMi(r.kimlik))
    }

    @Test fun kaynakAyetGizlemeYalnizAtifVerenTefsirdeVeGeriAlinir() {
        val r = atif("B", 5)
        assertFalse(AyetRef(2, 5) in defter.ayetler)
        val d = defter.kaynakAyetGizlemeyiDegistir(r)
        assertTrue(d.kaynakAyetGizliMi(r))
        assertTrue(d.yokSayildiMi("B", 2, 1))
        assertFalse(d.yokSayildiMi("A", 2, 1))
        assertFalse(d.yonlendirmeYokSayildiMi(r.kimlik))
        assertEquals(defter.ayetler, d.ayetler)
        val geri = d.kaynakAyetGizlemeyiDegistir(r)
        assertFalse(geri.kaynakAyetGizliMi(r))
        assertTrue(geri.yokSayilanlar.isEmpty())
    }
}
