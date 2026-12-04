package com.vktx71.tefsirdefteri.cli

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.OnbellekAnahtari
import com.vktx71.tefsirdefteri.cekirdek.OnbellekIcerigi
import com.vktx71.tefsirdefteri.cekirdek.OnbellekYoneticisi
import com.vktx71.tefsirdefteri.kapak.OtomatikKapak
import com.vktx71.tefsirdefteri.kaynak.TefsirKaynaklari
import com.vktx71.tefsirdefteri.kaynak.paketliKatalog
import com.vktx71.tefsirdefteri.uygulama.MasaustuKlasorleri
import com.vktx71.tefsirdefteri.uygulama.MasaustuPlatformHizmetleri
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okio.FileSystem
import okio.Path.Companion.toPath

/** eksik-listesi-carbon Bölüm 4 ve 6 Önemli maddelerinin komut satırı tarafı. */
class Onemli46CliTest {
    private val kok: File = Files.createTempDirectory("tefsir-cli-onemli").toFile()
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

    private fun cli(vararg arg: String): Pair<Int, String> {
        val c = BellekCiktisi()
        val kod = CliUygulamasi(c, { ortam }, { null }).calistir(arg.toList())
        return kod to c.cikis + c.hatalar
    }

    private fun basarili(vararg arg: String): String {
        val (kod, cikti) = cli(*arg)
        assertEquals(0, kod, cikti)
        return cikti
    }

    // Madde 68: özel yolda oluşturulan defter recent ve --project <ad> ile bulunur
    @Test fun ozelYoldakiDefterRecentteGorunur() {
        val dis = File(kok, "baska-yer").apply { mkdirs() }
        basarili("new", "--name", "Dis Defter", "--ayahs", "1:1", "--tafsirs", "001-001", "--no-download", "--path", dis.path)
        val json = Json.parseToJsonElement(basarili("recent", "--json")).jsonArray
        val kayit = json.single { it.jsonObject["name"]!!.jsonPrimitive.content == "Dis Defter" }.jsonObject
        assertTrue(kayit["path"]!!.jsonPrimitive.content.startsWith(dis.path))
        assertTrue(kayit["last_opened"]!!.jsonPrimitive.content.isNotBlank())
        assertTrue("Dis Defter" in basarili("project", "info", "--project", "Dis Defter"))
    }

    // Madde 68: JSON şemaları
    @Test fun sourcesVeTafsirsJsonAlanlari() {
        val kaynaklar = Json.parseToJsonElement(basarili("sources", "--json")).jsonObject
        val k = kaynaklar["005"]!!.jsonObject
        for (alan in listOf("id", "source_type", "cross_ref_keyword", "url_pattern", "request_delay")) assertTrue(alan in k, alan)
        val tefsirler = Json.parseToJsonElement(basarili("tafsirs", "--json")).jsonObject
        assertTrue("note" in tefsirler["003-001"]!!.jsonObject)
        val yerel = Json.parseToJsonElement(basarili("kaynak", "listele", "--json"))
        assertTrue(yerel is kotlinx.serialization.json.JsonObject)
    }

    // Madde 43 ve 48: --birlestirme bayrağı ve auto_cover.png
    @Test fun birlestirmeBayragiVeOtomatikKapakDosyasi() {
        basarili("new", "--name", "Kapakli", "--ayahs", "1:1", "--tafsirs", "001-001", "--no-download")
        val tdp = ortam.depo().listele().single()
        assertTrue(fs.exists(tdp.parent!! / OtomatikKapak.DOSYA))
        val cikti = basarili("export", "--project", tdp.toString(), "--format", "html", "--birlestirme")
        assertTrue("Dışa aktarıldı" in cikti, cikti)
    }

    // Madde 65: cache --temizle-hatali
    @Test fun temizleHataliAltafsirTamSayfasiniIsaretciyeCevirir() {
        val a = OnbellekAnahtari("005", "1", AyetRef(1, 1))
        val b = OnbellekAnahtari("005", "1", AyetRef(1, 2))
        ortam.kaynaklar.onbellek.kaydet(a, "<html>" + "x".repeat(45 * 1024) + "</html>")
        ortam.kaynaklar.onbellek.kaydet(b, "<p>kısa gerçek metin</p>")
        // Okurken de 40 KB üstü Altafsir kaydı "tefsir yok" sayılır
        assertEquals(OnbellekIcerigi.Bulunamadi, ortam.kaynaklar.onbellek.oku(a))
        assertTrue("Hatalı kayıt düzeltildi: 1" in basarili("cache", "--temizle-hatali"))
        val dosya = ortam.kaynaklar.onbellek.yol(a)
        assertEquals(OnbellekYoneticisi.BULUNAMADI_ISARETI, fs.read(dosya) { readUtf8() })
        assertTrue(ortam.kaynaklar.onbellek.oku(b) is OnbellekIcerigi.Metin)
    }

    // Madde 64: önbellekte quran.com kaydı yokken denetim boş geçer
    @Test fun hizaDenetimiBosOnbellekte() {
        assertTrue("Denetlenen: 0" in basarili("cache", "--hiza-denetle"))
        val (kod, cikti) = cli("cache", "--hiza-denetle", "--tafsirs", "001-001")
        assertEquals(1, kod, cikti)
        assertTrue("yalnız quran.com" in cikti)
    }
}
