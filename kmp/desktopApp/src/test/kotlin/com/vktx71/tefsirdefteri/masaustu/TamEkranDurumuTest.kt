package com.vktx71.tefsirdefteri.masaustu

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TamEkranDurumuTest {
    private val normal = OncekiPencere(WindowPlacement.Floating, WindowPosition(120.dp, 80.dp), DpSize(1000.dp, 700.dp))
    private val buyuk = OncekiPencere(WindowPlacement.Maximized, WindowPosition(0.dp, 0.dp), DpSize(1280.dp, 680.dp))

    @Test fun normalPencereCikistaGeriGelir() {
        val m = TamEkranDurumu()
        assertTrue(m.gir(normal))
        assertTrue(m.tamEkranda)
        assertEquals(normal, m.cik())
        assertFalse(m.tamEkranda)
    }

    @Test fun buyutulmusPencereCikistaBuyutulmusDoner() {
        val m = TamEkranDurumu()
        assertTrue(m.gir(buyuk))
        assertEquals(WindowPlacement.Maximized, m.cik()?.yerlesim)
    }

    @Test fun ikinciGirisOncekiDurumuEzmez() {
        val m = TamEkranDurumu()
        m.gir(normal)
        assertFalse(m.gir(OncekiPencere(WindowPlacement.Fullscreen, WindowPosition(0.dp, 0.dp), DpSize(1920.dp, 1080.dp))))
        assertEquals(normal, m.cik())
    }

    @Test fun f11IkiKezVeEscAyniYolu() {
        val m = TamEkranDurumu()
        assertNull(m.degistir(buyuk))          // F11: giriş
        assertEquals(buyuk, m.degistir(normal)) // F11: çıkış, girişteki durum
        m.degistir(normal)
        assertEquals(normal, m.cik())           // Esc: çıkış
        assertNull(m.cik())                     // tam ekranda değilken Esc etkisiz
    }
}
