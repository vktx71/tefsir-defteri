package com.vktx71.tefsirdefteri.disaaktarma

import okio.Buffer
import okio.BufferedSink
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import kotlin.random.Random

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

/** ZIP (ZIP64 olmadan) biçiminin sınırlarından biri aşıldı; kitap bölünmelidir. */
class ZipSiniriAsildi(ileti: String) : IllegalStateException(ileti)

/**
 * Basit ZIP yazıcı (EPUB için). Girdiler eklendiği sırayla doğrudan
 * [cikti] akışına yazılır; bellekte yalnız merkezi dizin kayıtları kalır.
 * [cikti] verilmezse arşiv bellekte kurulur ve [baytlar] ile alınır.
 * [saklanmis] true olan girdi sıkıştırılmaz (EPUB'da ilk girdi
 * "mimetype" böyle olmalıdır). Sıkıştırma kazandırmazsa girdi saklanır.
 *
 * ZIP64 kullanılmaz (EPUB okuyucularında desteği doğrulanmadı); bu yüzden
 * girdi sayısı 65.535'i, hiçbir konum ve boyut 4 GiB'ı aşamaz. Sınır
 * aşılırsa bozuk arşiv yazmak yerine [ZipSiniriAsildi] fırlatılır.
 */
class ZipYazici internal constructor(
    cikti: BufferedSink?,
    private val enFazlaGirdi: Int,
    private val enFazlaKonum: Long,
) {
    constructor(cikti: BufferedSink? = null) : this(cikti, EN_FAZLA_GIRDI, EN_FAZLA_KONUM)

    private class Girdi(val ad: ByteArray, val yontem: Int, val crc: Long, val boyut: Int, val sikisik: Int, val konum: Long)

    private val bellek: Buffer? = if (cikti == null) Buffer() else null
    private val govde: BufferedSink = cikti ?: bellek!!
    private val girdiler = mutableListOf<Girdi>()
    private var konum = 0L
    private var bitti = false

    /** Şimdiye kadar yazılan girdi sayısı. */
    val girdiSayisi: Int get() = girdiler.size

    fun ekle(ad: String, veri: ByteArray, saklanmis: Boolean = false) {
        check(!bitti) { "ZIP arşivi kapatıldı" }
        if (girdiler.size >= enFazlaGirdi) {
            throw ZipSiniriAsildi("Kitap ZIP girdi sınırını ($enFazlaGirdi) aşıyor; daha az ayet ya da tefsirle bölerek üretin")
        }
        val adBayt = ad.encodeToByteArray()
        val crc = Crc32.hesapla(veri)
        val sikisik = if (saklanmis) null else hamSikistir(veri).takeIf { it.size < veri.size }
        val yontem = if (sikisik == null) 0 else 8
        val yazilan = sikisik ?: veri
        val girdiBoyutu = YEREL_BASLIK + adBayt.size + yazilan.size.toLong()
        if (konum + girdiBoyutu > enFazlaKonum) {
            throw ZipSiniriAsildi("Kitap ZIP boyut sınırını (4 GiB) aşıyor; daha az ayet ya da tefsirle bölerek üretin")
        }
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
        konum += girdiBoyutu
    }

    fun ekle(ad: String, metin: String) = ekle(ad, metin.encodeToByteArray())

    /** Merkezi dizini ve arşiv sonunu yazar; akış boşaltılır ama kapatılmaz. */
    fun bitir() {
        check(!bitti) { "ZIP arşivi zaten kapatıldı" }
        bitti = true
        val merkezKonumu = konum
        var merkezBoyutu = 0L
        for (g in girdiler) {
            govde.writeIntLe(0x02014b50)
            govde.writeShortLe(20) // oluşturan sürüm
            govde.writeShortLe(20)
            govde.writeShortLe(0x0800)
            govde.writeShortLe(g.yontem)
            govde.writeShortLe(0)
            govde.writeShortLe(0x21)
            govde.writeIntLe(g.crc.toInt())
            govde.writeIntLe(g.sikisik)
            govde.writeIntLe(g.boyut)
            govde.writeShortLe(g.ad.size)
            govde.writeShortLe(0) // ek alan
            govde.writeShortLe(0) // yorum
            govde.writeShortLe(0) // disk
            govde.writeShortLe(0) // iç öznitelik
            govde.writeIntLe(0) // dış öznitelik
            govde.writeIntLe(g.konum.toInt())
            govde.write(g.ad)
            merkezBoyutu += MERKEZ_BASLIK + g.ad.size
        }
        if (merkezKonumu + merkezBoyutu > enFazlaKonum) {
            throw ZipSiniriAsildi("Kitap ZIP boyut sınırını (4 GiB) aşıyor; daha az ayet ya da tefsirle bölerek üretin")
        }
        govde.writeIntLe(0x06054b50)
        govde.writeShortLe(0)
        govde.writeShortLe(0)
        govde.writeShortLe(girdiler.size)
        govde.writeShortLe(girdiler.size)
        govde.writeIntLe(merkezBoyutu.toInt())
        govde.writeIntLe(merkezKonumu.toInt())
        govde.writeShortLe(0)
        govde.flush()
    }

    /** Bellekte kurulan arşivi kapatıp baytlarını döndürür. */
    fun baytlar(): ByteArray {
        val b = checkNotNull(bellek) { "Akışa yazan ZIP'in baytları bellekte tutulmaz" }
        if (!bitti) bitir()
        return b.readByteArray()
    }

    companion object {
        /** Merkezi dizin sonundaki 16 bitlik girdi sayısı alanının üst sınırı. */
        const val EN_FAZLA_GIRDI = 0xFFFF

        /** 32 bitlik konum ve boyut alanlarının üst sınırı. */
        const val EN_FAZLA_KONUM = 0xFFFFFFFFL

        private const val YEREL_BASLIK = 30L
        private const val MERKEZ_BASLIK = 46L
    }
}

/**
 * Atomik yazma: önce aynı klasörde bu denemeye özgü geçici dosyaya
 * yazılır, sonra hedefin üstüne taşınır. Yarıda kalan ya da iptal edilen
 * yazma önceki kitabı bozmaz; eşzamanlı iki deneme birbirinin geçici
 * dosyasına dokunmaz. [yayimlamadanOnce] taşımadan hemen önce çağrılır
 * (iptal denetimi); fırlatırsa hedef değişmez.
 */
fun FileSystem.atomikYaz(hedef: Path, yayimlamadanOnce: () -> Unit = {}, yaz: (BufferedSink) -> Unit) {
    val klasor = hedef.parent
    if (klasor != null) createDirectories(klasor)
    CiktiYayimlama.eskiKalintilariTemizle(this, hedef)
    val gecici = benzersizGeciciYol(hedef)
    try {
        write(gecici, mustCreate = true) { yaz(this) }
        yayimlamadanOnce()
        // Sistem dosya sisteminde kilit için yeniden deneme ve atomik olmayan yedek;
        // bellek içi (test) dosya sistemlerinde okio taşıması
        if (this === sistemDosyaSistemi) CiktiYayimlama.yayimla(gecici, hedef) else atomicMove(gecici, hedef)
    } finally {
        if (exists(gecici)) delete(gecici)
    }
}

fun FileSystem.atomikYaz(hedef: Path, veri: ByteArray, yayimlamadanOnce: () -> Unit = {}) =
    atomikYaz(hedef, yayimlamadanOnce) { it.write(veri) }

/** Hedefle aynı klasörde, bu denemeye özgü gizli geçici dosya yolu. */
fun benzersizGeciciYol(hedef: Path): Path {
    val ek = Random.nextLong().toULong().toString(16).padStart(16, '0')
    val ad = ".${hedef.name}.$ek.yaziliyor"
    return hedef.parent?.div(ad) ?: ad.toPath()
}
