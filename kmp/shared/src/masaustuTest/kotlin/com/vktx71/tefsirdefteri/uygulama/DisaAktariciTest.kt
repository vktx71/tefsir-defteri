package com.vktx71.tefsirdefteri.uygulama

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.DisaAktarmaBicimi
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.cekirdek.KapakAyari
import com.vktx71.tefsirdefteri.cekirdek.KapakTuru
import com.vktx71.tefsirdefteri.cekirdek.OnbellekAnahtari
import com.vktx71.tefsirdefteri.cekirdek.OnbellekYoneticisi
import com.vktx71.tefsirdefteri.disaaktarma.IcerikOzeti
import com.vktx71.tefsirdefteri.disaaktarma.Ornek
import com.vktx71.tefsirdefteri.disaaktarma.PdfTema
import com.vktx71.tefsirdefteri.kaynak.TefsirKaynaklari
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import okio.Path
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem

/** O08, O09, O11, M02: dışa aktarmanın dosya başına sonucu, iptal ve belge dili. */
class DisaAktariciTest {
    private val fs = FakeFileSystem()
    private val cikis = "/cikis".toPath()

    private fun kaynaklar(tumu: Boolean = true) = TefsirKaynaklari(
        fs, "/onbellek".toPath(), "/ayar".toPath(), Ornek.katalog,
        dnsCozucu = { null },
    ).also { k ->
        for (a in 1..3) {
            if (tumu || a == 1) k.onbellek.kaydet(OnbellekAnahtari("001", "001", AyetRef(1, a)), "<p>Beydavi $a</p>")
            k.onbellek.kaydet(OnbellekAnahtari("005", "2", AyetRef(1, a)), if (a == 1) "<p>الحمد</p>" else OnbellekYoneticisi.BULUNAMADI_ISARETI)
        }
    }

    /** Açık PDF'i yazar, koyu PDF'te hata verir. */
    private class SahtePlatform(private val fs: FakeFileSystem) : PlatformHizmetleri {
        override val surum = "test"
        override val ayarKlasoru = "/ayar".toPath()
        override val onbellekKlasoru = "/onbellek".toPath()
        override val yerelKaynakKlasoru = "/yerel".toPath()
        override fun depolamaKokleri(): Map<DepolamaYeri, Path> = emptyMap()
        override val pdfBasici = PdfBasici { hedef, _, _, _, tema, _, _, _, _ ->
            if (tema == PdfTema.KOYU) throw IOException("çizici kapandı")
            fs.write(hedef) { writeUtf8("%PDF") }
            listOf(hedef)
        }
        override val kapakUretici = null
        override val onPlanda = true
        override fun dosyayiAc(yol: Path) = DosyaIslemSonucu.TAMAM
        override fun paylas(yollar: List<Path>) = DosyaIslemSonucu.TAMAM
        override fun uretimBildirimi(baslik: String, metin: String, yollar: List<Path>) {}
        override suspend fun bildirimIzniIste() {}
        override suspend fun gorselSec(): ByteArray? = null
        override suspend fun kaynakDeposuSec(tur: KaynakSecimTuru, hedefKlasor: Path): Path? = null
        override fun diliUygula(dil: UygulamaDili) {}
    }

    private fun istek(
        vararg bicim: DisaAktarmaBicimi,
        tema: PdfTema = PdfTema.ACIK,
        dil: String = "tr",
        eksikIzin: Boolean = true,
    ) = DisaAktarmaIstegi(bicim.toSet(), Gruplama.TEFSIRE_GORE, tema, KapakAyari(KapakTuru.YOK), dil, eksikIzin)

    @Test fun herDosyaninSonucuAyriTutulur() = runBlocking {
        val d = DisaAktarici(fs, kaynaklar(), SahtePlatform(fs))
        val istek = istek(DisaAktarmaBicimi.EPUB, DisaAktarmaBicimi.HTML, DisaAktarmaBicimi.PDF, tema = PdfTema.IKISI)
        val sonuc = d.uretAyrintili(Ornek.defter(), cikis, null, istek)
        val ad = sonuc.yazilanlar.map { it.name }
        assertTrue(ad.any { it.endsWith(".epub") } && ad.any { it.endsWith(".html") } && ad.any { it.endsWith(".pdf") }, "$ad")
        assertEquals(1, sonuc.hatalilar.size)
        assertTrue(sonuc.hatalilar.single().yol.name.endsWith("-koyu.pdf"))
        assertEquals("çizici kapandı", sonuc.hatalilar.single().hata?.message)
        assertFalse(sonuc.tamamen)
        // Eski arayüz hatayı fırlatır ama yazılanları kaybetmez
        val hata = assertFailsWith<DisaAktarmaHatasi> { d.uret(Ornek.defter(), cikis, null, istek) }
        assertEquals(3, hata.sonuc.yazilanlar.size)
        assertTrue("-koyu.pdf" in hata.message!!)
        // Geçici dosya kalmaz
        assertTrue(fs.list(cikis).none { it.name.endsWith(".yaziliyor") })
    }

    @Test fun eksikBolumlerOzetteBildirilir() = runBlocking {
        val d = DisaAktarici(fs, kaynaklar(tumu = false), SahtePlatform(fs))
        val sonuc = d.uretAyrintili(Ornek.defter(), cikis, null, istek(DisaAktarmaBicimi.HTML))
        assertEquals(IcerikOzeti(toplam = 6, icerikli = 2, kaynaktaYok = 2, eksik = 2, hatali = 0), sonuc.icerik)
        assertTrue(sonuc.hatalilar.isEmpty())
        assertFalse(sonuc.tamamen)
    }

    @Test fun eksikIcerigeIzinYoksaHicDosyaYazilmaz() = runBlocking {
        val d = DisaAktarici(fs, kaynaklar(tumu = false), SahtePlatform(fs))
        val hata = assertFailsWith<EksikIcerikHatasi> {
            d.uretAyrintili(Ornek.defter(), cikis, null, istek(DisaAktarmaBicimi.HTML, eksikIzin = false))
        }
        assertEquals(2, hata.ozet.eksik)
        assertFalse(fs.exists(cikis))
        // Tam içerikte aynı istek üretir
        val tam = DisaAktarici(fs, kaynaklar(), SahtePlatform(fs))
            .uretAyrintili(Ornek.defter(), cikis, null, istek(DisaAktarmaBicimi.HTML, eksikIzin = false))
        assertTrue(tam.tamamen)
    }

    @Test fun iptalEdilenUretimDosyaYayimlamaz() = runBlocking {
        val d = DisaAktarici(fs, kaynaklar(), SahtePlatform(fs))
        lateinit var is_: kotlinx.coroutines.Deferred<*>
        is_ = async(Dispatchers.Default) {
            d.uretAyrintili(Ornek.defter(), cikis, null, istek(DisaAktarmaBicimi.EPUB, DisaAktarmaBicimi.HTML)) { oran ->
                if (oran > 0.1f) is_.cancel()
            }
        }
        assertFailsWith<CancellationException> { is_.await() }
        assertTrue(!fs.exists(cikis) || fs.list(cikis).isEmpty(), "${if (fs.exists(cikis)) fs.list(cikis) else ""}")
    }

    @Test fun belgeDiliIstektenGelir() = runBlocking {
        val d = DisaAktarici(fs, kaynaklar(), SahtePlatform(fs))
        val sonuc = d.uretAyrintili(Ornek.defter(), cikis, null, istek(DisaAktarmaBicimi.HTML, dil = "ar"))
        val html = fs.read(sonuc.yazilanlar.single()) { readUtf8() }
        assertTrue("""<html lang="ar" dir="rtl">""" in html)
        assertTrue("المحتويات" in html)
    }
}
