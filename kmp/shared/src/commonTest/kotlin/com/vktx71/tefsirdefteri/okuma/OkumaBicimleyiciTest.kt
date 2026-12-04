package com.vktx71.tefsirdefteri.okuma

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class OkumaBicimleyiciTest {
    @Test fun paragraflarVeBicimAyrilir() {
        val b = OkumaBicimleyici.donustur("<p>Birinci <b>kalın</b> söz.</p><p><i>İkinci</i></p>", "tr", koyu = false)
        assertEquals(2, b.size)
        assertEquals("Birinci kalın söz.", b[0].duzMetin)
        assertTrue(b[0].parcalar.single { it.metin == "kalın" }.kalin)
        assertTrue(b[1].parcalar.single().egik)
        assertFalse(b[0].sagdanSola)
    }

    @Test fun arapcaParcaIsaretlenirVeCogunlukArapcaysaSagdanSola() {
        val karisik = OkumaBicimleyici.donustur("<p>Allah buyurdu: اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ ve devam etti uzun uzun.</p>", "tr", false).single()
        assertFalse(karisik.sagdanSola)
        assertTrue(karisik.parcalar.any { it.arapca && "اللَّهُ" in it.metin })
        val arapca = OkumaBicimleyici.donustur("<div>قوله تعالى: الحمد لله رب العالمين</div>", "ar", false).single()
        assertTrue(arapca.sagdanSola)
    }

    @Test fun latinMetindekiArapcayaCeviriYaziEklenir() {
        val b = OkumaBicimleyici.donustur("<p>Besmele: بسم الله denir ve okunur.</p>", "tr", false).single()
        // Arapça ibare yerinde kalır, ardına parantez içinde Latin okunuşu gelir
        assertTrue(b.parcalar.any { it.arapca && "بسم" in it.metin })
        // Harekesiz ibarede Python gibi harf adları verilir: "بسم (be, sin, mim)"
        assertTrue(Regex("بسم \\([^)]*\\p{IsLatin}[^)]*\\)").containsMatchIn(b.duzMetin), b.duzMetin)
        // Kapatılabilir; çoğunluğu Arapça metne hiç eklenmez
        val kapali = OkumaBicimleyici.donustur("<p>Besmele: بسم الله denir.</p>", "tr", false, ceviriYazi = false).single()
        assertFalse("(" in kapali.duzMetin)
        val arapca = OkumaBicimleyici.donustur("<p>قوله تعالى الحمد لله رب العالمين</p>", "ar", false).single()
        assertFalse("(" in arapca.duzMetin)
    }

    @Test fun harfsizBlokDilinYonunuAlir() {
        val b = OkumaBicimleyici.donustur("<p>(255)</p>", "ar", false).single()
        assertTrue(b.sagdanSola)
    }

    @Test fun betikVeStilAtilirSatirSonuKorunur() {
        val b = OkumaBicimleyici.donustur("<p>bir<br>iki</p><script>alert(1)</script><style>p{}</style>", "tr", false)
        assertEquals(1, b.size)
        assertEquals("bir\niki", b[0].duzMetin)
    }

    @Test fun baslikVeListeTurleri() {
        val b = OkumaBicimleyici.donustur("<h3>Başlık</h3><ul><li>madde</li></ul><blockquote>alıntı</blockquote>", "tr", false)
        assertEquals(listOf(BlokTuru.BASLIK, BlokTuru.LISTE, BlokTuru.ALINTI), b.map { it.tur })
    }

    @Test fun renkCozulurKoyuTemadaAcilir() {
        assertEquals(0x112233, OkumaBicimleyici.renkCoz("color: #123", ""))
        assertEquals(0x0A0B0C, OkumaBicimleyici.renkCoz("font-weight:bold; color: rgb(10, 11, 12)", ""))
        assertEquals(0xFF0000, OkumaBicimleyici.renkCoz("", "#ff0000"))
        val acik = OkumaBicimleyici.donustur("<p><span style=\"color:#000080\">lacivert</span></p>", "tr", koyu = false).single()
        assertEquals(0x000080, acik.parcalar.single().renk)
        val koyu = OkumaBicimleyici.donustur("<p><span style=\"color:#000080\">lacivert</span></p>", "tr", koyu = true).single()
        val r = assertNotNull(koyu.parcalar.single().renk)
        // Kontrast koruması koyu lacivert yazıyı koyu zeminde okunur hale getirir
        val parlaklik = ((r shr 16) and 0xFF) + ((r shr 8) and 0xFF) + (r and 0xFF)
        assertTrue(parlaklik > 0x80 * 3 / 2, "renk açılmadı: ${r.toString(16)}")
    }

    @Test fun bosBloklarAtilir() {
        assertTrue(OkumaBicimleyici.donustur("<p> </p><div>\n</div>", "tr", false).isEmpty())
    }
}
