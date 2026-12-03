package com.vktx71.tefsirdefteri.uygulama

import com.vktx71.tefsirdefteri.cekirdek.DisaAktarmaBicimi
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.disaaktarma.PdfTema
import com.vktx71.tefsirdefteri.ui.tema.TemaSecimi
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AyarlarTest {
    private val fs = FakeFileSystem()
    private val yol = "/ayar/ayarlar.json".toPath()

    @Test fun varsayilanlarKoyuTemaVeEpub() {
        val a = AyarDeposu(fs, yol).oku()
        assertEquals(TemaSecimi.KOYU, a.tema)
        assertEquals(setOf(DisaAktarmaBicimi.EPUB), a.varsayilanBicimler)
        assertEquals(null, a.depolamaYeri)
    }

    @Test fun yazilanGeriOkunur() {
        val d = AyarDeposu(fs, yol)
        val a = UygulamaAyarlari(
            tema = TemaSecimi.ACIK, okumaYaziTipi = OkumaYaziTipi.TIRNAKLI, depolamaYeri = DepolamaYeri.HAFIZA_KARTI,
            varsayilanBicimler = setOf(DisaAktarmaBicimi.PDF, DisaAktarmaBicimi.HTML), varsayilanGruplama = Gruplama.AYETE_GORE,
            pdfTema = PdfTema.IKISI, dil = UygulamaDili.ARAPCA, okumaOlcegi = 1.5f,
        )
        assertTrue(d.yaz(a))
        assertEquals(a, d.oku())
    }

    @Test fun pencereDurumuKaliciVeBozukBoyutAtilir() {
        val d = AyarDeposu(fs, yol)
        val a = UygulamaAyarlari(pencere = PencereKaydi(x = -8, y = 40, genislik = 1100, yukseklik = 640, buyutulmus = true))
        assertTrue(d.yaz(a))
        assertEquals(a.pencere, d.oku().pencere)
        assertEquals(null, UygulamaAyarlari(pencere = PencereKaydi(0, 0, 0, 500)).duzelt().pencere)
    }

    @Test fun bozukDosyaVarsayilanaDuser() {
        fs.createDirectories(yol.parent!!)
        fs.write(yol) { writeUtf8("{bozuk") }
        assertEquals(UygulamaAyarlari(), AyarDeposu(fs, yol).oku())
    }

    @Test fun bilinmeyenDegerVeAralikDisiOlcekDuzeltilir() {
        fs.createDirectories(yol.parent!!)
        fs.write(yol) { writeUtf8("""{"tema":"MOR","okumaOlcegi":9.0,"varsayilanBicimler":[],"yeniAlan":1}""") }
        val a = AyarDeposu(fs, yol).oku()
        assertEquals(TemaSecimi.KOYU, a.tema)
        assertEquals(UygulamaAyarlari.EN_BUYUK_OLCEK, a.okumaOlcegi)
        assertEquals(setOf(DisaAktarmaBicimi.EPUB), a.varsayilanBicimler)
    }

    @Test fun olcekAdimlariSinirlarIcindeKalir() {
        var a = UygulamaAyarlari(okumaOlcegi = 1.0f)
        a = a.olcekDegistir(1)
        assertEquals(1.1f, a.okumaOlcegi)
        repeat(30) { a = a.olcekDegistir(1) }
        assertEquals(UygulamaAyarlari.EN_BUYUK_OLCEK, a.okumaOlcegi)
        repeat(30) { a = a.olcekDegistir(-1) }
        assertEquals(UygulamaAyarlari.EN_KUCUK_OLCEK, a.okumaOlcegi)
    }

    @Test fun sabitTefsirlerKaliciVeSirali() {
        val depo = AyarDeposu(fs, yol)
        var a = UygulamaAyarlari().sabitlemeDegistir("t2").sabitlemeDegistir("t1")
        assertEquals(listOf("t2", "t1"), a.sabitTefsirler)
        depo.yaz(a)
        assertEquals(listOf("t2", "t1"), depo.oku().sabitTefsirler)
        a = a.sabitlemeDegistir("t2")
        assertEquals(listOf("t1"), a.sabitTefsirler)
        assertEquals(listOf("x"), UygulamaAyarlari(sabitTefsirler = listOf("x", "", "x")).duzelt().sabitTefsirler)
    }

    /** O03: yazım yazıcıya özgü geçici dosya kullanır ve arkasında geçici dosya bırakmaz. */
    @Test fun yazmaGeciciDosyaBirakmazVeSonYaziKalir() {
        val d = AyarDeposu(fs, yol)
        for (i in 1..5) assertTrue(d.yaz(UygulamaAyarlari(okumaOlcegi = 1f + i / 10f)))
        assertEquals(1.5f, d.oku().okumaOlcegi)
        assertEquals(listOf("ayarlar.json"), fs.list(yol.parent!!).map { it.name })
    }

    /** O03: yazılamazsa false döner ve önceki sağlam dosya bozulmaz. */
    @Test fun yazilamazsaEskiDosyaKorunur() {
        val d = AyarDeposu(fs, yol)
        assertTrue(d.yaz(UygulamaAyarlari(dil = UygulamaDili.INGILIZCE)))
        // Ayar klasörü salt okunur hale gelir: geçici dosya açılamaz
        val salt = AyarDeposu(fs, "/olmayan-kok-dosya/ayarlar.json".toPath())
        fs.write("/olmayan-kok-dosya".toPath()) { writeUtf8("dosya, klasör değil") }
        assertFalse(salt.yaz(UygulamaAyarlari()))
        assertEquals(UygulamaDili.INGILIZCE, d.oku().dil)
    }
}
