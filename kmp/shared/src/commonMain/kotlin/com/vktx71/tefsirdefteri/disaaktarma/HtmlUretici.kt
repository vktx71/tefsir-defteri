package com.vktx71.tefsirdefteri.disaaktarma

import com.vktx71.tefsirdefteri.renk.KontrastKoruma
import com.vktx71.tefsirdefteri.html.Html.kacis
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

/** HTML seçenekleri; masaüstü proje "html" ayarları. */
data class HtmlSecenekleri(
    val icindekilerDahil: Boolean = true,
    /** Amiri data: URI olarak gömülür; tek dosya taşınabilir kalır. */
    val yaziTipiGom: Boolean = true,
    /** Belgenin (başlık, içindekiler) dili; null ise metinlerin dili. */
    val dil: String? = null,
    /**
     * Kapak görseli (otomatik ya da özel); verilirse başlığın üstüne
     * base64 veri adresiyle gömülür, dosya çevrimdışı da kapağıyla açılır.
     * Kapaksız defterde null'dır.
     */
    val kapak: KapakGorseli? = null,
)

/**
 * Bölüm içeriğini HTML ve PDF çıktısı için hazırlar: kodlama düzeltmesi,
 * ayet işaretleri, izin listeli temizlik, bölüme özgü kimlikler.
 * [sira] bölümün sırasıdır; kaynak kimlikleri "b<sira>-" ön ekini alır,
 * üretilen "section_<sira>" çapalarıyla ve birbirleriyle çakışmaz.
 */
internal fun bolumIcerigiHazirla(o: DisaAktarmaOgesi, sira: Int, metinler: DisaAktarmaMetinleri): String {
    var icerik = if (o.icerikVar) o.icerik else metinler.yerTutucuHtml(o)
    icerik = HtmlIsleyici.dileGoreKodlamaDuzelt(icerik, o.dil)
    icerik = HtmlIsleyici.ayetIsaretleriniTemizle(icerik)
    icerik = HtmlIsleyici.goruntulemeIcinTemizle(icerik)
    icerik = HtmlIsleyici.kimlikleriOnEkle(icerik, "b$sira-")
    return icerik
}

/**
 * Bölüm kabı: başlık belgenin dilinde kalır, kaynağın dil ve yönü
 * yalnız içeriği saran iç kaba verilir.
 */
internal fun bolumKabi(capa: String, baslik: String, icerik: String, dil: String?, belgeDili: String): String {
    val oz = DilBilgisi.bolumOznitelikleri(dil, belgeDili)
    val ic = if (oz.isNotEmpty()) "<div$oz>$icerik</div>" else icerik
    return "<div class=\"section\" id=\"$capa\"><h2>${kacis(baslik)}</h2>$ic</div>"
}

/** Kök html öğesinin lang ve (sağdan sola dilde) dir öznitelikleri. */
internal fun kokOznitelikleri(dil: String): String =
    " lang=\"$dil\"" + if (DilBilgisi.sagdanSolaMi(dil)) " dir=\"rtl\"" else ""

/** Tek HTML dosyası üretici; masaüstü src/exporters/html_exporter.py birebir. */
class HtmlUretici(private val metinler: DisaAktarmaMetinleri = DisaAktarmaMetinleri()) {
    fun uret(
        ad: String,
        aciklama: String,
        ogeler: List<DisaAktarmaOgesi>,
        yaziTipleri: List<YaziTipi> = emptyList(),
        secenekler: HtmlSecenekleri = HtmlSecenekleri(),
    ): String = buildString { yaz(ad, aciklama, ogeler, yaziTipleri, secenekler, {}) { append(it) } }

    /**
     * Bölümleri sırayla işleyip parça parça [cikti] işlevine verir; bütün
     * belge bellekte kurulmaz. [iptalDenetimi] her bölümde çağrılır.
     */
    fun yaz(
        ad: String,
        aciklama: String,
        ogeler: List<DisaAktarmaOgesi>,
        yaziTipleri: List<YaziTipi> = emptyList(),
        secenekler: HtmlSecenekleri = HtmlSecenekleri(),
        iptalDenetimi: () -> Unit = {},
        cikti: (String) -> Unit,
    ) {
        val dil = DilBilgisi.kod(secenekler.dil ?: metinler.dil).ifEmpty { "tr" }
        cikti(baslik(ad, aciklama, if (secenekler.yaziTipiGom) yaziTipleri else emptyList(), dil, secenekler.kapak))
        if (secenekler.icindekilerDahil && ogeler.isNotEmpty()) {
            cikti("\n")
            cikti(icindekilerHtml(ogeler.mapIndexed { i, o -> metinler.baslik(o) to "section_$i" }))
        }
        for ((i, o) in ogeler.withIndex()) {
            iptalDenetimi()
            var icerik = bolumIcerigiHazirla(o, i, metinler)
            icerik = ArapcaCeviriYazi.cevir(icerik)
            cikti("\n")
            cikti(bolumKabi("section_$i", metinler.baslik(o), icerik, o.dil, dil) + "\n")
        }
        cikti("\n</body>\n</html>")
    }

    /**
     * Üretip [hedef] dosyasına atomik yazar; bölümler doğrudan bu denemeye
     * özgü geçici dosyaya akıtılır. [iptalDenetimi] her bölümde ve dosya
     * yayımlanmadan önce çağrılır; fırlatırsa hedef değişmez.
     */
    fun dosyayaYaz(
        fs: FileSystem,
        hedef: Path,
        ad: String,
        aciklama: String,
        ogeler: List<DisaAktarmaOgesi>,
        yaziTipleri: List<YaziTipi> = emptyList(),
        secenekler: HtmlSecenekleri = HtmlSecenekleri(),
        iptalDenetimi: () -> Unit = {},
    ) = fs.atomikYaz(hedef, iptalDenetimi) { sink ->
        yaz(ad, aciklama, ogeler, yaziTipleri, secenekler, iptalDenetimi) { sink.writeUtf8(it) }
    }

    private fun icindekilerHtml(girdiler: List<Pair<String, String>>): String {
        val ogeler = girdiler.joinToString("") { (b, c) -> "<li><a href=\"#$c\">${kacis(b)}</a></li>\n" }
        return "<div class=\"toc\">\n<h2>${kacis(metinler.icindekiler)}</h2>\n<ul>\n$ogeler\n</ul>\n</div>"
    }

    private fun baslik(ad: String, aciklama: String, yaziTipleri: List<YaziTipi>, dil: String, kapak: KapakGorseli? = null): String {
        val kapakHtml = if (kapak != null) {
            "<div class=\"cover\"><img src=\"${kapak.veriAdresi()}\" class=\"cover-image\" alt=\"${kacis(metinler.kapak)}\"/></div>\n"
        } else ""
        val guvenliAd = kacis(ad)
        val guvenliAciklama = kacis(aciklama)
        val aciklamaMeta = if (guvenliAciklama.isNotEmpty()) "\n<meta name=\"description\" content=\"$guvenliAciklama\">" else ""
        val aciklamaHtml = if (guvenliAciklama.isNotEmpty()) "\n<p class=\"description\" dir=\"auto\">$guvenliAciklama</p>" else ""
        val fontlar = YaziTipi.fontFaceCss(yaziTipleri, YaziTipi::veriAdresi)
        return """<!DOCTYPE html>
<html${kokOznitelikleri(dil)}>
<head>
<meta charset="utf-8">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src data:; style-src 'unsafe-inline'; font-src data:">
<meta name="viewport" content="width=device-width, initial-scale=1.0">$aciklamaMeta
<title>$guvenliAd</title>
<style>
$fontlar
body {
    font-family: Georgia, serif;
    max-width: 800px;
    margin: 0 auto;
    padding: 2em;
    line-height: 1.8;
    color: #333;
    background: #fafafa;
}
h1 {
    text-align: center;
    border-bottom: 2px solid #666;
    padding-bottom: 0.5em;
}
h2 {
    font-size: 1.2em;
    border-bottom: 1px solid #ccc;
    padding-bottom: 0.3em;
    margin-top: 2em;
}
.section {
    margin-bottom: 2em;
}
.toc {
    background: #f0f0f0;
    padding: 1em 2em;
    border-radius: 5px;
    margin-bottom: 2em;
}
.toc ul {
    list-style: none;
    padding: 0;
}
.toc li {
    margin: 0.3em 0;
}
.toc a {
    color: #2563eb;
    text-decoration: none;
}
.toc a:hover {
    text-decoration: underline;
}
[lang="ar"], [dir="rtl"] {
    direction: rtl;
    text-align: right;
    font-family: "Amiri", "Scheherazade New", "Noto Naskh Arabic", "Traditional Arabic", serif;
    font-size: 1.2em;
    line-height: 2;
}
.description {
    text-align: center;
    color: #666;
    font-size: 1.1em;
    margin-bottom: 1.5em;
}
.cover { text-align: center; margin: 0 0 2em; }
.cover .cover-image { max-width: 100%; max-height: 80vh; height: auto; }
</style>
</head>
<body>
$kapakHtml<h1 dir="auto">$guvenliAd</h1>$aciklamaHtml"""
    }
}

/** PDF teması; masaüstü PDF_THEMES ("light", "dark", "both"). */
enum class PdfTema(val ayarDegeri: String) {
    ACIK("light"), KOYU("dark"), IKISI("both");

    companion object {
        /** Geçersiz değer açık temaya düşer. */
        fun ayardan(deger: String?): PdfTema = entries.firstOrNull { it.ayarDegeri == deger } ?: ACIK

        const val KOYU_EKI = "-koyu"

        /** Koyu PDF'in yolu: ad sonuna "-koyu" eklenir. */
        fun koyuYol(yol: Path): Path {
            val ad = yol.name
            val nokta = ad.lastIndexOf('.')
            val yeni = if (nokta > 0) ad.substring(0, nokta) + KOYU_EKI + ad.substring(nokta) else ad + KOYU_EKI
            return yol.parent?.div(yeni) ?: yeni.toPath()
        }

        /** Temaya göre üretilecek (yol, tek tema) çiftleri; "ikisi birden" iki ayrı PDF demektir. */
        fun ciktilar(yol: Path, tema: PdfTema): List<Pair<Path, PdfTema>> = when (tema) {
            ACIK -> listOf(yol to ACIK)
            KOYU -> listOf(koyuYol(yol) to KOYU)
            IKISI -> listOf(yol to ACIK, koyuYol(yol) to KOYU)
        }
    }
}

/** PDF seçenekleri; masaüstü proje "pdf" ayarları. */
data class PdfSecenekleri(
    val kapakDahil: Boolean = true,
    val icindekilerDahil: Boolean = true,
    val yaziBoyutu: Int = 12,
    /** Belgenin (başlık, içindekiler) dili; null ise metinlerin dili. */
    val dil: String? = null,
)

/**
 * PDF'e basılacak HTML'i üretir (masaüstü pdf_exporter.py). Basım
 * platformda yapılır (Android'de WebView). Koyu temada kaynaktaki koyu
 * yazı renkleri koyu zeminde kaybolmasın diye içerik [koyuRenkDuzelt]
 * ile geçirilir; masaüstünde adjust_html_colors(min_lightness=0.70,
 * max_bg_lightness=0.22) çağrısıdır.
 */
class PdfHtmlUretici(
    /** null ise [PdfSecenekleri.dil] diline göre hazır metinler kullanılır. */
    private val sabitMetinler: DisaAktarmaMetinleri? = null,
    private val koyuRenkDuzelt: (String) -> String = KontrastKoruma::koyuPdfIcin,
    /**
     * Koyu temada sayfa zemini için tablo kullanılsın mı. Chromium
     * (Android WebView) @page zeminini boyamadığı için true; @page
     * zeminini boyayan basıcılarda (masaüstü OpenHTMLToPDF) false verilir
     * ve bölümler normal blok akışında kalır (Python WeasyPrint gibi).
     */
    private val koyuSayfaTablosu: Boolean = true,
) {
    fun uret(
        ad: String,
        aciklama: String,
        ogeler: List<DisaAktarmaOgesi>,
        tema: PdfTema,
        kapak: KapakGorseli? = null,
        yaziTipleri: List<YaziTipi> = emptyList(),
        secenekler: PdfSecenekleri = PdfSecenekleri(),
        /** Her bölümde çağrılır; iptal edilen üretim fırlatarak durur. */
        iptalDenetimi: () -> Unit = {},
    ): String {
        require(tema != PdfTema.IKISI) { "Tek PDF tek temayla üretilir; PdfTema.ciktilar kullanın" }
        val boyut = secenekler.yaziBoyutu.takeIf { it in 6..72 } ?: 12
        val tablolu = tema == PdfTema.KOYU && koyuSayfaTablosu
        val metinler = sabitMetinler ?: DisaAktarmaMetinleri.dilIcin(secenekler.dil ?: "tr")
        val dil = DilBilgisi.kod(secenekler.dil ?: metinler.dil).ifEmpty { "tr" }
        // Her blok ve ardından sayfa sonu gelip gelmediği
        val bloklar = mutableListOf<Pair<String, Boolean>>()
        if (secenekler.kapakDahil && kapak != null) {
            bloklar += ("\n<div class=\"cover-page\" id=\"$KAPAK_CAPASI\">\n    <img src=\"${kapak.veriAdresi()}\" class=\"cover-image\" alt=\"${kacis(metinler.kapak)}\"/>\n" +
                "    <h1 dir=\"auto\">${kacis(ad)}</h1>\n    <p dir=\"auto\">${kacis(aciklama)}</p>\n</div>") to true
        } else {
            val acik = if (aciklama.isNotEmpty()) "<p dir=\"auto\">${kacis(aciklama)}</p>" else ""
            bloklar += "<div class=\"cover-page\" id=\"$KAPAK_CAPASI\"><h1 dir=\"auto\">${kacis(ad)}</h1>$acik</div>" to true
        }
        val icindekiler = mutableListOf<Pair<String, String>>()
        for ((i, o) in ogeler.withIndex()) {
            iptalDenetimi()
            val baslik = metinler.baslik(o)
            val capa = "section_$i"
            icindekiler += baslik to capa
            var icerik = bolumIcerigiHazirla(o, i, metinler)
            icerik = HtmlIsleyici.arapcayiSar(icerik)
            if (tema == PdfTema.KOYU) icerik = koyuRenkDuzelt(icerik)
            bloklar += bolumKabi(capa, baslik, icerik, o.dil, dil) to false
        }
        if (secenekler.icindekilerDahil && icindekiler.isNotEmpty()) {
            val li = icindekiler.joinToString("") { (b, c) -> "<li><a href=\"#$c\">${kacis(b)}</a></li>\n" }
            // Kapak ya da başlık sayfasından sonra
            bloklar.add(1, "\n<div class=\"toc\" id=\"$ICINDEKILER_CAPASI\">\n    <h2>${kacis(metinler.icindekiler)}</h2>\n    <ul>\n$li    </ul>\n</div>" to true)
        }
        val bas = baslik(ad, boyut, tema, yaziTipleri, dil, tablolu)
        val govde = if (tablolu) {
            // Her blok ayrı satırdır: sayfa sonları satırlar arasında uygulanır,
            // içerikteki tablolar tek dev hücreye sıkışmadan bölünür
            KOYU_SAYFA_ACILIS + bloklar.joinToString("\n") { (b, son) ->
                "<tr${if (son) " class=\"sayfa-sonu\"" else ""}><td class=\"koyu-icerik\">$b</td></tr>"
            } + KOYU_SAYFA_KAPANIS
        } else {
            bloklar.joinToString("\n") { it.first }
        }
        return "$bas\n$govde\n</body></html>"
    }

    /** Bu üreticinin [uret] ile yazdığı belgenin yer imleri: (başlık, çapa). */
    fun yerImleri(ad: String, ogeler: List<DisaAktarmaOgesi>, secenekler: PdfSecenekleri = PdfSecenekleri()): List<Pair<String, String>> =
        yerImleri(ad, ogeler, secenekler, sabitMetinler ?: DisaAktarmaMetinleri.dilIcin(secenekler.dil ?: "tr"))

    companion object {
        /** Kapak ya da başlık sayfasının çapası (PDF yer imi). */
        const val KAPAK_CAPASI = "kapak"
        /** İçindekiler bölümünün çapası (PDF yer imi). */
        const val ICINDEKILER_CAPASI = "icindekiler"

        private const val KOYU_SAYFA_ACILIS = "<table class=\"koyu-sayfa\" role=\"presentation\">" +
            "<thead><tr><td class=\"koyu-bosluk\"></td></tr></thead>" +
            "<tfoot><tr><td class=\"koyu-bosluk\"></td></tr></tfoot>" +
            "<tbody>"
        private const val KOYU_SAYFA_KAPANIS = "</tbody></table>"

        /**
         * PDF okuyucunun yan panelindeki yer imleri (Python WeasyPrint h1
         * ve h2 yer imleri): kapak başlığı, içindekiler ve her bölüm.
         * Dönüş: (başlık, çapa) sırası.
         */
        internal fun yerImleri(ad: String, ogeler: List<DisaAktarmaOgesi>, secenekler: PdfSecenekleri, metinler: DisaAktarmaMetinleri): List<Pair<String, String>> {
            val sonuc = mutableListOf(ad to KAPAK_CAPASI)
            if (secenekler.icindekilerDahil && ogeler.isNotEmpty()) sonuc += metinler.icindekiler to ICINDEKILER_CAPASI
            ogeler.forEachIndexed { i, o -> sonuc += metinler.baslik(o) to "section_$i" }
            return sonuc
        }
    }

    /*
     * Tablolu koyu tema: Chromium (Android WebView) @page zeminini
     * boyamaz; 2 cm sayfa boşluğu beyaz kalırdı. Sayfa boşluğu sıfırlanır,
     * kök zemin bütün sayfayı kaplar; boşluklar her sayfada tekrar eden
     * tablo başlığı ve altlığıyla (thead/tfoot) ve hücre dolgusuyla
     * verilir. Sayfa sonları hücre içinde değil satırlar arasında olur.
     * Tablosuz koyu temada @page zemini boyanır, kenar boşluğu korunur.
     */
    private fun koyuCss(tablolu: Boolean): String = (
        if (tablolu) {
            """
@page { margin: 0; background: ${KoyuPdfRenkleri.ZEMIN}; }
table.koyu-sayfa { width: 100%; border-collapse: collapse; border-spacing: 0; }
td.koyu-bosluk { height: 2cm; padding: 0; }
td.koyu-icerik { padding: 0 2cm; vertical-align: top; }
tr.sayfa-sonu { break-after: page; page-break-after: always; }
td.koyu-icerik > .cover-page, td.koyu-icerik > .toc { page-break-after: auto; break-after: auto; }
"""
        } else {
            """
@page { margin: 2cm; background-color: ${KoyuPdfRenkleri.ZEMIN}; }
"""
        }
        ) + """html, body { background: ${KoyuPdfRenkleri.ZEMIN}; color: ${KoyuPdfRenkleri.YAZI}; }
html { -webkit-print-color-adjust: exact; print-color-adjust: exact; }
h2 { border-bottom-color: ${KoyuPdfRenkleri.BASLIK_CIZGISI}; }
a { color: ${KoyuPdfRenkleri.BAGLANTI}; }
sup { color: ${KoyuPdfRenkleri.VURGU}; }
"""

    private fun baslik(ad: String, boyut: Int, tema: PdfTema, yaziTipleri: List<YaziTipi>, dil: String, tablolu: Boolean): String {
        val fontlar = YaziTipi.fontFaceCss(yaziTipleri, YaziTipi::veriAdresi)
        return """<!DOCTYPE html>
<html${kokOznitelikleri(dil)}>
<head>
<meta charset="utf-8">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src data:; style-src 'unsafe-inline'; font-src data:">
<title>${kacis(ad)}</title>
<style>
$fontlar
@page {
    size: A4;
    margin: 2cm;
}
body {
    font-family: serif;
    font-size: ${boyut}pt;
    line-height: 1.6;
    margin: 0;
}
h2 {
    font-size: 1.3em;
    page-break-after: avoid;
    border-bottom: 1px solid #999;
    padding-bottom: 0.3em;
}
.section {
    page-break-before: auto;
    margin-bottom: 2em;
}
.cover-page {
    page-break-after: always;
    text-align: center;
    padding-top: 2cm;
}
.cover-page .cover-image {
    max-width: 80%;
    max-height: 60vh;
    margin-bottom: 2em;
}
.cover-page h1 {
    font-size: 2em;
    margin-top: 1em;
}
.toc {
    page-break-after: always;
}
.toc h2 {
    border: none;
}
.toc ul {
    list-style: none;
    padding: 0;
}
.toc li {
    margin: 0.3em 0;
}
[lang="ar"], [dir="rtl"] {
    direction: rtl;
    text-align: right;
    font-family: "Amiri", "Amiri Quran", "Scheherazade New", "Noto Naskh Arabic", "Traditional Arabic", "Noto Sans Arabic", serif;
    font-size: 1.2em;
    line-height: 2;
}
${if (tema == PdfTema.KOYU) koyuCss(tablolu) else ""}
</style>
</head>
<body>"""
    }
}

/** Koyu PDF renkleri: zemine karşı WCAG AA (4.5:1) üstünde karşıtlık. */
object KoyuPdfRenkleri {
    const val ZEMIN = "#1e1e24"
    const val YAZI = "#e6e6ec"
    const val BASLIK_CIZGISI = "#8a8a9a"
    const val BAGLANTI = "#8cb4ff"
    const val VURGU = "#f2c46d"
}
