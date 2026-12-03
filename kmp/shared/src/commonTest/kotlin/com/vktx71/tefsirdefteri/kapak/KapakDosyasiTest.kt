package com.vktx71.tefsirdefteri.kapak

import com.vktx71.tefsirdefteri.cekirdek.DefterJson
import com.vktx71.tefsirdefteri.disaaktarma.KapakGorseli
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem

class KapakDosyasiTest {
    private val fs = FakeFileSystem().apply { allowSymlinks = true }
    private val klasor = "/defterler/Fatiha".toPath()
    private val png = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 13, 10, 26, 10, 1, 2)

    @AfterTest fun kapat() = fs.checkNoOpenFiles()

    init {
        fs.createDirectories(klasor)
    }

    @Test fun yalnizUygulamaninAdlariKabulEdilir() {
        for (ad in listOf("kapak-ozel.png", "kapak-ozel.jpg", "custom_cover.jpeg", KapakDosyasi.yeniAd(".png"))) {
            assertTrue(KapakDosyasi.adGecerliMi(ad), ad)
        }
        for (ad in listOf("../gizli.png", "kapak-ozel.png/..", "a/kapak-ozel.png", "kapak-ozel.gif", "parola.txt", "", "kapak-ozel-XYZ.png")) {
            assertFalse(KapakDosyasi.adGecerliMi(ad), ad)
        }
        assertNotEquals(KapakDosyasi.yeniAd(".jpg"), KapakDosyasi.yeniAd(".jpg"))
    }

    @Test fun defterJsonuYabanciYoluDusurur() {
        fun ozel(yol: String) = DefterJson.coz("""{"cover_settings": {"type": "custom", "custom_path": "$yol"}}""").defter.kapak.ozelDosya
        assertNull(ozel("../../etc/passwd"))
        assertNull(ozel("/sdcard/DCIM/foto.jpg"))
        assertNull(ozel("kapak.png"))
        assertEquals("kapak-ozel.png", ozel("kapak-ozel.png"))
        // Masaüstünün eski mutlak yolu: masaüstü gibi yalnız son parça
        assertEquals("custom_cover.png", ozel("/home/k/proje/custom_cover.png"))
        assertEquals("custom_cover.jpg", ozel("C:\\\\proje\\\\custom_cover.jpg"))
    }

    @Test fun defterDisindakiDosyaOkunmaz() {
        fs.createDirectories("/gizli".toPath())
        fs.write("/gizli/kapak-ozel.png".toPath()) { write(png) }
        // Defter klasöründeki bağlantı dışarıyı gösteriyor
        fs.createSymlink(klasor / "kapak-ozel.png", "/gizli/kapak-ozel.png".toPath())
        assertNull(KapakDosyasi.yol(fs, klasor, "kapak-ozel.png"))
        assertNull(KapakDosyasi.oku(fs, klasor, "kapak-ozel.png"))
        assertNull(KapakDosyasi.oku(fs, klasor, "../../gizli/kapak-ozel.png"))
    }

    @Test fun klasorOlanKapakOkunmaz() {
        fs.createDirectories(klasor / "kapak-ozel.jpg")
        assertNull(KapakDosyasi.oku(fs, klasor, "kapak-ozel.jpg"))
    }

    @Test fun boyutSinirliOkunur() {
        fs.write(klasor / "kapak-ozel.png") { write(png) }
        assertContentEquals(png, KapakDosyasi.oku(fs, klasor, "kapak-ozel.png"))
        fs.write(klasor / "custom_cover.png") { write(ByteArray(KapakDosyasi.EN_BUYUK_BAYT.toInt() + 1)) }
        assertNull(KapakDosyasi.oku(fs, klasor, "custom_cover.png"))
        assertFailsWith<KapakBoyutHatasi> { KapakDosyasi.sinirliOku(fs, klasor / "custom_cover.png", 100) }
    }

    @Test fun ureticisizDogrulamaYalnizPngVeJpeg() {
        assertEquals(".png", KapakDosyasi.dogrula(null, png)?.uzanti)
        assertNull(KapakDosyasi.dogrula(null, byteArrayOf(1, 2, 3, 4)))
    }

    @Test fun kayittanSonraEskiKapakSilinir() = runTest {
        fs.write(klasor / "kapak-ozel.jpg") { write(png) }
        val ad = KapakDosyasi.degistir(fs, klasor, KapakGorseli(png, ".png", "image/png"), "kapak-ozel.jpg") { yeni ->
            // Kayıt anında eski kapak hâlâ yerinde olmalı
            assertTrue(fs.exists(klasor / "kapak-ozel.jpg"))
            assertTrue(fs.exists(klasor / yeni))
            true
        }
        assertNotNull(ad)
        assertTrue(ad.startsWith("kapak-ozel-") && ad.endsWith(".png"), ad)
        assertFalse(fs.exists(klasor / "kapak-ozel.jpg"))
        assertContentEquals(png, fs.read(klasor / ad) { readByteArray() })
    }

    @Test fun kayitBasarisizsaEskiKapakKalir() = runTest {
        fs.write(klasor / "kapak-ozel.png") { write(png) }
        val ad = KapakDosyasi.degistir(fs, klasor, KapakGorseli(byteArrayOf(9), ".jpg", "image/jpeg"), "kapak-ozel.png") { false }
        assertNull(ad)
        assertEquals(listOf(klasor / "kapak-ozel.png"), fs.list(klasor))
        val hatali = KapakDosyasi.degistir(fs, klasor, KapakGorseli(byteArrayOf(9), ".jpg", "image/jpeg"), "kapak-ozel.png") {
            throw IllegalStateException("disk dolu")
        }
        assertNull(hatali)
        assertEquals(listOf(klasor / "kapak-ozel.png"), fs.list(klasor))
    }

    @Test fun olcuDenetimiVeOrnekleme() {
        assertTrue(GorselIsleyici.olculerGecerliMi(1200, 1800))
        assertFalse(GorselIsleyici.olculerGecerliMi(0, 100))
        assertFalse(GorselIsleyici.olculerGecerliMi(-1, 100))
        assertFalse(GorselIsleyici.olculerGecerliMi(30_000, 10))
        assertFalse(GorselIsleyici.olculerGecerliMi(10_000, 10_000))
        assertEquals(1000 to 1500, GorselIsleyici.hedefOlcu(1000, 1500))
        assertEquals(1067 to 1600, GorselIsleyici.hedefOlcu(2000, 3000))
        // Yalnız yükseklik değil, genişlik de sınırlanır
        assertEquals(1600 to 400, GorselIsleyici.hedefOlcu(8000, 2000))
        assertEquals(1, GorselIsleyici.ornekleme(1000, 1500))
        assertEquals(4, GorselIsleyici.ornekleme(8000, 12000))
        val s = GorselIsleyici.ornekleme(8000, 12000)
        val (hg, hy) = GorselIsleyici.hedefOlcu(8000, 12000)
        assertTrue(8000 / s >= hg && 12000 / s >= hy)
    }

    @Test fun ozgunYalnizGercekBicimiyleVeKucultulmediyseKalir() {
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0, 0, 0, 0, 0, 0, 0, 0, 0)
        assertEquals("image/png", GorselIsleyici.sonucSec(png, kucultuldu = false, jpeg = jpeg).mime)
        // Küçültüldüyse küçük de olsa özgün gitmez
        assertEquals("image/jpeg", GorselIsleyici.sonucSec(png, kucultuldu = true, jpeg = jpeg).mime)
        assertContentEquals(jpeg, GorselIsleyici.sonucSec(png, kucultuldu = true, jpeg = jpeg).bayt)
        // PNG ya da JPEG olmayan özgün (ör. WebP) JPEG olarak etiketlenip gönderilmez
        val webp = "RIFF0000WEBP".encodeToByteArray()
        assertContentEquals(jpeg, GorselIsleyici.sonucSec(webp, kucultuldu = false, jpeg = jpeg).bayt)
    }
}
