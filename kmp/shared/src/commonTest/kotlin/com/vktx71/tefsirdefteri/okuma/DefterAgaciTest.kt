package com.vktx71.tefsirdefteri.okuma

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.cekirdek.OkumaSekmesi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DefterAgaciTest {
    private val defter = Defter(ad = "Deneme")
        .ayetEkle(listOf(AyetRef(1, 1), AyetRef(1, 2), AyetRef(2, 255)))
        .tefsirEkle(listOf("A", "B"))
        .yokSay("B", 2, listOf(255))
    private val adlar = mapOf("A" to "Taberî", "B" to "Kurtubî")
    private fun ad(t: String) = adlar.getValue(t)

    @Test fun ayeteGoreKapaliAgacYalnizSureleriGosterir() {
        val s = DefterAgaci.satirlar(defter, Gruplama.AYETE_GORE, emptySet(), "", tefsirAdi = ::ad)
        assertEquals(listOf("Fâtiha", "Bakara"), s.map { it.baslik })
        assertEquals(listOf(4, 2), s.map { it.altSayisi })
    }

    @Test fun ayeteGoreAcikDugumlerYapraklariGosterir() {
        val s = DefterAgaci.satirlar(defter, Gruplama.AYETE_GORE, setOf("surah|2", "ayah|2|255"), "", tefsirAdi = ::ad)
        val yapraklar = s.filter { it.sekme != null }
        assertEquals(listOf("Taberî", "Kurtubî"), yapraklar.map { it.baslik })
        assertEquals(listOf(false, true), yapraklar.map { it.yokSayildi })
        assertEquals(OkumaSekmesi(AyetRef(2, 255), "A"), yapraklar.first().sekme)
    }

    @Test fun tefsireGoreGruplama() {
        val s = DefterAgaci.satirlar(defter, Gruplama.TEFSIRE_GORE, setOf("tafsir|A", "surah|A|1"), "", tefsirAdi = ::ad)
        assertEquals(listOf("Taberî", "Fâtiha", "Fâtiha 1", "Fâtiha 2", "Bakara", "Kurtubî"), s.map { it.baslik })
    }

    @Test fun aramaEslesenleriAcarakGosterir() {
        val ayet = DefterAgaci.satirlar(defter, Gruplama.AYETE_GORE, emptySet(), "2:255", tefsirAdi = ::ad)
        assertEquals(2, ayet.count { it.sekme != null })
        assertTrue(ayet.all { it.sekme == null || it.sekme.ayet == AyetRef(2, 255) })
        val tefsir = DefterAgaci.satirlar(defter, Gruplama.AYETE_GORE, emptySet(), "kurtubi", tefsirAdi = ::ad)
        assertEquals(3, tefsir.count { it.sekme != null })
        assertTrue(DefterAgaci.satirlar(defter, Gruplama.AYETE_GORE, emptySet(), "yokboyle", tefsirAdi = ::ad).isEmpty())
    }

    @Test fun okumaSirasiGruplamayaGore() {
        val t = DefterAgaci.okumaSirasi(defter, Gruplama.TEFSIRE_GORE)
        assertEquals(OkumaSekmesi(AyetRef(1, 1), "A"), t[0])
        assertEquals(OkumaSekmesi(AyetRef(1, 2), "A"), t[1])
        val a = DefterAgaci.okumaSirasi(defter, Gruplama.AYETE_GORE)
        assertEquals(OkumaSekmesi(AyetRef(1, 1), "B"), a[1])
        assertEquals(6, a.size)
    }

    @Test fun ayetOzeti() {
        assertEquals(listOf(1..3, 5..5, 7..8), AyetOzeti.araliklar(listOf(8, 1, 2, 3, 5, 7)))
        assertEquals("Fâtiha; Bakara 1-5, 255", AyetOzeti.ozetle((1..7).map { AyetRef(1, it) } + (1..5).map { AyetRef(2, it) } + AyetRef(2, 255)))
    }
}
