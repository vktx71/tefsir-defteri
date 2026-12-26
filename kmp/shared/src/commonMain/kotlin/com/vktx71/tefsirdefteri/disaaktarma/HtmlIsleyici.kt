package com.vktx71.tefsirdefteri.disaaktarma

import com.fleeksoft.ksoup.nodes.Document
import com.fleeksoft.ksoup.nodes.Element
import com.fleeksoft.ksoup.nodes.Node
import com.fleeksoft.ksoup.nodes.TextNode
import com.vktx71.tefsirdefteri.html.Html

/**
 * HTML temizleme ve Arapça etiketleme; masaüstü src/utils/html_processor.py
 * portu. Okuyucu, HTML/PDF ve EPUB çıktıları bunu kullanır.
 */
object HtmlIsleyici {
    /** Arapça Unicode aralığı. */
    val ARAPCA = Regex("[؀-ۿݐ-ݿﭐ-﷿ﹰ-﻿]+")

    /** Yalnız süslü parantez ve ayet numarasından oluşan paragraf. */
    private val YALNIZ_AYET_ISARETI = Regex("[\\s ﴾﴿0-9٠-٩۰-۹.,:\\-/()]*")

    /** EPUB'da içeriğiyle birlikte kaldırılan etiketler. */
    val EPUB_SILINEN = setOf(
        "script", "noscript", "style", "iframe", "svg", "math",
        "form", "select", "option", "optgroup", "input", "button", "textarea",
        "fieldset", "legend", "label", "audio", "video", "source", "canvas",
        "map", "area", "nav", "object", "embed",
        "meta", "link", "base", "frame", "frameset", "applet", "track", "portal", "template",
    )

    /** EPUB'da sarmalayıcısı kaldırılan, içeriği korunan etiketler. */
    val EPUB_SARMALAYICI = setOf("font", "center", "marquee", "blink")

    /** EPUB'da yasak öznitelikler. */
    val EPUB_YASAK_OZNITELIK = setOf(
        "align", "bgcolor", "border", "face", "size", "color", "width", "height", "valign", "background",
        "bordercolor", "cellpadding", "cellspacing", "frameborder", "marginheight", "marginwidth",
        "scrolling", "target", "language", "_lpchecked",
    )

    /** Etkin içerik taşıyabilen etiketler (okuyucu ve çıktılar). */
    val GUVENSIZ_ETIKETLER = setOf(
        "script", "noscript", "iframe", "frame", "frameset", "object", "embed", "applet", "form",
        "input", "button", "textarea", "select", "option", "base", "meta", "link", "audio", "video",
        "source", "track", "canvas", "portal", "svg", "math", "template", "style",
    )

    private val ADRES_OZNITELIKLERI = setOf("href", "src", "srcset", "action", "formaction", "data", "poster", "background", "xlink:href")
    private val ADRES_DENETIM = Regex("[\\x00-\\x20\\x7f]+")
    private val ADRES_SEMASI = Regex("^([a-z][a-z0-9+.-]*):")
    private val GUVENLI_SEMALAR = setOf("http", "https", "mailto")
    private val CSS_ADRES = Regex("url\\s*\\(|image-set\\s*\\(|\\\\", RegexOption.IGNORE_CASE)
    private val CSS_IFADE = Regex("(expression|javascript:|@import)", RegexOption.IGNORE_CASE)
    private val ARKA_PLAN_ADRESI = Regex("background(?:-image)?\\s*:\\s*url\\([^)]*\\)\\s*;?\\s*", RegexOption.IGNORE_CASE)
    private val YALNIZ_SAYI = Regex("^\\d+$")

    // ---- Ortak dolaşım yardımcıları ----

    internal fun ogeler(belge: Document, adlar: Set<String>): List<Element> =
        belge.getAllElements().filter { it.normalName() in adlar }

    internal fun metinDugumleri(kok: Element): List<TextNode> {
        val sonuc = mutableListOf<TextNode>()
        fun gez(n: Node) {
            for (c in n.childNodes().toList()) {
                when (c) {
                    is TextNode -> sonuc += c
                    is Element -> gez(c)
                    else -> {}
                }
            }
        }
        gez(kok)
        return sonuc
    }

    /** Görüntüleme ve HTML/PDF çıktısında korunan biçim öğeleri; listede olmayan öğe açılır, metni kalır. */
    val IZINLI_ETIKETLER = setOf(
        "html", "head", "body",
        "p", "br", "hr", "div", "span", "h1", "h2", "h3", "h4", "h5", "h6",
        "b", "strong", "i", "em", "u", "s", "strike", "del", "ins", "sub", "sup", "small", "big", "mark",
        "abbr", "cite", "q", "blockquote", "pre", "code", "kbd", "samp", "var", "dfn", "tt",
        "ul", "ol", "li", "dl", "dt", "dd",
        "table", "thead", "tbody", "tfoot", "tr", "td", "th", "caption", "colgroup", "col",
        "a", "img", "font", "center", "bdi", "bdo", "ruby", "rt", "rp", "wbr",
        "figure", "figcaption", "section", "article", "aside", "header", "footer", "address", "time",
    )

    /** Her öğede korunan öznitelikler; listede olmayan öznitelik silinir. */
    private val GENEL_OZNITELIKLER = setOf(
        "id", "title", "lang", "dir", "class", "style",
        "align", "valign", "bgcolor", "width", "height", "border", "cellpadding", "cellspacing", "nowrap",
    )

    /** Yalnız belirli öğelerde anlamlı öznitelikler. */
    private val OGE_OZNITELIKLERI = mapOf(
        "a" to setOf("href", "name"),
        "img" to setOf("src", "alt"),
        "font" to setOf("color", "face", "size"),
        "td" to setOf("colspan", "rowspan", "headers", "scope"),
        "th" to setOf("colspan", "rowspan", "headers", "scope", "abbr"),
        "col" to setOf("span"),
        "colgroup" to setOf("span"),
        "ol" to setOf("start", "type", "reversed"),
        "ul" to setOf("type"),
        "li" to setOf("value", "type"),
        "time" to setOf("datetime"),
    )

    /**
     * Stil özniteliğinde korunan CSS özellikleri. Konum, katman, içerik
     * üretimi, etkileşim ve dış kaynak isteyebilen özellikler listede yoktur.
     */
    private val IZINLI_CSS = setOf(
        "color", "background-color", "background",
        "font", "font-family", "font-size", "font-style", "font-weight", "font-variant",
        "text-align", "text-decoration", "text-decoration-line", "text-decoration-color", "text-decoration-style",
        "text-indent", "text-transform", "letter-spacing", "word-spacing", "line-height", "white-space",
        "direction", "unicode-bidi", "vertical-align",
        "margin", "margin-top", "margin-right", "margin-bottom", "margin-left",
        "padding", "padding-top", "padding-right", "padding-bottom", "padding-left",
        "border", "border-top", "border-right", "border-bottom", "border-left",
        "border-color", "border-style", "border-width", "border-collapse", "border-spacing",
        "width", "max-width", "min-width", "height", "max-height", "min-height",
        "list-style", "list-style-type", "list-style-position", "float", "clear", "display",
        // Kaynak çerçeve ve kutu stilleri (Python yalnız tehlikeli ifadeyi süzer; Madde 51)
        "border-radius", "box-shadow", "text-shadow", "box-sizing", "outline", "outline-color", "outline-style", "outline-width",
        "overflow", "overflow-x", "overflow-y", "overflow-wrap", "word-wrap", "word-break", "hyphens", "tab-size",
        "table-layout", "caption-side", "empty-cells", "writing-mode", "text-align-last", "text-orientation",
        "columns", "column-count", "column-gap", "column-rule", "column-width",
        "page-break-before", "page-break-after", "page-break-inside", "break-before", "break-after", "break-inside",
        "orphans", "widows",
    )

    /**
     * Kenarlık, yazı tipi ve metin ailesinin alt özellikleri (border-top-color,
     * font-feature-settings, text-underline-offset gibi) de korunur; hiçbiri
     * konum, katman ya da dış kaynak taşımaz.
     */
    private val IZINLI_CSS_ONEKLERI = listOf("border-", "font-", "text-", "margin-", "padding-", "list-style-")

    internal fun cssOzelligiIzinliMi(ozellik: String): Boolean =
        ozellik in IZINLI_CSS || IZINLI_CSS_ONEKLERI.any { o ->
            val kalan = ozellik.drop(o.length)
            ozellik.startsWith(o) && kalan.isNotEmpty() && kalan.first() in 'a'..'z' && kalan.all { c -> c in 'a'..'z' || c == '-' }
        }

    /**
     * Kaynaktan gelen HTML'i izin listesine göre arındırır. Etkin içerik
     * taşıyabilen öğeler içerikleriyle silinir, listede olmayan öğeler açılır
     * (metni kalır), listede olmayan öznitelik ve CSS özellikleri düşer;
     * tehlikeli adres şemaları ve stildeki uzak kaynaklar kaldırılır.
     * [uzakGorsellereIzin] kapalıyken uzak img etiketleri de düşer.
     */
    fun goruntulemeIcinTemizle(html: String, uzakGorsellereIzin: Boolean = false): String {
        if (html.isEmpty()) return ""
        val belge = Html.ayristir(html)
        ogeler(belge, GUVENSIZ_ETIKETLER).forEach { it.remove() }
        belge.body().getAllElements().drop(1).filter { it.normalName() !in IZINLI_ETIKETLER }.forEach { it.unwrap() }

        for (oge in belge.body().getAllElements()) {
            val ogeAdi = oge.normalName()
            val ogeyeOzgu = OGE_OZNITELIKLERI[ogeAdi].orEmpty()
            for (a in oge.attributes().asList().toList()) {
                val ad = a.key
                val kucuk = ad.lowercase()
                if (kucuk !in GENEL_OZNITELIKLER && kucuk !in ogeyeOzgu) {
                    oge.removeAttr(ad); continue
                }
                if (kucuk in ADRES_OZNITELIKLERI) {
                    val norm = ADRES_DENETIM.replace(a.value, "").lowercase()
                    val satirIciGorsel = kucuk == "src" && ogeAdi == "img" &&
                        norm.startsWith("data:image/") && !norm.startsWith("data:image/svg")
                    val sema = ADRES_SEMASI.find(norm)?.groupValues?.get(1)
                    if (sema != null && sema !in GUVENLI_SEMALAR && !satirIciGorsel) {
                        oge.removeAttr(ad); continue
                    }
                    val uzak = sema == "http" || sema == "https" ||
                        norm.startsWith("//") || norm.startsWith("\\\\") || norm.startsWith("/\\") || norm.startsWith("\\/")
                    if (uzak && !(uzakGorsellereIzin && kucuk == "src" && ogeAdi == "img")) {
                        oge.removeAttr(ad); continue
                    }
                }
                if (kucuk == "style") {
                    val stil = stiliSuz(a.value)
                    if (stil.isEmpty()) oge.removeAttr(ad) else if (stil != a.value) oge.attr(ad, stil)
                }
            }
        }

        if (!uzakGorsellereIzin) {
            for (img in ogeler(belge, setOf("img"))) {
                val norm = ADRES_DENETIM.replace(img.attr("src"), "").lowercase()
                if (!(norm.startsWith("data:image/") && !norm.startsWith("data:image/svg"))) img.remove()
            }
        }
        return Html.govde(belge)
    }

    /**
     * Satır içi stili izinli CSS özelliklerine indirger. Adres, ifade ya da
     * kaçış dizisi taşıyan bildirim tümüyle düşer.
     */
    internal fun stiliSuz(stil: String): String {
        if (CSS_ADRES.containsMatchIn(stil) || CSS_IFADE.containsMatchIn(stil)) {
            // Tek bir kötü bildirim bütün stili düşürür; parçalı ayrıştırmaya güvenilmez
            return ""
        }
        return stil.split(';').mapNotNull { bildirim ->
            val iki = bildirim.indexOf(':')
            if (iki <= 0) return@mapNotNull null
            val ozellik = bildirim.substring(0, iki).trim().lowercase()
            val deger = bildirim.substring(iki + 1).trim()
            if (!cssOzelligiIzinliMi(ozellik) || deger.isEmpty()) null else "$ozellik: $deger"
        }.joinToString("; ")
    }

    /**
     * Bölüm içeriğindeki id ve name değerlerini [onEk] ile yeniden adlandırır,
     * aynı bölüme giden "#ad" bağlantılarını birlikte dönüştürür. Bölüm
     * içinde karşılığı olmayan yerel bağlantı açılır (metni kalır). Böylece
     * farklı kaynakların aynı kimlikleri ve üretilen bölüm çapaları çakışmaz.
     */
    fun kimlikleriOnEkle(html: String, onEk: String): String {
        if (html.isEmpty()) return ""
        val belge = Html.ayristir(html)
        val tum = belge.body().getAllElements().drop(1)
        val adlar = mutableSetOf<String>()
        for (oge in tum) {
            for (k in listOf("id", "name")) {
                if (!oge.hasAttr(k)) continue
                val deger = oge.attr(k).trim()
                if (deger.isEmpty()) {
                    oge.removeAttr(k); continue
                }
                adlar += deger
                oge.attr(k, onEk + deger)
            }
        }
        for (a in tum.filter { it.normalName() == "a" && it.hasAttr("href") }) {
            val href = a.attr("href").trim()
            if (!href.startsWith("#")) continue
            val hedef = href.substring(1)
            if (hedef in adlar) a.attr("href", "#$onEk$hedef") else a.removeAttr("href")
        }
        return Html.govde(belge)
    }

    /**
     * Dışa aktarma için ayet numarası işaretlerini temizler: baştaki yalnız
     * sayı taşıyan h3 ve yalnız süslü parantezli ayet numarası paragrafı.
     */
    fun ayetIsaretleriniTemizle(html: String): String {
        if (html.isEmpty()) return ""
        val belge = Html.ayristir(html)
        ogeler(belge, setOf("h3")).firstOrNull()?.let { h3 ->
            if (YALNIZ_SAYI.matches(h3.text().trim())) h3.remove()
        }
        for (p in ogeler(belge, setOf("p"))) {
            val metin = p.wholeText()
            if (('﴾' in metin || '﴿' in metin) && YALNIZ_AYET_ISARETI.matches(metin)) p.remove()
        }
        return Html.govde(belge)
    }

    /** Arapça metin parçalarını <span lang="ar" dir="rtl"> ile sarar (ekran okuyucu için). */
    fun arapcayiSar(html: String): String {
        val belge = Html.ayristir(html)
        for (tn in metinDugumleri(belge.body())) {
            val ebeveyn = tn.parent() as? Element
            if (ebeveyn != null && (ebeveyn.normalName() == "script" || ebeveyn.normalName() == "style")) continue
            if (ebeveyn != null && ebeveyn.attr("lang") == "ar") continue
            val metin = tn.getWholeText()
            if (!ARAPCA.containsMatchIn(metin)) continue
            var son = 0
            for (m in ARAPCA.findAll(metin)) {
                if (m.range.first > son) tn.before(TextNode(metin.substring(son, m.range.first)))
                val span = belge.createElement("span")
                span.attr("lang", "ar")
                span.attr("dir", "rtl")
                span.appendChild(TextNode(m.value))
                tn.before(span)
                son = m.range.last + 1
            }
            if (son < metin.length) tn.before(TextNode(metin.substring(son)))
            tn.remove()
        }
        return Html.govde(belge)
    }

    private const val LAT = "a-zA-ZğüşıöçĞÜŞİÖÇâîûÂÎÛ"
    private const val AR = "؀-ۿݐ-ݿﭐ-﷿ﹰ-﻿"
    private val LRM = Regex("(?<=[$LAT])‎(?![$AR])|(?<![$AR])‎(?=[$LAT])")
    private val RLM = Regex("(?<=[$LAT])‏(?![$AR])|(?<![$AR])‏(?=[$LAT])")
    private val BOZUK_HARFLER = listOf(
        'ِ' to "ö", 'ً' to "ğ",
        'ف' to "İ", 'ا' to "ç", 'آ' to "Â", 'ق' to "Ş", 'ـ' to "ü", 'ض' to "Ö",
    ).map { (c, h) -> Regex("$c(?=[$LAT])") to h }

    /**
     * Windows-1254 / 1256 karışmasından doğan bozuk Türkçe harfleri düzeltir
     * (tefsirsitesi.com). Ayrıntı masaüstü fix_encoding_artifacts belgesinde.
     */
    fun kodlamaBozukluklariniDuzelt(html: String): String {
        if (html.isEmpty()) return html
        var s = LRM.replace(html, "ı")
        s = RLM.replace(s, "ş")
        s = s.replace("﻿", "")
        for ((desen, harf) in BOZUK_HARFLER) s = desen.replace(s, harf)
        return s
    }

    /** Düzeltme yalnız Türkçe ya da dili bilinmeyen içeriğe uygulanır. */
    fun dileGoreKodlamaDuzelt(html: String, dil: String?): String {
        val kod = (dil ?: "").trim().lowercase().split("-")[0]
        return if (kod == "" || kod == "tr") kodlamaBozukluklariniDuzelt(html) else html
    }

    /**
     * EPUB doğrulaması için temizlik: tehlikeli etiketler, sunum etiketleri,
     * bağlantılar, görseller, liste içi geçersiz çocuklar, yasak öznitelikler,
     * id ve stil içindeki adresler. Ardından satır içi biçim okuyuculara
     * uyarlanır ([EpubBicimi]); [govdeBoyutuPt] verilmezse bu parçadan bulunur.
     */
    fun epubIcinTemizle(html: String, govdeBoyutuPt: Double? = null): String {
        if (html.isEmpty()) return ""
        val belge = Html.ayristir(html)
        ogeler(belge, EPUB_SILINEN).forEach { it.remove() }
        val govdePt = govdeBoyutuPt ?: EpubBicimi.govdeBoyutuPt(belge.body())
        EpubBicimi.eskiBicimiCevir(belge.body())
        ogeler(belge, EPUB_SARMALAYICI).forEach { it.unwrap() }
        ogeler(belge, setOf("a")).forEach { it.unwrap() }
        ogeler(belge, setOf("img")).forEach { it.remove() }
        for (liste in ogeler(belge, setOf("ul", "ol"))) {
            for (c in liste.childNodes().toList()) {
                if (c is Element && c.normalName() != "li") c.remove()
                else if (c is TextNode && c.getWholeText().isNotBlank()) c.remove()
            }
        }
        for (oge in belge.body().getAllElements()) {
            for (a in oge.attributes().asList().toList()) {
                val k = a.key.lowercase()
                if (k in EPUB_YASAK_OZNITELIK || a.key == "id" || k.startsWith("_") || k.startsWith("on") ||
                    k in ADRES_OZNITELIKLERI || k == "ping"
                ) oge.removeAttr(a.key)
            }
            if (oge.hasAttr("style")) {
                val ilk = oge.attr("style")
                var stil = ilk
                if ("url(" in stil.lowercase()) stil = ARKA_PLAN_ADRESI.replace(stil, "")
                if (CSS_ADRES.containsMatchIn(stil) || CSS_IFADE.containsMatchIn(stil)) {
                    oge.removeAttr("style"); continue
                }
                if (stil != ilk) {
                    if (stil.isNotBlank()) oge.attr("style", stil.trim()) else oge.removeAttr("style")
                }
            }
        }
        EpubBicimi.stilleriDuzenle(belge.body(), govdePt)
        return Html.govde(belge)
    }

    /**
     * Büyük HTML'i mobil okuyucular için parçalara böler. Bölme noktası
     * çocuk düğümlerdir, paragraf bölünmez. Büyük bir kapsayıcıya inildiğinde
     * onun açılış etiketi (dir="rtl", lang) her parçada yeniden açılır.
     * [enKucuk] altındaki parça öncekine eklenir.
     */
    fun buyukHtmliBol(html: String, enBuyuk: Int = 69300, enKucuk: Int = 1000): List<String> {
        if (html.isEmpty()) return listOf("")
        if (html.length <= enBuyuk) return listOf(html)
        val belge = Html.ayristir(html)
        val kap: Element = belge.body()

        fun sarmalayici(e: Element): Pair<String, String> {
            val kabuk = e.shallowClone().outerHtml()
            val kapanis = "</${e.tagName()}>"
            return if (kabuk.endsWith(kapanis)) kabuk.dropLast(kapanis.length) to kapanis else kabuk to ""
        }

        fun dugumleriBol(dugumler: List<Node>, acilis: String = "", kapanis: String = ""): List<String> {
            val parcalar = mutableListOf<String>()
            for (d in dugumler) {
                val s = d.outerHtml()
                if (s.length > enBuyuk && d is Element && d.normalName() != "p" && d.childNodeSize() > 0) {
                    val (ia, ik) = sarmalayici(d)
                    parcalar += dugumleriBol(d.childNodes().toList(), ia, ik)
                } else {
                    parcalar += s
                }
            }
            val sinir = maxOf(1, enBuyuk - acilis.length - kapanis.length)
            val obekler = mutableListOf<String>()
            val simdiki = StringBuilder()
            var boyut = 0
            var dolu = false
            for (p in parcalar) {
                if (boyut + p.length > sinir && dolu) {
                    obekler += acilis + simdiki + kapanis
                    simdiki.clear(); boyut = 0; dolu = false
                }
                simdiki.append(p); boyut += p.length; dolu = true
            }
            if (dolu) obekler += acilis + simdiki + kapanis
            return obekler
        }

        var parcalar = dugumleriBol(kap.childNodes().toList())
        if (parcalar.size > 1) {
            val birlesik = mutableListOf(parcalar[0])
            for (p in parcalar.drop(1)) {
                if (p.length < enKucuk) birlesik[birlesik.lastIndex] = birlesik.last() + p else birlesik += p
            }
            parcalar = birlesik
        }
        parcalar = parcalar.filter { it.isNotBlank() }
        return parcalar.ifEmpty { listOf(html) }
    }
}

/** Dil kodu yardımcıları; masaüstü text_utils. */
object DilBilgisi {
    /** Sağdan sola yazılan diller. */
    val SAGDAN_SOLA = setOf("ar", "ur", "fa", "ps", "ckb", "sd", "ug")

    /** Küçük harfli, boşluksuz dil kodu ("AR-sa" → "ar-sa"); boşsa "". */
    fun kod(dil: String?): String = (dil ?: "").trim().lowercase()

    fun sagdanSolaMi(kod: String?): Boolean = kod(kod).substringBefore('-') in SAGDAN_SOLA

    /**
     * Dışa aktarılan bölüm kabının lang ve dir öznitelikleri. Bölüm dili
     * belgenin diliyle aynıysa ya da boşsa boş metin; aksi halde lang ve
     * yön belge yönünden farklıysa dir eklenir.
     */
    fun bolumOznitelikleri(dil: String?, belgeDili: String = "tr"): String {
        val k = kod(dil)
        if (k.isEmpty() || k == kod(belgeDili)) return ""
        val rtl = sagdanSolaMi(k)
        val yon = when {
            rtl -> " dir=\"rtl\""
            sagdanSolaMi(belgeDili) -> " dir=\"ltr\""
            else -> ""
        }
        return " lang=\"$k\"$yon"
    }
}
