package com.vktx71.tefsirdefteri.okuma

import com.fleeksoft.ksoup.nodes.Element
import com.fleeksoft.ksoup.nodes.Node
import com.fleeksoft.ksoup.nodes.TextNode
import com.vktx71.tefsirdefteri.disaaktarma.ArapcaCeviriYazi
import com.vktx71.tefsirdefteri.disaaktarma.DilBilgisi
import com.vktx71.tefsirdefteri.disaaktarma.HtmlIsleyici
import com.vktx71.tefsirdefteri.html.Html
import com.vktx71.tefsirdefteri.renk.CssRenk
import com.vktx71.tefsirdefteri.renk.KontrastKoruma

/** Satır içi biçimli metin parçası. [renk] 0xRRGGBB, yoksa tema rengi kullanılır. */
data class OkumaParcasi(
    val metin: String,
    val kalin: Boolean = false,
    val egik: Boolean = false,
    val altiCizili: Boolean = false,
    val renk: Int? = null,
    val arapca: Boolean = false,
)

enum class BlokTuru { PARAGRAF, BASLIK, ALINTI, LISTE }

data class OkumaBlogu(val parcalar: List<OkumaParcasi>, val tur: BlokTuru, val sagdanSola: Boolean) {
    val duzMetin: String get() = parcalar.joinToString("") { it.metin }
}

/**
 * Tefsir HTML'ini okuma ekranının yerli Compose metnine çevirir.
 *
 * Koyu temada önce masaüstü okuma ekranının kontrast düzeltmesi
 * ([KontrastKoruma.okumaIcin]) uygulanır; böylece kaynaktaki koyu yazı
 * renkleri koyu zeminde kaybolmaz. Zemin renkleri bilerek alınmaz,
 * okuma zemini her zaman temanın yüzey rengidir.
 *
 * Arapça harf dizileri [OkumaParcasi.arapca] ile işaretlenir (ekran
 * Amiri yazı tipini verir). Harflerinin çoğu Arapça olan blok sağdan
 * sola, öteki bloklar tefsirin diline göre dizilir.
 */
object OkumaBicimleyici {
    private val BLOKLAR = setOf(
        "p", "div", "section", "article", "blockquote", "li", "ul", "ol", "tr", "table", "tbody",
        "h1", "h2", "h3", "h4", "h5", "h6", "center", "hr", "dd", "dt", "dl", "pre", "header", "footer",
    )
    private val BASLIKLAR = setOf("h1", "h2", "h3", "h4", "h5", "h6")
    private val ATLANAN = setOf("script", "style", "head", "noscript", "template", "svg")
    private val BOSLUK = Regex("\\s+")
    private val HARF = Regex("\\p{L}")
    private val STIL_RENK = Regex("(?:^|;)\\s*color\\s*:\\s*([^;]+)", RegexOption.IGNORE_CASE)
    private val KALIN_ETIKETLER = setOf("b", "strong")
    private val EGIK_ETIKETLER = setOf("i", "em", "cite")
    private val ALTI_CIZILI_ETIKETLER = setOf("u", "a")

    /**
     * Dolaşımın en derin öğe düzeyi. Daha derindeki alt ağacın biçimi
     * izlenmez, düz metni alınır; olağan tefsir metni bu derinliğe inmez.
     */
    const val EN_DERIN = 256
    private val KALIN_STIL = Regex("font-weight\\s*:\\s*(bold|[6-9]00)", RegexOption.IGNORE_CASE)
    private val EGIK_STIL = Regex("font-style\\s*:\\s*italic", RegexOption.IGNORE_CASE)

    private data class Bicim(
        val kalin: Boolean = false,
        val egik: Boolean = false,
        val alti: Boolean = false,
        val renk: Int? = null,
    )

    /**
     * @param ceviriYazi Latin harfli metindeki Arapça ibarelerin ardına
     * parantez içinde okunuşu eklenir (Python okuma paneli gibi); Türkçe
     * ekran okuyucu ve sesli okuma Arapça ibareyi böylece seslendirebilir.
     * Çoğunluğu Arapça olan metne dokunulmaz ([ArapcaCeviriYazi.cevir]).
     */
    fun donustur(html: String, dil: String?, koyu: Boolean, ceviriYazi: Boolean = true): List<OkumaBlogu> {
        var temiz = HtmlIsleyici.goruntulemeIcinTemizle(html)
        if (ceviriYazi) temiz = ArapcaCeviriYazi.cevir(temiz)
        if (koyu) temiz = KontrastKoruma.okumaIcin(temiz)
        val govde = Html.ayristir(temiz).body()
        val dilRtl = DilBilgisi.sagdanSolaMi(dil)
        val bloklar = mutableListOf<OkumaBlogu>()
        val parcalar = mutableListOf<OkumaParcasi>()
        var tur = BlokTuru.PARAGRAF

        fun bitir() {
            val birlesik = birlestir(parcalar).let(::kenarBosluklariniKirp)
            if (birlesik.isNotEmpty()) {
                val metin = birlesik.joinToString("") { it.metin }
                bloklar += OkumaBlogu(birlesik, tur, yonu(metin, dilRtl))
            }
            parcalar.clear()
            tur = BlokTuru.PARAGRAF
        }

        fun ekle(metin: String, b: Bicim) {
            if (metin.isEmpty()) return
            var son = 0
            for (m in HtmlIsleyici.ARAPCA.findAll(metin)) {
                if (m.range.first > son) parcalar += OkumaParcasi(metin.substring(son, m.range.first), b.kalin, b.egik, b.alti, b.renk)
                parcalar += OkumaParcasi(m.value, b.kalin, b.egik, b.alti, b.renk, arapca = true)
                son = m.range.last + 1
            }
            if (son < metin.length) parcalar += OkumaParcasi(metin.substring(son), b.kalin, b.egik, b.alti, b.renk)
        }

        // Dolaşım yinelemelidir (yığın taşmaz). Derinlik sınırını aşan
        // alt ağacın yalnız düz metni alınır; biçimi üst öğeden gelir.
        val yigin = ArrayDeque<Adim>()
        for (c in govde.childNodes().asReversed()) yigin.addLast(Adim.Gir(c, Bicim(), false, 1))
        while (yigin.isNotEmpty()) {
            when (val adim = yigin.removeLast()) {
                is Adim.Cik -> {
                    if (adim.blok) bitir()
                }
                is Adim.Gir -> {
                    val n = adim.dugum
                    val b = adim.bicim
                    when (n) {
                        is TextNode -> {
                            val ham = n.getWholeText()
                            ekle(if (adim.onBicimli) ham else BOSLUK.replace(ham, " "), b)
                        }
                        is Element -> {
                            val ad = n.normalName()
                            if (ad in ATLANAN) continue
                            if (ad == "br") {
                                parcalar += OkumaParcasi("\n")
                                continue
                            }
                            val blok = ad in BLOKLAR
                            if (blok) bitir()
                            if (ad in BASLIKLAR) tur = BlokTuru.BASLIK
                            if (ad == "blockquote") tur = BlokTuru.ALINTI
                            if (ad == "li") tur = BlokTuru.LISTE
                            val stil = n.attr("style")
                            val yeni = b.copy(
                                kalin = b.kalin || ad in KALIN_ETIKETLER || ad in BASLIKLAR || KALIN_STIL.containsMatchIn(stil),
                                egik = b.egik || ad in EGIK_ETIKETLER || EGIK_STIL.containsMatchIn(stil),
                                alti = b.alti || ad in ALTI_CIZILI_ETIKETLER,
                                renk = renkCoz(stil, n.attr("color")) ?: b.renk,
                            )
                            if (adim.derinlik >= EN_DERIN) {
                                ekle(BOSLUK.replace(n.text(), " "), yeni)
                                if (blok) bitir()
                                continue
                            }
                            // Çıkış adımı önce, çocuklar ters sırayla: yığından doğru sırada çıkarlar
                            yigin.addLast(Adim.Cik(blok))
                            val onBicimli = adim.onBicimli || ad == "pre"
                            val cocuklar = n.childNodes()
                            for (k in cocuklar.indices.reversed()) {
                                yigin.addLast(Adim.Gir(cocuklar[k], yeni, onBicimli, adim.derinlik + 1))
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }
        bitir()
        return bloklar
    }

    /** Dolaşım yığınının adımı: düğüme gir ya da öğeden çık (blok bitir). */
    private sealed interface Adim {
        class Gir(val dugum: Node, val bicim: Bicim, val onBicimli: Boolean, val derinlik: Int) : Adim
        class Cik(val blok: Boolean) : Adim
    }

    /** Harflerin yarısından çoğu Arapça ise sağdan sola; harf yoksa dilin yönü. */
    internal fun yonu(metin: String, dilRtl: Boolean): Boolean {
        val harf = HARF.findAll(metin).count()
        if (harf == 0) return dilRtl
        val arapca = HtmlIsleyici.ARAPCA.findAll(metin).sumOf { m -> HARF.findAll(m.value).count() }
        return arapca * 2 > harf
    }

    /**
     * Öğenin yazı rengi (0xRRGGBB). Stilde son "color" bildirimi geçerlidir;
     * yoksa eski color= özniteliği. Çözülemeyen, bilinmeyen ya da tamamen
     * saydam renk null döner: metin üst öğenin rengiyle, o da yoksa tema
     * rengiyle gösterilir. Hiçbir girdide istisna atmaz.
     */
    internal fun renkCoz(stil: String, ozellik: String): Int? {
        val stilDegeri = STIL_RENK.findAll(stil).lastOrNull()?.groupValues?.get(1)
            ?.replace(ONEMLI, "")?.trim()?.takeIf { it.isNotEmpty() }
        val deger = stilDegeri ?: ozellik.trim().takeIf { it.isNotEmpty() } ?: return null
        val renk = CssRenk.ayristir(deger)
            ?: deger.takeIf { stilDegeri == null && it.length == 6 }?.let { CssRenk.ayristir("#$it") }
            ?: return null
        return renk.rgb.takeIf { renk.alfa > 0.0 }
    }

    private val ONEMLI = Regex("!\\s*important", RegexOption.IGNORE_CASE)

    /** Aynı biçimli komşu parçaları birleştirir, art arda boşlukları teke indirir. */
    private fun birlestir(parcalar: List<OkumaParcasi>): List<OkumaParcasi> {
        val sonuc = mutableListOf<OkumaParcasi>()
        for (p in parcalar) {
            val onceki = sonuc.lastOrNull()
            var metin = p.metin
            if (onceki != null && (onceki.metin.endsWith(" ") || onceki.metin.endsWith("\n"))) metin = metin.trimStart(' ')
            if (metin.isEmpty()) continue
            if (onceki != null && onceki.copy(metin = "") == p.copy(metin = "")) {
                sonuc[sonuc.lastIndex] = onceki.copy(metin = onceki.metin + metin)
            } else {
                sonuc += p.copy(metin = metin)
            }
        }
        return sonuc
    }

    private fun kenarBosluklariniKirp(parcalar: List<OkumaParcasi>): List<OkumaParcasi> {
        val l = parcalar.toMutableList()
        while (l.isNotEmpty() && l.first().metin.isBlank()) l.removeAt(0)
        while (l.isNotEmpty() && l.last().metin.isBlank()) l.removeAt(l.lastIndex)
        if (l.isEmpty()) return l
        l[0] = l[0].copy(metin = l[0].metin.trimStart())
        l[l.lastIndex] = l.last().copy(metin = l.last().metin.trimEnd())
        return l
    }
}
