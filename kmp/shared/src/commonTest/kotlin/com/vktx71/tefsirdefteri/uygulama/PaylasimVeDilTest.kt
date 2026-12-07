package com.vktx71.tefsirdefteri.uygulama

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import okio.Path.Companion.toPath

class PaylasimVeDilTest {
    private val telefon = "/storage/emulated/0/Android/data/uyg/files".toPath()
    private val kart = "/storage/1234-ABCD/Android/data/uyg/files".toPath()
    private val izinli = PaylasimDenetimi.izinliKokler(listOf(telefon, kart))

    @Test fun yalnizCiktiKlasorundekiDosyaPaylasilir() {
        assertEquals(telefon / "Defterler", PaylasimDenetimi.izinliKok(telefon / "Defterler/Fatiha/exports/Fatiha.epub", izinli))
        assertEquals(kart / "Defterler", PaylasimDenetimi.izinliKok(kart / "Defterler/Hizli-Belgeler/a.pdf", izinli))
        // Uygulamanın başka dosyaları, cihaz kökü ve önek benzerleri geçmez
        assertNull(PaylasimDenetimi.izinliKok(telefon / "ayarlar/ayarlar.json", izinli))
        assertNull(PaylasimDenetimi.izinliKok("/data/data/uyg/shared_prefs/a.xml".toPath(), izinli))
        assertNull(PaylasimDenetimi.izinliKok(telefon / "Defterler-eski/a.pdf", izinli))
        assertNull(PaylasimDenetimi.izinliKok(telefon / "Defterler", izinli))
        assertFalse(PaylasimDenetimi.altindaMi("/a/Defterler/../../b".toPath(normalize = false), "/a/Defterler".toPath()))
        assertTrue(PaylasimDenetimi.altindaMi("/a/Defterler/x".toPath(), "/a/Defterler".toPath()))
        // Carbon Ö-3: yerel kaynak silme denetimi; aynı önekli kullanıcı klasörü uygulama kopyası sayılmaz
        assertFalse(PaylasimDenetimi.altindaMi("/v/yerel-kaynaklar-arsivim".toPath(), "/v/yerel-kaynaklar".toPath()))
        assertTrue(PaylasimDenetimi.altindaMi("/v/yerel-kaynaklar/101".toPath(), "/v/yerel-kaynaklar".toPath()))
    }

    @Test fun androidDiliTekKaynak() {
        // Uygulamaya özel seçim varsa o
        assertEquals(UygulamaDili.ARAPCA, DilEslesmesi.androidDili(listOf("ar-SA"), listOf("en-US")))
        // Sistem varsayılanı: sistem dillerinden ilk desteklenen
        assertEquals(UygulamaDili.INGILIZCE, DilEslesmesi.androidDili(emptyList(), listOf("de-DE", "en-GB", "tr-TR")))
        // Desteklenmeyen dilde varsayılan kaynaklar Türkçe
        assertEquals(UygulamaDili.TURKCE, DilEslesmesi.androidDili(emptyList(), listOf("de-DE")))
        assertEquals(UygulamaDili.TURKCE, DilEslesmesi.androidDili(listOf("fr"), listOf("en")))
        assertEquals(UygulamaDili.TURKCE, DilEslesmesi.ilkDesteklenen(listOf("tr_TR")))
    }

    /** Carbon O-5: elle yazılan yolda "~" genişler, göreli yol reddedilir. */
    @Test fun elleYazilanYolCozulur() {
        assertEquals("/home/ali/Defterler".toPath(), elleYazilanYol("~/Defterler", "/home/ali"))
        assertEquals("/home/ali".toPath(), elleYazilanYol(" ~ ", "/home/ali"))
        assertEquals("/a/c".toPath(), elleYazilanYol("/a/b/../c", "/home/ali"))
        assertNull(elleYazilanYol("defterler", "/home/ali"))
        assertNull(elleYazilanYol("~/x", null))
        assertNull(elleYazilanYol("   ", "/home/ali"))
    }
}
