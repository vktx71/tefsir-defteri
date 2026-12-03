package com.vktx71.tefsirdefteri.kaynak

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.DosyaAdi
import com.vktx71.tefsirdefteri.cekirdek.OnbellekAnahtari
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem

/**
 * Yerel kaynakta güvenli tefsir kimliği ile göreli içerik dizini ayrı
 * tutulur; alt dizin, boşluk ve Unicode içeren dizin indirilir ve okunur,
 * depo dışına çıkan sembolik bağ reddedilir (M10).
 */
class YerelKaynakKimlikTest {
    private val fs = FakeFileSystem().apply { allowSymlinks = true }
    private val depo = "/kitaplik/depom".toPath()
    private val dizin = "Elmalılı Hamdi/Hak Dini"

    private fun kaynaklar() = TefsirKaynaklari(fs, "/onbellek".toPath(), "/ayar".toPath(), masaustuKatalogu(), SahteAg(), { listOf(byteArrayOf(8, 8, 8, 8)) })

    private fun depoKur(tefsirler: String) {
        fs.createDirectories(depo)
        fs.write(depo / YerelKaynaklar.KUNYE_DOSYASI) { writeUtf8("""{"tefsirler": $tefsirler}""") }
    }

    @Test fun unicodeVeAltDizinliKaynakIndirilirVeOkunur() = runTest {
        depoKur("""[{"dizin": "$dizin", "ad": "Hak Dini"}, {"dizin": "safvet", "ad": "Safvet"}, {"dizin": "t001", "ad": "Çakışan"}]""")
        fs.createDirectories(depo / "Elmalılı Hamdi" / "Hak Dini" / "001")
        fs.write(depo / "Elmalılı Hamdi" / "Hak Dini" / "001" / "001.htm") { writeUtf8("<p>Besmele</p>") }
        val k = kaynaklar()
        val kimlik = k.yerelKaynakEkle(depo)
        val hak = k.katalog.tefsir("$kimlik-001")!!
        // Kimlik dizinden ayrı ve güvenli; güvenli dizin adı (eski depolar) kimlik olarak kalır
        assertTrue(DosyaAdi.kimlikGuvenliMi(hak.kaynakTefsirKimligi))
        assertEquals("safvet", k.katalog.tefsir("$kimlik-002")!!.kaynakTefsirKimligi)
        // Üretilen kimlik, dizin adı "t001" olan tefsirle çakışmaz
        assertEquals("t001", k.katalog.tefsir("$kimlik-003")!!.kaynakTefsirKimligi)
        assertTrue(hak.kaynakTefsirKimligi != "t001")

        // İndirme listesi sessizce boş kalmaz; dosya depodan bulunur
        val liste = k.indirmeListesi(listOf(AyetRef(1, 1), AyetRef(1, 2)), listOf(hak.kimlik))
        assertEquals(2, liste.size)
        val ozet = k.indirmeYoneticisi.indir(liste)
        assertEquals(1, ozet.onbellekte)
        assertEquals(1, ozet.bulunamayan)
        assertEquals("<p>Besmele</p>", k.icerikOkuyucu().oku(kimlik, hak.kaynakTefsirKimligi, AyetRef(1, 1)))
    }

    @Test fun depoDisinaCikanSembolikBagReddedilir() {
        fs.createDirectories("/disari/001".toPath())
        fs.write("/disari/001/001.htm".toPath()) { writeUtf8("gizli") }
        depoKur("""[{"dizin": "kacak", "ad": "x"}]""")
        fs.createSymlink(depo / "kacak", "/disari".toPath())
        assertFailsWith<YerelKaynakHatasi> { kaynaklar().yerelKaynakEkle(depo) }
    }

    @Test fun okumadaDaKanonikKokDenetlenir() {
        // Künye eklendikten sonra dizin dışarıyı gösteren bağa dönüştürülürse dosya okunmaz
        fs.createDirectories("/disari/001".toPath())
        fs.write("/disari/001/001.htm".toPath()) { writeUtf8("gizli") }
        val kaynak = KaynakTanimi("100", "y", "tr", KaynakTuru.YEREL, yerelKlasor = depo.toString())
        fs.createDirectories(depo)
        fs.createSymlink(depo / "kacak", "/disari".toPath())
        val d = KatalogYerelDepo(fs) { mapOf("100" to kaynak) }
        assertNull(d.dosya(OnbellekAnahtari("100", "kacak", AyetRef(1, 1))))
        // Bağsız dosya bulunur
        fs.createDirectories(depo / "ic" / "001")
        fs.write(depo / "ic" / "001" / "001.htm") { writeUtf8("x") }
        assertEquals(depo / "ic" / "001" / "001.htm", d.dosya(OnbellekAnahtari("100", "ic", AyetRef(1, 1))))
    }
}
