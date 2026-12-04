package com.vktx71.tefsirdefteri.guncelleme

import com.vktx71.tefsirdefteri.kaynak.AgEngeli
import com.vktx71.tefsirdefteri.kaynak.HttpIstemcisi
import com.vktx71.tefsirdefteri.kaynak.HttpYaniti
import com.vktx71.tefsirdefteri.ui.giris.GuncellemeDurumu
import com.vktx71.tefsirdefteri.ui.giris.GuncellemeModeli
import com.vktx71.tefsirdefteri.uygulama.SahtePlatform
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** Madde 59: uygulama içi güncelleyici. */
class GuncellemeTest {
    private fun yayin(etiket: String, taslak: Boolean = false, onYayin: Boolean = false, varliklar: String = "[]") =
        """{"tag_name":"$etiket","draft":$taslak,"prerelease":$onYayin,"html_url":"https://github.com/vktx71/tefsir-defteri/releases/tag/$etiket","body":"Notlar","assets":$varliklar}"""

    @Test fun surumKarsilastirma() {
        assertEquals(listOf(0, 17, 1), Guncelleme.ayristir("v0.17.1"))
        assertTrue(Guncelleme.yeniMi("0.18", "0.17.1"))
        assertTrue(Guncelleme.yeniMi("0.17.10", "0.17.9"))
        assertFalse(Guncelleme.yeniMi("0.17.1", "0.17.1"))
        assertFalse(Guncelleme.yeniMi("0.13.0", "0.13"))
        assertFalse(Guncelleme.yeniMi("0.16.9", "0.17"))
        assertFalse(Guncelleme.yeniMi("abc", "0.1"))
    }

    @Test fun yayinAyristirilir() {
        assertNull(Guncelleme.yanitiCoz(yayin("v0.17.1"), "0.17.1"))
        assertNull(Guncelleme.yanitiCoz(yayin("v0.18.0", taslak = true), "0.17.1"))
        assertNull(Guncelleme.yanitiCoz(yayin("v0.18.0", onYayin = true), "0.17.1"))
        // Yol içeren etiket kabul edilmez
        assertNull(Guncelleme.yanitiCoz(yayin("v99.0/../../x"), "0.17.1"))
        val b = assertNotNull(Guncelleme.yanitiCoz(yayin("v0.18.0"), "0.17.1"))
        assertEquals("0.18.0", b.surum)
        assertEquals("Notlar", b.notlar)
        assertNull(b.kurulum)
        assertFailsWith<GuncellemeHatasi> { Guncelleme.yanitiCoz("{bozuk", "0.1") }
    }

    @Test fun kurulumDosyasiVeOzetSecilir() {
        val varliklar = """[
            {"name":"TefsirDefteri-0.17.0.msi","browser_download_url":"https://github.com/x/eski.msi","size":1},
            {"name":"TefsirDefteri-0.18.0.msi","browser_download_url":"https://github.com/vktx71/tefsir-defteri/releases/download/v0.18.0/TefsirDefteri-0.18.0.msi","size":1234,
             "digest":"sha256:${"a".repeat(64)}"},
            {"name":"TefsirDefteri-0.18.0-Kurulum.exe","browser_download_url":"https://evil.example/k.exe","size":1},
            {"name":"TefsirDefteri-0.18.0-Kurulum.exe.sha256","browser_download_url":"https://github.com/x/k.sha256"}
        ]"""
        val b = assertNotNull(Guncelleme.yanitiCoz(yayin("v0.18.0", varliklar = varliklar), "0.17.1", Guncelleme::windowsKurulumAdlari))
        val k = assertNotNull(b.kurulum)
        assertEquals("TefsirDefteri-0.18.0.msi", k.ad)
        assertEquals(KurulumTuru.MSI, k.tur)
        assertEquals("a".repeat(64), k.ozet)
        assertEquals(1234, k.boyut)
        // İzinsiz sunucudaki kurulum seçilmez
        val yalnizExe = """[{"name":"TefsirDefteri-0.18.0-Kurulum.exe","browser_download_url":"https://evil.example/k.exe"}]"""
        assertNull(Guncelleme.yanitiCoz(yayin("v0.18.0", varliklar = yalnizExe), "0.17.1", Guncelleme::windowsKurulumAdlari)!!.kurulum)
        assertEquals("ab".repeat(32), Guncelleme.ozetDosyasiniCoz("${"AB".repeat(32)}  TefsirDefteri-0.18.0.msi\n"))
        assertNull(Guncelleme.ozetDosyasiniCoz("kısa  dosya"))
        assertFalse(Guncelleme.izinliMi("http://github.com/x"))
        assertTrue(Guncelleme.izinliMi("https://objects.githubusercontent.com/x"))
    }

    private class Sahte(val yanitlar: Map<String, HttpYaniti>) : HttpIstemcisi {
        val istenenler = mutableListOf<String>()
        override suspend fun getir(adres: String, enCokBayt: Long, sslDogrula: Boolean): HttpYaniti {
            istenenler += adres
            return yanitlar[adres] ?: HttpYaniti(404, ByteArray(0))
        }
    }

    @Test fun yalnizIzinliYonlendirmeIzlenirVeHttpHatasiGuncelSayilmaz() = runTest {
        val api = Guncelleme.SURUM_API_ADRESI
        val ok = Sahte(mapOf(
            api to HttpYaniti(302, ByteArray(0), "https://github.com/son"),
            "https://github.com/son" to HttpYaniti(200, yayin("v9.0").encodeToByteArray()),
        ))
        assertEquals("9.0", Guncelleme.denetle(ok, "0.17.1")?.surum)
        val kotu = Sahte(mapOf(api to HttpYaniti(302, ByteArray(0), "https://evil.example/x")))
        assertFailsWith<AgEngeli> { Guncelleme.denetle(kotu, "0.17.1") }
        val sinir = Sahte(mapOf(api to HttpYaniti(403, ByteArray(0))))
        assertFailsWith<GuncellemeHatasi> { Guncelleme.denetle(sinir, "0.17.1") }
    }

    private suspend fun bekle(kosul: () -> Boolean) = withContext(Dispatchers.Default) {
        withTimeout(10.seconds) { while (!kosul()) delay(5) }
    }

    @Test fun acilisDenetimiSessizElleDenetimGorunur() = runTest {
        val k = UygulamaKapsayici(FakeFileSystem(), SahtePlatform(), backgroundScope)
        // Yayın yok (404): açılışta pencere açılmaz
        val m = GuncellemeModeli(k, { Sahte(emptyMap()) }, { "0.17.1" })
        m.acilistaDenetle()
        bekle { m.durum !is GuncellemeDurumu.Denetleniyor }
        assertIs<GuncellemeDurumu.Hata>(m.durum)
        assertFalse(m.pencereAcik)
        // Elle denetim sonucu her durumda gösterir
        m.elleDenetle()
        bekle { m.durum !is GuncellemeDurumu.Denetleniyor }
        assertTrue(m.pencereAcik)

        // Yeni sürüm varsa açılışta da pencere açılır; ayar kapalıysa hiç denetlenmez
        val yeni = Sahte(mapOf(Guncelleme.SURUM_API_ADRESI to HttpYaniti(200, yayin("v9.0").encodeToByteArray())))
        val m2 = GuncellemeModeli(k, { yeni }, { "0.17.1" })
        m2.acilistaDenetle()
        bekle { m2.durum !is GuncellemeDurumu.Denetleniyor }
        assertIs<GuncellemeDurumu.Var>(m2.durum)
        assertTrue(m2.pencereAcik)
        // Kurulum yolu olmayan platformda yalnız sayfa açılır
        assertFalse(m2.kurulabilir((m2.durum as GuncellemeDurumu.Var).bilgi))

        k.ayarlariDegistir(k.ayarlar.copy(guncellemeleriDenetle = false))
        val m3 = GuncellemeModeli(k, { yeni }, { "0.17.1" })
        m3.acilistaDenetle()
        assertEquals(GuncellemeDurumu.Bos, m3.durum)
        assertTrue(yeni.istenenler.size == 1)
        // Geliştirme sürümü (sayısız) açılışta denetlemez
        k.ayarlariDegistir(k.ayarlar.copy(guncellemeleriDenetle = true))
        val m4 = GuncellemeModeli(k, { yeni }, { "geliştirme" })
        m4.acilistaDenetle()
        assertEquals(GuncellemeDurumu.Bos, m4.durum)
    }
}
