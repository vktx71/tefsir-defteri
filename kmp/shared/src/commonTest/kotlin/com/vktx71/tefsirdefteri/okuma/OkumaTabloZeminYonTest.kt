package com.vktx71.tefsirdefteri.okuma

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.OkumaSekmesi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Kritik okuma maddeleri: tablo (28), zemin rengi (29), yön (30), kaydırma konumu (34). */
class OkumaTabloZeminYonTest {
    // --- Madde 28 ---
    @Test fun tabloHucreleriAyriKalirVeBaslikKalindir() {
        val b = OkumaBicimleyici.donustur(
            "<p>Önce</p><table><thead><tr><th>Sure</th><th>Ayet</th></tr></thead><tbody><tr><td>Bakara</td><td>255</td></tr></tbody></table><p>Sonra</p>",
            "tr", false,
        )
        assertEquals(listOf(BlokTuru.PARAGRAF, BlokTuru.TABLO, BlokTuru.PARAGRAF), b.map { it.tur })
        val t = assertNotNull(b[1].tablo)
        assertEquals(2, t.satirlar.size)
        assertEquals(2, t.sutunSayisi)
        assertEquals(listOf("Bakara", "255"), t.satirlar[1].map { it.duzMetin })
        assertTrue(t.satirlar[0].all { it.baslik && it.parcalar.all { p -> p.kalin } })
        assertFalse("Bakara255" in b[1].duzMetin)
        assertEquals("Sure\tAyet\nBakara\t255", b[1].duzMetin)
    }

    @Test fun colspanVeRowspanIzgarayaYerlesir() {
        val html = "<table>" +
            "<tr><td rowspan=\"2\">A</td><td colspan=\"2\">B</td></tr>" +
            "<tr><td>C</td><td>D</td></tr>" +
            "<tr><td>E</td></tr>" +
            "</table>"
        val t = assertNotNull(OkumaBicimleyici.donustur(html, "tr", false).single().tablo)
        assertEquals(3, t.sutunSayisi)
        assertEquals(listOf(1, 2), t.satirlar[0].map { it.sutunAraligi })
        // İkinci satırın ilk yeri A'nın satır birleştirmesiyle kaplı
        assertTrue(t.satirlar[1][0].yerTutucu)
        assertEquals(listOf("", "C", "D"), t.satirlar[1].map { it.duzMetin })
        // Kısa satır boş hücreyle tamamlanır
        assertEquals(3, t.satirlar[2].sumOf { it.sutunAraligi })
        assertEquals("E", t.satirlar[2][0].duzMetin)
    }

    @Test fun asiriBirlestirmeSinirlanir() {
        val t = assertNotNull(OkumaBicimleyici.donustur("<table><tr><td colspan=\"100000\">x</td></tr></table>", "tr", false).single().tablo)
        assertEquals(OkumaBicimleyici.EN_COK_SUTUN_ARALIGI, t.sutunSayisi)
    }

    // --- Madde 29 ---
    @Test fun zeminRenkleriKorunur() {
        assertEquals(0xFF333333.toInt(), OkumaBicimleyici.zeminCoz("background-color: #333", ""))
        assertEquals(0xFF112233.toInt(), OkumaBicimleyici.zeminCoz("background: url(x) #112233 no-repeat", ""))
        assertEquals(0xFFFFFF00.toInt(), OkumaBicimleyici.zeminCoz("", "yellow"))
        assertNull(OkumaBicimleyici.zeminCoz("background: transparent", ""))
        val yari = assertNotNull(OkumaBicimleyici.zeminCoz("background-color: rgba(0,0,0,0.5)", ""))
        assertEquals(128, (yari ushr 24) and 0xFF)

        val b = OkumaBicimleyici.donustur(
            "<div style=\"background-color:#202020\"><span style=\"color:#ffffff\">beyaz yazı</span></div><p>düz <span style=\"background:#ffff00\">vurgu</span></p>",
            "tr", koyu = false,
        )
        assertEquals(0xFF202020.toInt(), b[0].zemin)
        // Açık temada koyu kutudaki beyaz yazı rengini korur (kutu kendi zemininde çizilir)
        assertEquals(0xFFFFFF, b[0].parcalar.single().renk)
        assertEquals(0xFFFFFF00.toInt(), b[1].parcalar.single { it.metin == "vurgu" }.zemin)
    }

    @Test fun acikTemadaZeminsizBeyazYaziTemaRenginiAlir() {
        val acik = OkumaBicimleyici.donustur("<p><span style=\"color:#fff\">görünmez olurdu</span></p>", "tr", koyu = false).single()
        assertNull(acik.parcalar.single().renk)
        val koyu = OkumaBicimleyici.donustur("<p><span style=\"color:#fff\">açık</span></p>", "tr", koyu = true).single()
        assertNotNull(koyu.parcalar.single().renk)
    }

    @Test fun tabloHucreZeminiKorunur() {
        val t = assertNotNull(OkumaBicimleyici.donustur("<table bgcolor=\"#eeeeee\"><tr><td style=\"background-color:#000080\">x</td><td>y</td></tr></table>", "tr", false).single().tablo)
        assertEquals(0xFF000080.toInt(), t.satirlar[0][0].zemin)
        assertEquals(0xFFEEEEEE.toInt(), t.satirlar[0][1].zemin)
    }

    // --- Madde 30 ---
    @Test fun ceviriYaziArapcaParagrafinYonunuBozmaz() {
        // Türkçe tefsirde tamamen Arapça ayet paragrafı: okunuş eklense de sağdan sola kalır
        val b = OkumaBicimleyici.donustur(
            "<p>Türkçe açıklama burada uzun uzun anlatılır ve devam eder.</p><p>بسم الله الرحمن الرحيم</p>",
            "tr", false,
        )
        assertTrue("(" in b[1].duzMetin, "okunuş eklenmeli: ${b[1].duzMetin}")
        assertTrue(b[1].sagdanSola)
        assertTrue(b[1].parcalar.any { it.ceviriYazi })
        assertFalse(b[0].sagdanSola)
    }

    @Test fun dirVeLangOznitelikleriUygulanir() {
        val b = OkumaBicimleyici.donustur(
            "<p dir=\"rtl\">Latin harfli ama sağdan sola</p><div lang=\"ar\">(1)</div><p dir=\"ltr\">بسم الله</p><p style=\"direction: rtl\">abc</p>",
            "tr", false, ceviriYazi = false,
        )
        assertEquals(listOf(true, true, false, true), b.map { it.sagdanSola })
        // lang="ar" içindeki her parça Arapça sayılır (Amiri ve ar yerel ayarı)
        assertTrue(b[1].parcalar.all { it.arapca })
        assertEquals(true, OkumaBicimleyici.yonCoz("RTL", ""))
        assertNull(OkumaBicimleyici.yonCoz("", "color: red"))
    }

    // --- Madde 34 ---
    @Test fun kaydirmaHafizasiSekmeBasinaKonumTutar() {
        val h = KaydirmaHafizasi(sinir = 2)
        val s1 = OkumaSekmesi(AyetRef(2, 255), "t1")
        val s2 = OkumaSekmesi(AyetRef(2, 256), "t1")
        val a1 = KaydirmaHafizasi.anahtar("p1", s1)
        val a2 = KaydirmaHafizasi.anahtar("p1", s2)
        assertFalse(a1 == KaydirmaHafizasi.anahtar("p2", s1))
        h.yaz(a1, KaydirmaHafizasi.Konum(12, 40))
        h.yaz(a2, KaydirmaHafizasi.Konum(3, 0))
        assertEquals(KaydirmaHafizasi.Konum(12, 40), h.oku(a1))
        assertEquals(KaydirmaHafizasi.Konum(0, 0), h.oku("yok"))
        // Sınır aşılınca en eski kullanılan düşer (a1 az önce okundu, a2 düşer)
        h.yaz("a3", KaydirmaHafizasi.Konum(1, 1))
        assertEquals(2, h.boyut)
        assertEquals(KaydirmaHafizasi.Konum(0, 0), h.oku(a2))
        assertEquals(KaydirmaHafizasi.Konum(12, 40), h.oku(a1))
        // Başa dönülünce kayıt silinir
        h.yaz(a1, KaydirmaHafizasi.Konum(0, 0))
        assertEquals(1, h.boyut)
    }
}
