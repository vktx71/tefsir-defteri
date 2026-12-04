package com.vktx71.tefsirdefteri.disaaktarma

import java.io.File
import java.io.IOException
import okio.Path.Companion.toPath

/**
 * PDF dosyasının yayımlanması. Android'e bağımlı değildir; JVM'de
 * sınanır. Geçici dosya hedefle aynı klasörde ve bu denemeye özgüdür;
 * yayımlama tek bir atomik yeniden adlandırmadır. Hedefin üzerine
 * doğrudan kopyalanmaz: yarıda kalan kopya önceki sağlam PDF'i bozardı.
 */
internal object PdfYayimlama {
    /** Hedefle aynı klasörde, bu denemeye özgü gizli geçici dosya. */
    fun geciciDosya(hedef: File): File {
        val klasor = hedef.absoluteFile.parentFile ?: throw IOException("PDF hedef klasörü yok: $hedef")
        if (!klasor.isDirectory && !klasor.mkdirs() && !klasor.isDirectory) {
            throw IOException("PDF klasörü oluşturulamadı: $klasor")
        }
        CiktiYayimlama.eskiKalintilariTemizle(okio.FileSystem.SYSTEM, hedef.absolutePath.toPath())
        return File.createTempFile(".${hedef.name}.", ".yaziliyor", klasor)
    }

    /**
     * [gecici] dosyasını [hedef] yerine atomik olarak koyar. Dosya sistemi
     * atomik değiştirmeyi desteklemiyorsa hedefe dokunmadan hata verir.
     */
    fun yayimla(gecici: File, hedef: File) {
        if (!gecici.isFile || gecici.length() == 0L) throw IOException("PDF boş yazıldı")
        // Kilitte yeniden dener; atomik taşıma yoksa aynı klasörde düz değiştirmeye düşer
        CiktiYayimlama.yayimla(gecici.absolutePath.toPath(), hedef.absolutePath.toPath())
    }
}
