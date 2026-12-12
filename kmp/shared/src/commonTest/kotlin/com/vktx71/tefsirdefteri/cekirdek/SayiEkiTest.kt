package com.vktx71.tefsirdefteri.cekirdek

import kotlin.test.Test
import kotlin.test.assertEquals

class SayiEkiTest {
    @Test fun yonelmeEki() {
        val beklenen = mapOf(
            1 to "1'e", 2 to "2'ye", 3 to "3'e", 4 to "4'e", 5 to "5'e", 6 to "6'ya", 7 to "7'ye",
            8 to "8'e", 9 to "9'a", 10 to "10'a", 16 to "16'ya", 20 to "20'ye", 30 to "30'a", 40 to "40'a",
            50 to "50'ye", 60 to "60'a", 70 to "70'e", 80 to "80'e", 90 to "90'a", 100 to "100'e",
            1000 to "1000'e", 286 to "286'ya", 110 to "110'a", 0 to "0'a",
        )
        for ((n, e) in beklenen) assertEquals(e, SayiEki.yonelme(n), "$n")
    }

    @Test fun bulunmaVeAyrilmaEki() {
        assertEquals("3'te", SayiEki.bulunma(3))
        assertEquals("6'da", SayiEki.bulunma(6))
        assertEquals("40'ta", SayiEki.bulunma(40))
        assertEquals("60'ta", SayiEki.bulunma(60))
        assertEquals("100'de", SayiEki.bulunma(100))
        assertEquals("5'ten", SayiEki.ayrilma(5))
        assertEquals("9'dan", SayiEki.ayrilma(9))
    }
}
