package com.vktx71.tefsirdefteri.yonlendirme

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.IcerikOkuyucu
import com.vktx71.tefsirdefteri.cekirdek.OnbellekYoneticisi
import com.vktx71.tefsirdefteri.kaynak.KaynakKatalogu
import com.vktx71.tefsirdefteri.kaynak.KaynakTanimi
import com.vktx71.tefsirdefteri.kaynak.TefsirTanimi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class YonlendirmeTaramasiTest {
    private val katalog = KaynakKatalogu(
        kaynaklar = mapOf(
            "001" to KaynakTanimi(kimlik = "001", ad = "Tefsir Sitesi", dil = "tr", yonlendirmeKelimesi = "bkz:, için bak:"),
            "005" to KaynakTanimi(kimlik = "005", ad = "Altafsir", dil = "ar", yonlendirmeKelimesi = "انظر"),
            "006" to KaynakTanimi(kimlik = "006", ad = "Quran.com", dil = "ar", yonlendirmeKelimesi = ""),
        ),
        tefsirler = mapOf(
            "001-001" to TefsirTanimi("001-001", "001", "001", "Beydavi"),
            "001-002" to TefsirTanimi("001-002", "001", "002", "Celaleyn"),
            "005-001" to TefsirTanimi("005-001", "005", "1", "Arapça"),
            "006-169" to TefsirTanimi("006-169", "006", "169", "Kuran.com"),
        ),
    )

    /** (kaynak, kaynak tefsir, sure, ayet) -> html */
    private fun okuyucu(vararg kayit: Pair<String, String>): IcerikOkuyucu {
        val m = kayit.toMap()
        return IcerikOkuyucu { k, t, a -> m["$k/$t/${a.sure}:${a.ayet}"] }
    }

    @Test fun yalnizYonlendirmeOlanAyetlerTamIsaretlenirVeTopluYokSayilir() {
        // 1-6 birlikte tefsir edilmiş: 1-5 yalnız "bkz: 6", 6 asıl metin; 7 hem metin hem atıf
        val uzun = "Bu ayetlerde Allah kullarına rahmetini ve hidayetini anlatır. ".repeat(6)
        val kayitlar = (1..5).map { "001/001/2:$it" to "<p>Bu ayetin tefsiri için bkz: 6</p>" } +
            listOf("001/001/2:6" to "<p>$uzun</p>", "001/001/2:7" to "<p>$uzun bkz: 6</p>")
        val tarama = YonlendirmeTaramasi(okuyucu(*kayitlar.toTypedArray()), katalog)
        val defter = Defter().ayetEkle((1..7).map { AyetRef(2, it) }).tefsirEkle(listOf("001-001", "001-002"))
        val r = tarama.tara(defter)
        assertEquals((1..5).toList(), r.filter { it.tamYonlendirme }.map { it.ayet })
        assertFalse(r.single { it.ayet == 7 }.tamYonlendirme)

        val sonuc = defter.tamYonlendirmeleriYokSay(r)
        assertEquals(5, sonuc.yokSayilanlar.size)
        assertTrue((1..5).all { sonuc.defter.yokSayildiMi("001-001", 2, it) })
        // Hedef ve uzun içerikli ayet ile öteki tefsir etkilenmez
        assertFalse(sonuc.defter.yokSayildiMi("001-001", 2, 6))
        assertFalse(sonuc.defter.yokSayildiMi("001-001", 2, 7))
        assertFalse(sonuc.defter.yokSayildiMi("001-002", 2, 1))
        // İkinci çalıştırma bir şey yapmaz
        assertTrue(sonuc.defter.tamYonlendirmeleriYokSay(r).yokSayilanlar.isEmpty())
    }

    @Test fun hedefiDefterdeOlmayanYaDaSupheliTamYonlendirmeYokSayilmaz() {
        val tarama = YonlendirmeTaramasi(okuyucu(
            "001/001/2:1" to "<p>bkz: 9</p>",
            "001/001/2:2" to "<p>bkz: \"Kitap\" 9</p>",
            "001/001/2:3" to "<p>bkz: 4 ve bkz: 5</p>",
        ), katalog)
        val defter = Defter().ayetEkle((1..5).map { AyetRef(2, it) }).tefsirEkle(listOf("001-001"))
        val r = tarama.tara(defter)
        assertTrue(r.single { it.ayet == 1 }.tamYonlendirme)
        assertFalse(r.single { it.ayet == 2 }.tamYonlendirme, "şüpheli atıf")
        assertTrue(r.filter { it.ayet == 3 }.none { it.tamYonlendirme }, "iki ayrı hedef")
        val sonuc = defter.tamYonlendirmeleriYokSay(r)
        assertTrue(sonuc.yokSayilanlar.isEmpty())
        assertEquals(listOf(1), sonuc.atlananlar.map { it.ayet })
        assertEquals(defter, sonuc.defter)
    }

    @Test fun gondermeOncesiAciklamaCumlesiOlanAyetTamYonlendirmeSayilmaz() {
        val tarama = YonlendirmeTaramasi(okuyucu(
            "001/001/1:2" to "<p>Kandil kandil metni ve بِسْمِ عَرَبِيٌّ. Ayrıca bkz: 5.</p>",
            "001/001/1:3" to "<p>Hz. Peygamber bu ayetin tefsiri için bkz: 5.</p>",
            "001/001/1:5" to "<p>Asıl tefsir metni.</p>",
        ), katalog)
        val defter = Defter().ayetEkle(listOf(AyetRef(1, 2), AyetRef(1, 3), AyetRef(1, 5))).tefsirEkle(listOf("001-001"))
        val r = tarama.tara(defter)
        assertFalse(r.single { it.ayet == 2 }.tamYonlendirme)
        assertTrue(r.single { it.ayet == 3 }.tamYonlendirme, "kısaltma cümle sayılmaz")
        val sonuc = defter.tamYonlendirmeleriYokSay(r)
        assertFalse(sonuc.defter.yokSayildiMi("001-001", 1, 2))
        assertTrue(sonuc.defter.yokSayildiMi("001-001", 1, 3))
    }

    @Test fun hedefinTefsiriKaynaktaYoksaYonlendirmeYokSayilmaz() {
        val tarama = YonlendirmeTaramasi(okuyucu(
            "001/001/1:4" to "<p>bkz: 6</p>",
            "001/001/1:6" to OnbellekYoneticisi.BULUNAMADI_ISARETI,
        ), katalog)
        val defter = Defter().ayetEkle(listOf(AyetRef(1, 4), AyetRef(1, 6))).tefsirEkle(listOf("001-001"))
        val r = tarama.tara(defter)
        assertTrue(r.single().tamYonlendirme && r.single().hedefKaynaktaYok)
        val sonuc = defter.tamYonlendirmeleriYokSay(r)
        assertTrue(sonuc.yokSayilanlar.isEmpty())
        assertEquals(listOf(4), sonuc.atlananlar.map { it.ayet })
        // Hedef ekleme yolunda da yok sayılmaz
        assertTrue(Defter().ayetEkle(listOf(AyetRef(1, 4))).tefsirEkle(listOf("001-001"))
            .tamYonlendirmeleriYokSay(r, hedefleriEkle = true).yokSayilanlar.isEmpty())
    }

    @Test fun turkceAtiflarVeAraKelime() {
        val r = YonlendirmeTaramasi.atiflariBul("Bu ayet için bkz: 5 ve ayrıca bkz. Ayet: 7", "bkz:")
        assertEquals(listOf(5, 7), r.map { it.hedefAyet })
        assertTrue(r.all { it.sebep == null })
        assertEquals("Bu ayet için bkz: 5 ve ayrıca bkz. Ayet: 7", r[0].parca)
    }

    @Test fun arapcaAtifVeKitapKunyesi() {
        val r = YonlendirmeTaramasi.atiflariBul("انظر 12 وانظر \"الدر المنثور\" 2/ 257", "انظر")
        assertEquals(listOf(12, 2), r.map { it.hedefAyet })
        assertNull(r[0].sebep)
        assertEquals(SupheSebebi.KITAP_ADI, r[1].sebep)
    }

    @Test fun dipnotVeCiltSayfaSupheli() {
        val d = YonlendirmeTaramasi.atiflariBul("metin [[bkz: 9 kitap]] son", "bkz:")
        assertEquals(SupheSebebi.DIPNOT, d.single().sebep)
        val c = YonlendirmeTaramasi.atiflariBul("bkz: 3/ 41", "bkz:")
        assertEquals(SupheSebebi.CILT_SAYFA, c.single().sebep)
        assertEquals("cilt_sayfa", c.single().sebep!!.kod)
    }

    @Test fun arapcaHintRakamlariSayiSayilir() {
        assertEquals(12, YonlendirmeTaramasi.atiflariBul("انظر ١٢", "انظر").single().hedefAyet)
    }

    @Test fun yalnizNoktalamaKelimeReddedilir() {
        assertTrue(YonlendirmeTaramasi.atiflariBul("a: 5 b. 6", ":").isEmpty())
        assertTrue(YonlendirmeTaramasi.atiflariBul("a: 5", " . ").isEmpty())
    }

    @Test fun kelimeAyristirma() {
        assertEquals(listOf("bkz:", "için bak:"), YonlendirmeTaramasi.kelimeleriAyristir(" bkz:, için bak:, BKZ:,, "))
        assertTrue(YonlendirmeTaramasi.kelimeleriAyristir(null).isEmpty())
    }

    @Test fun duzMetinBeautifulSoupGibi() {
        assertEquals(
            "bir bkz : 5 iki",
            YonlendirmeTaramasi.duzMetin("<html><head><title>Baslik bkz: 4</title></head><body><p>bir <b>bkz</b>: 5</p><p>iki</p></body></html>"),
        )
    }

    @Test fun taramaKendineAtifGecersizAyetVeKimlik() {
        // Fatiha 7 ayet: kendine atıf (2) ve 9 atlanır; 5'e iki atıf #1, #2
        val tarama = YonlendirmeTaramasi(
            okuyucu("001/001/1:2" to "<p>bkz: 2, bkz: 5, bkz: 9 ve yine bkz: 5</p>"),
            katalog,
        )
        val r = tarama.tara(listOf(AyetRef(1, 2), AyetRef(1, 5)), listOf("001-001"))
        assertEquals(listOf("001-001/1:2->5#1", "001-001/1:2->5#2"), r.map { it.kimlik })
        assertEquals(listOf(1, 2), r.map { it.sira })
        assertTrue(r.all { it.defterdeMi })
        assertEquals("Beydavi", r[0].tefsirAdi)
        assertEquals(AyetRef(1, 5), r[0].yonlendirme().hedef)
    }

    @Test fun ayniKonumIkiKelimeyleBirKez() {
        val tarama = YonlendirmeTaramasi(okuyucu("001/001/2:1" to "<p>bkz: 5</p>"), katalog)
        val r = tarama.tara(listOf(AyetRef(2, 1)), listOf("001-001"), defterKelimeleri = mapOf("001" to "bkz:, bkz"))
        assertEquals(1, r.size)
        assertFalse(r[0].defterdeMi)
    }

    @Test fun bulunamadiIsaretiVeYokSayilanTaranmaz() {
        val tarama = YonlendirmeTaramasi(
            okuyucu(
                "001/001/2:1" to OnbellekYoneticisi.BULUNAMADI_ISARETI,
                "001/002/2:1" to "<p>bkz: 4</p>",
            ),
            katalog,
        )
        val defter = Defter(ayetler = listOf(AyetRef(2, 1)), tefsirler = listOf("001-001", "001-002"), tefsirSirasi = listOf("001-001", "001-002"))
        assertEquals(1, tarama.tara(defter).size)
        assertTrue(tarama.tara(defter.yokSay("001-002", 2, listOf(1))).isEmpty())
    }

    @Test fun genisletilmemisTarama() {
        val uzun = "<p>" + "uzun metin ".repeat(10) + "</p>"
        val tarama = YonlendirmeTaramasi(
            okuyucu(
                "001/001/2:1" to uzun + "<p>bkz: 4</p>",
                "001/001/2:2" to "<p>bkz 3</p>",
                "001/001/2:3" to uzun + "<p>Bakınız 7</p>",
            ),
            katalog,
        )
        val ayetler = listOf(AyetRef(2, 1), AyetRef(2, 2), AyetRef(2, 3))
        val kelime = mapOf("001" to "bkz:,Bakınız")
        val dar = tarama.tara(ayetler, listOf("001-001"), kelime, genisTarama = false, enUzunKisaIcerik = 40)
        // Uzun ama kelime geçen içerikler taranır
        assertEquals(listOf(4, 3, 7), dar.map { it.hedefAyet })
        val dar2 = tarama.tara(ayetler, listOf("001-001"), mapOf("001" to "bkz:"), genisTarama = false, enUzunKisaIcerik = 40)
        assertEquals(listOf(4, 3), dar2.map { it.hedefAyet })
    }

    @Test fun anahtarOnceligi() {
        val icerik = okuyucu("001/001/2:1" to "<p>bkz: 4 ve bak 6</p>")
        val uyg = YonlendirmeTaramasi(icerik, katalog, uygulamaKelimeleri = mapOf("001" to "bak"))
        val ayet = listOf(AyetRef(2, 1))
        // Kaynak varsayılanı
        assertEquals(listOf(4), YonlendirmeTaramasi(icerik, katalog).tara(ayet, listOf("001-001")).map { it.hedefAyet })
        // Uygulama ayarı kaynağı ezer
        assertEquals(listOf(6), uyg.tara(ayet, listOf("001-001")).map { it.hedefAyet })
        // Defter ayarı ikisini de ezer; boş metin "taranmaz"
        assertEquals(listOf(4), uyg.tara(ayet, listOf("001-001"), mapOf("001" to "bkz:")).map { it.hedefAyet })
        assertTrue(uyg.tara(ayet, listOf("001-001"), mapOf("001" to "")).isEmpty())

        val k = uyg.kaynakKelimeleri(listOf("001-001", "001-002", "005-001"), mapOf("001" to "x"))
        assertEquals(listOf("001", "005"), k.keys.toList())
        assertEquals("x", k["001"]!!.kelime)
        assertEquals("bak", k["001"]!!.varsayilan)
        assertEquals("انظر", k["005"]!!.kelime)
    }

    @Test fun ilerlemeBildirilir() {
        val adimlar = mutableListOf<Pair<Int, Int>>()
        YonlendirmeTaramasi(okuyucu(), katalog).tara(
            listOf(AyetRef(1, 1), AyetRef(1, 2)), listOf("001-001", "bilinmeyen"), ilerleme = { a, b -> adimlar += a to b },
        )
        assertEquals(listOf(0 to 2, 1 to 2, 2 to 2), adimlar)
    }
}
