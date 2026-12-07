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
            // Yollar işletim sisteminin mutlak yol biçiminde verilir ("/xdg" Windows'ta mutlak değildir)
            val xdg = File(ev, "xdg/Belgelerim").absoluteFile
            assertEquals(xdg, MasaustuKlasorleri.belgelerKlasoru(mapOf("XDG_DOCUMENTS_DIR" to xdg.path), ev.path, false))
            // Göreli XDG değeri yok sayılır
            assertEquals(File(ev, "Belgeler"), MasaustuKlasorleri.belgelerKlasoru(mapOf("XDG_DOCUMENTS_DIR" to "goreli/yol"), ev.path, false))
            File(ev, ".config").mkdirs()
            File(ev, ".config/user-dirs.dirs").writeText("XDG_DOCUMENTS_DIR=\"\$HOME/Evraklar\"\n")
            assertEquals(File(ev, "Evraklar"), MasaustuKlasorleri.belgelerKlasoru(emptyMap(), ev.path, false))
            // Windows'ta kayıt defterindeki (OneDrive'a yönlenmiş olabilen) Belgeler kullanılır
            val od = File(ev, "od/Belgeler").absoluteFile
            assertEquals(od, MasaustuKlasorleri.belgelerKlasoru(emptyMap(), ev.path, true) { od.path })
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

    /** Opus O2 / Neon orta 1: TEFSIR_DEFTERI_VERI yalnız defter kökünü değiştirir, yazılamıyorsa yok sayılır. */
    @Test fun veriDegiskeniYalnizDefterKokunuDegistirir() {
        val ev = Files.createTempDirectory("td-ev").toFile()
        try {
            val belge = File(ev, "Baska/Defterlerim")
            val ortam = mapOf("XDG_DOCUMENTS_DIR" to File(ev, "Belgeler").path, "XDG_CACHE_HOME" to File(ev, ".cache").path,
                "XDG_DATA_HOME" to File(ev, ".local/share").path, "XDG_CONFIG_HOME" to File(ev, ".config").path,
                "TEFSIR_DEFTERI_VERI" to belge.path)
            val k = MasaustuKlasorleri.bul(ortam, ev.path, windows = false, windowsBelgeler = { null }, yazilabilir = { true })
            assertEquals(belge.path, k.defter.toString())
            assertEquals(File(ev, ".local/share/tefsir-defteri-kmp").path, k.veri.toString())
            // Yazılamayan yol: değişken yok sayılır, varsayılan defter kökü kalır
            val izinsiz = MasaustuKlasorleri.bul(ortam, ev.path, windows = false, windowsBelgeler = { null }, yazilabilir = { it != belge })
            assertEquals(File(ev, "Belgeler/${MasaustuKlasorleri.BELGELER_DEFTER}").path, izinsiz.defter.toString())
            val hicbiri = MasaustuKlasorleri.bul(ortam, ev.path, windows = false, windowsBelgeler = { null }, yazilabilir = { false })
            assertEquals(hicbiri.veri, hicbiri.defter)
        } finally {
            ev.deleteRecursively()
        }
    }
}
