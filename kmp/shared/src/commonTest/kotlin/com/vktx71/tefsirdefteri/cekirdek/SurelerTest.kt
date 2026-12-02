package com.vktx71.tefsirdefteri.cekirdek

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SurelerTest {
    @Test fun yuzOnDortSureVeToplamAyet() {
        assertEquals(114, Sureler.hepsi.size)
        assertEquals(Sureler.TOPLAM_AYET, Sureler.hepsi.sumOf { it.ayetSayisi })
        Sureler.hepsi.forEachIndexed { i, s -> assertEquals(i + 1, s.no) }
    }

    @Test fun bilinenAyetSayilari() {
        assertEquals(7, Sureler.ayetSayisi(1))
        assertEquals(286, Sureler.ayetSayisi(2))
        assertEquals(200, Sureler.ayetSayisi(3))
        assertEquals(129, Sureler.ayetSayisi(9))
        assertEquals(83, Sureler.ayetSayisi(36))
        assertEquals(3, Sureler.ayetSayisi(103))
        assertEquals(6, Sureler.ayetSayisi(114))
        assertNull(Sureler.ayetSayisi(0))
        assertNull(Sureler.ayetSayisi(115))
    }

    @Test fun gecerlilik() {
        assertTrue(Sureler.gecerliMi(2, 255))
        assertTrue(Sureler.gecerliMi(2, 286))
        assertFalse(Sureler.gecerliMi(2, 287))
        assertFalse(Sureler.gecerliMi(2, 0))
        assertFalse(Sureler.gecerliMi(0, 1))
        assertFalse(Sureler.gecerliMi(115, 1))
        assertFalse(AyetRef(1, 8).gecerli)
    }

    @Test fun ayetRefSiralamaVeMetin() {
        val liste = listOf(AyetRef(2, 5), AyetRef(1, 7), AyetRef(2, 1)).sorted()
        assertEquals(listOf(AyetRef(1, 7), AyetRef(2, 1), AyetRef(2, 5)), liste)
        assertEquals("2:255", AyetRef(2, 255).toString())
        assertEquals(7, Sureler.bul(1)!!.ayetler().size)
    }

    @Test fun sadelestirme() {
        assertEquals("aliimran", aramaIcinSadelestir("Âl-i İmrân"))
        assertEquals("suara", aramaIcinSadelestir("ŞUARÂ"))
        assertEquals("muminun", aramaIcinSadelestir("Mü'minûn"))
        assertEquals("ihlas", aramaIcinSadelestir("IHLAS"))
    }

    @Test fun adlaArama() {
        assertEquals(listOf(2), Sureler.adlaAra("bakara").map { it.no })
        assertEquals(listOf(3), Sureler.adlaAra("Âl-i İmrân").map { it.no })
        assertEquals(listOf(3), Sureler.adlaAra("al-i imran").map { it.no })
        assertEquals(listOf(26), Sureler.adlaAra("Şuarâ").map { it.no })
        assertEquals(listOf(42), Sureler.adlaAra("Şura").map { it.no })
        // Tam eşleşme baş eşleşmesinden önce gelir
        assertEquals(listOf(114), Sureler.adlaAra("Nas").map { it.no })
        assertEquals(listOf(40), Sureler.adlaAra("mümin").map { it.no })
        assertEquals(listOf(50), Sureler.adlaAra("Kaf").map { it.no })
        // Takma adlar ve masaüstü yazımı
        assertEquals(listOf(97), Sureler.adlaAra("Kadir").map { it.no })
        assertEquals(listOf(9), Sureler.adlaAra("Tövbe").map { it.no })
        assertEquals(listOf(36), Sureler.adlaAra("Ya-Sin").map { it.no })
        // Baş eşleşmesi
        assertEquals(listOf(2), Sureler.adlaAra("bak").map { it.no })
        assertEquals(setOf(1, 35), Sureler.adlaAra("fat").map { it.no }.toSet())
        assertTrue(Sureler.adlaAra("").isEmpty())
        assertTrue(Sureler.adlaAra("xyz").isEmpty())
    }
}
