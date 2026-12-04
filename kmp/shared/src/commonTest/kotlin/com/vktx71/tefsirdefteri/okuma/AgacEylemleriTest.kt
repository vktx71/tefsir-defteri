package com.vktx71.tefsirdefteri.okuma

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.cekirdek.OkumaSekmesi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Ağaç bağlam menüsünün içeriği (masaüstü tree_view.py menüleri). */
class AgacEylemleriTest {
    private val defter = Defter(ad = "Deneme")
        .ayetEkle(listOf(AyetRef(1, 1), AyetRef(1, 2), AyetRef(2, 255)))
        .tefsirEkle(listOf("A", "B"))
        .yokSay("B", 2, listOf(255))

    private fun satirlar(d: Defter, g: Gruplama, acik: Set<String>) = DefterAgaci.satirlar(d, g, acik, "") { it }

    @Test fun tefsireGoreAyetYaprigiTumEylemleriSunar() {
        val yaprak = satirlar(defter, Gruplama.TEFSIRE_GORE, setOf("tafsir|B", "surah|B|2")).single { it.sekme?.ayet == AyetRef(2, 255) }
        val e = DefterAgaci.eylemler(defter, Gruplama.TEFSIRE_GORE, yaprak) { true }
        val sekme = OkumaSekmesi(AyetRef(2, 255), "B")
        assertEquals(
            listOf(
                AgacEylemi.YeniSekmedeAc(sekme),
                AgacEylemi.YenidenIndir(listOf(AyetRef(2, 255)), listOf("B")),
                AgacEylemi.KaynagiAc(sekme),
                AgacEylemi.YokSay("B", 2, listOf(255), geriAl = true),
                AgacEylemi.DigerTefsirlerdeYokSay(sekme, geriAl = false),
                AgacEylemi.AyetleriCikar(listOf(AyetRef(2, 255))),
            ),
            e,
        )
    }

    @Test fun kaynakSayfasiYoksaMenudeCikmaz() {
        val yaprak = satirlar(defter, Gruplama.TEFSIRE_GORE, setOf("tafsir|A", "surah|A|1")).first { it.sekme != null }
        val e = DefterAgaci.eylemler(defter, Gruplama.TEFSIRE_GORE, yaprak) { false }
        assertTrue(e.none { it is AgacEylemi.KaynagiAc })
    }

    @Test fun ayeteGoreTefsirYaprigiSureyiYokSaymaVeTefsirCikarmaSunar() {
        val yaprak = satirlar(defter, Gruplama.AYETE_GORE, setOf("surah|1", "ayah|1|1")).first { it.sekme?.tefsir == "A" }
        val e = DefterAgaci.eylemler(defter, Gruplama.AYETE_GORE, yaprak)
        assertTrue(AgacEylemi.YokSay("A", 1, null, geriAl = false) in e)
        assertTrue(AgacEylemi.TefsiriCikar("A") in e)
        assertTrue(e.none { it is AgacEylemi.AyetleriCikar })
    }

    @Test fun ayetDugumuHerTefsirIcinYokSaymaVeYenidenIndirmeSunar() {
        val dugum = satirlar(defter, Gruplama.AYETE_GORE, setOf("surah|2")).single { it.kimlik == "ayah|2|255" }
        val e = DefterAgaci.eylemler(defter, Gruplama.AYETE_GORE, dugum)
        assertEquals(AgacEylemi.YenidenIndir(listOf(AyetRef(2, 255)), listOf("A", "B")), e.first())
        assertTrue(AgacEylemi.YokSay("A", 2, listOf(255), geriAl = false) in e)
        assertTrue(AgacEylemi.YokSay("B", 2, listOf(255), geriAl = true) in e)
        assertTrue(AgacEylemi.AyetleriCikar(listOf(AyetRef(2, 255))) in e)
    }

    @Test fun sureVeTefsirDugumleriTopluEylemSunar() {
        val s = satirlar(defter, Gruplama.TEFSIRE_GORE, setOf("tafsir|A"))
        val tefsir = s.single { it.kimlik == "tafsir|A" }
        assertEquals(
            listOf(AgacEylemi.YenidenIndir(defter.ayetler, listOf("A")), AgacEylemi.TefsiriCikar("A")),
            DefterAgaci.eylemler(defter, Gruplama.TEFSIRE_GORE, tefsir),
        )
        val sure = s.single { it.kimlik == "surah|A|1" }
        val fatiha = listOf(AyetRef(1, 1), AyetRef(1, 2))
        assertEquals(
            listOf(
                AgacEylemi.YenidenIndir(fatiha, listOf("A")),
                AgacEylemi.YokSay("A", 1, null, geriAl = false),
                AgacEylemi.AyetleriCikar(fatiha, sure = 1),
            ),
            DefterAgaci.eylemler(defter, Gruplama.TEFSIRE_GORE, sure),
        )
        // Ayete göre sure düğümü bütün tefsirleri yeniden indirir
        val ayeteGoreSure = satirlar(defter, Gruplama.AYETE_GORE, emptySet()).single { it.kimlik == "surah|2" }
        assertEquals(
            AgacEylemi.YenidenIndir(listOf(AyetRef(2, 255)), listOf("A", "B")),
            DefterAgaci.eylemler(defter, Gruplama.AYETE_GORE, ayeteGoreSure).first(),
        )
    }

    @Test fun tumuYokSayilanSureGeriAlinirVeDigerTefsirlerGeriAlinir() {
        val d = defter.sureyiYokSay("A", 1).yokSay("B", 1, listOf(1))
        val sure = satirlar(d, Gruplama.TEFSIRE_GORE, setOf("tafsir|A")).single { it.kimlik == "surah|A|1" }
        assertTrue(AgacEylemi.YokSay("A", 1, null, geriAl = true) in DefterAgaci.eylemler(d, Gruplama.TEFSIRE_GORE, sure))
        val yaprak = satirlar(d, Gruplama.TEFSIRE_GORE, setOf("tafsir|A", "surah|A|1")).first { it.sekme?.ayet == AyetRef(1, 1) }
        assertTrue(AgacEylemi.DigerTefsirlerdeYokSay(yaprak.sekme!!, geriAl = true) in DefterAgaci.eylemler(d, Gruplama.TEFSIRE_GORE, yaprak))
    }

    @Test fun defteriBosaltacakCikarmaVeTekTefsirdeDigerleriOnerilmez() {
        val tek = Defter(ad = "Tek").ayetEkle(listOf(AyetRef(2, 255))).tefsirEkle(listOf("A"))
        val s = satirlar(tek, Gruplama.TEFSIRE_GORE, setOf("tafsir|A", "surah|A|2"))
        for (satir in s) {
            val e = DefterAgaci.eylemler(tek, Gruplama.TEFSIRE_GORE, satir)
            assertFalse(e.any { it is AgacEylemi.AyetleriCikar || it is AgacEylemi.TefsiriCikar || it is AgacEylemi.DigerTefsirlerdeYokSay }, satir.kimlik)
            assertTrue(e.any { it is AgacEylemi.YenidenIndir }, satir.kimlik)
        }
    }
}
