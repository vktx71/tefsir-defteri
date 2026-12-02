package com.vktx71.tefsirdefteri.okuma

import com.fleeksoft.ksoup.nodes.Element
import com.fleeksoft.ksoup.nodes.Node
import com.fleeksoft.ksoup.nodes.TextNode
import com.vktx71.tefsirdefteri.disaaktarma.DilBilgisi
import com.vktx71.tefsirdefteri.disaaktarma.HtmlIsleyici
import com.vktx71.tefsirdefteri.html.Html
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
    private val RGB = Regex("rgba?\\(\\s*(\\d+)\\s*,\\s*(\\d+)\\s*,\\s*(\\d+)")
    private val KALIN_STIL = Regex("font-weight\\s*:\\s*(bold|[6-9]00)", RegexOption.IGNORE_CASE)
    private val EGIK_STIL = Regex("font-style\\s*:\\s*italic", RegexOption.IGNORE_CASE)

    private data class Bicim(
        val kalin: Boolean = false,
        val egik: Boolean = false,
        val alti: Boolean = false,
        val renk: Int? = null,
    )

    fun donustur(html: String, dil: String?, koyu: Boolean): List<OkumaBlogu> {
        var temiz = HtmlIsleyici.goruntulemeIcinTemizle(html)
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

        fun gez(n: Node, b: Bicim, onBicimli: Boolean) {
            when (n) {
                is TextNode -> {
                    val ham = n.getWholeText()
                    ekle(if (onBicimli) ham else BOSLUK.replace(ham, " "), b)
                }
                is Element -> {
                    val ad = n.normalName()
                    if (ad in ATLANAN) return
                    if (ad == "br") {
                        parcalar += OkumaParcasi("\n")
                        return
                    }
                    val blok = ad in BLOKLAR
                    if (blok) bitir()
                    if (ad in BASLIKLAR) tur = BlokTuru.BASLIK
                    if (ad == "blockquote") tur = BlokTuru.ALINTI
                    if (ad == "li") tur = BlokTuru.LISTE
                    val stil = n.attr("style")
                    val yeni = b.copy(
                        kalin = b.kalin || ad in setOf("b", "strong") || ad in BASLIKLAR || KALIN_STIL.containsMatchIn(stil),
                        egik = b.egik || ad in setOf("i", "em", "cite") || EGIK_STIL.containsMatchIn(stil),
                        alti = b.alti || ad in setOf("u", "a"),
                        renk = renkCoz(stil, n.attr("color")) ?: b.renk,
                    )
                    for (c in n.childNodes()) gez(c, yeni, onBicimli || ad == "pre")
                    if (blok) bitir()
                }
                else -> Unit
            }
        }

        for (c in govde.childNodes()) gez(c, Bicim(), false)
        bitir()
        return bloklar
    }

    /** Harflerin yarısından çoğu Arapça ise sağdan sola; harf yoksa dilin yönü. */
    internal fun yonu(metin: String, dilRtl: Boolean): Boolean {
        val harf = HARF.findAll(metin).count()
        if (harf == 0) return dilRtl
        val arapca = HtmlIsleyici.ARAPCA.findAll(metin).sumOf { m -> HARF.findAll(m.value).count() }
        return arapca * 2 > harf
    }

    internal fun renkCoz(stil: String, ozellik: String): Int? {
        val deger = STIL_RENK.find(stil)?.groupValues?.get(1)?.trim() ?: ozellik.trim().takeIf { it.isNotEmpty() } ?: return null
        RGB.find(deger)?.let { m ->
            val (r, g, b) = m.destructured
            return (r.toInt().coerceIn(0, 255) shl 16) or (g.toInt().coerceIn(0, 255) shl 8) or b.toInt().coerceIn(0, 255)
        }
        val hex = deger.removePrefix("#").takeIf { deger.startsWith("#") } ?: return null
        return when (hex.length) {
            3 -> hex.map { "$it$it" }.joinToString("").toIntOrNull(16)
            6 -> hex.toIntOrNull(16)
            else -> null
        }
    }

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
