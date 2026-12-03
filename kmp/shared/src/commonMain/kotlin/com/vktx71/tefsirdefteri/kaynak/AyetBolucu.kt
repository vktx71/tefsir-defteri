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

    /** Bir surede olabilecek en çok ayet (Bakara); sure bilinmiyorsa sınır budur. */
    const val EN_COK_AYET = 286

    private data class Isaret(val konum: Int, val bas: Int, val son: Int)

    /**
     * Bölme sonucu. [bolumler] null ise içerik bölünmedi. [gecersizIsaretVar]:
     * içerikte "N. Ayet" başlığı var ama numara surenin ayet sınırı dışında
     * (ya da sayı taşıyor); böyle işaret bölme noktası sayılmaz.
     */
    data class Bolme(val bolumler: Map<Int, String>?, val gecersizIsaretVar: Boolean)

    /** Kaynak bölme destekliyorsa bölümler; değilse ya da içerik tek ayetse null. */
    fun kaynakIcinBol(kaynak: KaynakTanimi, html: String, ayetSayisi: Int? = null): Map<Int, String>? =
        kaynakIcinBolme(kaynak, html, ayetSayisi).bolumler

    /** [kaynakIcinBol] ile aynı; geçersiz işaret bilgisini de verir. */
    fun kaynakIcinBolme(kaynak: KaynakTanimi, html: String, ayetSayisi: Int?): Bolme {
        if (!kaynak.ayeteBol) return Bolme(null, false)
        return bol(html, kaynak.ayetBaslikDeseni ?: VARSAYILAN_BASLIK_DESENI, ayetSayisi)
    }

    /**
     * Başlık işaretleri. Numara [enCok] sınırı dışındaysa, sayı taşıyorsa
     * ya da aralık ters ise işaret alınmaz ve geçersiz sayılır.
     */
    private fun baslikIsaretleri(html: String, desen: String, enCok: Int): Pair<List<Isaret>, Boolean> {
        val d = Regex(desen)
        val sonuc = mutableListOf<Isaret>()
        var gecersiz = false
        for (m in BASLIK_ETIKETI.findAll(html)) {
            val metin = ETIKET.replace(m.groupValues[2], " ")
            val pm = d.find(metin) ?: continue
            val bas = pm.groupValues[1].toIntOrNull()
            val sonGrup = if (pm.groups.size > 2) pm.groups[2]?.value else null
            var son = if (sonGrup.isNullOrEmpty()) bas else sonGrup.toIntOrNull()
            if (bas == null || son == null || bas !in 1..enCok) {
                gecersiz = true
                continue
            }
            if (son < bas) son = bas
            if (son > enCok) {
                gecersiz = true
                continue
            }
            sonuc += Isaret(m.range.first, bas, son)
        }
        return sonuc to gecersiz
    }

    /** Numaralı başlık ve paragraf adayları; sınır dışı numara sessizce elenir (yıl, sayfa no gibi). */
    private fun sayiAdaylari(html: String, etiket: Regex, grup: Int, enCok: Int): List<Isaret> {
        val sonuc = mutableListOf<Isaret>()
        for (m in etiket.findAll(html)) {
            val metin = ETIKET.replace(m.groupValues[grup], " ").trim()
            val pm = PARAGRAF_NUMARASI.find(metin) ?: continue
            if (pm.range.first != 0) continue
            val bas = pm.groupValues[1].toIntOrNull() ?: continue
            var son = if (pm.groupValues[2].isEmpty()) bas else pm.groupValues[2].toIntOrNull() ?: continue
            if (son < bas) son = bas
            if (bas !in 1..enCok || son > enCok) continue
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

    private fun sayiliBaslikIsaretleri(html: String, enCok: Int): List<Isaret> =
        zincirSec(sayiAdaylari(html, BASLIK_ETIKETI, 2, enCok)).takeIf { it.size >= 2 } ?: emptyList()

    private fun paragrafIsaretleri(html: String, enCok: Int): List<Isaret> {
        val z = zincirSec(sayiAdaylari(html, PARAGRAF, 1, enCok))
        return if (z.isNotEmpty() && z.last().son >= EN_KISA_PARAGRAF_ZINCIRI) z else emptyList()
    }

    /** Tüm sureyi içeren HTML'i ayetlere böler; en az iki işaret yoksa null. */
    fun sureyiBol(html: String, baslikDeseni: String = VARSAYILAN_BASLIK_DESENI, ayetSayisi: Int? = null): Map<Int, String>? =
        bol(html, baslikDeseni, ayetSayisi).bolumler

    /**
     * Tüm sureyi içeren HTML'i ayetlere böler. Ayet numaraları
     * genişletilmeden önce [ayetSayisi] (bilinmiyorsa [EN_COK_AYET]) ile
     * sınırlanır; böylece bozuk bir "1-2000000000. Ayet" başlığı bellekte
     * dev bir liste kurdurmaz.
     */
    fun bol(html: String, baslikDeseni: String = VARSAYILAN_BASLIK_DESENI, ayetSayisi: Int? = null): Bolme {
        if (html.isEmpty()) return Bolme(null, false)
        if (html.take(BOLUM_ISARETI.length + 32).contains(BOLUM_ISARETI)) return Bolme(null, false)
        val enCok = (ayetSayisi ?: EN_COK_AYET).coerceIn(1, EN_COK_AYET)

        val (basliklar, gecersiz) = baslikIsaretleri(html, baslikDeseni, enCok)
        var isaretler = basliklar
        if (isaretler.size < 2) isaretler = sayiliBaslikIsaretleri(html, enCok)
        if (isaretler.size < 2) isaretler = paragrafIsaretleri(html, enCok)
        if (isaretler.size < 2) return Bolme(null, gecersiz)
        return Bolme(isaretlereGoreBol(html, isaretler, enCok), gecersiz)
    }

    private fun isaretlereGoreBol(html: String, isaretler: List<Isaret>, enCok: Int): Map<Int, String>? {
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
            // Geri giden ya da surenin sonunu aşan numara önceki bölüme eklenir
            if (bas <= onceki || bas > enCok) {
                for (k in sonAnahtarlar) bolumler[k] = bolumler.getValue(k) + bolum
                continue
            }
            val anahtarlar = (bas..son.coerceAtMost(enCok)).toList()
            for (n in anahtarlar) bolumler[n] = BOLUM_ISARETI + bolum
            sonAnahtarlar = anahtarlar
            onceki = son
        }
        return bolumler.ifEmpty { null }
    }
}
