package com.vktx71.tefsirdefteri.cekirdek

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OkumaDurumuTest {
    private val a = OkumaSekmesi(AyetRef(1, 1), "001-001")
    private val b = OkumaSekmesi(AyetRef(1, 2), "001-001")
    private val c = OkumaSekmesi(AyetRef(1, 1), "001-002")
    private val defter = Defter().ayetEkle(listOf(AyetRef(1, 1), AyetRef(1, 2))).tefsirEkle(listOf("001-001", "001-002"))

    @Test
    fun jsonUzerindenGidipGelir() {
        val durum = OkumaDurumu(listOf(a, b, c), etkin = 1, ikinci = 2)
        val d = defter.copy(arayuzDurumu = durum.arayuzDurumuna(defter.arayuzDurumu, listOf("s/1", "a/1:1")))
        val geri = DefterJson.coz(DefterJson.yaz(d)).defter
        assertEquals(listOf("s/1", "a/1:1"), geri.arayuzDurumu.acikDugumler)
        val o = OkumaDurumu.coz(geri.arayuzDurumu, geri)
        assertEquals(listOf(a, b, c), o.sekmeler)
        assertEquals(1, o.etkin)
        assertEquals(2, o.ikinci)
    }

    @Test
    fun bolmesizVeBosDurum() {
        val ad = OkumaDurumu(listOf(a, b), etkin = 0).arayuzDurumuna(ArayuzDurumu(), emptyList())
        assertEquals(1, ad.paneller.size)
        assertNull(OkumaDurumu.coz(ad).ikinci)
        assertTrue(OkumaDurumu().arayuzDurumuna(ArayuzDurumu(), emptyList()).paneller.isEmpty())
    }

    @Test
    fun deftedeOlmayanSekmelerAtilir() {
        val ad = OkumaDurumu(listOf(a, b, c), etkin = 2).arayuzDurumuna(ArayuzDurumu(), emptyList())
        val o = OkumaDurumu.coz(ad, defter.tefsirCikar(listOf("001-002")))
        assertEquals(listOf(a, b), o.sekmeler)
        assertEquals(0, o.etkin)
    }
}
