package com.vktx71.tefsirdefteri.masaustu

import com.vktx71.tefsirdefteri.uygulama.PencereKaydi
import java.awt.GraphicsEnvironment
import java.awt.Toolkit

/** Bir ekranın kullanılabilir çalışma alanı (görev çubuğu ve yapışık paneller dışı), AWT mantıksal pikseli (dp). */
data class EkranAlani(val x: Int, val y: Int, val genislik: Int, val yukseklik: Int) {
    val sag: Int get() = x + genislik
    val alt: Int get() = y + yukseklik
    fun icerir(px: Int, py: Int): Boolean = px in x until sag && py in y until alt
}

/**
 * Pencerenin açılış konumu ve boyutu. Saf işlevdir; ekran listesi dışarıdan
 * verilir ve birim testle sınanır.
 *
 * İlk açılışta pencere 1280x820'yi ve ekranın çalışma alanının %90'ını
 * aşmaz, ortalanır (1280x720 dizüstü ekranlarında da başlık çubuğu ve alt
 * kenar görünür kalır). Çalışma alanı 820'den kısa ekranlarda ilk açılış
 * büyütülmüştür. Kayıtlı durum varsa pencerenin ortasını içeren
 * ekrana, yoksa (ekran sökülmüş) birincil ekrana uydurulur: boyut çalışma
 * alanını aşmaz, pencere alanın tamamen içinde kalır.
 */
object PencereYerlesimi {
    const val VARSAYILAN_GENISLIK = 1280
    const val VARSAYILAN_YUKSEKLIK = 820
    const val EN_COK_ORAN = 0.9
    const val EN_KUCUK_GENISLIK = 640
    const val EN_KUCUK_YUKSEKLIK = 480

    /** [alanlar] ilk öğesi birincil ekrandır; liste boşsa varsayılan boyut döner. */
    fun hesapla(alanlar: List<EkranAlani>, kayit: PencereKaydi?): PencereKaydi {
        val birincil = alanlar.firstOrNull()
            ?: return kayit ?: PencereKaydi(0, 0, VARSAYILAN_GENISLIK, VARSAYILAN_YUKSEKLIK)
        if (kayit == null) {
            val g = minOf(VARSAYILAN_GENISLIK, (birincil.genislik * EN_COK_ORAN).toInt())
            val y = minOf(VARSAYILAN_YUKSEKLIK, (birincil.yukseklik * EN_COK_ORAN).toInt())
            // Çalışma alanı varsayılan yükseklikten kısaysa (1280x720 dizüstü) pencere büyütülmüş açılır:
            // %90'lık pencerede başlık ve alt düğme şeritleri içeriği (Gözat, Paylaş/Kapat) örtüyordu.
            // Kayan boyut yine %90'dır; büyütme kaldırılınca pencere ekrana sığar.
            val kucukEkran = birincil.yukseklik < VARSAYILAN_YUKSEKLIK
            return PencereKaydi(birincil.x + (birincil.genislik - g) / 2, birincil.y + (birincil.yukseklik - y) / 2, g, y, buyutulmus = kucukEkran)
        }
        val hedef = alanlar.firstOrNull { it.icerir(kayit.x + kayit.genislik / 2, kayit.y + kayit.yukseklik / 2) } ?: birincil
        val g = kayit.genislik.coerceIn(minOf(EN_KUCUK_GENISLIK, hedef.genislik), hedef.genislik)
        val y = kayit.yukseklik.coerceIn(minOf(EN_KUCUK_YUKSEKLIK, hedef.yukseklik), hedef.yukseklik)
        return PencereKaydi(
            x = kayit.x.coerceIn(hedef.x, hedef.sag - g),
            y = kayit.y.coerceIn(hedef.y, hedef.alt - y),
            genislik = g,
            yukseklik = y,
            buyutulmus = kayit.buyutulmus,
        )
    }

    /** Bağlı ekranların çalışma alanları, birincil ekran başta. Grafik ortamı yoksa boş. */
    fun ekranAlanlari(): List<EkranAlani> = runCatching {
        val ge = GraphicsEnvironment.getLocalGraphicsEnvironment()
        if (GraphicsEnvironment.isHeadless()) return emptyList()
        val tk = Toolkit.getDefaultToolkit()
        val birincil = ge.defaultScreenDevice
        (listOf(birincil) + ge.screenDevices.filter { it != birincil }).map { d ->
            val gc = d.defaultConfiguration
            val b = gc.bounds
            val i = tk.getScreenInsets(gc)
            EkranAlani(b.x + i.left, b.y + i.top, b.width - i.left - i.right, b.height - i.top - i.bottom)
        }.filter { it.genislik > 0 && it.yukseklik > 0 }
    }.getOrDefault(emptyList())
}
