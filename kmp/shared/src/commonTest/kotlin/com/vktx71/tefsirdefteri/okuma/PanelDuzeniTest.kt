package com.vktx71.tefsirdefteri.okuma

import com.vktx71.tefsirdefteri.cekirdek.ArayuzDurumu
import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.DefterJson
import com.vktx71.tefsirdefteri.cekirdek.OkumaSekmesi
import com.vktx71.tefsirdefteri.cekirdek.Panel
import com.vktx71.tefsirdefteri.cekirdek.PanelYonu
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Masaüstü okuma alanı: çok panel, her panelde çok sekme. */
class PanelDuzeniTest {
    private fun s(ayet: Int, t: String = "A") = OkumaSekmesi(AyetRef(1, ayet), t)

    @Test fun agactanAcilanBolumYalnizEtkinPanelinSekmesiOlur() {
        var d = PanelDuzeni().sekmeAc(s(1)).sekmeAc(s(2))
        d = d.panelEkle()
        assertEquals(2, d.paneller.size)
        assertEquals(1, d.etkinPanel)
        d = d.sekmeAc(s(3)).sekmeAc(s(4))
        assertEquals(listOf(s(1), s(2)), d.paneller[0].sekmeler)
        assertEquals(listOf(s(3), s(4)), d.paneller[1].sekmeler)
        assertEquals(1, d.paneller[1].etkin)
    }

    @Test fun ayniBolumAyniPaneldeIkinciKezAcilmazSecilir() {
        val d = PanelDuzeni().sekmeAc(s(1)).sekmeAc(s(2)).sekmeAc(s(1))
        assertEquals(2, d.aktif.sekmeler.size)
        assertEquals(0, d.aktif.etkin)
    }

    @Test fun ayniBolumFarkliPanellerdeAyriAyriAcilabilir() {
        val d = PanelDuzeni().sekmeAc(s(1)).panelEkle().sekmeAc(s(1))
        assertEquals(listOf(s(1)), d.paneller[0].sekmeler)
        assertEquals(listOf(s(1)), d.paneller[1].sekmeler)
    }

    @Test fun sekmeKapatmaEtkinSekmeyiKaydirir() {
        var d = PanelDuzeni().sekmeAc(s(1)).sekmeAc(s(2)).sekmeAc(s(3))
        d = d.sekmeSec(0, 1).etkinSekmeyiKapat()
        assertEquals(listOf(s(1), s(3)), d.aktif.sekmeler)
        assertEquals(0, d.aktif.etkin)
        d = d.sekmeSec(0, 1).sekmeKapat(0, 0)
        assertEquals(listOf(s(3)), d.aktif.sekmeler)
        assertEquals(0, d.aktif.etkin)
        d = d.etkinSekmeyiKapat()
        assertTrue(d.aktif.sekmeler.isEmpty())
        assertNull(d.aktif.etkinSekme)
    }

    @Test fun ctrlTabSekmelerdeDongusel() {
        var d = PanelDuzeni().sekmeAc(s(1)).sekmeAc(s(2)).sekmeAc(s(3))
        assertEquals(2, d.aktif.etkin)
        d = d.sonrakiSekme(1)
        assertEquals(0, d.aktif.etkin)
        d = d.sonrakiSekme(-1)
        assertEquals(2, d.aktif.etkin)
    }

    @Test fun f6PanellerArasindaDongusel() {
        var d = PanelDuzeni().panelEkle().panelEkle()
        assertEquals(2, d.etkinPanel)
        d = d.sonrakiPanel()
        assertEquals(0, d.etkinPanel)
        d = d.sonrakiPanel(-1)
        assertEquals(2, d.etkinPanel)
    }

    @Test fun panelSiniriVeSonPanelKapanmaz() {
        var d = PanelDuzeni()
        repeat(10) { d = d.panelEkle() }
        assertEquals(PanelDuzeni.EN_COK_PANEL, d.paneller.size)
        assertFalse(d.panelEklenebilir)
        repeat(10) { d = d.panelKapat() }
        assertEquals(1, d.paneller.size)
        d = d.sekmeAc(s(1)).panelKapat()
        assertEquals(1, d.paneller.size)
        assertTrue(d.aktif.sekmeler.isEmpty())
    }

    @Test fun ortadakiPanelKapanincaEtkinPanelKorunur() {
        var d = PanelDuzeni().panelEkle().panelEkle()
        val ucuncu = d.paneller[2].kimlik
        d = d.panelKapat(1)
        assertEquals(2, d.paneller.size)
        assertEquals(ucuncu, d.aktif.kimlik)
        assertEquals(d.paneller.map { it.kimlik }.toSet().size, d.paneller.size)
    }

    @Test fun komsuyaGecmeAyniSekmedeOlur() {
        val sira = listOf(s(1), s(2), s(3))
        var d = PanelDuzeni().sekmeAc(s(1))
        assertFalse(d.komsuVarMi(0, sira, -1))
        assertTrue(d.komsuVarMi(0, sira, 1))
        d = d.komsuyaGec(0, sira, 1)
        assertEquals(listOf(s(2)), d.aktif.sekmeler)
        d = d.sekmeAc(s(3)).sekmeSec(0, 0).komsuyaGec(0, sira, 1)
        // Komşu zaten açık: yeni sekme açılmaz, o seçilir
        assertEquals(listOf(s(2), s(3)), d.aktif.sekmeler)
        assertEquals(1, d.aktif.etkin)
    }

    @Test fun panelOlcegiBagimsizVeSinirli() {
        var d = PanelDuzeni().panelEkle()
        d = d.olcekDegistir(1, 1).olcekDegistir(1, 1)
        assertEquals(1.2f, d.paneller[1].olcek)
        assertEquals(1f, d.paneller[0].olcek)
        repeat(30) { d = d.olcekDegistir(0, -1) }
        assertEquals(PanelDuzeni.EN_KUCUK_OLCEK, d.paneller[0].olcek)
    }

    @Test fun arayuzDurumunaYazilipGeriOkunur() {
        val d = PanelDuzeni().sekmeAc(s(1)).sekmeAc(s(2)).sekmeSec(0, 0)
            .panelEkle().sekmeAc(s(3, "B")).yonDegistir(PanelYonu.DIKEY)
        val a = d.arayuzDurumuna(listOf("surah|1"))
        assertEquals(2, a.paneller.size)
        assertEquals(listOf(true, false), a.paneller[0].sekmeler.map { it.etkin })
        val geri = PanelDuzeni.coz(a)
        assertEquals(d.paneller.map { it.sekmeler }, geri.paneller.map { it.sekmeler })
        assertEquals(listOf(0, 0), geri.paneller.map { it.etkin })
        assertEquals(PanelYonu.DIKEY, geri.yon)
    }

    @Test fun yeniPaneldeAcmaVeSinirdaKomsuPanel() {
        var d = PanelDuzeni().sekmeAc(s(1)).yeniPaneldeAc(s(1))
        assertEquals(2, d.paneller.size)
        assertEquals(1, d.etkinPanel)
        assertEquals(listOf(s(1)), d.paneller[1].sekmeler)
        while (d.panelEklenebilir) d = d.panelEkle()
        d = d.panelSec(0).yeniPaneldeAc(s(2))
        assertEquals(PanelDuzeni.EN_COK_PANEL, d.paneller.size)
        assertEquals(1, d.etkinPanel)
        assertEquals(s(2), d.aktif.etkinSekme)
    }

    @Test fun digerSekmeleriKapat() {
        val d = PanelDuzeni().sekmeAc(s(1)).sekmeAc(s(2)).sekmeAc(s(3)).digerSekmeleriKapat(0, 1)
        assertEquals(listOf(s(2)), d.aktif.sekmeler)
        assertEquals(0, d.aktif.etkin)
    }

    @Test fun etkinPanelVeOlcekDefterDosyasindaSaklanir() {
        val d = PanelDuzeni().sekmeAc(s(1)).panelEkle().sekmeAc(s(2)).olcekDegistir(1, 1).olcekDegistir(1, 1)
        assertEquals(1, d.etkinPanel)
        val defter = Defter(ad = "D", ayetler = listOf(AyetRef(1, 1), AyetRef(1, 2)), tefsirler = listOf("A"))
            .copy(arayuzDurumu = d.arayuzDurumuna(emptyList()))
        val metin = DefterJson.yaz(defter)
        val geri = PanelDuzeni.coz(DefterJson.coz(metin).defter.arayuzDurumu)
        assertEquals(1, geri.etkinPanel)
        assertEquals(listOf(1f, 1.2f), geri.paneller.map { it.olcek })

        // Varsayılan değerler Python biçimine yeni alan eklemez
        val sade = DefterJson.yaz(defter.copy(arayuzDurumu = PanelDuzeni().sekmeAc(s(1)).arayuzDurumuna(emptyList())))
        assertFalse("active_panel" in sade || "font_scale" in sade, sade)
    }

    @Test fun cozmeDefterdeOlmayanSekmeleriVeTekrarlariAtar() {
        val defter = Defter(ad = "D").ayetEkle(listOf(AyetRef(1, 1), AyetRef(1, 2))).tefsirEkle(listOf("A"))
        val a = ArayuzDurumu(
            listOf(
                Panel("p", sekmeler = listOf(s(1), s(1), s(5), s(2).copy(etkin = true), s(1, "Z"))),
                Panel("p", sekmeler = emptyList()),
            ),
        )
        val d = PanelDuzeni.coz(a, defter)
        assertEquals(listOf(s(1), s(2)), d.paneller[0].sekmeler)
        assertEquals(1, d.paneller[0].etkin)
        assertEquals(2, d.paneller.map { it.kimlik }.toSet().size)
        assertEquals(1, PanelDuzeni.coz(ArayuzDurumu()).paneller.size)
    }

    @Test fun defterDegisinceCikarilanBolumlerinSekmeleriKapanir() {
        val defter = Defter(ad = "D").ayetEkle(listOf(AyetRef(1, 1), AyetRef(1, 2), AyetRef(1, 3))).tefsirEkle(listOf("A"))
        val d = PanelDuzeni().sekmeAc(s(1)).sekmeAc(s(2)).sekmeAc(s(3)).sekmeSec(0, 2)
        val yeni = d.deftereUyarla(defter.copy(ayetler = defter.ayetler.filter { it.ayet != 2 }))
        assertEquals(listOf(s(1), s(3)), yeni.aktif.sekmeler)
        assertEquals(s(3), yeni.aktif.etkinSekme)
        assertEquals(d, d.deftereUyarla(defter))
    }
}
