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
        assertFalse("align" in s); assertFalse("onclick" in s); assertFalse("<div>" in s); assertFalse("serbest" in s)
        assertFalse("url(" in s); assertFalse("expression" in s); assertFalse("<center" in s)
        assertTrue("Metin bağ" in s, s)
        assertTrue("""style="color: red;"""" in s, s)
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
}
