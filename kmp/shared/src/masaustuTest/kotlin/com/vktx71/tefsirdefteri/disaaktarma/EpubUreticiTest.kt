package com.vktx71.tefsirdefteri.disaaktarma

import java.io.ByteArrayInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import okio.FileSystem
import okio.Path.Companion.toOkioPath

class EpubUreticiTest {
    private data class Girdi(val ad: String, val yontem: Int, val veri: ByteArray)

    private fun ac(epub: ByteArray): List<Girdi> {
        val sonuc = mutableListOf<Girdi>()
        ZipInputStream(ByteArrayInputStream(epub)).use { z ->
            while (true) {
                val e: ZipEntry = z.nextEntry ?: break
                sonuc += Girdi(e.name, e.method, z.readBytes())
            }
        }
        return sonuc
    }

    private fun List<Girdi>.metin(ad: String) = first { it.ad == ad }.veri.decodeToString()

    private val yaziTipleri = listOf(YaziTipi("Amiri-Regular.ttf", "normal", ByteArray(5000) { (it % 7).toByte() }))

    private fun uret(
        ogeler: List<DisaAktarmaOgesi> = Ornek.ogeler(),
        kapak: KapakGorseli? = KapakGorseli(byteArrayOf(-1, -40, -1, 1, 2), ".jpg", "image/jpeg"),
        secenekler: EpubSecenekleri = EpubSecenekleri(),
    ) = ac(EpubUretici(degistirilme = "2026-12-02T00:00:00Z").uret("Fatiha <Defteri>", "Açıklama & not", ogeler, kapak, yaziTipleri, secenekler))

    @Test fun kaynakBicimiOkuyucuyaUyarlanirBolumlerIyiBicimli() {
        val paragraf = """<p style="line-height: 19pt; font-size: 10pt; font-family: Verdana; margin: 7pt; text-indent: 33pt">""" +
            """Metin <span style="color: blue">mavi</span> <font color="black">siyah</font> <span style="font-size: 14pt">büyük</span></p>"""
        // Bölmeye uğrayacak kadar uzun içerik; gövde boyutu bütün içerikten bulunur
        val o = Ornek.ogeler().first().copy(icerik = paragraf.repeat(400))
        val g = uret(listOf(o))
        val bolumler = g.filter { it.ad.startsWith("EPUB/chapter_") }
        assertTrue(bolumler.size > 1)
        val f = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        for (b in bolumler) {
            f.newDocumentBuilder().parse(ByteArrayInputStream(b.veri))
            val m = b.veri.decodeToString()
            assertFalse(Regex("(line-height|font-size): [0-9.]+(pt|px)").containsMatchIn(m), m.take(500))
            assertFalse("font-family" in m || "black" in m || "color: blue" in m, m.take(500))
            assertTrue("font-size: 1.4em" in m && "margin: 0.7em" in m, m.take(500))
        }
        assertTrue("1px solid #767676" in g.metin("EPUB/style/default.css"))
    }

    @Test fun mimetypeIlkVeSikistirmasiz() {
        val g = uret()
        assertEquals("mimetype", g.first().ad)
        assertEquals(ZipEntry.STORED, g.first().yontem)
        assertEquals("application/epub+zip", g.first().veri.decodeToString())
        assertTrue(g.any { it.ad == "META-INF/container.xml" })
        assertTrue(g.any { it.ad == "EPUB/fonts/Amiri-Regular.ttf" })
        assertTrue(g.any { it.yontem == ZipEntry.DEFLATED })
    }

    @Test fun tumXmlGirdileriIyiBicimli() {
        val f = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        for (g in uret().filter { it.ad.endsWith(".xhtml") || it.ad.endsWith(".opf") || it.ad.endsWith(".ncx") || it.ad.endsWith(".xml") }) {
            f.newDocumentBuilder().parse(ByteArrayInputStream(g.veri))
        }
    }

    @Test fun opfVeGezinme() {
        val g = uret()
        val opf = g.metin("EPUB/content.opf")
        assertTrue("<dc:title>Fatiha &lt;Defteri&gt;</dc:title>" in opf)
        assertTrue("<dc:description>Açıklama &amp; not</dc:description>" in opf)
        assertTrue("properties=\"cover-image\"" in opf && "href=\"cover.jpg\"" in opf)
        assertTrue("properties=\"nav\"" in opf)
        assertTrue("2026-12-02T00:00:00Z" in opf)
        val spine = opf.substringAfter("<spine").substringBefore("</spine>")
        val sira = Regex("idref=\"([^\"]+)\"").findAll(spine).map { it.groupValues[1] }.toList()
        assertEquals(listOf("cover_page", "title_page", "nav"), sira.take(3))
        assertTrue(sira.drop(3).all { it.startsWith("chapter_") })
        val nav = g.metin("EPUB/nav.xhtml")
        assertTrue("<a href=\"chapter_0001.xhtml\">Fâtiha - Ayet 1 - Beydavi Tefsiri</a>" in nav)
        assertTrue("İçindekiler" in nav)
        assertTrue("Ayet 2-3" in g.metin("EPUB/toc.ncx"))
        assertTrue("Açıklama &amp; not" in g.metin("EPUB/title_page.xhtml"))
        assertTrue("src=\"cover.jpg\"" in g.metin("EPUB/cover_page.xhtml"))
    }

    @Test fun icindekilerVeKapakKapatilabilir() {
        val g = uret(secenekler = EpubSecenekleri(kapakDahil = false, icindekilerDahil = false))
        val opf = g.metin("EPUB/content.opf")
        assertFalse(g.any { it.ad.startsWith("EPUB/cover") })
        assertFalse("idref=\"nav\"" in opf)
        assertTrue(g.any { it.ad == "EPUB/nav.xhtml" }) // EPUB 3 zorunlu
    }

    @Test fun arapcaBolumSagdanSola() {
        val g = uret()
        val bolum = g.filter { it.ad.startsWith("EPUB/chapter_") }.map { it.veri.decodeToString() }
            .first { "Tefsir et-Taberi" in it }
        // Başlık belgenin dilinde (div dışında), içerik Arapça kapta
        assertTrue(Regex("</h2>\\s*<div lang=\"ar\" dir=\"rtl\">").containsMatchIn(bolum), bolum)
        assertTrue("الحمد لله" in bolum)
        assertTrue("style/default.css" in bolum)
        val css = g.metin("EPUB/style/default.css")
        assertTrue("url(\"../fonts/Amiri-Regular.ttf\")" in css && "[dir=\"rtl\"]" in css)
    }

    @Test fun uzunIcerikParcalanirBaslikYalnizIlkte() {
        val uzun = Ornek.ogeler().first().copy(icerik = ("<p>" + "metin ".repeat(200) + "</p>").repeat(150))
        val g = uret(listOf(uzun))
        val bolumler = g.filter { it.ad.startsWith("EPUB/chapter_") }
        assertTrue(bolumler.size > 1)
        assertTrue("<h2>" in bolumler[0].veri.decodeToString())
        assertTrue(bolumler.drop(1).none { "<h2>" in it.veri.decodeToString() })
        assertTrue(bolumler.drop(1).all { "(devam)</title>" in it.veri.decodeToString() })
        val nav = g.metin("EPUB/nav.xhtml")
        assertEquals(1, Regex("<li>").findAll(nav).count())
    }

    @Test fun bosIcerikIletisi() {
        val o = Ornek.ogeler().last()
        val bolum = uret(listOf(o)).first { it.ad == "EPUB/chapter_0001.xhtml" }.veri.decodeToString()
        assertTrue("Bu tefsirde ilgili ayet bulunmamaktadır." in bolum)
    }

    @Test fun dosyayaAtomikYazilir() {
        val klasor = kotlin.io.path.createTempDirectory("epub").toFile()
        val hedef = klasor.resolve("alt/kitap.epub").toOkioPath()
        EpubUretici().dosyayaYaz(FileSystem.SYSTEM, hedef, "A", "", Ornek.ogeler())
        assertTrue(FileSystem.SYSTEM.exists(hedef))
        assertEquals(listOf("kitap.epub"), FileSystem.SYSTEM.list(hedef.parent!!).map { it.name })
        klasor.deleteRecursively()
    }

    @Test fun crcDogru() {
        val v = "Tefsir Defteri".encodeToByteArray()
        val j = java.util.zip.CRC32().apply { update(v) }.value
        assertEquals(j, Crc32.hesapla(v))
    }
}
