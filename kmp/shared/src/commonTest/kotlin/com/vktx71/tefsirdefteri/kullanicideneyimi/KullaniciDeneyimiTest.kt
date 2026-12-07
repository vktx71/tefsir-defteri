package com.vktx71.tefsirdefteri.kullanicideneyimi

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.DisaAktarmaAyarlari
import com.vktx71.tefsirdefteri.cekirdek.EpubAyarlari
import com.vktx71.tefsirdefteri.cekirdek.IndirmeOgesi
import com.vktx71.tefsirdefteri.cekirdek.IndirmeSebebi
import com.vktx71.tefsirdefteri.cekirdek.IndirmeYoneticisi
import com.vktx71.tefsirdefteri.cekirdek.Indirici
import com.vktx71.tefsirdefteri.cekirdek.IndiriciYaniti
import com.vktx71.tefsirdefteri.cekirdek.KapakAyari
import com.vktx71.tefsirdefteri.cekirdek.KapakTuru
import com.vktx71.tefsirdefteri.cekirdek.OgeSonucu
import com.vktx71.tefsirdefteri.cekirdek.OnbellekYoneticisi
import com.vktx71.tefsirdefteri.cekirdek.PdfAyarlari
import com.vktx71.tefsirdefteri.okuma.PanelDuzeni
import com.vktx71.tefsirdefteri.ui.bilesen.EkranDurumu
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeKutugu
import com.vktx71.tefsirdefteri.ui.bilesen.KutukSekmesi
import com.vktx71.tefsirdefteri.ui.defter.gorunenKapakTuru
import com.vktx71.tefsirdefteri.ui.defter.kapakSeciminiUygula
import com.vktx71.tefsirdefteri.ui.giris.defterYok
import com.vktx71.tefsirdefteri.uygulama.SahtePlatform
import com.vktx71.tefsirdefteri.uygulama.UygulamaDili
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Üç kara kutu kullanıcı deneyimi raporundaki pürüzlerin düzeltmeleri. */
class KullaniciDeneyimiTest {

    private fun defter(kapak: KapakAyari, pdfKapak: Boolean = true, epubKapak: Boolean = true) = Defter(
        ad = "Deneme",
        ayetler = listOf(AyetRef(1, 1)),
        tefsirler = listOf("t"),
        kapak = kapak,
        disaAktarma = DisaAktarmaAyarlari(pdf = PdfAyarlari(kapak = pdfKapak), epub = EpubAyarlari(kapak = epubKapak)),
    )

    @Test fun tekKapakSecimiBicimBayraklariniDaYazar() {
        val d = defter(KapakAyari(KapakTuru.OTOMATIK, "kapak.png"))
        val yok = kapakSeciminiUygula(d, KapakTuru.YOK)
        assertEquals(KapakTuru.YOK, yok.kapak.tur)
        assertFalse(yok.disaAktarma.pdf.kapak)
        assertFalse(yok.disaAktarma.epub.kapak)
        // Özel görsel dosyası saklanır; yeniden özel seçilince kullanılır
        assertEquals("kapak.png", yok.kapak.ozelDosya)
        val ozel = kapakSeciminiUygula(yok, KapakTuru.OZEL)
        assertEquals(KapakTuru.OZEL, ozel.kapak.tur)
        assertTrue(ozel.disaAktarma.pdf.kapak && ozel.disaAktarma.epub.kapak)
    }

    @Test fun gorunenKapakTuruCiktiylaTutar() {
        assertEquals(KapakTuru.OTOMATIK, gorunenKapakTuru(defter(KapakAyari(KapakTuru.OTOMATIK))))
        assertEquals(KapakTuru.YOK, gorunenKapakTuru(defter(KapakAyari(KapakTuru.YOK))))
        // Eski defterde iki kapak bayrağı da kapalıysa çıktıda kapak yoktur: "Kapaksız" görünür
        assertEquals(KapakTuru.YOK, gorunenKapakTuru(defter(KapakAyari(KapakTuru.OTOMATIK), pdfKapak = false, epubKapak = false)))
        // Görseli olmayan özel kapak otomatik sayılır
        assertEquals(KapakTuru.OTOMATIK, gorunenKapakTuru(defter(KapakAyari(KapakTuru.OZEL, null))))
        assertEquals(KapakTuru.OZEL, gorunenKapakTuru(defter(KapakAyari(KapakTuru.OZEL, "k.png"))))
    }

    @Test fun bosDefterListesindeTekDugme() {
        assertTrue(defterYok(EkranDurumu.Dolu(emptyList())))
        assertFalse(defterYok(EkranDurumu.Yukleniyor))
    }

    @Test fun sistemDiliVeElleSecim() = runTest {
        val platform = SahtePlatform()
        val k = UygulamaKapsayici(FakeFileSystem(), platform, backgroundScope)
        // İlk açılışta dil sistemden gelir
        assertTrue(k.ayarlar.dilSistemden)
        assertTrue(k.diliSec(UygulamaDili.ARAPCA))
        assertFalse(k.ayarlar.dilSistemden)
        assertEquals(UygulamaDili.ARAPCA, k.ayarlar.dil)
        assertEquals(UygulamaDili.ARAPCA, platform.uygulananDil)
        // Sistem dili seçilince sistem dillerinden bulunur (sahte platformda boş: Türkçe)
        assertTrue(k.diliSec(null))
        assertTrue(k.ayarlar.dilSistemden)
        assertEquals(UygulamaDili.TURKCE, k.ayarlar.dil)
        assertEquals(UygulamaDili.TURKCE, platform.uygulananDil)
        // Görünüm değişikliği dil seçimini bozmaz
        k.ayarlariDegistir(k.ayarlar.copy(dilSistemden = false, okumaOlcegi = 1.3f))
        assertTrue(k.ayarlar.dilSistemden)
    }

    @Test fun platformDiliEsitlenir() = runTest {
        val k = UygulamaKapsayici(FakeFileSystem(), SahtePlatform(), backgroundScope)
        k.platformDiliniEsitle(UygulamaDili.INGILIZCE, sistemden = false)
        assertEquals(UygulamaDili.INGILIZCE, k.ayarlar.dil)
        assertFalse(k.ayarlar.dilSistemden)
    }

    @Test fun onbellektekilerKutukteHazirSayilir() = runTest {
        val fs = FakeFileSystem()
        val onbellek = OnbellekYoneticisi(fs, "/onbellek".toPath())
        fun oge(a: Int) = IndirmeOgesi("001", "t", AyetRef(1, a))
        val indirici = Indirici { o ->
            when (o.ayet.ayet) {
                3 -> IndiriciYaniti.Yok
                4 -> IndiriciYaniti.Hata(IndirmeSebebi.ZamanAsimi)
                else -> IndiriciYaniti.Metin("<p>${o.ayet}</p>")
            }
        }
        val yonetici = IndirmeYoneticisi(onbellek, { indirici })
        // 1 ve 2 önceden önbellekte
        yonetici.indir(listOf(oge(1), oge(2)))
        val kutuk = IndirmeKutugu()
        var sonBiten = 0
        var sonToplam = 0
        val sonuclar = mutableListOf<OgeSonucu>()
        val ozet = yonetici.indir(
            (1..5).map(::oge),
            ilerleme = { sonBiten = it.toplam - it.kalan; sonToplam = it.toplam },
            ogeBitti = { o, s -> kutuk.ekle(o, s); sonuclar += s },
        )
        assertEquals(2, ozet.onbellekte)
        assertEquals(2, sonuclar.count { it == OgeSonucu.Onbellekte })
        // Başlıktaki "biten / toplam" ile sekmelerin toplamı birebir tutar
        assertEquals(5, sonToplam)
        assertEquals(sonBiten, kutuk.toplam)
        assertEquals(3, kutuk.sayi(KutukSekmesi.INDIRILENLER))
        assertEquals(1, kutuk.sayi(KutukSekmesi.BULUNAMAYANLAR))
        assertEquals(1, kutuk.sayi(KutukSekmesi.HATALAR))
    }

    @Test fun yeniPanelAyarlardakiYuzdeyiGosterir() {
        assertEquals(115, PanelDuzeni.gorunenYuzde(1.15f, PanelDuzeni().paneller.first().olcek))
        assertEquals(138, PanelDuzeni.gorunenYuzde(1.15f, 1.2f))
        val iki = PanelDuzeni().olcekDegistir(0, 1).panelEkle()
        assertEquals(115, PanelDuzeni.gorunenYuzde(1.15f, iki.paneller.last().olcek))
    }
}
