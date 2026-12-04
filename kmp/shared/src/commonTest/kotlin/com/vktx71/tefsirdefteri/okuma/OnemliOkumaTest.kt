package com.vktx71.tefsirdefteri.okuma

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.cekirdek.OkumaSekmesi
import com.vktx71.tefsirdefteri.ui.defter.MetinArayici
import com.vktx71.tefsirdefteri.ui.defter.ceviriAraliklari
import com.vktx71.tefsirdefteri.ui.secim.tefsirTamAdi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Bölüm 3 Önemli maddeleri: 31, 32, 36, 38, 40, 41, 42. */
class OnemliOkumaTest {
    private fun bloklar(html: String) = OkumaBicimleyici.donustur(html, "tr", false)

    // --- Madde 31 ---
    @Test fun siraliListeNumaralanirVeStartTypeValueUygulanir() {
        val b = bloklar("<ol start=\"3\"><li>Üç</li><li>Dört</li><li value=\"10\">On</li><li>OnBir</li></ol>")
        assertEquals(listOf("3.", "4.", "10.", "11."), b.map { it.madde })
        assertEquals("3. Üç", b[0].duzMetin)
        val roma = bloklar("<ol type=\"i\"><li>a</li><li>b</li></ol><ol type=\"A\"><li>x</li><li>y</li></ol>")
        assertEquals(listOf("i.", "ii.", "A.", "B."), roma.map { it.madde })
    }

    @Test fun icIceListeGirintiAlirVeParagrafliOgeSifirlanmaz() {
        val b = bloklar("<ul><li><p>Dış</p><ul><li>İç</li></ul></li></ul><blockquote><p>Alıntı</p></blockquote>")
        val dis = b.first { "Dış" in it.duzMetin }
        val ic = b.first { "İç" in it.duzMetin }
        assertEquals(BlokTuru.LISTE, dis.tur)
        assertEquals("•", dis.madde)
        assertTrue(ic.girinti > dis.girinti)
        assertEquals("◦", ic.madde)
        val alinti = b.first { "Alıntı" in it.duzMetin }
        assertEquals(BlokTuru.ALINTI, alinti.tur)
        assertTrue(alinti.girinti >= 1)
    }

    // --- Madde 32 ---
    @Test fun cizgiGorselUstSimgeVeSayfaIciBaglanti() {
        val png = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg=="
        val b = bloklar(
            "<p>Metin<sup><a href=\"#dn1\">1</a></sup> H<sub>2</sub>O</p><hr/>" +
                "<img src=\"data:image/png;base64,$png\" alt=\"Hat\"/><p id=\"dn1\">Dipnot</p>",
        )
        val ilk = b.first()
        val ust = ilk.parcalar.first { it.metin == "1" }
        assertTrue(ust.ust)
        assertEquals("dn1", ust.baglanti)
        assertTrue(ilk.parcalar.first { it.metin == "2" }.alt)
        assertTrue(b.any { it.tur == BlokTuru.CIZGI })
        val gorsel = b.first { it.tur == BlokTuru.GORSEL }
        assertEquals("Hat", gorsel.gorselAlt)
        assertNotNull(gorsel.gorsel)
        assertTrue("dn1" in b.last().capalar)
    }

    @Test fun sayiIsaretleri() {
        assertEquals("iv", OkumaBicimleyici.sayiIsareti(4, "i"))
        assertEquals("AA", OkumaBicimleyici.sayiIsareti(27, "A"))
        assertEquals("7", OkumaBicimleyici.sayiIsareti(7, ""))
    }

    // --- Madde 36 ---
    @Test fun sapkaliUnlulerSadelesir() {
        assertEquals(1, MetinArayici.bul(listOf("Kur'ân ve hadîs"), "KUR'AN").size)
        assertEquals(1, MetinArayici.bul(listOf("Kur'ân ve hadîs"), "hadis").size)
    }

    @Test fun ceviriYaziAtlanincaCokKelimeliArapcaBulunur() {
        val b = OkumaBlogu(
            listOf(
                OkumaParcasi("بسم", arapca = true),
                OkumaParcasi(" (bismi) ", ceviriYazi = true),
                OkumaParcasi("الله", arapca = true),
            ),
            BlokTuru.PARAGRAF, false,
        )
        assertTrue(MetinArayici.bul(listOf(b.duzMetin), "بسم الله").isEmpty())
        val e = MetinArayici.bul(listOf(b.duzMetin), "بسم الله", listOf(ceviriAraliklari(b)))
        assertEquals(1, e.size)
        assertEquals(0, e[0].bas)
        assertEquals(b.duzMetin.length, e[0].son)
    }

    @Test fun uzunParagraftaIcKaydirma() {
        assertEquals(0, MetinArayici.icKaydirma(100f, 1000))
        assertEquals(700, MetinArayici.icKaydirma(1000f, 1000))
    }

    // --- Madde 38 ---
    @Test fun tefsirTamAdiMezhepVeKaynakIcerir() {
        assertEquals("Celâleyn (Eş'arî, Şâfiî) (Altafsir)", tefsirTamAdi("Celâleyn", "Eş'arî, Şâfiî", "Altafsir"))
        assertEquals("Ad", tefsirTamAdi("Ad", "", null))
    }

    // --- Madde 40 ---
    @Test fun acikDalAnahtarlariPythonBiciminde() {
        assertEquals("surah|2", DefterAgaci.eskiAnahtariCevir("s/2"))
        assertEquals("ayah|2|255", DefterAgaci.eskiAnahtariCevir("a/2:255"))
        assertEquals("tafsir|ibn-kesir", DefterAgaci.eskiAnahtariCevir("t/ibn-kesir"))
        assertEquals("surah|ibn-kesir|2", DefterAgaci.eskiAnahtariCevir("t/ibn-kesir/s/2"))
        assertEquals("surah|2", DefterAgaci.eskiAnahtariCevir("surah|2"))
    }

    @Test fun varsayilanIlkDalHerIkiGruplamadaAcik() {
        val d = Defter(ad = "D").ayetEkle(listOf(AyetRef(2, 255), AyetRef(3, 1))).tefsirEkle(listOf("A", "B"))
        val acik = DefterAgaci.ilkAcikDugumler(d)
        val tefsireGore = DefterAgaci.satirlar(d, Gruplama.TEFSIRE_GORE, acik, "") { it }
        assertTrue(tefsireGore.any { it.sekme == OkumaSekmesi(AyetRef(2, 255), "A") })
        val ayeteGore = DefterAgaci.satirlar(d, Gruplama.AYETE_GORE, acik, "") { it }
        assertTrue(ayeteGore.any { it.sekme == OkumaSekmesi(AyetRef(2, 255), "A") })
    }

    // --- Madde 41 ---
    @Test fun yokSayilanlarAgactanVeOkumaSirasindanGizlenir() {
        val d = Defter(ad = "D").ayetEkle(listOf(AyetRef(1, 1), AyetRef(1, 2), AyetRef(1, 3))).tefsirEkle(listOf("A"))
            .yokSay("A", 1, listOf(2))
        val acik = DefterAgaci.ilkAcikDugumler(d)
        val gizli = DefterAgaci.satirlar(d, Gruplama.TEFSIRE_GORE, acik, "", yokSayilanlariGoster = false) { it }
        assertFalse(gizli.any { it.sekme?.ayet == AyetRef(1, 2) })
        val acikHepsi = DefterAgaci.satirlar(d, Gruplama.TEFSIRE_GORE, acik, "") { it }
        assertTrue(acikHepsi.any { it.sekme?.ayet == AyetRef(1, 2) && it.yokSayildi })

        val sira = DefterAgaci.okumaSirasi(d)
        val atla: (OkumaSekmesi) -> Boolean = { d.yokSayildiMi(it.tefsir, it.ayet.sure, it.ayet.ayet) }
        assertEquals(2, DefterAgaci.komsuIndeksi(sira, 0, 1, atla))
        assertEquals(0, DefterAgaci.komsuIndeksi(sira, 2, -1, atla))
        assertNull(DefterAgaci.komsuIndeksi(sira, 2, 1, atla))
        var p = PanelDuzeni().sekmeAc(sira[0])
        p = p.komsuyaGec(0, sira, 1, atla)
        assertEquals(AyetRef(1, 3), p.paneller[0].etkinSekme?.ayet)
    }

    @Test fun normalTiklamaEtkinSekmedeAcar() {
        fun s(a: Int) = OkumaSekmesi(AyetRef(1, a), "A")
        var d = PanelDuzeni().etkinSekmedeAc(s(1))
        assertEquals(1, d.paneller[0].sekmeler.size)
        d = d.etkinSekmedeAc(s(2))
        assertEquals(listOf(s(2)), d.paneller[0].sekmeler.map { it.copy(etkin = false) })
        d = d.sekmeAc(s(3)).etkinSekmedeAc(s(2))
        assertEquals(2, d.paneller[0].sekmeler.size)
        assertEquals(0, d.paneller[0].etkin)
    }

    // --- Madde 42 ---
    @Test fun sekmeSirasiVePanellerArasiTasima() {
        fun s(a: Int) = OkumaSekmesi(AyetRef(1, a), "A")
        var d = PanelDuzeni().sekmeAc(s(1)).sekmeAc(s(2)).sekmeAc(s(3))
        d = d.sekmeyiKaydir(0, 2, -1)
        assertEquals(listOf(1, 3, 2), d.paneller[0].sekmeler.map { it.ayet.ayet })
        assertEquals(1, d.paneller[0].etkin)
        d = d.panelEkle().panelSec(0)
        d = d.sekmeyiPaneleTasi(0, 0, 1)
        assertEquals(listOf(3, 2), d.paneller[0].sekmeler.map { it.ayet.ayet })
        assertEquals(listOf(1), d.paneller[1].sekmeler.map { it.ayet.ayet })
        assertEquals(1, d.etkinPanel)
    }
}
