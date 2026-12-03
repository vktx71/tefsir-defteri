package com.vktx71.tefsirdefteri.kaynak

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.IndiriciYaniti
import com.vktx71.tefsirdefteri.cekirdek.IndirmeOgesi
import com.vktx71.tefsirdefteri.cekirdek.IndirmeSebebi
import com.vktx71.tefsirdefteri.cekirdek.OnbellekYoneticisi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem

/**
 * Kaynaktan gelen içeriğin doğrulanması: ayet aralıkları sure sınırıyla
 * (O06), nihai adres ve zorunlu kaplar (M07), toplam bayt sınırı (M08).
 */
class KaynakDogrulamaTest {
    private val fs = FakeFileSystem()
    private val ag = SahteAg()
    private val genelIp: suspend (String) -> List<ByteArray>? = { listOf(byteArrayOf(93, -72, -40, 34)) }
    private val katalog = masaustuKatalogu()
    private val onbellek = OnbellekYoneticisi(fs, "/onbellek".toPath())

    private fun indirici(toplamSinir: Long = TefsirIndirici.KAYNAK_TOPLAM_BAYT_SINIRI, bolumSiniri: Long = TefsirIndirici.BOLUM_ONBELLEK_BAYT_SINIRI) =
        TefsirIndirici({ katalog }, onbellek, fs, GuvenliIstemci(ag, genelIp), kaynakToplamBaytSiniri = toplamSinir, bolumOnbellekBaytSiniri = bolumSiniri)

    private val varsayilan = indirici()

    private suspend fun indir(kaynak: String, tefsir: String, sure: Int, ayet: Int, i: TefsirIndirici = varsayilan) =
        i.indir(IndirmeOgesi(kaynak, tefsir, AyetRef(sure, ayet)))

    // --- O06: ayet aralıkları ---

    @Test fun diyanetDevAraligiGenisletmezAyristirmaHatasiVerir() = runTest {
        // Fatiha 7 ayettir; 1-2000000000 aralığı genişletilse bellek tükenirdi
        ag.metin("https://kuran.diyanet.gov.tr/tefsir/sure/1",
            """<a href="/tefsir/fatiha-suresi/1/1-2000000000-ayet-tefsiri">x</a><a href="/tefsir/fatiha-suresi/2/2-ayet-tefsiri">2</a>""")
        ag.metin("https://kuran.diyanet.gov.tr/tefsir/fatiha-suresi/2/2-ayet-tefsiri", """<div class="tefsir-text"><p>iki</p></div>""")
        assertEquals("<p>iki</p>", assertIs<IndiriciYaniti.Metin>(indir("003", "1", 1, 2)).html)
        // Geçersiz işaret varken ayetin yokluğu "bulunamadı" değil, yeniden denenecek hata
        val h = assertIs<IndiriciYaniti.Hata>(indir("003", "1", 1, 1))
        assertEquals(IndirmeSebebi.IcerikAyiklanamadi, h.sebep)
        // Geçersiz harita diske yazılmaz
        assertFalse(fs.exists("/onbellek/sources/003/_ayah_maps/001.json".toPath()))
    }

    @Test fun diyanetTasanSayiCokertmez() = runTest {
        ag.metin("https://kuran.diyanet.gov.tr/tefsir/sure/1",
            """<a href="/tefsir/fatiha-suresi/1/99999999999999999999-ayet-tefsiri">x</a>""")
        val h = assertIs<IndiriciYaniti.Hata>(indir("003", "1", 1, 1))
        assertEquals(IndirmeSebebi.IcerikAyiklanamadi, h.sebep)
    }

    @Test fun diyanetSeciciTutmazsaSayfaTefsirSayilmaz() = runTest {
        ag.metin("https://kuran.diyanet.gov.tr/tefsir/sure/1", """<a href="/tefsir/fatiha-suresi/1/1-ayet-tefsiri">1</a>""")
        ag.metin("https://kuran.diyanet.gov.tr/tefsir/fatiha-suresi/1/1-ayet-tefsiri", "<html><body>Bakım çalışması</body></html>")
        val h = assertIs<IndiriciYaniti.Hata>(indir("003", "1", 1, 1))
        assertEquals(IndirmeSebebi.IcerikAyiklanamadi, h.sebep)
    }

    @Test fun bolumluJsonSinirDisiBolumuAtlar() = runTest {
        // Fatiha'da 7 ayet var; 1-999999 bölümü geçersiz
        ag.metin("https://tefsir.tevessum.com/data/besairul-kuran/001.json",
            """{"sections": [{"ayah_start": 1, "ayah_end": 999999, "content": "<p>bozuk</p><p>x</p>"}, {"ayah_start": 7, "content": "<p>yedi</p><p>tefsir</p>"}]}""")
        assertEquals("<p>yedi</p><p>tefsir</p>", assertIs<IndiriciYaniti.Metin>(indir("008", "14", 1, 7)).html)
        assertEquals(IndirmeSebebi.IcerikAyiklanamadi, assertIs<IndiriciYaniti.Hata>(indir("008", "14", 1, 3)).sebep)
    }

    @Test fun tahaviSinirDisiBaslikBolmeyiBozmaz() = runTest {
        ag.metin("https://www.tahavi.com/fatiha-suresi/",
            """<div class="entry-content"><h3>1. Ayet</h3><p>bir</p><h3>2-2000000000. Ayet</h3><p>bozuk</p><h3>3. Ayet</h3><p>üç</p></div>""")
        ag.durum("https://www.tahavi.com/fatiha-suresi/2/", 404)
        // Geçersiz başlık bölme noktası sayılmaz; 2. ayet bulunamadığı için hata, 3. ayet doğru bölünür
        assertEquals(IndirmeSebebi.IcerikAyiklanamadi, assertIs<IndiriciYaniti.Hata>(indir("004", "1", 1, 2)).sebep)
        val uc = assertIs<IndiriciYaniti.Metin>(indir("004", "1", 1, 3)).html
        assertTrue("üç" in uc && "bir" !in uc)
    }

    // --- M07: nihai adres, zorunlu kaplar, ayet listesi ---

    @Test fun iframeGoreliAdresiNihaiSayfaAdresineGoreCozulur() = runTest {
        ag.koy("http://www.tefsirsitesi.com/Veri/Tefsir/T001/Turkce/002/255.htm",
            HttpYaniti(302, ByteArray(0), konum = "/Yeni/Yer/255.htm"))
        ag.metin("http://www.tefsirsitesi.com/Yeni/Yer/255.htm", """<iframe name="SolTefsir" src="ic/255.htm"></iframe>""")
        ag.metin("http://www.tefsirsitesi.com/Yeni/Yer/ic/255.htm", "<p>doğru çerçeve</p>")
        ag.metin("http://www.tefsirsitesi.com/ic/255.htm", "<p>yanlış çerçeve</p>")
        assertEquals("<p>doğru çerçeve</p>", assertIs<IndiriciYaniti.Metin>(indir("001", "001", 2, 255)).html)
    }

    @Test fun beklenenCerceveYoksaSarmalayiciSaklanmaz() = runTest {
        ag.metin("http://www.tefsirsitesi.com/Veri/Tefsir/T001/Turkce/001/002.htm", "<html><body>Sunucu bakımda</body></html>")
        val h = assertIs<IndiriciYaniti.Hata>(indir("001", "001", 1, 2))
        assertEquals(IndirmeSebebi.IcerikAyiklanamadi, h.sebep)
    }

    @Test fun quranComAyetListesiZorunlu() = runTest {
        // Ayet listesi yok: metin hangi ayete ait doğrulanamaz
        ag.metin("https://api.qurancdn.com/api/qdc/tafsirs/169/by_ayah/2:255", """{"tafsir": {"text": "<p>x</p>"}}""")
        assertEquals(IndirmeSebebi.IcerikAyiklanamadi, assertIs<IndiriciYaniti.Hata>(indir("006", "169", 2, 255)).sebep)
        // Geçersiz anahtar (Kur'an'da olmayan ayet)
        ag.metin("https://api.qurancdn.com/api/qdc/tafsirs/169/by_ayah/2:254", """{"tafsir": {"text": "<p>x</p>", "verses": {"2:254": {}, "2:999": {}}}}""")
        assertEquals(IndirmeSebebi.IcerikAyiklanamadi, assertIs<IndiriciYaniti.Hata>(indir("006", "169", 2, 254)).sebep)
        // Boş metin listesiz de "tefsir yok" sayılır
        ag.metin("https://api.qurancdn.com/api/qdc/tafsirs/169/by_ayah/2:253", """{"tafsir": {"text": ""}}""")
        assertEquals(IndiriciYaniti.Yok, indir("006", "169", 2, 253))
    }

    // --- M08: toplam bayt sınırı ve ağırlıklı önbellek ---

    @Test fun sayfaliKaynakToplamBaytSiniriniAsamaz() = runTest {
        val i = indirici(toplamSinir = 200)
        val sayfa = "<div class='entry-content'><p>" + "a".repeat(120) + "</p></div>"
        ag.metin("https://www.tahavi.com/fatiha-suresi/", sayfa)
        ag.metin("https://www.tahavi.com/fatiha-suresi/2/", sayfa)
        ag.metin("https://www.tahavi.com/fatiha-suresi/3/", sayfa)
        val h = assertIs<IndiriciYaniti.Hata>(indir("004", "1", 1, 1, i))
        assertTrue("toplam boyut" in (h.sebep as IndirmeSebebi.Diger).ayrinti)
        // Sınır aşılınca sonraki sayfa istenmez
        assertFalse(ag.istekler.any { it.endsWith("/fatiha-suresi/3/") })
    }

    @Test fun bolumOnbellegiAgirligaGoreEskiyiAtar() = runTest {
        val bir = """{"sections": [{"ayah_start": 1, "ayah_end": 7, "content": "<p>fatiha</p><p>tefsiri</p>"}]}"""
        val iki = """{"sections": [{"ayah_start": 1, "ayah_end": 5, "content": "<p>bakara</p><p>tefsiri</p>"}]}"""
        val i = indirici(bolumSiniri = (bir.length + 10).toLong())
        ag.metin("https://tefsir.tevessum.com/data/besairul-kuran/001.json", bir)
        ag.metin("https://tefsir.tevessum.com/data/besairul-kuran/002.json", iki)
        indir("008", "14", 1, 7, i)
        indir("008", "14", 1, 7, i)
        assertEquals(1, ag.istekler.count { it.endsWith("/001.json") })
        // İkinci dosya sığmadığı için birincisi atıldı
        indir("008", "14", 2, 5, i)
        indir("008", "14", 1, 7, i)
        assertEquals(2, ag.istekler.count { it.endsWith("/001.json") })
    }
}
