package com.vktx71.tefsirdefteri.masaustu

import com.vktx71.tefsirdefteri.uygulama.PencereKaydi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PencereYerlesimiTest {
    /** 1280x720 dizüstü, altta 40 piksellik görev çubuğu. */
    private val dizustu = EkranAlani(0, 0, 1280, 680)
    private val genis = EkranAlani(0, 0, 1920, 1040)

    @Test fun ilkAcilisKucukEkranaSigar() {
        val p = PencereYerlesimi.hesapla(listOf(dizustu), null)
        assertTrue(p.genislik <= 1280 * 0.9 && p.yukseklik <= 680 * 0.9, p.toString())
        assertTrue(p.x >= 0 && p.y >= 0 && p.x + p.genislik <= 1280 && p.y + p.yukseklik <= 680, p.toString())
        // Küçük ekranda ilk açılış büyütülmüş: içerik ve alt düğmeler kesilmez
        assertEquals(true, p.buyutulmus)
    }

    @Test fun ilkAcilisGenisEkrandaVarsayilanBoyutVeOrtali() {
        val p = PencereYerlesimi.hesapla(listOf(genis), null)
        assertEquals(PencereKaydi((1920 - 1280) / 2, (1040 - 820) / 2, 1280, 820), p)
    }

    @Test fun kayitliDurumGeriGelir() {
        val k = PencereKaydi(100, 50, 1000, 700, buyutulmus = true)
        assertEquals(k, PencereYerlesimi.hesapla(listOf(genis), k))
    }

    @Test fun buyukEkrandanKalanKayitKucukEkranaUydurulur() {
        val p = PencereYerlesimi.hesapla(listOf(dizustu), PencereKaydi(300, 200, 1800, 1000))
        assertEquals(PencereKaydi(0, 0, 1280, 680), p)
    }

    @Test fun sokulmusIkinciEkrandakiPencereBirincileTasinir() {
        val p = PencereYerlesimi.hesapla(listOf(dizustu), PencereKaydi(2200, 100, 900, 600))
        assertEquals(PencereKaydi(1280 - 900, 680 - 600, 900, 600), p)
    }

    @Test fun ikinciEkrandakiPencereOradaKalir() {
        val ikinci = EkranAlani(1280, 0, 1920, 1040)
        val k = PencereKaydi(1500, 100, 1000, 700)
        assertEquals(k, PencereYerlesimi.hesapla(listOf(dizustu, ikinci), k))
    }

    @Test fun cokKucukKayitEnKucukBoyutaCikar() {
        val p = PencereYerlesimi.hesapla(listOf(genis), PencereKaydi(10, 10, 100, 80))
        assertEquals(PencereYerlesimi.EN_KUCUK_GENISLIK, p.genislik)
        assertEquals(PencereYerlesimi.EN_KUCUK_YUKSEKLIK, p.yukseklik)
    }
}
