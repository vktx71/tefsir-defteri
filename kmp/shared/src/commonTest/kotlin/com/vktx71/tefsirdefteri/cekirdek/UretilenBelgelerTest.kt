package com.vktx71.tefsirdefteri.cekirdek

import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UretilenBelgelerTest {
    private val fs = FakeFileSystem()
    private val kok = "/defter/exports".toPath()

    @Test
    fun yalnizBelgeleriEnYenidenEskiyeListeler() {
        fs.createDirectories(kok / "alt")
        fs.write(kok / "eski.epub") { writeUtf8("a") }
        fs.write(kok / "not.txt") { writeUtf8("x") }
        fs.write(kok / "alt" / "yeni.PDF") { writeUtf8("abc") }
        val liste = UretilenBelgeler.listele(fs, kok)
        assertEquals(setOf("yeni.PDF", "eski.epub"), liste.map { it.yol.name }.toSet())
        assertEquals(2, liste.size)
        assertEquals(DisaAktarmaBicimi.PDF, liste.first { it.yol.name == "yeni.PDF" }.bicim)
        assertEquals(3L, liste.first { it.yol.name == "yeni.PDF" }.boyut)
    }

    @Test
    fun olmayanKlasorBosDoner() {
        assertTrue(UretilenBelgeler.listele(fs, "/yok".toPath()).isEmpty())
    }

    @Test
    fun silmeBosAltKlasoruKaldirirKokuKoruyor() {
        fs.createDirectories(kok / "alt")
        fs.write(kok / "alt" / "a.html") { writeUtf8("x") }
        assertTrue(UretilenBelgeler.sil(fs, kok / "alt" / "a.html", kok))
        assertFalse(fs.exists(kok / "alt"))
        assertTrue(fs.exists(kok))
    }

    @Test
    fun boyutMetni() {
        assertEquals("512 B", UretilenBelgeler.boyutMetni(512))
        assertEquals("2 KB", UretilenBelgeler.boyutMetni(2048))
        assertEquals("1,5 MB", UretilenBelgeler.boyutMetni(1024L * 1536))
    }
}
