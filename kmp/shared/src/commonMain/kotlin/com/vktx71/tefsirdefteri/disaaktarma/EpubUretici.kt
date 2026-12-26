package com.vktx71.tefsirdefteri.disaaktarma

import com.vktx71.tefsirdefteri.html.Html
import com.vktx71.tefsirdefteri.html.Html.kacis
import kotlin.time.Clock
import okio.FileSystem
import okio.Path

/** EPUB seçenekleri; masaüstü proje "epub" ayarları ve çağrı seçenekleri. */
data class EpubSecenekleri(
    val kapakDahil: Boolean = true,
    /** Kapalıyken gezinme belgesi yine üretilir (EPUB 3 zorunlu) ama okuma sırasına girmez. */
    val icindekilerDahil: Boolean = true,
    /** Belgenin (başlık, kapak, içindekiler) dili; null ise metinlerin dili. */
    val dil: String? = null,
)

/**
 * EPUB 3 üretici; masaüstü src/exporters/epub_exporter.py (ebooklib)
 * çıktısının karşılığı. Kapak sayfası, başlık sayfası, isteğe bağlı
 * içindekiler, gömülü Amiri ve bölümlerden oluşur. Uzun içerik
 * parçalanır, başlık yalnız ilk parçada yer alır. Bölümler sırayla
 * işlenip doğrudan arşive yazılır; dosyaya yazarken arşiv gövdesi
 * bellekte tutulmaz.
 */
class EpubUretici(
    private val metinler: DisaAktarmaMetinleri = DisaAktarmaMetinleri(),
    /** dcterms:modified değeri; null ise şimdiki zaman (testler sabit verir). */
    private val degistirilme: String? = null,
) {
    private class Bolum(val dosya: String, val kimlik: String, val baslik: String, val ilkParca: Boolean)

    /** Bellekte üretir (küçük kitaplar ve testler için). */
    fun uret(
        ad: String,
        aciklama: String,
        ogeler: List<DisaAktarmaOgesi>,
        kapak: KapakGorseli? = null,
        yaziTipleri: List<YaziTipi> = emptyList(),
        secenekler: EpubSecenekleri = EpubSecenekleri(),
        ilerleme: DisaAktarmaIlerlemesi = { _, _ -> },
    ): ByteArray {
        val zip = ZipYazici()
        yaz(zip, ad, aciklama, ogeler, kapak, yaziTipleri, secenekler, {}, ilerleme)
        return zip.baytlar()
    }

    /**
     * Üretip [hedef] dosyasına atomik yazar; arşiv bu denemeye özgü geçici
     * dosyaya akıtılır. [iptalDenetimi] her bölümde ve dosya yayımlanmadan
     * önce çağrılır; fırlatırsa hedef değişmez.
     */
    fun dosyayaYaz(
        fs: FileSystem,
        hedef: Path,
        ad: String,
        aciklama: String,
        ogeler: List<DisaAktarmaOgesi>,
        kapak: KapakGorseli? = null,
        yaziTipleri: List<YaziTipi> = emptyList(),
        secenekler: EpubSecenekleri = EpubSecenekleri(),
        iptalDenetimi: () -> Unit = {},
        ilerleme: DisaAktarmaIlerlemesi = { _, _ -> },
    ) {
        fs.atomikYaz(hedef, iptalDenetimi) { cikti ->
            val zip = ZipYazici(cikti)
            yaz(zip, ad, aciklama, ogeler, kapak, yaziTipleri, secenekler, iptalDenetimi, ilerleme)
            zip.bitir()
        }
    }

    private fun yaz(
        zip: ZipYazici,
        ad: String,
        aciklama: String,
        ogeler: List<DisaAktarmaOgesi>,
        kapak: KapakGorseli?,
        yaziTipleri: List<YaziTipi>,
        secenekler: EpubSecenekleri,
        iptalDenetimi: () -> Unit,
        ilerleme: DisaAktarmaIlerlemesi,
    ) {
        val dil = DilBilgisi.kod(secenekler.dil ?: metinler.dil).ifEmpty { "tr" }
        ilerleme(0, DisaAktarmaAdimi.HAZIRLANIYOR)
        zip.ekle("mimetype", "application/epub+zip".encodeToByteArray(), saklanmis = true)
        zip.ekle("META-INF/container.xml", CONTAINER)

        val kapakVar = secenekler.kapakDahil && kapak != null
        val kapakAdi = kapak?.let { "cover${it.uzanti}" }
        if (kapakVar) {
            zip.ekle("EPUB/$kapakAdi", kapak!!.bayt)
            zip.ekle("EPUB/cover_page.xhtml", kapakSayfasi(ad, kapakAdi!!, dil))
        }
        zip.ekle("EPUB/title_page.xhtml", baslikSayfasi(ad, aciklama, dil))
        ilerleme(10, DisaAktarmaAdimi.ISLENIYOR)

        zip.ekle("EPUB/style/default.css", varsayilanCss(yaziTipleri))
        for (y in yaziTipleri) zip.ekle("EPUB/fonts/${y.dosyaAdi}", y.bayt)

        val bolumler = mutableListOf<Bolum>()
        var sayac = 0
        for ((i, o) in ogeler.withIndex()) {
            iptalDenetimi()
            val icerik = if (o.icerikVar) o.icerik else metinler.yerTutucuHtml(o)
            val baslik = metinler.baslik(o)
            // Gövde boyutu bölünmeden önce bütün içerikten bulunur; parçalar aynı ölçüyü kullanır
            val govdePt = EpubBicimi.govdeBoyutuPt(Html.ayristir(icerik).body())
            val parcalar = HtmlIsleyici.buyukHtmliBol(icerik)
            for ((pi, parca) in parcalar.withIndex()) {
                sayac++
                val dosya = "chapter_${sayac.toString().padStart(4, '0')}.xhtml"
                val duzeltilmis = HtmlIsleyici.dileGoreKodlamaDuzelt(parca, o.dil)
                var temiz = HtmlIsleyici.ayetIsaretleriniTemizle(duzeltilmis)
                temiz = ArapcaCeviriYazi.cevir(temiz)
                temiz = HtmlIsleyici.epubIcinTemizle(temiz, govdePt)
                // Başlık belgenin dilindedir; kaynağın dil ve yönü yalnız içeriği sarar
                val oz = DilBilgisi.bolumOznitelikleri(o.dil, dil)
                val icGovde = if (oz.isNotEmpty()) "<div$oz>$temiz</div>" else temiz
                val govde = if (pi == 0) "<h2>${kacis(baslik)}</h2>\n$icGovde" else icGovde
                val sayfaBasligi = if (pi == 0) baslik else "$baslik ${metinler.devam}"
                zip.ekle("EPUB/$dosya", xhtmlBelge(sayfaBasligi, xhtmlGovde(govde), dil, stil = true))
                bolumler += Bolum(dosya, "chapter_$sayac", sayfaBasligi, pi == 0)
            }
            if (ogeler.isNotEmpty()) ilerleme(10 + (i + 1) * 80 / ogeler.size, DisaAktarmaAdimi.ISLENIYOR)
        }

        iptalDenetimi()
        ilerleme(90, DisaAktarmaAdimi.YAZILIYOR)
        val icindekiler = bolumler.filter { it.ilkParca }
        zip.ekle("EPUB/nav.xhtml", nav(ad, icindekiler, dil))
        zip.ekle("EPUB/toc.ncx", ncx(ad, icindekiler))
        zip.ekle("EPUB/content.opf", opf(ad, aciklama, kapakVar, kapakAdi, kapak?.mime, yaziTipleri, bolumler, secenekler, dil))
        ilerleme(100, DisaAktarmaAdimi.TAMAMLANDI)
    }

    private fun kimlikAdi(ad: String): String = "tefsir-defteri-$ad"

    private fun opf(
        ad: String,
        aciklama: String,
        kapakVar: Boolean,
        kapakAdi: String?,
        kapakMime: String?,
        yaziTipleri: List<YaziTipi>,
        bolumler: List<Bolum>,
        s: EpubSecenekleri,
        dil: String,
    ): String = buildString {
        val zaman = degistirilme ?: Clock.System.now().toString().substringBefore('.').removeSuffix("Z") + "Z"
        append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
        append("<package xmlns=\"http://www.idpf.org/2007/opf\" unique-identifier=\"id\" version=\"3.0\" xml:lang=\"$dil\">\n")
        append("  <metadata xmlns:dc=\"http://purl.org/dc/elements/1.1/\" xmlns:opf=\"http://www.idpf.org/2007/opf\">\n")
        append("    <dc:identifier id=\"id\">${kacis(kimlikAdi(ad))}</dc:identifier>\n")
        append("    <dc:title>${kacis(ad)}</dc:title>\n")
        append("    <dc:language>$dil</dc:language>\n")
        if (aciklama.isNotEmpty()) append("    <dc:description>${kacis(aciklama)}</dc:description>\n")
        append("    <meta property=\"dcterms:modified\">$zaman</meta>\n")
        if (kapakVar) append("    <meta name=\"cover\" content=\"cover-img\"/>\n")
        append("  </metadata>\n  <manifest>\n")
        if (kapakVar) {
            append("    <item href=\"$kapakAdi\" id=\"cover-img\" media-type=\"$kapakMime\" properties=\"cover-image\"/>\n")
            append("    <item href=\"cover_page.xhtml\" id=\"cover_page\" media-type=\"application/xhtml+xml\"/>\n")
        }
        append("    <item href=\"title_page.xhtml\" id=\"title_page\" media-type=\"application/xhtml+xml\"/>\n")
        append("    <item href=\"style/default.css\" id=\"style\" media-type=\"text/css\"/>\n")
        for (y in yaziTipleri) {
            val k = "font-" + y.dosyaAdi.substringBeforeLast('.')
            append("    <item href=\"fonts/${y.dosyaAdi}\" id=\"$k\" media-type=\"${YaziTipi.MIME}\"/>\n")
        }
        for (b in bolumler) append("    <item href=\"${b.dosya}\" id=\"${b.kimlik}\" media-type=\"application/xhtml+xml\"/>\n")
        append("    <item href=\"toc.ncx\" id=\"ncx\" media-type=\"application/x-dtbncx+xml\"/>\n")
        append("    <item href=\"nav.xhtml\" id=\"nav\" media-type=\"application/xhtml+xml\" properties=\"nav\"/>\n")
        // Sağdan sola belge dilinde okuyucu sayfaları sağdan sola çevirir (EPUB 3 page-progression-direction)
        val sayfaYonu = if (DilBilgisi.sagdanSolaMi(dil)) " page-progression-direction=\"rtl\"" else ""
        append("  </manifest>\n  <spine toc=\"ncx\"$sayfaYonu>\n")
        if (kapakVar) append("    <itemref idref=\"cover_page\"/>\n")
        append("    <itemref idref=\"title_page\"/>\n")
        if (s.icindekilerDahil) append("    <itemref idref=\"nav\"/>\n")
        for (b in bolumler) append("    <itemref idref=\"${b.kimlik}\"/>\n")
        append("  </spine>\n</package>\n")
    }

    private fun nav(ad: String, icindekiler: List<Bolum>, dil: String): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<!DOCTYPE html>\n")
        append("<html xmlns=\"http://www.w3.org/1999/xhtml\" xmlns:epub=\"http://www.idpf.org/2007/ops\" lang=\"$dil\" xml:lang=\"$dil\"${yon(dil)}>\n")
        append("<head><title>${kacis(ad)}</title></head>\n<body>\n")
        append("<nav epub:type=\"toc\" id=\"id\" role=\"doc-toc\">\n<h2>${kacis(metinler.icindekiler)}</h2>\n<ol>\n")
        for (b in icindekiler) append("<li><a href=\"${b.dosya}\">${kacis(b.baslik)}</a></li>\n")
        append("</ol>\n</nav>\n</body>\n</html>\n")
    }

    private fun ncx(ad: String, icindekiler: List<Bolum>): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
        append("<ncx xmlns=\"http://www.daisy.org/z3986/2005/ncx/\" version=\"2005-1\">\n<head>\n")
        append("<meta content=\"${kacis(kimlikAdi(ad))}\" name=\"dtb:uid\"/>\n<meta content=\"${if (icindekiler.isEmpty()) 0 else 1}\" name=\"dtb:depth\"/>\n")
        append("<meta content=\"0\" name=\"dtb:totalPageCount\"/>\n<meta content=\"0\" name=\"dtb:maxPageNumber\"/>\n</head>\n")
        append("<docTitle><text>${kacis(ad)}</text></docTitle>\n<navMap>\n")
        for ((i, b) in icindekiler.withIndex()) {
            val no = b.kimlik.removePrefix("chapter_")
            append("<navPoint id=\"ch$no\" playOrder=\"${i + 1}\"><navLabel><text>${kacis(b.baslik)}</text></navLabel>")
            append("<content src=\"${b.dosya}\"/></navPoint>\n")
        }
        append("</navMap>\n</ncx>\n")
    }

    private fun baslikSayfasi(ad: String, aciklama: String, dil: String): String {
        val acik = if (aciklama.isNotEmpty()) "<p dir=\"auto\">${kacis(aciklama)}</p>" else ""
        val stil = "<style>\nbody { margin: 2em; text-align: center; }\n" +
            "h1 { font-size: 1.8em; margin-top: 3em; margin-bottom: 1em; }\n" +
            "p { font-size: 1.1em; line-height: 1.6; text-align: center; color: #767676; }\n</style>"
        return xhtmlBelge(ad, "<h1 dir=\"auto\">${kacis(ad)}</h1>\n$acik", dil, stil = false, ekBas = stil)
    }

    private fun kapakSayfasi(ad: String, kapakAdi: String, dil: String): String {
        val stil = "<style>\nbody { margin: 0; padding: 0; text-align: center; }\n" +
            ".cover-image { max-width: 100%; max-height: 100vh; display: block; margin: 0 auto; }\n</style>"
        return xhtmlBelge(
            ad,
            "<img src=\"${kacis(kapakAdi)}\" alt=\"${kacis(metinler.kapak)}\" class=\"cover-image\"/>",
            dil, stil = false, ekBas = stil,
        )
    }

    private fun xhtmlBelge(baslik: String, govde: String, dil: String, stil: Boolean, ekBas: String = ""): String =
        "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<!DOCTYPE html>\n" +
            "<html xmlns=\"http://www.w3.org/1999/xhtml\" xmlns:epub=\"http://www.idpf.org/2007/ops\" lang=\"$dil\" xml:lang=\"$dil\"${yon(dil)}>\n" +
            "<head>\n<title>${kacis(baslik)}</title>\n" +
            (if (stil) "<link href=\"style/default.css\" rel=\"stylesheet\" type=\"text/css\"/>\n" else "") +
            ekBas + "\n</head>\n<body>\n$govde\n</body>\n</html>\n"

    /** Sağdan sola belge dilinde kök dir özniteliği. */
    private fun yon(dil: String): String = if (DilBilgisi.sagdanSolaMi(dil)) " dir=\"rtl\"" else ""

    /** HTML parçasını iyi biçimli XHTML gövdesine çevirir. */
    private fun xhtmlGovde(html: String): String = Html.govde(Html.xhtmlAyristir(html))

    fun varsayilanCss(yaziTipleri: List<YaziTipi>): String =
        YaziTipi.fontFaceCss(yaziTipleri) { "../fonts/${it.dosyaAdi}" } + """
body {
    font-family: serif;
    line-height: 1.6;
    margin: 1em;
}

h2 {
    font-size: 1.2em;
    margin-bottom: 0.5em;
    border-bottom: 1px solid #767676;
    padding-bottom: 0.3em;
}

[lang="ar"], [dir="rtl"] {
    text-align: right;
    font-family: "Amiri", "Scheherazade New", "Noto Naskh Arabic", "Traditional Arabic", serif;
    font-size: 1.2em;
    line-height: 2;
}

p {
    margin: 0.5em 0;
    text-align: justify;
}
"""

    private companion object {
        const val CONTAINER = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
            "<container xmlns=\"urn:oasis:names:tc:opendocument:xmlns:container\" version=\"1.0\">\n" +
            "  <rootfiles>\n    <rootfile media-type=\"application/oebps-package+xml\" full-path=\"EPUB/content.opf\"/>\n" +
            "  </rootfiles>\n</container>\n"
    }
}
