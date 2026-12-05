package com.vktx71.tefsirdefteri.yonlendirme

import com.fleeksoft.ksoup.nodes.Element
import com.fleeksoft.ksoup.nodes.Node
import com.fleeksoft.ksoup.nodes.TextNode
import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.IcerikOkuyucu
import com.vktx71.tefsirdefteri.cekirdek.OnbellekYoneticisi
import com.vktx71.tefsirdefteri.cekirdek.Sureler
import com.vktx71.tefsirdefteri.cekirdek.Yonlendirme
import com.vktx71.tefsirdefteri.html.Html
import com.vktx71.tefsirdefteri.kaynak.KaynakKatalogu

/** Şüpheli atıf sebebi; kodlar masaüstüyle aynıdır. */
enum class SupheSebebi(val kod: String) {
    DIPNOT("dipnot"),
    KITAP_ADI("kitap_adi"),
    CILT_SAYFA("cilt_sayfa"),
}

/**
 * Tefsir metninde bulunan yönlendirme (masaüstü CrossRef).
 * Hedef ayet her zaman atfın bulunduğu suredendir.
 */
data class BulunanYonlendirme(
    val kaynak: String,
    /** Katalog tefsir kimliği, örnek "001-001". */
    val tefsir: String,
    val tefsirAdi: String,
    val sure: Int,
    /** Atfın bulunduğu ayet. */
    val ayet: Int,
    /** Yönlendirilen ayet. */
    val hedefAyet: Int,
    /** Tarama anında hedef ayet defterde miydi. */
    val defterdeMi: Boolean,
    /** Eşleşmenin iki yanından kısa parça. */
    val parca: String = "",
    /** Karar için geniş bağlam (iki yandan [YonlendirmeTaramasi.BAGLAM_KARAKTER]). */
    val baglam: String = "",
    /** Kararlı kimlik: "001-001/4:28->2#1". */
    val kimlik: String = "",
    /** Taramadaki 1 tabanlı sıra numarası. */
    val sira: Int = 0,
    val supheSebebi: SupheSebebi? = null,
    /**
     * Ayetin bu tefsirdeki içeriği yalnız bu yönlendirmeden ibaret
     * (örnek: toplu tefsirde "6. ayete bakınız"); bkz.
     * [YonlendirmeTaramasi.tamYonlendirmeMi].
     */
    val tamYonlendirme: Boolean = false,
    /**
     * Tarama anında hedef ayetin bu tefsirdeki içeriği kaynakta yok
     * işaretliydi; yönlendirme yok sayılırsa içerik kaybolur.
     */
    val hedefKaynaktaYok: Boolean = false,
) {
    val supheli: Boolean get() = supheSebebi != null
    val kaynakAyet: AyetRef get() = AyetRef(sure, ayet)
    val hedef: AyetRef get() = AyetRef(sure, hedefAyet)

    /** Defter sayaçlarında kullanılan sade biçim. */
    fun yonlendirme(): Yonlendirme = Yonlendirme(kimlik, hedef)
}

/** Kaynağın geçerli arama kelimesi (masaüstü get_source_keywords). */
data class KaynakKelimesi(
    val ad: String,
    /** Bu taramada geçerli kelime (defter ayarı dahil). */
    val kelime: String,
    /** Defter ayarı olmasaydı geçerli olacak kelime. */
    val varsayilan: String,
)

/**
 * Yönlendirme taraması; masaüstü src/core/crossref_detector.py portu.
 *
 * Kelime önceliği: defter ayarı > uygulama ayarı ([uygulamaKelimeleri])
 * > kaynak tanımındaki varsayılan.
 *
 * Sezgisel eleme hiçbir atfı düşürmez: kitap künyesine ya da dipnota
 * benzeyen eşleşmeler yalnız şüpheli işaretlenir, kararı kullanıcı verir.
 */
class YonlendirmeTaramasi(
    private val okuyucu: IcerikOkuyucu,
    private val katalog: KaynakKatalogu,
    uygulamaKelimeleri: Map<String, String> = emptyMap(),
) {
    private val uygulamaKelimeleri = uygulamaKelimeleri.toMap()

    companion object {
        const val BAGLAM_KARAKTER = 300
        const val PARCA_KARAKTER = 40
        const val EN_UZUN_KELIME = 200
        const val VARSAYILAN_KISA_ICERIK = 40

        /** Atıflar çıkarıldıktan sonra kalan harf sınırı: "Bu ayetin tefsiri için ... bakınız" sığar. */
        const val TAM_YONLENDIRME_KALAN_HARF = 60

        /** Bundan uzun içerik hiçbir zaman "yalnız yönlendirme" sayılmaz. */
        const val TAM_YONLENDIRME_EN_COK_HARF = 200

        private val HARF = Regex("\\p{L}")

        /**
         * İçerik yalnız yönlendirmeden mi ibaret: şüphesiz atıflar tek bir
         * hedef ayeti gösterir ve atıf parçaları çıkarılınca geriye
         * [TAM_YONLENDIRME_KALAN_HARF] harften fazlası kalmaz. Şüpheli
         * (künye, dipnot) atıf varsa ya da birden çok hedef varsa false.
         */
        internal fun tamYonlendirmeMi(duz: String, atiflar: List<HamAtif>, hedefler: Set<Int>): Boolean {
            if (atiflar.isEmpty() || hedefler.size != 1 || atiflar.any { it.sebep != null }) return false
            if (HARF.findAll(duz).count() > TAM_YONLENDIRME_EN_COK_HARF) return false
            if (atiftanOnceTamCumleVar(duz, atiflar.minOf { it.bas })) return false
            val kalan = StringBuilder()
            var son = 0
            for (a in atiflar.sortedBy { it.bas }) {
                if (a.bas > son) kalan.append(duz, son, a.bas)
                son = maxOf(son, a.konum)
            }
            if (son < duz.length) kalan.append(duz, son, duz.length)
            return HARF.findAll(kalan).count() <= TAM_YONLENDIRME_KALAN_HARF
        }

        private val CUMLE_SONU = Regex("[.!?؟۔।]+(?=[$BOSLUK_SINIFI]|$)")

        /** Bir cümleyi açıklama saymak için gereken en az harf ("Hz." gibi kısaltmalar sayılmaz). */
        private const val ACIKLAMA_CUMLESI_HARF = 3

        /**
         * İlk atıftan önce atıf içermeyen, tamamlanmış bir cümle var mı:
         * "Kandil kandil metni. Ayrıca bkz: 5." gibi gönderme öncesinde
         * açıklama bulunan içerik yalnız yönlendirme sayılmaz.
         */
        internal fun atiftanOnceTamCumleVar(duz: String, ilkAtif: Int): Boolean {
            val once = duz.substring(0, ilkAtif.coerceIn(0, duz.length))
            var bas = 0
            for (m in CUMLE_SONU.findAll(once)) {
                if (HARF.findAll(once.substring(bas, m.range.first)).count() >= ACIKLAMA_CUMLESI_HARF) return true
                bas = m.range.last + 1
            }
            return false
        }

        /** Kitap adını saran tırnak ve ayraçlar (düz, eğik, Arapça). */
        private const val TIRNAKLAR = "\"'«»“”‘’‹›"

        // Python'da \d ve \s Unicode'dur; Arapça-Hint rakamları da sayı sayılır
        private const val RAKAM = "\\p{Nd}"
        private const val BOSLUK_SINIFI =
            "\\s\\u00a0\\u1680\\u2000-\\u200a\\u2028\\u2029\\u202f\\u205f\\u3000\\u001c-\\u001f\\u0085"
        private const val BOSLUK = "[$BOSLUK_SINIFI]"
        private const val ARA_HARF = "[^\\p{Nd}$BOSLUK_SINIFI]"

        private val DIPNOT = Regex("\\[\\[.*?]]", RegexOption.DOT_MATCHES_ALL)
        private val CILT_SAYFA = Regex("^$BOSLUK*/")
        private val COKLU_BOSLUK = Regex("$BOSLUK+")

        /** Virgülle ayrılmış kelimeler; boşlar ve (büyük-küçük harf duyarsız) tekrarlar atılır. */
        fun kelimeleriAyristir(metin: String?): List<String> {
            if (metin == null) return emptyList()
            val sonuc = mutableListOf<String>()
            for (p in metin.split(',')) {
                val k = p.pyStrip()
                if (k.isNotEmpty() && sonuc.none { it.lowercase() == k.lowercase() }) sonuc += k
            }
            return sonuc
        }

        /** Kararlı kimlik; yalnız atfın kendi bilgisinden kurulur. */
        fun kimlikUret(tefsir: String, sure: Int, ayet: Int, hedef: Int, kacinci: Int): String =
            "$tefsir/$sure:$ayet->$hedef#$kacinci"

        /** [[...]] dipnot bloklarının aralıkları. */
        fun dipnotAraliklari(metin: String): List<IntRange> =
            DIPNOT.findAll(metin).map { it.range }.toList()

        /**
         * Eşleşme kitap künyesine benziyorsa sebebi; değilse null.
         * [araMetin] kelime ile sayı arası, [kuyruk] sayıdan sonraki metin.
         */
        fun kunyeSebebi(araMetin: String, kuyruk: String): SupheSebebi? = when {
            araMetin.any { it in TIRNAKLAR } -> SupheSebebi.KITAP_ADI
            CILT_SAYFA.containsMatchIn(kuyruk) -> SupheSebebi.CILT_SAYFA
            else -> null
        }

        private fun parcaAl(metin: String, bas: Int, son: Int, pay: Int): String {
            val sol = maxOf(0, bas - pay)
            val sag = minOf(metin.length, son + pay)
            var t = metin.substring(sol, sag).pyStrip()
            if (sol > 0) t = "...$t"
            if (sag < metin.length) t = "$t..."
            return t
        }

        /**
         * HTML'i düz metne çevirir; BeautifulSoup get_text(" ", strip=True)
         * gibi her metin düğümü kırpılır, boşlar atılır, araya boşluk konur.
         * Gövde varsa yalnız gövde okunur (başlık, meta dışarıda kalır).
         */
        fun duzMetin(html: String): String {
            val belge = Html.ayristir(html)
            val parcalar = mutableListOf<String>()
            fun gez(n: Node) {
                if (n is TextNode) {
                    val ust = (n.parent() as? Element)?.tagName()?.lowercase()
                    if (ust != "script" && ust != "style" && ust != "template") {
                        val t = n.getWholeText().pyStrip()
                        if (t.isNotEmpty()) parcalar += t
                    }
                } else {
                    n.childNodes().forEach(::gez)
                }
            }
            gez(belge.body())
            return parcalar.joinToString(" ").replace(COKLU_BOSLUK, " ").pyStrip()
        }

        /**
         * Metinde [kelime] ve ardından gelen ayet numaralarını bulur.
         * Kelimenin sonundaki ":" ya da "." esnektir; kelime ile sayı
         * arasında en çok iki ara kelime olabilir ("bkz. Ayet: 7").
         */
        internal fun atiflariBul(metin: String, kelime: String): List<HamAtif> {
            val kw = kelime.pyStrip()
            // Yalnız boşluk ya da noktalamadan oluşan kelime her sayıyı atıf sanardı
            if (kw.trimEnd('.', ':').pyStrip().isEmpty()) return emptyList()
            val ara = "(?:$ARA_HARF+[.:]?$BOSLUK*)"
            val desen = if (kw.last() == ':' || kw.last() == '.') {
                Regex.escape(kw.dropLast(1)) + "[.:]?$BOSLUK*($ara{0,2})($RAKAM+)"
            } else {
                Regex.escape(kw) + "$BOSLUK*($ara{0,2})($RAKAM+)"
            }
            val dipnotlar = dipnotAraliklari(metin)
            return Regex(desen, RegexOption.IGNORE_CASE).findAll(metin).mapNotNull { m ->
                val son = m.range.last + 1
                var sebep = kunyeSebebi(m.groupValues[1], metin.substring(son, minOf(metin.length, son + 8)))
                if (sebep == null && dipnotlar.any { m.range.first in it }) sebep = SupheSebebi.DIPNOT
                val sayi = sayiCoz(m.groupValues[2]) ?: return@mapNotNull null
                HamAtif(
                    bas = m.range.first,
                    konum = son,
                    hedefAyet = sayi,
                    parca = parcaAl(metin, m.range.first, son, PARCA_KARAKTER),
                    baglam = parcaAl(metin, m.range.first, son, BAGLAM_KARAKTER),
                    sebep = sebep,
                )
            }.toList()
        }

        private fun sayiCoz(rakamlar: String): Int? {
            if (rakamlar.length > 9) return null
            var n = 0
            for (c in rakamlar) n = n * 10 + c.digitToInt()
            return n
        }
    }

    internal data class HamAtif(
        /** Eşleşmenin (kelime dahil) başladığı konum. */
        val bas: Int,
        val konum: Int,
        val hedefAyet: Int,
        val parca: String,
        val baglam: String,
        val sebep: SupheSebebi?,
    )

    /** Defter ayarı yokken geçerli kelime: uygulama ayarı > kaynak tanımı. */
    fun varsayilanKelime(kaynak: String): String =
        if (kaynak in uygulamaKelimeleri) uygulamaKelimeleri[kaynak].orEmpty()
        else katalog.kaynak(kaynak)?.yonlendirmeKelimesi.orEmpty()

    /** Defter ayarı varsa o (boş metin "taranmaz" demektir), yoksa varsayılan. */
    fun kelime(kaynak: String, defterKelimeleri: Map<String, String>? = null): String =
        if (defterKelimeleri != null && kaynak in defterKelimeleri) defterKelimeleri[kaynak].orEmpty()
        else varsayilanKelime(kaynak)

    /** Tefsirlerin kaynaklarındaki geçerli kelimeler; kaynak kimliğine göre, ilk görülme sırasıyla. */
    fun kaynakKelimeleri(
        tefsirler: List<String>,
        defterKelimeleri: Map<String, String>? = null,
    ): Map<String, KaynakKelimesi> {
        val sonuc = linkedMapOf<String, KaynakKelimesi>()
        for (t in tefsirler) {
            val bilgi = katalog.tefsir(t) ?: continue
            if (bilgi.kaynak in sonuc) continue
            sonuc[bilgi.kaynak] = KaynakKelimesi(
                ad = katalog.kaynak(bilgi.kaynak)?.ad ?: bilgi.kaynak,
                kelime = kelime(bilgi.kaynak, defterKelimeleri),
                varsayilan = varsayilanKelime(bilgi.kaynak),
            )
        }
        return sonuc
    }

    /**
     * Ayetlerin tefsirlerini tarar. Sıra önce tefsir, sonra ayettir;
     * aynı girdi için sonuç ve sıra numaraları her seferinde aynıdır.
     *
     * @param genisTarama false ise yalnız kısa içerikler ya da kelimenin
     *   geçtiği uzun içerikler taranır.
     * @param ilerleme (taranan, toplam)
     */
    fun tara(
        ayetler: List<AyetRef>,
        tefsirler: List<String>,
        defterKelimeleri: Map<String, String>? = null,
        yokSayildiMi: ((tefsir: String, sure: Int, ayet: Int) -> Boolean)? = null,
        ilerleme: ((taranan: Int, toplam: Int) -> Unit)? = null,
        genisTarama: Boolean = true,
        enUzunKisaIcerik: Int = VARSAYILAN_KISA_ICERIK,
    ): List<BulunanYonlendirme> {
        val defterAyetleri = ayetler.toSet()

        class Oge(val tefsir: String, val kaynak: String, val kaynakTefsir: String, val ad: String, val ayet: AyetRef)

        val ogeler = buildList {
            for (t in tefsirler) {
                val bilgi = katalog.tefsir(t) ?: continue
                for (a in ayetler) add(Oge(t, bilgi.kaynak, bilgi.kaynakTefsirKimligi, bilgi.ad, a))
            }
        }
        val toplam = ogeler.size
        val sonuc = mutableListOf<BulunanYonlendirme>()

        for ((i, oge) in ogeler.withIndex()) {
            ilerleme?.invoke(i, toplam)
            if (yokSayildiMi?.invoke(oge.tefsir, oge.ayet.sure, oge.ayet.ayet) == true) continue
            val kelimeler = kelimeleriAyristir(kelime(oge.kaynak, defterKelimeleri))
            if (kelimeler.isEmpty()) continue
            val icerik = okuyucu.oku(oge.kaynak, oge.kaynakTefsir, oge.ayet)
            if (icerik.isNullOrEmpty() || icerik.trim() == OnbellekYoneticisi.BULUNAMADI_ISARETI) continue

            val duz = duzMetin(icerik)
            if (!genisTarama) {
                val kucuk = duz.lowercase()
                if (duz.length > enUzunKisaIcerik && kelimeler.none { kucuk.contains(it.lowercase()) }) continue
            }

            // Aynı konumu iki kelime yakalarsa bir kez sayılır
            val gorulen = mutableSetOf<Int>()
            val atiflar = mutableListOf<HamAtif>()
            for (k in kelimeler) for (a in atiflariBul(duz, k)) if (gorulen.add(a.konum)) atiflar += a
            atiflar.sortBy { it.konum }

            val gecerliAtiflar = atiflar.filter {
                it.hedefAyet != oge.ayet.ayet && // kendine atıf
                    Sureler.gecerliMi(oge.ayet.sure, it.hedefAyet) // "bkz: 0" gibi
            }
            val tam = tamYonlendirmeMi(duz, gecerliAtiflar, gecerliAtiflar.map { it.hedefAyet }.toSet())
            // Hedefin içeriği kaynakta yoksa ayet yok sayılmamalı: açıklama hiçbir yerde kalmaz
            val hedefYok = tam && gecerliAtiflar.firstOrNull()?.let { a ->
                okuyucu.oku(oge.kaynak, oge.kaynakTefsir, AyetRef(oge.ayet.sure, a.hedefAyet))
                    ?.trim() == OnbellekYoneticisi.BULUNAMADI_ISARETI
            } == true

            // Aynı ayette aynı hedefe birden çok atıf "#n" ile ayrılır
            val tekrar = mutableMapOf<Int, Int>()
            for (a in gecerliAtiflar) {
                val n = (tekrar[a.hedefAyet] ?: 0) + 1
                tekrar[a.hedefAyet] = n
                sonuc += BulunanYonlendirme(
                    kaynak = oge.kaynak,
                    tefsir = oge.tefsir,
                    tefsirAdi = oge.ad,
                    sure = oge.ayet.sure,
                    ayet = oge.ayet.ayet,
                    hedefAyet = a.hedefAyet,
                    defterdeMi = AyetRef(oge.ayet.sure, a.hedefAyet) in defterAyetleri,
                    parca = a.parca,
                    baglam = a.baglam,
                    kimlik = kimlikUret(oge.tefsir, oge.ayet.sure, oge.ayet.ayet, a.hedefAyet, n),
                    supheSebebi = a.sebep,
                    tamYonlendirme = tam,
                    hedefKaynaktaYok = hedefYok,
                )
            }
        }
        ilerleme?.invoke(toplam, toplam)
        return sonuc.mapIndexed { i, r -> r.copy(sira = i + 1) }
    }

    /** Defterin ayetleri, tefsir sırası, kelime ayarları ve yok saymalarıyla tarar. */
    fun tara(
        defter: Defter,
        ilerleme: ((Int, Int) -> Unit)? = null,
        genisTarama: Boolean = true,
    ): List<BulunanYonlendirme> = tara(
        ayetler = defter.ayetler,
        tefsirler = defter.tefsirSirasi.ifEmpty { defter.tefsirler },
        defterKelimeleri = defter.yonlendirmeKelimeleri,
        yokSayildiMi = defter::yokSayildiMi,
        ilerleme = ilerleme,
        genisTarama = genisTarama,
    )
}

/** Python str.strip(): Unicode boşlukları (NBSP dahil) iki uçtan atar. */
internal fun String.pyStrip(): String =
    trim { it.isWhitespace() || it == ' ' || it in '\u001c'..'\u001f' || it == '\u0085' }
