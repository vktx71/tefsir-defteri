package com.vktx71.tefsirdefteri.kapak

import com.vktx71.tefsirdefteri.disaaktarma.KapakGorseli
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import okio.Buffer
import okio.FileSystem
import okio.IOException
import okio.Path

/** Görsel sınırı aşıyor; arayüzde "görsel çok büyük" olarak gösterilir. */
class KapakBoyutHatasi(val sinir: Long) : IOException("Görsel ${sinir / (1024 * 1024)} MB sınırını aşıyor")

/**
 * Defter klasöründeki özel kapak dosyası. Defter JSON'ındaki ad yalnız
 * uygulamanın ürettiği tek parçalı adlardan biri olabilir; dosya defter
 * klasöründe, sembolik bağlantı olmayan normal bir dosya olmalı ve
 * boyut sınırıyla okunur. Böylece değiştirilmiş bir defter, makinedeki
 * başka bir dosyayı önizlemeye ya da çıktıya taşıyamaz.
 */
object KapakDosyasi {
    /** Galeri ve dosyadan okunan kapak görselinin en büyük boyutu. */
    const val EN_BUYUK_BAYT = 25L * 1024 * 1024

    private const val ON_EK = "kapak-ozel"

    /**
     * Kabul edilen adlar: yeni benzersiz ad (kapak-ozel-<onaltılık>),
     * eski sabit ad (kapak-ozel) ve masaüstünün custom_cover adı.
     */
    private val AD = Regex("^(kapak-ozel(-[0-9a-f]{8,32})?|custom_cover)\\.(png|jpg|jpeg)$")

    fun adGecerliMi(ad: String): Boolean = AD.matches(ad)

    /**
     * Defter JSON'ındaki custom_path değerini temizler. Masaüstünün eski
     * projeleri mutlak yol saklamış olabilir; masaüstü gibi yalnız son
     * parça alınır. Geçersiz ad null olur.
     */
    fun temizle(ham: String?): String? =
        ham?.trim()?.substringAfterLast('/')?.substringAfterLast('\\')?.takeIf(::adGecerliMi)

    /** Yeni kapak için benzersiz ad; [uzanti] ".png" ya da ".jpg". */
    fun yeniAd(uzanti: String): String {
        require(uzanti == ".png" || uzanti == ".jpg") { "Desteklenmeyen kapak uzantısı: $uzanti" }
        return "$ON_EK-${Uuid.random().toHexString().take(16)}$uzanti"
    }

    /**
     * [ad] defter klasöründe güvenle okunabilecek kapaksa yolu; değilse
     * null. Kanonik yol, kanonik defter klasörünün doğrudan çocuğu olmalı.
     */
    fun yol(fs: FileSystem, klasor: Path, ad: String?): Path? {
        if (ad == null || !adGecerliMi(ad)) return null
        val aday = klasor / ad
        val meta = fs.metadataOrNull(aday) ?: return null
        if (!meta.isRegularFile || meta.symlinkTarget != null) return null
        val kanonik = runCatching { fs.canonicalize(aday) }.getOrNull() ?: return null
        val kok = runCatching { fs.canonicalize(klasor) }.getOrNull() ?: return null
        if (kanonik.parent != kok) return null
        val kanonikMeta = fs.metadataOrNull(kanonik) ?: return null
        if (!kanonikMeta.isRegularFile) return null
        if ((kanonikMeta.size ?: 0L) > EN_BUYUK_BAYT) return null
        return kanonik
    }

    /** Defterdeki kapağı sınırlı okur; geçersiz, yok ya da okunamıyorsa null. */
    fun oku(fs: FileSystem, klasor: Path, ad: String?): ByteArray? {
        val y = yol(fs, klasor, ad) ?: return null
        return runCatching { sinirliOku(fs, y) }.getOrNull()
    }

    /**
     * Seçilen görseli doğrulayıp gömmeye hazır biçime çevirir (gerçek
     * uzantı ve içerik türüyle). Platform işleyicisi yoksa yalnız PNG ve
     * JPEG imzası taşıyan bayt olduğu gibi kabul edilir. Geçersizse null.
     */
    fun dogrula(uretici: KapakUretici?, bayt: ByteArray): KapakGorseli? {
        if (bayt.size > EN_BUYUK_BAYT) return null
        if (uretici != null) return runCatching { uretici.hazirla(KapakKaynagi.Bayt(bayt)) }.getOrNull()
        return when {
            GorselIsleyici.pngMi(bayt) -> KapakGorseli(bayt, ".png", "image/png")
            GorselIsleyici.jpegMi(bayt) -> KapakGorseli(bayt, ".jpg", "image/jpeg")
            else -> null
        }
    }

    /**
     * Kapağı değiştirir: yeni görsel benzersiz adla yazılır, [kaydet] onu
     * deftere işler. Kayıt başarılıysa eski kapak silinir ve yeni ad döner;
     * yazma ya da kayıt başarısızsa yeni dosya silinir, eski kapak ve
     * başvurusu olduğu gibi kalır, null döner.
     */
    suspend fun degistir(
        fs: FileSystem,
        klasor: Path,
        gorsel: KapakGorseli,
        eski: String?,
        kaydet: suspend (String) -> Boolean,
    ): String? {
        val ad = yeniAd(gorsel.uzanti)
        val yeni = klasor / ad
        val yazildi = withContext(Dispatchers.IO) {
            runCatching { fs.write(yeni, mustCreate = true) { write(gorsel.bayt) } }
                .onFailure { runCatching { fs.delete(yeni, mustExist = false) } }
                .isSuccess
        }
        if (!yazildi) return null
        // İptalde dosya bırakılır: kayıt tamamlanmış olabilir, başvuru boşa düşmesin
        val kaydedildi = try {
            kaydet(ad)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
        withContext(Dispatchers.IO) {
            if (!kaydedildi) {
                runCatching { fs.delete(yeni, mustExist = false) }
            } else if (eski != null && eski != ad) {
                yol(fs, klasor, eski)?.let { runCatching { fs.delete(it) } }
            }
        }
        return if (kaydedildi) ad else null
    }

    /** Dosyayı en çok [sinir] bayt okur; aşarsa [KapakBoyutHatasi]. */
    fun sinirliOku(fs: FileSystem, yol: Path, sinir: Long = EN_BUYUK_BAYT): ByteArray {
        val tampon = Buffer()
        fs.source(yol).use { kaynak ->
            while (true) {
                val n = kaynak.read(tampon, 64 * 1024L)
                if (n < 0) break
                if (tampon.size > sinir) throw KapakBoyutHatasi(sinir)
            }
        }
        return tampon.readByteArray()
    }
}
