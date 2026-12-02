package com.vktx71.tefsirdefteri.uygulama

import okio.FileSystem
import okio.HashingSink
import okio.IOException
import okio.Path
import okio.blackholeSink
import okio.buffer
import okio.use

/** Taşımanın anlık durumu; bayt üzerinden ilerler. */
data class TasimaIlerlemesi(val asama: Asama, val islenenBayt: Long, val toplamBayt: Long) {
    enum class Asama { KOPYALANIYOR, DOGRULANIYOR, ESKISI_SILINIYOR, TAMAMLANDI }

    val oran: Float get() = if (toplamBayt <= 0) 1f else (islenenBayt.toFloat() / toplamBayt).coerceIn(0f, 1f)
}

class TasimaHatasi(mesaj: String, neden: Throwable? = null) : Exception(mesaj, neden)

/**
 * Defter klasörünü bir depolama kökünden ötekine güvenli taşır:
 * önce her dosya hedefe kopyalanır, sonra hedefteki her dosyanın boyutu
 * ve SHA-256 özeti kaynağınkiyle karşılaştırılır; ancak hepsi tutarsa
 * kaynak silinir. Herhangi bir adımda hata olursa hedefte bu taşımanın
 * oluşturduğu dosyalar temizlenir, kaynak hiç değişmez.
 *
 * Hedefte aynı adlı dosya varsa üzerine yazılmaz; taşıma durur. Böylece
 * iki kökte birden defter tutan kullanıcının verisi ezilmez.
 */
class DefterTasiyici(private val fs: FileSystem) {

    suspend fun tasi(kaynak: Path, hedef: Path, ilerleme: (TasimaIlerlemesi) -> Unit = {}) {
        if (!fs.exists(kaynak)) {
            fs.createDirectories(hedef)
            ilerleme(TasimaIlerlemesi(TasimaIlerlemesi.Asama.TAMAMLANDI, 0, 0))
            return
        }
        val dosyalar = fs.listRecursively(kaynak).filter { fs.metadataOrNull(it)?.isRegularFile == true }.toList()
        val goreli = dosyalar.map { it.relativeTo(kaynak) }
        for (g in goreli) {
            if (fs.exists(hedef / g)) throw TasimaHatasi("Hedefte aynı adlı dosya var: ${hedef / g}")
        }
        val toplam = dosyalar.sumOf { fs.metadataOrNull(it)?.size ?: 0L }
        val olusturulan = mutableListOf<Path>()
        try {
            fs.createDirectories(hedef)
            var islenen = 0L
            for ((d, g) in dosyalar.zip(goreli)) {
                val h = hedef / g
                h.parent?.let { fs.createDirectories(it) }
                olusturulan += h
                fs.copy(d, h)
                islenen += fs.metadataOrNull(d)?.size ?: 0L
                ilerleme(TasimaIlerlemesi(TasimaIlerlemesi.Asama.KOPYALANIYOR, islenen, toplam))
            }
            islenen = 0L
            for ((d, g) in dosyalar.zip(goreli)) {
                val h = hedef / g
                val kb = fs.metadataOrNull(d)?.size
                if (kb != fs.metadataOrNull(h)?.size || ozet(d) != ozet(h)) {
                    throw TasimaHatasi("Kopya doğrulanamadı: $g")
                }
                islenen += kb ?: 0L
                ilerleme(TasimaIlerlemesi(TasimaIlerlemesi.Asama.DOGRULANIYOR, islenen, toplam))
            }
        } catch (e: Exception) {
            olusturulan.forEach { runCatching { fs.delete(it, mustExist = false) } }
            bosKlasorleriSil(hedef)
            throw e as? TasimaHatasi ?: TasimaHatasi("Kopyalanamadı: ${e.message}", e)
        }
        ilerleme(TasimaIlerlemesi(TasimaIlerlemesi.Asama.ESKISI_SILINIYOR, toplam, toplam))
        // Kopya doğrulandı; eskisini silmede sorun çıkarsa veri hedefte güvende
        runCatching { fs.deleteRecursively(kaynak) }
        ilerleme(TasimaIlerlemesi(TasimaIlerlemesi.Asama.TAMAMLANDI, toplam, toplam))
    }

    private fun ozet(yol: Path): String {
        val karma = HashingSink.sha256(blackholeSink())
        val yazici = karma.buffer()
        fs.source(yol).buffer().use { it.readAll(yazici) }
        yazici.flush()
        val sonuc = karma.hash.hex()
        yazici.close()
        return sonuc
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
