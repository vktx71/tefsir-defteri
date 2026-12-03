package com.vktx71.tefsirdefteri.renk

import com.fleeksoft.ksoup.nodes.DataNode
import com.vktx71.tefsirdefteri.html.Html
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

/**
 * Koyu temada HTML içeriğindeki renkleri ayarlar; masaüstü
 * src/utils/color_adjuster.py birebir portu.
 *
 * HLS renk uzayında parlaklık (L) özelliğin türüne göre iki yönde
 * sıkıştırılır:
 * - Yazı renkleri (color, border-color vb.) [minL, 1] aralığına açılır:
 *   yeniL = minL + L * (1 - minL). Siyah açık griye döner, beyaz kalır.
 * - Zemin renkleri (background*, bgcolor) [0, maxZeminL] aralığına
 *   koyulaşır: yeniL = L * maxZeminL.
 *
 * Böylece kaynaktaki koyu yazılar koyu zeminde kaybolmaz, açık zeminler
 * açılmış yazıyı yutmaz. Renk içermeyen bildirimlere dokunulmaz.
 */
object KontrastKoruma {
    /** Okuma ekranı (masaüstü reader_panel.py) koyu tema değerleri. */
    const val OKUMA_EN_AZ_YAZI_L = 0.65
    const val OKUMA_EN_COK_ZEMIN_L = 0.25

    /** Koyu PDF (masaüstü pdf_exporter.py) değerleri. */
    const val PDF_EN_AZ_YAZI_L = 0.70
    const val PDF_EN_COK_ZEMIN_L = 0.22

    /** Masaüstü adjust_html_colors varsayılanları. */
    const val VARSAYILAN_EN_AZ_YAZI_L = 0.20
    const val VARSAYILAN_EN_COK_ZEMIN_L = 0.30

    /** Okuma ekranı koyu temada kullanılır. */
    fun okumaIcin(html: String): String = duzelt(html, OKUMA_EN_AZ_YAZI_L, OKUMA_EN_COK_ZEMIN_L)

    /** Koyu PDF için. */
    fun koyuPdfIcin(html: String): String = duzelt(html, PDF_EN_AZ_YAZI_L, PDF_EN_COK_ZEMIN_L)

    // CSS bildirimi: "özellik: değer" (değer ; ya da blok sınırına kadar)
    private val BILDIRIM = Regex("([-a-zA-Z]+)(\\s*:\\s*)([^;{}]+)")

    /** CSS isimli renkleri (148). */
    val ISIMLI_RENKLER: Map<String, Int> = mapOf(
        "aliceblue" to 0xf0f8ff, "antiquewhite" to 0xfaebd7, "aqua" to 0x00ffff,
        "aquamarine" to 0x7fffd4, "azure" to 0xf0ffff, "beige" to 0xf5f5dc,
        "bisque" to 0xffe4c4, "black" to 0x000000, "blanchedalmond" to 0xffebcd,
        "blue" to 0x0000ff, "blueviolet" to 0x8a2be2, "brown" to 0xa52a2a,
        "burlywood" to 0xdeb887, "cadetblue" to 0x5f9ea0, "chartreuse" to 0x7fff00,
        "chocolate" to 0xd2691e, "coral" to 0xff7f50, "cornflowerblue" to 0x6495ed,
        "cornsilk" to 0xfff8dc, "crimson" to 0xdc143c, "cyan" to 0x00ffff,
        "darkblue" to 0x00008b, "darkcyan" to 0x008b8b, "darkgoldenrod" to 0xb8860b,
        "darkgray" to 0xa9a9a9, "darkgrey" to 0xa9a9a9, "darkgreen" to 0x006400,
        "darkkhaki" to 0xbdb76b, "darkmagenta" to 0x8b008b, "darkolivegreen" to 0x556b2f,
        "darkorange" to 0xff8c00, "darkorchid" to 0x9932cc, "darkred" to 0x8b0000,
        "darksalmon" to 0xe9967a, "darkseagreen" to 0x8fbc8f, "darkslateblue" to 0x483d8b,
        "darkslategray" to 0x2f4f4f, "darkslategrey" to 0x2f4f4f, "darkturquoise" to 0x00ced1,
        "darkviolet" to 0x9400d3, "deeppink" to 0xff1493, "deepskyblue" to 0x00bfff,
        "dimgray" to 0x696969, "dimgrey" to 0x696969, "dodgerblue" to 0x1e90ff,
        "firebrick" to 0xb22222, "floralwhite" to 0xfffaf0, "forestgreen" to 0x228b22,
        "fuchsia" to 0xff00ff, "gainsboro" to 0xdcdcdc, "ghostwhite" to 0xf8f8ff,
        "gold" to 0xffd700, "goldenrod" to 0xdaa520, "gray" to 0x808080,
        "grey" to 0x808080, "green" to 0x008000, "greenyellow" to 0xadff2f,
        "honeydew" to 0xf0fff0, "hotpink" to 0xff69b4, "indianred" to 0xcd5c5c,
        "indigo" to 0x4b0082, "ivory" to 0xfffff0, "khaki" to 0xf0e68c,
        "lavender" to 0xe6e6fa, "lavenderblush" to 0xfff0f5, "lawngreen" to 0x7cfc00,
        "lemonchiffon" to 0xfffacd, "lightblue" to 0xadd8e6, "lightcoral" to 0xf08080,
        "lightcyan" to 0xe0ffff, "lightgoldenrodyellow" to 0xfafad2, "lightgray" to 0xd3d3d3,
        "lightgrey" to 0xd3d3d3, "lightgreen" to 0x90ee90, "lightpink" to 0xffb6c1,
        "lightsalmon" to 0xffa07a, "lightseagreen" to 0x20b2aa, "lightskyblue" to 0x87cefa,
        "lightslategray" to 0x778899, "lightslategrey" to 0x778899, "lightsteelblue" to 0xb0c4de,
        "lightyellow" to 0xffffe0, "lime" to 0x00ff00, "limegreen" to 0x32cd32,
        "linen" to 0xfaf0e6, "magenta" to 0xff00ff, "maroon" to 0x800000,
        "mediumaquamarine" to 0x66cdaa, "mediumblue" to 0x0000cd, "mediumorchid" to 0xba55d3,
        "mediumpurple" to 0x9370db, "mediumseagreen" to 0x3cb371, "mediumslateblue" to 0x7b68ee,
        "mediumspringgreen" to 0x00fa9a, "mediumturquoise" to 0x48d1cc, "mediumvioletred" to 0xc71585,
        "midnightblue" to 0x191970, "mintcream" to 0xf5fffa, "mistyrose" to 0xffe4e1,
        "moccasin" to 0xffe4b5, "navajowhite" to 0xffdead, "navy" to 0x000080,
        "oldlace" to 0xfdf5e6, "olive" to 0x808000, "olivedrab" to 0x6b8e23,
        "orange" to 0xffa500, "orangered" to 0xff4500, "orchid" to 0xda70d6,
        "palegoldenrod" to 0xeee8aa, "palegreen" to 0x98fb98, "paleturquoise" to 0xafeeee,
        "palevioletred" to 0xdb7093, "papayawhip" to 0xffefd5, "peachpuff" to 0xffdab9,
        "peru" to 0xcd853f, "pink" to 0xffc0cb, "plum" to 0xdda0dd,
        "powderblue" to 0xb0e0e6, "purple" to 0x800080, "rebeccapurple" to 0x663399,
        "red" to 0xff0000, "rosybrown" to 0xbc8f8f, "royalblue" to 0x4169e1,
        "saddlebrown" to 0x8b4513, "salmon" to 0xfa8072, "sandybrown" to 0xf4a460,
        "seagreen" to 0x2e8b57, "seashell" to 0xfff5ee, "sienna" to 0xa0522d,
        "silver" to 0xc0c0c0, "skyblue" to 0x87ceeb, "slateblue" to 0x6a5acd,
        "slategray" to 0x708090, "slategrey" to 0x708090, "snow" to 0xfffafa,
        "springgreen" to 0x00ff7f, "steelblue" to 0x4682b4, "tan" to 0xd2b48c,
        "teal" to 0x008080, "thistle" to 0xd8bfd8, "tomato" to 0xff6347,
        "turquoise" to 0x40e0d0, "violet" to 0xee82ee, "wheat" to 0xf5deb3,
        "white" to 0xffffff, "whitesmoke" to 0xf5f5f5, "yellow" to 0xffff00,
        "yellowgreen" to 0x9acd32,
    )

    private fun yaziL(l: Double, minL: Double): Double = minL + l * (1.0 - minL)
    private fun zeminL(l: Double, maxL: Double): Double = l * maxL

    private fun iki(n: Int): String = n.toString(16).padStart(2, '0')

    /** Desteklenmeyen yazı rengi yerine: üst öğenin (sonunda temanın) okunur yazı rengi. */
    const val DESTEKLENMEYEN_YAZI_YERINE = "currentcolor"

    /** Desteklenmeyen zemin rengi yerine: temanın koyu sayfa zemini görünür. */
    const val DESTEKLENMEYEN_ZEMIN_YERINE = "transparent"

    /** Yalnız renk alan özellikler; bunlarda var(...) de bilinmeyen renk sayılır. */
    private val SAF_RENK_OZELLIKLERI = setOf("color", "background-color")

    private fun alfaYaz(a: Double): String {
        val v = round(a.coerceIn(0.0, 1.0) * 1000) / 1000
        return if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()
    }

    private fun renkAyarla(renk: CssRengi, alfaMetni: String?, sinir: Double, zemin: Boolean): String {
        val (h, l, s) = Hls.rgbdenHls(renk.kirmizi / 255.0, renk.yesil / 255.0, renk.mavi / 255.0)
        val yeniL = if (zemin) zeminL(l, sinir) else yaziL(l, sinir)
        val (nr, ng, nb) = Hls.hlsdenRgb(h, yeniL, s)
        // Python round yarıyı çifte yuvarlar; kotlin.math.round da öyle
        val rr = round(nr * 255).toInt().coerceIn(0, 255)
        val gg = round(ng * 255).toInt().coerceIn(0, 255)
        val bb = round(nb * 255).toInt().coerceIn(0, 255)
        return when {
            alfaMetni != null -> "rgba($rr,$gg,$bb,$alfaMetni)"
            renk.alfaVar -> "rgba($rr,$gg,$bb,${alfaYaz(renk.alfa)})"
            else -> "#${iki(rr)}${iki(gg)}${iki(bb)}"
        }
    }

    /**
     * Bir CSS değerindeki renkleri ayarlar: hex (alfalı dahil), rgb()/hsl()
     * (eski ve yeni sözdizimi) ve isimli renkler. Çözülemeyen renk
     * (lab(), color-mix(), bozuk rgb() gibi) okunabilir tema rengine
     * döner: yazıda [DESTEKLENMEYEN_YAZI_YERINE], zeminde
     * [DESTEKLENMEYEN_ZEMIN_YERINE]. [safRenk] açıksa (color,
     * background-color) değeri bilinmeyen var(...) de böyle döner.
     */
    fun degerAyarla(deger: String, sinir: Double, zemin: Boolean, safRenk: Boolean = false): String =
        CssRenk.degistir(deger) { b ->
            when (b) {
                is RenkBelirteci.Renk -> renkAyarla(b.renk, b.alfaMetni, sinir, zemin)
                is RenkBelirteci.Desteklenmeyen -> if (zemin) DESTEKLENMEYEN_ZEMIN_YERINE else DESTEKLENMEYEN_YAZI_YERINE
                is RenkBelirteci.Degisken ->
                    if (!safRenk) null else if (zemin) DESTEKLENMEYEN_ZEMIN_YERINE else DESTEKLENMEYEN_YAZI_YERINE
            }
        }

    /**
     * CSS metnindeki renkleri özellik türüne göre ayarlar. background*
     * koyulaşır; color, border*, outline*, text-decoration*,
     * column-rule*, caret-color, text-shadow, box-shadow açılır.
     */
    fun cssAyarla(css: String, minL: Double, maxZeminL: Double): String =
        BILDIRIM.replace(css) { m ->
            val ozellik = m.groupValues[1].lowercase()
            val deger = m.groupValues[3]
            val zemin = ozellik.startsWith("background")
            val yazi = ozellik == "color" ||
                listOf("border", "outline", "text-decoration", "column-rule").any { ozellik.startsWith(it) } ||
                ozellik in setOf("caret-color", "text-shadow", "box-shadow")
            if (!zemin && !yazi) return@replace m.value
            val yeni = degerAyarla(deger, if (zemin) maxZeminL else minL, zemin, safRenk = ozellik in SAF_RENK_OZELLIKLERI)
            if (yeni == deger) m.value else m.groupValues[1] + m.groupValues[2] + yeni
        }

    /** Eski color= / bgcolor= değeri: isimli, #'li ya da tarayıcıların kabul ettiği #'siz 6 haneli hex. */
    private fun eskiOznitelikRengi(deger: String): CssRengi? {
        val d = deger.trim()
        CssRenk.ayristir(d)?.let { return it }
        if (d.length == 6 && d.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return CssRenk.ayristir("#$d")
        return null
    }

    /**
     * HTML içindeki <style> bloklarını, satır içi style özelliklerini ve
     * eski color= / bgcolor= özniteliklerini ayarlar. Gövde içeriği
     * döner; başa taşınmış <style> blokları önde kalır. Çözülemeyen eski
     * renk özniteliği silinir; metin tema rengiyle, zemin tema zeminiyle
     * görünür.
     */
    fun duzelt(
        html: String,
        enAzYaziL: Double = VARSAYILAN_EN_AZ_YAZI_L,
        enCokZeminL: Double = VARSAYILAN_EN_COK_ZEMIN_L,
    ): String {
        if (html.isEmpty() || enAzYaziL <= 0) return html
        val belge = Html.ayristir(html)

        for (stil in belge.select("style")) {
            val veri = stil.data()
            if (veri.isEmpty()) continue
            stil.empty()
            stil.appendChild(DataNode(cssAyarla(veri, enAzYaziL, enCokZeminL)))
        }
        for (e in belge.select("[style]")) {
            val eski = e.attr("style")
            val yeni = cssAyarla(eski, enAzYaziL, enCokZeminL)
            if (yeni != eski) e.attr("style", yeni)
        }
        for ((oznitelik, zemin) in listOf("color" to false, "bgcolor" to true)) {
            val sinir = if (zemin) enCokZeminL else enAzYaziL
            for (e in belge.select("[$oznitelik]")) {
                val renk = eskiOznitelikRengi(e.attr(oznitelik))
                if (renk == null) e.removeAttr(oznitelik)
                else e.attr(oznitelik, renkAyarla(renk, null, sinir, zemin))
            }
        }

        val sb = StringBuilder()
        belge.head().select("style").forEach { sb.append(it.outerHtml()) }
        sb.append(belge.body().html())
        return sb.toString()
    }
}

/** Python colorsys HLS dönüşümleri (aynı kayan nokta adımlarıyla). */
internal object Hls {
    private const val BIR_UCTE = 1.0 / 3.0
    private const val BIR_ALTIDA = 1.0 / 6.0
    private const val IKI_UCTE = 2.0 / 3.0

    fun rgbdenHls(r: Double, g: Double, b: Double): Triple<Double, Double, Double> {
        val maxc = max(r, max(g, b))
        val minc = min(r, min(g, b))
        val toplam = maxc + minc
        val aralik = maxc - minc
        val l = toplam / 2.0
        if (minc == maxc) return Triple(0.0, l, 0.0)
        val s = if (l <= 0.5) aralik / toplam else aralik / (2.0 - maxc - minc)
        val rc = (maxc - r) / aralik
        val gc = (maxc - g) / aralik
        val bc = (maxc - b) / aralik
        var h = when {
            r == maxc -> bc - gc
            g == maxc -> 2.0 + rc - bc
            else -> 4.0 + gc - rc
        }
        h = (h / 6.0).mod(1.0)
        return Triple(h, l, s)
    }

    fun hlsdenRgb(h: Double, l: Double, s: Double): Triple<Double, Double, Double> {
        if (s == 0.0) return Triple(l, l, l)
        val m2 = if (l <= 0.5) l * (1.0 + s) else l + s - (l * s)
        val m1 = 2.0 * l - m2
        return Triple(v(m1, m2, h + BIR_UCTE), v(m1, m2, h), v(m1, m2, h - BIR_UCTE))
    }

    private fun v(m1: Double, m2: Double, ton: Double): Double {
        val h = ton.mod(1.0)
        if (h < BIR_ALTIDA) return m1 + (m2 - m1) * h * 6.0
        if (h < 0.5) return m2
        if (h < IKI_UCTE) return m1 + (m2 - m1) * (IKI_UCTE - h) * 6.0
        return m1
    }
}
