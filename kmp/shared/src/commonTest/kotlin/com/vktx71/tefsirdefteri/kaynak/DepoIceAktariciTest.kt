package com.vktx71.tefsirdefteri.kaynak

import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import okio.Buffer
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem

class DepoIceAktariciTest {
    private val fs = FakeFileSystem()
    private val ust = "/uygulama/yerel-kaynaklar".toPath()
    private val hedef = ust / "depo-1"
    private val kunye = """{"tefsirler": [{"dizin": "t1", "ad": "Birinci"}]}"""

    @AfterTest fun kapat() = fs.checkNoOpenFiles()

    private fun bayt(metin: String) = Buffer().writeUtf8(metin)
    private fun bayt(n: Int) = Buffer().write(ByteArray(n))

    /** Hedef yok ve geçici alan kalmamış olmalı. */
    private fun temiz() {
        assertFalse(fs.exists(hedef))
        if (fs.exists(ust)) assertTrue(fs.list(ust).none { it.name.startsWith(DepoIceAktarici.GECICI_ON_EK) }, "${fs.list(ust)}")
    }

    @Test fun kokteKunyeYayimlanir() {
        val kok = DepoIceAktarici(fs, hedef).aktar { o ->
            o.dosya(listOf(YerelKaynaklar.KUNYE_DOSYASI), bayt(kunye))
            o.klasor(listOf("t1"))
            o.dosya(listOf("t1", "001", "001.htm"), bayt("<p>metin</p>"))
        }
        assertEquals(hedef, kok)
        assertEquals("<p>metin</p>", fs.read(hedef / "t1/001/001.htm") { readUtf8() })
        assertEquals(listOf(hedef), fs.list(ust))
    }

    @Test fun sarmalayiciKlasordekiKunyeHedefinKokuOlur() {
        DepoIceAktarici(fs, hedef).aktar { o ->
            o.dosya(listOf("arsiv", "ic", YerelKaynaklar.KUNYE_DOSYASI), bayt(kunye))
            o.dosya(listOf("arsiv", "ic", "t1", "001.htm"), bayt("x"))
            o.dosya(listOf("arsiv", "BENIOKU.txt"), bayt("y"))
        }
        assertTrue(fs.exists(hedef / YerelKaynaklar.KUNYE_DOSYASI))
        assertTrue(fs.exists(hedef / "t1/001.htm"))
        assertFalse(fs.exists(hedef / "BENIOKU.txt"))
        assertEquals(listOf(hedef), fs.list(ust))
    }

    @Test fun toplamBaytSiniriAsilincaTemizlenir() {
        val s = IceAktarmaSinirlari(toplamBayt = 100, tekDosyaBayt = 80)
        assertFailsWith<IceAktarmaHatasi> {
            DepoIceAktarici(fs, hedef, s).aktar { o ->
                o.dosya(listOf("a"), bayt(60))
                o.dosya(listOf("b"), bayt(60))
            }
        }
        temiz()
    }

    @Test fun tekDosyaSiniri() {
        assertFailsWith<IceAktarmaHatasi> {
            DepoIceAktarici(fs, hedef, IceAktarmaSinirlari(tekDosyaBayt = 10)).aktar { o -> o.dosya(listOf("a"), bayt(11)) }
        }
        temiz()
    }

    @Test fun girdiSayisiSiniri() {
        assertFailsWith<IceAktarmaHatasi> {
            DepoIceAktarici(fs, hedef, IceAktarmaSinirlari(girdiSayisi = 3)).aktar { o ->
                repeat(4) { o.dosya(listOf("d$it"), bayt("x")) }
            }
        }
        temiz()
    }

    @Test fun derinlikSiniri() {
        val s = IceAktarmaSinirlari(derinlik = 3)
        assertFailsWith<IceAktarmaHatasi> {
            DepoIceAktarici(fs, hedef, s).aktar { o -> o.klasor(listOf("a", "b", "c", "d")) }
        }
        assertFailsWith<IceAktarmaHatasi> {
            DepoIceAktarici(fs, hedef, s).aktar { o -> o.dosya(listOf("a", "b", "c", "d.htm"), bayt("x")) }
        }
        temiz()
    }

    @Test fun ciftAdlarReddedilir() {
        assertFailsWith<IceAktarmaHatasi> {
            DepoIceAktarici(fs, hedef).aktar { o ->
                o.dosya(listOf("t1", "a.htm"), bayt("1"))
                o.dosya(listOf("T1", "A.htm"), bayt("2"))
            }
        }
        temiz()
    }

    @Test fun dosyaKlasorCakismasiReddedilir() {
        assertFailsWith<IceAktarmaHatasi> {
            DepoIceAktarici(fs, hedef).aktar { o ->
                o.dosya(listOf("t1"), bayt("dosya"))
                o.dosya(listOf("t1", "a.htm"), bayt("x"))
            }
        }
        assertFailsWith<IceAktarmaHatasi> {
            DepoIceAktarici(fs, hedef).aktar { o ->
                o.klasor(listOf("t1"))
                o.dosya(listOf("t1"), bayt("x"))
            }
        }
        temiz()
    }

    @Test fun zipYollariAyristirilir() {
        assertEquals(listOf("a", "b.htm"), DepoIceAktarici.parcalara("a/./b.htm"))
        assertEquals(listOf("a", "b"), DepoIceAktarici.parcalara("a\\b\\"))
        for (kotu in listOf("../x", "a/../../x", "/etc/passwd", "\\x", "C:/x")) {
            assertFailsWith<IceAktarmaHatasi>(kotu) { DepoIceAktarici.parcalara(kotu) }
        }
    }

    @Test fun gecersizAdReddedilir() {
        assertFailsWith<IceAktarmaHatasi> {
            DepoIceAktarici(fs, hedef).aktar { o -> o.dosya(listOf("a", ".."), bayt("x")) }
        }
        assertFailsWith<IceAktarmaHatasi> {
            DepoIceAktarici(fs, hedef).aktar { o -> o.dosya(listOf("a\u0000b"), bayt("x")) }
        }
        temiz()
    }

    @Test fun iptaldeGeciciAlanSilinir() {
        var sayac = 0
        val denetle = { if (++sayac > 3) throw CancellationException("iptal") }
        assertFailsWith<CancellationException> {
            DepoIceAktarici(fs, hedef, denetle = denetle).aktar { o ->
                repeat(10) { o.dosya(listOf("d$it"), bayt("x")) }
            }
        }
        temiz()
    }

    @Test fun kunyeYoksaYaDaBozuksaYayimlanmaz() {
        assertFailsWith<IceAktarmaHatasi> {
            DepoIceAktarici(fs, hedef).aktar { o -> o.dosya(listOf("t1", "a.htm"), bayt("x")) }
        }
        assertFailsWith<YerelKaynakHatasi> {
            DepoIceAktarici(fs, hedef).aktar { o -> o.dosya(listOf(YerelKaynaklar.KUNYE_DOSYASI), bayt("{bozuk")) }
        }
        temiz()
    }

    @Test fun kunyedekiTefsirKlasoruYoksaReddedilir() {
        assertFailsWith<IceAktarmaHatasi> {
            DepoIceAktarici(fs, hedef).aktar { o -> o.dosya(listOf(YerelKaynaklar.KUNYE_DOSYASI), bayt(kunye)) }
        }
        temiz()
    }

    @Test fun birdenCokKunyeReddedilir() {
        assertFailsWith<IceAktarmaHatasi> {
            DepoIceAktarici(fs, hedef).aktar { o ->
                o.dosya(listOf("a", YerelKaynaklar.KUNYE_DOSYASI), bayt(kunye))
                o.dosya(listOf("b", YerelKaynaklar.KUNYE_DOSYASI), bayt(kunye))
            }
        }
        temiz()
    }

    @Test fun varOlanHedefinUzerineYazilmaz() {
        fs.createDirectories(hedef)
        assertFailsWith<IceAktarmaHatasi> { DepoIceAktarici(fs, hedef).aktar { } }
        assertTrue(fs.list(ust).none { it.name.startsWith(DepoIceAktarici.GECICI_ON_EK) })
    }
}
