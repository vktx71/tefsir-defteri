package com.vktx71.tefsirdefteri.kaynak

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.IndiriciYaniti
import com.vktx71.tefsirdefteri.cekirdek.IndirmeOgesi
import com.vktx71.tefsirdefteri.cekirdek.IndirmeSebebi
import com.vktx71.tefsirdefteri.cekirdek.OnbellekAnahtari
import com.vktx71.tefsirdefteri.cekirdek.OnbellekIcerigi
import com.vktx71.tefsirdefteri.cekirdek.OnbellekYoneticisi
import io.ktor.http.Url
import java.io.File
import java.nio.charset.Charset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem

/** Sahte ağ: adres -> yanıt; tanımsız adres 404. */
class SahteAg : HttpIstemcisi {
    private val yanitlar = HashMap<String, MutableList<HttpYaniti>>()
    val istekler = mutableListOf<String>()

    private fun n(a: String) = Url(a).toString()

    fun koy(adres: String, vararg y: HttpYaniti) { yanitlar[n(adres)] = y.toMutableList() }
    fun metin(adres: String, govde: String, kodlama: String = "UTF-8") =
        koy(adres, HttpYaniti(200, govde.toByteArray(Charset.forName(kodlama))))
    fun durum(adres: String, kod: Int) = koy(adres, HttpYaniti(kod, ByteArray(0)))

    override suspend fun getir(adres: String, enCokBayt: Long, sslDogrula: Boolean): HttpYaniti {
        istekler += adres
        val l = yanitlar[n(adres)] ?: return HttpYaniti(404, ByteArray(0))
        return if (l.size > 1) l.removeAt(0) else l.first()
    }
}

internal fun depoKoku(): File {
    var d: File? = File(System.getProperty("user.dir")).absoluteFile
    while (d != null && !File(d, "config/kaynaklar.json").isFile) d = d.parentFile
    return checkNotNull(d) { "config/kaynaklar.json bulunamadı" }
}

internal fun masaustuKatalogu(): KaynakKatalogu = KaynakKatalogu.coz(
    File(depoKoku(), "config/kaynaklar.json").readText(),
    File(depoKoku(), "config/tefsirler.json").readText(),
)

class TefsirIndiriciTest {
    private val fs = FakeFileSystem()
    private val ag = SahteAg()
    private val kaynaklar = TefsirKaynaklari(
        fs, "/onbellek".toPath(), "/ayar".toPath(), masaustuKatalogu(), ag,
        dnsCozucu = { listOf(byteArrayOf(93, -72, -40, 34)) },
    )
    private val onbellek: OnbellekYoneticisi get() = kaynaklar.onbellek

    private suspend fun indir(kaynak: String, tefsir: String, sure: Int, ayet: Int) =
        kaynaklar.indirici.indir(IndirmeOgesi(kaynak, tefsir, AyetRef(sure, ayet)))

    private fun metin(y: IndiriciYaniti): String = assertIs<IndiriciYaniti.Metin>(y).html

    @Test fun tefsirSitesiIframeVeTurkceKodlama() = runTest {
        ag.metin("http://www.tefsirsitesi.com/Veri/Tefsir/T001/Turkce/002/255.htm",
            """<html><body><iframe name="Ust" src="x.htm"></iframe><iframe name="SolTefsir" src="/Veri/ic/255.htm"></iframe></body></html>""")
        ag.metin("http://www.tefsirsitesi.com/Veri/ic/255.htm", "<p>Ayetü'l-kürsî şerhi; değerli</p>", "windows-1254")
        assertEquals("<p>Ayetü'l-kürsî şerhi; değerli</p>", metin(indir("001", "001", 2, 255)))
    }

    @Test fun cercevesizTefsirSitesiSayfasiDogrudanOkunur() = runTest {
        // Site bazı tefsirlerde metni iframe olmadan doğrudan sayfaya basar
        ag.metin("http://www.tefsirsitesi.com/Veri/Tefsir/T002/Turkce/112/001.htm",
            "<html><head><title>001 / 112 - İhlâs Sûresi - (Celâleyn Tefsîri - Türkçe)</title></head>" +
                "<body><p>İhlâs suresi şerhi; değerli</p></body></html>", "windows-1254")
        val m = metin(indir("001", "002", 112, 1))
        assertTrue("İhlâs suresi şerhi; değerli" in m, m)
        // Başlığı başka ayeti gösteren çerçevesiz sayfa kayık sayılır, saklanmaz
        ag.metin("http://www.tefsirsitesi.com/Veri/Tefsir/T002/Turkce/112/002.htm",
            "<html><head><title>001 / 112 - İhlâs Sûresi</title></head><body><p>x</p></body></html>", "windows-1254")
        assertIs<IndiriciYaniti.Hata>(indir("001", "002", 112, 2))
    }

    private fun kayitliSayfa(ad: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/kayitli-sayfalar/$ad")) { ad }.use { it.readBytes() }

    @Test fun ilgisizKucukCerceveliGercekTefsirSitesiSayfasiIner() = runTest {
        // Kayıtlı gerçek sayfa (Celâleyn, Bakara 255): tefsir metni sayfanın
        // kendisinde, yanında 1x1 "Bislam" çerçevesi var. SolTefsir aranmaz.
        val adres = "http://www.tefsirsitesi.com/Veri/Tefsir/T002/Turkce/002/255.htm"
        ag.koy(adres, HttpYaniti(200, kayitliSayfa("tefsirsitesi-T002-002-255.htm")))
        val m = metin(indir("001", "002", 2, 255))
        assertTrue("Bislam" in m && "255 / 002" in m, m.take(200))
        assertEquals(listOf(adres), ag.istekler, "ilgisiz çerçeve indirilmemeli")
        // Aynı sayfa başka ayet için gelirse başlık denetimi saklamaz
        ag.koy("http://www.tefsirsitesi.com/Veri/Tefsir/T002/Turkce/002/256.htm", HttpYaniti(200, kayitliSayfa("tefsirsitesi-T002-002-255.htm")))
        assertIs<IndiriciYaniti.Hata>(indir("001", "002", 2, 256))
    }

    @Test fun islamilimleriCercevesiTefsirSitesindenAlinir() = runTest {
        // Kayıtlı gerçek sayfa: islamilimleri.com'un SolTefsir çerçevesi artık
        // tefsirsitesi.com'u gösteriyor; katalogdaki ek alan adı izni ile iner.
        ag.koy("http://islamilimleri.com/Tefsir/Tefsir/002/T002/Turkce/255.htm",
            HttpYaniti(200, kayitliSayfa("islamilimleri-T002-002-255.htm")))
        ag.koy("http://www.tefsirsitesi.com/Veri/Tefsir/T002/Turkce/002/255.htm",
            HttpYaniti(200, kayitliSayfa("tefsirsitesi-T002-002-255.htm")))
        val m = metin(indir("002", "002", 2, 255))
        assertTrue("255 / 002" in m, m.take(200))
        // Ek izin yalnız katalogda adı geçen alan adı için: başka siteye çerçeve iner değil
        ag.metin("http://islamilimleri.com/Tefsir/Tefsir/002/T002/Turkce/254.htm",
            """<html><body><iframe name="SolTefsir" src="http://kotu.example.com/x.htm"></iframe></body></html>""")
        ag.metin("http://kotu.example.com/x.htm", "<p>yabancı</p>")
        assertIs<IndiriciYaniti.Hata>(indir("002", "002", 2, 254))
        assertFalse(ag.istekler.any { "kotu.example.com" in it })
    }

    @Test fun katalogEkCerceveAlanAdiniOkur() {
        assertEquals(listOf("www.tefsirsitesi.com"), masaustuKatalogu().kaynak("002")!!.iframeEkAdlari)
        assertEquals(emptyList(), masaustuKatalogu().kaynak("001")!!.iframeEkAdlari)
    }

    @Test fun yanlisAdliCerceveSaklanmaz() = runTest {
        // Çerçeve var ama aranan ad değil: sarmalayıcı sayfa tefsir sayılmaz
        ag.metin("http://www.tefsirsitesi.com/Veri/Tefsir/T001/Turkce/001/002.htm",
            """<html><body><iframe name="Ust" src="/ust.htm"></iframe></body></html>""")
        assertIs<IndiriciYaniti.Hata>(indir("001", "001", 1, 2))
    }

    @Test fun iframeIndirilemezseHataVeYenidenDeneme() = runTest {
        ag.metin("http://www.tefsirsitesi.com/Veri/Tefsir/T001/Turkce/001/001.htm", """<iframe name="SolTefsir" src="/ic.htm"></iframe>""")
        ag.durum("http://www.tefsirsitesi.com/ic.htm", 500)
        assertIs<IndiriciYaniti.Hata>(indir("001", "001", 1, 1))
    }

    @Test fun yokVeSunucuHatasiAyrilir() = runTest {
        assertEquals(IndiriciYaniti.Yok, indir("002", "003", 1, 2))
        ag.durum("http://islamilimleri.com/Tefsir/Tefsir/001/T003/Turkce/003.htm", 503)
        val h = assertIs<IndiriciYaniti.Hata>(indir("002", "003", 1, 3))
        assertEquals(IndirmeSebebi.SunucuHatasi(503), h.sebep)
        // Üç deneme yapılır
        assertEquals(3, ag.istekler.count { it.endsWith("/T003/Turkce/003.htm") })
    }

    @Test fun altafsirSeciciTemizlikVeKodlama() = runTest {
        val sayfa = """<div id="SearchResults"><h2 id="AyahMenu">menü</h2><table class="TextArabic"><tr><td><a href="?a=1">sonraki</a></td></tr></table>
            <h2 id="AyahText">الآية</h2><center>1/2</center><label>x</label><div class="TextResultArabic">قال المفسر</div></div>"""
        ag.metin("https://www.altafsir.com/Tafasir.asp?tSoraNo=1&tAyahNo=1&tTafsirNo=1&tMadhNo=0&tDisplay=yes&LanguageID=1", sayfa, "windows-1256")
        val m = metin(indir("005", "1", 1, 1))
        assertTrue("قال المفسر" in m)
        assertFalse("menü" in m || "الآية" in m || "sonraki" in m || "1/2" in m)
    }

    @Test fun altafsirTefsirYokCumlesiBulunamadiSayilir() = runTest {
        ag.metin("https://www.altafsir.com/Tafasir.asp?tSoraNo=1&tAyahNo=2&tTafsirNo=1&tMadhNo=0&tDisplay=yes&LanguageID=1",
            """<div id="SearchResults">تفسير هذه الآية غير موجود</div>""", "windows-1256")
        assertEquals(IndiriciYaniti.Yok, indir("005", "1", 1, 2))
    }

    @Test fun ingilizceAltafsirKabiYoksaBulunamadi() = runTest {
        ag.metin("https://www.altafsir.com/Tafasir.asp?tSoraNo=1&tAyahNo=2&tTafsirNo=74&tMadhNo=0&tDisplay=yes&LanguageID=2", "<html><body>boş</body></html>")
        assertEquals(IndiriciYaniti.Yok, indir("010", "74", 1, 2))
    }

    @Test fun tafsirAppBosSayfaIsaretleBulunamadi() = runTest {
        ag.metin("https://tafsir.app/ibn-kathir/2/5", """<meta name="description" content="تفسير · قراءات · مصاحف"><div id="preloaded-text"></div>""")
        assertEquals(IndiriciYaniti.Yok, indir("009", "ibn-kathir", 2, 5))
        ag.metin("https://tafsir.app/ibn-kathir/2/6", """<div id="preloaded-text"><p>نص</p></div>""")
        assertEquals("<p>نص</p>", metin(indir("009", "ibn-kathir", 2, 6)))
    }

    @Test fun quranComMetinBosMetinVeHiza() = runTest {
        ag.metin("https://api.qurancdn.com/api/qdc/tafsirs/169/by_ayah/2:255", """{"tafsir": {"text": "<p>tefsir</p>", "verses": {"2:255": {}}}}""")
        assertEquals("<p>tefsir</p>", metin(indir("006", "169", 2, 255)))
        ag.metin("https://api.qurancdn.com/api/qdc/tafsirs/169/by_ayah/2:256", """{"tafsir": {"text": "", "verses": {"2:256": {}}}}""")
        assertEquals(IndiriciYaniti.Yok, indir("006", "169", 2, 256))
        // İstenen ayet anahtarlarda yok: metin doğrulanamaz
        ag.metin("https://api.qurancdn.com/api/qdc/tafsirs/169/by_ayah/2:257", """{"tafsir": {"text": "x", "verses": {"2:250": {}}}}""")
        assertIs<IndiriciYaniti.Hata>(indir("006", "169", 2, 257))
    }

    @Test fun quranComKayikGrupSonrakiYanittanCozulur() = runTest {
        // 112:1 istenince Tebbet'in grubu geliyor; doğru metin 112:4 yanıtında
        ag.metin("https://api.qurancdn.com/api/qdc/tafsirs/169/by_ayah/112:1",
            """{"tafsir": {"text": "tebbet", "verses": {"111:5": {}, "112:1": {}, "112:2": {}, "112:3": {}}}}""")
        ag.metin("https://api.qurancdn.com/api/qdc/tafsirs/169/by_ayah/112:4",
            """{"tafsir": {"text": "ihlas", "verses": {"112:4": {}, "113:1": {}}}}""")
        assertEquals("ihlas", metin(indir("006", "169", 112, 1)))
    }

    @Test fun diyanetHaritasiVeAyetSayfasi() = runTest {
        ag.metin("https://kuran.diyanet.gov.tr/tefsir/sure/1",
            """<a href="/tefsir/fatiha-suresi/1/1-ayet-tefsiri">1</a><a href="/tefsir/fatiha-suresi/2/2-4-ayet-tefsiri">2</a>""")
        ag.metin("https://kuran.diyanet.gov.tr/tefsir/fatiha-suresi/2/3-ayet-tefsiri", """<div class="tefsir-text"><p>Rahmân</p></div>""")
        assertEquals("<p>Rahmân</p>", metin(indir("003", "1", 1, 3)))
        assertEquals(IndiriciYaniti.Yok, indir("003", "1", 1, 7))
        // Harita önbelleğe yazıldı; ikinci istekte sure sayfası yeniden istenmez
        assertTrue(fs.exists("/onbellek/sources/003/_ayah_maps/001.json".toPath()))
        indir("003", "1", 1, 3)
        assertEquals(1, ag.istekler.count { it.endsWith("/tefsir/sure/1") })
    }

    @Test fun diyanetHaritaHatasiSureBoyuncaHatirlanir() = runTest {
        ag.durum("https://kuran.diyanet.gov.tr/tefsir/sure/2", 503)
        assertIs<IndiriciYaniti.Hata>(indir("003", "1", 2, 1))
        assertIs<IndiriciYaniti.Hata>(indir("003", "1", 2, 2))
        assertEquals(1, ag.istekler.count { it.endsWith("/tefsir/sure/2") })
    }

    @Test fun tahaviSayfalamaVeAyetBolme() = runTest {
        ag.metin("https://www.tahavi.com/fatiha-suresi/", """<div class="entry-content"><h3>1. Ayet</h3><p>bir</p><h3>2. Ayet</h3><p>iki</p></div>""")
        ag.metin("https://www.tahavi.com/fatiha-suresi/2/", """<div class="entry-content"><h3>3. Ayet</h3><p>üç</p></div>""")
        val m = metin(indir("004", "1", 1, 2))
        assertTrue("iki" in m && "bir" !in m && "üç" !in m)
        // Diğer ayetler de önbelleğe yazıldı
        val uc = onbellek.oku(OnbellekAnahtari("004", "1", AyetRef(1, 3)))
        assertTrue("üç" in assertIs<OnbellekIcerigi.Metin>(uc).html)
        assertEquals(OnbellekIcerigi.Yok, onbellek.oku(OnbellekAnahtari("004", "1", AyetRef(1, 2))))
    }

    @Test fun tahaviYonlendirmeBulunamadiVeIstisnaAdres() = runTest {
        ag.koy("https://www.tahavi.com/bakara-suresi/", HttpYaniti(301, ByteArray(0), konum = "https://www.tahavi.com/"))
        ag.metin("https://www.tahavi.com/", "<div class='entry-content'>ana sayfa</div>")
        assertEquals(IndiriciYaniti.Yok, indir("004", "1", 2, 1))
        ag.metin("https://www.tahavi.com/nisa_suresi/", "<div class='entry-content'><p>nisa</p></div>")
        assertEquals("<p>nisa</p>", metin(indir("004", "1", 4, 1)))
    }

    @Test fun tahaviAraSayfaHatasiKismiIcerigiBasariSaymaz() = runTest {
        ag.metin("https://www.tahavi.com/fatiha-suresi/", "<div class='entry-content'><p>a</p></div>")
        ag.durum("https://www.tahavi.com/fatiha-suresi/2/", 500)
        assertIs<IndiriciYaniti.Hata>(indir("004", "1", 1, 1))
    }

    @Test fun tefsirKutuphanesiBolumluJson() = runTest {
        ag.metin("https://tefsir.tevessum.com/data/besairul-kuran/002.json",
            """{"sections": [{"ayah_start": 1, "ayah_end": 3, "content": "<p>giriş</p><p>uzun tefsir</p>"}, {"ayah_start": 4, "content": "kısa meal"}, {"ayah_start": 5, "ayah_end": 6, "part": 2}]}""")
        ag.metin("https://tefsir.tevessum.com/data/besairul-kuran/002.p2.json", """{"5-6": "<p>parça metni</p>"}""")
        assertEquals(IndiriciYaniti.Yok, indir("008", "14", 2, 1))
        assertEquals("<p>giriş</p><p>uzun tefsir</p>", metin(indir("008", "14", 2, 3)))
        assertEquals(IndiriciYaniti.Yok, indir("008", "14", 2, 4))
        assertEquals("<p>parça metni</p>", metin(indir("008", "14", 2, 6)))
        assertEquals(IndiriciYaniti.Yok, indir("008", "14", 2, 9))
        // Sure dosyası bir kez indirilir
        assertEquals(1, ag.istekler.count { it.endsWith("/besairul-kuran/002.json") })
    }

    @Test fun alimOrgSeciciTutmazsaYenidenDenenirSonraHata() = runTest {
        ag.metin("https://www.alim.org/quran/tafsir/ibn-kathir/surah/1/1/", "<html><body>menü</body></html>")
        val h = assertIs<IndiriciYaniti.Hata>(indir("007", "ibn-kathir", 1, 1))
        assertEquals(IndirmeSebebi.IcerikAyiklanamadi, h.sebep)
    }

    @Test fun guvenlikEngeliYenidenDenenmez() = runTest {
        ag.koy("http://islamilimleri.com/Tefsir/Tefsir/001/T001/Turkce/001.htm", HttpYaniti(302, ByteArray(0), konum = "http://127.0.0.1/"))
        assertIs<IndiriciYaniti.Hata>(indir("002", "001", 1, 1))
    }

    @Test fun kodlamaTespitiMasaustuSirasiyla() {
        assertEquals("windows-1254", Kodlama.tani("çalışma".toByteArray(Charset.forName("windows-1254"))))
    }
}
