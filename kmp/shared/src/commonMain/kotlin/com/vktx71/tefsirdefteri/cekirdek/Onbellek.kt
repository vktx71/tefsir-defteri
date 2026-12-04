package com.vktx71.tefsirdefteri.cekirdek

import okio.FileSystem
import okio.IOException
import okio.Path
import kotlin.random.Random

/** Bir kaynaktaki tek tefsirin tek ayeti. */
data class OnbellekAnahtari(val kaynak: String, val tefsir: String, val ayet: AyetRef) {
    init {
        require(DosyaAdi.kimlikGuvenliMi(kaynak)) { "Geçersiz kaynak kimliği: $kaynak" }
        require(DosyaAdi.kimlikGuvenliMi(tefsir)) { "Geçersiz tefsir kimliği: $tefsir" }
        require(ayet.gecerli) { "Geçersiz ayet: $ayet" }
    }
}

/** Önbellekteki kaydın durumu. */
sealed interface OnbellekIcerigi {
    /** Hiç indirilmemiş. */
    data object Yok : OnbellekIcerigi
    /** Kaynakta bu ayetin tefsiri yok (işaretçi dosyası). */
    data object Bulunamadi : OnbellekIcerigi
    data class Metin(val html: String) : OnbellekIcerigi
}

/**
 * Kullanıcının kendi diskindeki tefsir deposu (yerel kaynak). Önbellek
 * yöneticisi bu kaynaklarda dosyayı depodan okur, oraya hiçbir şey
 * yazmaz; masaüstündeki CacheManager.register_local_sources karşılığı.
 */
interface YerelDepo {
    fun yerelMi(kaynak: String): Boolean
    /** Ayet dosyasının depodaki yolu; çözülemezse ya da depo dışına çıkıyorsa null. */
    fun dosya(a: OnbellekAnahtari): Path?
    /** Deponun kodlamasıyla çözme (bozuk bayt yerine U+FFFD). */
    fun coz(kaynak: String, bayt: ByteArray): String
}

/**
 * Tefsir önbelleği; masaüstündeki CacheManager (src/core/cache.py) ile
 * aynı klasör düzenini ve "tefsir yok" işaretçisini kullanır, böylece
 * masaüstünden kopyalanan önbellek olduğu gibi okunur:
 *
 *   <kök>/sources/<kaynak>/tefsirs/<sure 3 hane>/<tefsir>/<ayet 3 hane>.html
 *
 * [gecersizIcerik] kaynağa özgü "sitenin boş ayet sayfası" denetimidir;
 * kaynak tanımları Aşama 2'de bağlanır.
 */
class OnbellekYoneticisi(
    private val fs: FileSystem,
    val kok: Path,
    private val yerelDepo: YerelDepo? = null,
    private val gecersizIcerik: (kaynak: String, icerik: String) -> Boolean = { _, _ -> false },
) {
    /** Kaynak kullanıcının yerel deposu mu (indirilmez, dosyadan okunur). */
    fun yerelKaynakMi(kaynak: String): Boolean = yerelMi(kaynak)

    private fun yerelMi(kaynak: String) = yerelDepo?.yerelMi(kaynak) == true

    companion object {
        const val BULUNAMADI_ISARETI = "<!-- TEFSIR_NOT_FOUND -->"
        /** İşaretçi bu boyutu aşamaz; büyük dosyalar okunmadan elenir. */
        private const val ISARET_YOKLAMA_SINIRI = 256L
        private val UZANTILAR = listOf("html", "htm")
        private const val GECICI_EK = ".yaziliyor"
    }

    val kaynaklarKlasoru: Path get() = kok / "sources"

    fun yol(a: OnbellekAnahtari): Path =
        kaynaklarKlasoru / a.kaynak / "tefsirs" / uc(a.ayet.sure) / a.tefsir / "${uc(a.ayet.ayet)}.html"

    private fun uc(n: Int): String = n.toString().padStart(3, '0')

    /** İçeriği olan dosya (.html, sonra .htm). Boş dosya yarım yazma sayılır. */
    private fun bul(a: OnbellekAnahtari): Path? {
        if (yerelMi(a.kaynak)) return yerelDepo!!.dosya(a)?.takeIf { (fs.metadataOrNull(it)?.size ?: 0L) > 0L }
        val ana = yol(a)
        return UZANTILAR.map { if (it == "html") ana else ana.parent!! / ana.name.replace(".html", ".$it") }
            .firstOrNull { (fs.metadataOrNull(it)?.size ?: 0L) > 0L }
    }

    fun varMi(a: OnbellekAnahtari): Boolean = bul(a) != null

    /**
     * Kaydın son yazılma zamanı (epoch ms); kayıt yoksa null. Zorla
     * yeniden indirmede bir sayfanın aynı çalıştırmada başka ayetleri de
     * tazeleyip tazelemediğini anlamak için kullanılır.
     */
    fun damga(a: OnbellekAnahtari): Long? = bul(a)?.let { fs.metadataOrNull(it)?.lastModifiedAtMillis ?: 0L }

    fun oku(a: OnbellekAnahtari): OnbellekIcerigi {
        val dosya = bul(a) ?: return OnbellekIcerigi.Yok
        val metin = try {
            if (yerelMi(a.kaynak)) yerelDepo!!.coz(a.kaynak, fs.read(dosya) { readByteArray() })
            else fs.read(dosya) { readUtf8() }
        } catch (_: IOException) {
            return OnbellekIcerigi.Yok
        }
        if (metin.trim() == BULUNAMADI_ISARETI) return OnbellekIcerigi.Bulunamadi
        // Eski önbellekte sitenin "tefsir yok" sayfası içerik olarak kalmış olabilir
        if (gecersizIcerik(a.kaynak, metin)) return OnbellekIcerigi.Bulunamadi
        return OnbellekIcerigi.Metin(metin)
    }

    /** Dosyayı yalnız işaretçi boyutundaysa okur; büyük taramalar için ucuz denetim. */
    fun bulunamadiIsaretliMi(a: OnbellekAnahtari): Boolean {
        if (yerelMi(a.kaynak)) return false
        val dosya = bul(a) ?: return false
        val boyut = fs.metadataOrNull(dosya)?.size ?: return false
        if (boyut > ISARET_YOKLAMA_SINIRI) return false
        return runCatching { fs.read(dosya) { readUtf8() }.trim() == BULUNAMADI_ISARETI }.getOrDefault(false)
    }

    /**
     * Atomik yazma: içerik yazıcıya özgü geçici dosyaya yazılıp tamamlanınca
     * yerine taşınır; kesinti yarım dosya bırakmaz, aynı anahtarı eşzamanlı
     * yazan iki iş birbirinin geçici dosyasını bozmaz (son tamamlanan kalır).
     * Önbellek temizliği aynı anda klasörü kaldırırsa yazma bir kez yinelenir.
     * Yerel kaynağa yazılmaz.
     */
    fun kaydet(a: OnbellekAnahtari, html: String) {
        if (yerelMi(a.kaynak)) return
        val hedef = yol(a)
        val klasor = hedef.parent!!
        var deneme = 0
        while (true) {
            val gecici = klasor / "${hedef.name}.${Random.nextLong().toULong().toString(16)}$GECICI_EK"
            try {
                fs.createDirectories(klasor)
                fs.write(gecici) { writeUtf8(html) }
                fs.atomicMove(gecici, hedef)
                return
            } catch (e: IOException) {
                if (++deneme >= 2) throw e
            } finally {
                runCatching { fs.delete(gecici, mustExist = false) }
            }
        }
    }

    fun bulunamadiOlarakIsaretle(a: OnbellekAnahtari) = kaydet(a, BULUNAMADI_ISARETI)

    fun sil(a: OnbellekAnahtari): Boolean {
        if (yerelMi(a.kaynak)) return false
        var silindi = false
        val ana = yol(a)
        for (u in UZANTILAR) {
            val p = if (u == "html") ana else ana.parent!! / ana.name.replace(".html", ".$u")
            if (fs.exists(p)) {
                fs.delete(p)
                silindi = true
            }
        }
        return silindi
    }

    /** Önbellekteki toplam bayt. */
    fun boyut(): Long = onbellekDosyalari(kaynaklarKlasoru).sumOf { fs.metadataOrNull(it)?.size ?: 0L }

    fun dosyaSayisi(): Int = onbellekDosyalari(kaynaklarKlasoru).count()

    /**
     * Tüm önbelleği temizler; yalnız uygulamanın yazdığı .html/.htm dosyaları
     * silinir. Silinemeyen dosya sayısını döndürür (0: hepsi silindi).
     */
    fun temizle(): Int = dosyalariSil(kaynaklarKlasoru, kokuKoru = true)

    fun kaynagiTemizle(kaynak: String) {
        require(DosyaAdi.kimlikGuvenliMi(kaynak))
        dosyalariSil(kaynaklarKlasoru / kaynak, kokuKoru = false)
    }

    private fun onbellekDosyalari(klasor: Path): Sequence<Path> {
        if (!fs.exists(klasor)) return emptySequence()
        return fs.listRecursively(klasor).filter { p ->
            p.name.substringAfterLast('.', "") in UZANTILAR && fs.metadataOrNull(p)?.isRegularFile == true
        }
    }

    /** Silme sırasında başka iş dosya ekleyip kaldırabilir; kaybolan dosya hata sayılmaz. */
    private fun dosyalariSil(klasor: Path, kokuKoru: Boolean): Int {
        var kalan = 0
        onbellekDosyalari(klasor).toList().forEach {
            try {
                fs.delete(it, mustExist = false)
            } catch (_: IOException) {
                kalan++
            }
        }
        bosKlasorleriSil(klasor)
        if (!kokuKoru && fs.exists(klasor) && fs.list(klasor).isEmpty()) fs.delete(klasor)
        return kalan
    }

    private fun bosKlasorleriSil(klasor: Path) {
        if (!fs.exists(klasor)) return
        // Derinden yükseğe: önce en içtekiler
        val klasorler = fs.listRecursively(klasor)
            .filter { fs.metadataOrNull(it)?.isDirectory == true }
            .toList()
            .sortedByDescending { it.segments.size }
        for (k in klasorler) runCatching { if (fs.list(k).isEmpty()) fs.delete(k) }
    }
}
