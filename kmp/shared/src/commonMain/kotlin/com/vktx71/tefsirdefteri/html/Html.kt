package com.vktx71.tefsirdefteri.html

import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Document
import com.fleeksoft.ksoup.nodes.Element
import com.fleeksoft.ksoup.nodes.Entities

/**
 * Ortak HTML yardımcıları. Masaüstündeki BeautifulSoup(html, "lxml")
 * kullanımının karşılığıdır: ayrıştırılan belge düzenlenir, sonra
 * gövdenin çocukları yan yana yazılır.
 *
 * Güzel yazdırma (prettyPrint) kapalıdır; açık olsaydı metne yeni satır
 * ve girinti eklenir, ayet bölme ve parça boyutu hesapları kayardı.
 */
object Html {
    /** Tam belge ya da parça; çıktı biçimi HTML. */
    fun ayristir(html: String): Document {
        val belge = Ksoup.parse(html)
        belge.outputSettings().prettyPrint(false)
        return belge
    }

    /** XHTML çıktısı (EPUB): boş etiketler "<br />" biçiminde kapanır. */
    fun xhtmlAyristir(html: String): Document {
        val belge = ayristir(html)
        belge.outputSettings()
            .syntax(Document.OutputSettings.Syntax.xml)
            .escapeMode(Entities.EscapeMode.xhtml)
        return belge
    }

    /** Gövdenin iç HTML'i; gövde yoksa belgenin tamamı. */
    fun govde(belge: Document): String {
        val govde: Element? = belge.body()
        return govde?.html() ?: belge.outerHtml()
    }

    /** Görünür düz metin; boşluklar tek boşluğa indirilir. */
    fun duzMetin(html: String): String = ayristir(html).body().text().trim()

    /** HTML kaçışı (Python html.escape, quote=True). */
    fun kacis(metin: String): String = buildString(metin.length) {
        for (c in metin) when (c) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            '\'' -> append("&#x27;")
            else -> append(c)
        }
    }
}
