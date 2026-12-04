package com.vktx71.tefsirdefteri.masaustu

import androidx.compose.ui.input.key.Key
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Bölüm 2 ve 3 Önemli maddelerinin masaüstü mantığı. */
class OnemliMasaustuTest {
    private fun coz(k: Key, ctrl: Boolean = false, shift: Boolean = false, alt: Boolean = false) = Kisayollar.coz(k, ctrl, shift, alt)

    // --- Madde 13, 36 ---
    @Test fun kaydetVeF3Kisayollari() {
        assertEquals(Komut.KAYDET, coz(Key.S, ctrl = true))
        assertEquals("Ctrl+S", Kisayollar.etiket(Komut.KAYDET))
        assertEquals(Komut.SONRAKI_ESLESME, coz(Key.F3))
        assertEquals(Komut.ONCEKI_ESLESME, coz(Key.F3, shift = true))
        assertEquals("Shift+F3", Kisayollar.etiket(Komut.ONCEKI_ESLESME))
    }

    // --- Madde 16 ---
    @Test fun altHarfMenuAcarVeAyniHarfteDolasir() {
        assertEquals('D', Kisayollar.harf(Key.D))
        assertNull(Kisayollar.harf(Key.F5))
        val y = KomutYonlendirici()
        y.menuHarfleri = listOf('D', 'D', 'G', 'R', 'Y')
        assertTrue(y.menuHarfi('d'))
        assertEquals(0, y.acikMenu)
        assertTrue(y.menuHarfi('D'))
        assertEquals(1, y.acikMenu)
        assertTrue(y.menuHarfi('d'))
        assertEquals(0, y.acikMenu)
        assertFalse(y.menuHarfi('Q'))
        y.yanMenu(-1)
        assertEquals(4, y.acikMenu)
        y.yanMenu(1)
        assertEquals(0, y.acikMenu)
        y.menuAcKapa()
        assertNull(y.acikMenu)
        y.menuAcKapa()
        assertEquals(0, y.acikMenu)
        // Tam ekran okuma modunda menü açılmaz (Madde 17)
        y.acikMenu = null
        y.okumaModu = true
        assertFalse(y.menuHarfi('G'))
        y.menuAcKapa()
        assertNull(y.acikMenu)
    }

    // --- Madde 12 ---
    @Test fun baslangicArgumaniCozulur() {
        val kok = Files.createTempDirectory("td-arg").toFile()
        try {
            assertNull(baslangicDefteri(arrayOf("--debug")))
            assertIs<BaslangicDefteri.Bulunamadi>(baslangicDefteri(arrayOf(File(kok, "yok.tdp").path)))
            val tek = File(kok, "tek").apply { mkdirs() }
            File(tek, "a.tdp").writeText("{}")
            val b = assertIs<BaslangicDefteri.Bulundu>(baslangicDefteri(arrayOf(tek.path)))
            assertEquals("a.tdp", b.yol.name)
            val cok = File(kok, "cok").apply { mkdirs() }
            File(cok, "b.tdp").writeText("{}")
            File(cok, "a.tdp").writeText("{}")
            val c = assertIs<BaslangicDefteri.Belirsiz>(baslangicDefteri(arrayOf(cok.path)))
            assertEquals(listOf("a.tdp", "b.tdp"), c.adaylar.map { it.name })
            assertIs<BaslangicDefteri.Bulunamadi>(baslangicDefteri(arrayOf(File(kok, "bos").apply { mkdirs() }.path)))
        } finally {
            kok.deleteRecursively()
        }
    }
}
