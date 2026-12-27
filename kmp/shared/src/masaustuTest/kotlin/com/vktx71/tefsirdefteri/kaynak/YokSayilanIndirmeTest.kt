package com.vktx71.tefsirdefteri.kaynak

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.yonlendirme.BulunanYonlendirme
import com.vktx71.tefsirdefteri.yonlendirme.yonlendirmeAyetiniDegistir
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem

/** Yok sayılan (tefsir, ayet) çiftleri eksik sayımına ve eksik indirmeye girmez. */
class YokSayilanIndirmeTest {
    private val k = TefsirKaynaklari(FakeFileSystem(), "/onbellek".toPath(), "/ayar".toPath(), masaustuKatalogu(), SahteAg(), { null })
    private val tefsirler = k.katalog.tefsirler.keys.sorted().take(3)
    private val temel = Defter(ad = "d").ayetEkle((12..13).map { AyetRef(23, it) }).tefsirEkle(tefsirler)

    private fun ciftler(d: Defter) = k.indirmeListesi(d).map { it.tefsir to it.ayet }.toSet()

    @Test fun atiflaEklenenAyetYalnizVerenTefsirdeIndirilir() {
        val r = BulunanYonlendirme(kaynak = "", tefsir = tefsirler[0], tefsirAdi = "", sure = 23, ayet = 12, hedefAyet = 14, defterdeMi = false, kimlik = "x")
        val d = temel.yonlendirmeAyetiniDegistir(r)
        val liste = k.indirmeListesi(d)
        // 2 ayet × 3 tefsir + yalnız veren tefsirde 14. ayet
        assertEquals(7, liste.size)
        assertEquals(1, liste.count { it.ayet == AyetRef(23, 14) })
        assertEquals(k.katalog.tefsir(tefsirler[0])!!.kaynakTefsirKimligi, liste.single { it.ayet == AyetRef(23, 14) }.tefsir)
        // Eski çağrı biçimi (yok saymayı bilmeyen) bütün çiftleri verir: tek satır yeniden indirme için
        assertEquals(9, k.indirmeListesi(d.ayetler, d.tefsirler).size)
    }

    @Test fun butunSureYokSayilincaOTefsirInmez() {
        val d = temel.sureyiYokSay(tefsirler[1], 23)
        assertEquals(4, k.indirmeListesi(d).size)
        assertTrue(k.indirmeListesi(d).none { it.tefsir == k.katalog.tefsir(tefsirler[1])!!.kaynakTefsirKimligi })
    }

    @Test fun yokSaymaKaldirilincaBolumYenidenListede() {
        val d = temel.yokSay(tefsirler[2], 23, listOf(13))
        assertEquals(5, k.indirmeListesi(d).size)
        val geri = d.yokSaymayiKaldir(tefsirler[2], 23, listOf(13))
        assertEquals(6, k.indirmeListesi(geri).size)
        assertEquals(ciftler(temel), ciftler(geri))
    }

    @Test fun yokSaymaYokkenSonucAyni() {
        assertEquals(k.indirmeListesi(temel.ayetler, temel.tefsirler), k.indirmeListesi(temel))
        val alt = listOf(AyetRef(23, 12))
        assertEquals(k.indirmeListesi(alt, tefsirler.take(1)), k.indirmeListesi(temel, alt, tefsirler.take(1)))
    }
}
