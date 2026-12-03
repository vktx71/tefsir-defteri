package com.vktx71.tefsirdefteri.disaaktarma

import java.io.File
import java.io.IOException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** O09 ve O11: PDF denemeye özgü geçici dosyaya yazılır, atomik olarak yayımlanır. */
class PdfYayimlamaTest {
    private val klasor = kotlin.io.path.createTempDirectory("pdf").toFile()

    @AfterTest fun temizle() {
        klasor.deleteRecursively()
    }

    @Test fun geciciDosyaHedefKlasordeVeDenemeyeOzgu() {
        val hedef = File(klasor, "alt/kitap.pdf")
        val a = PdfYayimlama.geciciDosya(hedef)
        val b = PdfYayimlama.geciciDosya(hedef)
        assertEquals(hedef.parentFile.canonicalFile, a.parentFile.canonicalFile)
        assertTrue(a.name.startsWith(".kitap.pdf.") && a.name.endsWith(".yaziliyor"))
        assertTrue(a != b)
    }

    @Test fun oncekiPdfAtomikOlarakDegisir() {
        val hedef = File(klasor, "kitap.pdf").apply { writeText("eski") }
        val gecici = PdfYayimlama.geciciDosya(hedef).apply { writeText("yeni") }
        PdfYayimlama.yayimla(gecici, hedef)
        assertEquals("yeni", hedef.readText())
        assertFalse(gecici.exists())
        assertEquals(listOf("kitap.pdf"), klasor.list()!!.toList())
    }

    @Test fun bosPdfYayimlanmazOncekiKorunur() {
        val hedef = File(klasor, "kitap.pdf").apply { writeText("eski") }
        val gecici = PdfYayimlama.geciciDosya(hedef)
        assertFailsWith<IOException> { PdfYayimlama.yayimla(gecici, hedef) }
        assertEquals("eski", hedef.readText())
    }
}
