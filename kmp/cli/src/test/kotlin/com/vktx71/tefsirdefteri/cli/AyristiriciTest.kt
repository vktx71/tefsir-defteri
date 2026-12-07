package com.vktx71.tefsirdefteri.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AyristiriciTest {
    private fun calistir(vararg a: String): Argumanlar =
        assertIs<Ayristirilan.Calistir>(Ayristirici.ayristir(Tanimlar.KOK, a.toList())).argumanlar

    private fun hata(vararg a: String): KullanimHatasi =
        assertFailsWith<KullanimHatasi> { Ayristirici.ayristir(Tanimlar.KOK, a.toList()) }

    @Test fun yeniKomutBayraklariVeVarsayilanlar() {
        val a = calistir("new", "--name", "Fatiha", "--tafsirs=001-001,001-002", "--no-download")
        assertEquals(listOf("new"), a.yol)
        assertEquals("Fatiha", a.deger("--name"))
        assertEquals("001-001,001-002", a.deger("--tafsirs"))
        assertEquals("*", a.deger("--ayahs"))
        // Verilmezse ayardaki varsayılan gruplama kullanılır (Madde 70)
        assertNull(a.deger("--grouping"))
        assertEquals("auto", a.deger("--cover"))
        assertTrue(a.bayrak("--no-download"))
        assertFalse(a.verildiMi("--grouping"))
        assertNull(a.deger("--surah"))
    }

    @Test fun altKomutVeTekrarlananSecenek() {
        val a = calistir("crossref", "--project", "x", "--ignore", "a", "--ignore", "b", "--json")
        assertEquals(listOf("a", "b"), a.degerler("--ignore"))
        assertTrue(a.bayrak("--json"))
        val p = calistir("project", "add-ayahs", "--project", "x.tdp", "--ayahs", "2:1-5")
        assertEquals("project add-ayahs", p.komut)
        assertEquals("2:1-5", p.deger("--ayahs"))
    }

    @Test fun tekrarlanamayanSecenekteSonDegerGecer() {
        assertEquals("b", calistir("new", "--name", "a", "--name", "b").deger("--name"))
    }

    @Test fun konumsalArguman() {
        assertEquals("100", calistir("kaynak", "sil", "100").konum("id"))
        assertEquals("001-001,001-002", calistir("pin", "add", "001-001,001-002").konum("ids"))
    }

    @Test fun esAdlaKomut() {
        assertEquals(listOf("recent"), calistir("list").yol)
        assertEquals(listOf("recent"), calistir("liste", "--json").yol)
    }

    @Test fun eksikZorunluSecenek() {
        val h = hata("new", "--ayahs", "1")
        assertTrue("--name" in h.message!!, h.message)
        assertEquals(listOf("tefsir-defteri", "new"), h.komutYolu.map { it.ad })
        assertTrue("--project" in hata("export", "--format", "epub").message!!)
        assertTrue("id" in hata("kaynak", "sil").message!!)
    }

    @Test fun eksikDeger() {
        assertTrue("değer ister" in hata("new", "--name").message!!)
    }

    @Test fun bilinmeyenKomutVeSecenek() {
        assertTrue("Bilinmeyen komut" in hata("uydur").message!!)
        assertTrue("Bilinmeyen komut" in hata("project", "uydur").message!!)
        assertTrue("Tanınmayan seçenek: --uydur" in hata("recent", "--uydur").message!!)
        assertTrue("değer almaz" in hata("recent", "--json=1").message!!)
        assertTrue("Fazla argüman" in hata("recent", "fazla").message!!)
    }

    @Test fun gecersizSecim() {
        val h = hata("export", "--project", "x", "--format", "docx")
        assertTrue("docx" in h.message!! && "epub" in h.message!!, h.message)
        hata("export", "--project", "x", "--format", "pdf", "--pdf-theme", "gri")
        assertEquals("both", calistir("export", "--project", "x", "--format", "pdf", "--pdf-theme", "both").deger("--pdf-theme"))
        assertEquals("ikisi", calistir("export", "--project", "x", "--format", "pdf", "--pdf-tema", "ikisi").deger("--pdf-tema"))
    }

    @Test fun altKomutsuzProje() {
        assertTrue("Alt komut" in hata("project").message!!)
    }

    @Test fun yardimVeSurum() {
        assertIs<Ayristirilan.Yardim>(Ayristirici.ayristir(Tanimlar.KOK, emptyList()))
        val y = assertIs<Ayristirilan.Yardim>(Ayristirici.ayristir(Tanimlar.KOK, listOf("project", "info", "--help")))
        assertEquals(listOf("tefsir-defteri", "project", "info"), y.yol.map { it.ad })
        // Zorunlu seçenek eksik olsa da yardım gösterilir
        assertIs<Ayristirilan.Yardim>(Ayristirici.ayristir(Tanimlar.KOK, listOf("new", "-h")))
        assertIs<Ayristirilan.Surum>(Ayristirici.ayristir(Tanimlar.KOK, listOf("--version")))
        val metin = Ayristirici.yardimMetni(y.yol)
        assertTrue("Kullanım: tefsir-defteri project info --project PROJECT" in metin, metin)
        assertTrue("--json" in metin)
    }

    @Test fun uygulamaCikisKodlari() {
        val ortamYok = { error("ortam kurulmamalı") }
        val c = BellekCiktisi()
        assertEquals(2, CliUygulamasi(c, ortamYok).calistir(listOf("uydur")))
        assertTrue(c.hatalar.contains("HATA: Bilinmeyen komut"), c.hatalar)
        assertTrue(c.hatalar.contains("Kullanım: tefsir-defteri"), c.hatalar)

        val y = BellekCiktisi()
        assertEquals(0, CliUygulamasi(y, ortamYok).calistir(listOf("--help")))
        assertTrue("Komutlar:" in y.cikis && "crossref" in y.cikis && "export" in y.cikis, y.cikis)

        val e = BellekCiktisi()
        assertEquals(2, CliUygulamasi(e, ortamYok).calistir(listOf("export", "--format", "epub")))
        assertTrue("--project" in e.hatalar)
    }

    /** Carbon Kü-4: "pin --json" varsayılan alt komuta ("pin list --json") gider. */
    @Test fun varsayilanAltKomutaSecenekVerilebilir() {
        val a = calistir("pin", "--json")
        assertEquals(listOf("pin", "list"), a.yol)
        assertTrue(a.bayrak("--json"))
        assertEquals(listOf("pin", "list"), calistir("pin").yol)
        // Varsayılan alt komutu olmayan komutta eski hata sürer
        assertTrue("Önce komut" in hata("project", "--json").message.orEmpty())
    }

    /** Opus Ç6: "recent" tarihi kullanıcının saat dilimindedir. */
    @Test fun recentTarihiYerelSaatte() {
        val istanbul = java.time.ZoneId.of("Europe/Istanbul")
        assertEquals("2026-12-07", yerelTarih("2026-12-06T21:55:00Z", istanbul))
        assertEquals("2026-12-06", yerelTarih("2026-12-06T21:55:00Z", java.time.ZoneOffset.UTC))
        assertEquals("2026-12-07", yerelTarih("2026-12-06T21:55:00.123456Z", istanbul))
        assertEquals("bozuk-tari", yerelTarih("bozuk-tarih", istanbul))
    }
}
