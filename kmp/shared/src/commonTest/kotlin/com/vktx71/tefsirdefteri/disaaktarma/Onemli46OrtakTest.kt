package com.vktx71.tefsirdefteri.disaaktarma

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.BasarisizOge
import com.vktx71.tefsirdefteri.cekirdek.IndirmeOgesi
import com.vktx71.tefsirdefteri.cekirdek.IndirmeOzeti
import com.vktx71.tefsirdefteri.cekirdek.IndirmeSebebi
import com.vktx71.tefsirdefteri.cekirdek.OgeSonucu
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeKutugu
import com.vktx71.tefsirdefteri.ui.bilesen.KutukSekmesi
import kotlin.test.Test
import kotlin.test.assertEquals

/** eksik-listesi-carbon Madde 53: Hızlı Belge kütüğü önbellekteki "kaynakta yok" öğelerini de listeler. */
class Onemli46OrtakTest {
    @Test fun kutukOzettenTamamlanir() {
        val k = IndirmeKutugu()
        val a = IndirmeOgesi("001", "001", AyetRef(1, 1))
        val b = IndirmeOgesi("001", "001", AyetRef(1, 2))
        val c = IndirmeOgesi("001", "001", AyetRef(1, 3))
        k.ekle(a, OgeSonucu.Indirildi)
        k.ekle(b, OgeSonucu.Bulunamadi(IndirmeSebebi.KaynaktaYok))
        k.ozettenTamamla(IndirmeOzeti(bulunamayanlar = listOf(BasarisizOge(b, IndirmeSebebi.KaynaktaYok), BasarisizOge(c, IndirmeSebebi.KaynaktaYok))))
        assertEquals(1, k.sayi(KutukSekmesi.INDIRILENLER))
        assertEquals(2, k.sayi(KutukSekmesi.BULUNAMAYANLAR))
        assertEquals(KutukSekmesi.BULUNAMAYANLAR, k.acilacakSekme())
    }
}
