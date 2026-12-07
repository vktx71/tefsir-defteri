package com.vktx71.tefsirdefteri.masaustu

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.test.ComposeUiTest
import com.vktx71.tefsirdefteri.cekirdek.ArayuzDurumu
import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.DefterDeposu
import com.vktx71.tefsirdefteri.cekirdek.DefterDosyasi
import com.vktx71.tefsirdefteri.cekirdek.OkumaSekmesi
import com.vktx71.tefsirdefteri.cekirdek.OnbellekAnahtari
import com.vktx71.tefsirdefteri.cekirdek.Panel
import com.vktx71.tefsirdefteri.okuma.DefterAgaci
import com.vktx71.tefsirdefteri.ui.tema.TemaSecimi
import com.vktx71.tefsirdefteri.uygulama.HazirlikDurumu
import com.vktx71.tefsirdefteri.uygulama.MasaustuKlasorleri
import com.vktx71.tefsirdefteri.uygulama.MasaustuPlatformHizmetleri
import com.vktx71.tefsirdefteri.uygulama.UygulamaDili
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import okio.FileSystem
import okio.Path.Companion.toOkioPath

/**
 * Masaüstü defter ekranı uçtan uca: iki panel ve sekmelerle açılır,
 * ağaçtan seçilen bölüm yalnız etkin panelde sekme olur, kısayol
 * komutları panel ve sekmeleri değiştirir, düzen deftere kaydedilir.
 */
@OptIn(ExperimentalTestApi::class)
class CokluPanelArayuzTest {
    private val kok = Files.createTempDirectory("masaustu-arayuz").toFile()

    @AfterTest fun temizle() {
        kok.deleteRecursively()
    }

    private fun SemanticsNodeInteractionsProvider.metinVar(metin: String, altMetin: Boolean = true) =
        onAllNodesWithText(metin, substring = altMetin).fetchSemanticsNodes().isNotEmpty()

    /** Deneme defteri: iki tefsir, üç ayet, iki panel; içerikler önbellekte. */
    private class Kurulum(val kap: UygulamaKapsayici, val dosya: DefterDosyasi, val a: String, val b: String, val acik: Set<String>)

    private fun ComposeUiTest.kur(): Kurulum {
        val fs = FileSystem.SYSTEM
        val k = kok.toOkioPath()
        val platform = MasaustuPlatformHizmetleri("test", MasaustuKlasorleri(k / "ayar", k / "onbellek", k / "veri"))
        // Ayar dosyası yoksa ilk açılış dili sistemden gelir (Madde 9); test Türkçe arayüzle koşar
        com.vktx71.tefsirdefteri.uygulama.AyarDeposu(fs, platform.ayarKlasoru / "ayarlar.json")
            .yaz(com.vktx71.tefsirdefteri.uygulama.UygulamaAyarlari(dil = UygulamaDili.TURKCE, tema = TemaSecimi.ACIK))
        val kap = UygulamaKapsayici(fs, platform)
        kap.ayarlariDegistir(kap.ayarlar.copy(dil = UygulamaDili.TURKCE, tema = TemaSecimi.ACIK))
        kap.hazirla()
        waitUntil(timeoutMillis = 60_000) { kap.hazirlik == HazirlikDurumu.Hazir }

        val (a, b) = kap.kaynaklar.katalog.tefsirler.keys.sorted().take(2)
        val ayetler = (1..3).map { AyetRef(1, it) }
        for (t in listOf(a, b)) for (ay in ayetler) {
            val tanim = kap.kaynaklar.katalog.tefsir(t)!!
            kap.kaynaklar.onbellek.kaydet(
                OnbellekAnahtari(tanim.kaynak, tanim.kaynakTefsirKimligi, ay),
                "<p>ICERIK-${ay.ayet}-$t</p>",
            )
        }
        val depo = DefterDeposu(fs, kap.defterKoku())
        val ilk = depo.olustur("Arayüz Defteri", ayetler = ayetler, tefsirler = listOf(a, b))
        // Bütün düğümler açık olsun ki yapraklar görünsün
        var acik = emptySet<String>()
        while (true) {
            val yeni = acik + DefterAgaci.satirlar(ilk.defter, ilk.defter.gruplama, acik, "") { it }
                .filter { it.acilabilir }.map { it.kimlik }
            if (yeni == acik) break
            acik = yeni
        }
        fun s(ay: Int, t: String, etkin: Boolean = false) = OkumaSekmesi(AyetRef(1, ay), t, etkin)
        val dosya = depo.kaydet(
            ilk,
            ilk.defter.copy(
                arayuzDurumu = ArayuzDurumu(
                    listOf(
                        Panel("panel-1", sekmeler = listOf(s(1, a, true), s(2, a))),
                        Panel("panel-2", sekmeler = listOf(s(3, b, true))),
                    ),
                    acik.toList(),
                ),
            ),
        )

        return Kurulum(kap, dosya, a, b, acik)
    }

    @Test fun cokPanelCokSekme() = runDesktopComposeUiTest(1500, 950) {
        val kurulum = kur()
        val kap = kurulum.kap
        val dosya = kurulum.dosya
        val a = kurulum.a
        val b = kurulum.b
        val acik = kurulum.acik
        val fs = FileSystem.SYSTEM
        fun s(ay: Int, t: String, etkin: Boolean = false) = OkumaSekmesi(AyetRef(1, ay), t, etkin)
        val y = KomutYonlendirici()
        setContent { MasaustuKoku(kap, y, dosya.yol) }
        try {
        val tefsirAdi = { id: String -> kap.kaynaklar.katalog.tefsir(id)!!.ad }
        waitUntil(timeoutMillis = 30_000) { metinVar("Panel 1 etkin") }
        waitUntil(timeoutMillis = 30_000) { metinVar("ICERIK-1-$a") && metinVar("ICERIK-3-$b") }

        // F6: ağaç değil, bir sonraki panel
        runOnIdle { y.calistir(Komut.SONRAKI_BOLGE) }
        waitUntil(timeoutMillis = 10_000) { metinVar("Panel 2 etkin: Fâtiha 3 · ${tefsirAdi(b)}") }

        // Ağaçtan 1:2/b yaprağı: etkin panelin (2) etkin sekmesinde açılır
        val satirlar = DefterAgaci.satirlar(dosya.defter, dosya.defter.gruplama, acik, "") { tefsirAdi(it) }
        val hedef = satirlar.indexOfFirst { it.sekme?.ayet == AyetRef(1, 2) && it.sekme?.tefsir == b }
        val baslik = satirlar[hedef].baslik
        val sira = satirlar.take(hedef).count { it.baslik == baslik }
        onAllNodesWithText(baslik)[sira].performClick()
        waitUntil(timeoutMillis = 10_000) { metinVar("ICERIK-2-$b") }
        // Ağaçtan seçim panel 1'e dokunmaz; F6 ağaçtan sonra ilk panele, sonra ikinciye geçer
        runOnIdle { y.calistir(Komut.SONRAKI_BOLGE); y.calistir(Komut.SONRAKI_BOLGE) }
        waitUntil(timeoutMillis = 10_000) { metinVar("Panel 2 etkin: Fâtiha 2 · ${tefsirAdi(b)}") }

        // Normal tıklama yeni sekme açmaz, etkin sekmenin içeriğini değiştirir (Madde 41)
        assertFalse(metinVar("ICERIK-3-$b"))
        assertTrue(metinVar("1/1"))

        // Panele özel yazı boyutu; panel gerçek boyutu (Ayarlar'daki boyut × panel çarpanı) gösterir
        val ayarYuzdesi = com.vktx71.tefsirdefteri.okuma.PanelDuzeni.gorunenYuzde(kap.ayarlar.okumaOlcegi, 1f)
        assertTrue(metinVar("$ayarYuzdesi%"))
        runOnIdle { y.calistir(Komut.YAZI_BUYUT) }
        waitUntil(timeoutMillis = 10_000) { metinVar("${com.vktx71.tefsirdefteri.okuma.PanelDuzeni.gorunenYuzde(kap.ayarlar.okumaOlcegi, 1.1f)}%") }

        // Ctrl+T: üçüncü, boş panel
        runOnIdle { y.calistir(Komut.PANEL_EKLE) }
        waitUntil(timeoutMillis = 10_000) { metinVar("Panel 3 etkin: boş") }

        ekranGoruntusu("coklu-panel")

        // Düzen gecikmeli kaydedilir; Python ile aynı ui_state biçimi
        waitUntil(timeoutMillis = 10_000) {
            val ad = DefterDeposu(fs, kap.defterKoku()).ac(dosya.yol).defter.arayuzDurumu
            ad.paneller.size == 3
        }
        val ad = DefterDeposu(fs, kap.defterKoku()).ac(dosya.yol).defter.arayuzDurumu
        assertEquals(listOf(s(1, a, true), s(2, a)), ad.paneller[0].sekmeler)
        assertEquals(listOf(s(2, b, true)), ad.paneller[1].sekmeler)
        assertEquals(emptyList(), ad.paneller[2].sekmeler)

        // Dışa aktarma görünümü ve Esc ile okumaya dönüş
        runOnIdle { y.calistir(Komut.DISA_AKTAR) }
        waitUntil(timeoutMillis = 10_000) { !metinVar("Panel 3 etkin") || metinVar("EPUB") }
        runOnIdle { y.calistir(Komut.GERI) }
        waitUntil(timeoutMillis = 10_000) { metinVar("ICERIK-1-$a") }
        } catch (e: Throwable) {
            ekranGoruntusu("hata")
            throw e
        }
    }

    @Test fun ayarlaraGidipDonmekDefterDurumunuKorurVeGizliGorunumdeSekmeKapanmaz() = runDesktopComposeUiTest(1500, 950) {
        val kurulum = kur()
        val y = KomutYonlendirici()
        setContent { MasaustuKoku(kurulum.kap, y, kurulum.dosya.yol) }
        try {
            waitUntil(timeoutMillis = 30_000) { metinVar("Panel 1 etkin") }
            waitUntil(timeoutMillis = 30_000) { metinVar("ICERIK-1-${kurulum.a}") }

            // Dışa Aktar görünümündeyken Ctrl+W görünmeyen sekmeyi kapatmaz, okumaya döner
            runOnIdle { y.calistir(Komut.DISA_AKTAR) }
            waitUntil(timeoutMillis = 10_000) { !metinVar("ICERIK-1-${kurulum.a}") }
            runOnIdle { y.calistir(Komut.SEKMEYI_KAPAT) }
            waitUntil(timeoutMillis = 10_000) { metinVar("ICERIK-1-${kurulum.a}") }
            assertTrue(metinVar("1/2"), "panel 1'in iki sekmesi yerinde")

            // Dışa Aktar açıkken Ayarlar'a gidip Esc ile dönmek görünümü sıfırlamaz
            runOnIdle { y.calistir(Komut.DISA_AKTAR) }
            waitUntil(timeoutMillis = 10_000) { !metinVar("ICERIK-1-${kurulum.a}") }
            runOnIdle { y.calistir(Komut.AYARLAR) }
            waitUntil(timeoutMillis = 10_000) { metinVar("Yüksek kontrast") }
            // Android'e özgü depolama seçimi masaüstünde yok; başlık bir kez yazar
            assertFalse(metinVar("Hafıza kartı"))
            assertFalse(metinVar("Telefon hafızası"))
            assertEquals(1, onAllNodesWithText("Ayarlar", substring = false).fetchSemanticsNodes().size)
            runOnIdle { y.calistir(Komut.GERI) }
            waitUntil(timeoutMillis = 10_000) { !metinVar("Yüksek kontrast") }
            assertFalse(metinVar("ICERIK-1-${kurulum.a}"), "Dışa Aktar görünümünde kalınmalı")
            runOnIdle { y.calistir(Komut.GERI) }
            waitUntil(timeoutMillis = 10_000) { metinVar("ICERIK-1-${kurulum.a}") }
        } catch (e: Throwable) {
            ekranGoruntusu("ayarlar-donus-hata")
            throw e
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.ekranGoruntusu(ad: String) {
        val klasor = File("build/ekran-goruntuleri").apply { mkdirs() }
        ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File(klasor, "$ad.png"))
    }
}
