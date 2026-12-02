package com.vktx71.tefsirdefteri.uygulama

import com.vktx71.tefsirdefteri.cekirdek.DisaAktarmaBicimi
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.disaaktarma.PdfTema
import com.vktx71.tefsirdefteri.ui.tema.TemaSecimi
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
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
}
