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
import com.vktx71.tefsirdefteri.renk.RenkBelirteci

/**
 * Satır içi biçimli metin parçası. [renk] 0xRRGGBB, yoksa tema rengi
 * kullanılır. [zemin] satır içi öğenin kendi zemini (0xAARRGGBB).
 * [ceviriYazi] Arapça ibarenin ardına eklenen Latin okunuştur; yazı
 * yönü hesabına katılmaz.
 */
data class OkumaParcasi(
    val metin: String,
    val kalin: Boolean = false,
    val egik: Boolean = false,
    val altiCizili: Boolean = false,
    val renk: Int? = null,
    val arapca: Boolean = false,
    val zemin: Int? = null,
    val ceviriYazi: Boolean = false,
    /** Üst simge (`<sup>`, dipnot numarası). */
    val ust: Boolean = false,
    /** Alt simge (`<sub>`). */
    val alt: Boolean = false,
    /** Sayfa içi bağlantının hedefi (`href="#hedef"` içindeki "hedef"). */
    val baglanti: String? = null,
    /** Eş aralıklı yazı (`<code>`, `<pre>`, `<kbd>`, `<samp>`, `<tt>`; Madde 33). */
    val esAralikli: Boolean = false,
    /** Üstü çizili (`<s>`, `<strike>`, `<del>`, `text-decoration: line-through`). */
    val ustuCizili: Boolean = false,
)

/** Bloğun yatay hizası (`text-align`, `align`, `<center>`). */
enum class Hizalama { BASLANGIC, ORTA, SON, IKI_YANA }

/** [CIZGI] `<hr>` ayırıcı; [GORSEL] gömülü `data:image` görseli. */
enum class BlokTuru { PARAGRAF, BASLIK, ALINTI, LISTE, TABLO, CIZGI, GORSEL }

/**
 * Tablo hücresi. [yerTutucu] üstteki hücrenin satır birleştirmesiyle
 * (rowspan) kaplanan boş yerdir; metni yoktur. [zemin] 0xAARRGGBB.
 */
data class TabloHucresi(
    val parcalar: List<OkumaParcasi>,
    val baslik: Boolean = false,
    val sutunAraligi: Int = 1,
    val satirAraligi: Int = 1,
    val zemin: Int? = null,
    val sagdanSola: Boolean = false,
    val yerTutucu: Boolean = false,
) {
    val duzMetin: String get() = parcalar.joinToString("") { it.metin }
}

/** Okuma ekranında ızgara olarak çizilen tablo; her satırın sütun aralıkları toplamı [sutunSayisi]'dır. */
data class OkumaTablosu(val satirlar: List<List<TabloHucresi>>) {
    val sutunSayisi: Int get() = satirlar.maxOfOrNull { s -> s.sumOf { it.sutunAraligi } } ?: 0
}

/**
 * Okuma bloğu. [zemin] blok öğesinin (div, p, blockquote) zemin rengidir
 * (0xAARRGGBB); koyu zeminli bilgi kutusu kendi zeminiyle çizilir.
 * [tur] [BlokTuru.TABLO] ise içerik [tablo] içindedir, [parcalar] boştur.
 */
data class OkumaBlogu(
    val parcalar: List<OkumaParcasi>,
    val tur: BlokTuru,
    val sagdanSola: Boolean,
    val zemin: Int? = null,
    val tablo: OkumaTablosu? = null,
    /** Liste işareti: sıralı listede "1.", "a.", "iv."; sırasızda "•", "◦", "▪". Yalnız maddenin ilk bloğunda. */
    val madde: String? = null,
    /** İç içe liste ve alıntı derinliği; her düzey bir girinti. */
    val girinti: Int = 0,
    /** [BlokTuru.GORSEL] içeriği (PNG, JPEG, GIF, WebP baytları). */
    val gorsel: ByteArray? = null,
    /** Görselin `alt` metni; ekran okuyucu ve kopyalama için. */
    val gorselAlt: String = "",
    /** Blokta tanımlı sayfa içi çapalar (`id`, `<a name>`); bağlantılar bunlara kaydırır. */
    val capalar: List<String> = emptyList(),
    /** Başlık düzeyi (`<h1>` 1 ... `<h6>` 6); başlık değilse 0. */
    val baslikDuzeyi: Int = 0,
    /** Kaynağın verdiği hiza; yoksa yazı yönüne göre başlangıç. */
    val hizalama: Hizalama? = null,
    /** `<pre>` bloğu: satır başı girintileri ve satır sonları korunur, eş aralıklı çizilir. */
    val onBicimli: Boolean = false,
) {
    /** Satır başı öneki (liste işareti ve boşluk); ekran ve arama aynı öneki kullanır. */
    val onEk: String get() = madde?.let { "$it " } ?: ""

    /** Düz metin; tabloda hücreler sekme, satırlar satır sonuyla ayrılır. */
    val duzMetin: String
        get() = tablo?.satirlar?.joinToString("\n") { s -> s.filterNot { it.yerTutucu }.joinToString("\t") { it.duzMetin } }
            ?: when (tur) {
                BlokTuru.CIZGI -> ""
                BlokTuru.GORSEL -> gorselAlt
                else -> onEk + parcalar.joinToString("") { it.metin }
            }

    override fun equals(other: Any?): Boolean =
        other is OkumaBlogu && parcalar == other.parcalar && tur == other.tur && sagdanSola == other.sagdanSola &&
            zemin == other.zemin && tablo == other.tablo && madde == other.madde && girinti == other.girinti &&
            gorselAlt == other.gorselAlt && capalar == other.capalar && baslikDuzeyi == other.baslikDuzeyi &&
            hizalama == other.hizalama && onBicimli == other.onBicimli &&
            (gorsel?.contentEquals(other.gorsel ?: return false) ?: (other.gorsel == null))

    override fun hashCode(): Int =
        listOf(parcalar, tur, sagdanSola, zemin, tablo, madde, girinti, gorselAlt, capalar, gorsel?.contentHashCode(), baslikDuzeyi, hizalama, onBicimli).hashCode()
}

/**
 * Tefsir HTML'ini okuma ekranının yerli Compose metnine çevirir.
 *
 * Koyu temada önce masaüstü okuma ekranının kontrast düzeltmesi
 * ([KontrastKoruma.okumaIcin]) uygulanır: koyu yazılar açılır, zeminler
 * koyulaşır. Zemin renkleri (background, bgcolor) her iki temada korunur;
 * açık temada koyu kutu kendi zemininde çizildiği için içindeki açık yazı
 * okunur. Zemini bilinmeyen çok açık yazı açık temada tema rengine düşer.
 *
 * Arapça harf dizileri [OkumaParcasi.arapca] ile işaretlenir (ekran
 * Amiri yazı tipini verir). Yön, bloğun ya da atasının `dir` özniteliği
 * (veya `direction` stili, `lang="ar"`) varsa ondan; yoksa harflerin
 * çoğunluğundan bulunur. Çeviriyazı okunuşları sayıma katılmaz.
 * Tablolar hücre, sütun ve satır birleştirmeleriyle ızgara olarak
 * ([BlokTuru.TABLO]) döner.
 */
object OkumaBicimleyici {
    private val BLOKLAR = setOf(
        "p", "div", "section", "article", "blockquote", "li", "ul", "ol", "tr", "table", "tbody", "thead", "tfoot",
        "h1", "h2", "h3", "h4", "h5", "h6", "center", "hr", "dd", "dt", "dl", "pre", "header", "footer", "caption",
        "figure", "figcaption", "aside", "address",
    )
    private val BASLIKLAR = setOf("h1", "h2", "h3", "h4", "h5", "h6")
    private val ATLANAN = setOf("script", "style", "head", "noscript", "template", "svg")
    private val BOSLUK = Regex("\\s+")
    private val HARF = Regex("\\p{L}")
    private val STIL_RENK = Regex("(?:^|;)\\s*color\\s*:\\s*([^;]+)", RegexOption.IGNORE_CASE)
    private val STIL_ZEMIN = Regex("(?:^|;)\\s*background(?:-color)?\\s*:\\s*([^;]+)", RegexOption.IGNORE_CASE)
    private val STIL_YON = Regex("(?:^|;)\\s*direction\\s*:\\s*(rtl|ltr)", RegexOption.IGNORE_CASE)
    private val KALIN_ETIKETLER = setOf("b", "strong", "th")
    private val EGIK_ETIKETLER = setOf("i", "em", "cite")
    private val ALTI_CIZILI_ETIKETLER = setOf("u", "a")
    private val SAGDAN_SOLA_DILLER = setOf("ar", "fa", "ur", "ps", "he", "ku", "ckb", "sd", "ug", "yi")

    /** Tablo birleştirme sınırları; bozuk ya da kötü niyetli girdi ızgarayı şişirmesin. */
    const val EN_COK_SUTUN_ARALIGI = 50
    const val EN_COK_SATIR_ARALIGI = 100

    /**
     * Dolaşımın en derin öğe düzeyi. Daha derindeki alt ağacın biçimi
     * izlenmez, düz metni alınır; olağan tefsir metni bu derinliğe inmez.
     */
    const val EN_DERIN = 256
    private val KALIN_STIL = Regex("font-weight\\s*:\\s*(bold|[6-9]00)", RegexOption.IGNORE_CASE)
    private val EGIK_STIL = Regex("font-style\\s*:\\s*italic", RegexOption.IGNORE_CASE)
    private val CIZGILI_STIL = Regex("text-decoration(?:-line)?\\s*:[^;]*line-through", RegexOption.IGNORE_CASE)
    private val HIZA_STIL = Regex("(?:^|;)\\s*text-align\\s*:\\s*(left|right|center|justify|start|end)", RegexOption.IGNORE_CASE)
    private val ES_ARALIKLI_ETIKETLER = setOf("code", "kbd", "samp", "tt", "pre")
    private val CIZGILI_ETIKETLER = setOf("s", "strike", "del")

    /** `<mark>` vurgusunun zemini (0xAARRGGBB): açık temada sarı, koyu temada koyu sarı. */
    const val VURGU_ZEMINI_ACIK = 0xFFFFF59D.toInt()
    const val VURGU_ZEMINI_KOYU = 0xFF5C4D00.toInt()

    /** Hiza değeri; sağdan sola blokta "left/right" mantıksal başlangıç ve sona çevrilir. */
    internal fun hizaCoz(deger: String?, sagdanSola: Boolean): Hizalama? = when (deger?.trim()?.lowercase()) {
        "center", "middle" -> Hizalama.ORTA
        "justify" -> Hizalama.IKI_YANA
        "start" -> Hizalama.BASLANGIC
        "end" -> Hizalama.SON
        "left" -> if (sagdanSola) Hizalama.SON else Hizalama.BASLANGIC
        "right" -> if (sagdanSola) Hizalama.BASLANGIC else Hizalama.SON
        else -> null
    }

    /**
     * Miras kalan biçim. [zemin] satır içi öğenin zemini, [blokZemin] en
     * yakın zeminli blok atanın zemini; [yon] en yakın `dir` bildirimi
     * (true: sağdan sola); [arapcaDil] `lang="ar"` gibi bir atadan gelir.
     */
    private data class Bicim(
        val kalin: Boolean = false,
        val egik: Boolean = false,
        val alti: Boolean = false,
        val renk: Int? = null,
        val zemin: Int? = null,
        val blokZemin: Int? = null,
        val yon: Boolean? = null,
        val arapcaDil: Boolean = false,
        /** Bloğun türü atadan miras kalır: alıntı ya da liste içindeki `<p>` biçimini yitirmez. */
        val blokTuru: BlokTuru = BlokTuru.PARAGRAF,
        val girinti: Int = 0,
        /** İç içe liste derinliği (ul ve ol sayısı); sırasız işaretin şeklini seçer. */
        val listeDerinligi: Int = 0,
        /** En yakın liste öğesi (ul ya da ol); `li` numarası buradan sayılır. */
        val liste: Element? = null,
        val ust: Boolean = false,
        val alt: Boolean = false,
        val baglanti: String? = null,
        val esAralikli: Boolean = false,
        val ustuCizili: Boolean = false,
        val onBicimli: Boolean = false,
        val baslikDuzeyi: Int = 0,
        /** Ham hiza ("left", "center"...); yön bilinince [hizaCoz] ile çözülür. */
        val hiza: String? = null,
    )

    /**
     * @param ceviriYazi Latin harfli metindeki Arapça ibarelerin ardına
     * parantez içinde okunuşu eklenir (Python okuma paneli gibi); Türkçe
     * ekran okuyucu ve sesli okuma Arapça ibareyi böylece seslendirebilir.
     * Çoğunluğu Arapça olan metne dokunulmaz ([ArapcaCeviriYazi.cevir]).
     */
    fun donustur(html: String, dil: String?, koyu: Boolean, ceviriYazi: Boolean = true): List<OkumaBlogu> {
        var temiz = HtmlIsleyici.goruntulemeIcinTemizle(html)
        val ceviriAcik = ceviriYazi && temiz.isNotEmpty() && ArapcaCeviriYazi.arapcaOrani(temiz) < 0.9
        if (koyu) temiz = KontrastKoruma.okumaIcin(temiz)
        val govde = Html.ayristir(temiz).body()
        return Dolasim(DilBilgisi.sagdanSolaMi(dil), koyu, ceviriAcik).bloklar(govde.childNodes(), Bicim(), 1)
    }

    /** Bir düğüm listesini bloklara çeviren dolaşım; tablo hücreleri için kendini yeniden çağırır. */
    private class Dolasim(val dilRtl: Boolean, val koyu: Boolean, val ceviriAcik: Boolean) {
        /** Sıralı listelerin sayaçları (liste öğesi -> son numara). */
        private val sayaclar = HashMap<Element, Int>()

        fun bloklar(dugumler: List<Node>, baslangic: Bicim, ilkDerinlik: Int): List<OkumaBlogu> {
            val bloklar = mutableListOf<OkumaBlogu>()
            val parcalar = mutableListOf<OkumaParcasi>()
            var blokBicimi = baslangic
            /** Açılan `li`nin işareti; maddenin ilk bloğuna yazılır. */
            var bekleyenMadde: String? = null
            /** Henüz bir bloğa bağlanmamış çapalar. */
            val bekleyenCapalar = mutableListOf<String>()

            fun bitir() {
                val onBicimli = blokBicimi.onBicimli
                val birlesik = if (onBicimli) onBicimliKirp(birlestir(parcalar, onBicimli = true))
                else birlestir(parcalar).let(::kenarBosluklariniKirp)
                if (birlesik.isNotEmpty()) {
                    val tur = blokBicimi.blokTuru.takeIf { it != BlokTuru.TABLO } ?: BlokTuru.PARAGRAF
                    val girinti = if (tur == BlokTuru.LISTE || tur == BlokTuru.ALINTI) blokBicimi.girinti.coerceAtLeast(1) else blokBicimi.girinti
                    val yon = blokBicimi.yon ?: yonu(birlesik, dilRtl)
                    bloklar += OkumaBlogu(
                        birlesik, tur, yon, blokBicimi.blokZemin,
                        madde = bekleyenMadde, girinti = girinti, capalar = bekleyenCapalar.toList(),
                        baslikDuzeyi = if (tur == BlokTuru.BASLIK) blokBicimi.baslikDuzeyi.coerceIn(1, 6) else 0,
                        hizalama = hizaCoz(blokBicimi.hiza, yon),
                        onBicimli = onBicimli,
                    )
                    bekleyenMadde = null
                    bekleyenCapalar.clear()
                }
                parcalar.clear()
            }

            /** Metin dışı blok (çizgi, görsel); bekleyen çapaları üstlenir. */
            fun ozelBlok(b: OkumaBlogu) {
                bitir()
                bloklar += b.copy(capalar = bekleyenCapalar.toList())
                bekleyenCapalar.clear()
            }

            fun ekle(metin: String, b: Bicim) {
                if (metin.isEmpty()) return
                val renk = okunurRenk(b)
                fun parca(m: String, arapca: Boolean, ceviri: Boolean = false) =
                    OkumaParcasi(
                        m, b.kalin, b.egik, b.alti, renk, arapca, b.zemin, ceviri, b.ust, b.alt, b.baglanti,
                        esAralikli = b.esAralikli && !arapca, ustuCizili = b.ustuCizili,
                    )
                var son = 0
                for (m in HtmlIsleyici.ARAPCA.findAll(metin)) {
                    if (m.range.first > son) parcalar += parca(metin.substring(son, m.range.first), b.arapcaDil)
                    parcalar += parca(m.value, true)
                    if (ceviriAcik) {
                        val c = ArapcaCeviriYazi.parcayiCevir(m.value)
                        if (c.isNotEmpty()) parcalar += parca(" ($c)", false, ceviri = true)
                    }
                    son = m.range.last + 1
                }
                if (son < metin.length) parcalar += parca(metin.substring(son), b.arapcaDil)
            }

            // Dolaşım yinelemelidir (yığın taşmaz). Derinlik sınırını aşan
            // alt ağacın yalnız düz metni alınır; biçimi üst öğeden gelir.
            val yigin = ArrayDeque<Adim>()
            for (c in dugumler.asReversed()) yigin.addLast(Adim.Gir(c, baslangic, false, ilkDerinlik))
            while (yigin.isNotEmpty()) {
                when (val adim = yigin.removeLast()) {
                    is Adim.Cik -> {
                        if (adim.blok) {
                            bitir()
                            blokBicimi = adim.ust
                        }
                        // Boş madde işaretini sonraki bloğa taşımaz
                        if (adim.madde) bekleyenMadde = null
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
                                // Sayfa içi çapa: id ya da <a name>; bağlantı tıklanınca bu bloğa kaydırılır
                                val capa = n.attr("id").ifEmpty { if (ad == "a") n.attr("name") else "" }.trim()
                                if (ad == "hr") {
                                    if (capa.isNotEmpty()) bekleyenCapalar += capa
                                    ozelBlok(OkumaBlogu(emptyList(), BlokTuru.CIZGI, b.yon ?: dilRtl, girinti = b.girinti))
                                    continue
                                }
                                if (ad == "img") {
                                    if (capa.isNotEmpty()) bekleyenCapalar += capa
                                    val alt = BOSLUK.replace(n.attr("alt"), " ").trim()
                                    val gorsel = satirIciGorsel(n.attr("src"))
                                    if (gorsel != null) {
                                        ozelBlok(OkumaBlogu(emptyList(), BlokTuru.GORSEL, b.yon ?: dilRtl, girinti = b.girinti, gorsel = gorsel, gorselAlt = alt))
                                    } else if (alt.isNotEmpty()) {
                                        // Gösterilemeyen görselin yerine alt metni kalır
                                        ekle("[$alt]", b)
                                    }
                                    continue
                                }
                                val blok = ad in BLOKLAR
                                val yeni = bicimi(n, ad, b, blok)
                                if (ad == "table" && adim.derinlik < EN_DERIN) {
                                    bitir()
                                    val t = tablo(n, yeni, adim.derinlik)
                                    if (t.satirlar.isNotEmpty()) {
                                        bloklar += OkumaBlogu(emptyList(), BlokTuru.TABLO, yeni.yon ?: dilRtl, null, t)
                                    }
                                    continue
                                }
                                if (blok) {
                                    bitir()
                                    blokBicimi = yeni
                                }
                                if (capa.isNotEmpty()) bekleyenCapalar += capa
                                if (ad == "li") bekleyenMadde = maddeIsareti(n, b)
                                if (adim.derinlik >= EN_DERIN) {
                                    ekle(BOSLUK.replace(n.text(), " "), yeni)
                                    if (blok) {
                                        bitir()
                                        blokBicimi = b
                                    }
                                    continue
                                }
                                // Çıkış adımı önce, çocuklar ters sırayla: yığından doğru sırada çıkarlar
                                yigin.addLast(Adim.Cik(blok, b, ad == "li"))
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
            // Sonda kalan çapalar son bloğa bağlanır
            if (bekleyenCapalar.isNotEmpty() && bloklar.isNotEmpty()) {
                bloklar[bloklar.lastIndex] = bloklar.last().let { it.copy(capalar = it.capalar + bekleyenCapalar) }
            }
            return bloklar
        }

        /**
         * Liste maddesinin işareti. Sıralı listede (`ol`) numara `start`,
         * `type` (1, a, A, i, I) ve maddenin `value` özniteliğine uyar;
         * sırasız listede derinliğe göre "•", "◦", "▪".
         */
        private fun maddeIsareti(li: Element, b: Bicim): String {
            val liste = b.liste ?: return "•"
            if (liste.normalName() != "ol") return SIRASIZ_ISARETLER[(b.listeDerinligi - 1).coerceAtLeast(0) % SIRASIZ_ISARETLER.size]
            val deger = li.attr("value").trim().toIntOrNull()
            val n = deger ?: ((sayaclar[liste] ?: ((liste.attr("start").trim().toIntOrNull() ?: 1) - 1)) + 1)
            sayaclar[liste] = n
            return sayiIsareti(n, liste.attr("type").trim()) + "."
        }

        /** Öğenin biçimini üst biçimden türetir (kalınlık, renk, zemin, yön, dil). */
        private fun bicimi(n: Element, ad: String, b: Bicim, blok: Boolean): Bicim {
            val stil = n.attr("style")
            val zemin = zeminCoz(stil, n.attr("bgcolor"))
            val lang = n.attr("lang").ifEmpty { n.attr("xml:lang") }.lowercase().substringBefore('-')
            val dilRtl = lang.takeIf { it.isNotEmpty() }?.let { it in SAGDAN_SOLA_DILLER }
            val yon = yonCoz(n.attr("dir"), stil) ?: dilRtl
            // <mark> kendi zemini yoksa vurgu rengini alır
            val isaretZemini = if (ad == "mark" && zemin == null) (if (koyu) VURGU_ZEMINI_KOYU else VURGU_ZEMINI_ACIK) else null
            val hiza = if (blok || ad == "td" || ad == "th") {
                HIZA_STIL.find(stil)?.groupValues?.get(1) ?: n.attr("align").takeIf { it.isNotBlank() } ?: if (ad == "center") "center" else null
            } else null
            return b.copy(
                esAralikli = b.esAralikli || ad in ES_ARALIKLI_ETIKETLER,
                ustuCizili = b.ustuCizili || ad in CIZGILI_ETIKETLER || CIZGILI_STIL.containsMatchIn(stil),
                onBicimli = b.onBicimli || ad == "pre",
                baslikDuzeyi = if (ad in BASLIKLAR) ad[1].digitToInt() else b.baslikDuzeyi,
                // Hiza blok boyunca miras kalır; alt blok kendi hizasını verirse o geçerli
                hiza = hiza ?: b.hiza,
                kalin = b.kalin || ad in KALIN_ETIKETLER || ad in BASLIKLAR || KALIN_STIL.containsMatchIn(stil),
                egik = b.egik || ad in EGIK_ETIKETLER || EGIK_STIL.containsMatchIn(stil),
                alti = b.alti || ad in ALTI_CIZILI_ETIKETLER,
                renk = renkCoz(stil, n.attr("color")) ?: b.renk,
                // Blok öğesinin zemini kutunun zeminidir; içindeki satır içi zemin sıfırlanır
                zemin = if (blok) null else zemin ?: isaretZemini ?: b.zemin,
                blokZemin = if (blok) zemin ?: b.blokZemin else b.blokZemin,
                yon = if (blok || ad == "td" || ad == "th") yon ?: b.yon else b.yon,
                arapcaDil = if (dilRtl != null) dilRtl else b.arapcaDil,
                blokTuru = when {
                    ad in BASLIKLAR -> BlokTuru.BASLIK
                    ad == "blockquote" -> BlokTuru.ALINTI
                    ad == "li" -> BlokTuru.LISTE
                    ad == "td" || ad == "th" -> BlokTuru.PARAGRAF
                    else -> b.blokTuru
                },
                girinti = b.girinti + (if (ad == "blockquote" || ad == "ul" || ad == "ol" || ad == "dd") 1 else 0),
                listeDerinligi = b.listeDerinligi + (if (ad == "ul" || ad == "ol") 1 else 0),
                liste = if (ad == "ul" || ad == "ol") n else b.liste,
                ust = (b.ust || ad == "sup") && ad != "sub",
                alt = (b.alt || ad == "sub") && ad != "sup",
                baglanti = if (ad == "a") n.attr("href").trim().takeIf { it.startsWith("#") && it.length > 1 }?.substring(1) else b.baglanti,
            )
        }

        /**
         * Açık temada zemini bilinmeyen çok açık yazı (koyu kutu için
         * verilmiş beyaz yazı) krem zeminde kaybolmasın; tema rengine düşer.
         */
        private fun okunurRenk(b: Bicim): Int? {
            val r = b.renk ?: return null
            if (koyu || b.zemin != null || b.blokZemin != null) return r
            return r.takeIf { parlaklik(it) <= ACIK_YAZI_SINIRI }
        }

        /** Tabloyu satır ve hücrelerine ayırır; satır birleştirmeleri yer tutucularla ızgaraya yerleşir. */
        private fun tablo(t: Element, tBicim: Bicim, derinlik: Int): OkumaTablosu {
            val satirOgeleri = mutableListOf<Pair<Element, Bicim>>()
            for (c in t.children()) {
                when (c.normalName()) {
                    "tr" -> satirOgeleri += c to bicimi(c, "tr", tBicim, true)
                    "thead", "tbody", "tfoot" -> {
                        val grup = bicimi(c, c.normalName(), tBicim, true)
                        c.children().filter { it.normalName() == "tr" }.forEach { satirOgeleri += it to bicimi(it, "tr", grup, true) }
                    }
                }
            }
            // Izgara: her satırda, üstten sarkan birleştirmelerin kapladığı sütunlar
            val sarkan = mutableMapOf<Int, Pair<Int, Int>>() // sütun -> (kalan satır, sütun aralığı)
            val satirlar = mutableListOf<List<TabloHucresi>>()
            for ((tr, trBicim) in satirOgeleri) {
                val satir = mutableListOf<TabloHucresi>()
                var sutun = 0
                val buSatirdakiler = sarkan.keys.toMutableSet()
                fun yerTutuculariEkle() {
                    while (true) {
                        val s = sarkan[sutun]?.takeIf { sutun in buSatirdakiler } ?: break
                        buSatirdakiler -= sutun
                        satir += TabloHucresi(emptyList(), sutunAraligi = s.second, yerTutucu = true)
                        if (s.first <= 1) sarkan.remove(sutun) else sarkan[sutun] = s.first - 1 to s.second
                        sutun += s.second
                    }
                }
                for (td in tr.children()) {
                    val ad = td.normalName()
                    if (ad != "td" && ad != "th") continue
                    yerTutuculariEkle()
                    val sa = td.attr("colspan").trim().toIntOrNull()?.coerceIn(1, EN_COK_SUTUN_ARALIGI) ?: 1
                    val ra = td.attr("rowspan").trim().toIntOrNull()?.coerceIn(1, EN_COK_SATIR_ARALIGI) ?: 1
                    val hBicim = bicimi(td, ad, trBicim, true)
                    val icerik = bloklar(td.childNodes(), hBicim.copy(zemin = null), derinlik + 1)
                    val parcalar = hucreParcalari(icerik)
                    satir += TabloHucresi(
                        parcalar = parcalar,
                        baslik = ad == "th",
                        sutunAraligi = sa,
                        satirAraligi = ra,
                        zemin = hBicim.blokZemin,
                        sagdanSola = hBicim.yon ?: if (parcalar.isEmpty()) dilRtl else yonu(parcalar, dilRtl),
                    )
                    if (ra > 1) sarkan[sutun] = ra - 1 to sa
                    sutun += sa
                }
                // Satır sonunda kalan sarkan birleştirmeler; araya boş hücre girer
                while (buSatirdakiler.any { it >= sutun }) {
                    val sonraki = buSatirdakiler.filter { it >= sutun }.min()
                    if (sonraki > sutun) {
                        satir += TabloHucresi(emptyList(), sutunAraligi = sonraki - sutun)
                        sutun = sonraki
                    }
                    yerTutuculariEkle()
                }
                // Çakışan bir hücrenin örttüğü birleştirme de bu satırı tüketmiş sayılır
                for (k in buSatirdakiler) {
                    val s = sarkan[k] ?: continue
                    if (s.first <= 1) sarkan.remove(k) else sarkan[k] = s.first - 1 to s.second
                }
                if (satir.isNotEmpty()) satirlar += satir
            }
            // Kısa satırlar boş hücreyle tamamlanır; ızgara dikdörtgen olur
            val genislik = satirlar.maxOfOrNull { s -> s.sumOf { it.sutunAraligi } } ?: 0
            val tamam = satirlar.map { s ->
                val eksik = genislik - s.sumOf { it.sutunAraligi }
                if (eksik > 0) s + TabloHucresi(emptyList(), sutunAraligi = eksik) else s
            }.filter { s -> s.any { !it.yerTutucu } }
            return OkumaTablosu(tamam)
        }

        /** Hücredeki blokları tek parça dizisine indirir; bloklar satır sonuyla ayrılır. */
        private fun hucreParcalari(icerik: List<OkumaBlogu>): List<OkumaParcasi> {
            val sonuc = mutableListOf<OkumaParcasi>()
            for ((i, blok) in icerik.withIndex()) {
                if (i > 0) sonuc += OkumaParcasi("\n")
                if (blok.tablo != null) sonuc += OkumaParcasi(blok.duzMetin) else sonuc += blok.parcalar
            }
            return sonuc
        }
    }

    /** Dolaşım yığınının adımı: düğüme gir ya da öğeden çık (blok bitir, üst biçime dön). */
    private sealed interface Adim {
        class Gir(val dugum: Node, val bicim: Bicim, val onBicimli: Boolean, val derinlik: Int) : Adim
        class Cik(val blok: Boolean, val ust: Bicim, val madde: Boolean = false) : Adim
    }

    private val SIRASIZ_ISARETLER = listOf("•", "◦", "▪")

    /** Satır içi görselin en büyük boyutu; daha büyüğü gösterilmez (alt metni kalır). */
    const val EN_BUYUK_GORSEL_BAYT = 8 * 1024 * 1024

    private val GORSEL_ADRESI = Regex("^data:image/(png|jpe?g|gif|webp|bmp);base64,", RegexOption.IGNORE_CASE)

    /** `data:image/...;base64,` adresinin baytları; SVG, uzak adres ya da bozuk veri null. */
    @OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
    internal fun satirIciGorsel(src: String): ByteArray? {
        val s = src.trim()
        val m = GORSEL_ADRESI.find(s) ?: return null
        val veri = s.substring(m.range.last + 1).filterNot { it.isWhitespace() }
        if (veri.length > EN_BUYUK_GORSEL_BAYT / 3 * 4 + 4) return null
        return runCatching { kotlin.io.encoding.Base64.Default.decode(veri) }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    /** Sıra numarasının yazımı: `type` a/A harf, i/I Roma rakamı, diğerleri ondalık. */
    internal fun sayiIsareti(n: Int, tip: String): String = when (tip) {
        "a" -> harfSayi(n).lowercase()
        "A" -> harfSayi(n)
        "i" -> romaSayi(n).lowercase()
        "I" -> romaSayi(n)
        else -> n.toString()
    }

    private fun harfSayi(n: Int): String {
        if (n <= 0) return n.toString()
        var k = n
        val sb = StringBuilder()
        while (k > 0) { k--; sb.insert(0, 'A' + k % 26); k /= 26 }
        return sb.toString()
    }

    private fun romaSayi(n: Int): String {
        if (n !in 1..3999) return n.toString()
        val degerler = intArrayOf(1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1)
        val simgeler = arrayOf("M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I")
        var k = n
        val sb = StringBuilder()
        for (i in degerler.indices) while (k >= degerler[i]) { sb.append(simgeler[i]); k -= degerler[i] }
        return sb.toString()
    }

    /** Bu parlaklığın (0–1) üstündeki yazı rengi açık zeminde okunmaz sayılır. */
    private const val ACIK_YAZI_SINIRI = 0.85

    private fun parlaklik(rgb: Int): Double =
        (0.299 * ((rgb shr 16) and 0xFF) + 0.587 * ((rgb shr 8) and 0xFF) + 0.114 * (rgb and 0xFF)) / 255.0

    /** Parçaların yönü; çeviriyazı okunuşları sayılmaz. */
    internal fun yonu(parcalar: List<OkumaParcasi>, dilRtl: Boolean): Boolean =
        yonu(parcalar.filterNot { it.ceviriYazi }.joinToString("") { it.metin }, dilRtl)

    /** Harflerin yarısından çoğu Arapça ise sağdan sola; harf yoksa dilin yönü. */
    internal fun yonu(metin: String, dilRtl: Boolean): Boolean {
        val harf = HARF.findAll(metin).count()
        if (harf == 0) return dilRtl
        val arapca = HtmlIsleyici.ARAPCA.findAll(metin).sumOf { m -> HARF.findAll(m.value).count() }
        return arapca * 2 > harf
    }

    /** `dir` özniteliği ya da `direction` stili: true sağdan sola, false soldan sağa, null belirtilmemiş. */
    internal fun yonCoz(dir: String, stil: String): Boolean? = when (dir.trim().lowercase()) {
        "rtl" -> true
        "ltr" -> false
        else -> STIL_YON.findAll(stil).lastOrNull()?.groupValues?.get(1)?.lowercase()?.let { it == "rtl" }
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

    /**
     * Öğenin zemin rengi (0xAARRGGBB): stildeki son `background-color` ya da
     * `background` bildiriminin ilk rengi, yoksa eski `bgcolor` özniteliği.
     * Saydam ya da çözülemeyen zemin null döner. İstisna atmaz.
     */
    internal fun zeminCoz(stil: String, bgcolor: String): Int? {
        val stilDegeri = STIL_ZEMIN.findAll(stil).lastOrNull()?.groupValues?.get(1)
            ?.replace(ONEMLI, "")?.trim()?.takeIf { it.isNotEmpty() }
        val renk = if (stilDegeri != null) {
            runCatching { CssRenk.belirtecler(stilDegeri) }.getOrNull()
                ?.firstNotNullOfOrNull { (it.second as? RenkBelirteci.Renk)?.renk }
                ?: return null
        } else {
            val d = bgcolor.trim().takeIf { it.isNotEmpty() } ?: return null
            CssRenk.ayristir(d) ?: d.takeIf { it.length == 6 }?.let { CssRenk.ayristir("#$it") } ?: return null
        }
        if (renk.alfa <= 0.0) return null
        val a = (renk.alfa.coerceIn(0.0, 1.0) * 255 + 0.5).toInt()
        return (a shl 24) or (renk.rgb and 0xFFFFFF)
    }

    private val ONEMLI = Regex("!\\s*important", RegexOption.IGNORE_CASE)

    /** Aynı biçimli komşu parçaları birleştirir, art arda boşlukları teke indirir. */
    private fun birlestir(parcalar: List<OkumaParcasi>, onBicimli: Boolean = false): List<OkumaParcasi> {
        val sonuc = mutableListOf<OkumaParcasi>()
        for (p in parcalar) {
            val onceki = sonuc.lastOrNull()
            var metin = p.metin
            // <pre> içinde satır başı girintisi ve ardışık boşluklar korunur (Madde 33)
            if (!onBicimli && onceki != null && (onceki.metin.endsWith(" ") || onceki.metin.endsWith("\n"))) metin = metin.trimStart(' ')
            if (metin.isEmpty()) continue
            if (onceki != null && onceki.copy(metin = "") == p.copy(metin = "")) {
                sonuc[sonuc.lastIndex] = onceki.copy(metin = onceki.metin + metin)
            } else {
                sonuc += p.copy(metin = metin)
            }
        }
        return sonuc
    }

    /** `<pre>` bloğunda yalnız baştaki ve sondaki boş satırlar atılır; satır içi girinti kalır. */
    private fun onBicimliKirp(parcalar: List<OkumaParcasi>): List<OkumaParcasi> {
        val l = parcalar.toMutableList()
        while (l.isNotEmpty() && l.first().metin.isBlank() && '\n' in l.first().metin) l.removeAt(0)
        while (l.isNotEmpty() && l.last().metin.isBlank()) l.removeAt(l.lastIndex)
        if (l.isEmpty()) return l
        l[0] = l[0].copy(metin = l[0].metin.trimStart('\n', '\r'))
        l[l.lastIndex] = l.last().copy(metin = l.last().metin.trimEnd())
        return l.filter { it.metin.isNotEmpty() }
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
