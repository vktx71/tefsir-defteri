package com.vktx71.tefsirdefteri.disaaktarma

import okio.Buffer
import okio.BufferedSink
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

/** Ham DEFLATE (zlib başlığı olmadan) sıkıştırma; platform java.util.zip.Deflater kullanır. */
internal expect fun hamSikistir(veri: ByteArray): ByteArray

/** CRC-32 (ZIP, IEEE 802.3). */
internal object Crc32 {
    private val tablo = IntArray(256) { n ->
        var c = n
        repeat(8) { c = if (c and 1 != 0) (c ushr 1) xor 0xEDB88320.toInt() else c ushr 1 }
        c
    }

    fun hesapla(veri: ByteArray): Long {
        var c = -1
        for (b in veri) c = tablo[(c xor b.toInt()) and 0xFF] xor (c ushr 8)
        return (c.inv().toLong()) and 0xFFFFFFFFL
    }
}

/**
 * Basit ZIP yazıcı (EPUB için). Girdiler eklendiği sırayla yazılır;
 * [saklanmis] true olan girdi sıkıştırılmaz (EPUB'da ilk girdi
 * "mimetype" böyle olmalıdır). Sıkıştırma kazandırmazsa girdi saklanır.
 */
class ZipYazici {
    private class Girdi(val ad: ByteArray, val yontem: Int, val crc: Long, val boyut: Int, val sikisik: Int, val konum: Long)

    private val govde = Buffer()
    private val girdiler = mutableListOf<Girdi>()

    fun ekle(ad: String, veri: ByteArray, saklanmis: Boolean = false) {
        val adBayt = ad.encodeToByteArray()
        val crc = Crc32.hesapla(veri)
        val sikisik = if (saklanmis) null else hamSikistir(veri).takeIf { it.size < veri.size }
        val yontem = if (sikisik == null) 0 else 8
        val yazilan = sikisik ?: veri
        val konum = govde.size
        govde.writeIntLe(0x04034b50)
        govde.writeShortLe(20) // gereken sürüm
        govde.writeShortLe(0x0800) // UTF-8 ad
        govde.writeShortLe(yontem)
        govde.writeShortLe(0) // saat
        govde.writeShortLe(0x21) // 1980-01-01
        govde.writeIntLe(crc.toInt())
        govde.writeIntLe(yazilan.size)
        govde.writeIntLe(veri.size)
        govde.writeShortLe(adBayt.size)
        govde.writeShortLe(0)
        govde.write(adBayt)
        govde.write(yazilan)
        girdiler += Girdi(adBayt, yontem, crc, veri.size, yazilan.size, konum)
    }

    fun ekle(ad: String, metin: String) = ekle(ad, metin.encodeToByteArray())

    /** Merkezi dizini ekleyip arşivi [hedef] akışına yazar. */
    fun bitir(hedef: BufferedSink) {
        val merkez = Buffer()
        for (g in girdiler) {
            merkez.writeIntLe(0x02014b50)
            merkez.writeShortLe(20) // oluşturan sürüm
            merkez.writeShortLe(20)
            merkez.writeShortLe(0x0800)
            merkez.writeShortLe(g.yontem)
            merkez.writeShortLe(0)
            merkez.writeShortLe(0x21)
            merkez.writeIntLe(g.crc.toInt())
            merkez.writeIntLe(g.sikisik)
            merkez.writeIntLe(g.boyut)
            merkez.writeShortLe(g.ad.size)
            merkez.writeShortLe(0) // ek alan
            merkez.writeShortLe(0) // yorum
            merkez.writeShortLe(0) // disk
            merkez.writeShortLe(0) // iç öznitelik
            merkez.writeIntLe(0) // dış öznitelik
            merkez.writeIntLe(g.konum.toInt())
            merkez.write(g.ad)
        }
        val merkezKonumu = govde.size
        val merkezBoyutu = merkez.size
        hedef.writeAll(govde)
        hedef.writeAll(merkez)
        hedef.writeIntLe(0x06054b50)
        hedef.writeShortLe(0)
        hedef.writeShortLe(0)
        hedef.writeShortLe(girdiler.size)
        hedef.writeShortLe(girdiler.size)
        hedef.writeIntLe(merkezBoyutu.toInt())
        hedef.writeIntLe(merkezKonumu.toInt())
        hedef.writeShortLe(0)
        hedef.flush()
    }

    fun baytlar(): ByteArray {
        val b = Buffer()
        bitir(b)
        return b.readByteArray()
    }
}

/**
 * Atomik yazma: önce aynı klasörde geçici dosyaya yazılır, sonra
 * hedefin üstüne taşınır. Yarıda kalan yazma önceki kitabı bozmaz.
 */
fun FileSystem.atomikYaz(hedef: Path, yaz: (BufferedSink) -> Unit) {
    val klasor = hedef.parent
    if (klasor != null) createDirectories(klasor)
    val geciciAd = ".${hedef.name}.yaziliyor"
    val gecici = klasor?.div(geciciAd) ?: geciciAd.toPath()
    try {
        write(gecici) { yaz(this) }
        atomicMove(gecici, hedef)
    } finally {
        if (exists(gecici)) delete(gecici)
    }
}

fun FileSystem.atomikYaz(hedef: Path, veri: ByteArray) = atomikYaz(hedef) { it.write(veri) }
