package com.vktx71.tefsirdefteri.renk

import com.vktx71.tefsirdefteri.html.Html
import kotlin.test.Test
import kotlin.test.assertEquals

/** Beklenen değerler masaüstü adjust_html_colors(html, 0.65, 0.25) çıktısıdır. */
class KontrastKorumaTest {
    private fun okuma(html: String) = KontrastKoruma.okumaIcin(html)

    @Test fun siyahYaziAcilir() {
        assertEquals("<p style=\"color: #a6a6a6\">x</p>", okuma("<p style=\"color: #000\">x</p>"))
        assertEquals("<p style=\"color:#a6a6a6;font-weight:bold\">x</p>", okuma("<p style=\"color:black;font-weight:bold\">x</p>"))
    }

    @Test fun beyazZeminKoyulasir() {
        assertEquals("<div style=\"background-color: #404040\">y</div>", okuma("<div style=\"background-color: #ffffff\">y</div>"))
        assertEquals(
            "<p style=\"border: 1px solid #ffa6a6; background: #3c3c3c\">b</p>",
            okuma("<p style=\"border: 1px solid red; background: #eee\">b</p>"),
        )
    }

    @Test fun rgbaAlfasiKorunur() {
        assertEquals("<span style=\"color: rgba(166,166,166,0.5)\">z</span>", okuma("<span style=\"color: rgba(0, 0, 0, 0.5)\">z</span>"))
    }

    @Test fun renkDisiBildirimDegismez() {
        assertEquals("<p style=\"font-family: serif\">q</p>", okuma("<p style=\"font-family: serif\">q</p>"))
    }

    @Test fun eskiOzniteliklerIsimliRenkle() {
        assertEquals("<font color=\"#a0e8a0\">f</font>", okuma("<font color=\"Forestgreen\">f</font>"))
        val tablo = Html.ayristir(okuma("<table bgcolor=\"white\"><tr><td>a</td></tr></table>")).selectFirst("table")!!
        assertEquals("#404040", tablo.attr("bgcolor"))
    }

    @Test fun stilBlogu() {
        assertEquals(
            "<style>p { color: #b8b8b8; } a:hover { text-decoration: underline; }</style><p>t</p>",
            okuma("<style>p { color: #333; } a:hover { text-decoration: underline; }</style><p>t</p>"),
        )
    }

    @Test fun koyuPdfDegerleri() {
        assertEquals("<p style=\"color: #9ac2ea\">x</p>", KontrastKoruma.koyuPdfIcin("<p style=\"color: #123456\">x</p>"))
    }

    @Test fun bosVeKapaliGirdiAynenDoner() {
        assertEquals("", KontrastKoruma.duzelt(""))
        assertEquals("<p style=\"color:#000\">x</p>", KontrastKoruma.duzelt("<p style=\"color:#000\">x</p>", enAzYaziL = 0.0))
    }

    @Test fun hlsGidisDonus() {
        val (h, l, s) = Hls.rgbdenHls(0.2, 0.4, 0.6)
        val (r, g, b) = Hls.hlsdenRgb(h, l, s)
        assertEquals(0.2, r, 1e-12)
        assertEquals(0.4, g, 1e-12)
        assertEquals(0.6, b, 1e-12)
        assertEquals(148, KontrastKoruma.ISIMLI_RENKLER.size)
    }
}
