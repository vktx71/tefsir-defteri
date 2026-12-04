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
        val d = defter.copy(arayuzDurumu = durum.arayuzDurumuna(defter.arayuzDurumu, listOf("surah|1", "ayah|1|1")))
        val geri = DefterJson.coz(DefterJson.yaz(d)).defter
        assertEquals(listOf("surah|1", "ayah|1|1"), geri.arayuzDurumu.acikDugumler)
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

    @Test fun degismeyenDurumMasaustuPanelleriniKorur() {
        // Masaüstü: üç panel, ikinci panelde iki sekme, panel ölçeği ve etkin panel
        val masaustu = ArayuzDurumu(
            paneller = listOf(
                Panel("panel-1", sekmeler = listOf(a.copy(etkin = true)), olcek = 1.3f),
                Panel("panel-2", PanelYonu.DIKEY, listOf(b, c.copy(etkin = true))),
                Panel("panel-3", sekmeler = listOf(b.copy(etkin = true))),
            ),
            etkinPanel = 2,
        )
        val o = OkumaDurumu.coz(masaustu, defter)
        // Android hiçbir şeye dokunmadan kaydederse yalnız açık düğümler değişir
        val ayni = o.arayuzDurumuna(masaustu, listOf("surah|1"), defter)
        assertEquals(masaustu.paneller, ayni.paneller)
        assertEquals(2, ayni.etkinPanel)
        assertEquals(listOf("surah|1"), ayni.acikDugumler)
    }

    @Test fun degisenDurumdaFazlaPanellerKapananSekmelerleSinirliKalir() {
        val masaustu = ArayuzDurumu(
            paneller = listOf(
                Panel("panel-1", sekmeler = listOf(a.copy(etkin = true)), olcek = 1.3f),
                Panel("panel-2", sekmeler = listOf(b, c.copy(etkin = true))),
                Panel("panel-3", sekmeler = listOf(b.copy(etkin = true))),
            ),
            etkinPanel = 1,
        )
        val o = OkumaDurumu.coz(masaustu, defter)
        // Android'de c sekmesi kapatıldı (bölme b ile sürüyor)
        val yeni = OkumaDurumu(o.sekmeler.filter { it != c }, etkin = 0, ikinci = 1).arayuzDurumuna(masaustu, emptyList(), defter)
        assertEquals(3, yeni.paneller.size)
        assertEquals(1.3f, yeni.paneller[0].olcek)
        assertEquals(listOf(b.copy(etkin = true)), yeni.paneller[1].sekmeler)
        assertEquals(listOf(b.copy(etkin = true)), yeni.paneller[2].sekmeler)
        assertEquals(1, yeni.etkinPanel)
        // Bölme kapatılınca ikinci panel kalkar, sekmeler ilk panelde kalır
        val tek = OkumaDurumu(listOf(a, b), etkin = 0, ikinci = null).arayuzDurumuna(masaustu, emptyList(), defter)
        assertTrue(tek.paneller.none { it.kimlik == "panel-2" })
        assertEquals(listOf(a, b), tek.paneller[0].sekmeler.map { it.copy(etkin = false) })
    }
}
