package com.vktx71.tefsirdefteri.disaaktarma

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.cekirdek.IcerikOkuyucu
import com.vktx71.tefsirdefteri.cekirdek.OnbellekYoneticisi
import com.vktx71.tefsirdefteri.cekirdek.SureYokSayma
import com.vktx71.tefsirdefteri.kaynak.KaynakKatalogu
import com.vktx71.tefsirdefteri.kaynak.KaynakTanimi
import com.vktx71.tefsirdefteri.kaynak.TefsirTanimi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import okio.Path.Companion.toPath

internal object Ornek {
    val katalog = KaynakKatalogu(
        kaynaklar = mapOf("001" to KaynakTanimi("001", "Site", "tr"), "005" to KaynakTanimi("005", "Altafsir", "ar")),
        tefsirler = mapOf(
            "001-001" to TefsirTanimi("001-001", "001", "001", "Beydavi Tefsiri", dil = "tr"),
            "005-002" to TefsirTanimi("005-002", "005", "2", "Tefsir et-Taberi", dil = "ar"),
        ),
    )

    val metinler = mapOf(
        Triple("001", "001", AyetRef(1, 1)) to "<p>Hamd metni</p>",
        Triple("001", "001", AyetRef(1, 2)) to "<p>Ortak</p>",
        Triple("001", "001", AyetRef(1, 3)) to "<p>Ortak</p>",
        Triple("005", "2", AyetRef(1, 1)) to "<p>الحمد لله رب العالمين</p>",
        Triple("005", "2", AyetRef(1, 2)) to OnbellekYoneticisi.BULUNAMADI_ISARETI,
        Triple("005", "2", AyetRef(1, 3)) to OnbellekYoneticisi.BULUNAMADI_ISARETI,
    )

    val okuyucu = IcerikOkuyucu { k, t, a -> metinler[Triple(k, t, a)] }

    fun defter(gruplama: Gruplama = Gruplama.TEFSIRE_GORE, yokSay: Boolean = false) = Defter(
        ad = "Fatiha <Defteri>",
        aciklama = "Açıklama & not",
        gruplama = gruplama,
        ayetler = listOf(AyetRef(1, 1), AyetRef(1, 2), AyetRef(1, 3)),
        tefsirler = listOf("001-001", "005-002"),
        tefsirSirasi = listOf("001-001", "005-002"),
        yokSayilanlar = if (yokSay) mapOf("005-002" to mapOf(1 to SureYokSayma.Ayetler(setOf(1)))) else emptyMap(),
    )

    fun ogeler(gruplama: Gruplama = Gruplama.TEFSIRE_GORE, birlestir: Boolean = true) =
        IcerikDuzenleyici.duzenle(defter(gruplama), katalog, okuyucu, birlestir)
}

class IcerikDuzenleyiciTest {
    @Test fun tefsireGoreSiralama() {
        val o = Ornek.ogeler(birlestir = false)
        assertEquals(listOf("001-001", "001-001", "001-001", "005-002", "005-002", "005-002"), o.map { it.tefsir })
        assertEquals(listOf(1, 2, 3, 1, 2, 3), o.map { it.ayet })
        // Çıktı başlıklarında Türkçe yazım (İhlâs, Fâtiha); Windows doğrulama bulgusu
        assertEquals("Fâtiha", o[0].sureAdi)
        assertEquals("Beydavi Tefsiri", o[0].tefsirAdi)
        assertEquals("ar", o[3].dil)
    }

    @Test fun ayeteGoreSiralama() {
        val o = Ornek.ogeler(Gruplama.AYETE_GORE, birlestir = false)
        assertEquals(listOf("001-001", "005-002", "001-001", "005-002", "001-001", "005-002"), o.map { it.tefsir })
        assertEquals(listOf(1, 1, 2, 2, 3, 3), o.map { it.ayet })
    }

    @Test fun yokSayilanAtlanir() {
        val o = IcerikDuzenleyici.duzenle(Ornek.defter(yokSay = true), Ornek.katalog, Ornek.okuyucu, false)
        assertFalse(o.any { it.tefsir == "005-002" && it.ayet == 1 })
        assertEquals(5, o.size)
    }

    @Test fun ayniMetinBirlestirilirYokIsaretiBirlestirilmez() {
        val o = Ornek.ogeler()
        val beydavi = o.filter { it.tefsir == "001-001" }
        assertEquals(2, beydavi.size)
        assertEquals(2, beydavi[1].ayet)
        assertEquals(3, beydavi[1].ayetSonu)
        assertEquals("Ayet 2-3", DisaAktarmaMetinleri().ayetEtiketi(beydavi[1]))
        assertEquals(3, o.count { it.tefsir == "005-002" })
        assertFalse(o.last().icerikVar)
    }

    @Test fun ayeteGoreGruplamadaArayaGirenTefsirBirlestirmeyiKeser() {
        // Ardışık öğe kuralı masaüstüyle aynı: araya başka tefsir girince birleşmez
        assertEquals(6, Ornek.ogeler(Gruplama.AYETE_GORE).size)
    }

    @Test fun katalogdaOlmayanTefsirBosIcerik() {
        val d = Ornek.defter().copy(tefsirSirasi = listOf("999-001"))
        val o = IcerikDuzenleyici.duzenle(d, Ornek.katalog, Ornek.okuyucu, false)
        assertEquals(3, o.size)
        assertTrue(o.all { it.icerik.isEmpty() && it.tefsirAdi.isEmpty() })
    }
}

class HtmlUreticiTest {
    private val yaziTipi = YaziTipi("Amiri-Regular.ttf", "normal", byteArrayOf(1, 2, 3))

    @Test fun belgeYapisi() {
        val html = HtmlUretici().uret("Fatiha <Defteri>", "Açıklama & not", Ornek.ogeler(), listOf(yaziTipi))
        assertTrue(html.startsWith("<!DOCTYPE html>"))
        assertTrue("Content-Security-Policy" in html)
        assertTrue("<title>Fatiha &lt;Defteri&gt;</title>" in html)
        assertTrue("""<meta name="description" content="Açıklama &amp; not">""" in html)
        assertTrue("data:font/ttf;base64,AQID" in html)
        assertTrue("""<div class="toc">""" in html)
        assertTrue("""<a href="#section_0">Fâtiha - Ayet 1 - Beydavi Tefsiri</a>""" in html)
        // Başlık belgenin dilinde kalır; kaynağın dili ve yönü yalnız içeriği sarar
        assertTrue("""<div class="section" id="section_2"><h2>Fâtiha - Ayet 1 - Tefsir et-Taberi</h2><div lang="ar" dir="rtl">""" in html, html)
        assertTrue("""<html lang="tr">""" in html)
        assertTrue("Bu tefsirde ilgili ayet bulunmamaktadır." in html)
        assertTrue(html.trimEnd().endsWith("</html>"))
        // İçindekiler başlığın hemen ardından gelir
        assertTrue(html.indexOf("""<div class="toc">""") < html.indexOf("section_0\""))
    }

    @Test fun seceneklerKapatilabilir() {
        val html = HtmlUretici().uret("A", "", Ornek.ogeler(), listOf(yaziTipi), HtmlSecenekleri(icindekilerDahil = false, yaziTipiGom = false))
        assertFalse("""<div class="toc">""" in html)
        assertFalse("@font-face" in html)
        assertFalse("<meta name=\"description\"" in html)
    }

    @Test fun kaynaktakiBetikTemizlenir() {
        val o = Ornek.ogeler().first().copy(icerik = "<p>a</p><script>x()</script>")
        val html = HtmlUretici().uret("A", "", listOf(o))
        assertFalse("x()" in html)
    }
}

class PdfHtmlUreticiTest {
    @Test fun acikTemadaRenkDuzeltmesiYok() {
        var cagri = 0
        val u = PdfHtmlUretici(koyuRenkDuzelt = { cagri++; it })
        val html = u.uret("Defter", "Açıklama", Ornek.ogeler(), PdfTema.ACIK)
        assertEquals(0, cagri)
        assertFalse(KoyuPdfRenkleri.ZEMIN in html)
        assertTrue("""<div class="cover-page" id="kapak"><h1 dir="auto">Defter</h1><p dir="auto">Açıklama</p></div>""" in html)
        assertTrue("font-size: 12pt" in html)
    }

    @Test fun epubBicimDuzeltmesiHtmlVePdfeDokunmaz() {
        val icerik = """<p style="line-height: 19pt; font-size: 10pt; font-family: Verdana; color: blue; margin: 7pt">Hamd</p>"""
        val o = Ornek.ogeler().first().copy(icerik = icerik)
        val html = HtmlUretici().uret("A", "", listOf(o))
        assertTrue("line-height: 19pt" in html && "font-size: 10pt" in html && "Verdana" in html && "color: blue" in html && "margin: 7pt" in html, html)
        val pdf = PdfHtmlUretici(koyuRenkDuzelt = { it }).uret("A", "", listOf(o), PdfTema.ACIK)
        assertTrue("line-height: 19pt" in pdf && "color: blue" in pdf, pdf)
        // Aynı içerik EPUB temizliğinde uyarlanır
        val epub = HtmlIsleyici.epubIcinTemizle(icerik)
        assertFalse("19pt" in epub || "10pt" in epub || "Verdana" in epub || "blue" in epub || "7pt" in epub, epub)
    }

    @Test fun koyuTemaZeminVeDuzeltme() {
        var cagri = 0
        val u = PdfHtmlUretici(koyuRenkDuzelt = { cagri++; it.replace("Hamd", "HAMD") })
        val html = u.uret("Defter", "", Ornek.ogeler(), PdfTema.KOYU, secenekler = PdfSecenekleri(yaziBoyutu = 99))
        assertEquals(Ornek.ogeler().size, cagri)
        assertTrue(KoyuPdfRenkleri.ZEMIN in html && "print-color-adjust: exact" in html)
        assertTrue("HAMD" in html)
        assertTrue("font-size: 12pt" in html) // geçersiz boyut 12'ye düşer
        // Sayfa boşlukları da koyu olsun: @page boşluğu sıfır, boşluk her sayfada tekrar eden tabloyla
        assertTrue("@page { margin: 0;" in html && "<table class=\"koyu-sayfa\"" in html)
        assertTrue(html.trimEnd().endsWith("</td></tr></tbody></table>\n</body></html>"))
        val acik = u.uret("Defter", "", Ornek.ogeler(), PdfTema.ACIK)
        assertTrue("koyu-sayfa" !in acik)
    }

    @Test fun arapcaSarilirVeKapakGomulur() {
        val kapak = KapakGorseli(byteArrayOf(9, 9), ".jpg", "image/jpeg")
        val html = PdfHtmlUretici().uret("D", "a", Ornek.ogeler(), PdfTema.ACIK, kapak)
        assertTrue("""<span lang="ar" dir="rtl">الحمد</span>""" in html)
        assertTrue("data:image/jpeg;base64,CQk=" in html)
        val kapakYeri = html.indexOf("cover-page\" id=\"kapak\">")
        val toc = html.indexOf("<div class=\"toc\"")
        assertTrue(kapakYeri in 0 until toc)
        assertTrue(toc < html.indexOf("id=\"section_0\""))
    }

    @Test fun ikisiBirdenTekBelgedeKullanilamaz() {
        assertFailsWith<IllegalArgumentException> { PdfHtmlUretici().uret("D", "", emptyList(), PdfTema.IKISI) }
    }

    @Test fun temaCiktilari() {
        val yol = "/kitaplar/fatiha.pdf".toPath()
        assertEquals(listOf(yol to PdfTema.ACIK), PdfTema.ciktilar(yol, PdfTema.ACIK))
        assertEquals(listOf("/kitaplar/fatiha-koyu.pdf".toPath() to PdfTema.KOYU), PdfTema.ciktilar(yol, PdfTema.KOYU))
        assertEquals(
            listOf(yol to PdfTema.ACIK, "/kitaplar/fatiha-koyu.pdf".toPath() to PdfTema.KOYU),
            PdfTema.ciktilar(yol, PdfTema.IKISI),
        )
        assertEquals(PdfTema.ACIK, PdfTema.ayardan("bilinmeyen"))
        assertEquals(PdfTema.IKISI, PdfTema.ayardan("both"))
    }

    @Test fun htmlKapakGorseliGomulurKapaksizdaEklenmez() {
        val ogeler = listOf(DisaAktarmaOgesi(1, "Fâtiha", 1, tefsir = "t1", tefsirAdi = "T", dil = "tr", icerik = "<p>metin</p>"))
        val kapak = KapakGorseli(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47), "png", "image/png")
        val kapakli = HtmlUretici().uret("D", "", ogeler, secenekler = HtmlSecenekleri(kapak = kapak))
        assertTrue("<img src=\"data:image/png;base64,iVBORw==\"" in kapakli, "kapak gömülmedi")
        assertTrue(kapakli.indexOf("class=\"cover\"") < kapakli.indexOf("<h1"), "kapak başlıktan önce gelmeli")
        // Ağ ya da dosya adresi yok: çevrimdışı çalışır
        assertFalse(Regex("""src="(?!data:)""").containsMatchIn(kapakli))
        val kapaksiz = HtmlUretici().uret("D", "", ogeler, secenekler = HtmlSecenekleri(kapak = null))
        assertFalse("<img" in kapaksiz)
        assertFalse("class=\"cover\"" in kapaksiz)
    }
}
