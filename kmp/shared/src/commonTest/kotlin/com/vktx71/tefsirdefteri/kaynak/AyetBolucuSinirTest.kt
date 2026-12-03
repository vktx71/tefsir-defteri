package com.vktx71.tefsirdefteri.kaynak

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Ayet bölücü numaraları genişletmeden önce surenin ayet sınırıyla doğrular (O06). */
class AyetBolucuSinirTest {
    @Test fun devAralikGenisletilmezGecersizIsaretlenir() {
        val html = "<h3>1. Ayet</h3>a<h3>2-2000000000. Ayet</h3>b<h3>3. Ayet</h3>c"
        val b = AyetBolucu.bol(html, ayetSayisi = 7)
        assertTrue(b.gecersizIsaretVar)
        assertEquals(setOf(1, 3), b.bolumler!!.keys)
        // Geçersiz başlık önceki bölümde kalır, kendi bölümü açılmaz
        assertTrue("b" in b.bolumler!!.getValue(1))
    }

    @Test fun tasanSayiVeSinirDisiNumara() {
        val b = AyetBolucu.bol("<h3>1. Ayet</h3>a<h3>99999999999999999999. Ayet</h3>b<h3>8. Ayet</h3>c", ayetSayisi = 7)
        assertTrue(b.gecersizIsaretVar)
        assertNull(b.bolumler)
    }

    @Test fun sureBilinmiyorsaEnUzunSureSiniri() {
        val b = AyetBolucu.bol("<h3>1. Ayet</h3>a<h3>2-300. Ayet</h3>b")
        assertTrue(b.gecersizIsaretVar)
        val c = AyetBolucu.bol("<h3>285. Ayet</h3>a<h3>286. Ayet</h3>b")
        assertFalse(c.gecersizIsaretVar)
        assertEquals(setOf(285, 286), c.bolumler!!.keys)
    }

    @Test fun paragrafNumaralariSinirDisindaSessizceElenir() {
        // Yıl gibi sayı bölme noktası olmaz, geçersiz de sayılmaz
        val html = "<p>1. bir</p><p>2. iki</p><p>1990. yılında</p><p>3. üç</p><p>4. dört</p>"
        val b = AyetBolucu.bol(html, ayetSayisi = 5)
        assertFalse(b.gecersizIsaretVar)
        assertEquals(setOf(1, 2, 3, 4), b.bolumler!!.keys)
        // Paragraf aralığı da surenin sonunu aşamaz
        val c = AyetBolucu.bol("<p>1. a</p><p>2. b</p><p>3. c</p><p>4-2147483647. d</p>", ayetSayisi = 5)
        assertNull(c.bolumler)
    }
}
