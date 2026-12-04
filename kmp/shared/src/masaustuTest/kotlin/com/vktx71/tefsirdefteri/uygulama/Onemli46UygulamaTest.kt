package com.vktx71.tefsirdefteri.uygulama

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.DefterDeposu
import com.vktx71.tefsirdefteri.cekirdek.DisaAktarmaBicimi
import com.vktx71.tefsirdefteri.cekirdek.DosyaAdi
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.cekirdek.KapakAyari
import com.vktx71.tefsirdefteri.cekirdek.KapakTuru
import com.vktx71.tefsirdefteri.cekirdek.OnbellekAnahtari
import com.vktx71.tefsirdefteri.disaaktarma.CiktiDosyasiKilitliHatasi
import com.vktx71.tefsirdefteri.disaaktarma.CiktiYayimlama
import com.vktx71.tefsirdefteri.disaaktarma.Ornek
import com.vktx71.tefsirdefteri.disaaktarma.PdfTema
import com.vktx71.tefsirdefteri.kapak.KapakDuzeni
import com.vktx71.tefsirdefteri.kapak.KapakUretici
import com.vktx71.tefsirdefteri.kapak.MasaustuGorselIsleyici
import com.vktx71.tefsirdefteri.kapak.MasaustuKapakCizici
import com.vktx71.tefsirdefteri.kapak.OtomatikKapak
import com.vktx71.tefsirdefteri.kaynak.TefsirKaynaklari
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem

/** eksik-listesi-carbon Bölüm 4 Önemli maddeleri: dışa aktarıcı, kapak, adlandırma, yayımlama. */
class Onemli46UygulamaTest {
    private val fs = FakeFileSystem()

    private fun kaynaklar() = TefsirKaynaklari(fs, "/onbellek".toPath(), "/ayar".toPath(), Ornek.katalog, dnsCozucu = { null }).also { k ->
        // 2. ve 3. ayette kaynak aynı metni verir (gruplu tefsir)
        k.onbellek.kaydet(OnbellekAnahtari("001", "001", AyetRef(1, 1)), "<p>Bir</p>")
        k.onbellek.kaydet(OnbellekAnahtari("001", "001", AyetRef(1, 2)), "<p>Ortak metin</p>")
        k.onbellek.kaydet(OnbellekAnahtari("001", "001", AyetRef(1, 3)), "<p>Ortak metin</p>")
    }

    private class Platform(override val kapakUretici: KapakUretici?) : PlatformHizmetleri {
        override val surum = "test"
        override val ayarKlasoru = "/ayar".toPath()
        override val onbellekKlasoru = "/onbellek".toPath()
        override val yerelKaynakKlasoru = "/yerel".toPath()
        override fun depolamaKokleri(): Map<DepolamaYeri, Path> = emptyMap()
        override val pdfBasici: PdfBasici? = null
        override val onPlanda = true
        override fun dosyayiAc(yol: Path) = DosyaIslemSonucu.TAMAM
        override fun paylas(yollar: List<Path>) = DosyaIslemSonucu.TAMAM
        override fun uretimBildirimi(baslik: String, metin: String, yollar: List<Path>) {}
        override suspend fun bildirimIzniIste() {}
        override suspend fun gorselSec(): ByteArray? = null
        override suspend fun kaynakDeposuSec(tur: KaynakSecimTuru, hedefKlasor: Path): Path? = null
        override fun diliUygula(dil: UygulamaDili) {}
    }

    private val defter = Defter(ad = "Fatiha").ayetEkle(listOf(AyetRef(1, 1), AyetRef(1, 2), AyetRef(1, 3))).tefsirEkle(listOf("001-001"))

    private fun istek(birlestir: Boolean = true, kapak: KapakAyari = KapakAyari(KapakTuru.YOK)) =
        DisaAktarmaIstegi(setOf(DisaAktarmaBicimi.HTML), Gruplama.TEFSIRE_GORE, PdfTema.ACIK, kapak, tekrarlariBirlestir = birlestir)

    // Madde 43
    @Test fun tekrarBirlestirmeKapatilabilir() = runBlocking {
        val d = DisaAktarici(fs, kaynaklar(), Platform(null))
        val acik = d.uret(defter, "/a".toPath(), null, istek(true)).single()
        val kapali = d.uret(defter, "/b".toPath(), null, istek(false)).single()
        fun bolum(p: Path) = Regex("class=\"section\"").findAll(fs.read(p) { readUtf8() }).count()
        assertEquals(2, bolum(acik))
        assertEquals(3, bolum(kapali))
    }

    // Madde 48
    @Test fun otomatikKapakDeftereYazilirVeProjeYaziTipiOkunur() = runBlocking {
        val sistem = FileSystem.SYSTEM
        val klasor = Files.createTempDirectory("kapak").toOkioPath()
        try {
            val uretici = KapakUretici(MasaustuKapakCizici(), MasaustuGorselIsleyici(), sistem)
            val k = TefsirKaynaklari(sistem, klasor / "onbellek", klasor / "ayar", Ornek.katalog, dnsCozucu = { null })
            DisaAktarici(sistem, k, Platform(uretici)).uret(defter, klasor / "exports", klasor, istek(kapak = KapakAyari(KapakTuru.OTOMATIK)))
            val png = sistem.read(klasor / OtomatikKapak.DOSYA) { readByteArray() }
            assertTrue(png.size > 100 && png[1] == 'P'.code.toByte())
            // Bozuk font.ttf yok sayılır, imzalı olan okunur
            sistem.write(klasor / OtomatikKapak.YAZI_TIPI) { writeUtf8("bozuk dosya icerigi") }
            assertNull(OtomatikKapak.projeYaziTipi(sistem, klasor))
            sistem.write(klasor / OtomatikKapak.YAZI_TIPI) { write(byteArrayOf(0, 1, 0, 0) + ByteArray(20)) }
            assertTrue(OtomatikKapak.projeYaziTipi(sistem, klasor) != null)
        } finally {
            sistem.deleteRecursively(klasor)
        }
    }

    @Test fun kapakYaziBoyutuSablonGenisligiyleOlceklenir() {
        assertEquals(72 to 16, KapakDuzeni.boyutSinirlari(1696))
        val (b, k) = KapakDuzeni.boyutSinirlari(1073)
        assertEquals(46, b)
        assertEquals(10, k)
    }

    // Madde 49
    @Test fun arapcaAdliDefterKlasorAdiniKullanir() {
        val arapca = Defter(ad = "تفسير الفاتحة")
        assertEquals("Fatiha notlari", ciktiAdi(arapca, "/defterler/Fatiha notlari".toPath()))
        assertEquals("defter", ciktiAdi(arapca, null))
        val hedefler = disaAktarmaHedefleri(arapca, "/x".toPath(), "/defterler/fatiha".toPath(), istek().copy(bicimler = setOf(DisaAktarmaBicimi.EPUB, DisaAktarmaBicimi.PDF), pdfTema = PdfTema.IKISI))
        assertEquals(listOf("fatiha.epub", "fatiha.pdf", "fatiha-koyu.pdf"), hedefler.map { it.name })
    }

    @Test fun nfdBirlesikIsaretlerAtilir() {
        // "Fâtiha" NFD: a + U+0302; "Ḳurʾān" çeviriyazı
        assertEquals("Fatiha Tefsiri", DosyaAdi.guvenli("Fâtiha Tefsiri"))
        assertEquals("Tafsir al-Tabari", DosyaAdi.guvenli("Tafsīr al-Ṭabarī"))
        assertEquals("Sahih", DosyaAdi.guvenli("Ṣaḥīḥ"))
    }

    @Test fun exportsSembolikBagIseYazilmaz() = runBlocking {
        val sistem = FileSystem.SYSTEM
        val kok = Files.createTempDirectory("exp").toOkioPath()
        try {
            val defterK = kok / "defter"
            val disari = kok / "disari"
            sistem.createDirectories(defterK); sistem.createDirectories(disari)
            sistem.createSymlink(defterK / DefterDeposu.DISA_AKTARMA_KLASORU, disari)
            val d = DisaAktarici(sistem, TefsirKaynaklari(sistem, kok / "o", kok / "a", Ornek.katalog, dnsCozucu = { null }), Platform(null))
            assertFailsWith<DisaAktarmaKlasoruHatasi> {
                d.uret(defter, defterK / DefterDeposu.DISA_AKTARMA_KLASORU, defterK, istek())
            }
            assertTrue(sistem.list(disari).isEmpty())
        } finally {
            sistem.deleteRecursively(kok)
        }
    }

    // Madde 50
    @Test fun eskiGeciciKalintilarTemizlenir() {
        val kok = Files.createTempDirectory("kalinti").toOkioPath()
        val sistem = FileSystem.SYSTEM
        try {
            val hedef = kok / "kitap.epub"
            val eski = kok / ".kitap.epub.0123abcd0123abcd.yaziliyor"
            val yeni = kok / ".kitap.epub.99887766.yaziliyor"
            val baska = kok / ".baska.epub.0123abcd.yaziliyor"
            for (p in listOf(eski, yeni, baska)) sistem.write(p) { writeUtf8("x") }
            java.io.File(eski.toString()).setLastModified(System.currentTimeMillis() - 2 * CiktiYayimlama.ESKI_GECICI_MS)
            java.io.File(baska.toString()).setLastModified(System.currentTimeMillis() - 2 * CiktiYayimlama.ESKI_GECICI_MS)
            CiktiYayimlama.eskiKalintilariTemizle(sistem, hedef)
            assertFalse(sistem.exists(eski))
            assertTrue(sistem.exists(yeni)) // bir saatten yeni: süren başka üretimin olabilir
            assertTrue(sistem.exists(baska)) // başka hedefin kalıntısı
            assertFalse(CiktiYayimlama.geciciKalintiMi("kitap.epub", "kitap.epub"))
        } finally {
            sistem.deleteRecursively(kok)
        }
    }

    @Test fun yayimlamaHedefiDegistirir() {
        val kok = Files.createTempDirectory("yayim").toOkioPath()
        val sistem = FileSystem.SYSTEM
        try {
            val hedef = kok / "a.pdf"
            sistem.write(hedef) { writeUtf8("eski") }
            val gecici = kok / ".a.pdf.1.yaziliyor"
            sistem.write(gecici) { writeUtf8("yeni") }
            CiktiYayimlama.yayimla(gecici, hedef)
            assertEquals("yeni", sistem.read(hedef) { readUtf8() })
            assertFalse(sistem.exists(gecici))
            assertTrue(CiktiDosyasiKilitliHatasi(hedef).message!!.startsWith("a.pdf başka bir programda açık"))
        } finally {
            sistem.deleteRecursively(kok)
        }
    }

    // Madde 52
    @Test fun secilenKlasordeVarOlanDosyaninUzerineYazilmaz() {
        val k = "/masaustu".toPath()
        fs.createDirectories(k)
        val i = istek().copy(bicimler = setOf(DisaAktarmaBicimi.EPUB, DisaAktarmaBicimi.HTML))
        assertEquals("Fatiha", cakismayanDosyaAdi(fs, defter, k, i))
        fs.write(k / "Fatiha.html") { writeUtf8("x") }
        assertEquals("Fatiha-1", cakismayanDosyaAdi(fs, defter, k, i))
        fs.write(k / "Fatiha-1.epub") { writeUtf8("x") }
        assertEquals("Fatiha-2", cakismayanDosyaAdi(fs, defter, k, i))
    }
}

/** Madde 58: dışa aktarmada yalnız yönlendirme olan bölümler atlanır. */
class Onemli46TamYonlendirmeDisaAktarmaTest {
    @Test fun disaAktarmadaTamYonlendirmeAtlanir() = runBlocking {
        val fs = FakeFileSystem()
        val katalog = com.vktx71.tefsirdefteri.kaynak.KaynakKatalogu(
            kaynaklar = mapOf("001" to com.vktx71.tefsirdefteri.kaynak.KaynakTanimi(kimlik = "001", ad = "Site", dil = "tr", yonlendirmeKelimesi = "bkz:")),
            tefsirler = mapOf("001-001" to com.vktx71.tefsirdefteri.kaynak.TefsirTanimi("001-001", "001", "001", "Beydavi")),
        )
        val k = TefsirKaynaklari(fs, "/o".toPath(), "/a".toPath(), katalog, dnsCozucu = { null })
        val uzun = "Asıl tefsir metni burada uzun uzun anlatılır. ".repeat(8)
        k.onbellek.kaydet(OnbellekAnahtari("001", "001", AyetRef(2, 1)), "<p>Bu ayetin tefsiri için bkz: 2</p>")
        k.onbellek.kaydet(OnbellekAnahtari("001", "001", AyetRef(2, 2)), "<p>$uzun</p>")
        val defter = Defter(ad = "D").ayetEkle(listOf(AyetRef(2, 1), AyetRef(2, 2))).tefsirEkle(listOf("001-001"))
        val d = DisaAktarici(fs, k, null)
        fun istek(atla: Boolean) = DisaAktarmaIstegi(setOf(DisaAktarmaBicimi.HTML), Gruplama.TEFSIRE_GORE, PdfTema.ACIK, KapakAyari(KapakTuru.YOK), tamYonlendirmeleriAtla = atla)
        val normal = d.uret(defter, "/x".toPath(), null, istek(false)).single()
        val atlanan = d.uret(defter, "/y".toPath(), null, istek(true)).single()
        assertTrue("bkz: 2" in fs.read(normal) { readUtf8() })
        assertFalse("bkz: 2" in fs.read(atlanan) { readUtf8() })
        assertTrue("Asıl tefsir metni" in fs.read(atlanan) { readUtf8() })
    }
}
