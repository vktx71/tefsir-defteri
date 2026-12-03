package com.vktx71.tefsirdefteri.masaustu

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.DefterDeposu
import com.vktx71.tefsirdefteri.cekirdek.OkumaSekmesi
import com.vktx71.tefsirdefteri.okuma.PanelDuzeni
import com.vktx71.tefsirdefteri.uygulama.MasaustuKlasorleri
import com.vktx71.tefsirdefteri.uygulama.MasaustuPlatformHizmetleri
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import okio.Path.Companion.toPath

/** Çıkış onayı, iletişim kutusu önceliği ve çıkışta gecikmesiz düzen kaydı. */
class YonlendiriciVeOturumTest {
    private val kok = Files.createTempDirectory("masaustu-oturum").toFile()

    @AfterTest fun temizle() {
        kok.deleteRecursively()
    }

    @Test fun isSurerkenCikisOnaySorar() {
        val y = KomutYonlendirici()
        var cikildi = 0
        y.cikisYap = { cikildi++ }
        var isVar = true
        y.surenIsVar = { isVar }

        assertTrue(y.calistir(Komut.CIKIS))
        assertTrue(y.cikisOnayiAcik)
        assertEquals(0, cikildi)
        // Esc onayı kapatır, çıkılmaz
        assertTrue(y.calistir(Komut.GERI))
        assertFalse(y.cikisOnayiAcik)
        assertEquals(0, cikildi)
        // Pencere kapatma düğmesi de aynı yoldan geçer; onaylanınca çıkılır
        y.cikisIste()
        y.cikisiOnayla()
        assertFalse(y.cikisOnayiAcik)
        assertEquals(1, cikildi)

        // İş yoksa sormadan çıkılır
        isVar = false
        y.calistir(Komut.CIKIS)
        assertFalse(y.cikisOnayiAcik)
        assertEquals(2, cikildi)
    }

    @Test fun iletisimKutusuAcikkenKomutArkadakiEkranaGitmez() {
        val y = KomutYonlendirici()
        val ekran = mutableListOf<Komut>()
        y.ekran = { ekran += it; true }
        y.kisayollarAcik = true
        // Esc yalnız pencereyi kapatır; Dışa Aktar görünümü yerinde kalır
        assertTrue(y.calistir(Komut.GERI))
        assertFalse(y.kisayollarAcik)
        assertTrue(ekran.isEmpty())
        // Hakkında açıkken Ctrl+W arkadaki sekmeyi kapatmaz
        y.hakkindaAcik = true
        assertTrue(y.calistir(Komut.SEKMEYI_KAPAT))
        assertTrue(ekran.isEmpty())
        assertTrue(y.hakkindaAcik)
        // Pencere kapanınca komutlar yine ekrana gider
        y.calistir(Komut.GERI)
        y.calistir(Komut.SEKMEYI_KAPAT)
        assertEquals(listOf(Komut.SEKMEYI_KAPAT), ekran)
    }

    @Test fun yigindanCikanDefterinOturumuAyrilir() {
        val acilan = mutableListOf<String>()
        val k = kapsayici()
        val o = DefterOturumlari { yol -> acilan += yol.name; DefterOturumu(k, yol, CoroutineScope(SupervisorJob())) }
        val a = "/d/a/a.tdp".toPath()
        val b = "/d/b/b.tdp".toPath()
        val oa = o.al(a)
        assertTrue(oa === o.al(a), "aynı defter için aynı oturum")
        o.al(b)
        // Ayarlar defterin üstüne açılınca oturum kapanmaz
        val yigin = listOf(MasaustuRota.Giris(), MasaustuRota.Defter(a), MasaustuRota.Defter(b), MasaustuRota.Ayarlar)
        assertTrue(o.ayikla(yigin).isEmpty())
        // b kapanınca yalnız onun oturumu ayrılır
        val cikan = o.ayikla(listOf(MasaustuRota.Giris(), MasaustuRota.Defter(a)))
        assertEquals(listOf(b), cikan.map { it.yol })
        assertEquals(listOf(a), o.oturumlar.map { it.yol })
        cikan.forEach { it.kapat() }
        assertFalse(cikan.single().kapsam.isActive)
        assertTrue(oa.kapsam.isActive)
        assertEquals(listOf("a.tdp", "b.tdp"), acilan)
    }

    private fun kapsayici(): UygulamaKapsayici {
        val k = kok.toOkioPath()
        return UygulamaKapsayici(
            FileSystem.SYSTEM,
            MasaustuPlatformHizmetleri("test", MasaustuKlasorleri(k / "ayar", k / "onbellek", k / "veri")),
        )
    }

    @Test fun cikistaDuzenGecikmeBeklenmedenYazilir() = runBlocking {
        val kap = kapsayici()
        val depo = DefterDeposu(FileSystem.SYSTEM, kap.defterKoku())
        val ayetler = listOf(AyetRef(1, 1), AyetRef(1, 2))
        val dosya = depo.olustur("Kapanış Defteri", ayetler = ayetler, tefsirler = listOf("006-001"))
        val oturumlar = DefterOturumlari { DefterOturumu(kap, it, CoroutineScope(SupervisorJob() + Dispatchers.IO)) }
        val o = oturumlar.al(dosya.yol)
        o.model.yukle()
        // Ekranda üç panel kuruldu, 800 ms'lik gecikmeli kayıt henüz çalışmadı
        val s = OkumaSekmesi(AyetRef(1, 2), "006-001")
        o.duzen = PanelDuzeni().sekmeAc(s).panelEkle().panelEkle().olcekDegistir(2, 1)
        assertTrue(depo.ac(dosya.yol).defter.arayuzDurumu.paneller.isEmpty())

        // Ctrl+Q ve pencere kapatma bu kaydı bekler (KomutYonlendirici.kapanisKaydi)
        oturumlar.hepsiniKaydet()
        val ad = depo.ac(dosya.yol).defter.arayuzDurumu
        assertEquals(3, ad.paneller.size)
        assertEquals(2, ad.etkinPanel)
        assertEquals(1.1f, ad.paneller[2].olcek)
        assertEquals(listOf(s.copy(etkin = true)), ad.paneller[0].sekmeler)
        o.kapat()
    }
}
