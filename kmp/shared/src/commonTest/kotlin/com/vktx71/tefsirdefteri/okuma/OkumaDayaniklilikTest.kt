package com.vktx71.tefsirdefteri.okuma

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Bozuk ya da aşırı derin kaynak HTML'i okuma biçimlendirmesini çökertmez (O16). */
class OkumaDayaniklilikTest {
    @Test fun hataliRenkCokertmezVarsayilanaDoner() {
        assertNull(OkumaBicimleyici.renkCoz("color: rgb(99999999999999999999999, 1, 2", ""))
        assertNull(OkumaBicimleyici.renkCoz("color: lab(1 2 3)", ""))
        assertNull(OkumaBicimleyici.renkCoz("color: #00000000", ""))
        assertNull(OkumaBicimleyici.renkCoz("", "#12"))
        assertEquals(0x0A141E, OkumaBicimleyici.renkCoz("color: rgb(10 20 30 / 50%)", ""))
        // Son bildirim geçerlidir, !important atılır
        assertEquals(0x00FF00, OkumaBicimleyici.renkCoz("color: red; color: lime !important", ""))
        assertEquals(0x123456, OkumaBicimleyici.renkCoz("", "123456"))
        for (koyu in listOf(false, true)) {
            val b = OkumaBicimleyici.donustur("<p style=\"color: rgb(99999999999999999999999 1 2)\">metin</p>", "tr", koyu)
            assertEquals("metin", b.single().duzMetin)
        }
    }

    @Test fun cokDerinHtmlYiginiTasirmaz() {
        val derinlik = 20_000
        val html = "<span>".repeat(derinlik) + "derin metin" + "</span>".repeat(derinlik) + "<p>sonra</p>"
        val b = OkumaBicimleyici.donustur(html, "tr", koyu = false)
        assertTrue(b.any { "derin metin" in it.duzMetin }, b.toString())
        assertEquals("sonra", b.last().duzMetin)
    }

    @Test fun derinlikSiniriAltindaBicimKorunur() {
        val html = "<div>".repeat(OkumaBicimleyici.EN_DERIN + 10) + "<b>kalın</b> düz" + "</div>".repeat(OkumaBicimleyici.EN_DERIN + 10)
        val b = OkumaBicimleyici.donustur(html, "tr", koyu = false)
        assertEquals("kalın düz", b.single().duzMetin)
        val sig = OkumaBicimleyici.donustur("<p><b>a</b><i>b</i></p><p>c</p>", "tr", koyu = false)
        assertEquals(2, sig.size)
        assertTrue(sig[0].parcalar[0].kalin && sig[0].parcalar[1].egik)
    }
}
