package com.vktx71.tefsirdefteri.disaaktarma

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HtmlIsleyiciTest {
    @Test fun goruntulemeTemizligiEtkinIcerigiAtar() {
        val html = """<p onclick="x()">Metin <a href="javascript:alert(1)">bağ</a> <a href="https://ornek.com">uzak</a></p>""" +
            """<script>kotu()</script><img src="https://ornek.com/a.png"><img src="data:image/png;base64,AAAA">""" +
            """<span style="background:url(http://x)">s</span><iframe src="x"></iframe>"""
        val s = HtmlIsleyici.goruntulemeIcinTemizle(html)
        assertFalse("script" in s)
        assertFalse("onclick" in s)
        assertFalse("javascript" in s)
        assertFalse("ornek.com" in s)
        assertFalse("iframe" in s)
        assertFalse("url(" in s)
        assertTrue("data:image/png" in s, s)
        assertTrue("Metin" in s && "uzak" in s)
    }

    @Test fun uzakGorselIzinliyseKalir() {
        val s = HtmlIsleyici.goruntulemeIcinTemizle("""<img src="https://ornek.com/a.png">""", uzakGorsellereIzin = true)
        assertTrue("ornek.com/a.png" in s)
    }

    @Test fun ayetIsaretleriTemizlenirAlintiKalir() {
        val html = "<h3>5</h3><p>Tefsir metni</p><p>﴿5﴾</p><p>﴿الحمد لله﴾ açıklama</p>"
        val s = HtmlIsleyici.ayetIsaretleriniTemizle(html)
        assertFalse("<h3>" in s)
        assertFalse("<p>﴿5﴾</p>" in s)
        assertTrue("Tefsir metni" in s)
        assertTrue("الحمد لله" in s)
    }

    @Test fun sayiOlmayanH3Kalir() {
        assertTrue("<h3>Giriş</h3>" in HtmlIsleyici.ayetIsaretleriniTemizle("<h3>Giriş</h3><p>a</p>"))
    }

    @Test fun arapcaSarilir() {
        val s = HtmlIsleyici.arapcayiSar("<p>Allah buyurdu: قال الله ve devam</p>")
        assertTrue("""<span lang="ar" dir="rtl">قال</span> <span lang="ar" dir="rtl">الله</span>""" in s, s)
        assertTrue(s.startsWith("<p>Allah buyurdu: "))
        assertTrue(s.endsWith(" ve devam</p>"))
    }

    @Test fun zatenArapcaEtiketliyseSarilmaz() {
        val html = """<span lang="ar">قال</span>"""
        assertEquals(html, HtmlIsleyici.arapcayiSar(html))
    }

    @Test fun sarmaMetniEtiketeCevirmez() {
        val s = HtmlIsleyici.arapcayiSar("<p>&lt;script&gt; قال</p>")
        assertFalse("<script>" in s)
    }

    @Test fun kodlamaBozukluklariDuzelir() {
        assertEquals("göre değildir", HtmlIsleyici.kodlamaBozukluklariniDuzelt("gِre deًildir"))
        assertEquals("İnsan çünkü Şeytan", HtmlIsleyici.kodlamaBozukluklariniDuzelt("فnsan اünkü قeytan"))
        assertEquals("Kadın aşk", HtmlIsleyici.kodlamaBozukluklariniDuzelt("Kad‎n a‏k"))
        // Arapça içindeki yön işareti ve harfler korunur
        assertEquals("ا‏ب", HtmlIsleyici.kodlamaBozukluklariniDuzelt("ا‏ب"))
        assertEquals("ab", HtmlIsleyici.kodlamaBozukluklariniDuzelt("﻿ab"))
    }

    @Test fun kodlamaDuzeltmesiYalnizTurkce() {
        assertEquals("göre", HtmlIsleyici.dileGoreKodlamaDuzelt("gِre", "tr"))
        assertEquals("göre", HtmlIsleyici.dileGoreKodlamaDuzelt("gِre", ""))
        assertEquals("gِre", HtmlIsleyici.dileGoreKodlamaDuzelt("gِre", "en"))
        assertEquals("gِre", HtmlIsleyici.dileGoreKodlamaDuzelt("gِre", "ar"))
    }

    @Test fun epubTemizligi() {
        val html = """<font color="red"><p id="x" align="center" onclick="a()">Metin <a href="/y">bağ</a></p></font>""" +
            """<img src="a.png"><ul><li>bir</li><div>yanlış</div>serbest</ul>""" +
            """<p style="color: red; background-image: url(a.png);">s</p><p style="width: expression(1)">e</p><center>orta</center>"""
        val s = HtmlIsleyici.epubIcinTemizle(html)
        assertFalse("<font" in s); assertFalse("<a " in s); assertFalse("<img" in s); assertFalse("id=" in s)
        assertFalse(" align=" in s); assertFalse("onclick" in s); assertFalse("<div>" in s); assertFalse("serbest" in s)
        assertFalse("url(" in s); assertFalse("expression" in s); assertFalse("<center" in s)
        assertTrue("Metin bağ" in s, s)
        // Kırmızı tonunu korur, ara parlaklığa çekilir; zemin görseli düşer
        assertTrue(Regex("""<p style="color: #[0-9a-f]{6}">s</p>""").containsMatchIn(s), s)
        assertTrue("orta" in s && "<li>bir</li>" in s)
    }

    @Test fun kucukHtmlBolunmez() {
        assertEquals(listOf("<p>a</p>"), HtmlIsleyici.buyukHtmliBol("<p>a</p>"))
        assertEquals(listOf(""), HtmlIsleyici.buyukHtmliBol(""))
    }

    @Test fun buyukHtmlKapIleBolunur() {
        val paragraf = "<p>" + "x".repeat(900) + "</p>"
        val html = """<div dir="rtl" lang="ar">""" + paragraf.repeat(30) + "</div>"
        val parcalar = HtmlIsleyici.buyukHtmliBol(html, enBuyuk = 5000, enKucuk = 100)
        assertTrue(parcalar.size > 1)
        for (p in parcalar) {
            assertTrue(p.startsWith("""<div dir="rtl" lang="ar">"""), p.take(40))
            assertTrue(p.endsWith("</div>"))
            assertTrue(p.length <= 5000)
        }
        // Hiçbir paragraf kaybolmaz ya da bölünmez
        assertEquals(30, parcalar.sumOf { Regex("<p>x{900}</p>").findAll(it).count() })
    }

    @Test fun kucukSonParcaOncekineEklenir() {
        val html = "<p>" + "a".repeat(3000) + "</p><p>" + "b".repeat(3000) + "</p><p>c</p>"
        val parcalar = HtmlIsleyici.buyukHtmliBol(html, enBuyuk = 4000, enKucuk = 1000)
        assertEquals(2, parcalar.size)
        assertTrue(parcalar[1].endsWith("<p>c</p>"))
    }

    @Test fun dilOznitelikleri() {
        assertEquals("", DilBilgisi.bolumOznitelikleri("tr"))
        assertEquals("", DilBilgisi.bolumOznitelikleri(""))
        assertEquals(""" lang="ar" dir="rtl"""", DilBilgisi.bolumOznitelikleri("ar"))
        assertEquals(""" lang="ur" dir="rtl"""", DilBilgisi.bolumOznitelikleri("UR"))
        assertEquals(""" lang="en"""", DilBilgisi.bolumOznitelikleri("en"))
        assertTrue(DilBilgisi.sagdanSolaMi("fa"))
        assertFalse(DilBilgisi.sagdanSolaMi("ru"))
    }
}

class ArapcaCeviriYaziTest {
    @Test fun harekeliMetin() {
        assertEquals("qaala", ArapcaCeviriYazi.harekeliCevir("قَالَ"))
        // Şedde önceki ünsüzü tekrarlar
        assertEquals("rabbi", ArapcaCeviriYazi.harekeliCevir("رَبِّ"))
    }

    @Test fun harekesizMetinHarfAdlariyla() {
        assertEquals("kaf, lam", ArapcaCeviriYazi.harfAdlariylaYaz("قل"))
        assertEquals("kaf, lam", ArapcaCeviriYazi.parcayiCevir("قل"))
        assertEquals("", ArapcaCeviriYazi.parcayiCevir("َ"))
    }

    @Test fun latinMetindekiArapcayaEklenir() {
        val s = ArapcaCeviriYazi.cevir("<p>Allah buyurdu: قَالَ ve geçti</p>")
        assertEquals("<p>Allah buyurdu: قَالَ (qaala) ve geçti</p>", s)
    }

    @Test fun arapcaAgirlikliMetneDokunulmaz() {
        val html = "<p>قال الله تعالى في كتابه</p>"
        assertEquals(html, ArapcaCeviriYazi.cevir(html))
        assertTrue(ArapcaCeviriYazi.arapcaOrani(html) > 0.9)
    }

    // ---- EPUB biçim uyarlaması ----

    private fun stil(s: String, metin: String): String {
        val i = s.indexOf(">$metin<")
        check(i >= 0) { "$metin yok: $s" }
        val etiket = s.substring(s.lastIndexOf('<', i), i)
        return Regex("""style="([^"]*)"""").find(etiket)?.groupValues?.get(1) ?: ""
    }

    @Test fun epubMutlakSatirYuksekligiKalkar() {
        val s = HtmlIsleyici.epubIcinTemizle(
            """<p style="line-height: 19pt">a</p><p style="line-height: 1.5">b</p><p style="line-height: 24px; color: black">c</p>""" +
                """<p style="line-height: 0.5">d</p><p style="line-height: 150%">e</p><p style="font: italic bold 10pt/19pt Verdana, sans-serif">f</p>""",
        )
        assertFalse("19pt" in s || "24px" in s || "Verdana" in s, s)
        assertEquals("line-height: 1.5", stil(s, "b"))
        assertEquals("", stil(s, "c"))
        assertEquals("", stil(s, "d"))
        assertEquals("line-height: 150%", stil(s, "e"))
        assertEquals("font-style: italic; font-weight: bold", stil(s, "f"))
    }

    @Test fun epubYaziBoyutuGovdeyeGoreGoreliOlur() {
        val html = """<div style="font-size: 10pt; font-family: Verdana">""" + "<p>gövde metni uzun uzun</p>".repeat(5) +
            """<p style="font-size: 14pt">büyük<span style="font-size: 14pt">iç</span><b style="font-size: 30pt">dev</b></p>""" +
            """<p style="font-size: 6pt">ufak</p><p style="font-size: 13.33px">aynı</p><p style="font-size: x-large">anahtar</p>""" +
            """<p style="font-size: 2em"><span style="font-size: 2em">katlı</span></p>""" +
            """<font size="5">fontboyu</font><font size="2" face="Arial">küçükfont</font></div>"""
        val s = HtmlIsleyici.epubIcinTemizle(html)
        assertFalse(Regex("font-size: [0-9.]+(pt|px)").containsMatchIn(s), s)
        assertFalse("font-family" in s || "face=" in s || "<font" in s, s)
        assertTrue("""<div><p>gövde""" in s, s) // gövde boyutu kaldırılır
        assertTrue("""<p style="font-size: 1.4em">büyük<span>iç</span><b style="font-size: 1.29em">dev</b>""" in s, s) // 1.8 / 1.4
        assertEquals("font-size: 0.8em", stil(s, "ufak"))
        assertTrue("<p>aynı</p>" in s, s)
        assertEquals("font-size: 1.8em", stil(s, "anahtar")) // 18pt / 10pt
        // İç içe göreli boyut 1.8'i aşmaz
        assertTrue("""<p style="font-size: 1.8em"><span>katlı</span>""" in s, s)
        assertEquals("font-size: 1.8em", stil(s, "fontboyu"))
        assertTrue("<span>küçükfont</span>" in s, s) // 13px gövdeye çok yakın
    }

    @Test fun epubBosluklarVeGenisliklerEmeIner() {
        val html = """<div style="font-size: 10pt"><p style="margin: 7pt; text-indent: 33pt; width: 600px; white-space: nowrap">a</p>""" +
            """<p style="padding: 0 200px 5px 0; min-width: 400px; height: 30px; border: 1px solid black">b</p>""" +
            """<p style="margin-left: 3em; width: 50%; white-space: pre">c</p><table width="700"><tr><td width="500" style="width: 500px">d</td></tr></table></div>"""
        val s = HtmlIsleyici.epubIcinTemizle(html)
        assertEquals("margin: 0.7em; text-indent: 2em", stil(s, "a"))
        assertEquals("padding: 0 2em 0.38em 0; border: 1px solid #767676", stil(s, "b"))
        assertEquals("margin-left: 2em; width: 50%; white-space: pre-wrap", stil(s, "c"))
        assertTrue("<table><tbody><tr><td>d</td>" in s, s)
    }

    @Test fun epubRenkleriHerZemindeOkunur() {
        val renkler = listOf("blue", "red", "fuchsia", "gray", "#FF33CC", "#00f", "rgb(0, 0, 255)", "navy", "yellow", "#808080")
        val html = renkler.joinToString("") { """<p style="color: $it">r</p>""" } + """<p><font color="blue">fr</font></p>"""
        val s = HtmlIsleyici.epubIcinTemizle(html)
        val bulunan = Regex("color: (#[0-9a-f]{6})").findAll(s).map { it.groupValues[1] }.toList()
        assertEquals(renkler.size + 1, bulunan.size, s)
        for (h in bulunan) {
            val c = EpubBicimi.renkAyristir(h)!!
            assertTrue(EpubBicimi.karsitlik(c, EpubBicimi.BEYAZ) >= 4.5, "$h beyazda ${EpubBicimi.karsitlik(c, EpubBicimi.BEYAZ)}")
            assertTrue(EpubBicimi.karsitlik(c, EpubBicimi.SIYAH) >= 4.5, "$h siyahta ${EpubBicimi.karsitlik(c, EpubBicimi.SIYAH)}")
        }
        // Ton korunur: mavi mavi kalır, kırmızı kırmızı
        val mavi = EpubBicimi.renkAyristir(bulunan[0])!!
        assertTrue(mavi.b > mavi.r && mavi.b > mavi.g, bulunan[0])
        val kirmizi = EpubBicimi.renkAyristir(bulunan[1])!!
        assertTrue(kirmizi.r > kirmizi.g && kirmizi.r > kirmizi.b, bulunan[1])
        assertTrue("""<span style="color: #""" in s, s)
    }

    @Test fun epubSiyahYaziVeAcikZeminKalkar() {
        val html = """<p style="color: black">a</p><p style="color: #000">b</p><p style="color: rgb(17,17,17)">c</p>""" +
            """<p style="color: #222222; background-color: #ffffff">d</p><p style="background: white">e</p>""" +
            """<p style="color: WindowText; background-color: yellow">f</p><table bgcolor="#eeeeee"><tr><td bgcolor="FFFFCC">g</td></tr></table>""" +
            """<p><font color="#000000">h</font></p><p style="color: white">i</p>"""
        val s = HtmlIsleyici.epubIcinTemizle(html)
        assertFalse("color" in s || "background" in s, s)
        assertTrue("<p><span>h</span></p>" in s || "<p>h</p>" in s, s)
    }

    @Test fun epubYapiKorunurArapcaYaziTipiCsstenGelir() {
        val html = """<p align="center" style="font-family: Arial"><b>kalın</b> <i style="font-family: Tahoma">italik</i></p>""" +
            """<ul><li style="font-size: 10pt">bir</li></ul><span lang="ar" style="font-family: 'Traditional Arabic'; font-size: 16pt">بسم الله</span>""" +
            """<center>orta</center><font size="2"><p>blok</p></font>"""
        val s = HtmlIsleyici.epubIcinTemizle("""<p style="font-size: 10pt">uzun gövde metni burada</p>$html""")
        assertTrue("""<p style="text-align: center"><b>kalın</b> <i>italik</i></p>""" in s, s)
        assertTrue("<ul><li>bir</li></ul>" in s, s)
        assertTrue("""<span lang="ar">بسم الله</span>""" in s || """<span lang="ar" style="font-size""" in s, s)
        assertFalse("Traditional Arabic" in s, s)
        assertTrue("""<div style="text-align: center">orta</div>""" in s, s)
        assertTrue("<div><p>blok</p></div>" in s, s) // blok içeren font div olur
    }

    @Test fun epubBolmeSonrasiGovdeBoyutuOrtak() {
        val parca = """<p style="font-size: 12pt">yalnız büyük parça</p>"""
        // Bütün içerikte gövde 10pt ise bu parçadaki 12pt büyütülmüş sayılır
        assertEquals("""<p style="font-size: 1.2em">yalnız büyük parça</p>""", HtmlIsleyici.epubIcinTemizle(parca, 10.0))
        assertEquals("""<p>yalnız büyük parça</p>""", HtmlIsleyici.epubIcinTemizle(parca))
    }
}
