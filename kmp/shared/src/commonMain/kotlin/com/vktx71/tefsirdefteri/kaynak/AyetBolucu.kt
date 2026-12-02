package com.vktx71.tefsirdefteri.kaynak

/**
 * Sure sayfasını ayet bölümlerine ayırma; masaüstü
 * src/utils/ayah_splitter.py birebir. Yalnız "split_by_ayah" açık
 * kaynaklarda (tahavi.com) kullanılır.
 *
 * Boşluk ve rakam sınıfları açık yazılır: Python'un Unicode \s ve \d
 * davranışı ile Android (ICU) ve JVM düzenli ifadeleri farklıdır.
 */
object AyetBolucu {
    private const val B = "[\\s\\u00a0]"
    private const val R = "[0-9]"

    /** "7. Ayet", "7-9. Ayet", "7 . âyet" */
    const val VARSAYILAN_BASLIK_DESENI = "($R+)(?:$B*[-–]$B*($R+))?$B*\\.?$B*[AaÂâ]yet"

    /** Bölünmüş bölümün başındaki işaret; bölüm yeniden bölünmez. */
    const val BOLUM_ISARETI = "<!-- tefsir-ayet-bolumu -->"

    private const val EN_KISA_PARAGRAF_ZINCIRI = 4

    private val BASLIK_ETIKETI = Regex("<h([1-4])[^>]*>(.*?)</h\\1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val ETIKET = Regex("<[^>]+>")
    private val PARAGRAF = Regex("<p(?:\\s[^>]*)?>(.*?)</p>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val PARAGRAF_NUMARASI = Regex("^$B*($R+)(?:$B*[-–]$B*($R+))?$B*[.),;](?!$R)")
    private val BAS_NUMARALARI = Regex("($R+)$B*[.)]")

    private data class Isaret(val konum: Int, val bas: Int, val son: Int)

    /** Kaynak bölme destekliyorsa bölümler; değilse ya da içerik tek ayetse null. */
    fun kaynakIcinBol(kaynak: KaynakTanimi, html: String): Map<Int, String>? {
        if (!kaynak.ayeteBol) return null
        return sureyiBol(html, kaynak.ayetBaslikDeseni ?: VARSAYILAN_BASLIK_DESENI)
    }

    private fun baslikIsaretleri(html: String, desen: String): List<Isaret> {
        val d = Regex(desen)
        val sonuc = mutableListOf<Isaret>()
        for (m in BASLIK_ETIKETI.findAll(html)) {
            val metin = ETIKET.replace(m.groupValues[2], " ")
            val pm = d.find(metin) ?: continue
            val bas = pm.groupValues[1].toIntOrNull() ?: continue
            val sonGrup = if (pm.groups.size > 2) pm.groups[2]?.value else null
            var son = sonGrup?.toIntOrNull() ?: bas
            if (son < bas) son = bas
            sonuc += Isaret(m.range.first, bas, son)
        }
        return sonuc
    }

    private fun sayiAdaylari(html: String, etiket: Regex, grup: Int): List<Isaret> {
        val sonuc = mutableListOf<Isaret>()
        for (m in etiket.findAll(html)) {
            val metin = ETIKET.replace(m.groupValues[grup], " ").trim()
            val pm = PARAGRAF_NUMARASI.find(metin) ?: continue
            if (pm.range.first != 0) continue
            val bas = pm.groupValues[1].toIntOrNull() ?: continue
            var son = pm.groupValues[2].toIntOrNull() ?: bas
            if (son < bas) son = bas
            sonuc += Isaret(m.range.first, bas, son)
        }
        return sonuc
    }

    /** 1'den başlayıp artan en uzun zincir; eşit uzunlukta en geç başlayan. */
    private fun zincirSec(adaylar: List<Isaret>): List<Isaret> {
        var enIyi: List<Isaret> = emptyList()
        for ((i, a) in adaylar.withIndex()) {
            if (a.bas != 1) continue
            val zincir = mutableListOf(a)
            var beklenen = a.son + 1
            for (b in adaylar.subList(i + 1, adaylar.size)) {
                if (b.bas == beklenen || b.bas == beklenen + 1) {
                    zincir += b
                    beklenen = b.son + 1
                }
            }
            if (zincir.size >= enIyi.size) enIyi = zincir
        }
        return enIyi
    }

    private fun sayiliBaslikIsaretleri(html: String): List<Isaret> =
        zincirSec(sayiAdaylari(html, BASLIK_ETIKETI, 2)).takeIf { it.size >= 2 } ?: emptyList()

    private fun paragrafIsaretleri(html: String): List<Isaret> {
        val z = zincirSec(sayiAdaylari(html, PARAGRAF, 1))
        return if (z.isNotEmpty() && z.last().son >= EN_KISA_PARAGRAF_ZINCIRI) z else emptyList()
    }

    /** Tüm sureyi içeren HTML'i ayetlere böler; en az iki işaret yoksa null. */
    fun sureyiBol(html: String, baslikDeseni: String = VARSAYILAN_BASLIK_DESENI): Map<Int, String>? {
        if (html.isEmpty()) return null
        if (html.take(BOLUM_ISARETI.length + 32).contains(BOLUM_ISARETI)) return null

        var isaretler = baslikIsaretleri(html, baslikDeseni)
        if (isaretler.size < 2) isaretler = sayiliBaslikIsaretleri(html)
        if (isaretler.size < 2) isaretler = paragrafIsaretleri(html)
        if (isaretler.size < 2) return null

        val bolumler = LinkedHashMap<Int, String>()
        var onceki = 0
        var sonAnahtarlar: List<Int> = emptyList()
        for ((i, isaret) in isaretler.withIndex()) {
            val bitis = if (i + 1 < isaretler.size) isaretler[i + 1].konum else html.length
            var bolum = html.substring(isaret.konum, bitis)
            if (i == 0 && isaretler[0].konum > 0) bolum = html.substring(0, isaretler[0].konum) + bolum

            var bas = isaret.bas
            var son = isaret.son
            val beklenen = onceki + 1
            if (bas != beklenen) {
                // Başlık numarası sıra dışı: bölüm başındaki numaralarla doğrula
                val bas800 = ETIKET.replace(bolum.take(800), " ")
                val sayilar = BAS_NUMARALARI.findAll(bas800).mapNotNull { it.groupValues[1].toIntOrNull() }.toList()
                if (beklenen in sayilar) {
                    bas = beklenen
                    son = beklenen
                }
            }
            if (bas <= onceki) {
                for (k in sonAnahtarlar) bolumler[k] = bolumler.getValue(k) + bolum
                continue
            }
            val anahtarlar = (bas..son).toList()
            for (n in anahtarlar) bolumler[n] = BOLUM_ISARETI + bolum
            sonAnahtarlar = anahtarlar
            onceki = son
        }
        return bolumler.ifEmpty { null }
    }
}
