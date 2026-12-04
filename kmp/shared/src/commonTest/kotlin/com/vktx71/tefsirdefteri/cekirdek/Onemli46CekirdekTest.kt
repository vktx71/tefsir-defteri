package com.vktx71.tefsirdefteri.cekirdek

import com.vktx71.tefsirdefteri.kaynak.KtorHttpIstemcisi
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import okio.ByteString.Companion.toByteString
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem

/** eksik-listesi-carbon Bölüm 6 Önemli maddeleri (Madde 64, 66, 67). */
class Onemli46CekirdekTest {
    private val fs = FakeFileSystem()
    private val onbellek = OnbellekYoneticisi(fs, "/onbellek".toPath())

    // Madde 67: iptal öğenin ortasında da (uzun sayfalı kaynak, yeniden deneme beklemesi) indirmeyi durdurur
    @Test fun iptalOgeninOrtasindaDurdurur() = runTest {
        var iptal = false
        var basladi = 0
        val olay = kotlinx.coroutines.CompletableDeferred<Unit>()
        val y = IndirmeYoneticisi(onbellek, {
            Indirici {
                basladi++
                iptal = true // kullanıcı bu öğe sürerken İptal'e bastı
                olay.complete(Unit)
                delay(30.minutes) // 50 alt sayfalı sure ya da uzun bekleme
                IndiriciYaniti.Metin("<p>geç</p>")
            }
        })
        val ogeler = (1..3).map { IndirmeOgesi("001", "t", AyetRef(1, it)) }
        val bas = testScheduler.currentTime
        val ozet = y.indir(ogeler, iptalIstendi = { iptal }, iptalOlayi = olay)
        assertTrue(ozet.iptalEdildi)
        assertEquals(1, basladi)
        assertEquals(0, ozet.indirilen)
        assertTrue(testScheduler.currentTime - bas < 5.seconds.inWholeMilliseconds, "iptal hemen olmalı")
        assertFalse(onbellek.varMi(ogeler[0].anahtar))
    }

    // Madde 67: verify_ssl=false kaynak doğrulamasız istemciyle getirilir
    @Test fun sslDogrulamaParametresiIstemciSecer() = runTest {
        val dogrulayan = HttpClient(MockEngine { respond("dogrulamali") })
        val dogrulamasiz = HttpClient(MockEngine { respond("dogrulamasiz") })
        val i = KtorHttpIstemcisi(dogrulayan) { dogrulamasiz }
        assertEquals("dogrulamali", i.getir("https://ornek.com/a", 1000, sslDogrula = true).govde.decodeToString())
        assertEquals("dogrulamasiz", i.getir("https://ornek.com/a", 1000, sslDogrula = false).govde.decodeToString())
    }

    // Madde 64: hiza denetimi
    @Test fun hizaDenetimiDuzeltirSilerVeHatadaKorur() = runTest {
        val k = { a: Int -> OnbellekAnahtari("006", "169", AyetRef(2, a)) }
        onbellek.kaydet(k(1), "<p>ayni</p>")
        onbellek.kaydet(k(2), "<p>kayik</p>")
        onbellek.kaydet(k(3), "<p>hizasiz</p>")
        onbellek.kaydet(k(4), "<p>eski</p>")
        onbellek.bulunamadiOlarakIsaretle(k(5))
        val araclar = OnbellekAraclari(fs, onbellek) { _, _ -> false }
        assertEquals(listOf(1, 2, 3, 4), araclar.metinliKayitlar("006").map { it.ayet })
        val s = araclar.hizaDenetle(
            "006",
            Indirici { o ->
                when (o.ayet.ayet) {
                    1 -> IndiriciYaniti.Metin("<p>ayni</p>")
                    2 -> IndiriciYaniti.Metin("<p>dogru</p>")
                    3 -> IndiriciYaniti.Hata(IndirmeSebebi.Diger("hiza"))
                    else -> IndiriciYaniti.Hata(IndirmeSebebi.ZamanAsimi)
                }
            },
            hizasizMi = { it == IndirmeSebebi.Diger("hiza") },
        )
        assertEquals(4, s.denetlenen)
        assertEquals(1, s.degismeyen)
        assertEquals(1, s.duzeltilen)
        assertEquals(1, s.silinen)
        assertEquals(1, s.hata)
        assertEquals("<p>dogru</p>", (onbellek.oku(k(2)) as OnbellekIcerigi.Metin).html)
        assertEquals(OnbellekIcerigi.Yok, onbellek.oku(k(3)))
        assertEquals("<p>eski</p>", (onbellek.oku(k(4)) as OnbellekIcerigi.Metin).html)
    }

    // Madde 66: sahiplik kaydı ve yabancı dosya koruması
    @Test fun kayitliDefterKlasoruSilinirKopyaIsaretciSahiplenemez() {
        val kayit = "/ayar/owned_projects.json".toPath()
        val depo = DefterDeposu(fs, "/defterler".toPath(), sahiplikKaydi = kayit)
        val d = depo.olustur("Kayitli")
        assertTrue("\"projects\"" in fs.read(kayit) { readUtf8() })
        // Kayıtlı klasörde de kullanıcının notu korunur: yalnız defter dosyası silinir
        fs.write(d.yol.parent!! / "notlarim.txt") { writeUtf8("not") }
        val e = depo.olustur("Ikinci")
        assertEquals(DefterDeposu.SilmeSonucu.DOSYA, depo.sil(d.yol))
        assertTrue(fs.exists(d.yol.parent!! / "notlarim.txt"))

        // İşaretçisi kopyalanmış, adı defterle uyuşmayan ve kayıtta olmayan klasör sahiplenilemez
        val kopya = "/defterler/Kopya".toPath()
        fs.createDirectories(kopya)
        fs.copy(e.yol.parent!! / DefterDeposu.ISARETCI, kopya / DefterDeposu.ISARETCI)
        fs.copy(e.yol, kopya / "Ikinci.tdp")
        assertEquals(DefterDeposu.SilmeSonucu.DOSYA, depo.sil(kopya / "Ikinci.tdp"))
        assertTrue(fs.exists(kopya / DefterDeposu.ISARETCI))

        // Yalnız uygulama dosyaları olan kayıtlı klasör tamamen silinir ve kayıttan düşer
        assertEquals(DefterDeposu.SilmeSonucu.KLASOR, depo.sil(e.yol))
        assertFalse(fs.exists(e.yol.parent!!))
        assertFalse("Ikinci" in fs.read(kayit) { readUtf8() })
    }

    @Test fun kayitsizDepodaKokAltindakiYabanciDosyaKorunur() {
        val depo = DefterDeposu(fs, "/defterler".toPath())
        val d = depo.olustur("Notlu")
        fs.write(d.yol.parent!! / "kisisel.txt") { writeUtf8("x") }
        assertEquals(DefterDeposu.SilmeSonucu.DOSYA, depo.sil(d.yol))
        assertTrue(fs.exists(d.yol.parent!! / "kisisel.txt"))
    }

    // Madde 66: bozuk UTF-8 baytlarda sağlam yedekten açılır
    @Test fun bozukUtf8deYedektenAcilir() {
        val depo = DefterDeposu(fs, "/defterler".toPath())
        val d = depo.olustur("Utf")
        val kayitli = depo.kaydet(d, d.defter.ayetEkle(listOf(AyetRef(1, 1))))
        depo.kaydet(kayitli, kayitli.defter.ayetEkle(listOf(AyetRef(1, 2))))
        val bayt = fs.read(d.yol) { readByteArray() }
        // Geçerli JSON ama geçersiz UTF-8 bayt dizisi
        val bozuk = bayt.copyOf().also { it[it.indexOfFirst { b -> b == '"'.code.toByte() } + 1] = 0xC3.toByte() }
        fs.write(d.yol) { write(bozuk.toByteString()) }
        val acilan = depo.ac(d.yol)
        assertTrue(acilan.yedektenAcildi)
        assertEquals(listOf(AyetRef(1, 1)), acilan.defter.ayetler)
    }
}
