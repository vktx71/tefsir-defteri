package com.vktx71.tefsirdefteri.disaaktarma

/**
 * Hazır bir PDF'e yan panel yer imleri (/Outlines) ekler. Android
 * WebView yazdırması yer imi üretmez ama kimliği olan her öğe için
 * katalogda adlandırılmış hedef (/Dests) yazar; yer imleri bu hedeflere
 * bağlanır. Dosya artımlı güncellemeyle (yeni nesneler, yeni katalog,
 * /Prev'li yeni xref bölümü) genişletilir; özgün baytlara dokunulmaz.
 *
 * Beklenmeyen yapı (xref akışı, şifreleme, hedef yok) görülürse PDF
 * olduğu gibi döner: yer imsiz PDF, bozuk PDF'ten iyidir.
 */
object PdfYerImleri {
    /** [imler]: (başlık, çapa kimliği) sırası. Eklenen yer imi sayısıyla birlikte döner. */
    fun ekle(pdf: ByteArray, imler: List<Pair<String, String>>): Pair<ByteArray, Int> {
        if (imler.isEmpty()) return pdf to 0
        return runCatching { ekleYa(pdf, imler) }.getOrNull() ?: (pdf to 0)
    }

    private fun latin1(b: ByteArray): String {
        val c = CharArray(b.size) { (b[it].toInt() and 0xFF).toChar() }
        return c.concatToString()
    }

    private fun bayt(s: String): ByteArray = ByteArray(s.length) { s[it].code.toByte() }

    private val TRAILER_ROOT = Regex("""/Root\s+(\d+)\s+(\d+)\s+R""")
    private val TRAILER_SIZE = Regex("""/Size\s+(\d+)""")

    private fun ekleYa(pdf: ByteArray, imler: List<Pair<String, String>>): Pair<ByteArray, Int>? {
        val m = latin1(pdf)
        val sx = m.lastIndexOf("startxref")
        if (sx < 0) return null
        val xrefKonum = Regex("""startxref\s+(\d+)""").find(m, sx)?.groupValues?.get(1)?.toIntOrNull() ?: return null
        // Yalnız klasik xref tablosu; xref akışlı dosyalara dokunulmaz
        if (!m.startsWith("xref", xrefKonum)) return null
        val tr = m.indexOf("trailer", xrefKonum).takeIf { it in xrefKonum until sx } ?: return null
        val trailer = sozluk(m, m.indexOf("<<", tr)) ?: return null
        if ("/Encrypt" in trailer) return null
        val kok = TRAILER_ROOT.find(trailer) ?: return null
        val kokNo = kok.groupValues[1].toInt()
        val kokNesil = kok.groupValues[2].toInt()
        val boyut = TRAILER_SIZE.find(trailer)?.groupValues?.get(1)?.toInt() ?: return null
        val katalog = nesneSozlugu(m, kokNo, kokNesil) ?: return null
        if ("/Outlines" in katalog) return null
        val hedefler = hedefAdlari(m, katalog)
        val gecerli = imler.filter { (b, c) -> c in hedefler && b.isNotBlank() }
        if (gecerli.isEmpty()) return null

        val ek = StringBuilder()
        val konumlar = mutableMapOf<Int, Int>()
        val taban = pdf.size + 1 // baştaki satır sonu
        fun nesne(no: Int, govde: String) {
            konumlar[no] = taban + ek.length
            ek.append("$no 0 obj\n").append(govde).append("\nendobj\n")
        }
        val anaNo = boyut
        val ilk = boyut + 1
        val son = boyut + gecerli.size
        nesne(anaNo, "<< /Type /Outlines /First $ilk 0 R /Last $son 0 R /Count ${gecerli.size} >>")
        for ((i, im) in gecerli.withIndex()) {
            val no = ilk + i
            val komsu = buildString {
                if (no > ilk) append(" /Prev ${no - 1} 0 R")
                if (no < son) append(" /Next ${no + 1} 0 R")
            }
            nesne(no, "<< /Title ${utf16Dizgi(im.first)} /Parent $anaNo 0 R$komsu /Dest ${pdfAdi(im.second)} >>")
        }
        // Yeni katalog: eskisinin aynısı, yer imleri ve açılışta yer imi paneli eklenmiş
        val yeniKatalog = katalog.substring(0, katalog.lastIndexOf(">>")).let { govde ->
            val panelli = if ("/PageMode" in govde) govde else "$govde /PageMode /UseOutlines"
            "$panelli /Outlines $anaNo 0 R >>"
        }
        konumlar[kokNo] = taban + ek.length
        ek.append("$kokNo $kokNesil obj\n").append(yeniKatalog).append("\nendobj\n")

        val yeniXref = taban + ek.length
        ek.append("xref\n")
        ek.append("$kokNo 1\n").append(xrefSatiri(konumlar.getValue(kokNo), kokNesil))
        ek.append("$anaNo ${gecerli.size + 1}\n")
        for (no in anaNo..son) ek.append(xrefSatiri(konumlar.getValue(no), 0))
        val ekTrailer = buildString {
            append("<< /Size ${son + 1} /Root $kokNo $kokNesil R /Prev $xrefKonum")
            Regex("""/Info\s+\d+\s+\d+\s+R""").find(trailer)?.let { append(" ").append(it.value) }
            dizi(trailer, "/ID")?.let { append(" /ID ").append(it) }
            append(" >>")
        }
        ek.append("trailer\n").append(ekTrailer).append("\nstartxref\n").append(yeniXref).append("\n%%EOF\n")
        return (pdf + bayt("\n" + ek.toString())) to gecerli.size
    }

    private fun xrefSatiri(konum: Int, nesil: Int) =
        konum.toString().padStart(10, '0') + " " + nesil.toString().padStart(5, '0') + " n \n"

    /** [bas] konumundaki "<<" ile başlayan dengeli sözlük metni. */
    internal fun sozluk(m: String, bas: Int): String? {
        if (bas < 0 || !m.startsWith("<<", bas)) return null
        var derinlik = 0
        var i = bas
        while (i < m.length - 1) {
            when {
                m[i] == '(' -> { i = dizgiSonu(m, i); continue }
                m.startsWith("<<", i) -> { derinlik++; i += 2; continue }
                m.startsWith(">>", i) -> { derinlik--; i += 2; if (derinlik == 0) return m.substring(bas, i); continue }
            }
            i++
        }
        return null
    }

    /** "(" ile başlayan PDF dizgisinin bittiği konumdan sonrası. */
    private fun dizgiSonu(m: String, bas: Int): Int {
        var derinlik = 0
        var i = bas
        while (i < m.length) {
            when (m[i]) {
                '\\' -> i++
                '(' -> derinlik++
                ')' -> { derinlik--; if (derinlik == 0) return i + 1 }
            }
            i++
        }
        return m.length
    }

    private fun dizi(trailer: String, anahtar: String): String? {
        val i = trailer.indexOf(anahtar)
        if (i < 0) return null
        val b = trailer.indexOf('[', i)
        val s = trailer.indexOf(']', b)
        return if (b < 0 || s < 0) null else trailer.substring(b, s + 1)
    }

    /** Nesnenin en son tanımındaki sözlük (artımlı güncellemede son tanım geçerlidir). */
    private fun nesneSozlugu(m: String, no: Int, nesil: Int): String? {
        val bul = Regex("""(?<![0-9])$no\s+$nesil\s+obj\b""").findAll(m).lastOrNull() ?: return null
        return sozluk(m, m.indexOf("<<", bul.range.last))
    }

    /** Katalogdaki /Dests sözlüğünün (doğrudan ya da dolaylı) anahtarları. */
    private fun hedefAdlari(m: String, katalog: String): Set<String> {
        val i = katalog.indexOf("/Dests")
        if (i < 0) return emptySet()
        var j = i + "/Dests".length
        while (j < katalog.length && katalog[j].isWhitespace()) j++
        val sozluk = if (katalog.startsWith("<<", j)) {
            sozluk(katalog, j)
        } else {
            val r = Regex("""(\d+)\s+(\d+)\s+R""").matchAt(katalog, j) ?: return emptySet()
            nesneSozlugu(m, r.groupValues[1].toInt(), r.groupValues[2].toInt())
        } ?: return emptySet()
        // Yalnız en dış düzeydeki anahtarlar: /ad [ ... ] ya da /ad n g R
        return Regex("""/([^\s/<>\[\]()]+)\s*(?:\[|\d+\s+\d+\s+R|<<)""").findAll(sozluk.removePrefix("<<"))
            .map { adCoz(it.groupValues[1]) }.toSet()
    }

    /** PDF adındaki #xx kaçışlarını çözer. */
    private fun adCoz(ad: String): String {
        if ('#' !in ad) return ad
        val b = StringBuilder()
        var i = 0
        while (i < ad.length) {
            if (ad[i] == '#' && i + 2 < ad.length) {
                ad.substring(i + 1, i + 3).toIntOrNull(16)?.let { b.append(it.toChar()); i += 3; continue }
            }
            b.append(ad[i]); i++
        }
        return b.toString()
    }

    /** Kimliği PDF ad nesnesine çevirir; düzenli olmayan baytlar #xx olur. */
    internal fun pdfAdi(kimlik: String): String = "/" + kimlik.encodeToByteArray().joinToString("") { bt ->
        val k = bt.toInt() and 0xFF
        val c = k.toChar()
        if (k in 0x21..0x7E && c !in "#()<>[]{}/%") c.toString() else "#" + k.toString(16).padStart(2, '0').uppercase()
    }

    /** UTF-16BE (BOM'lu) onaltılık PDF dizgisi; her dilde başlık doğru görünür. */
    internal fun utf16Dizgi(metin: String): String = buildString {
        append("<FEFF")
        for (c in metin) append(c.code.toString(16).padStart(4, '0').uppercase())
        append(">")
    }
}
