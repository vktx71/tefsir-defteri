package com.vktx71.tefsirdefteri.uygulama

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

/** Madde 7: varsayılan önbellek ve defter konumu Belgeler altındadır; yazılamazsa eski yere düşülür. */
class MasaustuKlasorTest {
    @Test fun belgelerKlasoruXdgVeUserDirsIleBulunur() {
        val ev = Files.createTempDirectory("td-ev").toFile()
        try {
            assertEquals(File("/xdg/Belgelerim"), MasaustuKlasorleri.belgelerKlasoru(mapOf("XDG_DOCUMENTS_DIR" to "/xdg/Belgelerim"), ev.path, false))
            File(ev, ".config").mkdirs()
            File(ev, ".config/user-dirs.dirs").writeText("XDG_DOCUMENTS_DIR=\"\$HOME/Evraklar\"\n")
            assertEquals(File(ev, "Evraklar"), MasaustuKlasorleri.belgelerKlasoru(emptyMap(), ev.path, false))
            // Windows'ta kayıt defterindeki (OneDrive'a yönlenmiş olabilen) Belgeler kullanılır
            assertEquals(File("/od/Belgeler"), MasaustuKlasorleri.belgelerKlasoru(emptyMap(), ev.path, true) { "/od/Belgeler" })
            assertEquals(File(ev, "Documents"), MasaustuKlasorleri.belgelerKlasoru(emptyMap(), ev.path, true) { null })
        } finally {
            ev.deleteRecursively()
        }
    }

    @Test fun varsayilanKonumlarBelgelerAltindaYazilamazsaEskiYer() {
        val ev = Files.createTempDirectory("td-ev").toFile()
        try {
            val ortam = mapOf("XDG_DOCUMENTS_DIR" to File(ev, "Belgeler").path, "XDG_CACHE_HOME" to File(ev, ".cache").path,
                "XDG_DATA_HOME" to File(ev, ".local/share").path, "XDG_CONFIG_HOME" to File(ev, ".config").path)
            val k = MasaustuKlasorleri.bul(ortam, ev.path, windows = false, windowsBelgeler = { null }, yazilabilir = { true })
            assertEquals(File(ev, "Belgeler/${MasaustuKlasorleri.BELGELER_ONBELLEK}").path, k.onbellek.toString())
            assertEquals(File(ev, "Belgeler/${MasaustuKlasorleri.BELGELER_DEFTER}").path, k.defter.toString())
            val yedek = MasaustuKlasorleri.bul(ortam, ev.path, windows = false, windowsBelgeler = { null }, yazilabilir = { false })
            assertEquals(File(ev, ".cache/tefsir-defteri-kmp").path, yedek.onbellek.toString())
            assertEquals(yedek.veri, yedek.defter)
            // Eski yerde indirilmiş önbellek varsa o korunur
            File(ev, ".cache/tefsir-defteri-kmp/sources/x").mkdirs()
            val eski = MasaustuKlasorleri.bul(ortam, ev.path, windows = false, windowsBelgeler = { null }, yazilabilir = { true })
            assertEquals(File(ev, ".cache/tefsir-defteri-kmp").path, eski.onbellek.toString())
        } finally {
            ev.deleteRecursively()
        }
    }
}
