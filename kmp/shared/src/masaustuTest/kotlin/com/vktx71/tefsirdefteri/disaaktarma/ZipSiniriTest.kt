package com.vktx71.tefsirdefteri.disaaktarma

import java.util.zip.ZipFile
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import okio.Buffer
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import okio.Path.Companion.toPath
import okio.buffer

/** O17: ZIP girdi ve konum sınırları, akışla yazma. O09: denemeye özgü geçici dosya ve iptal. */
class ZipSiniriTest {
    private fun geciciKlasor() = kotlin.io.path.createTempDirectory("zip").toFile()

    @Test fun girdiSiniriTamOlarakDoluyorFazlasiReddedilir() {
        val klasor = geciciKlasor()
        try {
            val dosya = klasor.resolve("cok.zip")
            FileSystem.SYSTEM.sink(dosya.toOkioPath()).buffer().use { sink ->
                val zip = ZipYazici(sink)
                repeat(ZipYazici.EN_FAZLA_GIRDI) { zip.ekle("g$it", byteArrayOf(it.toByte()), saklanmis = true) }
                val hata = assertFailsWith<ZipSiniriAsildi> { zip.ekle("fazla", byteArrayOf(1), saklanmis = true) }
                assertTrue("65535" in hata.message!!)
                zip.bitir()
            }
            // Merkezi dizindeki 16 bitlik sayı taşmadı: bütün girdiler okunur
            ZipFile(dosya).use { assertEquals(ZipYazici.EN_FAZLA_GIRDI, it.size()) }
        } finally {
            klasor.deleteRecursively()
        }
    }

    @Test fun konumSiniriAsilinca() {
        val zip = ZipYazici(null, enFazlaGirdi = 100, enFazlaKonum = 200)
        zip.ekle("a", ByteArray(100), saklanmis = true)
        assertFailsWith<ZipSiniriAsildi> { zip.ekle("b", ByteArray(100), saklanmis = true) }
    }

    @Test fun merkeziDizinKonumSiniriniAsarsa() {
        val zip = ZipYazici(null, enFazlaGirdi = 100, enFazlaKonum = 150)
        zip.ekle("a", ByteArray(100), saklanmis = true) // 131 bayt
        assertFailsWith<ZipSiniriAsildi> { zip.bitir() }
    }

    @Test fun akisVeBellekAyniArsiv() {
        val bellek = ZipYazici().apply { ekle("mimetype", "x".encodeToByteArray(), saklanmis = true); ekle("a.txt", "metin ".repeat(50)) }.baytlar()
        val b = Buffer()
        ZipYazici(b).apply { ekle("mimetype", "x".encodeToByteArray(), saklanmis = true); ekle("a.txt", "metin ".repeat(50)); bitir() }
        assertContentEquals(bellek, b.readByteArray())
    }

    @Test fun epubDosyayaAkitilirVeOkunur() {
        val klasor = geciciKlasor()
        try {
            val hedef = klasor.resolve("k.epub").toOkioPath()
            EpubUretici(degistirilme = "2026-12-02T00:00:00Z").dosyayaYaz(FileSystem.SYSTEM, hedef, "A", "", Ornek.ogeler())
            val bellek = EpubUretici(degistirilme = "2026-12-02T00:00:00Z").uret("A", "", Ornek.ogeler())
            assertContentEquals(bellek, FileSystem.SYSTEM.read(hedef) { readByteArray() })
            ZipFile(hedef.toFile()).use { assertEquals("mimetype", it.entries().nextElement().name) }
        } finally {
            klasor.deleteRecursively()
        }
    }

    @Test fun iptalEdilenYazimOncekiKitabaDokunmaz() {
        val klasor = geciciKlasor()
        try {
            val hedef = klasor.resolve("k.epub").toOkioPath()
            FileSystem.SYSTEM.write(hedef) { writeUtf8("eski") }
            var bolum = 0
            assertFailsWith<IllegalStateException> {
                EpubUretici().dosyayaYaz(FileSystem.SYSTEM, hedef, "A", "", Ornek.ogeler(), iptalDenetimi = {
                    if (++bolum == 3) throw IllegalStateException("iptal")
                })
            }
            assertEquals("eski", FileSystem.SYSTEM.read(hedef) { readUtf8() })
            assertEquals(listOf("k.epub"), klasor.list()!!.toList())
            // Yayımlamadan hemen önceki denetim de hedefi korur
            assertFailsWith<IllegalStateException> {
                HtmlUretici().dosyayaYaz(FileSystem.SYSTEM, klasor.resolve("k.html").toOkioPath(), "A", "", Ornek.ogeler(), iptalDenetimi = {
                    throw IllegalStateException("iptal")
                })
            }
            assertEquals(listOf("k.epub"), klasor.list()!!.toList())
        } finally {
            klasor.deleteRecursively()
        }
    }

    @Test fun geciciYolDenemeyeOzgu() {
        val hedef = "/a/kitap.epub".toPath()
        val yollar = (1..50).map { benzersizGeciciYol(hedef) }.toSet()
        assertEquals(50, yollar.size)
        assertTrue(yollar.all { it.parent == hedef.parent && it.name.startsWith(".kitap.epub.") && it.name.endsWith(".yaziliyor") })
    }

    @Test fun htmlAkisIleAyniCikti() {
        val klasor = geciciKlasor()
        try {
            val hedef = klasor.resolve("k.html").toOkioPath()
            HtmlUretici().dosyayaYaz(FileSystem.SYSTEM, hedef, "A", "b", Ornek.ogeler())
            assertEquals(HtmlUretici().uret("A", "b", Ornek.ogeler()), FileSystem.SYSTEM.read(hedef) { readUtf8() })
        } finally {
            klasor.deleteRecursively()
        }
    }
}
