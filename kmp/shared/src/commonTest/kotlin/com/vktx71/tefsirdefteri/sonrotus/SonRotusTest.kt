package com.vktx71.tefsirdefteri.sonrotus

import com.vktx71.tefsirdefteri.cekirdek.AyetAyristirici
import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.AyristirmaSonucu
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.DefterJson
import com.vktx71.tefsirdefteri.cekirdek.DisaAktarmaAyarlari
import com.vktx71.tefsirdefteri.cekirdek.DisaAktarmaBicimi
import com.vktx71.tefsirdefteri.disaaktarma.HtmlIsleyici
import com.vktx71.tefsirdefteri.okuma.AgacEylemi
import com.vktx71.tefsirdefteri.okuma.BlokTuru
import com.vktx71.tefsirdefteri.okuma.Hizalama
import com.vktx71.tefsirdefteri.okuma.OkumaBicimleyici
import com.vktx71.tefsirdefteri.okuma.PanelDuzeni
import com.vktx71.tefsirdefteri.ui.defter.AyetFarki
import com.vktx71.tefsirdefteri.ui.defter.agacMenusunuBol
import com.vktx71.tefsirdefteri.ui.defter.baslikOlcegi
import com.vktx71.tefsirdefteri.ui.defter.disaAktarmaBaslangicBicimleri
import com.vktx71.tefsirdefteri.ui.tema.arapcaAraliklari
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** eksik-listesi-carbon Küçük maddelerinin ortak (saf) tarafı. */
class SonRotusTest {
    // Madde 10: Ayarlar önizlemesinde Arapça parça Amiri alır
    @Test fun arapcaAraliklariBesmeleyiTekParcaBulur() {
        val m = "Okuma metni bu boyutta görünür. بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ"
        val r = arapcaAraliklari(m)
        assertEquals(1, r.size)
        assertEquals("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", m.substring(r.single().first, r.single().last + 1))
        assertTrue(arapcaAraliklari("Yalnız Türkçe").isEmpty())
        assertEquals(2, arapcaAraliklari("الله ve رسول").size)
    }

    // Madde 23: "--" ile çıkarma, tümü ve 114 sure
    @Test fun hizliGiristeCikarmaVeTumu() {
        val g = AyetAyristirici.hizliGiris("--2:4-8")
        assertTrue(g.cikar)
        assertEquals((4..8).map { AyetRef(2, it) }, assertIs<AyristirmaSonucu.Basarili>(g.sonuc).ayetler)
        assertFalse(AyetAyristirici.hizliGiris("2:4").cikar)
        val tumu = assertIs<AyristirmaSonucu.Basarili>(AyetAyristirici.ayristir("tümü")).ayetler
        assertEquals(6236, tumu.size)
        assertEquals(114, tumu.map { it.sure }.distinct().size)
        assertEquals(6236, assertIs<AyristirmaSonucu.Basarili>(AyetAyristirici.ayristir("*")).ayetler.size)
        assertEquals(7, assertIs<AyristirmaSonucu.Basarili>(AyetAyristirici.hizliGiris("--Fatiha").sonuc).ayetler.size)
    }

    @Test fun ayetYoneticisiFarki() {
        val eski = listOf(AyetRef(1, 1), AyetRef(1, 2), AyetRef(2, 255))
        val f = AyetFarki.hesapla(eski, listOf(AyetRef(1, 2), AyetRef(2, 255), AyetRef(112, 1)))
        assertEquals(listOf(AyetRef(112, 1)), f.eklenen)
        assertEquals(listOf(AyetRef(1, 1)), f.cikan)
        assertTrue(AyetFarki.hesapla(eski, eski.reversed()).bos)
    }

    // Madde 24: tefsir başına yok sayma satırları alt bölümde toplanır
    @Test fun agacMenusundeYokSaymalarAltBolumde() {
        val ac = AgacEylemi.YeniSekmedeAc(com.vktx71.tefsirdefteri.cekirdek.OkumaSekmesi(AyetRef(1, 1), "t1"))
        val y1 = AgacEylemi.YokSay("t1", 1, listOf(1), false)
        val y2 = AgacEylemi.YokSay("t2", 1, listOf(1), false)
        val (alt, ust) = agacMenusunuBol(listOf(ac to "a", y1 to "b", y2 to "c"))
        assertEquals(listOf(y1, y2), alt.map { it.first })
        assertEquals(listOf<AgacEylemi>(ac), ust.map { it.first })
        // Tek tefsirde alt bölüm açılmaz
        val (alt2, ust2) = agacMenusunuBol(listOf(ac to "a", y1 to "b"))
        assertTrue(alt2.isEmpty())
        assertEquals(2, ust2.size)
    }

    // Madde 18: panel sayısı doğrudan ayarlanır
    @Test fun panelSayisiAyarlanir() {
        val d = PanelDuzeni().panelSayisiAyarla(3)
        assertEquals(3, d.paneller.size)
        assertEquals(3, d.paneller.map { it.kimlik }.distinct().size)
        val tek = d.panelSec(2).panelSayisiAyarla(1)
        assertEquals(1, tek.paneller.size)
        assertEquals(0, tek.etkinPanel)
        assertEquals(PanelDuzeni.EN_COK_PANEL, PanelDuzeni().panelSayisiAyarla(99).paneller.size)
        assertEquals(1, PanelDuzeni().panelSayisiAyarla(0).paneller.size)
    }

    // Madde 33: başlık düzeyi, hiza, pre, code, s, mark
    @Test fun okumaBiciminde33Ogeleri() {
        val html = "<h1>Ana</h1><h4>Alt</h4>" +
            "<p style=\"text-align:center\">Ortalı</p>" +
            "<div align=\"right\">Sağa</div>" +
            "<pre>satir1\n    girintili  iki</pre>" +
            "<p>a <code>kod()</code> <s>eski</s> <mark>vurgu</mark></p>"
        val b = OkumaBicimleyici.donustur(html, "tr", koyu = false)
        val basliklar = b.filter { it.tur == BlokTuru.BASLIK }
        assertEquals(listOf(1, 4), basliklar.map { it.baslikDuzeyi })
        assertEquals(Hizalama.ORTA, b.single { it.duzMetin == "Ortalı" }.hizalama)
        assertEquals(Hizalama.SON, b.single { it.duzMetin == "Sağa" }.hizalama)
        val pre = b.single { it.onBicimli }
        assertEquals("satir1\n    girintili  iki", pre.duzMetin)
        val p = b.last()
        assertTrue(p.parcalar.single { it.metin == "kod()" }.esAralikli)
        assertTrue(p.parcalar.single { it.metin == "eski" }.ustuCizili)
        assertEquals(OkumaBicimleyici.VURGU_ZEMINI_ACIK, p.parcalar.single { it.metin == "vurgu" }.zemin)
        assertNull(b.single { it.duzMetin == "Ortalı" }.parcalar.single().zemin)
        // Sağdan sola blokta "right" başlangıçtır
        assertEquals(Hizalama.BASLANGIC, OkumaBicimleyici.hizaCoz("right", sagdanSola = true))
        assertTrue(baslikOlcegi(1) > baslikOlcegi(2) && baslikOlcegi(2) > baslikOlcegi(4) && baslikOlcegi(4) > baslikOlcegi(6))
    }

    // Madde 51: son biçim, menü isteği ve CSS
    @Test fun sonBicimHatirlanirVeMenuIstegiOnceGelir() {
        val varsayilan = setOf(DisaAktarmaBicimi.EPUB, DisaAktarmaBicimi.PDF)
        assertEquals(varsayilan, disaAktarmaBaslangicBicimleri(null, null, varsayilan))
        assertEquals(setOf(DisaAktarmaBicimi.HTML), disaAktarmaBaslangicBicimleri(null, DisaAktarmaBicimi.HTML, varsayilan))
        assertEquals(setOf(DisaAktarmaBicimi.PDF), disaAktarmaBaslangicBicimleri(DisaAktarmaBicimi.PDF, DisaAktarmaBicimi.HTML, varsayilan))
        // Hiç üretilmemiş defter last_format yazmaz; üretilmişse Python adıyla yazar ve geri okunur
        assertFalse("last_format" in DefterJson.yaz(Defter()))
        val d = Defter().copy(disaAktarma = DisaAktarmaAyarlari(sonBicim = DisaAktarmaBicimi.PDF))
        val yazi = DefterJson.yaz(d)
        assertTrue("\"last_format\": \"pdf\"" in yazi || "\"last_format\":\"pdf\"" in yazi, yazi)
        assertEquals(DisaAktarmaBicimi.PDF, DefterJson.coz(yazi).defter.disaAktarma.sonBicim)
    }

    @Test fun guvenliKutuStilleriKorunurTehlikeliOlanlarDuser() {
        val s = HtmlIsleyici.stiliSuz("border-radius: 4px; border-top-color: red; box-shadow: 0 0 2px #000; position: fixed; z-index: 9; font-feature-settings: 'liga'")
        assertTrue("border-radius: 4px" in s, s)
        assertTrue("border-top-color: red" in s, s)
        assertTrue("box-shadow" in s, s)
        assertTrue("font-feature-settings" in s, s)
        assertFalse("position" in s, s)
        assertFalse("z-index" in s, s)
        assertEquals("", HtmlIsleyici.stiliSuz("border: 1px; background: url(http://x)"))
        assertFalse(HtmlIsleyici.cssOzelligiIzinliMi("border-"))
        assertFalse(HtmlIsleyici.cssOzelligiIzinliMi("text-\\61"))
    }
}
