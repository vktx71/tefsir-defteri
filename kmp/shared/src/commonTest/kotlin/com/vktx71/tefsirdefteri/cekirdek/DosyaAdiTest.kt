package com.vktx71.tefsirdefteri.cekirdek

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DosyaAdiTest {
    @Test fun masaustuyleAyniSonuc() {
        // Masaüstü safe_filename çıktılarıyla karşılaştırıldı
        assertEquals("Ayetul-Kursi Calismasi", DosyaAdi.guvenli("Âyetü'l-Kürsî Çalışması"))
        assertEquals("Kuran", DosyaAdi.guvenli("Kur'an"))
        assertEquals("a_b", DosyaAdi.guvenli("a/b"))
        assertEquals("a.b", DosyaAdi.guvenli("a...b"))
        assertEquals("_CON", DosyaAdi.guvenli("CON"))
        assertEquals("_com1.txt", DosyaAdi.guvenli("com1.txt"))
        assertEquals("defter", DosyaAdi.guvenli(".."))
        assertEquals("", DosyaAdi.guvenli("تفسير", ""))
        assertEquals(DosyaAdi.EN_UZUN_AD, DosyaAdi.guvenli("a".repeat(200)).length)
    }

    @Test fun kimlikDenetimi() {
        assertTrue(DosyaAdi.kimlikGuvenliMi("005"))
        assertTrue(DosyaAdi.kimlikGuvenliMi("001_taberi"))
        assertFalse(DosyaAdi.kimlikGuvenliMi(".."))
        assertFalse(DosyaAdi.kimlikGuvenliMi("a/b"))
        assertFalse(DosyaAdi.kimlikGuvenliMi(""))
    }
}
