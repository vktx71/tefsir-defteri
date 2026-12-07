package com.vktx71.tefsirdefteri.masaustu

import okio.Path.Companion.toPath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Windows ve Linux doğrulama bulguları ile Carbon Küçük maddelerinin masaüstü tarafı. */
class SonRotusMasaustuTest {
    // Madde 14: Dosya > Son Defterler
    @Test fun sonDefterlerYenidenEskiyeVeVarOlanlar() {
        val son = mapOf("/a/Bir.tdp" to 10L, "/a/Iki.tdp" to 30L, "/a/Silinmis.tdp" to 40L, "/a/notlar.txt" to 50L, "C:\\D\\Uc.tdp" to 20L)
        val liste = SonDefterler.liste(son) { it != "/a/Silinmis.tdp" }
        assertEquals(listOf("/a/Iki.tdp", "C:\\D\\Uc.tdp", "/a/Bir.tdp"), liste)
        assertEquals(listOf("/a/Silinmis.tdp"), SonDefterler.liste(son, sinir = 1) { true })
        assertEquals("Uc", SonDefterler.gorunenAd("C:\\D\\Uc.tdp"))
        assertEquals("Bir", SonDefterler.gorunenAd("/a/Bir.tdp"))
    }

    @Test fun sonDefterdenGecisYiginiTemizler() {
        val y = listOf(MasaustuRota.Giris(), MasaustuRota.Defter("/a.tdp".toPath()), MasaustuRota.Ayarlar)
        assertEquals(listOf(MasaustuRota.Giris(), MasaustuRota.Defter("/b.tdp".toPath())), Gezinme.defterDegistir(y, "/b.tdp".toPath()))
        val ayni = listOf(MasaustuRota.Giris(), MasaustuRota.Defter("/b.tdp".toPath()))
        assertEquals(ayni, Gezinme.defterDegistir(ayni, "/b.tdp".toPath()))
    }

    // Madde 19: yeni komutlar kısayolsuzdur, menüde etiket gösterilmez
    @Test fun aracMenusuKomutlariKisayolsuz() {
        for (k in listOf(Komut.EPUB_OLUSTUR, Komut.PDF_OLUSTUR, Komut.HTML_OLUSTUR, Komut.YONLENDIRME_TARAMASI)) assertNull(Kisayollar.etiket(k))
    }

    // Görünüm menüsü bölündü: altı üst menü arasında Sol/Sağ ok dolaşır
    @Test fun altiMenuArasindaDolasim() {
        val y = KomutYonlendirici()
        y.menuHarfleri = listOf('D', 'D', 'G', 'G', 'R', 'Y')
        y.acikMenu = 5
        y.yanMenu(1)
        assertEquals(0, y.acikMenu)
        // Aynı harfi taşıyan Görünüm ve Git sırayla açılır
        y.acikMenu = null
        y.menuHarfi('g')
        assertEquals(2, y.acikMenu)
        y.menuHarfi('g')
        assertEquals(3, y.acikMenu)
    }

    // Windows F11: başlık ve boyutlandırma kenarı kaldırılır, öteki biçemler kalır
    @Test fun tamEkranBicemiBaslikVeKenariKaldirir() {
        val WS_CAPTION = 0x00C00000
        val WS_THICKFRAME = 0x00040000
        val WS_VISIBLE = 0x10000000
        val bicem = WindowsTamEkran.tamEkranBicemi(WS_CAPTION or WS_THICKFRAME or WS_VISIBLE)
        assertEquals(WS_VISIBLE, bicem)
        assertTrue(bicem and WS_CAPTION == 0)
    }

    // Madde 27: kapanış kaydı hatası soru olarak bekler; Esc soruyu kapatır
    @Test fun kapanisHatasiSorulurVeEscKapatir() {
        val y = KomutYonlendirici()
        y.kapanisHatalari = listOf("Defter: disk dolu")
        assertTrue(y.pencereAcik)
        assertTrue(y.calistir(Komut.GERI))
        assertTrue(y.kapanisHatalari.isEmpty())
    }

    // Neon orta 2: tam ekranda açık arama Esc ile önce kapanır, tam ekran sürer
    @Test fun tamEkrandaEscOnceYerelOgeyiKapatir() {
        val y = KomutYonlendirici()
        y.okumaModu = true
        var cikildi = false
        y.kok = { k -> if (k == Komut.GERI && y.okumaModu) { y.okumaModu = false; cikildi = true; true } else false }
        var aramaAcik = true
        val kaldir = y.escIsleyicisiEkle { if (aramaAcik) { aramaAcik = false; true } else false }
        assertTrue(y.calistir(Komut.GERI))
        assertTrue(!aramaAcik && !cikildi && y.okumaModu)
        // Arama kapalıyken ikinci Esc tam ekrandan çıkar
        assertTrue(y.calistir(Komut.GERI))
        assertTrue(cikildi && !y.okumaModu)
        kaldir()
        cikildi = false
        y.okumaModu = true
        assertTrue(y.calistir(Komut.GERI))
        assertTrue(cikildi)
    }

    // Carbon Kü-1: defter kapalıyken F11 tam ekranında menü etiketi "Tam ekrandan çık"
    @Test fun defterKapalikenTamEkranEtiketi() {
        val y = KomutYonlendirici()
        assertTrue(!y.tamEkrandaMi)
        y.tamEkran = true
        assertTrue(y.tamEkrandaMi && !y.okumaModu)
    }

    // Opus Ç1 / Carbon K-1: Flatpak metainfo sürümü uygulamanın sürümüyle aynı, kategoriler .desktop ile aynı
    @Test fun flatpakMetainfoSurumuVeKategorileriUyumlu() {
        var kok = java.io.File(System.getProperty("user.dir")).absoluteFile
        while (!java.io.File(kok, "gradle.properties").isFile || !java.io.File(kok, "packaging/flatpak").isDirectory) kok = kok.parentFile
        val surum = java.io.File(kok, "gradle.properties").readLines().first { it.startsWith("tefsirdefteri.surum=") }.substringAfter('=').trim()
        val meta = java.io.File(kok, "packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.metainfo.xml").readText()
        val ilkSurum = Regex("<release version=\"([^\"]+)\"").find(meta)?.groupValues?.get(1)
        assertEquals(surum, ilkSurum)
        val masaustu = java.io.File(kok, "packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.desktop").readLines()
            .first { it.startsWith("Categories=") }.substringAfter('=').split(';').filter { it.isNotBlank() }.toSet()
        val metaKategoriler = Regex("<category>([^<]+)</category>").findAll(meta).map { it.groupValues[1] }.toSet()
        assertEquals(masaustu, metaKategoriler)
        // JAVA_TOOL_OPTIONS her açılışta stderr'e yazar; manifestte kullanılmaz
        val manifest = java.io.File(kok, "packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.yml").readText()
        assertTrue("JAVA_TOOL_OPTIONS" !in manifest.lines().filterNot { it.trimStart().startsWith("#") }.joinToString("\n"))
    }
}
