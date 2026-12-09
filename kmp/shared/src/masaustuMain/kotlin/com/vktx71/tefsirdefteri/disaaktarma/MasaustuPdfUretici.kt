package com.vktx71.tefsirdefteri.disaaktarma

import com.openhtmltopdf.bidi.support.ICUBidiReorderer
import com.openhtmltopdf.bidi.support.ICUBidiSplitter
import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder
import com.vktx71.tefsirdefteri.uygulama.PdfBasici
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okio.Path
import okio.Path.Companion.toPath
import org.jsoup.Jsoup
import org.jsoup.helper.W3CDom

/**
 * Masaüstü (Linux, Windows) PDF üreticisi. HTML ortak [PdfHtmlUretici]
 * ile kurulur, OpenHTMLToPDF (PDFBox) ile sisteme bağımlı olmadan basılır;
 * tarayıcı, wkhtmltopdf ya da LibreOffice gerekmez.
 *
 * - Arapça: Amiri gömülür; ICU ile çift yönlü metin bölünür ve harfler
 *   bitişik biçimlerine çevrilir.
 * - Latin metin gömülü DejaVu Serif ile basılır; Türkçe harfler sistemin
 *   yazı tiplerine veya PDF'in yerleşik Latin kodlamasına bağımlı değildir.
 * - Koyu tema: sayfa zemini @page ile boyanır, bölümler normal akışta kalır;
 *   renkler ortak [KontrastKoruma] süzgecinden geçer.
 * - Güvenlik: yalnız `data:` adresleri yüklenir; içerikteki ağ ya da
 *   dosya adresleri hiç açılmaz.
 * - PDF aynı klasörde geçici dosyaya yazılıp atomik olarak yerine konur;
 *   yarıda kalan üretim önceki PDF'e dokunmaz.
 */
class MasaustuPdfUretici(
    // OpenHTMLToPDF @page zeminini boyar; koyu temada sayfa tablosu gerekmez
    private val htmlUretici: PdfHtmlUretici = PdfHtmlUretici(koyuSayfaTablosu = false),
) {
    /** [PdfBasici] olarak kullanım (platform hizmetleri bunu verir). */
    fun basici(): PdfBasici = PdfBasici { hedef, ad, aciklama, ogeler, tema, kapak, yaziTipleri, secenekler, ilerleme ->
        uret(hedef, ad, aciklama, ogeler, tema, kapak, yaziTipleri, secenekler, ilerleme)
    }

    /**
     * [tema] [PdfTema.IKISI] ise iki ayrı dosya üretir (koyusu "-koyu"
     * ekli). Yazılan dosyaları döndürür.
     */
    suspend fun uret(
        hedef: Path,
        ad: String,
        aciklama: String,
        ogeler: List<DisaAktarmaOgesi>,
        tema: PdfTema,
        kapak: KapakGorseli? = null,
        yaziTipleri: List<YaziTipi> = emptyList(),
        secenekler: PdfSecenekleri = PdfSecenekleri(),
        ilerleme: DisaAktarmaIlerlemesi = { _, _ -> },
    ): List<Path> {
        ilerleme(0, DisaAktarmaAdimi.HAZIRLANIYOR)
        val ciktilar = PdfTema.ciktilar(hedef, tema)
        val yazilan = mutableListOf<Path>()
        val pay = 100 / ciktilar.size
        for ((i, cikti) in ciktilar.withIndex()) {
            currentCoroutineContext().ensureActive()
            val (yol, tekTema) = cikti
            val taban = i * pay
            ilerleme(taban + pay / 10, DisaAktarmaAdimi.ISLENIYOR)
            val html = withContext(Dispatchers.Default) {
                val b = coroutineContext
                htmlUretici.uret(ad, aciklama, ogeler, tekTema, kapak, yaziTipleri, secenekler) { b.ensureActive() }
            }
            ilerleme(taban + pay / 3, DisaAktarmaAdimi.YAZILIYOR)
            htmldenPdf(html, File(yol.toString()), yaziTipleri, tekTema == PdfTema.KOYU)
            yazilan += yol
            ilerleme(taban + pay, DisaAktarmaAdimi.ISLENIYOR)
        }
        ilerleme(100, DisaAktarmaAdimi.TAMAMLANDI)
        return yazilan
    }

    /** Hazır HTML'i [hedef] PDF'ine basar (geçici dosya ve atomik yayımlama). */
    suspend fun htmldenPdf(html: String, hedef: File, yaziTipleri: List<YaziTipi>, koyu: Boolean) {
        val xhtml = withContext(Dispatchers.Default) { masaustuIcinHazirla(html, koyu) }
        withContext(Dispatchers.IO) {
            val gecici = geciciDosya(hedef)
            try {
                gecici.outputStream().buffered().use { cikis ->
                    val b = PdfRendererBuilder()
                    b.useFastMode()
                    b.useUnicodeBidiSplitter(ICUBidiSplitter.ICUBidiSplitterFactory())
                    b.useUnicodeBidiReorderer(ICUBidiReorderer())
                    b.defaultTextDirection(BaseRendererBuilder.TextDirection.LTR)
                    for ((dosya, agirlik) in listOf("DejaVuSerif.ttf" to 400, "DejaVuSerif-Bold.ttf" to 700)) {
                        val bayt = requireNotNull(javaClass.getResourceAsStream("/fonts/$dosya")) {
                            "Paketlenmiş PDF yazı tipi bulunamadı: $dosya"
                        }.use { it.readBytes() }
                        b.useFont({ ByteArrayInputStream(bayt) }, LATIN_AILE, agirlik, BaseRendererBuilder.FontStyle.NORMAL, true)
                    }
                    for (y in yaziTipleri) {
                        val agirlik = if (y.agirlik == "bold") 700 else 400
                        val bayt = y.bayt
                        b.useFont({ ByteArrayInputStream(bayt) }, YaziTipi.AILE, agirlik, BaseRendererBuilder.FontStyle.NORMAL, true)
                    }
                    // Yalnız gömülü veri adresleri; ağ ve dosya erişimi kapalı
                    b.useUriResolver { _, uri -> uri?.takeIf { it.startsWith("data:") } }
                    b.withW3cDocument(W3CDom().fromJsoup(Jsoup.parse(xhtml).also(::yaziTipiZinciriniKoru).also(::yerImleriEkle)), BELGE_KOKENI)
                    b.toStream(cikis)
                    b.run()
                }
                ensureActive()
                sondakiBosSayfalariAt(gecici)
                yayimla(gecici, hedef)
            } finally {
                if (gecici.exists()) gecici.delete()
            }
        }
    }

    companion object {
        init {
            // Kitaplığın CSS ve yükleme günlükleri uygulama ve komut satırı çıktısına karışmasın
            com.openhtmltopdf.util.XRLog.setLoggingEnabled(false)
        }

        /** Göreli adresler bu kökten çözülür; hiçbiri açılmaz. */
        const val BELGE_KOKENI = "https://tefsirdefteri.invalid/"
        private const val LATIN_AILE = "DejaVu Serif"

        /**
         * PDF okuyucunun yan panelindeki içindekiler (/Outlines): her bölüm
         * başlığı kendi çapasına giden bir yer imi olur. OpenHTMLToPDF
         * yer imlerini başlıktaki `<bookmarks>` öğesinden okur; HTML
         * ayrıştırıcısı bilinmeyen öğeyi gövdeye taşıyacağından ayrıştırmadan
         * sonra DOM üzerinde eklenir.
         */
        internal fun yerImleriEkle(belge: org.jsoup.nodes.Document) {
            val basliklar = belge.select("div.section[id] > h2")
            val kapak = belge.selectFirst("div.cover-page")
            if (basliklar.isEmpty() && kapak?.selectFirst("h1") == null) return
            val kok = belge.head().appendElement("bookmarks")
            // Kapak başlığı (Python WeasyPrint'in h1 yer imi)
            kapak?.selectFirst("h1")?.let { h1 ->
                if (kapak.id().isEmpty()) kapak.attr("id", PdfHtmlUretici.KAPAK_CAPASI)
                kok.appendElement("bookmark").attr("name", yerImiAdi(h1.text())).attr("href", "#${kapak.id()}")
            }
            belge.selectFirst("div.toc")?.let { toc ->
                if (toc.id().isEmpty()) toc.attr("id", "icindekiler")
                kok.appendElement("bookmark").attr("name", yerImiAdi(toc.selectFirst("h2")?.text().orEmpty())).attr("href", "#${toc.id()}")
            }
            for (h in basliklar) {
                val kimlik = h.parent()?.id() ?: continue
                kok.appendElement("bookmark").attr("name", yerImiAdi(h.text())).attr("href", "#$kimlik")
            }
        }

        private val YAZI_TIPI_BILDIRIMI = Regex("""(?i)(^|;)\s*font(-family)?\s*:[^;]*""")

        /**
         * Kaynak HTML'in yazı tipi ayarlarını çıkarır. Kaynaklar satır içi
         * `font-family: "Traditional Arabic"`, `font: 14px Tahoma` ya da
         * `<font face>` taşır; OpenHTMLToPDF bu adları tanımadığında
         * zincirdeki gömülü yazı tiplerine değil yerleşik Times'a (WinAnsi)
         * düşer ve "ı", "ş" gibi harfler "#" olur. Seçim yalnız belge
         * stilindeki zincirle yapılsın: Latin için DejaVu Serif, Arapça için
         * Amiri; her harf kapsayan ilk yazı tipinden basılır.
         */
        internal fun yaziTipiZinciriniKoru(belge: org.jsoup.nodes.Document) {
            for (e in belge.body().select("[style]")) {
                val yeni = YAZI_TIPI_BILDIRIMI.replace(e.attr("style"), "$1").trim(' ', ';')
                if (yeni.isEmpty()) e.removeAttr("style") else e.attr("style", yeni)
            }
            belge.body().select("font[face]").removeAttr("face")
            // İçerik içinde kalmış stil blokları da zinciri bozmasın
            for (st in belge.body().select("style")) {
                st.html(Regex("(?i)font(-family)?\\s*:[^;}]*;?").replace(st.html(), ""))
            }
        }

        /**
         * Yer imi adı birleşik (NFC) Unicode olur: ayrık işaretli "I + ̇"
         * gibi yazımları bazı PDF okuyucular (Windows) işaretsiz gösterir.
         */
        internal fun yerImiAdi(metin: String): String =
            java.text.Normalizer.normalize(metin.trim(), java.text.Normalizer.Form.NFC)

        private val FONT_FACE = Regex("""@font-face\s*\{[^}]*\}""")

        /**
         * Ortak PDF HTML'ini OpenHTMLToPDF'e uyarlar: veri adresli
         * @font-face kuralları çıkarılır (yazı tipleri doğrudan kaydedilir),
         * gövde yazı tipi Amiri olur, koyu sayfa tablosu her sayfada
         * tekrar eder.
         */
        fun masaustuIcinHazirla(html: String, koyu: Boolean): String {
            val ek = buildString {
                append("\nbody { font-family: \"$LATIN_AILE\", \"${YaziTipi.AILE}\", serif; }\n")
                // Arapça bölümlerde Amiri önce gelir; içindeki Türkçe harfler (ı, İ) DejaVu'dan basılır
                append("[lang=\"ar\"], [dir=\"rtl\"] { font-family: \"${YaziTipi.AILE}\", \"$LATIN_AILE\", serif; }\n")
                append(".cover-page .cover-image { max-height: 16cm; }\n")
                // Son bölümün alt boşluğu ya da sondaki boş paragraf yeni boş sayfa açmasın
                append(".section:last-child { margin-bottom: 0; page-break-after: auto; }\n")
                if (koyu) {
                    // Eski tablolu HTML verilirse de sayfa başlığı tekrar etsin
                    append("table.koyu-sayfa { -fs-table-paginate: paginate; }\n")
                    append("@page { background-color: ${KoyuPdfRenkleri.ZEMIN}; }\n")
                }
            }
            val sade = FONT_FACE.replace(html, "")
            val i = sade.indexOf("</style>")
            return if (i < 0) sade else sade.substring(0, i) + ek + sade.substring(i)
        }

        /**
         * Belgenin sonunda metni ve görseli olmayan sayfaları atar (sondaki
         * kenar boşluğu ya da boş paragraf bazen ayrı beyaz sayfa açar).
         */
        internal fun sondakiBosSayfalariAt(dosya: File) {
            org.apache.pdfbox.Loader.loadPDF(dosya).use { pdf ->
                var degisti = false
                while (pdf.numberOfPages > 1) {
                    val n = pdf.numberOfPages
                    val sayfa = pdf.getPage(n - 1)
                    val metin = org.apache.pdfbox.text.PDFTextStripper().apply { startPage = n; endPage = n }.getText(pdf)
                    val gorselVar = sayfa.resources?.xObjectNames?.any() == true
                    if (metin.isNotBlank() || gorselVar) break
                    pdf.removePage(n - 1)
                    degisti = true
                }
                if (degisti) {
                    val ara = File(dosya.parentFile, dosya.name + ".kirp")
                    try {
                        pdf.save(ara)
                    } catch (e: Exception) {
                        ara.delete()
                        throw e
                    }
                    pdf.close()
                    if (!ara.renameTo(dosya)) {
                        ara.copyTo(dosya, overwrite = true)
                        ara.delete()
                    }
                }
            }
        }

        private fun geciciDosya(hedef: File): File {
            val klasor = hedef.absoluteFile.parentFile ?: throw IOException("PDF hedef klasörü yok: $hedef")
            if (!klasor.isDirectory && !klasor.mkdirs() && !klasor.isDirectory) {
                throw IOException("PDF klasörü oluşturulamadı: $klasor")
            }
            CiktiYayimlama.eskiKalintilariTemizle(okio.FileSystem.SYSTEM, hedef.absolutePath.toPath())
            return File.createTempFile(".${hedef.name}.", ".yaziliyor", klasor)
        }

        private fun yayimla(gecici: File, hedef: File) {
            if (!gecici.isFile || gecici.length() == 0L) throw IOException("PDF boş yazıldı")
            CiktiYayimlama.yayimla(gecici.absolutePath.toPath(), hedef.absolutePath.toPath())
        }
    }
}

