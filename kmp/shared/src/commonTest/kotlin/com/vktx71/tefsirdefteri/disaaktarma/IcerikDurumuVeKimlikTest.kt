package com.vktx71.tefsirdefteri.disaaktarma

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.IcerikOkuyucu
import com.vktx71.tefsirdefteri.cekirdek.OnbellekYoneticisi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** O08: bulunamayan, indirilmemiş ve okunamayan içerik ayrı tutulur. */
class IcerikDurumuTest {
    /** 1:1 var, 1:2 kaynakta yok, 1:3 indirilmemiş; 005 kaynağı okunurken hata verir. */
    private val okuyucu = IcerikOkuyucu { kaynak, _, ayet ->
        if (kaynak == "005") error("disk okunamadı")
        when (ayet) {
            AyetRef(1, 1) -> "<p>Hamd</p>"
            AyetRef(1, 2) -> OnbellekYoneticisi.BULUNAMADI_ISARETI
            else -> null
        }
    }

    private fun ogeler() = IcerikDuzenleyici.duzenle(
        Ornek.defter().copy(tefsirSirasi = listOf("001-001", "005-002", "999-001")),
        Ornek.katalog, okuyucu, tekrarlariBirlestir = false,
    )

    @Test fun durumlarAyrilir() {
        val o = ogeler()
        val beydavi = o.filter { it.tefsir == "001-001" }.map { it.durum }
        assertEquals(listOf(OgeDurumu.VAR, OgeDurumu.KAYNAKTA_YOK, OgeDurumu.INDIRILMEMIS), beydavi)
        assertTrue(o.filter { it.tefsir == "005-002" }.all { it.durum == OgeDurumu.OKUNAMADI })
        assertTrue(o.filter { it.tefsir == "999-001" }.all { it.durum == OgeDurumu.OKUNAMADI })
        assertTrue(o.filter { it.durum != OgeDurumu.VAR }.none { it.icerikVar })
    }

    @Test fun ozetSayilari() {
        val ozet = IcerikOzeti.hesapla(ogeler())
        assertEquals(IcerikOzeti(toplam = 9, icerikli = 1, kaynaktaYok = 1, eksik = 1, hatali = 6), ozet)
        assertFalse(ozet.tam)
        assertTrue(IcerikOzeti.hesapla(Ornek.ogeler()).tam)
    }

    @Test fun eksikBolumKaynaktaYokDiyeGosterilmez() {
        val o = ogeler()
        val m = DisaAktarmaMetinleri()
        val eksik = o.first { it.durum == OgeDurumu.INDIRILMEMIS }
        val yok = o.first { it.durum == OgeDurumu.KAYNAKTA_YOK }
        assertTrue(m.icerikEksik in m.yerTutucuHtml(eksik))
        assertTrue(m.icerikYok in m.yerTutucuHtml(yok))
        val html = HtmlUretici().uret("A", "", listOf(eksik, yok))
        assertTrue(m.icerikEksik in html && m.icerikYok in html)
    }

    @Test fun eksikBolumlerBirlestirilmez() {
        val bos = IcerikOkuyucu { _, _, _ -> null }
        val o = IcerikDuzenleyici.duzenle(Ornek.defter().copy(tefsirSirasi = listOf("001-001")), Ornek.katalog, bos)
        assertEquals(3, o.size)
        assertTrue(o.all { it.durum == OgeDurumu.INDIRILMEMIS && it.ayet == it.ayetSonu })
    }

    @Test fun eskiYapiciDurumuIcerikten() {
        val o = Ornek.ogeler().first()
        assertEquals(OgeDurumu.VAR, o.copy(icerik = "<p>x</p>").durum)
        assertEquals(OgeDurumu.KAYNAKTA_YOK, DisaAktarmaOgesi(1, "Fatiha", 1, tefsir = "t", tefsirAdi = "T", dil = "tr", icerik = "").durum)
    }
}

/** M02: belgenin dili üretim isteğinden gelir. */
class BelgeDiliTest {
    @Test fun arapcaBelgeKokuVeMetinleri() {
        val m = DisaAktarmaMetinleri.dilIcin("ar")
        val html = HtmlUretici(m).uret("كتاب", "", Ornek.ogeler())
        assertTrue("""<html lang="ar" dir="rtl">""" in html, html)
        assertTrue(m.icindekiler in html)
        assertTrue("${m.ayet} 1" in html)
        // Türkçe kaynak Arapça belgede kendi dil ve yönünü taşır; Arapça kaynak ek öznitelik almaz
        assertTrue("""<div lang="tr" dir="ltr">""" in html, html)
        assertFalse("""<div lang="ar" dir="rtl">""" in html)
    }

    @Test fun ingilizceBelge() {
        val html = HtmlUretici(DisaAktarmaMetinleri.dilIcin("en")).uret("Book", "", Ornek.ogeler())
        assertTrue("""<html lang="en">""" in html)
        assertTrue("Contents" in html && "Verse 1" in html)
        assertTrue("""<div lang="tr">""" in html && """<div lang="ar" dir="rtl">""" in html)
    }

    @Test fun pdfDiliSeceneklerden() {
        val html = PdfHtmlUretici(koyuRenkDuzelt = { it }).uret("D", "", Ornek.ogeler(), PdfTema.ACIK, secenekler = PdfSecenekleri(dil = "en"))
        assertTrue("""<html lang="en">""" in html)
        assertTrue("Contents" in html)
    }

    @Test fun bilinmeyenDilTurkceyeDuser() {
        assertEquals(DisaAktarmaMetinleri(), DisaAktarmaMetinleri.dilIcin("xx"))
    }

    @Test fun bolumOznitelikleriBelgeDilineGore() {
        assertEquals("", DilBilgisi.bolumOznitelikleri("ar", "ar"))
        assertEquals(""" lang="en" dir="ltr"""", DilBilgisi.bolumOznitelikleri("en", "ar"))
        assertEquals(""" lang="tr"""", DilBilgisi.bolumOznitelikleri("tr", "en"))
        assertTrue(DilBilgisi.sagdanSolaMi("ar-SA"))
    }
}

/** M03: bölüm kimlikleri çakışmaz, temizleyici izin listesiyle çalışır. */
class BolumKimligiTest {
    @Test fun kimliklerOnEkAlirBaglantilarBirlikteDonusur() {
        val s = HtmlIsleyici.kimlikleriOnEkle(
            """<p id="n1">a</p><a name="m">b</a><a href="#n1">git</a><a href="#yok">kopuk</a><a href="https://x">dış</a>""",
            "b3-",
        )
        assertTrue("""id="b3-n1"""" in s && """name="b3-m"""" in s, s)
        assertTrue("""href="#b3-n1"""" in s)
        assertFalse("#yok" in s)
        assertTrue("kopuk" in s && """href="https://x"""" in s)
    }

    @Test fun ayniKaynakKimligiIkiBolumdeCakismaz() {
        val icerik = """<p id="section_0">dipnot</p><a href="#section_0">bak</a>"""
        val o = Ornek.ogeler().take(2).map { it.copy(icerik = icerik) }
        for (html in listOf(HtmlUretici().uret("A", "", o), PdfHtmlUretici(koyuRenkDuzelt = { it }).uret("A", "", o, PdfTema.ACIK))) {
            assertEquals(1, Regex("""id="section_0"""").findAll(html).count(), html)
            assertTrue("""id="b0-section_0"""" in html && """id="b1-section_0"""" in html)
            assertTrue("""href="#b0-section_0"""" in html && """href="#b1-section_0"""" in html)
            val kimlikler = Regex("""id="([^"]+)"""").findAll(html).map { it.groupValues[1] }.toList()
            assertEquals(kimlikler.size, kimlikler.toSet().size)
        }
    }

    @Test fun izinListesiDisindakiOgeVeOznitelikDuser() {
        val s = HtmlIsleyici.goruntulemeIcinTemizle(
            """<custom-x data-y="1"><p class="a" data-z="2" style="position:fixed; color:red; z-index:9">metin</p></custom-x>""" +
                """<marquee>kayan</marquee><img src="data:image/png;base64,AA" srcset="x 2x" alt="g">""" +
                """<font color="#123" face="Amiri" onmouseover="x()">f</font>""",
        )
        assertFalse("custom-x" in s || "data-y" in s || "data-z" in s, s)
        assertFalse("position" in s || "z-index" in s || "marquee" in s || "srcset" in s || "onmouseover" in s, s)
        assertTrue("""style="color: red"""" in s, s)
        assertTrue("metin" in s && "kayan" in s && """alt="g"""" in s && """color="#123"""" in s)
    }

    @Test fun etkinIcerikVeDisKaynakRegresyonu() {
        val s = HtmlIsleyici.goruntulemeIcinTemizle(
            """<svg><script>a()</script></svg><math>m</math><object data="x"></object><embed src="y">""" +
                """<p style="background:url(https://iz.le/p.gif)">p</p><a href="vbscript:x">v</a>""" +
                """<link rel="stylesheet" href="https://x/s.css"><img src="//iz.le/a.png"><video poster="https://x"></video>""",
        )
        assertFalse(Regex("script|svg|math|object|embed|link|video|vbscript|url\\(|iz\\.le|https://x").containsMatchIn(s), s)
        assertTrue("p" in s && "v" in s)
    }
}
