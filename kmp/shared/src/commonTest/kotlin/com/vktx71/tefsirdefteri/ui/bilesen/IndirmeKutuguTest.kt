package com.vktx71.tefsirdefteri.ui.bilesen

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.IndirmeOgesi
import com.vktx71.tefsirdefteri.cekirdek.IndirmeSebebi
import com.vktx71.tefsirdefteri.cekirdek.OgeSonucu
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Madde 25: canlı üç sekmeli kütük ve sorunlu sekmenin seçimi. */
class IndirmeKutuguTest {
    private fun oge(a: Int) = IndirmeOgesi("001", "taberi", AyetRef(1, a))

    @Test fun sonuclarSekmelereCanliDagilir() {
        val k = IndirmeKutugu()
        k.ekle(oge(1), OgeSonucu.Indirildi)
        assertEquals(1, k.sayi(KutukSekmesi.INDIRILENLER))
        assertFalse(k.sorunVar)
        assertEquals(KutukSekmesi.INDIRILENLER, k.acilacakSekme())

        k.ekle(oge(2), OgeSonucu.Bulunamadi())
        assertTrue(k.sorunVar)
        assertEquals(KutukSekmesi.BULUNAMAYANLAR, k.acilacakSekme(), "tek bulunamayan öğe de sekmeyi açar")

        k.ekle(oge(3), OgeSonucu.Hata(IndirmeSebebi.BaglantiYok))
        assertEquals(KutukSekmesi.HATALAR, k.acilacakSekme(), "hata önceliklidir")
        assertEquals(IndirmeSebebi.BaglantiYok, k.hatalar.single().sebep)

        k.sifirla()
        assertEquals(0, k.sayi(KutukSekmesi.HATALAR) + k.sayi(KutukSekmesi.BULUNAMAYANLAR) + k.sayi(KutukSekmesi.INDIRILENLER))
    }
}
