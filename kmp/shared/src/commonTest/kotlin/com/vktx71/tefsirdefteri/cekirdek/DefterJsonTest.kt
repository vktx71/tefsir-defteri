package com.vktx71.tefsirdefteri.cekirdek

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DefterJsonTest {

    private val ornek = Defter(
        ad = "Ayetü'l-Kürsî",
        aciklama = "Birinci satır\nİkinci satır",
        olusturulma = "2026-12-02T04:00:00+00:00",
        guncellenme = "2026-12-02T04:00:00+00:00",
        gruplama = Gruplama.AYETE_GORE,
        kapak = KapakAyari(KapakTuru.OZEL, "kapak-ozel.png"),
        ayetler = listOf(AyetRef(1, 1), AyetRef(2, 255)),
        tefsirler = listOf("a", "b"),
        tefsirSirasi = listOf("b", "a"),
        yokSayilanlar = mapOf("a" to mapOf(1 to SureYokSayma.TumSure, 2 to SureYokSayma.Ayetler(setOf(3, 1)))),
        yokSayilanYonlendirmeler = listOf("2:255>3:2"),
        yonlendirmeKelimeleri = mapOf("001" to "bkz", "002" to ""),
        arayuzDurumu = ArayuzDurumu(
            listOf(Panel("panel-1", PanelYonu.DIKEY, listOf(OkumaSekmesi(AyetRef(2, 255), "a", true)))),
            listOf("sure-2"),
        ),
        disaAktarma = DisaAktarmaAyarlari(pdf = PdfAyarlari(kapak = false, yaziBoyutu = 14), sonBicim = DisaAktarmaBicimi.PDF),
    )

    @Test fun gidisDonusAyniDefteriVerir() {
        val metin = DefterJson.yaz(ornek)
        val geri = DefterJson.coz(metin)
        assertFalse(geri.saltOkunur)
        assertEquals(ornek.copy(yokSayilanlar = mapOf("a" to mapOf(1 to SureYokSayma.TumSure, 2 to SureYokSayma.Ayetler(setOf(1, 3))))), geri.defter)
        // İkinci tur bayt bayt aynı
        assertEquals(metin, DefterJson.yaz(geri.defter))
    }

    @Test fun anahtarSirasiVeGirintiMasaustuyleAyni() {
        val metin = DefterJson.yaz(Defter())
        val kok = Json.parseToJsonElement(metin).jsonObject
        assertEquals(
            listOf("version", "name", "description", "created_at", "updated_at", "grouping_mode", "cover_settings",
                "ayahs", "tafsirs", "tafsir_order", "ignores", "crossref_ignored", "crossref_keywords", "ui_state", "export_settings"),
            kok.keys.toList(),
        )
        // Hiç dışa aktarılmamış defter last_format yazmaz (Python yoksa "epub" sayar); son biçim varsa sonda yazılır
        assertEquals(listOf("pdf", "epub", "html"), (kok["export_settings"] as JsonObject).keys.toList())
        val bicimli = Json.parseToJsonElement(DefterJson.yaz(Defter().copy(disaAktarma = DisaAktarmaAyarlari(sonBicim = DisaAktarmaBicimi.HTML)))).jsonObject
        assertEquals(listOf("pdf", "epub", "html", "last_format"), (bicimli["export_settings"] as JsonObject).keys.toList())
        assertTrue(metin.startsWith("{\n  \"version\": \"1.0\",\n  \"name\": \"\","), metin.take(60))
        assertTrue("\"custom_path\": null" in metin)
        assertTrue("\"ignores\": {}" in metin)
    }

    @Test fun yokSaymaYazimi() {
        val metin = DefterJson.yaz(ornek)
        val ignores = Json.parseToJsonElement(metin).jsonObject["ignores"]!!.jsonObject["a"]!!.jsonObject
        assertEquals("\"*\"", ignores["1"].toString())
        assertEquals("[1,3]", ignores["2"].toString())
    }

    @Test fun guvenilmezVeriTemizlenir() {
        val ham = """
        {
          "version": "1.0",
          "name": "Ad\tsekmeli\u0007",
          "description": "a\r\nb\rc\td",
          "grouping_mode": "bilinmeyen",
          "cover_settings": {"type": "garip", "custom_path": ""},
          "ayahs": [
            {"surah": 2, "ayah": 255}, {"surah": 2, "ayah": 255},
            {"surah": 1, "ayah": 8}, {"surah": true, "ayah": 1}, {"surah": "2", "ayah": 1},
            {"surah": 2.0, "ayah": 1}, "bozuk", {"surah": 115, "ayah": 1}
          ],
          "tafsirs": ["x", "y", "x", "", 5, "  z  "],
          "tafsir_order": ["y", "bilinmiyor", "y"],
          "ignores": {
            "x": {"1": ["2", 3, "abc", 0, 99, true], "2": "*", "200": "*", "a": "*", "3": []},
            "y": "bozuk",
            "": {"1": "*"}
          },
          "crossref_ignored": ["k1", "k1", "", 3],
          "crossref_keywords": {"001": " bkz ", "002": 5},
          "ui_state": {
            "panels": [
              {"id": "", "orientation": "çapraz", "tabs": [
                {"surah": 2, "ayah": 255, "tafsir_id": "x", "active": 1},
                {"surah": 2, "ayah": 999, "tafsir_id": "x"},
                {"surah": 2, "ayah": 1, "tafsir_id": ""}
              ]},
              "bozuk"
            ],
            "expanded_nodes": ["a", "a", "b"]
          },
          "export_settings": {
            "pdf": {"include_cover": "evet", "include_toc": false, "font_size": 200},
            "epub": {"include_cover": false},
            "html": {"embed_font": 1},
            "last_format": "docx"
          },
          "bilinmeyen_alan": {"x": 1}
        }
        """.trimIndent()
        val d = DefterJson.coz(ham).defter
        assertEquals("Ad sekmeli", d.ad)
        assertEquals("a\nb\nc d", d.aciklama)
        assertEquals(Gruplama.TEFSIRE_GORE, d.gruplama)
        assertEquals(KapakAyari(KapakTuru.OTOMATIK, null), d.kapak)
        assertEquals(listOf(AyetRef(2, 255)), d.ayetler)
        assertEquals(listOf("x", "y", "z"), d.tefsirler)
        assertEquals(listOf("y", "x", "z"), d.tefsirSirasi)
        assertEquals(setOf("x"), d.yokSayilanlar.keys)
        val x = d.yokSayilanlar.getValue("x")
        assertEquals(SureYokSayma.Ayetler(setOf(2, 3)), x[1])
        assertEquals(SureYokSayma.TumSure, x[2])
        assertEquals(setOf(1, 2), x.keys)
        assertEquals(listOf("k1"), d.yokSayilanYonlendirmeler)
        assertEquals(mapOf("001" to "bkz"), d.yonlendirmeKelimeleri)
        val panel = d.arayuzDurumu.paneller.single()
        assertEquals("panel-1", panel.kimlik)
        assertEquals(PanelYonu.YATAY, panel.yon)
        assertEquals(listOf(OkumaSekmesi(AyetRef(2, 255), "x", true)), panel.sekmeler)
        assertEquals(listOf("a", "b"), d.arayuzDurumu.acikDugumler)
        assertEquals(PdfAyarlari(kapak = true, icindekiler = false, yaziBoyutu = 12), d.disaAktarma.pdf)
        assertEquals(EpubAyarlari(false), d.disaAktarma.epub)
        assertEquals(HtmlAyarlari(true, true), d.disaAktarma.html)
        assertEquals(null, d.disaAktarma.sonBicim)
        assertFalse("bilinmeyen_alan" in DefterJson.yaz(d))
    }

    @Test fun uzunMetinlerKirpilir() {
        val uzun = "ş".repeat(600)
        val d = DefterJson.coz("""{"name": "$uzun", "description": "${"a".repeat(3000)}"}""").defter
        assertEquals(DefterJson.EN_UZUN_METIN, d.ad.length)
        assertEquals(DefterJson.EN_UZUN_ACIKLAMA, d.aciklama.length)
        // Vekil çifti ortadan bölünmez
        val emoji = "📖".repeat(600)
        val e = DefterJson.coz("""{"name": "$emoji"}""").defter
        assertEquals(DefterJson.EN_UZUN_METIN * 2, e.ad.length)
    }

    @Test fun eksikAlanlarVarsayilanaDoner() {
        val d = DefterJson.coz("{}").defter
        assertEquals(Defter(), d)
        assertEquals("1.0", d.surum)
    }

    @Test fun yeniSemaSaltOkunur() {
        assertTrue(DefterJson.coz("""{"version": "1.1"}""").saltOkunur)
        assertTrue(DefterJson.coz("""{"version": "2"}""").saltOkunur)
        assertTrue(DefterJson.coz("""{"version": "1.0.1"}""").saltOkunur)
        assertFalse(DefterJson.coz("""{"version": "1.0"}""").saltOkunur)
        assertFalse(DefterJson.coz("""{"version": "0.9"}""").saltOkunur)
        assertFalse(DefterJson.coz("""{"version": "bozuk"}""").saltOkunur)
        assertFalse(DefterJson.coz("""{}""").saltOkunur)
    }

    @Test fun kokNesneDegilseHata() {
        assertFailsWith<DefterBicimHatasi> { DefterJson.coz("[]") }
        assertFailsWith<DefterBicimHatasi> { DefterJson.coz("{bozuk") }
        assertFailsWith<DefterBicimHatasi> { DefterJson.coz("") }
        assertFailsWith<DefterBicimHatasi> { DefterJson.coz("\"metin\"") }
    }

    @Test fun kapakNullKalir() {
        val d = DefterJson.coz("""{"cover_settings": {"type": "none", "custom_path": null}}""").defter
        assertEquals(KapakTuru.YOK, d.kapak.tur)
        assertNull(d.kapak.ozelDosya)
    }

    /** Madde 1: arayüzden değiştirilen biçim bazlı ayarlar Python anahtarlarıyla yazılıp geri okunur. */
    @Test fun bicimBazliDisaAktarmaAyarlariGidipGelir() {
        val da = DisaAktarmaAyarlari(
            pdf = PdfAyarlari(kapak = false, icindekiler = false).yaziBoyutuyla(18),
            epub = EpubAyarlari(kapak = false),
            html = HtmlAyarlari(icindekiler = false, yaziTipiGom = false),
        )
        val metin = DefterJson.yaz(Defter(disaAktarma = da))
        val pdf = Json.parseToJsonElement(metin).jsonObject["export_settings"]!!.jsonObject["pdf"]!!.jsonObject
        assertEquals("18", pdf["font_size"].toString())
        assertEquals("false", pdf["include_cover"].toString())
        assertEquals(da, DefterJson.coz(metin).defter.disaAktarma)
    }

    @Test fun pdfYaziBoyutuSinirlaraCekilir() {
        assertEquals(8, PdfAyarlari().yaziBoyutuyla(3).yaziBoyutu)
        assertEquals(24, PdfAyarlari().yaziBoyutuyla(40).yaziBoyutu)
        assertEquals(15, PdfAyarlari().yaziBoyutuyla(15).yaziBoyutu)
    }
}
