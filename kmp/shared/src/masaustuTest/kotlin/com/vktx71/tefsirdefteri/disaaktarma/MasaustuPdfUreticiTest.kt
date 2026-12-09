package com.vktx71.tefsirdefteri.disaaktarma

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toOkioPath
import org.apache.pdfbox.Loader
import org.apache.pdfbox.rendering.PDFRenderer
import org.apache.pdfbox.text.PDFTextStripper

/** Masaüstü PDF üreticisi: harici araçsız, Amiri gömülü, açık/koyu/ikisi. */
class MasaustuPdfUreticiTest {
    private val klasor = Files.createTempDirectory("masaustu-pdf").toFile()

    @AfterTest fun temizle() {
        klasor.deleteRecursively()
    }

    private val yaziTipleri = YaziTipi.KESITLER.map { (ad, agirlik) ->
        val dosya = if (agirlik == "bold") "amiri_bold.ttf" else "amiri_regular.ttf"
        YaziTipi(ad, agirlik, File("src/commonMain/composeResources/font/$dosya").readBytes())
    }

    private val uzunTurkce = "Ğüşıöç İnsanlar için indirilmiş bir rehberdir. ".repeat(400)

    private val ogeler = listOf(
        DisaAktarmaOgesi(
            2, "Bakara", 255, tefsir = "t1", tefsirAdi = "Taberî", dil = "ar",
            icerik = "<p>اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ</p>",
        ),
        DisaAktarmaOgesi(
            2, "Bakara", 256, tefsir = "t2", tefsirAdi = "Elmalılı", dil = "tr",
            icerik = "<p style=\"color:#000000\">Dinde zorlama yoktur. $uzunTurkce</p>" +
                // Dış kaynak hiç açılmamalı (ağ erişimi kapalı)
                "<img src=\"http://127.0.0.1:9/iz.png\" alt=\"x\"/>",
        ),
    )

    private suspend fun uret(tema: PdfTema, ad: String = "defter.pdf") =
        MasaustuPdfUretici().uret(
            File(klasor, ad).toOkioPath(), "Deneme Defteri", "Açıklama: şğı", ogeler, tema,
            yaziTipleri = yaziTipleri, secenekler = PdfSecenekleri(dil = "tr"),
        )

    @Test fun acikPdfUretilirMetinVeYaziTipiGomulur() = runTest {
        val yollar = uret(PdfTema.ACIK)
        assertEquals(listOf(File(klasor, "defter.pdf").toOkioPath()), yollar)
        Loader.loadPDF(File(klasor, "defter.pdf")).use { pdf ->
            assertTrue(pdf.numberOfPages >= 3, "kapak, içindekiler ve içerik ayrı sayfada olmalı")
            val metin = PDFTextStripper().getText(pdf)
            assertTrue("Deneme Defteri" in metin)
            assertTrue("Dinde zorlama yoktur" in metin)
            // Türkçe harfler yerleşik PDF yazı tipiyle kaybolmaz
            assertTrue("Ğüşıöç" in metin, "Türkçe harfler kayıp")
            val fontlar = pdf.pages.flatMap { p -> p.resources.fontNames.map { p.resources.getFont(it).name } }
            assertTrue(fontlar.any { "Amiri" in it }, "Amiri gömülmemiş: $fontlar")
        }
        // Geçici dosya kalmaz
        assertTrue(klasor.listFiles()!!.none { it.name.endsWith(".yaziliyor") })
    }

    @Test fun pdfYerImleriBolumleriGosterir() = runTest {
        uret(PdfTema.ACIK)
        Loader.loadPDF(File(klasor, "defter.pdf")).use { pdf ->
            val anahat = pdf.documentCatalog.documentOutline
            assertTrue(anahat != null, "PDF yer imleri (/Outlines) yok")
            val adlar = anahat.children().map { it.title }
            // Kapak başlığı (h1) + içindekiler + iki bölüm
            assertEquals(4, adlar.size, adlar.toString())
            assertEquals("Deneme Defteri", adlar.first())
            assertTrue(adlar.any { "255" in it } && adlar.any { "256" in it }, adlar.toString())
            // Yer imi bölümün sayfasına gider
            assertTrue(anahat.children().all { it.findDestinationPage(pdf) != null })
        }
    }

    @Test fun pdfYerImleriTurkceHarfleriBirlesikKorur() = runTest {
        // Ayrık işaretli (NFD) yazım da yer iminde birleşik "İhlâs" olur
        val nfd = "I\u0307hla\u0302s"
        val o = listOf(DisaAktarmaOgesi(112, nfd, 1, tefsir = "t2", tefsirAdi = "Elmalılı", dil = "tr", icerik = "<p>Kul hüvallâhü ehad.</p>"))
        MasaustuPdfUretici().uret(
            File(klasor, "ihlas.pdf").toOkioPath(), "Şerhler", "", o, PdfTema.ACIK,
            yaziTipleri = yaziTipleri, secenekler = PdfSecenekleri(dil = "tr"),
        )
        Loader.loadPDF(File(klasor, "ihlas.pdf")).use { pdf ->
            val adlar = assertNotNull(pdf.documentCatalog.documentOutline).children().map { it.title }
            assertTrue(adlar.any { "İhlâs" in it && "Elmalılı" in it }, adlar.toString())
            assertEquals("Şerhler", adlar.first())
        }
    }

    @Test fun koyuPdfHerSayfadaKoyuZeminTasir() = runTest {
        val yollar = uret(PdfTema.KOYU)
        assertEquals(listOf(File(klasor, "defter-koyu.pdf").toOkioPath()), yollar)
        assertFalse(File(klasor, "defter.pdf").exists())
        Loader.loadPDF(File(klasor, "defter-koyu.pdf")).use { pdf ->
            val cizici = PDFRenderer(pdf)
            for (i in 0 until pdf.numberOfPages) {
                val g = cizici.renderImage(i, 0.3f)
                // Köşeler (sayfa boşluğu dahil) beyaz kalmaz
                for ((x, y) in listOf(1 to 1, g.width - 2 to g.height - 2)) {
                    val rgb = g.getRGB(x, y)
                    val parlaklik = ((rgb shr 16 and 0xFF) + (rgb shr 8 and 0xFF) + (rgb and 0xFF)) / 3
                    assertTrue(parlaklik < 80, "sayfa ${i + 1} köşesi açık renk: $parlaklik")
                }
            }
        }
    }

    @Test fun koyuTemadaSiyahYaziAciklasir() {
        val html = PdfHtmlUretici().uret("D", "", ogeler, PdfTema.KOYU, yaziTipleri = emptyList(), secenekler = PdfSecenekleri(dil = "tr"))
        assertFalse("color:#000000" in html.replace(" ", ""), "kontrast koruması uygulanmamış")
        val hazir = MasaustuPdfUretici.masaustuIcinHazirla(html, koyu = true)
        assertTrue("-fs-table-paginate" in hazir)
    }

    @Test fun ikisiBirdenIkiAyriPdf() = runTest {
        val yollar = uret(PdfTema.IKISI)
        assertEquals(
            listOf(File(klasor, "defter.pdf"), File(klasor, "defter-koyu.pdf")).map { it.toOkioPath() },
            yollar,
        )
        for (y in yollar) assertTrue(File(y.toString()).readBytes().copyOfRange(0, 5).decodeToString() == "%PDF-")
    }

    /**
     * Gerçek Beydavî (Tefsir Sitesi) HTML'i satır içi `font-family: Verdana`,
     * `<font face="Verdana">` ve `font:` kısaltması taşır; Taberî Arapçadır.
     * Kaynağın yazı tipi adları gömülü zinciri bozarsa "ı", "ş" "#" olur.
     */
    @Test fun kaynakYaziTipiAyarlariTurkceHarfleriBozmaz() = runTest {
        val beydavi = """<h1><font face="Verdana"><span style="font-size: 16.0pt; color: red">BEYDÂVÎ TEFSİRİ: </span></font></h1>
<p class="MsoNormal" align="center" style="text-align: center; line-height: 23pt" dir="ltr"><b>
<span style="font-size: 13pt; line-height: 115%; font-family: &quot;Verdana&quot;; color: blue">Envâru't - Tenzîl</span></b></p>
<p class="MsoNormal" dir="ltr"><font face="Verdana"><span style="font-size: 13pt; color: red">Şâfiî İğneada</span></font></p>
<p class="MsoNormal" style="text-align: justify; text-indent: 33pt" dir="ltr">
<span style="font-size: 10pt; font-family: Verdana">Öz Arapların hatiplerine en kısa <span style="color: blue">sûresi</span>nin
bir benzerini getirmeleri için meydan okudu.</span>
<span style="font: italic 10pt Tahoma">ğüşıöç</span></p>"""
        val taberi = """<p dir="rtl" style="font-family: 'Traditional Arabic'"><span lang="AR-SA" style="font-size: 16pt">الْحَمْدُ لِلَّهِ رَبِّ الْعَالَمِينَ</span></p>"""
        val o = listOf(
            DisaAktarmaOgesi(1, "Fâtiha", 2, tefsir = "001-001", tefsirAdi = "Beydavi", dil = "tr", icerik = beydavi),
            DisaAktarmaOgesi(1, "Fâtiha", 2, tefsir = "005-001", tefsirAdi = "Taberî", dil = "ar", icerik = taberi),
        )
        MasaustuPdfUretici().uret(
            File(klasor, "bt.pdf").toOkioPath(), "Beydavi Taberi", "", o, PdfTema.ACIK,
            yaziTipleri = yaziTipleri, secenekler = PdfSecenekleri(dil = "tr"),
        )
        Loader.loadPDF(File(klasor, "bt.pdf")).use { pdf ->
            val metin = PDFTextStripper().getText(pdf)
            assertFalse("#" in metin, "yedek yazı tipine düşülmüş: $metin")
            for (s in listOf("Arapların", "kısa", "Şâfiî", "İğneada", "ğüşıöç", "TEFSİRİ")) assertTrue(s in metin, "eksik: $s")
            assertTrue("الحمد" in metin.replace(Regex("[\\u064B-\\u0652\\u0670]"), "") || "ﺍﻟﺤﻤﺪ" in metin || metin.any { it in '\u0600'..'\u06FF' || it in '\uFE70'..'\uFEFF' }, "Arapça metin yok")
        }
    }

    @Test fun kaynakYaziTipiBildirimleriCikarilir() {
        val belge = org.jsoup.Jsoup.parse(
            """<body><p style="font-family: Verdana; color: red">a</p><span style="font: 10pt Tahoma">b</span>""" +
                """<font face="Arial">c</font><b style="font-size: 12pt; font-weight: bold">d</b></body>""",
        )
        MasaustuPdfUretici.yaziTipiZinciriniKoru(belge)
        assertEquals("color: red", belge.selectFirst("p")!!.attr("style"))
        assertFalse(belge.selectFirst("span")!!.hasAttr("style"))
        assertFalse(belge.selectFirst("font")!!.hasAttr("face"))
        assertEquals("font-size: 12pt; font-weight: bold", belge.selectFirst("b")!!.attr("style"))
    }

    @Test fun fontFaceVeriAdresleriCikarilir() {
        val html = PdfHtmlUretici().uret("D", "", ogeler, PdfTema.ACIK, yaziTipleri = yaziTipleri)
        assertTrue("@font-face" in html)
        val hazir = MasaustuPdfUretici.masaustuIcinHazirla(html, koyu = false)
        assertFalse("@font-face" in hazir)
        assertFalse("font/ttf;base64" in hazir)
        assertTrue("font-family: \"Amiri\"" in hazir)
    }

    @Test fun turkceVeArapcaMetinPdfdeEksiksizCikar() = runTest {
        val turkce = "Arapların hatiplerine en kısa, İstanbul, şığçöü ĞŞÇÖÜ"
        val kisaOgeler = listOf(
            DisaAktarmaOgesi(1, "Fâtiha", 1, tefsir = "t1", tefsirAdi = "Beydâvî", dil = "tr", icerik = "<p>$turkce</p>"),
            DisaAktarmaOgesi(1, "Fâtiha", 2, tefsir = "t2", tefsirAdi = "Taberî", dil = "ar",
                icerik = "<p>الحمد لله رب العالمين</p><p>Arapça bölümde Türkçe: ılık İzmir</p>"),
        )
        for (dil in listOf("tr", "ar")) {
            val ad = "harf-$dil.pdf"
            MasaustuPdfUretici().uret(
                File(klasor, ad).toOkioPath(), "Kısa İçerik", "şığ", kisaOgeler, PdfTema.ACIK,
                yaziTipleri = yaziTipleri, secenekler = PdfSecenekleri(dil = dil),
            )
            Loader.loadPDF(File(klasor, ad)).use { pdf ->
                val metin = PDFTextStripper().getText(pdf)
                assertFalse('#' in metin, "PDF metninde # var ($dil): $metin")
                assertFalse('\uFFFD' in metin, "PDF metninde U+FFFD var ($dil)")
                for (k in listOf("Arapların", "hatiplerine", "kısa", "İstanbul", "şığçöü", "ĞŞÇÖÜ", "ılık", "İzmir")) {
                    assertTrue(k in metin, "'$k' PDF metninde yok ($dil): $metin")
                }
                val fontlar = pdf.pages.flatMap { p -> p.resources.fontNames.map { p.resources.getFont(it).name } }
                assertTrue(fontlar.any { "DejaVu" in it }, "Latin yazı tipi gömülmemiş: $fontlar")
                assertTrue(fontlar.any { "Amiri" in it }, "Amiri gömülmemiş: $fontlar")
            }
        }
    }

    @Test fun sondakiBosSayfaAtilir() = runTest {
        val dosya = File(klasor, "kapakli.pdf")
        val png = java.io.ByteArrayOutputStream().also { o ->
            javax.imageio.ImageIO.write(java.awt.image.BufferedImage(600, 900, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", o)
        }.toByteArray()
        val kapak = KapakGorseli(png, "png", "image/png")
        MasaustuPdfUretici().uret(
            dosya.toOkioPath(), "Kapaklı", "", ogeler.take(1), PdfTema.ACIK, kapak = kapak,
            yaziTipleri = yaziTipleri, secenekler = PdfSecenekleri(dil = "tr"),
        )
        Loader.loadPDF(dosya).use { pdf ->
            val n = pdf.numberOfPages
            val son = PDFTextStripper().apply { startPage = n; endPage = n }.getText(pdf)
            assertTrue(son.isNotBlank(), "son sayfa boş")
        }
        // Elle eklenen boş sayfalar da atılır
        org.apache.pdfbox.pdmodel.PDDocument().use { d ->
            repeat(3) { d.addPage(org.apache.pdfbox.pdmodel.PDPage()) }
            d.save(File(klasor, "bos.pdf"))
        }
        MasaustuPdfUretici.sondakiBosSayfalariAt(File(klasor, "bos.pdf"))
        Loader.loadPDF(File(klasor, "bos.pdf")).use { assertEquals(1, it.numberOfPages) }
    }
}
