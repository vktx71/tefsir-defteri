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

    @Test fun fontFaceVeriAdresleriCikarilir() {
        val html = PdfHtmlUretici().uret("D", "", ogeler, PdfTema.ACIK, yaziTipleri = yaziTipleri)
        assertTrue("@font-face" in html)
        val hazir = MasaustuPdfUretici.masaustuIcinHazirla(html, koyu = false)
        assertFalse("@font-face" in hazir)
        assertFalse("font/ttf;base64" in hazir)
        assertTrue("font-family: \"Amiri\"" in hazir)
    }
}
