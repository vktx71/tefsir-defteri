package com.vktx71.tefsirdefteri.guncelleme

import com.vktx71.tefsirdefteri.kaynak.AgEngeli
import com.vktx71.tefsirdefteri.kaynak.HttpIstemcisi
import io.ktor.http.URLBuilder
import io.ktor.http.Url
import io.ktor.http.takeFrom
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

/** Yayındaki kurulum dosyası; [ozet] SHA-256 (küçük harf onaltılık) ya da [ozetAdresi]nden okunur. */
data class KurulumDosyasi(
    val ad: String,
    val adres: String,
    val boyut: Long,
    val ozetAdresi: String? = null,
    val ozet: String? = null,
) {
    val tur: KurulumTuru get() = when {
        ad.endsWith(".msi", ignoreCase = true) -> KurulumTuru.MSI
        ad.endsWith("-Kurulum.exe") -> KurulumTuru.INNO
        else -> KurulumTuru.EXE
    }
}

enum class KurulumTuru { MSI, INNO, EXE }

/** Kurulu sürümden yeni yayın. [kurulum] yoksa yalnız sürüm sayfası açılabilir. */
data class GuncellemeBilgisi(
    val surum: String,
    val notlar: String,
    val sayfaAdresi: String,
    val kurulum: KurulumDosyasi?,
)

/** Sürüm bilgisi alınamadı ya da okunamadı; "güncelsiniz" sayılmaz. */
class GuncellemeHatasi(mesaj: String, neden: Throwable? = null) : Exception(mesaj, neden)

/**
 * Uygulama içi güncelleyici (Python `src/core/updater.py`): GitHub'daki
 * son yayını denetler. Taslak ve ön yayın atlanır; etiket yalnız rakam ve
 * noktadan oluşmalıdır. Kurulum dosyası adı etiketin sürümünden üretilir;
 * başka sürümün dosyası ya da başka kurulumun özeti seçilmez.
 */
object Guncelleme {
    const val GITHUB_DEPOSU = "vktx71/tefsir-defteri"
    const val SURUM_API_ADRESI = "https://api.github.com/repos/$GITHUB_DEPOSU/releases/latest"
    const val SURUM_SAYFASI = "https://github.com/$GITHUB_DEPOSU/releases/latest"

    /** Sürüm bilgisi api.github.com'dan, dosyalar github.com ve GitHub'ın dosya sunucularından gelir. */
    val IZINLI_SUNUCULAR = setOf(
        "api.github.com", "github.com", "objects.githubusercontent.com", "release-assets.githubusercontent.com",
    )

    private const val EN_COK_YANIT = 2L * 1024 * 1024
    private const val EN_COK_YONLENDIRME = 5
    private val SURUM = Regex("""\d+(\.\d+)*""")
    private val SHA256 = Regex("""^[0-9a-fA-F]{64}$""")
    private val json = Json { ignoreUnknownKeys = true }

    /** "v0.10.1" gibi metni karşılaştırılabilir sayı listesine çevirir; sayı olmayan ilk parçada durur. */
    fun ayristir(metin: String): List<Int> {
        val parcalar = mutableListOf<Int>()
        for (p in metin.trim().trimStart('v', 'V').split('.')) {
            val rakam = Regex("^\\d+").find(p)?.value?.toIntOrNull() ?: break
            parcalar += rakam
        }
        return parcalar
    }

    /** Aday kurulu sürümden yeni mi; sondaki sıfırlar yok sayılır (0.13 = 0.13.0). */
    fun yeniMi(aday: String, kurulu: String): Boolean {
        val a = ayristir(aday).dropLastWhile { it == 0 }
        if (ayristir(aday).isEmpty()) return false
        val k = ayristir(kurulu).dropLastWhile { it == 0 }
        for (i in 0 until maxOf(a.size, k.size)) {
            val x = a.getOrElse(i) { -1 }
            val y = k.getOrElse(i) { -1 }
            if (x != y) return x > y
        }
        return false
    }

    /**
     * Platforma göre aranacak kurulum dosyası adları (öncelik sırasıyla).
     * Windows: KMP MSI kurucusu, ardından Python Inno Setup kurucusu.
     */
    fun windowsKurulumAdlari(surum: String): List<String> = listOf(
        "TefsirDefteri-$surum.msi",
        "tefsir-defteri-$surum.msi",
        "TefsirDefteri-$surum-Kurulum.exe",
    )

    /**
     * Releases API yanıtından güncelleme bilgisi çıkarır; yeni değilse,
     * taslak ya da ön yayınsa veya etiket geçersizse null.
     */
    fun yanitiCoz(metin: String, kurulu: String, kurulumAdlari: (String) -> List<String> = { emptyList() }): GuncellemeBilgisi? {
        val veri = try {
            json.parseToJsonElement(metin) as? JsonObject
        } catch (e: Exception) {
            throw GuncellemeHatasi("Sürüm bilgisi okunamadı", e)
        } ?: return null
        if (veri.bool("draft") || veri.bool("prerelease")) return null
        val surum = veri.metin("tag_name").orEmpty().trimStart('v', 'V')
        if (!SURUM.matches(surum) || !yeniMi(surum, kurulu)) return null
        val sayfa = veri.metin("html_url")?.takeIf(::izinliMi) ?: SURUM_SAYFASI
        val varliklar = (veri["assets"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
        val adaylar = kurulumAdlari(surum)
        val kurulum = adaylar.firstNotNullOfOrNull { ad ->
            val v = varliklar.firstOrNull { it.metin("name") == ad } ?: return@firstNotNullOfOrNull null
            val adres = v.metin("browser_download_url")?.takeIf(::izinliMi) ?: return@firstNotNullOfOrNull null
            val ozetAdresi = varliklar.firstOrNull { it.metin("name") == "$ad.sha256" }?.metin("browser_download_url")?.takeIf(::izinliMi)
            // GitHub varlıkların özetini "digest": "sha256:..." alanında da verir
            val ozet = v.metin("digest")?.takeIf { it.startsWith("sha256:") }?.substringAfter(':')?.takeIf { SHA256.matches(it) }?.lowercase()
            KurulumDosyasi(ad, adres, (v["size"] as? JsonPrimitive)?.longOrNull ?: 0L, ozetAdresi, ozet)
        }
        return GuncellemeBilgisi(surum, veri.metin("body").orEmpty().trim(), sayfa, kurulum)
    }

    /** "<onaltılık>  dosya-adı" biçimindeki .sha256 dosyasından özeti çıkarır. */
    fun ozetDosyasiniCoz(metin: String): String? =
        metin.trim().split(Regex("\\s+")).firstOrNull()?.takeIf { SHA256.matches(it) }?.lowercase()

    /** Adres HTTPS ve izinli GitHub sunucularından biri mi. */
    fun izinliMi(adres: String): Boolean = try {
        val u = Url(adres)
        u.protocol.name == "https" && u.host.lowercase() in IZINLI_SUNUCULAR
    } catch (_: Exception) {
        false
    }

    /**
     * Son yayını getirir. Yalnız izinli sunuculara yönlendirme izlenir;
     * 200 dışı yanıt (istek sınırı, sunucu hatası) [GuncellemeHatasi] olur.
     */
    suspend fun denetle(http: HttpIstemcisi, kurulu: String, kurulumAdlari: (String) -> List<String> = { emptyList() }): GuncellemeBilgisi? {
        val govde = getir(http, SURUM_API_ADRESI, EN_COK_YANIT)
        return yanitiCoz(govde.decodeToString(), kurulu, kurulumAdlari)
    }

    /** İzinli sunucular arasında yönlendirmeleri izleyerek GET. */
    suspend fun getir(http: HttpIstemcisi, adres: String, enCokBayt: Long): ByteArray {
        var guncel = adres
        repeat(EN_COK_YONLENDIRME + 1) {
            if (!izinliMi(guncel)) throw AgEngeli("İzin verilmeyen adres: $guncel")
            val y = http.getir(guncel, enCokBayt)
            if (y.yonlendirmeMi) {
                guncel = y.konum?.let { URLBuilder(guncel).takeFrom(it).buildString() } ?: throw GuncellemeHatasi("Yönlendirme adresi yok")
                return@repeat
            }
            if (y.durum != 200) throw GuncellemeHatasi("Sürüm bilgisi alınamadı (HTTP ${y.durum})")
            return y.govde
        }
        throw GuncellemeHatasi("Çok fazla yönlendirme")
    }

    private fun JsonObject.metin(a: String): String? = (this[a] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
    private fun JsonObject.bool(a: String): Boolean = (this[a] as? JsonPrimitive)?.booleanOrNull == true
}
