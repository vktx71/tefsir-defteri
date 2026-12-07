package com.vktx71.tefsirdefteri.okuma

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.OkumaSekmesi
import com.vktx71.tefsirdefteri.okuma.AgacGezinme.Sonuc
import com.vktx71.tefsirdefteri.okuma.AgacGezinme.Tus
import kotlin.test.Test
import kotlin.test.assertEquals

/** Madde 39: masaüstü ağaçta ok tuşlarıyla gezinme. */
class AgacGezinmeTest {
    private val yaprak = OkumaSekmesi(AyetRef(1, 1), "t")
    private val satirlar = listOf(
        AgacSatiri("s1", 0, AgacSatirTuru.SURE, "Fatiha", acilabilir = true, acik = true),
        AgacSatiri("a1", 1, AgacSatirTuru.AYET, "1", acilabilir = true, acik = true),
        AgacSatiri("y1", 2, AgacSatirTuru.TEFSIR, "T", acilabilir = false, acik = false, sekme = yaprak),
        AgacSatiri("s2", 0, AgacSatirTuru.SURE, "Bakara", acilabilir = true, acik = false),
    )

    @Test fun yukariAsagiVeUclar() {
        assertEquals(Sonuc.Git(1), AgacGezinme.tus(satirlar, 0, Tus.ASAGI))
        assertEquals(Sonuc.Yok, AgacGezinme.tus(satirlar, 0, Tus.YUKARI))
        assertEquals(Sonuc.Yok, AgacGezinme.tus(satirlar, 3, Tus.ASAGI))
        assertEquals(Sonuc.Git(3), AgacGezinme.tus(satirlar, 1, Tus.SON))
        assertEquals(Sonuc.Git(0), AgacGezinme.tus(satirlar, 2, Tus.BAS))
        // Odak yokken ilk tuş ilk satıra yerleştirir
        assertEquals(Sonuc.Git(0), AgacGezinme.tus(satirlar, -1, Tus.ASAGI))
        assertEquals(Sonuc.Yok, AgacGezinme.tus(emptyList(), 0, Tus.ASAGI))
    }

    @Test fun sagSolDalAcarKapatirVeUsteCikar() {
        assertEquals(Sonuc.DalDegistir("s2", true), AgacGezinme.tus(satirlar, 3, Tus.SAG))
        assertEquals(Sonuc.Git(1), AgacGezinme.tus(satirlar, 0, Tus.SAG))
        assertEquals(Sonuc.Yok, AgacGezinme.tus(satirlar, 2, Tus.SAG))
        assertEquals(Sonuc.DalDegistir("s1", false), AgacGezinme.tus(satirlar, 0, Tus.SOL))
        assertEquals(Sonuc.Git(1), AgacGezinme.tus(satirlar, 2, Tus.SOL))
        assertEquals(Sonuc.Yok, AgacGezinme.tus(satirlar, 3, Tus.SOL))
    }

    @Test fun etkinlestirVeMenu() {
        assertEquals(Sonuc.Etkinlestir(satirlar[2]), AgacGezinme.tus(satirlar, 2, Tus.ETKINLESTIR))
        assertEquals(Sonuc.Menu(satirlar[1]), AgacGezinme.tus(satirlar, 1, Tus.MENU))
    }

    @Test fun listeYenileninceOdakKorunur() {
        assertEquals(2, AgacGezinme.odagiKoru(satirlar, "y1", 0))
        assertEquals(3, AgacGezinme.odagiKoru(satirlar, "yok", 9))
        assertEquals(-1, AgacGezinme.odagiKoru(emptyList(), "y1", 0))
    }

    /** Carbon Kü-2: sağdan sola arayüzde Sol oku dalı açar, Sağ oku kapatır. */
    @Test fun sagdanSolaDuzendeYatayOklarCevrilir() {
        kotlin.test.assertEquals(AgacGezinme.Tus.SAG, AgacGezinme.yatayTus(ileri = true, sagdanSola = false))
        kotlin.test.assertEquals(AgacGezinme.Tus.SOL, AgacGezinme.yatayTus(ileri = false, sagdanSola = false))
        kotlin.test.assertEquals(AgacGezinme.Tus.SOL, AgacGezinme.yatayTus(ileri = true, sagdanSola = true))
        kotlin.test.assertEquals(AgacGezinme.Tus.SAG, AgacGezinme.yatayTus(ileri = false, sagdanSola = true))
    }
}
