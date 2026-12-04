package com.vktx71.tefsirdefteri.cekirdek

import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Ağaçtan "Yeniden indir" (zorla) ve indirme iptali. */
class YenidenIndirmeTest {
    private val fs = FakeFileSystem()
    private val onbellek = OnbellekYoneticisi(fs, "/onbellek".toPath())
    private fun oge(ayet: Int, kaynak: String = "001") = IndirmeOgesi(kaynak, "t$kaynak", AyetRef(1, ayet))
    private fun metin(o: IndirmeOgesi) = (onbellek.oku(o.anahtar) as? OnbellekIcerigi.Metin)?.html

    @Test fun zorlaIndirmeOnbellektekiniYenisiyleDegistirir() = runTest {
        val o = oge(1)
        onbellek.kaydet(o.anahtar, "<p>eski</p>")
        var istek = 0
        val y = IndirmeYoneticisi(onbellek, { Indirici { istek++; IndiriciYaniti.Metin("<p>yeni</p>") } })

        // Zorlamadan önbellektekine dokunulmaz
        assertEquals(1, y.indir(listOf(o)).onbellekte)
        assertEquals(0, istek)

        val ozet = y.indir(listOf(o), zorla = true)
        assertEquals(1, ozet.indirilen)
        assertEquals(1, istek)
        assertEquals("<p>yeni</p>", metin(o))
    }

    @Test fun zorlaIndirmeHatasindaEskiIcerikKorunur() = runTest {
        val o = oge(1)
        onbellek.kaydet(o.anahtar, "<p>eski</p>")
        val y = IndirmeYoneticisi(onbellek, { Indirici { IndiriciYaniti.Hata(IndirmeSebebi.ZamanAsimi) } })
        val ozet = y.indir(listOf(o), zorla = true)
        assertEquals(1, ozet.hataAlan)
        assertEquals("<p>eski</p>", metin(o))
    }

    @Test fun zorlaIndirmeIstisnasindaVeBosYanittaEskiIcerikKorunur() = runTest {
        val a = oge(1)
        val b = oge(2)
        onbellek.kaydet(a.anahtar, "<p>a</p>")
        onbellek.kaydet(b.anahtar, "<p>b</p>")
        val y = IndirmeYoneticisi(onbellek, {
            Indirici { if (it.ayet.ayet == 1) error("bozuk") else IndiriciYaniti.Metin("  ") }
        })
        val ozet = y.indir(listOf(a, b), zorla = true)
        assertEquals(2, ozet.hataAlan)
        assertEquals("<p>a</p>", metin(a))
        assertEquals("<p>b</p>", metin(b))
    }

    @Test fun zorlaIndirmedeYokYanitiEskiBozukHtmliIsaretciyleDegistirir() = runTest {
        // Eksik listesi Madde 63: kaynak açıkça "yok" derse eski (bozuk) HTML temizlenir (Python cache)
        val dolu = oge(1)
        val bos = oge(2)
        onbellek.kaydet(dolu.anahtar, "<p>eski bozuk sayfa</p>")
        val y = IndirmeYoneticisi(onbellek, { Indirici { IndiriciYaniti.Yok } })
        val ozet = y.indir(listOf(dolu, bos), zorla = true)
        assertEquals(2, ozet.bulunamayan)
        assertEquals(OnbellekIcerigi.Bulunamadi, onbellek.oku(dolu.anahtar))
        assertEquals(OnbellekIcerigi.Bulunamadi, onbellek.oku(bos.anahtar))
    }

    @Test fun zorlaIndirmeYerelKaynagiIndirmezDepodanSayar() = runTest {
        // Yerel kaynak için yeniden indirme "Kaynakta Yok" demez; depodaki dosya sayılır
        val kok = "/depo".toPath()
        fs.createDirectories(kok / "t" / "001")
        fs.write(kok / "t" / "001" / "001.html") { writeUtf8("<p>yerel</p>") }
        val yerelDepo = object : YerelDepo {
            override fun yerelMi(kaynak: String) = kaynak == "100"
            override fun dosya(a: OnbellekAnahtari) = kok / "t" / "001" / "${a.ayet.ayet.toString().padStart(3, '0')}.html"
            override fun coz(kaynak: String, bayt: ByteArray) = bayt.decodeToString()
        }
        val ob = OnbellekYoneticisi(fs, "/onbellek".toPath(), yerelDepo = yerelDepo)
        var istek = 0
        val y = IndirmeYoneticisi(ob, { Indirici { istek++; IndiriciYaniti.Yok } })
        val ozet = y.indir(listOf(IndirmeOgesi("100", "t", AyetRef(1, 1))), zorla = true)
        assertEquals(1, ozet.onbellekte)
        assertEquals(0, ozet.bulunamayan)
        assertEquals(0, istek)
    }

    @Test fun zorlaIndirmeIndiricisiOlmayanKaynagiOnbellektenSayar() = runTest {
        val yerel = oge(1, kaynak = "yerel")
        onbellek.kaydet(yerel.anahtar, "<p>yerel</p>")
        val y = IndirmeYoneticisi(onbellek, { k -> if (k == "yerel") null else Indirici { IndiriciYaniti.Metin("x") } })
        val ozet = y.indir(listOf(yerel), zorla = true)
        assertEquals(1, ozet.onbellekte)
        assertEquals(0, ozet.hataAlan)
        assertEquals("<p>yerel</p>", metin(yerel))
    }

    @Test fun iptalEdilinceOAnaKadarInenlerKorunur() = runTest {
        val ogeler = (1..5).map { oge(it) }
        var iptal = false
        val y = IndirmeYoneticisi(onbellek, { Indirici { o -> IndiriciYaniti.Metin("<p>${o.ayet.ayet}</p>") } })
        val ozet = y.indir(
            ogeler,
            ogeBitti = { o, _ -> if (o.ayet.ayet == 2) iptal = true },
            iptalIstendi = { iptal },
        )
        assertTrue(ozet.iptalEdildi)
        assertEquals(2, ozet.indirilen)
        assertEquals("<p>1</p>", metin(ogeler[0]))
        assertEquals("<p>2</p>", metin(ogeler[1]))
        assertEquals(null, metin(ogeler[2]))
    }

    @Test fun yenidenDenemeDeIptaliDinler() = runTest {
        val ogeler = (1..3).map { oge(it) }
        var hata = true
        val y = IndirmeYoneticisi(onbellek, {
            Indirici { if (hata) IndiriciYaniti.Hata(IndirmeSebebi.ZamanAsimi) else IndiriciYaniti.Metin("<p>ok</p>") }
        })
        val ilk = y.indir(ogeler)
        assertEquals(3, ilk.hataAlan)
        hata = false
        val ikinci = y.yenidenDene(ilk, iptalIstendi = { true })
        assertTrue(ikinci.iptalEdildi)
        assertEquals(0, ikinci.indirilen)
    }
}
