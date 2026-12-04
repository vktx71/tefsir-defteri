package com.vktx71.tefsirdefteri.cli

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.DefterDeposu
import com.vktx71.tefsirdefteri.cekirdek.OnbellekAnahtari
import com.vktx71.tefsirdefteri.cekirdek.SureYokSayma
import com.vktx71.tefsirdefteri.kaynak.TefsirKaynaklari
import com.vktx71.tefsirdefteri.kaynak.paketliKatalog
import com.vktx71.tefsirdefteri.uygulama.MasaustuKlasorleri
import com.vktx71.tefsirdefteri.uygulama.MasaustuPlatformHizmetleri
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipFile
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath

/**
 * Komutların uçtan uca çalışması; her test kendi geçici kökünde
 * (TEFSIR_DEFTERI_KOK düzeni) çalışır ve ağa çıkmaz: DNS çözücü her
 * adı reddeder, içerik önbelleğe elle konur.
 */
class CalistirmaTest {
    private val kok: File = Files.createTempDirectory("tefsir-cli-test").toFile()
    private val fs = FileSystem.SYSTEM
    private val klasorler = MasaustuKlasorleri.bul(mapOf("TEFSIR_DEFTERI_KOK" to kok.path))
    private val platform = MasaustuPlatformHizmetleri("test", klasorler)
    private val katalog = runBlocking { paketliKatalog() }
    private val ortam = CliOrtami(platform, fs) { o ->
        TefsirKaynaklari(fs, o.platform.onbellekKlasoru, o.platform.ayarKlasoru, katalog, dnsCozucu = { null })
    }
    private val defterKoku: Path = klasorler.veri / "Defterler"

    @AfterTest fun temizle() {
        kok.deleteRecursively()
    }

    private class Sonuc(val kod: Int, val cikis: String, val hata: String)

    private fun cli(vararg arg: String, girdi: String? = null): Sonuc {
        val c = BellekCiktisi()
        val kod = CliUygulamasi(c, { ortam }, { girdi }).calistir(arg.toList())
        return Sonuc(kod, c.cikis, c.hatalar)
    }

    private fun basarili(vararg arg: String): String {
        val s = cli(*arg)
        assertEquals(0, s.kod, "çıkış kodu; hata: ${s.hata}\nçıktı: ${s.cikis}")
        return s.cikis
    }

    private fun onbellegeKoy(kaynak: String, tefsir: String, ayet: AyetRef, html: String) =
        ortam.kaynaklar.onbellek.kaydet(OnbellekAnahtari(kaynak, tefsir, ayet), html)

    private fun fatihaOlustur(): Path {
        val cikis = basarili("new", "--name", "Fatiha Defteri", "--ayahs", "1:1-3", "--tafsirs", "001-001,001-002", "--no-download")
        assertTrue("Proje oluşturuldu:" in cikis, cikis)
        assertTrue("Ayet sayısı: 3, tefsir sayısı: 2" in cikis, cikis)
        val tdp = DefterDeposu(fs, defterKoku).listele().single()
        return tdp
    }

    private fun defter(tdp: Path) = DefterDeposu(fs, defterKoku).ac(tdp).defter

    @Test fun defterOlusturVeListele() {
        val tdp = fatihaOlustur()
        assertTrue(tdp.toString().startsWith(defterKoku.toString()), "$tdp")
        assertEquals(listOf(AyetRef(1, 1), AyetRef(1, 2), AyetRef(1, 3)), defter(tdp).ayetler)

        val liste = basarili("recent")
        assertTrue("Fatiha Defteri" in liste && tdp.toString() in liste, liste)
        val json = Json.parseToJsonElement(basarili("list", "--json")).jsonArray
        assertEquals("Fatiha Defteri", json.single().jsonObject["name"]!!.jsonPrimitive.content)

        // Aynı ad ikinci kez oluşturulamaz
        val ikinci = cli("new", "--name", "Fatiha Defteri", "--ayahs", "1", "--tafsirs", "001-001", "--no-download")
        assertEquals(1, ikinci.kod)
        assertTrue(ikinci.hata.startsWith("HATA:"), ikinci.hata)
    }

    @Test fun olusturmaHatalari() {
        val tumu = cli("new", "--name", "X", "--tafsirs", "001-001")
        assertEquals(1, tumu.kod)
        assertTrue("Ayet belirtin" in tumu.hata, tumu.hata)

        val bilinmeyen = cli("new", "--name", "X", "--ayahs", "1", "--tafsirs", "999-999", "--no-download")
        assertEquals(1, bilinmeyen.kod)
        assertTrue("Bilinmeyen tefsir kimlikleri: 999-999" in bilinmeyen.hata, bilinmeyen.hata)

        val sabitYok = cli("new", "--name", "X", "--ayahs", "1", "--no-download")
        assertTrue("sabit tefsir listesi boş" in sabitYok.hata, sabitYok.hata)

        val gecersizAyet = cli("new", "--name", "X", "--ayahs", "1:9", "--tafsirs", "001-001", "--no-download")
        assertEquals(1, gecersizAyet.kod)
        assertTrue("ayetleri yok" in gecersizAyet.hata, gecersizAyet.hata)
        assertTrue(DefterDeposu(fs, defterKoku).listele().isEmpty())
    }

    @Test fun eskiSureBicimiVeSabitListe() {
        basarili("pin", "add", "001-002")
        assertTrue("001-002" in basarili("pin", "list"))
        assertTrue("[sabit]" in basarili("tafsirs", "--pinned"))
        basarili("new", "--name", "Ihlas", "--surah", "112", "--no-download")
        val d = defter(DefterDeposu(fs, defterKoku).listele().single())
        assertEquals(4, d.ayetler.size)
        assertEquals(listOf("001-002"), d.tefsirler)
        basarili("pin", "remove", "001-002")
        assertTrue("Sabit tefsir yok" in basarili("pin", "list"))
    }

    @Test fun ayetVeTefsirEkleCikarYokSay() {
        val tdp = fatihaOlustur()
        // Defter adıyla da bulunur
        assertTrue("2 ayet eklendi." in basarili("project", "add-ayahs", "--project", "Fatiha Defteri", "--ayahs", "1:6-7", "--no-download"))
        assertEquals(5, defter(tdp).ayetler.size)

        basarili("project", "ignore", "--project", tdp.toString(), "--tafsir", "001-001", "--ayahs", "1:2-3")
        assertEquals(SureYokSayma.Ayetler(setOf(2, 3)), defter(tdp).yokSayilanlar["001-001"]?.get(1))
        basarili("project", "unignore", "--project", tdp.toString(), "--tafsir", "001-001", "--ayahs", "1:2")
        assertEquals(SureYokSayma.Ayetler(setOf(3)), defter(tdp).yokSayilanlar["001-001"]?.get(1))

        // Ayet çıkarılınca o ayetin yok sayma kaydı da gider
        assertTrue("1 ayet çıkarıldı." in basarili("project", "remove-ayahs", "--project", tdp.toString(), "--ayahs", "1:3"))
        val d = defter(tdp)
        assertEquals(listOf(1, 2, 6, 7), d.ayetler.map { it.ayet })
        assertTrue(d.yokSayilanlar.isEmpty(), "${d.yokSayilanlar}")

        basarili("project", "add-tafsirs", "--project", tdp.toString(), "--tafsirs", "001-003", "--no-download")
        basarili("project", "order", "--project", tdp.toString(), "--tafsirs", "001-003,001-001,001-002")
        assertEquals(listOf("001-003", "001-001", "001-002"), defter(tdp).tefsirSirasi)
        assertEquals(1, cli("project", "order", "--project", tdp.toString(), "--tafsirs", "001-001").kod)
        basarili("project", "remove-tafsirs", "--project", tdp.toString(), "--tafsirs", "001-003")
        assertEquals(listOf("001-001", "001-002"), defter(tdp).tefsirler)

        assertEquals(1, cli("project", "ignore", "--project", tdp.toString(), "--tafsir", "001-009", "--ayahs", "1:1").kod)

        basarili("project", "set", "--project", tdp.toString(), "--name", "Yeni Ad", "--grouping", "ayet", "--cover", "yok")
        val bilgi = Json.parseToJsonElement(basarili("project", "info", "--project", tdp.toString(), "--json")).jsonObject
        assertEquals("Yeni Ad", bilgi["name"]!!.jsonPrimitive.content)
        assertEquals("ayah_based", bilgi["grouping_mode"]!!.jsonPrimitive.content)
        assertEquals("none", bilgi["cover_settings"]!!.jsonObject["type"]!!.jsonPrimitive.content)
        assertEquals(4, bilgi["ayah_count"]!!.jsonPrimitive.int)
        val metin = basarili("project", "info", "--project", tdp.parent.toString())
        assertTrue("Gruplama: ayet bazlı" in metin && "001-001  Beydavi Tefsiri" in metin, metin)
    }

    @Test fun projeBulunamadi() {
        val s = cli("project", "info", "--project", (kok.toOkioPath() / "yok.tdp").toString())
        assertEquals(1, s.kod)
        assertTrue("Proje dosyası bulunamadı" in s.hata, s.hata)
    }

    @Test fun onbellektekiIcerikIndirmeyeGitmez() {
        val tdp = fatihaOlustur()
        for (a in 1..3) {
            onbellegeKoy("001", "001", AyetRef(1, a), "<p>Beydavi $a</p>")
            onbellegeKoy("001", "002", AyetRef(1, a), "<p>Celaleyn $a</p>")
        }
        val cikis = basarili("project", "download", "--project", tdp.toString())
        assertTrue("Tamamlandı: 6 önbellekten, 0 indirildi, 0 kaynakta yok, 0 hata" in cikis, cikis)
        val bilgi = basarili("cache", "--info")
        assertTrue("Dosya sayısı: 6" in bilgi, bilgi)
    }

    private fun icerikleriKoy() {
        for (a in 1..3) {
            onbellegeKoy("001", "001", AyetRef(1, a), "<p>Beydavi metni $a</p>")
            onbellegeKoy("001", "002", AyetRef(1, a), "<p>Celaleyn metni $a</p>")
        }
    }

    /** Madde 1: --font-size sınır dışıysa hata verir, HTML'de uyarır ama çalışır. */
    @Test fun pdfYaziBoyutuSecenegi() {
        val tdp = fatihaOlustur()
        icerikleriKoy()
        val kotu = cli("export", "--project", tdp.toString(), "--format", "html", "--font-size", "30")
        assertTrue(kotu.kod != 0 && "--font-size" in kotu.hata, kotu.hata)
        val s = cli("export", "--project", tdp.toString(), "--format", "html", "--font-size", "16")
        assertEquals(0, s.kod, s.hata)
        assertTrue("yalnız PDF" in s.hata, s.hata)
    }

    @Test fun htmlVeEpubDisaAktarma() {
        val tdp = fatihaOlustur()
        icerikleriKoy()
        val html = basarili("export", "--project", tdp.toString(), "--format", "html", "--no-embed-font")
        val htmlYol = html.lineSequence().first { it.startsWith("Dışa aktarıldı: ") }.removePrefix("Dışa aktarıldı: ")
        // Windows'ta yol ayracı ters bölü; denetim ayraçtan bağımsız olsun
        assertTrue(htmlYol.endsWith(".html") && htmlYol.replace('\\', '/').contains("/exports/"), htmlYol)
        val htmlMetni = File(htmlYol).readText()
        assertTrue("Beydavi metni 2" in htmlMetni && "Celaleyn metni 3" in htmlMetni)

        val epubHedef = File(kok, "cikti/fatiha.epub")
        val epub = basarili("export", "--project", tdp.toString(), "--format", "epub", "--output", epubHedef.path, "--no-cover")
        assertTrue("Dışa aktarıldı: ${epubHedef.path}" in epub, epub)
        ZipFile(epubHedef).use { z ->
            assertEquals("application/epub+zip", z.getInputStream(z.getEntry("mimetype")).readBytes().decodeToString())
            val icerik = z.entries().toList().filter { it.name.endsWith(".xhtml") }
                .joinToString { z.getInputStream(it).readBytes().decodeToString() }
            assertTrue("Beydavi metni 1" in icerik)
        }
        // Geçici üretim klasörü kalmaz
        assertEquals(listOf("fatiha.epub"), epubHedef.parentFile.list()!!.toList())
    }

    @Test fun eksikIcerikteUyariVerilir() {
        val tdp = fatihaOlustur()
        onbellegeKoy("001", "001", AyetRef(1, 1), "<p>Tek</p>")
        val s = cli("export", "--project", tdp.toString(), "--format", "html")
        assertEquals(0, s.kod, s.hata)
        assertTrue("indirilmemiş" in s.hata, s.hata)
    }

    @Test fun pdfDisaAktarmaIkiTema() {
        val tdp = fatihaOlustur()
        icerikleriKoy()
        val hedef = File(kok, "pdf/Fatiha.pdf")
        val s = basarili("export", "--project", tdp.toString(), "--format", "pdf", "--pdf-theme", "both", "--output", hedef.path)
        val koyu = File(kok, "pdf/Fatiha-koyu.pdf")
        assertTrue("Dışa aktarıldı: ${hedef.path}" in s && "Dışa aktarıldı: ${koyu.path}" in s, s)
        for (f in listOf(hedef, koyu)) {
            assertTrue(f.length() > 1000, "${f.name}: ${f.length()}")
            assertEquals("%PDF", f.readBytes().copyOf(4).decodeToString())
        }

        // Varsayılan yer ve Python adıyla tema
        val acik = basarili("export", "--project", tdp.toString(), "--format", "pdf", "--pdf-tema", "koyu")
        assertTrue(acik.trim().endsWith("-koyu.pdf"), acik)
    }

    @Test fun koyuEkliDefterAdindaIkiTemaKaybolmaz() {
        // Güvenli ad zaten "-koyu" ile bitiyor: açık PDF koyunun hedefine gitmemeli
        basarili("new", "--name", "Ders-koyu", "--ayahs", "1:1-3", "--tafsirs", "001-001,001-002", "--no-download")
        val tdp = DefterDeposu(fs, defterKoku).listele().single { it.name.startsWith("Ders-koyu") }
        icerikleriKoy()
        val hedef = File(kok, "pdf2/Ders.pdf")
        val s = basarili("export", "--project", tdp.toString(), "--format", "pdf", "--pdf-theme", "both", "--output", hedef.path)
        val koyu = File(kok, "pdf2/Ders-koyu.pdf")
        assertTrue("Dışa aktarıldı: ${hedef.path}" in s && "Dışa aktarıldı: ${koyu.path}" in s, s)
        assertTrue(hedef.length() > 1000 && koyu.length() > 1000, s)
        assertTrue(!hedef.readBytes().contentEquals(koyu.readBytes()), "açık ve koyu PDF ayrı olmalı")
    }

    @Test fun yonlendirmeTaramaUygulamaVeYokSayma() {
        val tdp = fatihaOlustur()
        // Kaynak 001 için arama kelimesi defterde ayarlanır
        val depo = DefterDeposu(fs, defterKoku)
        val dosya = depo.ac(tdp)
        depo.kaydet(dosya, dosya.defter.yonlendirmeKelimesiAyarla("001", "bkz:"))
        icerikleriKoy()
        onbellegeKoy("001", "001", AyetRef(1, 1), "<p>Bu ayet için bkz: 5 ve ayrıca bkz: 2</p>")

        val tarama = basarili("crossref", "--project", tdp.toString())
        assertTrue("2 referans bulundu (1 tanesi projede yok" in tarama, tarama)
        assertTrue("→ Ayet 5 [EKSİK]" in tarama && "→ Ayet 2 [projede]" in tarama, tarama)
        assertTrue("--apply" in tarama)

        val json = Json.parseToJsonElement(basarili("crossref", "--project", tdp.toString(), "--json")).jsonArray
        val eksik = json.map { it.jsonObject }.single { it["ref_ayah"]!!.jsonPrimitive.int == 5 }
        val kimlik = eksik["ref_id"]!!.jsonPrimitive.content

        // Yok sayılan atıf gizlenir, uygulamada eklenmez
        assertTrue("Yok sayıldı: $kimlik" in basarili("crossref", "--project", tdp.toString(), "--ignore", kimlik))
        assertTrue(kimlik in defter(tdp).yokSayilanYonlendirmeler)
        val gizli = basarili("crossref", "--project", tdp.toString())
        assertTrue("1 yok sayılmış referans gizlendi" in gizli, gizli)
        assertTrue("Eklenecek eksik referans yok." in basarili("crossref", "--project", tdp.toString(), "--apply", "--no-download"))
        assertTrue("yok sayılmış" in basarili("crossref", "--project", tdp.toString(), "--include-ignored"))

        basarili("crossref", "--project", tdp.toString(), "--unignore", kimlik)
        val uygula = basarili("crossref", "--project", tdp.toString(), "--apply", "--no-download")
        assertTrue("1 referans ayeti eklendi" in uygula, uygula)
        val d = defter(tdp)
        assertTrue(AyetRef(1, 5) in d.ayetler)
        // Ayet yalnız atıf veren tefsirde listelenir
        assertFalse(d.yokSayildiMi("001-001", 1, 5))
        assertTrue(d.yokSayildiMi("001-002", 1, 5))

        assertEquals(1, cli("crossref", "--project", tdp.toString(), "--apply", "--only", "99").kod)
    }

    @Test fun disaAktarmaDefterinKendiDosyasininUzerineYazmaz() {
        val tdp = fatihaOlustur()
        icerikleriKoy()
        val once = File(tdp.toString()).readText()

        val kendisi = cli("export", "--project", tdp.toString(), "--format", "html", "--output", tdp.toString())
        assertEquals(1, kendisi.kod, kendisi.cikis)
        assertTrue("defterin kendi dosyası" in kendisi.hata, kendisi.hata)
        assertEquals(once, File(tdp.toString()).readText())
        assertEquals("Fatiha Defteri", defter(tdp).ad)

        // Boş klasör de dosyaya çevrilmez
        val klasor = File(kok, "bos-klasor").apply { mkdirs() }
        val dizin = cli("export", "--project", tdp.toString(), "--format", "html", "--output", klasor.path)
        assertEquals(1, dizin.kod)
        assertTrue("klasör" in dizin.hata, dizin.hata)
        assertTrue(klasor.isDirectory)

        // Defter klasöründeki başka türden dosyaya da yazılmaz; geçici klasör kalmaz
        val yanDosya = File(File(tdp.toString()).parentFile, "kapak.png").apply { writeText("resim") }
        val oncekiListe = File(tdp.toString()).parentFile.list()!!.toSet()
        assertEquals(1, cli("export", "--project", tdp.toString(), "--format", "html", "--output", yanDosya.path).kod)
        assertEquals("resim", yanDosya.readText())
        assertEquals(oncekiListe, File(tdp.toString()).parentFile.list()!!.toSet())
    }

    @Test fun tekKoyuTemadaVerilenAdKorunur() {
        val tdp = fatihaOlustur()
        icerikleriKoy()
        val hedef = File(kok, "pdf/d.pdf")
        val s = basarili("export", "--project", tdp.toString(), "--format", "pdf", "--pdf-theme", "dark", "--output", hedef.path)
        assertTrue("Dışa aktarıldı: ${hedef.path}" in s, s)
        assertEquals(listOf("d.pdf"), hedef.parentFile.list()!!.toList())
    }

    @Test fun indirmeHatasindaButunKomutlarAyniKoduDoner() {
        // Ağ kapalı: DNS çözücü her adı reddeder, her öge hata alır
        val yeni = cli("new", "--name", "Ag Yok", "--ayahs", "1:1", "--tafsirs", "006-001")
        assertEquals(INDIRME_HATASI_KODU, yeni.kod, yeni.cikis)
        assertTrue("öge indirilemedi" in yeni.hata, yeni.hata)
        val tdp = DefterDeposu(fs, defterKoku).listele().single().toString()

        val tefsirEkle = cli("project", "add-tafsirs", "--project", tdp, "--tafsirs", "009-001")
        assertEquals(INDIRME_HATASI_KODU, tefsirEkle.kod, tefsirEkle.cikis)
        val ayetEkle = cli("project", "add-ayahs", "--project", tdp, "--ayahs", "1:2")
        assertEquals(INDIRME_HATASI_KODU, ayetEkle.kod, ayetEkle.cikis)
        val indir = cli("project", "download", "--project", tdp)
        assertEquals(INDIRME_HATASI_KODU, indir.kod, indir.cikis)

        // İndirme istenmezse başarı
        assertEquals(0, cli("project", "add-ayahs", "--project", tdp, "--ayahs", "1:3", "--no-download").kod)
    }

    @Test fun yonlendirmeUygulamaJsonGecerliVeYalnizVerenTefsirIndirilir() {
        val tdp = fatihaOlustur()
        val depo = DefterDeposu(fs, defterKoku)
        val dosya = depo.ac(tdp)
        depo.kaydet(dosya, dosya.defter.yonlendirmeKelimesiAyarla("001", "bkz:"))
        icerikleriKoy()
        onbellegeKoy("001", "001", AyetRef(1, 1), "<p>Bu ayet için bkz: 5</p>")

        val s = cli("crossref", "--project", tdp.toString(), "--apply", "--json")
        // Standart çıktı tek başına ayrıştırılabilir JSON
        val dizi = Json.parseToJsonElement(s.cikis).jsonArray
        assertEquals(5, dizi.single().jsonObject["ref_ayah"]!!.jsonPrimitive.int)
        assertTrue("1 referans ayeti eklendi" in s.hata, s.hata)
        // Yalnız atıf veren 001-001 için tek öge denenir (001-002 listelemez)
        assertTrue("1 ayet tefsiri kontrol ediliyor" in s.hata, s.hata)
        assertEquals(INDIRME_HATASI_KODU, s.kod)
    }

    @Test fun projeSilme() {
        val tdp = fatihaOlustur()
        assertTrue("İptal edildi." in cli("project", "delete", "--project", tdp.toString(), girdi = "h").cikis)
        assertTrue(fs.exists(tdp))
        assertTrue("Proje silindi" in cli("project", "delete", "--project", tdp.toString(), girdi = "e").cikis)
        assertFalse(fs.exists(tdp.parent!!))
        assertTrue("Son proje kaydı yok" in basarili("recent"))
    }

    @Test fun bozukDefterSilinebilirDisKlasordekiYabanciDosyaKalir() {
        val tdp = fatihaOlustur()
        File(tdp.toString()).writeText("{bozuk")
        val s = basarili("project", "delete", "--project", tdp.toString(), "--yes")
        assertTrue("Proje silindi" in s, s)
        assertFalse(fs.exists(tdp.parent!!))

        // Kök dışındaki, yabancı dosya taşıyan klasörde yalnız defter dosyası silinir
        val dis = File(kok, "disarida/Tez").apply { mkdirs() }
        basarili("new", "--name", "Tez", "--ayahs", "1:1", "--tafsirs", "001-001", "--no-download", "--path", dis.parent)
        val disTdp = File(dis, "Tez.tdp")
        assertTrue(disTdp.isFile)
        File(dis, "tez-notlari.docx").writeText("önemli")
        assertTrue("Yalnızca proje dosyası" in cli("project", "delete", "--project", disTdp.path, girdi = "h").cikis)
        basarili("project", "delete", "--project", disTdp.path, "--yes")
        assertFalse(disTdp.exists())
        assertTrue(File(dis, "tez-notlari.docx").isFile)
    }

    @Test fun yalnizYonlendirmeOlanAyetlerYokSayilirVeKelimeAyarlanir() {
        val tdp = fatihaOlustur()
        icerikleriKoy()
        onbellegeKoy("001", "001", AyetRef(1, 1), "<p>Bu ayetin tefsiri için bkz: 3</p>")
        onbellegeKoy("001", "001", AyetRef(1, 2), "<p>bkz: 3</p>")
        val kelime = basarili("crossref", "--project", tdp.toString(), "--keyword", "001=bkz:")
        assertTrue("Arama kelimesi (001): bkz:" in kelime, kelime)
        assertEquals("bkz:", defter(tdp).yonlendirmeKelimeleri["001"])
        assertTrue("yalnız bu yönlendirme" in kelime, kelime)

        val s = basarili("crossref", "--project", tdp.toString(), "--ignore-redirect-only")
        assertTrue("2 ayet yok sayıldı, 0 ayet atlandı." in s, s)
        val d = defter(tdp)
        assertTrue(d.yokSayildiMi("001-001", 1, 1) && d.yokSayildiMi("001-001", 1, 2))
        assertFalse(d.yokSayildiMi("001-001", 1, 3))
        assertFalse(d.yokSayildiMi("001-002", 1, 1))

        basarili("crossref", "--project", tdp.toString(), "--reset-keyword", "001")
        assertFalse("001" in defter(tdp).yonlendirmeKelimeleri)
    }

    private fun depoKur(ad: String): File {
        val depo = File(kok, ad).apply { mkdirs() }
        File(depo, "tefsir-kunye.json").writeText("""{"ad": "Deneme", "tefsirler": [{"dizin": "t1", "ad": "Bir"}]}""")
        File(depo, "t1/001").apply { mkdirs() }.resolve("001.htm").writeText("<p>x</p>")
        return depo
    }

    /** Madde 61: klasör kopyalanmadan yerinde bağlanır; aynı yol mükerrer eklenmez, kimlik korunur. */
    @Test fun yerelKlasorYerindeBaglanir() {
        val depo = depoKur("depom")
        val ekle = basarili("kaynak", "ekle", "--yerel", depo.path)
        val kimlik = Regex("Yerel kaynak eklendi: (\\S+)").find(ekle)!!.groupValues[1]
        val konum = File(Regex("konum: (.+?)( \\(yerinde bağlandı\\))?$", RegexOption.MULTILINE).find(ekle)!!.groupValues[1].trim())
        assertEquals(depo.canonicalFile, konum.canonicalFile, ekle)
        assertTrue("yerinde bağlandı" in ekle, ekle)
        // Uygulama klasörüne kopya açılmaz
        assertTrue(File(ortam.platform.yerelKaynakKlasoru.toString()).listFiles().orEmpty().none { it.name.startsWith("depo") }, "kopya açıldı")
        // Aynı klasör yeniden eklenince aynı kimlik döner, mükerrer kayıt olmaz
        val ikinci = basarili("kaynak", "ekle", "--yerel", depo.path)
        assertTrue("Yerel kaynak eklendi: $kimlik" in ikinci, ikinci)
        val liste = basarili("kaynak", "listele")
        assertEquals(1, liste.lines().count { it.trimEnd().endsWith(depo.canonicalPath) }, liste)
        // Kayıttan çıkarınca kullanıcının klasörüne dokunulmaz
        basarili("kaynak", "sil", kimlik)
        assertTrue(File(depo, "tefsir-kunye.json").isFile)
    }

    /** Madde 61: ZIP sabit adlı klasöre açılır; yeniden eklemek güncellemedir (kimlik aynı, tek kopya). */
    @Test fun yerelZipYenidenEkleninceGuncellenir() {
        val depo = depoKur("zipdepo")
        val zip = File(kok, "depo.zip")
        fun zipYaz(icerik: String) {
            File(depo, "t1/001/001.htm").writeText(icerik)
            java.util.zip.ZipOutputStream(zip.outputStream()).use { z ->
                depo.walkTopDown().filter { it.isFile }.forEach { f ->
                    z.putNextEntry(java.util.zip.ZipEntry(f.relativeTo(depo).invariantSeparatorsPath))
                    z.write(f.readBytes())
                    z.closeEntry()
                }
            }
        }
        zipYaz("<p>ilk</p>")
        val ekle = basarili("kaynak", "ekle", "--yerel", zip.path)
        val kimlik = Regex("Yerel kaynak eklendi: (\\S+)").find(ekle)!!.groupValues[1]
        val kopya = File(Regex("konum: (.+)").find(ekle)!!.groupValues[1].trim())
        assertTrue(kopya.isDirectory, ekle)
        zipYaz("<p>yeni</p>")
        val ikinci = basarili("kaynak", "ekle", "--yerel", zip.path)
        assertTrue("Yerel kaynak eklendi: $kimlik" in ikinci, ikinci)
        assertEquals("<p>yeni</p>", File(kopya, "t1/001/001.htm").readText())
        assertEquals(1, File(ortam.platform.yerelKaynakKlasoru.toString()).listFiles().orEmpty().count { it.name.startsWith("zip-") })
        val sil = basarili("kaynak", "sil", kimlik)
        assertTrue("Kopya silindi" in sil, sil)
        assertFalse(kopya.exists())
    }

    @Test fun listelerVeKilavuz() {
        assertTrue("001  Tefsir Sitesi" in basarili("sources"))
        assertTrue("114  " in basarili("surahs"))
        val tr = basarili("tafsirs", "--language", "tr", "--source", "001")
        assertTrue("001-001  Beydavi Tefsiri (Eş'ari, Şafii)" in tr, tr)
        val json = Json.parseToJsonElement(basarili("tafsirs", "--json")).jsonObject
        assertTrue("001-001" in json)
        assertTrue("# Tefsir Defteri komut satırı kılavuzu" in basarili("manual"))
        assertTrue("Yerel kaynak yok." in basarili("kaynak", "listele"))
    }
}
