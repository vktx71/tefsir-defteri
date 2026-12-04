package com.vktx71.tefsirdefteri.kapak

import com.vktx71.tefsirdefteri.disaaktarma.DisaAktarmaKaynaklari
import okio.FileSystem
import okio.Path

/**
 * Otomatik kapağın defter klasörüyle ilişkisi (Python cover_generator):
 * - Defter klasöründe `font.ttf` varsa kapak yazısı onunla çizilir.
 * - Çizilen kapak `auto_cover.png` adıyla defter klasörüne yazılır;
 *   Python sürümü ve karşılama kartları bu dosyayı okur.
 */
object OtomatikKapak {
    const val DOSYA = "auto_cover.png"
    const val YAZI_TIPI = "font.ttf"

    /** Proje yazı tipinin en büyük boyutu; daha büyüğü okunmaz. */
    const val EN_BUYUK_YAZI_TIPI = 32L * 1024 * 1024

    /**
     * Defter klasöründeki `font.ttf`: düzenli dosya (sembolik bağ değil),
     * boyut sınırı içinde ve TrueType/OpenType imzalı olmalı; değilse null.
     */
    fun projeYaziTipi(fs: FileSystem, klasor: Path?): ByteArray? {
        klasor ?: return null
        val yol = klasor / YAZI_TIPI
        val m = runCatching { fs.metadataOrNull(yol) }.getOrNull() ?: return null
        if (!m.isRegularFile || m.symlinkTarget != null) return null
        val boyut = m.size ?: return null
        if (boyut < 12 || boyut > EN_BUYUK_YAZI_TIPI) return null
        val bayt = runCatching { fs.read(yol) { readByteArray() } }.getOrNull() ?: return null
        return bayt.takeIf { yaziTipiMi(it) }
    }

    /** TrueType (00 01 00 00, "true"), OpenType ("OTTO") ya da koleksiyon ("ttcf") imzası. */
    fun yaziTipiMi(b: ByteArray): Boolean {
        if (b.size < 4) return false
        val imza = b.copyOfRange(0, 4)
        return imza.contentEquals(byteArrayOf(0, 1, 0, 0)) ||
            imza.decodeToString() in setOf("true", "OTTO", "ttcf")
    }

    /** Otomatik kapağın PNG'si; proje yazı tipi varsa onunla. */
    suspend fun png(uretici: KapakUretici, fs: FileSystem, ad: String, aciklama: String, klasor: Path?): ByteArray =
        uretici.otomatikPng(
            ad, aciklama,
            DisaAktarmaKaynaklari.kapakSablonu(),
            projeYaziTipi(fs, klasor) ?: DisaAktarmaKaynaklari.kapakYaziTipi(),
        )

    /**
     * PNG'yi defter klasörüne `auto_cover.png` olarak yazar (geçici dosya
     * ve atomik taşıma). Yazılamazsa false; kapak yine kullanılabilir.
     */
    fun kaydet(fs: FileSystem, klasor: Path, png: ByteArray): Boolean = runCatching {
        val hedef = klasor / DOSYA
        // Sembolik bağın gösterdiği yere yazılmaz
        fs.metadataOrNull(hedef)?.let { if (it.symlinkTarget != null || it.isDirectory) return false }
        val gecici = klasor / ".$DOSYA.yaziliyor"
        fs.write(gecici) { write(png) }
        try {
            fs.atomicMove(gecici, hedef)
        } catch (_: Exception) {
            fs.delete(hedef, mustExist = false)
            fs.atomicMove(gecici, hedef)
        }
        true
    }.getOrDefault(false)
}
