package com.vktx71.tefsirdefteri.disaaktarma

import com.fleeksoft.ksoup.nodes.Element
import com.fleeksoft.ksoup.nodes.Node
import com.fleeksoft.ksoup.nodes.TextNode
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Kaynak sitelerin satır içi biçimini EPUB okuyucularına uyarlar: yazı
 * boyutu ve satır yüksekliği okuyucunun seçimine bırakılır, mutlak
 * boşluklar em'e iner, yazı tipi ailesi ve zemin rengi düşer, anlam taşıyan
 * yazı renkleri hem açık hem koyu zeminde okunacak ara parlaklığa çekilir.
 * Yalnız EPUB çıktısı kullanır; HTML, PDF ve uygulama içi okuma etkilenmez.
 */
internal object EpubBicimi {
    data class Rgb(val r: Int, val g: Int, val b: Int) {
        fun hex(): String = "#" + listOf(r, g, b).joinToString("") { it.toString(16).padStart(2, '0') }
    }

    val BEYAZ = Rgb(255, 255, 255)
    val SIYAH = Rgb(0, 0, 0)

    /** Hem beyaz hem siyah zeminde 4.5:1 veren göreli parlaklık hedefi. */
    const val HEDEF_PARLAKLIK = 0.18

    /** Hedefe çekilemeyen renk için yedek gri (beyazda 4.54, siyahta 4.63). */
    val YEDEK_GRI = Rgb(0x76, 0x76, 0x76)

    private const val EN_KUCUK_ORAN = 0.8
    private const val EN_BUYUK_ORAN = 1.8
    private const val VARSAYILAN_GOVDE_PT = 12.0

    // ---- Renk ----

    private fun kanal(c: Int): Double {
        val s = c / 255.0
        return if (s <= 0.04045) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
    }

    fun goreliParlaklik(c: Rgb): Double = 0.2126 * kanal(c.r) + 0.7152 * kanal(c.g) + 0.0722 * kanal(c.b)

    fun karsitlik(a: Rgb, b: Rgb): Double {
        val la = goreliParlaklik(a)
        val lb = goreliParlaklik(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun hsl(c: Rgb): Pair<Double, Double> {
        val r = c.r / 255.0; val g = c.g / 255.0; val b = c.b / 255.0
        val mx = max(r, max(g, b)); val mn = min(r, min(g, b))
        val l = (mx + mn) / 2
        if (mx == mn) return 0.0 to 0.0
        val d = mx - mn
        val s = if (l > 0.5) d / (2 - mx - mn) else d / (mx + mn)
        val h = when (mx) {
            r -> ((g - b) / d + (if (g < b) 6 else 0))
            g -> ((b - r) / d + 2)
            else -> ((r - g) / d + 4)
        } / 6
        return h to s
    }

    private fun hslRgb(h: Double, s: Double, l: Double): Rgb {
        if (s == 0.0) { val v = (l * 255).roundToInt(); return Rgb(v, v, v) }
        val q = if (l < 0.5) l * (1 + s) else l + s - l * s
        val p = 2 * l - q
        fun ton(t0: Double): Int {
            var t = t0
            if (t < 0) t += 1.0
            if (t > 1) t -= 1.0
            val v = when {
                t < 1.0 / 6 -> p + (q - p) * 6 * t
                t < 0.5 -> q
                t < 2.0 / 3 -> p + (q - p) * (2.0 / 3 - t) * 6
                else -> p
            }
            return (v * 255).roundToInt().coerceIn(0, 255)
        }
        return Rgb(ton(h + 1.0 / 3), ton(h), ton(h - 1.0 / 3))
    }

    /** Tonu ve doygunluğu koruyup göreli parlaklığı [HEDEF_PARLAKLIK] yapar. */
    fun araParlakligaCek(c: Rgb): Rgb {
        val (h, s) = hsl(c)
        var en = YEDEK_GRI
        var enFark = Double.MAX_VALUE
        for (i in 0..1000) {
            val aday = hslRgb(h, s, i / 1000.0)
            val fark = abs(goreliParlaklik(aday) - HEDEF_PARLAKLIK)
            if (fark < enFark) { en = aday; enFark = fark }
        }
        return if (karsitlik(en, BEYAZ) >= 4.5 && karsitlik(en, SIYAH) >= 4.5) en else YEDEK_GRI
    }

    private fun onaltilik(s: String): Int? = s.toIntOrNull(16)

    private fun rgbBileseni(s: String): Int? {
        val t = s.trim()
        return if (t.endsWith("%")) t.dropLast(1).toDoubleOrNull()?.let { (it * 2.55).roundToInt().coerceIn(0, 255) }
        else t.toDoubleOrNull()?.roundToInt()?.coerceIn(0, 255)
    }

    /** Adlı renk, #rgb(a), #rrggbb(aa) ve rgb()/rgba() biçimlerini çözer; anlaşılmazsa null. */
    fun renkAyristir(deger: String): Rgb? {
        val v = deger.trim().lowercase()
        if (v.startsWith("#")) {
            val h = v.drop(1)
            return when (h.length) {
                3, 4 -> {
                    val r = onaltilik("${h[0]}${h[0]}") ?: return null
                    val g = onaltilik("${h[1]}${h[1]}") ?: return null
                    val b = onaltilik("${h[2]}${h[2]}") ?: return null
                    Rgb(r, g, b)
                }
                6, 8 -> Rgb(onaltilik(h.substring(0, 2)) ?: return null, onaltilik(h.substring(2, 4)) ?: return null, onaltilik(h.substring(4, 6)) ?: return null)
                else -> null
            }
        }
        if (v.startsWith("rgb")) {
            val ic = v.substringAfter('(', "").substringBefore(')', "")
            val parcalar = ic.substringBefore('/').split(',', ' ').filter { it.isNotBlank() }
            if (parcalar.size < 3) return null
            return Rgb(rgbBileseni(parcalar[0]) ?: return null, rgbBileseni(parcalar[1]) ?: return null, rgbBileseni(parcalar[2]) ?: return null)
        }
        // Eski "#" ön eksiz onaltılık (bgcolor="FF33CC" gibi)
        if (v.length == 6 && v.all { it in '0'..'9' || it in 'a'..'f' } && v !in ADLI_RENKLER) return renkAyristir("#$v")
        return ADLI_RENKLER[v]?.let { renkAyristir("#$it") }
    }

    private fun renkli(c: Rgb): Int = max(c.r, max(c.g, c.b)) - min(c.r, min(c.g, c.b))

    /**
     * Yazı rengini uyarlar: siyaha ya da beyaza yakın nötr renk null döner
     * (okuyucunun rengi geçer); öteki renkler tonu korunarak ara parlaklığa
     * çekilir. Çözülemeyen değer de null döner; koyu temada bilinmeyen renk
     * bırakılmaz.
     */
    fun yaziRengi(deger: String): String? {
        val v = deger.trim().lowercase()
        if (v == "inherit" || v == "currentcolor") return v
        val c = renkAyristir(v) ?: return null
        val l = goreliParlaklik(c)
        if (renkli(c) < 48 && (l < 0.05 || l > 0.6)) return null
        return araParlakligaCek(c).hex()
    }

    // ---- Uzunluk ----

    private val UZUNLUK = Regex("^([+-]?(?:\\d+\\.?\\d*|\\.\\d+))(pt|px|cm|mm|in|pc|q|em|rem|%|ex|ch)?$")

    private val MUTLAK_BIRIM = mapOf(
        "pt" to 1.0, "px" to 0.75, "cm" to 72 / 2.54, "mm" to 72 / 25.4, "in" to 72.0, "pc" to 12.0, "q" to 72 / 101.6,
    )

    /** CSS anahtar sözcük boyutları (px, sonra pt'ye çevrilir). */
    private val ANAHTAR_BOYUT = mapOf(
        "xx-small" to 9.0, "x-small" to 10.0, "small" to 13.0, "medium" to 16.0, "large" to 18.0,
        "x-large" to 24.0, "xx-large" to 32.0, "xxx-large" to 48.0,
    ).mapValues { it.value * 0.75 }

    /** <font size> değerlerinin CSS karşılığı (px). */
    private val FONT_SIZE_PX = listOf(10, 13, 16, 18, 24, 32, 48)

    fun fontSizeOzniteligi(deger: String): String? {
        val v = deger.trim()
        val n = v.toIntOrNull() ?: return null
        val sira = (if (v.startsWith("+") || v.startsWith("-")) 3 + n else n).coerceIn(1, 7)
        return "${FONT_SIZE_PX[sira - 1]}px"
    }

    private fun mutlakPt(v: String): Double? {
        val d = v.trim().lowercase()
        ANAHTAR_BOYUT[d]?.let { return it }
        val m = UZUNLUK.find(d) ?: return null
        val birim = m.groupValues[2]
        return MUTLAK_BIRIM[birim]?.let { m.groupValues[1].toDouble() * it }
    }

    /** Göreli boyut çarpanı; "rem" ikinci değerle işaretlenir. */
    private fun goreliCarpan(v: String): Pair<Double, Boolean>? {
        val d = v.trim().lowercase()
        if (d == "larger") return 1.2 to false
        if (d == "smaller") return 0.83 to false
        val m = UZUNLUK.find(d) ?: return null
        val sayi = m.groupValues[1].toDouble()
        return when (m.groupValues[2]) {
            "em" -> sayi to false
            "%" -> sayi / 100 to false
            "ex", "ch" -> sayi / 2 to false
            "rem" -> sayi to true
            else -> null
        }
    }

    fun sayi(x: Double): String {
        val y = (x * 100).roundToInt() / 100.0
        return if (y == y.toLong().toDouble()) y.toLong().toString() else y.toString()
    }

    /** margin, padding ve text-indent parçası; null ise bildirim düşer. */
    private fun bosluk(parca: String, govdePt: Double, enAz: Double, enCok: Double): String? {
        val d = parca.trim().lowercase()
        if (d == "auto" || d == "inherit" || d == "initial" || d == "0") return d
        mutlakPt(d)?.let { pt -> return sayi((pt / govdePt).coerceIn(enAz, enCok)) .let { if (it == "0") "0" else "${it}em" } }
        val m = UZUNLUK.find(d) ?: return null
        val n = m.groupValues[1].toDouble()
        return when (m.groupValues[2]) {
            "em", "rem" -> sayi(n.coerceIn(enAz, enCok)) + "em"
            "%" -> sayi(n.coerceIn(enAz * 5, enCok * 5)) + "%"
            "" -> if (n == 0.0) "0" else null
            else -> null
        }
    }

    private fun satirYuksekligi(v: String): String? {
        val d = v.trim().lowercase()
        if (d == "normal" || d == "inherit") return d
        val m = UZUNLUK.find(d) ?: return null
        val n = m.groupValues[1].toDouble()
        return when (m.groupValues[2]) {
            "", "em" -> if (n in 1.0..3.0) d else null
            "%" -> if (n in 100.0..300.0) d else null
            else -> null
        }
    }

    // ---- Bildirim ayrıştırma ----

    /** Parantez ve tırnak dışındaki boşluklardan böler. */
    private fun parcala(v: String): List<String> {
        val sonuc = mutableListOf<String>()
        val sb = StringBuilder()
        var derinlik = 0
        var tirnak: Char? = null
        for (c in v) {
            when {
                tirnak != null -> { sb.append(c); if (c == tirnak) tirnak = null }
                c == '"' || c == '\'' -> { tirnak = c; sb.append(c) }
                c == '(' -> { derinlik++; sb.append(c) }
                c == ')' -> { derinlik--; sb.append(c) }
                c.isWhitespace() && derinlik == 0 -> { if (sb.isNotEmpty()) { sonuc += sb.toString(); sb.clear() } }
                else -> sb.append(c)
            }
        }
        if (sb.isNotEmpty()) sonuc += sb.toString()
        return sonuc
    }

    fun bildirimler(stil: String): List<Pair<String, String>> = stil.split(';').mapNotNull { b ->
        val i = b.indexOf(':')
        if (i <= 0) null else {
            val oz = b.substring(0, i).trim().lowercase()
            val deger = b.substring(i + 1).trim().replace(Regex("\\s*!important$", RegexOption.IGNORE_CASE), "")
            if (oz.isEmpty() || deger.isEmpty()) null else oz to deger
        }
    }

    private val SISTEM_YAZI = setOf("caption", "icon", "menu", "message-box", "small-caption", "status-bar", "inherit", "initial", "unset")
    private val YAZI_BOYUTU_BICIMI = Regex("^([^/]+)(?:/(.+))?$")

    private fun boyutBelirteciMi(t: String): Boolean {
        val boyut = t.substringBefore('/').lowercase()
        return boyut in ANAHTAR_BOYUT || boyut == "larger" || boyut == "smaller" ||
            (UZUNLUK.find(boyut)?.groupValues?.get(2)?.isNotEmpty() == true)
    }

    /** "font" kısaltmasını aile dışındaki uzun bildirimlere açar. */
    private fun fontAc(deger: String): List<Pair<String, String>> {
        val parcalar = parcala(deger)
        if (parcalar.size == 1 && parcalar[0].lowercase() in SISTEM_YAZI) return emptyList()
        val i = parcalar.indexOfFirst { boyutBelirteciMi(it) }
        if (i < 0) return emptyList()
        val sonuc = mutableListOf<Pair<String, String>>()
        for (t in parcalar.subList(0, i).map { it.lowercase() }) {
            when {
                t == "italic" || t == "oblique" -> sonuc += "font-style" to t
                t == "small-caps" -> sonuc += "font-variant" to t
                t == "bold" || t == "bolder" || t == "lighter" || (t.toIntOrNull() ?: 0) in 100..900 -> sonuc += "font-weight" to t
            }
        }
        val m = YAZI_BOYUTU_BICIMI.find(parcalar[i])!!
        sonuc += "font-size" to m.groupValues[1]
        if (m.groupValues[2].isNotEmpty()) sonuc += "line-height" to m.groupValues[2]
        return sonuc
    }

    /** Sınırlanmış göreli boyut: gövdeye oran. */
    private fun sinirla(x: Double) = x.coerceIn(EN_KUCUK_ORAN, EN_BUYUK_ORAN)

    /** Bildirimin öğeye uyguladığı gövdeye oranlı boyut; boyut yoksa null. */
    private fun hedefOran(deger: String, ust: Double, govdePt: Double): Double? {
        val d = deger.trim().lowercase()
        if (d == "inherit") return ust
        mutlakPt(d)?.let { pt ->
            val o = pt / govdePt
            return if (abs(o - 1) < 0.06) 1.0 else sinirla(o)
        }
        goreliCarpan(d)?.let { (c, kok) -> return sinirla(if (kok) c else ust * c) }
        return null
    }

    private val KENARLIK = setOf("border", "border-top", "border-right", "border-bottom", "border-left", "outline")
    private val BOSLUK = Regex("^(margin|padding)(-(top|right|bottom|left))?$")
    private val GENISLIK_YUKSEKLIK = setOf("width", "min-width", "max-width", "height", "min-height", "max-height")

    /**
     * Bir öğenin satır içi stilini düzenler. [ust] öğenin üst öğesinin gövdeye
     * oranlı yazı boyutudur; dönüşte yeni stil (boşsa null) ve bu öğenin
     * oranı gelir. Böylece iç içe öğelerde oranlar çarpılıp büyümez.
     */
    fun stiliDuzenle(stil: String, ust: Double, govdePt: Double): Pair<String?, Double> {
        val acik = bildirimler(stil).flatMap { (oz, d) -> if (oz == "font") fontAc(d) else listOf(oz to d) }
        var oran = ust
        val sonuc = mutableListOf<Pair<String, String>>()
        for ((oz, d) in acik) {
            val yeni: String? = when {
                oz == "font-family" -> null
                oz == "font-size" -> hedefOran(d, ust, govdePt)?.let { o ->
                    oran = o
                    val goreli = o / ust
                    if (abs(goreli - 1) < 0.03) null else sayi(goreli) + "em"
                }
                oz == "line-height" -> satirYuksekligi(d)
                oz == "color" -> yaziRengi(d)
                oz == "background" || oz == "background-color" || oz == "background-image" -> null
                oz == "white-space" -> when (d.lowercase()) { "nowrap" -> null; "pre" -> "pre-wrap"; else -> d }
                oz in GENISLIK_YUKSEKLIK -> {
                    val m = UZUNLUK.find(d.lowercase())
                    if (oz.endsWith("width") && m != null && m.groupValues[2] == "%" && m.groupValues[1].toDouble() <= 100) d else null
                }
                oz == "text-indent" -> parcala(d).singleOrNull()?.let { bosluk(it, govdePt, -2.0, 2.0) }
                BOSLUK.matches(oz) -> {
                    val enAz = if (oz.startsWith("padding")) 0.0 else -0.5
                    val p = parcala(d).map { bosluk(it, govdePt, enAz, 2.0) }
                    if (p.isEmpty() || p.size > 4 || p.any { it == null }) null else p.joinToString(" ")
                }
                oz in KENARLIK || (oz.startsWith("border") && oz.endsWith("color")) -> parcala(d).joinToString(" ") { t ->
                    renkAyristir(t)?.let { araParlakligaCek(it).hex() } ?: t
                }
                else -> d
            }
            if (yeni != null) sonuc += oz to yeni
        }
        return (if (sonuc.isEmpty()) null else sonuc.joinToString("; ") { "${it.first}: ${it.second}" }) to oran
    }

    // ---- Gövde boyutu ----

    private fun mutlakBoyutu(e: Element): Double? {
        if (e.normalName() == "font" && e.hasAttr("size")) fontSizeOzniteligi(e.attr("size"))?.let { mutlakPt(it) }?.let { return it }
        if (!e.hasAttr("style")) return null
        var boyut: Double? = null
        for ((oz, d) in bildirimler(e.attr("style"))) {
            val aday = when (oz) {
                "font-size" -> d
                "font" -> fontAc(d).firstOrNull { it.first == "font-size" }?.second
                else -> null
            } ?: continue
            boyut = mutlakPt(aday) ?: boyut
        }
        return boyut
    }

    /**
     * Metnin en çok yazıldığı mutlak yazı boyutu (pt); bölümün gövde boyutu
     * sayılır. Mutlak boyutlu metin yoksa null.
     */
    fun govdeBoyutuPt(kok: Element): Double? {
        val sayac = mutableMapOf<Double, Int>()
        fun gez(n: Node, boyut: Double?) {
            when (n) {
                is TextNode -> if (boyut != null) {
                    val uzunluk = n.getWholeText().count { !it.isWhitespace() }
                    if (uzunluk > 0) {
                        val k = (boyut * 2).roundToInt() / 2.0
                        sayac[k] = (sayac[k] ?: 0) + uzunluk
                    }
                }
                is Element -> {
                    val b = mutlakBoyutu(n) ?: boyut
                    n.childNodes().forEach { gez(it, b) }
                }
                else -> {}
            }
        }
        gez(kok, null)
        return sayac.maxByOrNull { it.value }?.key
    }

    // ---- Uygulama ----

    private val BLOK = setOf(
        "p", "div", "table", "ul", "ol", "li", "dl", "h1", "h2", "h3", "h4", "h5", "h6", "blockquote",
        "pre", "hr", "center", "section", "article", "header", "footer", "aside", "figure", "address",
    )
    private val HIZALANAN = setOf("p", "div", "h1", "h2", "h3", "h4", "h5", "h6", "td", "th", "tr")
    private val HIZA = setOf("left", "right", "center", "justify")

    private fun stileOnEkle(e: Element, onEk: List<String>) {
        if (onEk.isEmpty()) return
        val eski = e.attr("style").trim().trimEnd(';')
        e.attr("style", (onEk + listOfNotNull(eski.ifEmpty { null })).joinToString("; "))
    }

    /**
     * Eski biçim etiket ve özniteliklerini stile çevirir: <font size/color>
     * span ya da div olur, <center> ortalı div olur, align özniteliği
     * text-align olur. Yüzü (face) ve zemin rengi (bgcolor) bırakılmaz.
     * Öznitelik silme adımından önce çağrılır.
     */
    fun eskiBicimiCevir(kok: Element) {
        for (e in kok.getAllElements().toList()) {
            when (e.normalName()) {
                "font" -> {
                    val ek = listOfNotNull(
                        e.attr("size").takeIf { it.isNotBlank() }?.let { fontSizeOzniteligi(it) }?.let { "font-size: $it" },
                        e.attr("color").takeIf { it.isNotBlank() }?.let { "color: ${it.trim()}" },
                    )
                    stileOnEkle(e, ek)
                    if (e.attr("style").isBlank()) { e.unwrap(); continue }
                    val blokVar = e.getAllElements().drop(1).any { it.normalName() in BLOK }
                    for (a in e.attributes().asList().toList()) if (a.key.lowercase() != "style" && a.key.lowercase() != "lang" && a.key.lowercase() != "dir") e.removeAttr(a.key)
                    e.tagName(if (blokVar) "div" else "span")
                }
                "center" -> { e.tagName("div"); stileOnEkle(e, listOf("text-align: center")) }
                in HIZALANAN -> {
                    val hiza = e.attr("align").trim().lowercase()
                    if (hiza in HIZA) stileOnEkle(e, listOf("text-align: $hiza"))
                }
            }
        }
    }

    /** Ağacı yukarıdan aşağı dolaşıp her stili [stiliDuzenle] ile uyarlar. */
    fun stilleriDuzenle(kok: Element, govdePt: Double?) {
        val govde = govdePt ?: VARSAYILAN_GOVDE_PT
        fun gez(e: Element, ust: Double) {
            var oran = ust
            if (e.hasAttr("style")) {
                val (yeni, o) = stiliDuzenle(e.attr("style"), ust, govde)
                oran = o
                if (yeni == null) e.removeAttr("style") else e.attr("style", yeni)
            }
            e.children().forEach { gez(it, oran) }
        }
        gez(kok, 1.0)
    }

    private val ADLI_RENKLER: Map<String, String> = (
        "aliceblue f0f8ff antiquewhite faebd7 aqua 00ffff aquamarine 7fffd4 azure f0ffff beige f5f5dc bisque ffe4c4 " +
            "black 000000 blanchedalmond ffebcd blue 0000ff blueviolet 8a2be2 brown a52a2a burlywood deb887 cadetblue 5f9ea0 " +
            "chartreuse 7fff00 chocolate d2691e coral ff7f50 cornflowerblue 6495ed cornsilk fff8dc crimson dc143c cyan 00ffff " +
            "darkblue 00008b darkcyan 008b8b darkgoldenrod b8860b darkgray a9a9a9 darkgrey a9a9a9 darkgreen 006400 darkkhaki bdb76b " +
            "darkmagenta 8b008b darkolivegreen 556b2f darkorange ff8c00 darkorchid 9932cc darkred 8b0000 darksalmon e9967a " +
            "darkseagreen 8fbc8f darkslateblue 483d8b darkslategray 2f4f4f darkslategrey 2f4f4f darkturquoise 00ced1 darkviolet 9400d3 " +
            "deeppink ff1493 deepskyblue 00bfff dimgray 696969 dimgrey 696969 dodgerblue 1e90ff firebrick b22222 floralwhite fffaf0 " +
            "forestgreen 228b22 fuchsia ff00ff gainsboro dcdcdc ghostwhite f8f8ff gold ffd700 goldenrod daa520 gray 808080 grey 808080 " +
            "green 008000 greenyellow adff2f honeydew f0fff0 hotpink ff69b4 indianred cd5c5c indigo 4b0082 ivory fffff0 khaki f0e68c " +
            "lavender e6e6fa lavenderblush fff0f5 lawngreen 7cfc00 lemonchiffon fffacd lightblue add8e6 lightcoral f08080 lightcyan e0ffff " +
            "lightgoldenrodyellow fafad2 lightgray d3d3d3 lightgrey d3d3d3 lightgreen 90ee90 lightpink ffb6c1 lightsalmon ffa07a " +
            "lightseagreen 20b2aa lightskyblue 87cefa lightslategray 778899 lightslategrey 778899 lightsteelblue b0c4de lightyellow ffffe0 " +
            "lime 00ff00 limegreen 32cd32 linen faf0e6 magenta ff00ff maroon 800000 mediumaquamarine 66cdaa mediumblue 0000cd " +
            "mediumorchid ba55d3 mediumpurple 9370db mediumseagreen 3cb371 mediumslateblue 7b68ee mediumspringgreen 00fa9a " +
            "mediumturquoise 48d1cc mediumvioletred c71585 midnightblue 191970 mintcream f5fffa mistyrose ffe4e1 moccasin ffe4b5 " +
            "navajowhite ffdead navy 000080 oldlace fdf5e6 olive 808000 olivedrab 6b8e23 orange ffa500 orangered ff4500 orchid da70d6 " +
            "palegoldenrod eee8aa palegreen 98fb98 paleturquoise afeeee palevioletred db7093 papayawhip ffefd5 peachpuff ffdab9 " +
            "peru cd853f pink ffc0cb plum dda0dd powderblue b0e0e6 purple 800080 rebeccapurple 663399 red ff0000 rosybrown bc8f8f " +
            "royalblue 4169e1 saddlebrown 8b4513 salmon fa8072 sandybrown f4a460 seagreen 2e8b57 seashell fff5ee sienna a0522d " +
            "silver c0c0c0 skyblue 87ceeb slateblue 6a5acd slategray 708090 slategrey 708090 snow fffafa springgreen 00ff7f " +
            "steelblue 4682b4 tan d2b48c teal 008080 thistle d8bfd8 tomato ff6347 turquoise 40e0d0 violet ee82ee wheat f5deb3 " +
            "white ffffff whitesmoke f5f5f5 yellow ffff00 yellowgreen 9acd32 windowtext 000000 window ffffff buttontext 000000 canvastext 000000"
        ).split(' ').chunked(2).associate { it[0] to it[1] }
}
