package com.vktx71.tefsirdefteri.disaaktarma

import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDNamedDestination
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** eksik-listesi-carbon Bölüm 4 Önemli maddeleri (dışa aktarma). */
class Onemli46DisaAktarmaTest {
    private fun girdiler(epub: ByteArray): Map<String, String> {
        val sonuc = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(epub)).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                sonuc[e.name] = z.readBytes().decodeToString()
            }
        }
        return sonuc
    }

    private fun epub(dil: String) = girdiler(
        EpubUretici(degistirilme = "2026-12-05T00:00:00Z").uret("Defter", "", Ornek.ogeler(), null, emptyList(), EpubSecenekleri(dil = dil)),
    )

    // Madde 44
    @Test fun arapcaEpubSayfaIlerlemesiSagdanSola() {
        val opf = epub("ar").getValue("EPUB/content.opf")
        assertTrue("<spine toc=\"ncx\" page-progression-direction=\"rtl\">" in opf)
        val tr = epub("tr").getValue("EPUB/content.opf")
        assertFalse("page-progression-direction" in tr)
    }

    @Test fun ncxDerinligiBolumVarkenBir() {
        val ncx = epub("tr").getValue("EPUB/toc.ncx")
        assertTrue("<meta content=\"1\" name=\"dtb:depth\"/>" in ncx)
    }

    /** Skia (Chromium yazdırma) düzenine benzer en küçük PDF: klasik xref, katalogda /Dests. */
    private fun skiaBenzeriPdf(hedefler: List<String>): ByteArray {
        val nesneler = mutableListOf<String>()
        nesneler += "<< /Type /Catalog /Pages 2 0 R /Dests 5 0 R >>"
        nesneler += "<< /Type /Pages /Kids [3 0 R 4 0 R] /Count 2 >>"
        nesneler += "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] >>"
        nesneler += "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] >>"
        nesneler += "<< " + hedefler.withIndex().joinToString(" ") { (i, h) -> "/$h [${3 + i % 2} 0 R /XYZ 0 800 0]" } + " >>"
        val b = StringBuilder("%PDF-1.4\n%\u00e2\u00e3\n")
        val konum = mutableListOf<Int>()
        for ((i, n) in nesneler.withIndex()) {
            konum += b.length
            b.append("${i + 1} 0 obj\n$n\nendobj\n")
        }
        val x = b.length
        b.append("xref\n0 ${nesneler.size + 1}\n0000000000 65535 f \n")
        for (k in konum) b.append(k.toString().padStart(10, '0')).append(" 00000 n \n")
        b.append("trailer\n<< /Size ${nesneler.size + 1} /Root 1 0 R >>\nstartxref\n$x\n%%EOF\n")
        return b.toString().toByteArray(Charsets.ISO_8859_1)
    }

    // Madde 45
    @Test fun pdfeYerImleriEklenirVeHedefeBaglanir() {
        val pdf = skiaBenzeriPdf(listOf("kapak", "section_0", "section_1"))
        val imler = listOf("Defter ادب" to "kapak", "İçindekiler" to "icindekiler", "Fatiha - Ayet 1" to "section_0", "Ayet 2" to "section_1")
        val (yeni, sayi) = PdfYerImleri.ekle(pdf, imler)
        assertEquals(3, sayi) // içindekiler hedefi yok, atlanır
        assertTrue(yeni.copyOfRange(0, pdf.size).contentEquals(pdf)) // artımlı: özgün baytlar aynı
        Loader.loadPDF(yeni).use { d ->
            val ana = assertNotNull(d.documentCatalog.documentOutline)
            val basliklar = ana.children().map { it.title }
            assertEquals(listOf("Defter ادب", "Fatiha - Ayet 1", "Ayet 2"), basliklar)
            val ikinci = ana.children().drop(1).first()
            val hedef = ikinci.destination as PDNamedDestination
            val sayfa = d.documentCatalog.findNamedDestinationPage(hedef) as PDPageDestination
            assertEquals(1, d.pages.indexOf(sayfa.page))
        }
    }

    @Test fun hedefYoksaPdfDegismez() {
        val pdf = skiaBenzeriPdf(listOf("baska"))
        val (yeni, sayi) = PdfYerImleri.ekle(pdf, listOf("A" to "kapak"))
        assertEquals(0, sayi)
        assertTrue(yeni.contentEquals(pdf))
        assertTrue(PdfYerImleri.ekle("bozuk".toByteArray(), listOf("A" to "kapak")).second == 0)
    }

    @Test fun pdfHtmlYerImleriKapakIcindekilerVeBolumler() {
        val ogeler = Ornek.ogeler()
        val imler = PdfHtmlUretici().yerImleri("Defter", ogeler)
        assertEquals("Defter" to PdfHtmlUretici.KAPAK_CAPASI, imler[0])
        assertEquals(PdfHtmlUretici.ICINDEKILER_CAPASI, imler[1].second)
        assertEquals(ogeler.size + 2, imler.size)
        val html = PdfHtmlUretici().uret("Defter", "", ogeler, PdfTema.ACIK)
        for ((_, c) in imler) assertTrue("id=\"$c\"" in html, c)
    }

    // Madde 47
    @Test fun koyuPdfHerBlokAyriSatirdaSayfaSonuSatirlarArasinda() {
        val html = PdfHtmlUretici().uret("Defter", "", Ornek.ogeler(), PdfTema.KOYU)
        val satirlar = Regex("<td class=\"koyu-icerik\">").findAll(html).count()
        assertEquals(Ornek.ogeler().size + 2, satirlar) // kapak + içindekiler + bölümler
        assertTrue("<tr class=\"sayfa-sonu\"><td class=\"koyu-icerik\"><div class=\"cover-page\"" in html)
        assertTrue("tr.sayfa-sonu { break-after: page;" in html)
        // Masaüstü basıcısı tablosuz: bölümler normal akışta, @page zemini boyalı
        val masaustu = PdfHtmlUretici(koyuSayfaTablosu = false).uret("Defter", "", Ornek.ogeler(), PdfTema.KOYU)
        assertFalse("koyu-sayfa\"" in masaustu)
        assertTrue("@page { margin: 2cm; background-color: ${KoyuPdfRenkleri.ZEMIN}; }" in masaustu)
    }
}
