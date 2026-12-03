package com.vktx71.tefsirdefteri.cekirdek

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class IndirmeTest {
    private val fs = FakeFileSystem()
    private val onbellek = OnbellekYoneticisi(fs, "/onbellek".toPath())

    private fun oge(kaynak: String, sure: Int, ayet: Int) = IndirmeOgesi(kaynak, "t$kaynak", AyetRef(sure, ayet))

    /** 1. ayet indirilir, 2. ayet kaynakta yok, 3. ayet hata verir, 4. ayette istisna atılır. */
    private val sahte = Indirici { o ->
        when (o.ayet.ayet) {
            1 -> IndiriciYaniti.Metin("<p>${o.kaynak} ${o.ayet}</p>")
            2 -> IndiriciYaniti.Yok
            3 -> IndiriciYaniti.Hata(IndirmeSebebi.SunucuHatasi(503))
            4 -> error("beklenmeyen")
            else -> IndiriciYaniti.Metin("   ")
        }
    }

    @Test fun sonuclarAyriAyriSayilir() = runTest {
        val yonetici = IndirmeYoneticisi(onbellek, { sahte })
        val ogeler = (1..5).map { oge("001", 1, it) }
        val bitenler = mutableListOf<Pair<IndirmeOgesi, OgeSonucu>>()
        val ozet = yonetici.indir(ogeler, ogeBitti = { o, s -> bitenler += o to s })

        assertEquals(0, ozet.onbellekte)
        assertEquals(1, ozet.indirilen)
        assertEquals(listOf(oge("001", 1, 2)), ozet.bulunamayanlar.map { it.oge })
        assertEquals(IndirmeSebebi.KaynaktaYok, ozet.bulunamayanlar.single().sebep)
        assertEquals(listOf(3, 4, 5), ozet.hataAlanlar.map { it.oge.ayet.ayet })
        assertEquals(IndirmeSebebi.SunucuHatasi(503), ozet.hataAlanlar[0].sebep)
        assertIs<IndirmeSebebi.Diger>(ozet.hataAlanlar[1].sebep)
        assertEquals(IndirmeSebebi.IcerikAyiklanamadi, ozet.hataAlanlar[2].sebep)
        assertEquals(5, ozet.islenen)
        assertFalse(ozet.basarili)
        assertEquals(5, bitenler.size)

        // İndirilen önbelleğe yazıldı, bulunamayana işaretçi kondu, hatalar yazılmadı
        assertIs<OnbellekIcerigi.Metin>(onbellek.oku(oge("001", 1, 1).anahtar))
        assertEquals(OnbellekIcerigi.Bulunamadi, onbellek.oku(oge("001", 1, 2).anahtar))
        assertEquals(OnbellekIcerigi.Yok, onbellek.oku(oge("001", 1, 3).anahtar))
    }

    @Test fun ikinciCalistirmadaOnbellekVeIsaretciSayilir() = runTest {
        val yonetici = IndirmeYoneticisi(onbellek, { sahte })
        val ogeler = listOf(oge("001", 1, 1), oge("001", 1, 2))
        yonetici.indir(ogeler)
        var cagri = 0
        val ikinci = IndirmeYoneticisi(onbellek, { Indirici { cagri++; IndiriciYaniti.Yok } }).indir(ogeler)
        assertEquals(0, cagri, "önbellekteki öğe için kaynağa gidilmez")
        assertEquals(1, ikinci.onbellekte)
        assertEquals(1, ikinci.bulunamayan, "işaretçi ikinci çalıştırmada da bulunamayan sayılır")
        assertTrue(ikinci.basarili)
    }

    @Test fun hataAlanlarYenidenDenenir() = runTest {
        var duzeldi = false
        val indirici = Indirici { o ->
            when {
                o.ayet.ayet != 3 -> sahte.indir(o)
                duzeldi -> IndiriciYaniti.Metin("<p>düzeldi</p>")
                else -> IndiriciYaniti.Hata(IndirmeSebebi.ZamanAsimi)
            }
        }
        val yonetici = IndirmeYoneticisi(onbellek, { indirici })
        val ilk = yonetici.indir(listOf(oge("001", 1, 1), oge("001", 1, 2), oge("001", 1, 3)))
        assertEquals(listOf(oge("001", 1, 3)), ilk.yenidenDenenecekler())
        assertEquals(IndirmeSebebi.ZamanAsimi, ilk.hataAlanlar.single().sebep)

        duzeldi = true
        val yeniden = yonetici.yenidenDene(ilk)
        assertEquals(2, yeniden.indirilen)
        assertEquals(1, yeniden.bulunamayan)
        assertTrue(yeniden.hataAlanlar.isEmpty())
        assertTrue(yeniden.basarili)
    }

    @Test fun tekrarlananOgelerTekSayilirVeTanimsizKaynakHataOlur() = runTest {
        val yonetici = IndirmeYoneticisi(onbellek, { k -> if (k == "001") sahte else null })
        val ozet = yonetici.indir(listOf(oge("001", 1, 1), oge("001", 1, 1), oge("009", 1, 1)))
        assertEquals(1, ozet.indirilen)
        assertEquals(1, ozet.hataAlan)
        assertIs<IndirmeSebebi.Diger>(ozet.hataAlanlar.single().sebep)
    }

    @Test fun kaynaklarParalelIlerlerVeBeklemeUygulanir() = runTest {
        val sira = mutableListOf<String>()
        val indirici = Indirici { o -> sira += "${o.kaynak}:${o.ayet.ayet}"; IndiriciYaniti.Metin("x") }
        val yonetici = IndirmeYoneticisi(onbellek, { indirici }, bekleme = { 2.seconds })
        val ogeler = listOf(oge("001", 1, 1), oge("001", 1, 3), oge("002", 1, 1), oge("002", 1, 3))
        val basla = testScheduler.currentTime
        val ozet = yonetici.indir(ogeler)
        assertEquals(4, ozet.indirilen)
        // İki kaynak birbirini beklemez: toplam süre tek bekleme kadar
        assertEquals(2000, testScheduler.currentTime - basla)
        assertEquals(listOf("001:1", "002:1", "001:3", "002:3"), sira)
    }

    @Test fun iptaldeOzetKorunur() = runTest {
        var istendi = false
        val yonetici = IndirmeYoneticisi(onbellek, { sahte })
        val ozet = yonetici.indir(
            listOf(oge("001", 1, 1), oge("001", 1, 2), oge("001", 1, 3)),
            ogeBitti = { _, _ -> istendi = true },
            iptalIstendi = { istendi },
        )
        assertTrue(ozet.iptalEdildi)
        assertFalse(ozet.basarili)
        assertEquals(1, ozet.indirilen)
        assertEquals(1, ozet.islenen)
    }

    @Test fun ilerlemeBildirilir() = runTest {
        onbellek.kaydet(oge("001", 1, 1).anahtar, "var")
        val bildirimler = mutableListOf<IndirmeIlerlemesi>()
        IndirmeYoneticisi(onbellek, { sahte }).indir(listOf(oge("001", 1, 1), oge("001", 2, 1)), ilerleme = { bildirimler += it })
        assertEquals(IndirmeIlerlemesi(onbellekte = 1, indirilen = 0, bulunamayan = 0, hataAlan = 0, kalan = 1, toplam = 2, sonOge = null), bildirimler.first())
        assertEquals(0, bildirimler.last().kalan)
        assertEquals(1, bildirimler.last().indirilen)
    }

    /** O07: iki ayrı çağrı aynı anahtarı aynı anda isterse ağ işi bir kez yapılır, ikisi de sonucu alır. */
    @Test fun ayniAnahtarEszamanliTekIsleIndirilir() = runTest {
        var cagri = 0
        val kapi = CompletableDeferred<Unit>()
        val yavas = Indirici { o ->
            cagri++
            kapi.await()
            IndiriciYaniti.Metin("<p>${o.ayet}</p>")
        }
        val yonetici = IndirmeYoneticisi(onbellek, { yavas })
        val ogeler = listOf(oge("001", 1, 1))
        val birinci = async { yonetici.indir(ogeler) }
        val ikinci = async { yonetici.indir(ogeler) }
        testScheduler.advanceUntilIdle()
        kapi.complete(Unit)
        assertEquals(1, birinci.await().indirilen)
        assertEquals(1, ikinci.await().indirilen)
        assertEquals(1, cagri)
        assertIs<OnbellekIcerigi.Metin>(onbellek.oku(oge("001", 1, 1).anahtar))
        // Önbellek klasöründe yarım kalmış geçici dosya yok
        assertTrue(fs.listRecursively("/onbellek".toPath()).none { it.name.endsWith(".yaziliyor") })
    }

    /** O07: indirmeyi yapan çağrı iptal edilirse bekleyen çağrı işi devralır. */
    @Test fun sahipIptalEdilirseBekleyenDevralir() = runTest {
        var cagri = 0
        val ilkKapi = CompletableDeferred<Unit>()
        val indirici = Indirici { o ->
            cagri++
            if (cagri == 1) ilkKapi.await()
            IndiriciYaniti.Metin("<p>ok</p>")
        }
        val yonetici = IndirmeYoneticisi(onbellek, { indirici })
        val ogeler = listOf(oge("001", 1, 1))
        val sahip = launch { yonetici.indir(ogeler) }
        testScheduler.advanceUntilIdle()
        val bekleyen = async { yonetici.indir(ogeler) }
        testScheduler.advanceUntilIdle()
        sahip.cancel()
        assertEquals(1, bekleyen.await().indirilen)
        assertEquals(2, cagri)
    }

}
