package com.vktx71.tefsirdefteri.masaustu

import androidx.compose.ui.input.key.Key
import com.vktx71.tefsirdefteri.ui.GirisSekmesi
import okio.Path.Companion.toPath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KisayolTest {
    private fun coz(k: Key, ctrl: Boolean = false, shift: Boolean = false, alt: Boolean = false) = Kisayollar.coz(k, ctrl, shift, alt)

    @Test fun istenenKisayollar() {
        assertEquals(Komut.SONRAKI_BOLGE, coz(Key.F6))
        assertEquals(Komut.ONCEKI_BOLGE, coz(Key.F6, shift = true))
        assertEquals(Komut.SEKMEYI_KAPAT, coz(Key.W, ctrl = true))
        assertEquals(Komut.METINDE_ARA, coz(Key.F, ctrl = true))
        assertEquals(Komut.ARA, coz(Key.F, ctrl = true, shift = true))
        assertEquals(Komut.SONRAKI_SEKME, coz(Key.Tab, ctrl = true))
        assertEquals(Komut.ONCEKI_SEKME, coz(Key.Tab, ctrl = true, shift = true))
    }

    @Test fun digerKisayollar() {
        assertEquals(Komut.PANEL_EKLE, coz(Key.T, ctrl = true))
        // Dosya > Defter aç (Python Ctrl+O)
        assertEquals(Komut.DEFTER_AC, coz(Key.O, ctrl = true))
        assertEquals("Ctrl+O", Kisayollar.etiket(Komut.DEFTER_AC))
        assertEquals(Komut.PANELI_KAPAT, coz(Key.W, ctrl = true, shift = true))
        assertEquals(Komut.ONCEKI_BOLUM, coz(Key.DirectionLeft, alt = true))
        assertEquals(Komut.SONRAKI_BOLUM, coz(Key.DirectionRight, alt = true))
        assertEquals(Komut.YAZI_BUYUT, coz(Key.Equals, ctrl = true, shift = true))
        assertEquals(Komut.YAZI_KUCULT, coz(Key.Minus, ctrl = true))
        assertEquals(Komut.DISA_AKTAR, coz(Key.E, ctrl = true))
        assertEquals(Komut.AYARLAR, coz(Key.Comma, ctrl = true))
        assertEquals(Komut.GERI, coz(Key.Escape))
        assertEquals(Komut.TAM_EKRAN, coz(Key.F11))
    }

    @Test fun yazmaTuslariKomutSayilmaz() {
        assertNull(coz(Key.W))
        assertNull(coz(Key.Tab))
        assertNull(coz(Key.F, shift = true))
        assertNull(coz(Key.DirectionLeft))
        // AltGr (Ctrl+Alt) ile yazılan karakterler komut olmaz
        assertNull(coz(Key.Q, ctrl = true, alt = true))
    }

    @Test fun herKomutunMenuEtiketiVar() {
        for (k in Komut.entries) if (k !in setOf(Komut.DEFTERI_KAPAT, Komut.AYET_EKLE, Komut.TEFSIR_EKLE, Komut.TUMUNU_YENIDEN_INDIR, Komut.EPUB_OLUSTUR, Komut.PDF_OLUSTUR, Komut.HTML_OLUSTUR, Komut.YONLENDIRME_TARAMASI)) assertTrue(Kisayollar.etiket(k) != null, k.name)
    }

    @Test fun f6AgacVePanellerArasindaDoner() {
        // Ağaç açık, üç panel: ağaç -> 0 -> 1 -> 2 -> ağaç
        assertEquals(0, OdakBolgeleri.sonraki(-1, 3, true, 1))
        assertEquals(2, OdakBolgeleri.sonraki(1, 3, true, 1))
        assertEquals(-1, OdakBolgeleri.sonraki(2, 3, true, 1))
        assertEquals(2, OdakBolgeleri.sonraki(-1, 3, true, -1))
        // Ağaç gizliyse yalnız paneller
        assertEquals(0, OdakBolgeleri.sonraki(1, 2, false, 1))
        assertEquals(0, OdakBolgeleri.sonraki(-1, 2, false, 1))
        // Tek panel ve gizli ağaç: yerinde kalır
        assertEquals(0, OdakBolgeleri.sonraki(0, 1, false, 1))
    }

    @Test fun yonlendiriciOnceEkraniSonraGezinmeyiDener() {
        val y = KomutYonlendirici()
        val sira = mutableListOf<String>()
        y.ekran = { sira += "ekran:$it"; it == Komut.SEKMEYI_KAPAT }
        y.gezinme = { sira += "gezinme:$it"; it == Komut.AYARLAR }
        y.kok = { sira += "kok:$it"; it == Komut.CIKIS }
        assertTrue(y.calistir(Komut.SEKMEYI_KAPAT))
        assertTrue(y.calistir(Komut.AYARLAR))
        assertTrue(y.calistir(Komut.CIKIS))
        assertEquals(
            listOf("ekran:SEKMEYI_KAPAT", "ekran:AYARLAR", "gezinme:AYARLAR", "ekran:CIKIS", "gezinme:CIKIS", "kok:CIKIS"),
            sira,
        )
    }

    @Test fun kisayolPenceresiF1IleAcilirEscIleKapanir() {
        val y = KomutYonlendirici()
        assertFalse(y.calistir(Komut.GERI))
        assertTrue(y.calistir(Komut.KISAYOLLAR))
        assertTrue(y.kisayollarAcik)
        assertTrue(y.calistir(Komut.GERI))
        assertFalse(y.kisayollarAcik)
    }

    @Test fun gezinmeYigini() {
        val giris = listOf<MasaustuRota>(MasaustuRota.Giris(GirisSekmesi.DEFTERLER))
        val s = Gezinme.git(giris, MasaustuRota.Sihirbaz)
        assertEquals(s, Gezinme.git(s, MasaustuRota.Sihirbaz))
        val d = Gezinme.sihirbazdanDeftere(s, "/a/b.json".toPath(), true)
        assertEquals(listOf(giris.single(), MasaustuRota.Defter("/a/b.json".toPath(), true)), d)
        assertEquals(giris, Gezinme.geri(d))
        assertEquals(giris, Gezinme.geri(giris))
    }
}
