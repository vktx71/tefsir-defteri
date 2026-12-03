package com.vktx71.tefsirdefteri.kapak

import com.vktx71.tefsirdefteri.disaaktarma.DisaAktarmaKaynaklari
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.Path.Companion.toOkioPath

class KapakTest {
    private val kaynakKlasoru = File("src/commonMain/composeResources/files")
    private val amiri get() = File(kaynakKlasoru, "../font/amiri_regular.ttf").readBytes()

    /** Her karakter boyut/2 genişlikte, satır boyut yüksekliğinde. */
    private val sahteOlcer = object : YaziOlcer {
        override fun genislik(metin: String, boyut: Int) = metin.length * boyut / 2f
        override fun yukseklik(metin: String, boyut: Int) = boyut.toFloat()
    }

    @Test fun satirKaydirmaTextwrapGibi() {
        assertEquals(listOf("Fatiha", "Defteri ve", "açıklama"), KapakDuzeni.satirlaraBol("Fatiha Defteri\n\nve açıklama", 10))
        assertEquals(listOf("abcde", "fghij", "k"), KapakDuzeni.satirlaraBol("abcdefghijk", 5))
        assertEquals(emptyList(), KapakDuzeni.satirlaraBol("   ", 5))
    }

    @Test fun yerlesimYaziAlaninaSigarVeOrtalanir() {
        val y = KapakDuzeni.yerlestir(1000, 1500, "Fatiha Tefsirleri", "Beş tefsirden derleme", sahteOlcer)
        assertTrue(y.boyut in KapakDuzeni.EN_KUCUK_BOYUT..KapakDuzeni.EN_BUYUK_BOYUT)
        for (s in y.satirlar) {
            val g = sahteOlcer.genislik(s.metin, y.boyut)
            assertTrue(s.x >= 300 && s.x + g <= 700, "$s")
            // Yatay ortalama
            assertTrue(kotlin.math.abs((s.x - 300) - (700 - (s.x + g))) <= 1.5f, "$s")
        }
        assertTrue(y.satirlar.first().y >= 450)
        assertTrue(y.satirlar.last().y + y.boyut <= 1020)
    }

    @Test fun kisaAdEnBuyukBoyutlaYazilir() {
        assertEquals(72, KapakDuzeni.yerlestir(1000, 1500, "Kısa", "", sahteOlcer).boyut)
    }

    @Test fun masaustuCizimiSablonBoyutundaPng() {
        val sablon = File(kaynakKlasoru, "kapak-sablonu.jpg").readBytes()
        val png = MasaustuKapakCizici().ciz(sablon, "Fatiha Defteri", "Açıklama", amiri)
        assertTrue(com.vktx71.tefsirdefteri.kapak.GorselIsleyici.pngMi(png))
        val r = ImageIO.read(ByteArrayInputStream(png))
        val s = ImageIO.read(ByteArrayInputStream(sablon))
        assertEquals(s.width, r.width)
        assertEquals(s.height, r.height)
        // Yazı alanında koyu sepya pikseller çizilmiş olmalı
        var koyu = 0
        for (x in (r.width * 0.3).toInt() until (r.width * 0.7).toInt() step 2)
            for (y in (r.height * 0.3).toInt() until (r.height * 0.68).toInt() step 2) {
                val p = r.getRGB(x, y)
                if (((p shr 16) and 0xFF) < 100 && ((p shr 8) and 0xFF) < 80) koyu++
            }
        assertTrue(koyu > 50, "koyu piksel: $koyu")
    }

    @Test fun sablonYoksaBosKapak() {
        val png = MasaustuKapakCizici().ciz(null, "A", "", null)
        val r = ImageIO.read(ByteArrayInputStream(png))
        assertEquals(600, r.width)
        assertEquals(900, r.height)
    }

    @Test fun buyukSaydamGorselKucultulurJpegOlur() {
        val b = BufferedImage(800, 3200, BufferedImage.TYPE_INT_ARGB)
        for (x in 0 until 800 step 3) for (y in 0 until 3200 step 5) b.setRGB(x, y, (x * 31 + y * 17) or 0x40000000)
        val veri = ByteArrayOutputStream().also { ImageIO.write(b, "png", it) }.toByteArray()
        val k = MasaustuGorselIsleyici().gommeIcinHazirla(veri)!!
        assertEquals(".jpg", k.uzanti)
        assertEquals("image/jpeg", k.mime)
        val r = ImageIO.read(ByteArrayInputStream(k.bayt))
        assertEquals(1600, r.height)
        assertEquals(400, r.width)
    }

    /** Yalnız IHDR'si olan PNG: başlık [g] x [y] bildirir, piksel verisi yok. */
    private fun pngBasligi(g: Int, y: Int): ByteArray {
        val govde = java.nio.ByteBuffer.allocate(17).put("IHDR".toByteArray()).putInt(g).putInt(y)
            .put(8).put(6).put(0).put(0).put(0).array()
        val crc = java.util.zip.CRC32().apply { update(govde) }.value.toInt()
        return java.nio.ByteBuffer.allocate(8 + 4 + 17 + 4)
            .put(byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 13, 10, 26, 10))
            .putInt(13).put(govde).putInt(crc).array()
    }

    @Test fun basliktakiAsiriOlcuCozulmedenReddedilir() {
        assertNull(MasaustuGorselIsleyici().gommeIcinHazirla(pngBasligi(30_000, 30_000)))
        assertNull(MasaustuGorselIsleyici().gommeIcinHazirla(pngBasligi(10_000, 9_000)))
    }

    @Test fun genisGorselGenisliktenKucultulur() {
        val b = BufferedImage(6400, 400, BufferedImage.TYPE_INT_RGB)
        for (x in 0 until 6400 step 7) for (y in 0 until 400 step 3) b.setRGB(x, y, x * 131 + y * 7)
        val veri = ByteArrayOutputStream().also { ImageIO.write(b, "png", it) }.toByteArray()
        val k = MasaustuGorselIsleyici().gommeIcinHazirla(veri)!!
        val r = ImageIO.read(ByteArrayInputStream(k.bayt))
        assertEquals(GorselIsleyici.EN_BUYUK_GENISLIK, r.width)
        assertEquals(100, r.height)
        assertEquals("image/jpeg", k.mime)
    }

    @Test fun pngVeJpegDisiBicimJpegOlur() {
        val gif = ByteArrayOutputStream().also { ImageIO.write(BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), "gif", it) }.toByteArray()
        val k = MasaustuGorselIsleyici().gommeIcinHazirla(gif)!!
        assertEquals(".jpg", k.uzanti)
        assertTrue(GorselIsleyici.jpegMi(k.bayt))
    }

    @Test fun cozulemeyenReddedilirKucukGorselOzgunKalir() {
        val cop = byteArrayOf(1, 2, 3, 4)
        assertNull(MasaustuGorselIsleyici().gommeIcinHazirla(cop), "doğrulanmamış bayt çıktıya gitmez")
        val kucuk = BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB)
        val png = ByteArrayOutputStream().also { ImageIO.write(kucuk, "png", it) }.toByteArray()
        val k = MasaustuGorselIsleyici().gommeIcinHazirla(png)!!
        assertEquals(".png", k.uzanti)
        assertSame(png, k.bayt)
    }

    @Test fun kapakUreticiKaynaklari() {
        val u = KapakUretici(MasaustuKapakCizici(), MasaustuGorselIsleyici(), FileSystem.SYSTEM)
        val oto = u.hazirla(KapakKaynagi.Otomatik("Defter", "Açıklama"), File(kaynakKlasoru, "kapak-sablonu.jpg").readBytes(), amiri)!!
        assertEquals("image/jpeg", oto.mime)
        val dosya = File.createTempFile("kapak", ".png")
        val png = u.otomatikPng("A", "", null, amiri)
        dosya.writeBytes(png)
        assertTrue(u.hazirla(KapakKaynagi.Dosya(dosya.toOkioPath()))!!.bayt.isNotEmpty())
        assertTrue(u.hazirla(KapakKaynagi.Bayt(png))!!.bayt.isNotEmpty())
        dosya.delete()
    }

    @Test fun paketKaynaklariOkunur() = runTest {
        val y = DisaAktarmaKaynaklari.yaziTipleri()
        assertEquals(listOf("normal", "bold"), y.map { it.agirlik })
        assertTrue(y.all { it.bayt.size > 100_000 })
        assertNotNull(DisaAktarmaKaynaklari.kapakSablonu())
    }
}
