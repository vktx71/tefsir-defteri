package com.vktx71.tefsirdefteri.disaaktarma

import kotlin.time.Clock
import okio.FileSystem
import okio.IOException
import okio.Path

/**
 * Çıktı dosyası başka bir programda açık olduğu için yerine konamadı
 * (Python OutputFileLockedError). İleti kullanıcıya olduğu gibi gösterilir.
 */
class CiktiDosyasiKilitliHatasi(val yol: Path, neden: Throwable? = null) :
    IOException("${yol.name} başka bir programda açık. Kapatıp yeniden deneyin.", neden)

/** Platform taşımasının sonucu: yerine kondu ya da hedef kilitli. */
internal enum class TasimaSonucu { TAMAM, KILITLI }

/**
 * [gecici] dosyasını [hedef] yerine koyar. Önce atomik değiştirme denenir;
 * dosya sistemi desteklemiyorsa (ağ sürücüsü, FUSE) aynı klasörde düz
 * değiştirmeye düşer. Hedef başka bir programda açıksa KILITLI döner;
 * öteki hatalar fırlatılır.
 */
internal expect fun platformTasi(gecici: Path, hedef: Path): TasimaSonucu

/** Platformun gerçek dosya sistemi (okio FileSystem.SYSTEM). */
internal expect val sistemDosyaSistemi: FileSystem

/** Kilit beklemesi (iş parçacığını kısa süre uyutur). */
internal expect fun platformBekle(ms: Long)

/**
 * Çıktı dosyalarının güvenli yayımlanması (Python atomic_output_path):
 * hedef kilitliyse birkaç kez beklenip yeniden denenir, olmazsa
 * [CiktiDosyasiKilitliHatasi]; yarıda kalmış eski geçici dosyalar
 * temizlenir.
 */
object CiktiYayimlama {
    const val YENIDEN_DENEME = 5
    const val BEKLEME_MS = 200L

    /** Bu yaştan eski geçici dosyalar silinir; daha yenisi süren başka bir üretimin olabilir. */
    const val ESKI_GECICI_MS = 60 * 60 * 1000L

    fun yayimla(gecici: Path, hedef: Path) {
        for (deneme in 0..YENIDEN_DENEME) {
            if (platformTasi(gecici, hedef) == TasimaSonucu.TAMAM) return
            if (deneme < YENIDEN_DENEME) platformBekle(BEKLEME_MS)
        }
        throw CiktiDosyasiKilitliHatasi(hedef)
    }

    /** [hedefAdi] için yarıda kalmış ".<ad>.<rastgele>.yaziliyor" dosyası mı. */
    fun geciciKalintiMi(dosyaAdi: String, hedefAdi: String): Boolean =
        dosyaAdi.startsWith(".$hedefAdi.") && dosyaAdi.endsWith(".yaziliyor") &&
            dosyaAdi.removePrefix(".$hedefAdi.").removeSuffix(".yaziliyor").let { orta ->
                orta.isNotEmpty() && orta.all { it.isLetterOrDigit() || it == '-' || it == '_' }
            }

    /**
     * [hedef] klasöründe bu hedefin bir saatten eski geçici kalıntılarını
     * siler. Yalnız düzenli dosyalar (sembolik bağ değil) silinir; hatalar
     * yutulur.
     */
    fun eskiKalintilariTemizle(fs: FileSystem, hedef: Path, simdi: Long = Clock.System.now().toEpochMilliseconds()) {
        val klasor = hedef.parent ?: return
        val liste = runCatching { fs.list(klasor) }.getOrNull() ?: return
        for (yol in liste) {
            if (!geciciKalintiMi(yol.name, hedef.name)) continue
            runCatching {
                val m = fs.metadataOrNull(yol) ?: return@runCatching
                if (!m.isRegularFile || m.symlinkTarget != null) return@runCatching
                val zaman = m.lastModifiedAtMillis ?: return@runCatching
                if (simdi - zaman >= ESKI_GECICI_MS) fs.delete(yol)
            }
        }
    }
}
