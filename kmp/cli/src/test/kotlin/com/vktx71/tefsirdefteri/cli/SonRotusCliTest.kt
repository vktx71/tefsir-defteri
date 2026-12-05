package com.vktx71.tefsirdefteri.cli

import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.kaynak.TefsirKaynaklari
import com.vktx71.tefsirdefteri.kaynak.paketliKatalog
import com.vktx71.tefsirdefteri.uygulama.MasaustuKlasorleri
import com.vktx71.tefsirdefteri.uygulama.MasaustuPlatformHizmetleri
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.io.PrintStream
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import okio.FileSystem

/** eksik-listesi-carbon Küçük maddeleri 69, 70, 71 ve 72'nin komut satırı tarafı. */
class SonRotusCliTest {
    private val kok: File = Files.createTempDirectory("tefsir-cli-son").toFile()
    private val fs = FileSystem.SYSTEM
    private val klasorler = MasaustuKlasorleri.bul(mapOf("TEFSIR_DEFTERI_KOK" to kok.path))
    private val platform = MasaustuPlatformHizmetleri("test", klasorler)
    private val katalog = runBlocking { paketliKatalog() }
    private val ortam = CliOrtami(platform, fs) { o ->
        TefsirKaynaklari(fs, o.platform.onbellekKlasoru, o.platform.ayarKlasoru, katalog, dnsCozucu = { null })
    }

    @AfterTest fun temizle() {
        kok.deleteRecursively()
    }

    private fun cli(vararg arg: String): Triple<Int, String, String> {
        val c = BellekCiktisi()
        val kod = CliUygulamasi(c, { ortam }, { null }).calistir(arg.toList())
        return Triple(kod, c.cikis, c.hatalar)
    }

    private fun basarili(vararg arg: String): String {
        val (kod, cikis, hata) = cli(*arg)
        assertEquals(0, kod, cikis + hata)
        return cikis
    }

    @Test fun ustSeviyeCliBayragiVeYalinPin() {
        assertEquals(listOf("recent"), assertIs<Ayristirilan.Calistir>(Ayristirici.ayristir(Tanimlar.KOK, listOf("--cli", "recent"))).argumanlar.yol)
        assertEquals(listOf("pin", "list"), assertIs<Ayristirilan.Calistir>(Ayristirici.ayristir(Tanimlar.KOK, listOf("pin"))).argumanlar.yol)
        assertTrue("Sabit tefsir yok" in basarili("--cli", "pin"))
        basarili("pin", "add", "001-002")
        assertTrue("001-002" in basarili("pin"))
    }

    @Test fun pinRemoveVeRemoveTafsirsKimlikDogrular() {
        basarili("pin", "add", "001-002")
        val (k1, _, h1) = cli("pin", "remove", "001-999")
        assertEquals(1, k1, h1)
        assertTrue("Bilinmeyen tefsir" in h1, h1)
        val (k2, _, h2) = cli("pin", "remove", "001-001")
        assertEquals(1, k2)
        assertTrue("Zaten sabit değil" in h2, h2)
        basarili("pin", "remove", "001-002")

        basarili("new", "--name", "Fatiha", "--ayahs", "1", "--tafsirs", "001-001,001-002", "--no-download")
        val (k3, _, h3) = cli("project", "remove-tafsirs", "--project", "Fatiha", "--tafsirs", "001-999")
        assertEquals(1, k3)
        assertTrue("Bilinmeyen tefsir" in h3, h3)
        val (k4, _, h4) = cli("project", "remove-tafsirs", "--project", "Fatiha", "--tafsirs", "001-003")
        assertEquals(1, k4)
        assertTrue("Projede olmayan" in h4, h4)
        assertTrue("Çıkarıldı: 001-002" in basarili("project", "remove-tafsirs", "--project", "Fatiha", "--tafsirs", "001-002"))
    }

    @Test fun yeniDefterAyardakiGruplamayiKullanir() {
        ortam.ayarlariKaydet(ortam.ayarlar().copy(varsayilanGruplama = Gruplama.AYETE_GORE))
        val cikti = basarili("new", "--name", "Ayetli", "--ayahs", "1:1", "--tafsirs", "001-001", "--no-download")
        assertTrue("Gruplama: ayet bazlı" in cikti, cikti)
        assertTrue("Gruplama: tefsir bazlı" in basarili("new", "--name", "Tefsirli", "--ayahs", "1:1", "--tafsirs", "001-001", "--no-download", "--grouping", "tefsir"))
    }

    @Test fun cacheInfoBaskaIslemYapmaz() {
        val cikti = basarili("cache", "--info", "--all", "--tafsirs", "001-001")
        assertTrue("Önbellek:" in cikti)
        assertFalse("[1/" in cikti, "--info sonrası indirme başlamamalı: $cikti")
    }

    @Test fun flatpakGeciciDizinleriReddedilir() {
        assertNotNull(flatpakGeciciYolUyarisi(File("/tmp/defterler"), flatpakMi = true))
        assertNotNull(flatpakGeciciYolUyarisi(File("/var/tmp"), flatpakMi = true))
        assertNull(flatpakGeciciYolUyarisi(File("/tmp/defterler"), flatpakMi = false))
        assertNull(flatpakGeciciYolUyarisi(File(System.getProperty("user.home"), "Belgeler"), flatpakMi = true))
        assertNull(flatpakGeciciYolUyarisi(File("/tmpx/defter"), flatpakMi = true))
    }

    @Test fun kirikBorudaSessizceCikilir() {
        var cikildi = 0
        val kapali = PrintStream(object : OutputStream() {
            override fun write(b: Int) = throw java.io.IOException("Broken pipe")
        }, true)
        val c = SistemCiktisi(kapali, PrintStream(ByteArrayOutputStream()), kirikBoru = { cikildi++ })
        c.yaz("ilk satır")
        assertEquals(1, cikildi)
        val acik = SistemCiktisi(PrintStream(ByteArrayOutputStream(), true), PrintStream(ByteArrayOutputStream()), kirikBoru = { cikildi++ })
        acik.yaz("satır")
        assertEquals(1, cikildi)
        assertEquals(130, KESINTI_KODU)
    }

    @Test fun eksikYerelKaynakKatalogKullananKomutlardaUyarir() {
        // Kayıtlı ama klasörü olmayan yerel kaynak
        File(platform.ayarKlasoru.toString()).mkdirs()
        File(platform.ayarKlasoru.toString(), com.vktx71.tefsirdefteri.kaynak.YerelKaynaklar.KAYIT_DOSYASI)
            .writeText("""{"100":{"base_path":"${File(kok, "yok-depo").path.replace("\\", "\\\\")}"}}""")
        val o = CliOrtami(platform, fs) { x ->
            runBlocking { TefsirKaynaklari(fs, x.platform.onbellekKlasoru, x.platform.ayarKlasoru, katalog, dnsCozucu = { null }) }
        }
        val c = BellekCiktisi()
        assertEquals(0, CliUygulamasi(c, { o }, { null }).calistir(listOf("tafsirs")))
        assertTrue("UYARI:" in c.hatalar, c.hatalar)
    }

    @Test fun kilavuzSemaVeOrtamDegiskenleriniAnlatir() {
        val m = basarili("manual")
        for (parca in listOf("tefsir-kunye.json", "dosya_kalibi", "TEFSIR_DEFTERI_VERI", "TEFSIR_DEFTERI_KOK", "redirect_only", "target_not_in_source", "ajan iş akışı", "130")) {
            assertTrue(parca in m, parca)
        }
        assertTrue(m.lines().size > 200)
    }
}
