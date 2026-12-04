package com.vktx71.tefsirdefteri.kapak

import com.vktx71.tefsirdefteri.disaaktarma.KapakGorseli
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.font.FontRenderContext
import java.awt.font.TextLayout
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam

/** AWT ile kapak çizimi (masaüstü hedefi ve testler). */
class MasaustuKapakCizici : KapakCizici {
    override fun ciz(sablon: ByteArray?, ad: String, aciklama: String, yaziTipi: ByteArray?): ByteArray {
        val okunan = sablon?.let { runCatching { ImageIO.read(ByteArrayInputStream(it)) }.getOrNull() }
        val resim = BufferedImage(
            okunan?.width ?: KapakDuzeni.BOS_GENISLIK,
            okunan?.height ?: KapakDuzeni.BOS_YUKSEKLIK,
            BufferedImage.TYPE_INT_ARGB,
        )
        val g = resim.createGraphics()
        try {
            if (okunan != null) g.drawImage(okunan, 0, 0, null)
            else {
                g.color = Color(KapakDuzeni.BOS_ZEMIN, true)
                g.fillRect(0, 0, resim.width, resim.height)
            }
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            val taban = yaziTipi?.let { runCatching { Font.createFont(Font.TRUETYPE_FONT, ByteArrayInputStream(it)) }.getOrNull() }
                ?: Font(Font.SERIF, Font.PLAIN, 12)
            val olcer = AwtOlcer(taban, g.fontRenderContext)
            val yerlesim = KapakDuzeni.yerlestir(resim.width, resim.height, ad, aciklama, olcer)
            val font = taban.deriveFont(yerlesim.boyut.toFloat())
            g.font = font
            g.color = Color(KapakDuzeni.YAZI_RENGI, true)
            for (s in yerlesim.satirlar) {
                if (s.metin.isEmpty()) continue
                // TextLayout çift yönlü sıralamayı ve OpenType (GSUB/GPOS) şekillendirmeyi
                // HarfBuzz ile yapar: Arapça harfler bitişir, harekeler yerine oturur
                val duzen = TextLayout(s.metin, font, g.fontRenderContext)
                val kutu = duzen.bounds
                // Mürekkep kutusunun sol üstü (x, y) olacak biçimde taban çizgisi
                duzen.draw(g, (s.x - kutu.x).toFloat(), (s.y - kutu.y).toFloat())
            }
        } finally {
            g.dispose()
        }
        val cikti = ByteArrayOutputStream()
        ImageIO.write(resim, "png", cikti)
        return cikti.toByteArray()
    }

    private class AwtOlcer(private val taban: Font, private val frc: FontRenderContext) : YaziOlcer {
        private fun kutu(metin: String, boyut: Int): java.awt.geom.Rectangle2D =
            if (metin.isEmpty()) java.awt.geom.Rectangle2D.Float() else TextLayout(metin, taban.deriveFont(boyut.toFloat()), frc).bounds
        override fun genislik(metin: String, boyut: Int): Float = kutu(metin, boyut).width.toFloat()
        override fun yukseklik(metin: String, boyut: Int): Float = kutu(metin, boyut).height.toFloat()
    }
}

/**
 * ImageIO ile kapak hazırlama. Boyutlar okuyucunun başlığından alınır;
 * sınırı aşan ya da çözülemeyen görsel reddedilir, kabul edilen görsel
 * alt örneklenerek okunur.
 */
class MasaustuGorselIsleyici : GorselIsleyici {
    override fun gommeIcinHazirla(veri: ByteArray): KapakGorseli? = try {
        hazirla(veri)
    } catch (_: Exception) {
        null
    } catch (_: OutOfMemoryError) {
        null
    }

    private fun hazirla(veri: ByteArray): KapakGorseli? {
        val resim = ImageIO.createImageInputStream(ByteArrayInputStream(veri))?.use { girdi ->
            val okuyucu = ImageIO.getImageReaders(girdi).asSequence().firstOrNull() ?: return null
            try {
                okuyucu.input = girdi
                val gg = okuyucu.getWidth(0)
                val gy = okuyucu.getHeight(0)
                if (!GorselIsleyici.olculerGecerliMi(gg, gy)) return null
                val s = GorselIsleyici.ornekleme(gg, gy)
                val p = okuyucu.defaultReadParam.apply { setSourceSubsampling(s, s, 0, 0) }
                Triple(okuyucu.read(0, p), gg, gy)
            } finally {
                okuyucu.dispose()
            }
        } ?: return null
        val (okunan, gg, gy) = resim
        val (g, y) = GorselIsleyici.hedefOlcu(gg, gy)
        val rgb = BufferedImage(g, y, BufferedImage.TYPE_INT_RGB)
        val c: Graphics2D = rgb.createGraphics()
        try {
            c.color = Color.WHITE
            c.fillRect(0, 0, g, y)
            c.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            c.drawImage(okunan, 0, 0, g, y, null)
        } finally {
            c.dispose()
        }
        val cikti = ByteArrayOutputStream()
        val yazici = ImageIO.getImageWritersByFormatName("jpeg").next()
        try {
            val p = yazici.defaultWriteParam
            p.compressionMode = ImageWriteParam.MODE_EXPLICIT
            p.compressionQuality = GorselIsleyici.JPEG_KALITESI / 100f
            ImageIO.createImageOutputStream(cikti).use { akis ->
                yazici.output = akis
                yazici.write(null, IIOImage(rgb, null, null), p)
            }
        } finally {
            yazici.dispose()
        }
        return GorselIsleyici.sonucSec(veri, kucultuldu = g != gg || y != gy, jpeg = cikti.toByteArray())
    }
}
