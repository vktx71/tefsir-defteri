package com.vktx71.tefsirdefteri.cekirdek

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Masaüstü uygulamasının gerçek dosyalarıyla uyum (yalnız JVM'de, depo kökü erişilebilirken). */
class MasaustuUyumTest {
    private fun depoKoku(): File {
        var d: File? = File(System.getProperty("user.dir")).absoluteFile
        while (d != null && !File(d, "config/sureler.json").isFile) d = d.parentFile
        return checkNotNull(d) { "config/sureler.json bulunamadı" }
    }

    /**
     * Örnek dosya LF ile saklanır (.gitattributes: *.tdp text eol=lf). Windows'ta git ayarı yine de
     * CRLF'ye çevirirse test satır sonuna takılmasın diye okuma sırasında LF'ye indirgenir;
     * masaüstü uygulaması da DefterJson da her platformda LF yazar.
     */
    private fun ornekMetin(): String =
        checkNotNull(javaClass.getResource("/masaustu-ornek.tdp")).readText(Charsets.UTF_8)
            .replace("\r\n", "\n")

    @Test fun sureTablosuMasaustuyleAyni() {
        val dizi = Json.parseToJsonElement(File(depoKoku(), "config/sureler.json").readText()).jsonArray
        assertEquals(Sureler.SURE_SAYISI, dizi.size)
        for (e in dizi) {
            val o = e.jsonObject
            val s = Sureler.bul(o["no"]!!.jsonPrimitive.int)!!
            assertEquals(o["name"]!!.jsonPrimitive.content, s.masaustuAdi)
            assertEquals(o["ayah_count"]!!.jsonPrimitive.int, s.ayetSayisi, s.ad)
            assertEquals(o["revelation"]!!.jsonPrimitive.content, s.nuzul.jsonDegeri, s.ad)
        }
    }

    @Test fun masaustununYazdigiDefterOkunur() {
        val okunan = DefterJson.coz(ornekMetin())
        assertFalse(okunan.saltOkunur)
        val d = okunan.defter
        assertEquals("Âyetü'l-Kürsî Çalışması", d.ad)
        assertEquals("Birinci satır\nİkinci satır", d.aciklama)
        assertEquals(Gruplama.AYETE_GORE, d.gruplama)
        assertEquals(listOf(AyetRef(1, 1), AyetRef(2, 255)) + (1..4).map { AyetRef(112, it) }, d.ayetler)
        assertEquals(listOf("001_taberi", "005_razi"), d.tefsirSirasi)
        assertTrue(d.yokSayildiMi("001_taberi", 112, 2))
        assertFalse(d.yokSayildiMi("001_taberi", 112, 1))
        assertTrue(d.yokSayildiMi("005_razi", 1, 7))
        assertEquals(listOf("2:255>3:2"), d.yokSayilanYonlendirmeler)
        assertEquals(mapOf("001" to "bkz"), d.yonlendirmeKelimeleri)
        assertEquals(PanelYonu.DIKEY, d.arayuzDurumu.paneller.single().yon)
        assertEquals(PdfAyarlari(kapak = false, icindekiler = true, yaziBoyutu = 14), d.disaAktarma.pdf)
    }

    @Test fun yazilanDosyaMasaustuCiktisiylaBaytBaytAyni() {
        val metin = ornekMetin()
        val yazilan = DefterJson.yaz(DefterJson.coz(metin).defter)
        assertFalse('\r' in yazilan, "DefterJson.yaz platformdan bağımsız LF yazmalı")
        assertEquals(metin, yazilan)
    }

    @Test fun gercekDosyaSistemindeDepo() {
        val gecici = kotlin.io.path.createTempDirectory("defter").toFile()
        try {
            val depo = DefterDeposu(FileSystem.SYSTEM, gecici.toOkioPath())
            val d = depo.olustur("Âyetü'l-Kürsî Çalışması", ayetler = listOf(AyetRef(2, 255)))
            assertEquals("Ayetul-Kursi Calismasi.tdp", d.yol.name)
            val ikinci = depo.kaydet(d, d.defter.tefsirEkle(listOf("001")))
            assertEquals(ikinci.defter, depo.ac(d.yol).defter)
            assertTrue(File(gecici, "Ayetul-Kursi Calismasi/Ayetul-Kursi Calismasi.tdp.bak").isFile)
        } finally {
            gecici.deleteRecursively()
        }
    }
}
