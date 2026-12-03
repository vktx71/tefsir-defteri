package com.vktx71.tefsirdefteri.uygulama

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest

class SonucSahibiTest {
    @Test fun ayniAndaTekSeciciAcilir() {
        val s = SonucSahibi<String?>(null)
        assertNotNull(s.ac("gorsel"))
        assertNull(s.ac("gorsel"))
        assertNull(s.ac("zip"))
        assertTrue(s.mesgul)
    }

    /**
     * Etkinlik yeniden kurulunca sonuç yeni etkinliğin başlatıcısından
     * gelir; bekleyen istek sahibinde durduğu için aynı çağırana ulaşır.
     */
    @Test fun sonucYeniEtkinliktenGelseDeBekleyeneUlasir() = runTest {
        val s = SonucSahibi<String?>(null)
        val istek = s.ac("gorsel")!!
        val bekleyen = async { istek.bekle() }
        // Eski etkinlik yıkıldı; sahibi etkinlikten bağımsız olduğu için istek açık kalır
        assertTrue(s.mesgul)
        assertTrue(s.teslim("gorsel", "icerik://1"))
        assertEquals("icerik://1", bekleyen.await())
        assertFalse(s.mesgul)
    }

    @Test fun baskaTurunSonucuYokSayilir() = runTest {
        val s = SonucSahibi<String?>(null)
        val istek = s.ac("klasor")!!
        assertFalse(s.teslim("zip", "yanlis"))
        assertTrue(s.mesgul)
        assertTrue(s.teslim("klasor", "dogru"))
        assertEquals("dogru", istek.bekle())
        assertFalse(s.teslim("klasor", "gec"))
    }

    @Test fun acilamayanSeciciBosSonuclaKapanir() = runTest {
        val s = SonucSahibi<String?>(null)
        val eski = s.ac("gorsel")!!
        s.kapat(eski.kimlik + 1)
        assertTrue(s.mesgul)
        s.kapat(eski.kimlik)
        assertNull(eski.bekle())
        assertNotNull(s.ac("gorsel"))
    }

    @Test fun vazgecBekleyeniBitirir() = runTest {
        val s = SonucSahibi<String?>(null)
        val istek = s.ac("zip")!!
        s.vazgec()
        assertNull(istek.bekle())
        assertFalse(s.mesgul)
    }

    @Test fun eszamanliIzinIstekleriBirlesir() = runTest {
        val izin = BirlesikIstek(false)
        var baslatma = 0
        val a = izin.katil { baslatma++ }
        val b = izin.katil { baslatma++ }
        assertSame(a, b)
        assertEquals(1, baslatma)
        izin.teslim(true)
        assertTrue(a.await())
        assertFalse(izin.suruyor)
        izin.katil { baslatma++ }
        assertEquals(2, baslatma)
    }

    @Test fun baslatilamayanIzinBosDoner() = runTest {
        val izin = BirlesikIstek(false)
        val d = izin.katil { error("etkinlik yok") }
        assertFalse(d.await())
        assertFalse(izin.suruyor)
    }
}
