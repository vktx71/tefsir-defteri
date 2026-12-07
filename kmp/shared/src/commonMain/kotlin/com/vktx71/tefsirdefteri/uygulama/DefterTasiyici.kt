package com.vktx71.tefsirdefteri.uygulama

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.HashingSink
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.blackholeSink
import okio.buffer
import okio.use
import kotlin.random.Random

/** Taşımanın anlık durumu; bayt üzerinden ilerler. */
data class TasimaIlerlemesi(val asama: Asama, val islenenBayt: Long, val toplamBayt: Long) {
    enum class Asama { KOPYALANIYOR, DOGRULANIYOR, KAYDEDILIYOR, ESKISI_SILINIYOR, TAMAMLANDI }

    val oran: Float get() = if (toplamBayt <= 0) 1f else (islenenBayt.toFloat() / toplamBayt).coerceIn(0f, 1f)
}

class TasimaHatasi(mesaj: String, neden: Throwable? = null) : Exception(mesaj, neden)

/** Taşımanın sonucu. Yeni yer her iki durumda da kalıcı olarak seçilmiştir. */
sealed interface TasimaSonucu {
    data object Tamamlandi : TasimaSonucu

    /**
     * Defterler yeni yerde ve ayar kaydedildi, ama eski yerde silinemeyen
     * ya da taşıma sırasında değişmiş [kalan] dosya var. Silme yeniden
     * denenebilir; işlem günlüğü bu yüzden durur.
     */
    data class TemizlikEksik(val kaynak: Path, val kalan: Int) : TasimaSonucu
}

/** Kalıcı işlem günlüğündeki tek dosya: kaynağa göreli yol, boyut ve SHA-256 özeti. */
@Serializable
data class TasimaKaydi(val yol: String, val boyut: Long, val ozet: String)

/** İşlem günlüğünün aşaması; yeniden başlatmada nereden devam edileceğini söyler. */
@Serializable
enum class GunlukAsamasi {
    /** Hazırlık klasörüne kopyalanıyor; ayar değişmedi, kaynak sağlam. */
    KOPYALANIYOR,

    /** Doğrulanmış kopyalar hedefe yerleştiriliyor; ayar henüz değişmemiş olabilir. */
    YERLESTIRILIYOR,

    /** Ayar yeni yeri gösteriyor; geriye yalnız eski kopyanın temizliği kaldı. */
    AYAR_KAYDEDILDI,
}

@Serializable
data class TasimaGunlugu(
    val kaynak: String,
    val hedef: String,
    val hazirlik: String,
    val yeniYer: DepolamaYeri,
    val asama: GunlukAsamasi,
    val dosyalar: List<TasimaKaydi>,
)

/**
 * Defter klasörünü bir depolama kökünden ötekine güvenli taşır.
 *
 * Sıra: (1) her dosya hedefin içinde bu işlem için yeni açılan, benzersiz
 * adlı hazırlık klasörüne kopyalanır ve
 * boyutu ile SHA-256 özeti kaynağınkiyle karşılaştırılır; (2) doğrulanmış
 * kopyalar hedefe atomik taşımayla yerleştirilir, hedefte aynı adlı dosya
 * varsa üzerine yazılmaz; (3) yeni yer ayara kalıcı olarak yazılır;
 * (4) ancak bundan sonra eski kopya silinir ve silinecek her dosya önce
 * yeniden doğrulanır, taşıma listesinde olmayan ya da değişmiş dosyaya
 * dokunulmaz.
 *
 * Her aşama [gunlukYolu] dosyasına yazılır. Süreç yarıda kesilirse
 * [yarimKalaniTamamla] aşamaya göre ya geri alır (ayar değişmediyse eski
 * yer sağlamdır) ya da temizliği bitirir. Ayar kaydedilmeden önce kaynakta
 * hiçbir şey silinmez.
 */
class DefterTasiyici(private val fs: FileSystem, private val gunlukYolu: Path) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    companion object {
        /**
         * Hazırlık klasörü adının öneki. Klasör hedefin içinde açılır (aynı
         * dosya sistemi ve yazma izni hedefinkiyle aynıdır; üst klasör
         * yazılamasa da olur) ve adı her taşımada rastgele bir ekle
         * benzersizdir. Var olan bir klasör asla hazırlık olarak kullanılmaz.
         */
        const val HAZIRLIK_KLASORU = ".tefsir-defteri-tasima"

        /** Hazırlık klasörünün adı bu işlemin açtığı biçimde mi (önek + rastgele ek). */
        internal fun hazirlikAdiMi(ad: String): Boolean =
            ad.startsWith("$HAZIRLIK_KLASORU-") && ad.length > HAZIRLIK_KLASORU.length + 1

        /**
         * Dosya sistemi istisnasını yerelleştirilebilir Türkçe nedene çevirir;
         * Java'nın ham İngilizce iletisi kullanıcıya gösterilmez.
         */
        fun nedenMetni(e: Throwable): String {
            val ileti = e.message.orEmpty()
            val tur = e::class.simpleName.orEmpty()
            val yol = Regex("(?:failed to create directory|failed to create|failed to delete|failed to move)[^:]*: (.+)\$")
                .find(ileti)?.groupValues?.get(1)?.trim()
            return when {
                tur.contains("AccessDenied") || ileti.contains("Permission denied", true) || ileti.contains("Access is denied", true) ||
                    ileti.contains("Read-only file system", true) ->
                    "Yazma izni yok: ${yol ?: ileti.substringBefore(" (").substringBefore(":").ifBlank { "?" }}"
                ileti.contains("No space left", true) || ileti.contains("not enough space", true) -> "Diskte yeterli yer yok"
                tur.contains("NoSuchFile") || tur.contains("FileNotFound") -> "Dosya bulunamadı: ${ileti.substringBefore(" (")}"
                yol != null -> "Klasör oluşturulamadı: $yol"
                else -> "Dosya işlemi başarısız oldu"
            }
        }
    }

    /**
     * [kaynak] klasörünü [hedef] klasörüne taşır. [ayariKaydet] yeni yeri
     * kalıcı yazar; false dönerse taşıma geri alınır ve hata atılır.
     */
    suspend fun tasi(
        kaynak: Path,
        hedef: Path,
        yeniYer: DepolamaYeri,
        ayariKaydet: suspend (DepolamaYeri) -> Boolean,
        ilerleme: (TasimaIlerlemesi) -> Unit = {},
    ): TasimaSonucu {
        if (fs.exists(gunlukYolu)) throw TasimaHatasi("Önceki taşıma tamamlanmadı; önce onun temizliği bitmeli")
        if (!fs.exists(kaynak)) {
            fs.createDirectories(hedef)
            if (!ayariKaydet(yeniYer)) throw TasimaHatasi("Depolama seçimi kaydedilemedi")
            ilerleme(TasimaIlerlemesi(TasimaIlerlemesi.Asama.TAMAMLANDI, 0, 0))
            return TasimaSonucu.Tamamlandi
        }
        val kayitlar = manifestCikar(kaynak).filterNot { k -> k.yol.split('/', '\\').any { hazirlikAdiMi(it) } }
        for (k in kayitlar) {
            if (fs.exists(hedef / k.yol)) throw TasimaHatasi("Hedefte aynı adlı dosya var: ${hedef / k.yol}")
        }
        val toplam = kayitlar.sumOf { it.boyut }
        // Hazırlık hedefin içinde, bu işleme özgü yeni bir klasör: üst klasörün
        // yazılabilirliği gerekmez, yerleştirme aynı dosya sisteminde kalır ve
        // önceden var olan (başkasına ait) bir klasöre hiç dokunulmaz.
        val hazirlik = try {
            fs.createDirectories(hedef)
            hazirlikAc(hedef)
        } catch (e: TasimaHatasi) {
            throw e
        } catch (e: Exception) {
            throw TasimaHatasi("Hedef klasöre yazılamıyor: $hedef", e)
        }
        var gunluk = TasimaGunlugu(kaynak.toString(), hedef.toString(), hazirlik.toString(), yeniYer, GunlukAsamasi.KOPYALANIYOR, kayitlar)

        try {
            gunluguYaz(gunluk)
            kopyalaVeDogrula(kaynak, hazirlik, kayitlar, toplam, ilerleme)
            gunluk = gunluk.copy(asama = GunlukAsamasi.YERLESTIRILIYOR)
            gunluguYaz(gunluk)
            yerlestir(hazirlik, hedef, kayitlar)
            ilerleme(TasimaIlerlemesi(TasimaIlerlemesi.Asama.KAYDEDILIYOR, toplam, toplam))
            // Ayar kaydı iptal edilemez: yarıda kalan kayıt eski ve yeni yeri karıştırmasın
            val kaydedildi = withContext(NonCancellable) { ayariKaydet(yeniYer) }
            if (!kaydedildi) throw TasimaHatasi("Depolama seçimi kaydedilemedi; taşıma geri alındı")
        } catch (e: Throwable) {
            withContext(NonCancellable) { geriAl(gunluk) }
            if (e is CancellationException) throw e
            throw e as? TasimaHatasi ?: TasimaHatasi("Kopyalanamadı: ${nedenMetni(e)}", e)
        }
        gunluk = gunluk.copy(asama = GunlukAsamasi.AYAR_KAYDEDILDI)
        // Ayar artık yeni yeri gösteriyor; günlük yazılamasa da veri iki yerde de sağlam
        runCatching { gunluguYaz(gunluk) }
        ilerleme(TasimaIlerlemesi(TasimaIlerlemesi.Asama.ESKISI_SILINIYOR, toplam, toplam))
        val sonuc = withContext(NonCancellable) { eskiyiTemizle(gunluk) }
        ilerleme(TasimaIlerlemesi(TasimaIlerlemesi.Asama.TAMAMLANDI, toplam, toplam))
        return sonuc
    }

    /** Bekleyen işlem günlüğü; yoksa ya da okunamıyorsa null. */
    fun bekleyenGunluk(): TasimaGunlugu? = try {
        if (!fs.exists(gunlukYolu)) null
        else json.decodeFromString(TasimaGunlugu.serializer(), fs.read(gunlukYolu) { readUtf8() })
    } catch (_: Exception) {
        null
    }

    /**
     * Yarıda kalan taşımayı sonuçlandırır. [mevcutYer] ayar dosyasındaki
     * seçimdir: yeni yeri gösteriyorsa ayar kaydı tamamlanmıştır ve yalnız
     * temizlik kalır; göstermiyorsa hedefe yerleştirilenler geri alınır.
     * Günlük yoksa null döner. Kök erişilemiyorsa (hafıza kartı çıkarılmış)
     * günlük durur ve bir sonraki açılışta yeniden denenir.
     */
    suspend fun yarimKalaniTamamla(mevcutYer: DepolamaYeri?, ayariKaydet: suspend (DepolamaYeri) -> Boolean): TasimaSonucu? =
        yarimKalaniTamamla({ mevcutYer == it.yeniYer }, { ayariKaydet(it.yeniYer) })

    /**
     * Genel biçim: [ayarYeniMi] ayarın günlükteki hedefi gösterip
     * göstermediğini, [ayariUygula] hedefi kalıcı yazmayı söyler. Masaüstü
     * klasör taşıması bunu hedef yoluyla kullanır.
     */
    suspend fun yarimKalaniTamamla(
        ayarYeniMi: (TasimaGunlugu) -> Boolean,
        ayariUygula: suspend (TasimaGunlugu) -> Boolean,
    ): TasimaSonucu? {
        val gunluk = bekleyenGunluk() ?: run {
            // Okunamayan günlük: ayar değişmediyse kaynak sağlam; günlüğü bırakmak taşımayı kilitler
            if (fs.exists(gunlukYolu)) runCatching { fs.delete(gunlukYolu) }
            return null
        }
        val ayarYeni = ayarYeniMi(gunluk)
        return when {
            gunluk.asama == GunlukAsamasi.AYAR_KAYDEDILDI || (gunluk.asama == GunlukAsamasi.YERLESTIRILIYOR && ayarYeni) -> {
                if (!ayarYeni && !ayariUygula(gunluk)) return null
                val g = gunluk.copy(asama = GunlukAsamasi.AYAR_KAYDEDILDI)
                runCatching { gunluguYaz(g) }
                eskiyiTemizle(g)
            }
            else -> {
                geriAl(gunluk)
                null
            }
        }
    }

    /** Bekleyen günlükteki eski kopyanın temizliğini yeniden dener. */
    fun temizligiYenidenDene(): TasimaSonucu? {
        val g = bekleyenGunluk() ?: return null
        if (g.asama != GunlukAsamasi.AYAR_KAYDEDILDI) return null
        return eskiyiTemizle(g)
    }

    // --- Aşamalar ---

    private suspend fun kopyalaVeDogrula(
        kaynak: Path,
        hazirlik: Path,
        kayitlar: List<TasimaKaydi>,
        toplam: Long,
        ilerleme: (TasimaIlerlemesi) -> Unit,
    ) {
        var islenen = 0L
        for (k in kayitlar) {
            currentCoroutineContext().ensureActive()
            val h = hazirlik / k.yol
            h.parent?.let { fs.createDirectories(it) }
            fs.copy(kaynak / k.yol, h)
            islenen += k.boyut
            ilerleme(TasimaIlerlemesi(TasimaIlerlemesi.Asama.KOPYALANIYOR, islenen, toplam))
        }
        islenen = 0L
        for (k in kayitlar) {
            currentCoroutineContext().ensureActive()
            if (!ayniMi(hazirlik / k.yol, k)) throw TasimaHatasi("Kopya doğrulanamadı: ${k.yol}")
            // Kaynak kopyalama sırasında değiştiyse liste artık geçersiz
            if (!ayniMi(kaynak / k.yol, k)) throw TasimaHatasi("Taşıma sırasında dosya değişti: ${k.yol}")
            islenen += k.boyut
            ilerleme(TasimaIlerlemesi(TasimaIlerlemesi.Asama.DOGRULANIYOR, islenen, toplam))
        }
    }

    /** Hazırlıktaki kopyaları hedefe taşır; hedefte olan dosyanın üzerine yazmaz. */
    private fun yerlestir(hazirlik: Path, hedef: Path, kayitlar: List<TasimaKaydi>) {
        for (k in kayitlar) {
            val kaynakKopya = hazirlik / k.yol
            val son = hedef / k.yol
            if (fs.exists(son)) {
                // Yarıda kalan önceki yerleştirmenin bıraktığı aynı dosya kabul edilir
                if (ayniMi(son, k)) { fs.delete(kaynakKopya, mustExist = false); continue }
                throw TasimaHatasi("Hedefte aynı adlı dosya var: $son")
            }
            son.parent?.let { fs.createDirectories(it) }
            fs.atomicMove(kaynakKopya, son)
        }
        hazirligiTemizle(hazirlik, kayitlar)
    }

    /**
     * Yeni, benzersiz adlı hazırlık klasörü açar. Ad zaten varsa (çok düşük
     * olasılık) başka ad denenir; var olan klasör hiçbir zaman kullanılmaz.
     */
    private fun hazirlikAc(hedef: Path): Path {
        repeat(8) {
            val aday = hedef / "$HAZIRLIK_KLASORU-${Random.nextLong().toULong().toString(16)}"
            if (fs.metadataOrNull(aday) == null) {
                fs.createDirectory(aday, mustCreate = true)
                return aday
            }
        }
        throw TasimaHatasi("Hedef klasöre yazılamıyor: $hedef")
    }

    /**
     * Hazırlık klasöründen yalnız bu taşımanın listesindeki ve özeti tutan
     * dosyaları siler, sonra boş kalan klasörleri kaldırır. Listede olmayan
     * (başkasına ait) dosyaya dokunulmaz; eski sürümlerin sabit adlı
     * klasöründe de yalnız kendi dosyalarımız silinir.
     */
    private fun hazirligiTemizle(hazirlik: Path, kayitlar: List<TasimaKaydi>) {
        if (fs.metadataOrNull(hazirlik)?.isDirectory != true) return
        // Benzersiz adlı klasörü bu işlem yeni açtı (mustCreate): içi tümüyle bizimdir,
        // yarım kalmış kopyalarla birlikte silinebilir
        if (hazirlikAdiMi(hazirlik.name)) {
            runCatching { fs.deleteRecursively(hazirlik) }
            return
        }
        for (k in kayitlar) {
            val p = hazirlik / k.yol
            runCatching { if (ayniMi(p, k)) fs.delete(p, mustExist = false) }
        }
        runCatching { bosKlasorleriSil(hazirlik) }
    }

    /**
     * Ayar kaydedilmeden yarıda kalan taşımayı geri alır: hedefe yalnız bu
     * taşımanın yerleştirdiği (özeti listedekiyle aynı) dosyalar silinir,
     * hazırlık klasörü ve günlük kaldırılır. Kaynağa dokunulmaz.
     */
    private fun geriAl(g: TasimaGunlugu) {
        try {
            val hedef = g.hedef.toPath()
            if (g.asama != GunlukAsamasi.KOPYALANIYOR) {
                for (k in g.dosyalar) {
                    val p = hedef / k.yol
                    if (ayniMi(p, k)) fs.delete(p, mustExist = false)
                }
                bosKlasorleriSil(hedef)
            }
            hazirligiTemizle(g.hazirlik.toPath(), g.dosyalar)
            fs.delete(gunlukYolu, mustExist = false)
        } catch (_: IOException) {
            // Kök erişilemiyor: günlük durur, sonraki açılışta yeniden denenir
        }
    }

    /**
     * Eski kopyayı listeye göre siler. Silinecek her dosya önce yeniden
     * doğrulanır; değişmiş ya da sonradan eklenmiş dosya bırakılır ve
     * kalan sayısına girer.
     */
    private fun eskiyiTemizle(g: TasimaGunlugu): TasimaSonucu {
        val kaynak = g.kaynak.toPath()
        val hedef = g.hedef.toPath()
        var silinemeyen = false
        for (k in g.dosyalar) {
            val p = kaynak / k.yol
            try {
                // Hedefteki kopya sağlam değilse ya da kaynak taşıma sırasında değiştiyse silinmez
                if (fs.exists(p) && ayniMi(p, k) && ayniMi(hedef / k.yol, k)) fs.delete(p)
            } catch (_: IOException) {
                silinemeyen = true
            }
        }
        // Kalan: silinmeyen her normal dosya (değişmiş, listede olmayan ya da silinemeyen)
        val kalan = try {
            bosKlasorleriSil(kaynak)
            if (fs.metadataOrNull(kaynak)?.isDirectory == true) {
                fs.listRecursively(kaynak).count { fs.metadataOrNull(it)?.isRegularFile == true }
            } else 0
        } catch (_: IOException) {
            -1
        }
        return if (kalan == 0 && !silinemeyen) {
            runCatching { fs.delete(gunlukYolu, mustExist = false) }
            TasimaSonucu.Tamamlandi
        } else {
            TasimaSonucu.TemizlikEksik(kaynak, kalan.coerceAtLeast(1))
        }
    }

    // --- Yardımcılar ---

    private fun manifestCikar(kaynak: Path): List<TasimaKaydi> =
        fs.listRecursively(kaynak)
            .filter { fs.metadataOrNull(it)?.isRegularFile == true }
            .map { p -> TasimaKaydi(p.relativeTo(kaynak).toString(), fs.metadataOrNull(p)?.size ?: 0L, ozet(p)) }
            .toList()
            .sortedBy { it.yol }

    private fun ayniMi(p: Path, k: TasimaKaydi): Boolean {
        val m = fs.metadataOrNull(p) ?: return false
        return m.isRegularFile && m.size == k.boyut && ozet(p) == k.ozet
    }

    private fun gunluguYaz(g: TasimaGunlugu) {
        gunlukYolu.parent?.let { fs.createDirectories(it) }
        val gecici = (gunlukYolu.parent ?: gunlukYolu) / "${gunlukYolu.name}.${Random.nextLong().toULong().toString(16)}.yaziliyor"
        try {
            fs.write(gecici) { writeUtf8(json.encodeToString(TasimaGunlugu.serializer(), g)) }
            fs.atomicMove(gecici, gunlukYolu)
        } finally {
            fs.delete(gecici, mustExist = false)
        }
    }

    private fun ozet(yol: Path): String {
        val karma = HashingSink.sha256(blackholeSink())
        val yazici = karma.buffer()
        try {
            fs.source(yol).buffer().use { it.readAll(yazici) }
            yazici.flush()
            return karma.hash.hex()
        } finally {
            yazici.close()
        }
    }

    private fun bosKlasorleriSil(klasor: Path) {
        if (fs.metadataOrNull(klasor)?.isDirectory != true) return
        for (c in fs.list(klasor)) bosKlasorleriSil(c)
        if (fs.list(klasor).isEmpty()) runCatching { fs.delete(klasor) }
    }

    /** Klasördeki dosyaların toplam boyutu; yoksa 0. */
    fun boyut(klasor: Path): Long = try {
        if (!fs.exists(klasor)) 0L
        else fs.listRecursively(klasor).sumOf { fs.metadataOrNull(it)?.takeIf { m -> m.isRegularFile }?.size ?: 0L }
    } catch (_: IOException) {
        0L
    }
}
