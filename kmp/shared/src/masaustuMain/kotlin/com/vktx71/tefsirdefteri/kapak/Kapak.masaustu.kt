package com.vktx71.tefsirdefteri.kapak

import com.vktx71.tefsirdefteri.disaaktarma.KapakGorseli
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.font.FontRenderContext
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
                val kutu = font.createGlyphVector(g.fontRenderContext, s.metin).visualBounds
                // Mürekkep kutusunun sol üstü (x, y) olacak biçimde taban çizgisi
                g.drawString(s.metin, (s.x - kutu.x).toFloat(), (s.y - kutu.y).toFloat())
            }
        } finally {
            g.dispose()
        }
        val cikti = ByteArrayOutputStream()
        ImageIO.write(resim, "png", cikti)
        return cikti.toByteArray()
    }

    private class AwtOlcer(private val taban: Font, private val frc: FontRenderContext) : YaziOlcer {
        private fun kutu(metin: String, boyut: Int) = taban.deriveFont(boyut.toFloat()).createGlyphVector(frc, metin).visualBounds
        override fun genislik(metin: String, boyut: Int): Float = kutu(metin, boyut).width.toFloat()
        override fun yukseklik(metin: String, boyut: Int): Float = kutu(metin, boyut).height.toFloat()
    }
}

/** ImageIO ile kapak küçültme ve JPEG'e çevirme. */
class MasaustuGorselIsleyici : GorselIsleyici {
    override fun gommeIcinHazirla(veri: ByteArray): KapakGorseli {
        val ozgun = GorselIsleyici.ozgun(veri)
        return try {
            val resim = ImageIO.read(ByteArrayInputStream(veri)) ?: return ozgun
            var g = resim.width
            var y = resim.height
            if (y > GorselIsleyici.EN_BUYUK_YUKSEKLIK) {
                g = maxOf(1, Math.round(resim.width.toDouble() * GorselIsleyici.EN_BUYUK_YUKSEKLIK / resim.height).toInt())
                y = GorselIsleyici.EN_BUYUK_YUKSEKLIK
            }
            val rgb = BufferedImage(g, y, BufferedImage.TYPE_INT_RGB)
            val c: Graphics2D = rgb.createGraphics()
            c.color = Color.WHITE
            c.fillRect(0, 0, g, y)
            c.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            c.drawImage(resim, 0, 0, g, y, null)
            c.dispose()
            val cikti = ByteArrayOutputStream()
            val yazici = ImageIO.getImageWritersByFormatName("jpeg").next()
            val p = yazici.defaultWriteParam
            p.compressionMode = ImageWriteParam.MODE_EXPLICIT
            p.compressionQuality = GorselIsleyici.JPEG_KALITESI / 100f
            ImageIO.createImageOutputStream(cikti).use { akis ->
                yazici.output = akis
                yazici.write(null, IIOImage(rgb, null, null), p)
            }
            yazici.dispose()
            val jpeg = cikti.toByteArray()
            if (jpeg.size >= veri.size) ozgun else KapakGorseli(jpeg, ".jpg", "image/jpeg")
        } catch (_: Exception) {
            ozgun
        }
    }
}
