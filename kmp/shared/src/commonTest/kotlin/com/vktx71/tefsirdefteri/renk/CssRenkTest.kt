package com.vktx71.tefsirdefteri.renk

import com.vktx71.tefsirdefteri.html.Html
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Sınırlı, hata döndüren renk ayrıştırması ve desteklenmeyen rengin tema rengine dönmesi (O16, M01). */
class CssRenkTest {
    @Test fun tasanBilesenIstisnaAtmaz() {
        // Sınırlanır: büyük sayı 255'e kırpılır, taşma istisnası yoktur
        assertEquals(0xFF0000, CssRenk.ayristir("rgb(99999999999999999999, 0, 0)")?.rgb)
        assertNull(CssRenk.ayristir("rgb(1e999, 0, 0)"))
        assertNull(CssRenk.ayristir("rgb(" + "9".repeat(5000) + ", 0, 0)"))
        assertNull(CssRenk.ayristir("rgb(1, 2)"))
        assertNull(CssRenk.ayristir("#12345"))
        assertNull(CssRenk.ayristir("lab(50% 40 59)"))
        assertNull(CssRenk.ayristir("rgb((((((((((((((((((((((((((((((((((((((("))
    }

    @Test fun alfaliHexVeModernSozdizimi() {
        assertEquals(CssRengi(0x112233, 0x44 / 255.0), CssRenk.ayristir("#1234"))
        assertEquals(CssRengi(0x123456, 0x80 / 255.0), CssRenk.ayristir("#12345680"))
        assertEquals(CssRengi(0x0A141E, 0.5), CssRenk.ayristir("rgb(10 20 30 / 50%)"))
        assertEquals(CssRengi(0xFF8000, 1.0), CssRenk.ayristir("rgb(100% 50.2% 0%)"))
        assertEquals(CssRengi(0x000000, 0.25), CssRenk.ayristir("rgba(none 0 0 / .25)"))
        assertEquals(0x00FF00, CssRenk.ayristir("hsl(120, 100%, 50%)")?.rgb)
        assertEquals(0x00FF00, CssRenk.ayristir("hsl(120deg 100% 50% / 1)")?.rgb)
        assertEquals(0x0000FF, CssRenk.ayristir("hsla(0.6666667turn, 100%, 50%, 0.3)")?.rgb)
        assertEquals(0x008000, CssRenk.ayristir("Green")?.rgb)
    }

    @Test fun koyuTemadaAlfaliVeModernRenkAcilir() {
        val sonuc = KontrastKoruma.okumaIcin("<p style=\"color: #00000080\">a</p><p style=\"color: rgb(0 0 0 / 40%)\">b</p><p style=\"color: hsl(0 0% 0%)\">c</p>")
        val p = Html.ayristir(sonuc).select("p")
        assertEquals("color: rgba(166,166,166,0.502)", p[0].attr("style"))
        assertEquals("color: rgba(166,166,166,0.4)", p[1].attr("style"))
        assertEquals("color: #a6a6a6", p[2].attr("style"))
    }

    @Test fun desteklenmeyenRenkOkunabilirTemaRengineDoner() {
        val sonuc = KontrastKoruma.okumaIcin(
            "<p style=\"color: lab(10% 0 0); background-color: oklch(0.9 0.1 100)\">a</p>" +
                "<p style=\"color: var(--koyu)\">b</p>" +
                "<p style=\"border: 1px solid color-mix(in srgb, #000 50%, #111)\">c</p>" +
                "<p style=\"color: rgb(1 2)\">d</p>" +
                "<font color=\"lab(1 2 3)\">e</font><table bgcolor=\"#12\"><tr><td>f</td></tr></table>",
        )
        val b = Html.ayristir(sonuc)
        val p = b.select("p")
        assertEquals("color: currentcolor; background-color: transparent", p[0].attr("style"))
        assertEquals("color: currentcolor", p[1].attr("style"))
        assertEquals("border: 1px solid currentcolor", p[2].attr("style"))
        assertEquals("color: currentcolor", p[3].attr("style"))
        assertFalse(b.selectFirst("font")!!.hasAttr("color"))
        assertFalse(b.selectFirst("table")!!.hasAttr("bgcolor"))
    }

    @Test fun urlVeSayiIcindekiKelimeRenkSayilmaz() {
        val s = KontrastKoruma.okumaIcin("<div style=\"background: url(red.png) no-repeat; color: black\">x</div>")
        assertTrue("url(red.png)" in s, s)
        assertTrue("#a6a6a6" in s, s)
        // Gradyan içindeki renkler de ayarlanır
        val g = KontrastKoruma.okumaIcin("<div style=\"background: linear-gradient(#ffffff, #000000)\">x</div>")
        assertTrue("linear-gradient(#404040, #000000)" in g, g)
    }

    @Test fun eskiOznitelikteDiyezsizHex() {
        val s = KontrastKoruma.okumaIcin("<font color=\"000000\">x</font>")
        assertEquals("#a6a6a6", Html.ayristir(s).selectFirst("font")!!.attr("color"))
    }
}
