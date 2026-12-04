package com.vktx71.tefsirdefteri.cekirdek

import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Dışa Aktar'daki "Güncel belgeler hazır" kararı. */
class GuncelBelgelerTest {
    private fun belge(ad: String, zaman: Long) =
        UretilenBelge("/d/exports/$ad".toPath(), UretilenBelgeler.bicimi(ad.toPath())!!, 1L, zaman)

    private val dakika = 60_000L

    @Test fun defterDegismediyseSonUretimBelgeleriDoner() {
        val t = 1_000_000_000L
        val belgeler = listOf(
            belge("kitap.pdf", t + 2 * dakika),
            belge("kitap.epub", t + dakika),
            belge("eski.html", t - 60 * dakika),
        )
        val guncel = UretilenBelgeler.guncelBelgeler(belgeler, defterDegisme = t)
        // Biçim sırasıyla (EPUB, PDF); değişiklikten önceki belge dışarıda
        assertEquals(listOf("kitap.epub", "kitap.pdf"), guncel.map { it.yol.name })
    }

    @Test fun defterSonradanDegistiyseBosDoner() {
        val belgeler = listOf(belge("kitap.epub", 5_000L))
        assertTrue(UretilenBelgeler.guncelBelgeler(belgeler, defterDegisme = 6_000L).isEmpty())
    }

    @Test fun eskiUretimlerSonUretimdenAyrilir() {
        val t = 1_000_000_000L
        val belgeler = listOf(belge("yeni.epub", t + 30 * dakika), belge("onceki.pdf", t + dakika))
        assertEquals(listOf("yeni.epub"), UretilenBelgeler.guncelBelgeler(belgeler, t).map { it.yol.name })
    }

    @Test fun zamanBilinmiyorsaYaDaBelgeYoksaBosDoner() {
        assertTrue(UretilenBelgeler.guncelBelgeler(listOf(belge("a.epub", 10L)), null).isEmpty())
        assertTrue(UretilenBelgeler.guncelBelgeler(emptyList(), 5L).isEmpty())
    }

    @Test fun defterZamaniIkiUygulamaninBiciminiCozer() {
        assertEquals(1_796_169_600_000L, UretilenBelgeler.zamanCoz("2026-12-02T00:00:00Z"))
        // Masaüstü (Python isoformat) biçimi
        assertEquals(1_796_169_600_123L, UretilenBelgeler.zamanCoz("2026-12-02T00:00:00.123456+00:00"))
        assertNull(UretilenBelgeler.zamanCoz(""))
        assertNull(UretilenBelgeler.zamanCoz("dün"))
    }

    @Test fun yalnizOkumaDurumuKaydiDegisiklikZamaniniKorur() {
        val fs = FakeFileSystem()
        var sayac = 0
        val depo = DefterDeposu(fs, "/defterler".toPath()) { "2026-12-02T00:00:${(sayac++).toString().padStart(2, '0')}Z" }
        val d = depo.olustur("Deneme", ayetler = listOf(AyetRef(2, 255)), tefsirler = listOf("001"))
        val ilk = d.defter.guncellenme

        val okuma = depo.kaydet(d, d.defter.copy(arayuzDurumu = ArayuzDurumu(acikDugumler = listOf("s/2"))))
        assertEquals(ilk, okuma.defter.guncellenme)
        // Önceki KMP anahtarı açılışta Python biçimine çevrilir (Madde 40)
        assertEquals(listOf("surah|2"), depo.ac(d.yol).defter.arayuzDurumu.acikDugumler)

        val icerik = depo.kaydet(okuma, okuma.defter.ayetEkle(listOf(AyetRef(2, 256))))
        assertNotEquals(ilk, icerik.defter.guncellenme)
    }
}
