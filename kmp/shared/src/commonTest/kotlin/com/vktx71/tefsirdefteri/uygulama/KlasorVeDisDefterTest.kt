package com.vktx71.tefsirdefteri.uygulama

import com.vktx71.tefsirdefteri.cekirdek.DefterDeposu
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.ui.bilesen.EkranDurumu
import com.vktx71.tefsirdefteri.ui.defter.DefterModeli
import com.vktx71.tefsirdefteri.ui.giris.DefterlerModeli
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okio.Path
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** Masaüstü gibi klasör seçimine izin veren platform; izin verilen ek kökleri kaydeder. */
private class KlasorluPlatform(private val ic: SahtePlatform = SahtePlatform(mapOf(DepolamaYeri.TELEFON to "/veri".toPath()))) :
    PlatformHizmetleri by ic {
    override val klasorSecilebilir: Boolean get() = true
    override val depolamaYeriSecilebilir: Boolean get() = false
    var ekKokler: List<Path> = emptyList()
    override fun ekIzinliKokleriAyarla(kokler: List<Path>) { ekKokler = kokler }
}

class KlasorVeDisDefterTest {
    private val fs = FakeFileSystem()
    private val platform = KlasorluPlatform()

    private suspend fun bekle(kosul: () -> Boolean) = withContext(Dispatchers.Default) {
        withTimeout(10.seconds) { while (!kosul()) delay(5) }
    }

    private fun diskAyarlari() = AyarDeposu(fs, platform.ayarKlasoru / "ayarlar.json").oku()

    @Test fun defterKlasoruTasinincaDefterlerYeniYerdeVeAyarKalici() = runTest {
        val k = UygulamaKapsayici(fs, platform, backgroundScope)
        val d = withContext(Dispatchers.Default) { DefterDeposu(fs, k.defterKoku()).olustur("Kürsî") }
        k.klasoruDegistir(UygulamaKapsayici.KlasorTuru.DEFTER, "/belgeler/Defterlerim".toPath(), tasi = true)
        testScheduler.advanceUntilIdle()
        bekle { k.tasima !is TasimaDurumu.Suruyor }
        assertEquals(TasimaDurumu.Bitti, k.tasima)
        val yeni = "/belgeler/Defterlerim".toPath() / d.yol.relativeTo("/veri/Defterler".toPath())
        assertTrue(fs.exists(yeni))
        assertFalse(fs.exists(d.yol))
        assertEquals("/belgeler/Defterlerim", diskAyarlari().defterKlasoru)
        assertEquals("/belgeler/Defterlerim".toPath(), k.defterKoku())
        // Taşımadan önce alınmış yol yeni yere bağlanır; çıktılar yeni klasörde açılabilir
        assertEquals(yeni, k.guncelYol(d.yol))
        assertTrue("/belgeler/Defterlerim".toPath() in platform.ekKokler)
        // Varsayılana dönüş de aynı yolla taşır ve ayarı siler
        k.klasoruDegistir(UygulamaKapsayici.KlasorTuru.DEFTER, null, tasi = true)
        testScheduler.advanceUntilIdle()
        bekle { k.tasima !is TasimaDurumu.Suruyor }
        assertTrue(fs.exists(d.yol))
        assertNull(diskAyarlari().defterKlasoru)
    }

    @Test fun yalnizKlasorDegisinceDosyaTasinmazVeIcIceKlasorReddedilir() = runTest {
        val k = UygulamaKapsayici(fs, platform, backgroundScope)
        val d = withContext(Dispatchers.Default) { DefterDeposu(fs, k.defterKoku()).olustur("Kürsî") }
        // Python'un önbellek klasörü olduğu gibi kullanılır
        k.klasoruDegistir(UygulamaKapsayici.KlasorTuru.ONBELLEK, "/belgeler/Tefsir Defteri Kaynaklar".toPath(), tasi = false)
        testScheduler.advanceUntilIdle()
        bekle { k.tasima !is TasimaDurumu.Suruyor }
        assertEquals("/belgeler/Tefsir Defteri Kaynaklar".toPath(), k.onbellekKoku)
        assertEquals("/belgeler/Tefsir Defteri Kaynaklar", diskAyarlari().onbellekKlasoru)
        assertTrue(fs.exists(d.yol))

        // Yeni klasör eskisinin içinde olamaz; ayar değişmez
        k.klasoruDegistir(UygulamaKapsayici.KlasorTuru.DEFTER, "/veri/Defterler/alt".toPath(), tasi = true)
        testScheduler.advanceUntilIdle()
        bekle { k.tasima !is TasimaDurumu.Suruyor }
        assertIs<TasimaDurumu.Hata>(k.tasima)
        assertNull(diskAyarlari().defterKlasoru)
        assertTrue(fs.exists(d.yol))
    }

    @Test fun disDefterListelenirIzinVerilirVeBozukDefterSilinir() = runTest {
        val k = UygulamaKapsayici(fs, platform, backgroundScope)
        // Python'dan kalan, işaretçisiz dış defter
        fs.createDirectories("/belgeler/Eski".toPath())
        val dis = "/belgeler/Eski/Eski.tdp".toPath()
        fs.write(dis) { writeUtf8("""{"version": "1.0", "name": "Eski Defter"}""") }
        k.disDefterEkle(dis)
        assertEquals(listOf(dis.toString()), k.ayarlar.disDefterler)
        assertTrue("/belgeler/Eski".toPath() in platform.ekKokler)
        val liste = DefterlerModeli(k).also { it.yukle() }.durum
        assertIs<EkranDurumu.Dolu<*>>(liste)
        val ozet = (liste.veri as List<*>).filterIsInstance<com.vktx71.tefsirdefteri.ui.giris.DefterOzeti>().single { it.yol == dis }
        assertTrue(ozet.dis)
        assertEquals("Eski Defter", ozet.ad)

        // Bozuk defter (okunamaz) kapsayıcı üzerinden silinir ve listeden düşer
        val d = withContext(Dispatchers.Default) { DefterDeposu(fs, k.defterKoku()).olustur("Bozuk") }
        fs.write(d.yol) { writeUtf8("{bozuk") }
        assertTrue(k.defterSil(d.yol))
        assertFalse(fs.exists(d.klasor))

        // Dış defter silinince listeden de çıkar; yanındaki dosyalar korunur
        fs.write("/belgeler/Eski/notlar.txt".toPath()) { writeUtf8("not") }
        assertTrue(k.defterSil(dis))
        assertFalse(fs.exists(dis))
        assertTrue(fs.exists("/belgeler/Eski/notlar.txt".toPath()))
        assertTrue(k.ayarlar.disDefterler.isEmpty())
    }

    @Test fun agacGruplamasiVeTefsirSirasiDeftereYazilir() = runTest {
        val k = UygulamaKapsayici(fs, platform, backgroundScope)
        val depo = DefterDeposu(fs, k.defterKoku())
        val d = withContext(Dispatchers.Default) { depo.olustur("Sıra", tefsirler = listOf("a", "b", "c"), gruplama = Gruplama.TEFSIRE_GORE) }
        val m = DefterModeli(k, d.yol)
        m.yukle()
        m.gruplamaDegistir(Gruplama.AYETE_GORE)
        assertEquals(Gruplama.AYETE_GORE, m.agacGruplamasi)
        m.tefsirSirasiniTasi("c", -1)
        m.tefsirSirasiniTasi("a", -1) // zaten başta: değişmez
        val diskte = withContext(Dispatchers.Default) { depo.ac(d.yol).defter }
        assertEquals(Gruplama.AYETE_GORE, diskte.gruplama)
        assertEquals(listOf("a", "c", "b"), diskte.tefsirSirasi)
        // Yeniden açılınca ağaç kaydedilen gruplamayla gelir
        val m2 = DefterModeli(k, d.yol).also { it.yukle() }
        assertEquals(Gruplama.AYETE_GORE, m2.agacGruplamasi)
    }
}
