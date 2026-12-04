package com.vktx71.tefsirdefteri.yonlendirme

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.IcerikOkuyucu
import com.vktx71.tefsirdefteri.cekirdek.ListelenmeyenOge
import com.vktx71.tefsirdefteri.cekirdek.listelenmeyenler
import com.vktx71.tefsirdefteri.cekirdek.listelenmeyenleriGeriAl
import com.vktx71.tefsirdefteri.kaynak.KaynakKatalogu
import com.vktx71.tefsirdefteri.kaynak.KaynakTanimi
import com.vktx71.tefsirdefteri.kaynak.TefsirTanimi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** eksik-listesi-carbon Bölüm 5 Önemli maddeleri (Madde 54, 57, 58). */
class Onemli46YonlendirmeTest {
    private val katalog = KaynakKatalogu(
        kaynaklar = mapOf("001" to KaynakTanimi(kimlik = "001", ad = "Site", dil = "tr", yonlendirmeKelimesi = "bkz:")),
        tefsirler = mapOf(
            "001-001" to TefsirTanimi("001-001", "001", "001", "Beydavi"),
            "001-002" to TefsirTanimi("001-002", "001", "002", "Celaleyn"),
        ),
    )

    private fun okuyucu(vararg kayit: Pair<String, String>): IcerikOkuyucu {
        val m = kayit.toMap()
        return IcerikOkuyucu { k, t, a -> m["$k/$t/${a.sure}:${a.ayet}"] }
    }

    // Madde 58: hedef önkoşulu tek adımda
    @Test fun hedefDefterdeYoksaEklenirVeKaynakAyetYokSayilir() {
        val tarama = YonlendirmeTaramasi(okuyucu("001/001/2:1" to "<p>Bu ayetin tefsiri için bkz: 9</p>"), katalog)
        val defter = Defter().ayetEkle(listOf(AyetRef(2, 1), AyetRef(2, 2))).tefsirEkle(listOf("001-001", "001-002"))
        val r = tarama.tara(defter)
        // Eski davranış: hedef yoksa atlanır
        assertTrue(defter.tamYonlendirmeleriYokSay(r).yokSayilanlar.isEmpty())
        val s = defter.tamYonlendirmeleriYokSay(r, hedefleriEkle = true)
        assertEquals(listOf(AyetRef(2, 9)), s.eklenenHedefler)
        assertEquals(setOf("001-001"), s.verenTefsirler[AyetRef(2, 9)])
        assertTrue(AyetRef(2, 9) in s.defter.ayetler)
        assertTrue(s.defter.yokSayildiMi("001-001", 2, 1))
        assertFalse(s.defter.yokSayildiMi("001-001", 2, 9))
        // Hedef yalnız atfı veren tefsirde listelenir
        assertTrue(s.defter.yokSayildiMi("001-002", 2, 9))
        assertFalse(s.defter.yokSayildiMi("001-002", 2, 1))
    }

    // Madde 54: özel şüphe sebebi ve geniş bağlam üretilir
    @Test fun supheSebebiVeBaglamDolu() {
        val uzun = "Önceki açıklama metni burada uzun uzun devam eder. ".repeat(10)
        val tarama = YonlendirmeTaramasi(okuyucu("001/001/2:1" to "<p>$uzun bkz: \"Kitap\" 5 $uzun</p>"), katalog)
        val r = tarama.tara(Defter().ayetEkle(listOf(AyetRef(2, 1))).tefsirEkle(listOf("001-001"))).single()
        assertEquals(SupheSebebi.KITAP_ADI, r.supheSebebi)
        assertTrue(r.baglam.length > r.parca.length && r.baglam.length <= 2 * YonlendirmeTaramasi.BAGLAM_KARAKTER + 40, r.baglam.length.toString())
    }

    // Madde 57
    @Test fun listelenmeyenlerToplanirVeTopluGeriAlinir() {
        var d = Defter().ayetEkle(listOf(AyetRef(2, 1), AyetRef(2, 2), AyetRef(3, 1))).tefsirEkle(listOf("001-001", "001-002"))
        d = d.yokSay("001-001", 2, listOf(2)).yokSay("001-002", 2, listOf(2)).sureyiYokSay("001-002", 3).yokSay("001-001", 2, listOf(1))
        val liste = d.listelenmeyenler()
        assertEquals(listOf("2:1", "2:2", "3:*"), liste.map { it.anahtar })
        assertEquals(listOf("001-001", "001-002"), liste[1].tefsirler)
        assertEquals(ListelenmeyenOge(3, null, listOf("001-002")), liste[2])
        val geri = d.listelenmeyenleriGeriAl(liste.drop(1))
        assertEquals(listOf("2:1"), geri.listelenmeyenler().map { it.anahtar })
        assertFalse(geri.yokSayildiMi("001-002", 3, 1))
        assertFalse(geri.yokSayildiMi("001-001", 2, 2))
        assertTrue(geri.listelenmeyenleriGeriAl(geri.listelenmeyenler()).yokSayilanlar.isEmpty())
    }
}
