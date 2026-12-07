package com.vktx71.tefsirdefteri.uygulama

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.DefterDeposu
import com.vktx71.tefsirdefteri.cekirdek.DefterHatasi
import com.vktx71.tefsirdefteri.cekirdek.Sureler
import com.vktx71.tefsirdefteri.disaaktarma.PdfTema
import com.vktx71.tefsirdefteri.kaynak.TefsirTanimi
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.hc_hedef_yazilamiyor
import com.vktx71.tefsirdefteri.kaynaklar.hc_klasor_olusturulamadi
import com.vktx71.tefsirdefteri.kaynaklar.hc_kopyalanamadi
import com.vktx71.tefsirdefteri.kaynak.YerelKaynaklar
import com.vktx71.tefsirdefteri.ui.YerelMetinler
import com.vktx71.tefsirdefteri.ui.giris.DefterOzeti
import com.vktx71.tefsirdefteri.ui.giris.defterSiralamasi
import com.vktx71.tefsirdefteri.ui.secim.kaynagaGoreGrupla
import com.vktx71.tefsirdefteri.ui.secim.siraTasi
import com.vktx71.tefsirdefteri.ui.tema.TemaSecimi
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Bölüm 1 ve 2 Önemli maddelerinin saf mantığı. */
class OnemliAyarTest {
    private val fs = FakeFileSystem()

    @AfterTest fun kapat() = fs.checkNoOpenFiles()

    // --- Madde 2 ---
    @Test fun yonlendirmeKelimesiVarsayilanaEsitseSilinir() {
        var a = UygulamaAyarlari().yonlendirmeKelimesiAyarla("altafsir", " bkz. ", "bkz:")
        assertEquals(mapOf("altafsir" to "bkz."), a.yonlendirmeKelimeleri)
        a = a.yonlendirmeKelimesiAyarla("altafsir", "bkz:", "bkz:")
        assertTrue(a.yonlendirmeKelimeleri.isEmpty())
        a = a.yonlendirmeKelimesiAyarla("x", "y", "z").yonlendirmeKelimesiAyarla("x", null, "z")
        assertTrue(a.yonlendirmeKelimeleri.isEmpty())
    }

    // --- Madde 8 ---
    @Test fun pythonAyarlariBirKezGocEder() {
        val py = "/py".toPath()
        val kmp = "/kmp".toPath()
        fs.createDirectories(py)
        fs.createDirectories("/onb".toPath())
        fs.createDirectories("/dis".toPath())
        fs.write("/dis/eski.tdp".toPath()) { writeUtf8("{}") }
        fs.write(py / "settings.json") {
            writeUtf8(
                """{"theme":"dark","language":"tr","check_updates":false,"pdf_theme":"${PdfTema.entries.last().ayarDegeri}",
                "cache_dir":"/onb","pinned_tafsirs":["1","2"],"crossref_keywords":{"altafsir":"bkz."},
                "window_geometry":{"x":5,"y":6,"width":900,"height":700,"maximized":true}}""",
            )
        }
        fs.write(py / "recent_projects.json") { writeUtf8("""{"projects":[{"path":"/dis/eski.tdp"},{"path":"/yok/olmayan.tdp"}]}""") }
        fs.write(py / YerelKaynaklar.KAYIT_DOSYASI) { writeUtf8("""{"100":{"base_path":"/depo"}}""") }

        val s = assertNotNull(PythonGocu(fs).gocEt(py, kmp, sistemDili = UygulamaDili.INGILIZCE))
        val a = s.ayarlar
        assertEquals(TemaSecimi.KOYU, a.tema)
        // Python'da açıkça yazılmış "tr" İngilizce sistem dilinde de korunur
        assertEquals(UygulamaDili.TURKCE, a.dil)
        assertFalse(a.guncellemeleriDenetle)
        assertEquals(PdfTema.entries.last(), a.pdfTema)
        assertEquals("/onb", a.onbellekKlasoru)
        assertEquals(listOf("1", "2"), a.sabitTefsirler)
        assertEquals(mapOf("altafsir" to "bkz."), a.yonlendirmeKelimeleri)
        assertEquals(900, a.pencere?.genislik)
        assertEquals(listOf("/dis/eski.tdp"), a.disDefterler)
        assertTrue(s.yerelKaynakKaydiAlindi)
        assertTrue(fs.exists(kmp / "ayarlar.json"))
        assertTrue(fs.exists(kmp / YerelKaynaklar.KAYIT_DOSYASI))
        // İkinci açılışta göç yinelenmez
        assertNull(PythonGocu(fs).gocEt(py, kmp))
    }

    /** Carbon O-4: son açılma zamanları ve sahiplik kaydı alınır; ayarsız Python'un varsayılan proje klasörü bulunur. */
    @Test fun pythonSonAcilmaVeSahiplikGocEder() {
        val py = "/pyz".toPath()
        val kmp = "/kmpz".toPath()
        fs.createDirectories(py)
        fs.createDirectories("/belge/Tefsir Defteri Projeleri/Kursi".toPath())
        fs.write("/belge/Tefsir Defteri Projeleri/Kursi/Kursi.tdp".toPath()) { writeUtf8("{}") }
        fs.createDirectories("/dis".toPath())
        fs.write("/dis/eski.tdp".toPath()) { writeUtf8("{}") }
        fs.write(py / "recent_projects.json") {
            writeUtf8("""{"projects":[{"path":"/belge/Tefsir Defteri Projeleri/Kursi/Kursi.tdp","last_opened":"2026-12-06T21:55:00.123456+00:00"},
                {"path":"/dis/eski.tdp","last_opened":"2026-12-01T10:00:00"}]}""")
        }
        fs.write(py / "owned_projects.json") { writeUtf8("""{"projects":{"abc":"/belge/Tefsir Defteri Projeleri/Kursi"}}""") }
        val s = assertNotNull(PythonGocu(fs).gocEt(py, kmp, pythonVarsayilanProjeKlasoru = "/belge/Tefsir Defteri Projeleri".toPath()))
        assertEquals("/belge/Tefsir Defteri Projeleri", s.ayarlar.defterKlasoru)
        assertEquals(listOf("/dis/eski.tdp"), s.ayarlar.disDefterler)
        assertEquals(
            mapOf(
                "/belge/Tefsir Defteri Projeleri/Kursi/Kursi.tdp" to kotlin.time.Instant.parse("2026-12-06T21:55:00.123456Z").toEpochMilliseconds(),
                "/dis/eski.tdp" to kotlin.time.Instant.parse("2026-12-01T10:00:00Z").toEpochMilliseconds(),
            ),
            s.ayarlar.sonAcilmalar,
        )
        assertTrue(fs.exists(kmp / "owned_projects.json"))
        assertNull(PythonGocu.acilmaZamani("bozuk"))
    }

    /** Astra: yerel kaynak kayıtları kopyalanamazsa göç bitmiş sayılmaz, sonraki açılışta yeniden denenir. */
    @Test fun yerelKaynakKopyasiBasarisizsaYenidenDenenir() {
        var bozuk = true
        val hatali = object : okio.ForwardingFileSystem(fs) {
            override fun sink(file: okio.Path, mustCreate: Boolean): okio.Sink {
                if (bozuk && file.name == YerelKaynaklar.KAYIT_DOSYASI) throw okio.IOException("disk")
                return super.sink(file, mustCreate)
            }
        }
        val py = "/pyy".toPath()
        val kmp = "/kmpy".toPath()
        fs.createDirectories(py)
        fs.write(py / "settings.json") { writeUtf8("""{"theme":"dark"}""") }
        fs.write(py / YerelKaynaklar.KAYIT_DOSYASI) { writeUtf8("""{"100":{"base_path":"/depo"}}""") }
        val ilk = assertNotNull(PythonGocu(hatali).gocEt(py, kmp))
        assertFalse(ilk.yerelKaynakKaydiAlindi)
        assertTrue(fs.exists(kmp / "ayarlar.json"))
        assertTrue(fs.exists(kmp / PythonGocu.BEKLEYEN_YEREL))
        // Sonraki açılış: ayarlar yeniden göç etmez, yalnız yerel kayıtlar alınır
        bozuk = false
        assertNull(PythonGocu(hatali).gocEt(py, kmp))
        assertTrue(fs.exists(kmp / YerelKaynaklar.KAYIT_DOSYASI))
        assertFalse(fs.exists(kmp / PythonGocu.BEKLEYEN_YEREL))
    }

    @Test fun pythondaDilYoksaSistemDiliKullanilir() {
        val py = "/py2".toPath()
        fs.createDirectories(py)
        fs.write(py / "settings.json") { writeUtf8("""{"theme":"light"}""") }
        assertEquals(UygulamaDili.INGILIZCE, assertNotNull(PythonGocu(fs).gocEt(py, "/kmp2".toPath(), sistemDili = UygulamaDili.INGILIZCE)).ayarlar.dil)
        fs.write(py / "settings.json") { writeUtf8("""{"language":"tr_TR"}""") }
        assertEquals(UygulamaDili.TURKCE, assertNotNull(PythonGocu(fs).gocEt(py, "/kmp3".toPath(), sistemDili = UygulamaDili.INGILIZCE)).ayarlar.dil)
    }

    @Test fun pythonYoksaGocYapilmaz() {
        assertNull(PythonGocu(fs).gocEt("/py".toPath(), "/kmp".toPath()))
        assertFalse(fs.exists("/kmp/ayarlar.json".toPath()))
    }

    // --- Madde 9 ---
    @Test fun ilkAcilisDiliSistemdenGelir() {
        assertEquals(UygulamaDili.ARAPCA, DilEslesmesi.ilkAcilisDili(listOf("fr-FR", "ar-SA")))
        assertEquals(UygulamaDili.INGILIZCE, DilEslesmesi.ilkAcilisDili(listOf("en-US")))
        assertEquals(UygulamaDili.TURKCE, DilEslesmesi.ilkAcilisDili(listOf("fr", "de")))
        assertEquals(UygulamaDili.TURKCE, DilEslesmesi.ilkAcilisDili(emptyList()))
    }

    @Test fun cekirdekHatasiSablonlaCevrilir() {
        assertEquals("Could not copy: a.txt (2)", YerelMetinler.bicimle("Could not copy: %1\$s (%2\$d)", listOf("a.txt", "2")))
    }

    /** Opus Ö3: taşıma hatası iç içe ve ham İngilizce parça olmadan çevrilir. */
    @Test fun tasimaHatasiTamamenYerellestirilir() {
        YerelMetinler.sablonlariAyarla(mapOf(
            Res.string.hc_kopyalanamadi to "Couldn't copy: %1\$s",
            Res.string.hc_klasor_olusturulamadi to "Couldn't create folder: %1\$s",
            Res.string.hc_hedef_yazilamiyor to "Can't write to the target folder: %1\$s",
        ))
        try {
            val ham = DefterTasiyici.nedenMetni(okio.IOException("failed to create directory: /m/USB"))
            assertEquals("Couldn't copy: Couldn't create folder: /m/USB", YerelMetinler.cevir("Kopyalanamadı: $ham"))
            assertEquals("Can't write to the target folder: /m", YerelMetinler.cevir("Hedef klasöre yazılamıyor: /m"))
        } finally {
            YerelMetinler.sablonlariAyarla(emptyMap())
        }
    }

    /** Carbon O-1: dışa aktarmada sure adı belge dilindedir. */
    @Test fun disaAktarmaSureAdiBelgeDilinde() {
        val bakara = assertNotNull(Sureler.bul(2))
        assertEquals("البقرة", belgeSureAdi("ar")(bakara))
        assertEquals("Al-Baqarah", belgeSureAdi("en")(bakara))
        assertEquals(bakara.ad, belgeSureAdi("tr")(bakara))
    }

    @Test fun sureAdlariArayuzDilindeVeAramadaBulunur() {
        val eski = Sureler.gorunumDili
        try {
            val bakara = assertNotNull(Sureler.bul(2))
            assertEquals("Al-Baqarah", bakara.ingilizceAd)
            assertEquals("البقرة", bakara.arapcaAd)
            Sureler.gorunumDili = "en"
            assertEquals("Al-Baqarah", bakara.gorunenAd)
            Sureler.gorunumDili = "ar"
            assertEquals("البقرة", bakara.gorunenAd)
            assertTrue(Sureler.adlaAra("Baqarah").any { it.no == 2 })
            assertTrue(Sureler.adlaAra("البقرة").any { it.no == 2 })
        } finally {
            Sureler.gorunumDili = eski
        }
    }

    // --- Madde 11 ---
    @Test fun hataGunluguEklerVeSiniriAsincaSifirlanir() {
        val g = HataGunlugu(fs, "/veri/${HataGunlugu.DOSYA_ADI}".toPath())
        assertNotNull(g.yaz("2026-12-05 10:00", "ilk"))
        g.yaz("2026-12-05 10:01", "ikinci\n")
        val metin = fs.read(g.yol) { readUtf8() }
        assertEquals("--- 2026-12-05 10:00\nilk\n--- 2026-12-05 10:01\nikinci\n", metin)
        fs.write(g.yol) { writeUtf8("x".repeat((HataGunlugu.SINIR + 1).toInt())) }
        g.yaz("z", "yeni")
        assertEquals("--- z\nyeni\n", fs.read(g.yol) { readUtf8() })
    }

    // --- Madde 6 ---
    @Test fun yerelKaynakKokuDegisir() {
        val ayar = "/ayar".toPath()
        fs.createDirectories(ayar)
        fs.write(ayar / YerelKaynaklar.KAYIT_DOSYASI) {
            writeUtf8("""{"100":{"base_path":"/ic/yerel/a"},"101":{"base_path":"/baska/b"}}""")
        }
        val y = YerelKaynaklar(fs, ayar)
        assertEquals(1, y.kokuDegistir("/ic/yerel".toPath(), "/kart/yerel".toPath()))
        assertEquals("/kart/yerel/a".toPath(), y.kayitlar()["100"])
        assertEquals("/baska/b".toPath(), y.kayitlar()["101"])
    }

    // --- Madde 12 ---
    @Test fun tdpBaytlariIceAktarilir() {
        val depo = DefterDeposu(fs, "/defterler".toPath()) { "2026-12-05T00:00:00Z" }
        val kaynak = depo.olustur("Kürsî", "", listOf(AyetRef(2, 255)), listOf("001"))
        val bayt = fs.read(kaynak.yol) { readByteArray() }
        val alinan = depo.iceAktar(bayt)
        assertTrue(alinan.yol != kaynak.yol)
        assertEquals(listOf(AyetRef(2, 255)), alinan.defter.ayetler)
        assertFailsWith<DefterHatasi.Okunamadi> { depo.iceAktar("bozuk".encodeToByteArray()) }
    }

    // --- Madde 20 ---
    @Test fun karsilamaSonAcilanaGoreSiralanirVeListedenKaldirmaGeriGelir() {
        fun o(ad: String, son: Long?, g: String) = DefterOzeti("/$ad.tdp".toPath(), ad, "", "", 1, 1, g, sonAcilma = son)
        val liste = listOf(o("a", null, "2026-12-04"), o("b", 5, "2026-01-01"), o("c", 9, "2025-01-01"), o("d", null, "2026-12-05"))
        assertEquals(listOf("c", "b", "d", "a"), liste.sortedWith(defterSiralamasi).map { it.ad })
        val a = UygulamaAyarlari(gizlenenDefterler = listOf("/a.tdp")).defterAcildi("/a.tdp", 10)
        assertTrue(a.gizlenenDefterler.isEmpty())
        assertEquals(10L, a.sonAcilmalar["/a.tdp"])
    }

    // --- Madde 22 ---
    @Test fun sabitlenenlerOndeVeKaynagaGoreGruplu() {
        fun t(k: String, kaynak: String) = TefsirTanimi(k, kaynak, k, "Ad $k")
        val g = kaynagaGoreGrupla(listOf(t("1", "x"), t("2", "y"), t("3", "x")), setOf("2"))
        assertEquals(listOf(null, "x"), g.map { it.first })
        assertEquals(listOf("2"), g[0].second.map { it.kimlik })
        assertEquals(listOf("1", "3"), g[1].second.map { it.kimlik })
        assertEquals(listOf("b", "a", "c"), siraTasi(listOf("a", "b", "c"), "b", -1))
        assertEquals(listOf("a", "b", "c"), siraTasi(listOf("a", "b", "c"), "a", -1))
    }
}
