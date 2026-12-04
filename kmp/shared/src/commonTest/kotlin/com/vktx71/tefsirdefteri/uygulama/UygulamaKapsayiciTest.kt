package com.vktx71.tefsirdefteri.uygulama

import com.vktx71.tefsirdefteri.cekirdek.DefterDeposu
import com.vktx71.tefsirdefteri.ui.bilesen.EkranDurumu
import com.vktx71.tefsirdefteri.ui.defter.DefterModeli
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class UygulamaKapsayiciTest {
    private val fs = FakeFileSystem()
    private val platform = SahtePlatform()

    /** Gerçek zamanda bir koşul gerçekleşene kadar bekler (kapsayıcı Girdi/Çıktı iş parçacığı kullanır). */
    private suspend fun bekle(kosul: () -> Boolean) = withContext(Dispatchers.Default) {
        withTimeout(10.seconds) { while (!kosul()) delay(5) }
    }

    /** K02: taşıma uygulama kapsamında biter, yeni yer ayar dosyasına kalıcı yazılır, eski kopya silinir. */
    @Test fun tasimaAyariKaliciYazarVeEskiyiSiler() = runTest {
        val k = UygulamaKapsayici(fs, platform, backgroundScope)
        k.ayarlariKaydet(k.ayarlar.copy(depolamaYeri = DepolamaYeri.TELEFON))
        val d = withContext(Dispatchers.Default) { DefterDeposu(fs, k.defterKoku()).olustur("Kürsî") }
        k.depolamayiTasi(DepolamaYeri.HAFIZA_KARTI)
        testScheduler.advanceUntilIdle()
        bekle { k.tasima !is TasimaDurumu.Suruyor }
        assertEquals(TasimaDurumu.Bitti, k.tasima)
        assertEquals(DepolamaYeri.HAFIZA_KARTI, AyarDeposu(fs, platform.ayarKlasoru / "ayarlar.json").oku().depolamaYeri)
        assertFalse(fs.exists(d.yol))
        assertTrue(fs.exists("/kart/Defterler".toPath() / d.yol.relativeTo("/telefon/Defterler".toPath())))
        // Taşımadan önce alınmış yol yeni köke çevrilir
        assertEquals("/kart/Defterler/Kursi/Kursi.tdp".toPath(), k.guncelYol(d.yol))
    }

    /** K02: süreç taşımanın ortasında ölmüşse yeni kapsayıcı açılışta günlüğe göre sonuçlandırır. */
    @Test fun acilistaYarimTasimaSonuclanir() = runTest {
        val ilk = UygulamaKapsayici(fs, platform, backgroundScope)
        ilk.ayarlariKaydet(ilk.ayarlar.copy(depolamaYeri = DepolamaYeri.TELEFON))
        val d = withContext(Dispatchers.Default) { DefterDeposu(fs, ilk.defterKoku()).olustur("Fatiha") }
        // Hazırlık kopyası yarıda: günlük KOPYALANIYOR aşamasında kaldı
        val g = TasimaGunlugu("/telefon/Defterler", "/kart/Defterler", "/kart/${DefterTasiyici.HAZIRLIK_KLASORU}", DepolamaYeri.HAFIZA_KARTI, GunlukAsamasi.KOPYALANIYOR, emptyList())
        fs.write(platform.ayarKlasoru / "depolama-tasima.json") { writeUtf8(kotlinx.serialization.json.Json.encodeToString(TasimaGunlugu.serializer(), g)) }
        fs.createDirectories("/kart/${DefterTasiyici.HAZIRLIK_KLASORU}/Fatiha".toPath())

        val yeni = UygulamaKapsayici(fs, platform, backgroundScope)
        testScheduler.advanceUntilIdle()
        bekle { !fs.exists(platform.ayarKlasoru / "depolama-tasima.json") }
        assertEquals(DepolamaYeri.TELEFON, yeni.etkinDepolama)
        assertTrue(fs.exists(d.yol))
        assertFalse(fs.exists("/kart/${DefterTasiyici.HAZIRLIK_KLASORU}".toPath()))
    }

    /** O03: art arda ayar değişikliklerinde diskte en son ayar kalır. */
    @Test fun ayarYazimlariSiralidirVeSonuncuKalir() = runTest {
        val k = UygulamaKapsayici(fs, platform, backgroundScope)
        for (i in 0..20) k.ayarlariDegistir(k.ayarlar.copy(okumaOlcegi = 0.8f + i * 0.05f))
        testScheduler.advanceUntilIdle()
        assertTrue(k.ayarlariKaydet(k.ayarlar))
        assertEquals(k.ayarlar, AyarDeposu(fs, platform.ayarKlasoru / "ayarlar.json").oku())
        assertFalse(k.ayarKayitHatasi)
    }

    /** O03: dil diske yazılınca uygulanır; yazılamazsa eski dil kalır ve hata görünür. */
    @Test fun dilYazilamazsaUygulanmaz() = runTest {
        val k = UygulamaKapsayici(fs, platform, backgroundScope)
        // Ayar klasörü yerine dosya: hiçbir ayar yazılamaz (ilk açılış kaydı klasörü kurmuş olabilir)
        fs.deleteRecursively(platform.ayarKlasoru)
        fs.createDirectories(platform.ayarKlasoru.parent!!)
        fs.write(platform.ayarKlasoru) { writeUtf8("x") }
        assertFalse(k.ayarlariKaydet(k.ayarlar.copy(dil = UygulamaDili.ARAPCA)))
        assertEquals(UygulamaDili.TURKCE, k.ayarlar.dil)
        assertNull(platform.uygulananDil)
        assertTrue(k.ayarKayitHatasi)
    }

    /** O02: aynı deftere art arda gelen iki değişiklik birbirini silmez. */
    @Test fun eszamanliDefterDegisiklikleriKaybolmaz() = runTest {
        val k = UygulamaKapsayici(fs, platform, backgroundScope)
        val d = withContext(Dispatchers.Default) { DefterDeposu(fs, k.defterKoku()).olustur("Kürsî") }
        val m = DefterModeli(k, d.yol)
        m.yukle()
        coroutineScope {
            launch { m.bilgiyiKaydet("Yeni ad", "") }
            launch { m.ayetEkle(listOf(com.vktx71.tefsirdefteri.cekirdek.AyetRef(2, 255))) }
            launch { m.tefsirEkle(listOf("t1")) }
        }
        val diskte = withContext(Dispatchers.Default) { DefterDeposu(fs, k.defterKoku()).ac(d.yol).defter }
        assertEquals(listOf(com.vktx71.tefsirdefteri.cekirdek.AyetRef(2, 255)), diskte.ayetler)
        assertEquals(listOf("t1"), diskte.tefsirler)
        assertEquals("Yeni ad", diskte.ad)
        assertNull(m.kayitHatasi)
        // Klasörde yarım kalan geçici dosya yok
        assertTrue(fs.list(d.klasor).none { it.name.endsWith(".yaziliyor") })
    }

    /** O02: başka yerde değişen defterde kullanıcının değişikliği saklanır ve yeniden uygulanabilir. */
    @Test fun cakismadaDegisiklikYenidenUygulanabilir() = runTest {
        val k = UygulamaKapsayici(fs, platform, backgroundScope)
        val depo = DefterDeposu(fs, k.defterKoku())
        val d = withContext(Dispatchers.Default) { depo.olustur("Kürsî") }
        val m = DefterModeli(k, d.yol)
        m.yukle()
        // Masaüstü aynı dosyayı değiştirdi
        withContext(Dispatchers.Default) { depo.kaydet(depo.ac(d.yol), depo.ac(d.yol).defter.copy(aciklama = "masaüstü")) }
        m.tefsirEkle(listOf("t1"))
        assertTrue(m.bekleyenDegisiklik != null)
        m.cakisaniYenidenUygula()
        val diskte = withContext(Dispatchers.Default) { depo.ac(d.yol).defter }
        assertEquals("masaüstü", diskte.aciklama)
        assertEquals(listOf("t1"), diskte.tefsirler)
        assertIs<EkranDurumu.Dolu<*>>(m.durum)
    }

    /** O09: iptal edilen eski denemenin bitişi yeni denemenin durumunu silmez; yeni deneme eskisini bekler. */
    @Test fun iptalEdilenUretimYenisininDurumunuSilmez() = runTest {
        // Ön plan zamanlayıcısı: advanceUntilIdle işleri sonuna kadar yürütür
        val kapsam = CoroutineScope(StandardTestDispatcher(testScheduler) + SupervisorJob())
        val k = UygulamaKapsayici(fs, platform, kapsam)
        val eskiDurdu = CompletableDeferred<Unit>()
        var yeniBasladigindaEskiBitmisti = false
        k.uretimBaslat("a", { "" to "" }, { it.message.orEmpty() }) {
            try {
                awaitCancellation()
            } finally {
                eskiDurdu.complete(Unit)
            }
        }
        testScheduler.advanceUntilIdle()
        k.uretimiIptalEt("a")
        k.uretimBaslat("a", { "" to "" }, { it.message.orEmpty() }) {
            yeniBasladigindaEskiBitmisti = eskiDurdu.isCompleted
            UretimSonucu(listOf("/x.epub".toPath()), listOf("uyarı"))
        }
        testScheduler.advanceUntilIdle()
        assertTrue(yeniBasladigindaEskiBitmisti)
        assertEquals(UretimDurumu.Bitti(listOf("/x.epub".toPath()), listOf("uyarı")), k.uretimler["a"])
        kapsam.cancel()
    }
}
