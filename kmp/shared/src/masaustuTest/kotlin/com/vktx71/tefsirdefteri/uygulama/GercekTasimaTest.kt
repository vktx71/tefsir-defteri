package com.vktx71.tefsirdefteri.uygulama

import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Opus Ö2 gerçek dosya sisteminde: hedefin üst klasörü yazılamasa da
 * (Flatpak'te doğrudan "Belgeler", USB belleğin bağlama noktası) taşıma
 * olur; hazırlık hedefin içinde açılıp kaldırılır.
 */
class GercekTasimaTest {
    @Test fun ustKlasorYazilamasaDaTasimaOlur() = runTest {
        val kok = Files.createTempDirectory("td-tasima").toFile()
        val kilitli = File(kok, "kilitli")
        try {
            val kaynak = File(kok, "kaynak/Kursi").apply { mkdirs() }
            File(kaynak, "Kursi.tdp").writeText("{\"ad\":\"Kürsî\"}")
            val hedef = File(kilitli, "hedef").apply { mkdirs() }
            // Windows'ta POSIX izni yok; orada yalnız olağan taşıma sınanır
            val posix = kilitli.setWritable(false, false)
            val t = DefterTasiyici(FileSystem.SYSTEM, File(kok, "ayar/gunluk.json").toOkioPath())
            var kayit: DepolamaYeri? = null
            val sonuc = t.tasi(File(kok, "kaynak").toOkioPath(), hedef.toOkioPath(), DepolamaYeri.HAFIZA_KARTI, { kayit = it; true })
            assertEquals(TasimaSonucu.Tamamlandi, sonuc)
            assertEquals(DepolamaYeri.HAFIZA_KARTI, kayit)
            assertEquals("{\"ad\":\"Kürsî\"}", File(hedef, "Kursi/Kursi.tdp").readText())
            assertFalse(File(kok, "kaynak/Kursi/Kursi.tdp").exists())
            assertTrue(hedef.list()!!.none { it.startsWith(DefterTasiyici.HAZIRLIK_KLASORU) })
            if (posix) assertFalse(File(kilitli, DefterTasiyici.HAZIRLIK_KLASORU).exists())
        } finally {
            kilitli.setWritable(true, false)
            kok.deleteRecursively()
        }
    }
}
