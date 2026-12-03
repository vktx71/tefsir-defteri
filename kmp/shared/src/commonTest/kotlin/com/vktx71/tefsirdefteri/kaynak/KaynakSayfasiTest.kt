package com.vktx71.tefsirdefteri.kaynak

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Ağaçtaki "Kaynak sayfayı tarayıcıda aç" adresi (masaüstü _get_source_url). */
class KaynakSayfasiTest {
    private fun kaynak(tur: KaynakTuru, vararg alan: Pair<String, String>) = KaynakTanimi(
        kimlik = "001", ad = "Deneme", dil = "ar", tur = tur,
        adresKalibi = alan.toMap()["kalip"],
        adresSablonu = alan.toMap()["sablon"],
        sayfaAdresKalibi = alan.toMap()["sayfa"],
        kitapAdlari = mapOf("7" to "taberi"),
    )

    @Test fun adresKalipliKaynakAyetSayfasiniKurar() {
        val k = kaynak(KaynakTuru.HTML, "kalip" to "https://ornek.org/t/{tefsir_no}/{sure_no:03d}/{ayet_no}")
        assertEquals("https://ornek.org/t/7/002/255", TefsirIndirici.kaynakSayfasi(k, "7", 2, 255))
    }

    @Test fun diyanetSureSayfasinaGider() {
        assertEquals("https://kuran.diyanet.gov.tr/tefsir/sure/2", TefsirIndirici.kaynakSayfasi(kaynak(KaynakTuru.DIYANET), "1", 2, 255))
    }

    @Test fun bolumluJsonKitapSayfasiniAcar() {
        val k = kaynak(KaynakTuru.BOLUMLU_JSON, "kalip" to "https://api.ornek.org/{tefsir_no}.json", "sayfa" to "https://ornek.org/kitap/{tefsir_no}")
        assertEquals("https://ornek.org/kitap/taberi", TefsirIndirici.kaynakSayfasi(k, "7", 2, 255))
    }

    @Test fun sayfaTabanliKaynakSureAdiniKullanir() {
        val k = kaynak(KaynakTuru.SAYFA, "sablon" to "https://tahavi.com/{slug}/")
        val adres = TefsirIndirici.kaynakSayfasi(k, "1", 1, 1)
        assertEquals(true, adres?.startsWith("https://tahavi.com/"))
        assertEquals(false, adres?.contains("{slug}"))
    }

    @Test fun yerelTanimsizVeWebOlmayanAdresAcilmaz() {
        assertNull(TefsirIndirici.kaynakSayfasi(kaynak(KaynakTuru.YEREL), "1", 2, 255))
        assertNull(TefsirIndirici.kaynakSayfasi(kaynak(KaynakTuru.HTML), "1", 2, 255))
        assertNull(TefsirIndirici.kaynakSayfasi(kaynak(KaynakTuru.HTML, "kalip" to "file:///etc/{sure_no}"), "1", 2, 255))
        assertNull(TefsirIndirici.kaynakSayfasi(kaynak(KaynakTuru.HTML, "kalip" to "https://x/{bilinmeyen}"), "1", 2, 255))
    }
}
