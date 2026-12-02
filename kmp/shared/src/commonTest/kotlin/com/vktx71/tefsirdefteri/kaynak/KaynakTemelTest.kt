package com.vktx71.tefsirdefteri.kaynak

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class SablonTest {
    @Test fun sifirDolguluVeBicimsizAlanlar() {
        val k = "http://x.com/T{tefsir_no:03d}/{sure_no:03d}/{ayet_no:03d}.htm"
        assertEquals("http://x.com/T005/002/255.htm", Sablon.doldur(k, mapOf("tefsir_no" to 5, "sure_no" to 2, "ayet_no" to 255)))
        assertEquals("https://t.app/ibn-kathir/2/5", Sablon.doldur("https://t.app/{tefsir_no}/{sure_no}/{ayet_no}", mapOf("tefsir_no" to "ibn-kathir", "sure_no" to 2, "ayet_no" to 5)))
        // Biçimsiz metin değer olduğu gibi kalır (Python str.format)
        assertEquals("/data/014/", Sablon.doldur("/data/{tefsir_no}/", mapOf("tefsir_no" to "014")))
    }

    @Test fun bilinmeyenYerTutucuHata() {
        assertFailsWith<Sablon.SablonHatasi> { Sablon.doldur("{yok}", emptyMap()) }
    }
}

class KodlamaTest {
    private fun bayt(vararg b: Int) = ByteArray(b.size) { b[it].toByte() }

    @Test fun gecerliUtf8OncelikliDir() {
        assertEquals("utf-8", Kodlama.tani("Şükür ve ﷲ".encodeToByteArray()))
    }

    @Test fun windows1254TurkceHarflerleTaninir() {
        // "şeyh ğ" windows-1254: ş=0xFE, ğ=0xF0
        val b = bayt(0xFE, 'e'.code, 'y'.code, 'h'.code, ' '.code, 0xF0)
        assertEquals("windows-1254", Kodlama.tani(b))
        assertEquals("şeyh ğ", Kodlama.coz(b, "windows-1254"))
    }

    @Test fun windows1256ArapcaCozulur() {
        // "قال" windows-1256: ق=0xDE, ا=0xC7, ل=0xE1
        assertEquals("قال", Kodlama.coz(bayt(0xDE, 0xC7, 0xE1), "windows-1256"))
    }

    @Test fun tanimsizBaytKatiCozumdeReddedilirDegistirmedeKorunur() {
        // 0x81 windows-1254'te tanımsız
        assertNull(Kodlama.katiCoz(bayt(0x81), "windows-1254"))
        assertEquals("�", Kodlama.coz(bayt(0x81), "windows-1254"))
        assertNull(Kodlama.katiCoz(bayt(0xC3, 0x28), "utf-8"))
    }

    @Test fun turkceHarfYoksaUtf8Doner() {
        assertEquals("utf-8", Kodlama.tani(bayt(0xE9, 0x41)))
    }

    @Test fun adlarDenetlenir() {
        assertTrue(Kodlama.destekleniyor("CP1254"))
        assertTrue(Kodlama.destekleniyor("latin-1"))
        assertFalse(Kodlama.destekleniyor("ebcdic"))
    }
}

class AgKorumasiTest {
    private val izin = listOf("tefsirsitesi.com")

    @Test fun semaPortVeAlanDenetlenir() {
        assertFailsWith<AgEngeli> { AgKorumasi.denetle("ftp://tefsirsitesi.com/a", izin) }
        assertFailsWith<AgEngeli> { AgKorumasi.denetle("http://tefsirsitesi.com:8080/a", izin) }
        assertFailsWith<AgEngeli> { AgKorumasi.denetle("http://kotu.com/a", izin) }
        assertFailsWith<AgEngeli> { AgKorumasi.denetle("http://tefsirsitesi.com.kotu.com/a", izin) }
        AgKorumasi.denetle("http://www.tefsirsitesi.com:80/a", izin)
        AgKorumasi.denetle("https://www.tefsirsitesi.com/a", izin)
    }

    @Test fun yerelIpAdresleriReddedilir() {
        for (a in listOf("127.0.0.1", "10.1.2.3", "192.168.1.1", "172.20.0.1", "169.254.169.254", "0.0.0.0", "100.64.0.1", "[::1]", "[fe80::1]", "[fd00::1]", "[::ffff:127.0.0.1]")) {
            assertFailsWith<AgEngeli>(a) { AgKorumasi.denetle("http://$a/x", emptyList()) }
        }
        AgKorumasi.denetle("http://8.8.8.8/x", emptyList())
        AgKorumasi.denetle("http://[2606:4700::1111]/x", emptyList())
    }

    @Test fun izinliAdKaliptanCikarilir() {
        assertEquals(listOf("www.tefsirsitesi.com"), AgKorumasi.izinliAdlar("http://www.tefsirsitesi.com/Veri/T{tefsir_no:03d}/x.htm"))
        assertEquals(emptyList(), AgKorumasi.izinliAdlar(null))
    }

    private class Sahte(val yanitlar: Map<String, HttpYaniti>) : HttpIstemcisi {
        val istekler = mutableListOf<String>()
        override suspend fun getir(adres: String, enCokBayt: Long, sslDogrula: Boolean): HttpYaniti {
            istekler += adres
            return yanitlar[adres] ?: HttpYaniti(404, ByteArray(0))
        }
    }

    private val genelDns: suspend (String) -> List<ByteArray>? = { listOf(byteArrayOf(93, -72, -40, 34)) }

    @Test fun yonlendirmeHerAdimdaDenetlenir() = runTest {
        val h = Sahte(mapOf(
            "https://a.com/x" to HttpYaniti(302, ByteArray(0), konum = "/y"),
            "https://a.com/y" to HttpYaniti(200, "tamam".encodeToByteArray()),
        ))
        val s = GuvenliIstemci(h, genelDns).getir("https://a.com/x", listOf("a.com"))
        assertEquals("tamam", s.yanit.govde.decodeToString())
        assertEquals("https://a.com/y", s.sonAdres)

        val kotu = Sahte(mapOf("https://a.com/x" to HttpYaniti(302, ByteArray(0), konum = "http://169.254.169.254/latest")))
        assertFailsWith<AgEngeli> { GuvenliIstemci(kotu, genelDns).getir("https://a.com/x", emptyList()) }
    }

    @Test fun yerelAdreseCozulenAdReddedilir() = runTest {
        val h = Sahte(emptyMap())
        assertFailsWith<AgEngeli> { GuvenliIstemci(h, { listOf(byteArrayOf(10, 0, 0, 1)) }).getir("https://a.com/x", emptyList()) }
        assertTrue(h.istekler.isEmpty())
    }

    @Test fun cozulemeyenAdAgHatasidirGuvenlikEngeliDegil() = runTest {
        val h = Sahte(emptyMap())
        val e = assertFailsWith<AgHatasi> { GuvenliIstemci(h, { null }).getir("https://a.com/x", emptyList()) }
        assertTrue(e.message!!.contains("a.com"))
        assertTrue(h.istekler.isEmpty())
    }

    @Test fun nat64OnekiGomuluIpv4IleDenetlenir() {
        fun nat64(a: Int, b: Int, c: Int, d: Int) = ByteArray(16).also {
            it[1] = 0x64; it[2] = 0xFF.toByte(); it[3] = 0x9B.toByte()
            it[12] = a.toByte(); it[13] = b.toByte(); it[14] = c.toByte(); it[15] = d.toByte()
        }
        assertTrue(IpAdresi.genelMi(nat64(93, 184, 216, 34)))
        assertFalse(IpAdresi.genelMi(nat64(10, 0, 0, 1)))
        assertFalse(IpAdresi.genelMi(nat64(127, 0, 0, 1)))
    }

    @Test fun agHatasiCevirisiGercekSebebiKorur() {
        val yok = AgHataCevirici.cevir(Exception("x"), HamAgIstisnasi.SSL, internetVar = false)
        assertEquals(AgHatasiTuru.BAGLANTI_YOK, yok.tur)
        val ssl = AgHataCevirici.cevir(Exception("Handshake failed"), HamAgIstisnasi.SSL, internetVar = true)
        assertEquals(AgHatasiTuru.GUVENLI_BAGLANTI, ssl.tur)
        assertEquals("Handshake failed", ssl.message)
        val ad = AgHataCevirici.cevir(Exception("Unable to resolve host"), HamAgIstisnasi.AD_COZULEMEDI, internetVar = true)
        assertEquals(AgHatasiTuru.SUNUCUYA_ULASILAMADI, ad.tur)
        val acik = AgHataCevirici.cevir(Exception("CLEARTEXT"), HamAgIstisnasi.SIFRESIZ_ENGELLI, internetVar = true)
        assertTrue(acik.message!!.contains("CLEARTEXT"))
    }

    @Test fun cokYonlendirmeVeBuyukYanitReddedilir() = runTest {
        val dongu = Sahte(mapOf("https://a.com/x" to HttpYaniti(301, ByteArray(0), konum = "https://a.com/x")))
        assertFailsWith<AgEngeli> { GuvenliIstemci(dongu, genelDns).getir("https://a.com/x", emptyList()) }
        assertEquals(AgKorumasi.EN_COK_YONLENDIRME + 1, dongu.istekler.size)
        val buyuk = Sahte(mapOf("https://a.com/x" to HttpYaniti(200, ByteArray(11))))
        assertFailsWith<AgEngeli> { GuvenliIstemci(buyuk, genelDns, enCokBayt = 10).getir("https://a.com/x", emptyList()) }
    }
}

class AyetBolucuTest {
    @Test fun ayetBasliklarinaGoreBoler() {
        val html = "<p>Giriş</p><h3>1. Ayet</h3><p>bir</p><h3>2-3. Âyet</h3><p>iki üç</p><h3>4. Ayet</h3><p>dört</p>"
        val b = AyetBolucu.sureyiBol(html)!!
        assertEquals(setOf(1, 2, 3, 4), b.keys)
        assertTrue(b.getValue(1).startsWith(AyetBolucu.BOLUM_ISARETI + "<p>Giriş</p><h3>1. Ayet"))
        assertEquals(b[2], b[3])
        assertTrue("dört" in b.getValue(4) && "bir" !in b.getValue(4))
    }

    @Test fun bolunmusBolumYenidenBolunmez() {
        val b = AyetBolucu.sureyiBol("<h3>1. Ayet</h3>a<h3>2. Ayet</h3>b")!!
        assertNull(AyetBolucu.sureyiBol(b.getValue(1)))
    }

    @Test fun yazimHatasiBolumBasiylaDuzeltilir() {
        // 3. ayet başlığı "31. Ayet" yazılmış; metin "3." ile başlıyor
        val html = "<h3>1. Ayet</h3><p>1. bir</p><h3>2. Ayet</h3><p>2. iki</p><h3>31. Ayet</h3><p>3. üç</p>"
        assertEquals(setOf(1, 2, 3), AyetBolucu.sureyiBol(html)!!.keys)
    }

    @Test fun numaraliParagrafZinciriYedekStratejidir() {
        val html = "<p>1. özet</p><p>2. özet</p><p>Giriş</p><p>1. Hamd</p><p>a</p><p>2. Rab</p><p>3. Rahman</p><p>4, Malik</p><p>5. Sana</p>"
        val b = AyetBolucu.sureyiBol(html)!!
        assertEquals(setOf(1, 2, 3, 4, 5), b.keys)
        assertTrue("Hamd" in b.getValue(1))
        // Kısa zincir (giriş özeti) ayet sayılmaz
        assertNull(AyetBolucu.sureyiBol("<p>1. a</p><p>2. b</p>"))
    }

    @Test fun tekIsaretliIcerikBolunmez() {
        assertNull(AyetBolucu.sureyiBol("<h3>5. Ayet</h3><p>metin</p>"))
    }
}

class KaynakKataloguTest {
    private val kaynaklar = """{"001": {"id": "001", "name": "Tefsir Sitesi", "url_pattern": "http://x/{tefsir_no:03d}", "language": "tr",
        "requires_iframe_extraction": true, "iframe_name": "SolTefsir", "request_delay": [3, 7], "enabled": true, "cross_ref_keyword": "bkz:, için bak:"},
        "008": {"id": "008", "name": "TK", "source_type": "section_json", "book_slugs": {"14": "besairul-kuran"}, "language": "tr", "meal_only_is_empty": true, "enabled": false}}"""
    private val tefsirler = """{"001-001": {"id": "001-001", "source_id": "001", "source_tefsir_id": "001", "name": "Beydavi", "author": "Kadi", "itikad": "Eş'ari", "amel": "Şafii", "language": "tr", "complete": true},
        "008-014": {"id": "008-014", "source_id": "008", "source_tefsir_id": "14", "name": "Besair", "language": "tr", "complete": false}}"""

    @Test fun alanlarMasaustuAdlariylaOkunur() {
        val k = KaynakKatalogu.coz(kaynaklar, tefsirler)
        val s = k.kaynak("001")!!
        assertEquals(KaynakTuru.HTML, s.tur)
        assertTrue(s.iframeGerekli)
        assertEquals("SolTefsir", s.iframeAdi)
        assertEquals(3.0 to 7.0, s.beklemeAraligi)
        assertEquals("bkz:, için bak:", s.yonlendirmeKelimesi)
        val b = k.kaynak("008")!!
        assertEquals(KaynakTuru.BOLUMLU_JSON, b.tur)
        assertEquals("besairul-kuran", b.kitapAdlari["14"])
        assertTrue(b.yalnizMealBostur)
        assertEquals("14", k.tefsir("008-014")!!.kaynakTefsirKimligi)
        assertEquals(false, k.tefsir("008-014")!!.tam)
    }

    @Test fun devreDisiKaynaginEserleriListelenmez() {
        val k = KaynakKatalogu.coz(kaynaklar, tefsirler)
        assertEquals(listOf("001-001"), k.tefsirleriListele().map { it.kimlik })
        assertEquals(listOf("tr"), k.diller())
        assertEquals(1, k.kaynagiCikar("001").kaynaklar.size)
        assertTrue(k.kaynagiCikar("001").tefsirler.keys.none { it.startsWith("001") })
    }
}
