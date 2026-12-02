package com.vktx71.tefsirdefteri.kaynak

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.IndirmeSebebi
import com.vktx71.tefsirdefteri.cekirdek.OnbellekAnahtari
import com.vktx71.tefsirdefteri.cekirdek.OnbellekYoneticisi
import java.io.File
import java.nio.charset.Charset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okio.Path
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem

class KatalogEsligiTest {
    @Test fun paketliKatalogMasaustuDosyalariylaAyni() {
        val kok = depoKoku()
        val paket = File(kok, "kmp/shared/src/commonMain/composeResources/files/katalog")
        for (ad in listOf("kaynaklar.json", "tefsirler.json")) {
            assertEquals(File(kok, "config/$ad").readText(), File(paket, ad).readText(), "$ad masaüstüyle aynı olmalı")
        }
    }

    @Test fun paketliKatalogKaynaktanOkunur() = runTest {
        val k = paketliKatalog()
        assertEquals(masaustuKatalogu(), k)
    }

    @Test fun kimliklerDillerVeTurlerMasaustuyleBirebir() {
        val kok = depoKoku()
        val k = masaustuKatalogu()
        val ham = Json.parseToJsonElement(File(kok, "config/kaynaklar.json").readText()).jsonObject
        val hamT = Json.parseToJsonElement(File(kok, "config/tefsirler.json").readText()).jsonObject
        assertEquals(ham.keys, k.kaynaklar.keys)
        assertEquals(hamT.keys, k.tefsirler.keys)
        for ((id, e) in ham) {
            val o = e.jsonObject
            assertEquals(o["language"]!!.jsonPrimitive.content, k.kaynak(id)!!.dil, id)
            val tur = o["source_type"]?.jsonPrimitive?.content ?: "html"
            assertEquals(tur, k.kaynak(id)!!.tur.jsonDegeri, id)
        }
        for ((id, e) in hamT) {
            val o = e.jsonObject
            val t = k.tefsir(id)!!
            assertEquals(o["source_id"]!!.jsonPrimitive.content, t.kaynak, id)
            assertEquals(o["source_tefsir_id"]!!.jsonPrimitive.content, t.kaynakTefsirKimligi, id)
            assertEquals(o["language"]!!.jsonPrimitive.content, t.dil, id)
            assertTrue(k.kaynak(t.kaynak) != null, "$id kaynağı tanımlı olmalı")
        }
        assertEquals(listOf("ar", "bn", "en", "ku", "ru", "tr", "ur"), k.diller())
    }

    @Test fun tahaviSlugMasaustuBicimi() {
        assertEquals("al-i-imran", TefsirIndirici.sureSlug("Al-i Imran"))
        assertEquals("fatiha", TefsirIndirici.sureSlug("Fatiha"))
    }
}

class YerelKaynakTest {
    private val fs = FakeFileSystem()
    private val depo = "/kitaplik/depom".toPath()

    private fun depoKur(kunye: String = """{"kaynak_adi": "Kitaplığım", "kodlama": "windows-1254", "capraz_atif": "bkz:",
        "tefsirler": [{"dizin": "safvet", "ad": "Safvetü't-Tefasir", "yazar": "Sabuni", "dil": "tr", "tam": false}]}""") {
        fs.createDirectories(depo / "safvet" / "002")
        fs.write(depo / YerelKaynaklar.KUNYE_DOSYASI) { writeUtf8(kunye) }
        fs.write(depo / "safvet" / "002" / "255.htm") { write(okio.ByteString.of(*"<p>Ayetü'l-kürsî şerhi</p>".toByteArray(Charset.forName("windows-1254")))) }
    }

    private fun kaynaklar(ag: SahteAg = SahteAg()) = TefsirKaynaklari(fs, "/onbellek".toPath(), "/ayar".toPath(), masaustuKatalogu(), ag, { listOf(byteArrayOf(8, 8, 8, 8)) })

    @Test fun eklemeListelemeOkumaVeSilme() = runTest {
        depoKur()
        val k = kaynaklar()
        val kimlik = k.yerelKaynakEkle(depo)
        assertEquals("100", kimlik)
        // Aynı klasör ikinci kez eklenmez
        assertEquals("100", k.yerelKaynakEkle(depo))
        val liste = k.yerelKaynaklariListele()
        assertEquals(listOf("100"), liste.map { it.kimlik })
        assertEquals("Kitaplığım", liste.single().ad)
        assertEquals("bkz:", liste.single().yonlendirmeKelimesi)
        val t = k.katalog.tefsir("100-001")!!
        assertEquals("safvet", t.kaynakTefsirKimligi)
        assertFalse(t.tam)

        // Dosya depodan, künyedeki kodlamayla okunur
        val okuyucu = k.icerikOkuyucu()
        assertEquals("<p>Ayetü'l-kürsî şerhi</p>", okuyucu.oku("100", "safvet", AyetRef(2, 255)))
        assertNull(okuyucu.oku("100", "safvet", AyetRef(2, 256)))

        // İndirme: var olan önbellekte sayılır, olmayan bulunamadı; depoya ve önbelleğe yazılmaz
        val ozet = k.indirmeYoneticisi.indir(k.indirmeListesi(listOf(AyetRef(2, 255), AyetRef(2, 256)), listOf("100-001")))
        assertEquals(1, ozet.onbellekte)
        assertEquals(1, ozet.bulunamayan)
        assertFalse(fs.exists(depo / "safvet" / "002" / "256.htm"))
        assertFalse(fs.exists("/onbellek/sources/100".toPath()))

        assertTrue(k.yerelKaynakSil("100"))
        assertTrue(k.yerelKaynaklariListele().isEmpty())
        assertNull(k.katalog.tefsir("100-001"))
        // Silinen kimlik yeniden verilmez; depo dosyalarına dokunulmaz
        assertEquals("101", k.yerelKaynakEkle(depo))
        assertTrue(fs.exists(depo / "safvet" / "002" / "255.htm"))
    }

    @Test fun kayitMasaustuBiciminde() {
        depoKur()
        kaynaklar().yerelKaynakEkle(depo)
        val kayit = Json.parseToJsonElement(fs.read("/ayar/yerel-kaynaklar.json".toPath()) { readUtf8() }).jsonObject
        assertEquals("/kitaplik/depom", kayit["100"]!!.jsonObject["base_path"]!!.jsonPrimitive.content)
    }

    @Test fun hataliKunyeReddedilir() {
        val k = kaynaklar()
        assertFailsWith<YerelKaynakHatasi> { k.yerelKaynakEkle("/yok".toPath()) }
        fs.createDirectories(depo)
        assertFailsWith<YerelKaynakHatasi> { k.yerelKaynakEkle(depo) }
        for (kotu in listOf(
            "[]",
            """{"tefsirler": []}""",
            """{"tefsirler": [{"dizin": "a"}]}""",
            """{"tefsirler": [{"dizin": "../disari", "ad": "x"}]}""",
            """{"tefsirler": [{"dizin": "c:x", "ad": "x"}]}""",
            """{"kodlama": "ebcdic", "tefsirler": [{"dizin": "a", "ad": "x"}]}""",
            """{"dosya_kalibi": "../{tefsir_dizin}/{sure_no}.htm", "tefsirler": [{"dizin": "a", "ad": "x"}]}""",
            """{"dosya_kalibi": "{bilinmeyen}.htm", "tefsirler": [{"dizin": "a", "ad": "x"}]}""",
        )) {
            fs.write(depo / YerelKaynaklar.KUNYE_DOSYASI) { writeUtf8(kotu) }
            assertFailsWith<YerelKaynakHatasi>(kotu) { k.yerelKaynakEkle(depo) }
        }
    }

    @Test fun erisilemeyenDepoDevreDisiListelenir() {
        depoKur()
        val k = kaynaklar()
        k.yerelKaynakEkle(depo)
        fs.deleteRecursively(depo)
        k.yenile()
        val s = k.yerelKaynaklariListele().single()
        assertFalse(s.etkin)
        assertTrue(s.ad.endsWith("erişilemiyor"))
        assertEquals(1, k.uyarilar.size)
        assertTrue(k.katalog.tefsirleriListele().none { it.kaynak == "100" })
    }

    @Test fun depoDisinaCikanYolCozulmez() {
        val d = KatalogYerelDepo {
            mapOf("100" to KaynakTanimi("100", "y", "tr", KaynakTuru.YEREL, yerelKlasor = "/depo", yerelDosyaKalibi = "../{tefsir_dizin}/{sure_no:03d}.htm"))
        }
        assertNull(d.dosya(OnbellekAnahtari("100", "a", AyetRef(1, 1))))
        val d2 = KatalogYerelDepo { mapOf("100" to KaynakTanimi("100", "y", "tr", KaynakTuru.YEREL, yerelKlasor = "/depo")) }
        assertEquals("/depo/a/001/002.htm".toPath(), d2.dosya(OnbellekAnahtari("100", "a", AyetRef(1, 2))))
    }
}

class IndirmeBaglantisiTest {
    private val fs = FakeFileSystem()

    @Test fun indirilenBulunamayanVeHataAlanAyrilir() = runTest {
        val ag = SahteAg()
        val k = TefsirKaynaklari(fs, "/onbellek".toPath(), "/ayar".toPath(), masaustuKatalogu(), ag, { listOf(byteArrayOf(8, 8, 8, 8)) })
        val t = k.katalog.tefsirler.values.first { it.kaynak == "009" }
        val tid = t.kimlik
        val sl = t.kaynakTefsirKimligi
        ag.metin("https://tafsir.app/$sl/1/1", """<div id="preloaded-text"><p>bir</p></div>""")
        ag.metin("https://tafsir.app/$sl/1/2", """<meta content="تفسير · قراءات · مصاحف">""")
        ag.durum("https://tafsir.app/$sl/1/3", 500)
        val liste = k.indirmeListesi((1..3).map { AyetRef(1, it) }, listOf(tid, "olmayan"))
        assertEquals(3, liste.size)
        val ozet = k.indirmeYoneticisi.indir(liste)
        assertEquals(1, ozet.indirilen)
        assertEquals(listOf(AyetRef(1, 2)), ozet.bulunamayanlar.map { it.oge.ayet })
        assertEquals(listOf(AyetRef(1, 3)), ozet.hataAlanlar.map { it.oge.ayet })
        assertEquals(IndirmeSebebi.SunucuHatasi(500), ozet.hataAlanlar.single().sebep)
        assertEquals(OnbellekYoneticisi.BULUNAMADI_ISARETI, k.icerikOkuyucu().oku("009", sl, AyetRef(1, 2)))

        // Hata alan yeniden denenir, artık iniyor
        ag.metin("https://tafsir.app/$sl/1/3", """<div id="preloaded-text"><p>üç</p></div>""")
        val yeni = k.indirmeYoneticisi.yenidenDene(ozet)
        assertEquals(2, yeni.indirilen)
        assertTrue(yeni.hataAlanlar.isEmpty())
        assertEquals("<p>üç</p>", k.icerikOkuyucu().oku("009", sl, AyetRef(1, 3)))
    }

    @Test fun eskiOnbellekAltafsirTemizlenirVeTahaviBolunur() = runTest {
        val k = TefsirKaynaklari(fs, "/onbellek".toPath(), "/ayar".toPath(), masaustuKatalogu(), SahteAg(), { null })
        val a = OnbellekAnahtari("005", "1", AyetRef(1, 1))
        k.onbellek.kaydet(a, """<h2 id="AyahMenu">m</h2><p>نص</p>""")
        assertEquals("<p>نص</p>", k.icerikOkuyucu().oku("005", "1", AyetRef(1, 1)))
        assertFalse("AyahMenu" in fs.read(k.onbellek.yol(a)) { readUtf8() })

        // Eski önbellekte "tefsir yok" cümlesi taşıyan dosya işaretçiye çevrilir
        val b = OnbellekAnahtari("005", "1", AyetRef(1, 2))
        k.onbellek.kaydet(b, "<p>تفسير هذه الآية غير موجود</p>")
        assertEquals(OnbellekYoneticisi.BULUNAMADI_ISARETI, k.icerikOkuyucu().oku("005", "1", AyetRef(1, 2)))
        assertTrue(k.onbellek.bulunamadiIsaretliMi(b))

        val t = OnbellekAnahtari("004", "1", AyetRef(1, 1))
        k.onbellek.kaydet(t, "<h3>1. Ayet</h3><p>bir</p><h3>2. Ayet</h3><p>iki</p>")
        val bir = k.icerikOkuyucu().oku("004", "1", AyetRef(1, 1))!!
        assertTrue("bir" in bir && "iki" !in bir)
        assertTrue("iki" in k.icerikOkuyucu().oku("004", "1", AyetRef(1, 2))!!)
    }
}
