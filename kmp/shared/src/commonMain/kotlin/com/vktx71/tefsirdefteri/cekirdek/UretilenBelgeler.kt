package com.vktx71.tefsirdefteri.cekirdek

import okio.FileSystem
import okio.Path
import kotlin.time.Instant

/** Çıktı klasöründe bulunan üretilmiş bir belge. */
data class UretilenBelge(
    val yol: Path,
    val bicim: DisaAktarmaBicimi,
    val boyut: Long,
    /** Son değiştirilme (epoch ms); bilinmiyorsa 0. */
    val zaman: Long,
)

/** Çıktı klasöründeki EPUB, PDF ve HTML dosyalarını bulur ve siler. */
object UretilenBelgeler {
    fun bicimi(yol: Path): DisaAktarmaBicimi? = when (yol.name.substringAfterLast('.', "").lowercase()) {
        "epub" -> DisaAktarmaBicimi.EPUB
        "pdf" -> DisaAktarmaBicimi.PDF
        "html", "htm" -> DisaAktarmaBicimi.HTML
        else -> null
    }

    /** Alt klasörler dahil tüm belgeler, en yeniden eskiye. */
    fun listele(fs: FileSystem, klasor: Path): List<UretilenBelge> {
        if (!fs.exists(klasor)) return emptyList()
        return runCatching {
            fs.listRecursively(klasor).mapNotNull { yol ->
                val bicim = bicimi(yol) ?: return@mapNotNull null
                val m = fs.metadataOrNull(yol) ?: return@mapNotNull null
                if (!m.isRegularFile) return@mapNotNull null
                UretilenBelge(yol, bicim, m.size ?: 0L, m.lastModifiedAtMillis ?: 0L)
            }.toList()
        }.getOrDefault(emptyList())
            .sortedWith(compareByDescending<UretilenBelge> { it.zaman }.thenBy { it.yol.name.lowercase() })
    }

    /** Aynı üretimde yazılmış sayılan belgeler arasındaki en uzun süre. */
    const val URETIM_PENCERESI_MS: Long = 10 * 60 * 1000L

    /**
     * Defter son üretimden beri değişmediyse son üretimin belgeleri
     * (biçim sırasıyla); defter sonradan değiştiyse, belge yoksa ya da
     * değişiklik zamanı bilinmiyorsa boş liste. [defterDegisme] defterin
     * son içerik değişikliği (epoch ms). Son üretim, en yeni belgeden en
     * çok [URETIM_PENCERESI_MS] önce yazılmış belgelerdir.
     */
    fun guncelBelgeler(belgeler: List<UretilenBelge>, defterDegisme: Long?): List<UretilenBelge> {
        if (defterDegisme == null || defterDegisme <= 0L) return emptyList()
        val enYeni = belgeler.maxOfOrNull { it.zaman } ?: return emptyList()
        if (enYeni < defterDegisme) return emptyList()
        return belgeler.filter { it.zaman >= defterDegisme && it.zaman >= enYeni - URETIM_PENCERESI_MS }
            .sortedWith(compareBy<UretilenBelge> { it.bicim.ordinal }.thenBy { it.yol.name.lowercase() })
    }

    /** Defterdeki ISO 8601 zamanı ("updated_at") epoch ms'ye çevirir; çözülemezse null. */
    fun zamanCoz(iso: String): Long? =
        iso.trim().takeIf { it.isNotEmpty() }?.let { runCatching { Instant.parse(it).toEpochMilliseconds() }.getOrNull() }

    /** Belgeyi siler; [kok] altında boşalan klasörü de kaldırır. */
    fun sil(fs: FileSystem, belge: Path, kok: Path): Boolean = runCatching {
        fs.delete(belge, mustExist = false)
        val ust = belge.parent
        if (ust != null && ust != kok && ust.toString().startsWith(kok.toString()) && fs.list(ust).isEmpty()) fs.delete(ust)
        true
    }.getOrDefault(false)

    /** "1,2 MB" gibi kısa boyut metni. */
    fun boyutMetni(bayt: Long): String = when {
        bayt < 1024 -> "$bayt B"
        bayt < 1024L * 1024 -> "${ondalik(bayt / 1024.0)} KB"
        else -> "${ondalik(bayt / (1024.0 * 1024))} MB"
    }

    private fun ondalik(x: Double): String {
        val on = kotlin.math.round(x * 10).toLong()
        return if (on % 10 == 0L) "${on / 10}" else "${on / 10},${on % 10}"
    }
}
