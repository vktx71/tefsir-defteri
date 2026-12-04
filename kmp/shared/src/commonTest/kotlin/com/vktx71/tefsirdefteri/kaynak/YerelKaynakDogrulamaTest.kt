package com.vktx71.tefsirdefteri.kaynak

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Madde 61: standart kodlamalar ve bozuk dosya_kalibi'nin ekleme anında reddi. */
class YerelKaynakDogrulamaTest {
    @Test fun bozukKalipReddedilir() {
        Sablon.dogrula("{tefsir_dizin}/{sure_no:03d}/{ayet_no:03d}.htm")
        Sablon.dogrula("{{sabit}}/{sure_no}.htm")
        assertFailsWith<Sablon.SablonHatasi> { Sablon.dogrula("{tefsir_dizin/{sure_no}.htm") }
        assertFailsWith<Sablon.SablonHatasi> { Sablon.dogrula("{tefsir-dizin}/{sure_no}.htm") }
        assertFailsWith<Sablon.SablonHatasi> { Sablon.dogrula("t}/{sure_no}.htm") }
        assertFailsWith<Sablon.SablonHatasi> { Sablon.dogrula("{sure_no:3x}.htm") }
    }

    @Test fun standartKodlamalarTaninir() {
        // Yerleşik beş kodlamanın dışındakiler de (Python codecs gibi) kabul edilir
        for (ad in listOf("cp1252", "CP1251", "koi8_r", "shift_jis", "utf-16", "iso-8859-6", "windows-1256", "utf_8")) {
            assertTrue(Kodlama.destekleniyor(ad), ad)
        }
        assertFalse(Kodlama.destekleniyor("olmayan-kodlama"))
        // cp1252'de 0x80 avro işaretidir
        assertEquals("€5", Kodlama.coz(byteArrayOf(0x80.toByte(), '5'.code.toByte()), "cp1252"))
        // KOI8-R: 0xF0 0xD2 0xC9 = "При"
        assertEquals("При", Kodlama.katiCoz(byteArrayOf(0xF0.toByte(), 0xD2.toByte(), 0xC9.toByte()), "koi8_r"))
        // Katı çözmede geçersiz dizi null döner
        assertNull(Kodlama.katiCoz(byteArrayOf(0x81.toByte(), 0x7F), "shift_jis"))
    }
}
