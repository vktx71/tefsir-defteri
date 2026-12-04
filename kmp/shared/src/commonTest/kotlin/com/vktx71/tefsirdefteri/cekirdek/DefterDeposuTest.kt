package com.vktx71.tefsirdefteri.cekirdek

import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DefterDeposuTest {
    private val fs = FakeFileSystem()
    private var sayac = 0
    private val depo = DefterDeposu(fs, "/defterler".toPath()) { "2026-12-02T00:00:${(sayac++).toString().padStart(2, '0')}Z" }

    @AfterTest fun kapat() = fs.checkNoOpenFiles()

    @Test fun olusturVeAc() {
        val d = depo.olustur("Âyetü'l-Kürsî", "açıklama", listOf(AyetRef(2, 255)), listOf("001"))
        assertEquals("/defterler/Ayetul-Kursi/Ayetul-Kursi.tdp".toPath(), d.yol)
        assertTrue(fs.exists("/defterler/Ayetul-Kursi/exports".toPath()))
        val isaret = fs.read("/defterler/Ayetul-Kursi/${DefterDeposu.ISARETCI}".toPath()) { readUtf8() }
        assertTrue("\"tdp\":\"Ayetul-Kursi.tdp\"" in isaret, isaret)

        val acilan = depo.ac(d.yol)
        assertEquals(d.defter, acilan.defter)
        assertEquals("Âyetü'l-Kürsî", acilan.defter.ad)
        assertEquals(listOf(AyetRef(2, 255)), acilan.defter.ayetler)
        assertEquals(listOf("001"), acilan.defter.tefsirSirasi)
        assertEquals(d.diskOzeti, acilan.diskOzeti)
        assertEquals(listOf(d.yol), depo.listele())
    }

    @Test fun arapcaAdlarSiraliKlasorAlir() {
        val a = depo.olustur("تفسير")
        val b = depo.olustur("تفسير")
        assertEquals("defter", a.klasor.name)
        assertEquals("defter-2", b.klasor.name)
        assertEquals("تفسير", depo.ac(b.yol).defter.ad)
    }

    @Test fun doluKlasordeOlusturulmaz() {
        fs.createDirectories("/defterler/Ornek".toPath())
        fs.write("/defterler/Ornek/kisisel.txt".toPath()) { writeUtf8("x") }
        assertFailsWith<DefterHatasi.KlasorDolu> { depo.olustur("Örnek") }
    }

    @Test fun kaydetmeYedekBirakirVeGuncellemeZamaniniYazar() {
        val d = depo.olustur("Deneme")
        val d2 = depo.kaydet(d, d.defter.ayetEkle(listOf(AyetRef(1, 1))))
        assertTrue(fs.exists("/defterler/Deneme/Deneme.tdp.bak".toPath()))
        assertTrue(d2.defter.guncellenme > d.defter.guncellenme)
        assertEquals(listOf(AyetRef(1, 1)), depo.ac(d.yol).defter.ayetler)
        // Yedek bir önceki sağlam sürümdür
        val yedek = DefterJson.coz(fs.read("/defterler/Deneme/Deneme.tdp.bak".toPath()) { readUtf8() }).defter
        assertTrue(yedek.ayetler.isEmpty())
        // Geçici dosya kalmaz
        assertFalse(fs.list("/defterler/Deneme".toPath()).any { it.name.endsWith(".yaziliyor") })
    }

    @Test fun bozukDosyaYedektenAcilir() {
        val d = depo.olustur("Deneme")
        depo.kaydet(d, d.defter.ayetEkle(listOf(AyetRef(1, 1))))
        val yedekIcerigi = DefterJson.coz(fs.read("/defterler/Deneme/Deneme.tdp.bak".toPath()) { readUtf8() }).defter
        fs.write(d.yol) { writeUtf8("{yarım") }
        val acilan = depo.ac(d.yol)
        assertTrue(acilan.yedektenAcildi)
        assertEquals(yedekIcerigi, acilan.defter)
        // Bozuk ana dosya sağlam yedeğin üstüne yazılmaz, kaydetme onarır
        val onarilan = depo.kaydet(acilan)
        assertFalse(onarilan.yedektenAcildi)
        assertEquals(yedekIcerigi.ayetler, depo.ac(d.yol).defter.ayetler)
        assertEquals(yedekIcerigi.ayetler, DefterJson.coz(fs.read("/defterler/Deneme/Deneme.tdp.bak".toPath()) { readUtf8() }).defter.ayetler)
    }

    @Test fun bozukVeYedeksizDosyaHataVerir() {
        fs.createDirectories("/d".toPath())
        fs.write("/d/x.tdp".toPath()) { writeUtf8("[]") }
        assertFailsWith<DefterHatasi.Okunamadi> { depo.ac("/d/x.tdp".toPath()) }
        assertFailsWith<DefterHatasi.Bulunamadi> { depo.ac("/d/yok.tdp".toPath()) }
    }

    @Test fun cokBuyukDosyaReddedilir() {
        fs.createDirectories("/d".toPath())
        fs.write("/d/b.tdp".toPath()) { write(ByteArray((DefterJson.EN_BUYUK_DOSYA_BAYT + 1).toInt())) }
        assertFailsWith<DefterHatasi.CokBuyuk> { depo.ac("/d/b.tdp".toPath()) }
    }

    @Test fun baskaYerdeDegisirseCakisma() {
        val d = depo.olustur("Deneme")
        // Masaüstü aynı dosyayı değiştirdi
        val disaridan = d.defter.copy(ad = "Masaüstünden")
        fs.write(d.yol) { writeUtf8(DefterJson.yaz(disaridan)) }
        assertTrue(depo.cakismaVarMi(d))
        assertFailsWith<DefterHatasi.Cakisma> { depo.kaydet(d, d.defter.copy(ad = "Telefondan")) }
        assertEquals("Masaüstünden", depo.ac(d.yol).defter.ad)
        // Zorla kaydetme üstüne yazar
        depo.kaydet(d, d.defter.copy(ad = "Telefondan"), zorla = true)
        assertEquals("Telefondan", depo.ac(d.yol).defter.ad)
    }

    @Test fun yeniSemaKaydedilemez() {
        fs.createDirectories("/d".toPath())
        fs.write("/d/y.tdp".toPath()) { writeUtf8("""{"version": "2.0", "name": "Yeni", "yeni_alan": 1}""") }
        val d = depo.ac("/d/y.tdp".toPath())
        assertTrue(d.saltOkunur)
        assertFailsWith<DefterHatasi.SaltOkunur> { depo.kaydet(d) }
        assertTrue("yeni_alan" in fs.read("/d/y.tdp".toPath()) { readUtf8() })
    }

    @Test fun silmeYalnizIsaretliKlasoru() {
        val d = depo.olustur("Silinecek")
        assertEquals(DefterDeposu.SilmeSonucu.KLASOR, depo.sil(d.yol))
        assertFalse(fs.exists(d.klasor))

        // Yabancı dosyalı dış klasörde yalnız defter dosyası gider
        fs.createDirectories("/baska".toPath())
        fs.write("/baska/x.tdp".toPath()) { writeUtf8("{}") }
        fs.write("/baska/tez.docx".toPath()) { writeUtf8("önemli") }
        assertEquals(DefterDeposu.SilmeSonucu.DOSYA, depo.sil("/baska/x.tdp".toPath()))
        assertFalse(fs.exists("/baska/x.tdp".toPath()))
        assertTrue(fs.exists("/baska/tez.docx".toPath()))
        assertEquals(null, depo.sil("/baska/x.tdp".toPath()))
    }

    @Test fun ilgisizIsaretciKlasorSildirmez() {
        // Kök altında ama işaretçi başka dosyayı gösteriyor, yanında yabancı dosya var
        fs.createDirectories("/defterler/Karisik".toPath())
        fs.write("/defterler/Karisik/${DefterDeposu.ISARETCI}".toPath()) { writeUtf8("""{"tdp": "baska.tdp"}""") }
        fs.write("/defterler/Karisik/Karisik.tdp".toPath()) { writeUtf8("{}") }
        fs.write("/defterler/Karisik/notlar.txt".toPath()) { writeUtf8("not") }
        assertEquals(DefterDeposu.SilmeSonucu.DOSYA, depo.sil("/defterler/Karisik/Karisik.tdp".toPath()))
        assertTrue(fs.exists("/defterler/Karisik/notlar.txt".toPath()))

        // Kökün kendisindeki defter klasörü (kök) silinmez
        fs.write("/defterler/kok.tdp".toPath()) { writeUtf8("{}") }
        assertEquals(DefterDeposu.SilmeSonucu.DOSYA, depo.sil("/defterler/kok.tdp".toPath()))
        assertTrue(fs.exists("/defterler".toPath()))
    }

    @Test fun pythonDefteriIcerikDenetimiyleSilinir() {
        // İşaretçisiz eski Python klasörü: ad eşleşiyor, yalnız uygulama girdileri var
        fs.createDirectories("/belgeler/Eski/exports".toPath())
        fs.write("/belgeler/Eski/Eski.tdp".toPath()) { writeUtf8("{}") }
        fs.write("/belgeler/Eski/Eski.tdp.bak".toPath()) { writeUtf8("{}") }
        fs.write("/belgeler/Eski/custom_cover.png".toPath()) { writeUtf8("x") }
        assertEquals(DefterDeposu.SilmeSonucu.KLASOR, depo.sil("/belgeler/Eski/Eski.tdp".toPath()))
        assertFalse(fs.exists("/belgeler/Eski".toPath()))
    }

    @Test fun bozukDefterSilinebilir() {
        val d = depo.olustur("Bozuk")
        fs.write(d.yol) { writeUtf8("{bozuk json") }
        assertFailsWith<DefterHatasi> { depo.ac(d.yol) }
        assertEquals(DefterDeposu.SilmeSonucu.KLASOR, depo.sil(d.yol))
        assertFalse(fs.exists(d.klasor))
    }
}
