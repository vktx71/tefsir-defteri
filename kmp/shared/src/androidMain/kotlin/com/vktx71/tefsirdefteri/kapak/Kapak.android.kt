package com.vktx71.tefsirdefteri.kapak

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import com.vktx71.tefsirdefteri.disaaktarma.KapakGorseli
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Android kapak çizimi (Bitmap, Canvas, Paint). Typeface baytlardan
 * doğrudan kurulamadığı için (API 26) yazı tipi [geciciKlasor] altına
 * bir kez yazılır.
 */
class AndroidKapakCizici(private val geciciKlasor: File) : KapakCizici {
    private fun yaziTipi(bayt: ByteArray?): Typeface {
        if (bayt == null) return Typeface.SERIF
        return runCatching {
            geciciKlasor.mkdirs()
            val dosya = File(geciciKlasor, "kapak-yazitipi-${bayt.contentHashCode().toUInt()}.ttf")
            if (!dosya.isFile || dosya.length() != bayt.size.toLong()) dosya.writeBytes(bayt)
            Typeface.createFromFile(dosya)
        }.getOrDefault(Typeface.SERIF)
    }

    override fun ciz(sablon: ByteArray?, ad: String, aciklama: String, yaziTipi: ByteArray?): ByteArray {
        val okunan = sablon?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size) }.getOrNull() }
        val resim = okunan?.copy(Bitmap.Config.ARGB_8888, true)
            ?: Bitmap.createBitmap(KapakDuzeni.BOS_GENISLIK, KapakDuzeni.BOS_YUKSEKLIK, Bitmap.Config.ARGB_8888)
                .apply { eraseColor(KapakDuzeni.BOS_ZEMIN) }
        okunan?.takeIf { it !== resim }?.recycle()
        val kalem = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = yaziTipi(yaziTipi)
            color = KapakDuzeni.YAZI_RENGI
        }
        val kutu = Rect()
        val olcer = object : YaziOlcer {
            private fun olc(metin: String, boyut: Int): Rect {
                kalem.textSize = boyut.toFloat()
                kalem.getTextBounds(metin, 0, metin.length, kutu)
                return kutu
            }
            override fun genislik(metin: String, boyut: Int): Float = olc(metin, boyut).width().toFloat()
            override fun yukseklik(metin: String, boyut: Int): Float = olc(metin, boyut).height().toFloat()
        }
        val yerlesim = KapakDuzeni.yerlestir(resim.width, resim.height, ad, aciklama, olcer)
        val tuval = Canvas(resim)
        kalem.textSize = yerlesim.boyut.toFloat()
        for (s in yerlesim.satirlar) {
            kalem.getTextBounds(s.metin, 0, s.metin.length, kutu)
            // Mürekkep kutusunun sol üstü (x, y) olacak biçimde taban çizgisi
            tuval.drawText(s.metin, (s.x - kutu.left).toFloat(), (s.y - kutu.top).toFloat(), kalem)
        }
        val cikti = ByteArrayOutputStream()
        resim.compress(Bitmap.CompressFormat.PNG, 100, cikti)
        resim.recycle()
        return cikti.toByteArray()
    }
}

/**
 * BitmapFactory ile kapak hazırlama. Önce yalnız başlık okunur; ölçüsü
 * sınırı aşan ya da çözülemeyen görsel reddedilir. Kabul edilen görsel
 * örneklenerek çözülür, böylece piksel belleği hedef ölçünün birkaç
 * katıyla sınırlı kalır.
 */
class AndroidGorselIsleyici : GorselIsleyici {
    override fun gommeIcinHazirla(veri: ByteArray): KapakGorseli? {
        var resim: Bitmap? = null
        var zemin: Bitmap? = null
        return try {
            val baslik = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(veri, 0, veri.size, baslik)
            val gg = baslik.outWidth
            val gy = baslik.outHeight
            if (!GorselIsleyici.olculerGecerliMi(gg, gy)) return null
            val (g, y) = GorselIsleyici.hedefOlcu(gg, gy)
            val secenek = BitmapFactory.Options().apply {
                inSampleSize = GorselIsleyici.ornekleme(gg, gy)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            resim = BitmapFactory.decodeByteArray(veri, 0, veri.size, secenek) ?: return null
            zemin = Bitmap.createBitmap(g, y, Bitmap.Config.ARGB_8888)
            val tuval = Canvas(zemin)
            tuval.drawColor(Color.WHITE)
            tuval.drawBitmap(resim, null, Rect(0, 0, g, y), Paint(Paint.FILTER_BITMAP_FLAG))
            val cikti = ByteArrayOutputStream()
            if (!zemin.compress(Bitmap.CompressFormat.JPEG, GorselIsleyici.JPEG_KALITESI, cikti)) return null
            GorselIsleyici.sonucSec(veri, kucultuldu = g != gg || y != gy, jpeg = cikti.toByteArray())
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        } finally {
            resim?.recycle()
            zemin?.recycle()
        }
    }
}
