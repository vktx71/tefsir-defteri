package com.vktx71.tefsirdefteri.cekirdek

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class AyetAyristiriciTest {
    private fun ayetler(metin: String): List<AyetRef> {
        val s = AyetAyristirici.ayristir(metin)
        assertIs<AyristirmaSonucu.Basarili>(s, "\"$metin\" ayrıştırılamadı: $s")
        return s.ayetler
    }

    private fun hata(metin: String): AyristirmaHatasi {
        val s = AyetAyristirici.ayristir(metin)
        assertIs<AyristirmaSonucu.Hatali>(s, "\"$metin\" hata vermeliydi")
        return s.hata
    }

    private fun r(s: Int, vararg a: Int) = a.map { AyetRef(s, it) }

    @Test fun tekAyetBicimleri() {
        for (m in listOf("Bakara 255", "bakara 255", "BAKARA 255", "2:255", "2/255", "2 255", " 2 : 255 ", "Bakara:255", "Bakara: 255")) {
            assertEquals(r(2, 255), ayetler(m), m)
        }
        assertEquals(r(3, 7), ayetler("Âl-i İmrân 7"))
        assertEquals(r(3, 7), ayetler("ali imran 7"))
        assertEquals(r(112, 1), ayetler("İhlâs 1"))
    }

    @Test fun aralikVeListe() {
        assertEquals(r(2, 1, 2, 3, 4, 5), ayetler("2:1-5"))
        assertEquals(r(2, 1, 2, 3, 4, 5), ayetler("Bakara 1-5"))
        assertEquals(r(2, 1, 2, 3), ayetler("2:1–3"))
        assertEquals(r(2, 1, 2, 3), ayetler("2:1 - 3"))
        assertEquals(r(2, 1, 2, 3, 255), ayetler("2:1-3,255"))
        assertEquals(r(2, 1, 2, 3, 7, 8, 9), ayetler("2:1-3, 7-9"))
        assertEquals(r(2, 5), ayetler("2:5-5"))
    }

    @Test fun tumSure() {
        assertEquals(7, ayetler("1").size)
        assertEquals(7, ayetler("1:*").size)
        assertEquals(7, ayetler("Fâtiha").size)
        assertEquals(286, ayetler("Bakara").size)
        assertEquals(AyetRef(2, 286), ayetler("bakara").last())
    }

    @Test fun cokluBolum() {
        val a = ayetler("1; 2:255; 112")
        assertEquals(7 + 1 + 4, a.size)
        assertEquals(AyetRef(1, 1), a.first())
        assertEquals(AyetRef(112, 4), a.last())
        assertEquals(r(2, 255) + r(3, 5), ayetler("Bakara 255, Âl-i İmrân 5"))
        assertEquals(r(2, 255) + r(3, 5), ayetler("2:255\n3:5"))
        assertEquals(r(2, 255) + r(3, 5), ayetler("2:255, 3:5"))
        // Ayet kısmı olmayan bölümden sonraki sayı yeni suredir
        assertEquals(7 + 286, ayetler("1, 2").size)
    }

    @Test fun girdiSirasiKorunurVeTekrarAtilir() {
        assertEquals(r(2, 5) + r(1, 1), ayetler("2:5; 1:1"))
        assertEquals(r(2, 1, 2, 3, 4), ayetler("2:1-3; 2:2-4"))
        assertEquals(r(2, 255), ayetler("2:255;2:255"))
    }

    @Test fun masaustuKomutSatiriOrnekleri() {
        // src/cli.py parse_ayah_spec belgelemesindeki örnekler
        assertEquals(7, ayetler("1").size)
        assertEquals(r(2, 255), ayetler("2:255"))
        assertEquals(r(2, 1, 2, 3, 4, 5, 255), ayetler("2:1-5,255"))
        assertEquals(7 + 1 + 4, ayetler("1;2:255;112").size)
    }

    @Test fun hatalar() {
        assertEquals(AyristirmaHatasi.Bos, hata(""))
        assertEquals(AyristirmaHatasi.Bos, hata("  ;  ; "))
        assertIs<AyristirmaHatasi.SureBulunamadi>(hata("115"))
        assertIs<AyristirmaHatasi.SureBulunamadi>(hata("0:1"))
        assertIs<AyristirmaHatasi.SureBulunamadi>(hata("Xyz 5"))
        val g = assertIs<AyristirmaHatasi.GecersizAyet>(hata("Bakara 300"))
        assertEquals(2, g.sure.no); assertEquals(300, g.bas)
        assertIs<AyristirmaHatasi.GecersizAyet>(hata("2:0"))
        assertIs<AyristirmaHatasi.GecersizAyet>(hata("2:5-1"))
        assertIs<AyristirmaHatasi.GecersizAyet>(hata("1:1-8"))
        assertIs<AyristirmaHatasi.GecersizBicim>(hata("2:abc"))
        val b = assertIs<AyristirmaHatasi.BelirsizSure>(hata("fat 1"))
        assertEquals(setOf(1, 35), b.adaylar.map { it.no }.toSet())
        // Bir bölüm hatalıysa tamamı reddedilir
        assertIs<AyristirmaHatasi.GecersizAyet>(hata("2:255; 1:9"))
        assertIs<AyristirmaHatasi.GecersizAyet>(hata("2:99999999999"))
    }

    @Test fun kisaYol() {
        assertEquals(r(2, 255), AyetAyristirici.ayristirVeyaNull("2:255"))
        assertEquals(null, AyetAyristirici.ayristirVeyaNull("2:999"))
    }
}
