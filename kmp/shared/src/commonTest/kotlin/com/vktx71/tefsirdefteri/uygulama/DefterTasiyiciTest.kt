package com.vktx71.tefsirdefteri.uygulama

import kotlinx.coroutines.test.runTest
import okio.Path
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DefterTasiyiciTest {
    private val fs = FakeFileSystem()
    private val kaynak = "/telefon/Defterler".toPath()
    private val hedef = "/kart/Defterler".toPath()

    @AfterTest fun kapat() = fs.checkNoOpenFiles()

    private fun yaz(yol: Path, metin: String) {
        fs.createDirectories(yol.parent!!)
        fs.write(yol) { writeUtf8(metin) }
    }

    @Test fun kopyalarDogrularVeEskisiniSiler() = runTest {
        yaz(kaynak / "Kursi/Kursi.tdp", "{\"ad\":\"Kürsî\"}")
        yaz(kaynak / "Kursi/exports/Kursi.epub", "epub-baytlari")
        yaz(kaynak / "Fatiha/Fatiha.tdp", "{}")
        val asamalar = mutableListOf<TasimaIlerlemesi>()
        DefterTasiyici(fs).tasi(kaynak, hedef) { asamalar += it }

        assertFalse(fs.exists(kaynak))
        assertEquals("{\"ad\":\"Kürsî\"}", fs.read(hedef / "Kursi/Kursi.tdp") { readUtf8() })
        assertEquals("epub-baytlari", fs.read(hedef / "Kursi/exports/Kursi.epub") { readUtf8() })
        assertTrue(fs.exists(hedef / "Fatiha/Fatiha.tdp"))
        val sirali = asamalar.map { it.asama }.distinct()
        assertEquals(TasimaIlerlemesi.Asama.entries, sirali)
        assertEquals(1f, asamalar.last().oran)
    }

    @Test fun hedefteAyniDosyaVarsaHicbirSeyDegismez() = runTest {
        yaz(kaynak / "Kursi/Kursi.tdp", "yeni")
        yaz(kaynak / "Kursi/notlar.txt", "not")
        yaz(hedef / "Kursi/Kursi.tdp", "eski")
        assertFailsWith<TasimaHatasi> { DefterTasiyici(fs).tasi(kaynak, hedef) }
        assertEquals("yeni", fs.read(kaynak / "Kursi/Kursi.tdp") { readUtf8() })
        assertEquals("eski", fs.read(hedef / "Kursi/Kursi.tdp") { readUtf8() })
        assertFalse(fs.exists(hedef / "Kursi/notlar.txt"))
    }

    @Test fun kaynakYoksaHedefKlasoruAcilir() = runTest {
        DefterTasiyici(fs).tasi(kaynak, hedef)
        assertTrue(fs.exists(hedef))
    }

    @Test fun boyutToplanir() {
        yaz(kaynak / "a/b.txt", "12345")
        yaz(kaynak / "c.txt", "123")
        assertEquals(8L, DefterTasiyici(fs).boyut(kaynak))
        assertEquals(0L, DefterTasiyici(fs).boyut("/yok".toPath()))
    }
}
