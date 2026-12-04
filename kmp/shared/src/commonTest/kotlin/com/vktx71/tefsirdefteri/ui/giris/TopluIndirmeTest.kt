package com.vktx71.tefsirdefteri.ui.giris

import com.vktx71.tefsirdefteri.kaynak.KaynakKatalogu
import com.vktx71.tefsirdefteri.kaynak.KaynakTanimi
import com.vktx71.tefsirdefteri.kaynak.TefsirTanimi
import com.vktx71.tefsirdefteri.uygulama.SahtePlatform
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import kotlinx.coroutines.test.runTest
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Madde 62: projeden bağımsız toplu tefsir indirme. */
class TopluIndirmeTest {
    @Test fun tumKuranAyetleriVeAdaySuzme() {
        assertEquals(6236, TopluIndirmeModeli.TUM_AYETLER.size)
        val katalog = KaynakKatalogu(
            kaynaklar = mapOf(
                "001" to KaynakTanimi("001", "Açık", "tr"),
                "002" to KaynakTanimi("002", "Kapalı", "tr", etkin = false),
            ),
            tefsirler = mapOf(
                "001-002" to TefsirTanimi("001-002", "001", "002", "Taberi", yazar = "Taberî"),
                "001-001" to TefsirTanimi("001-001", "001", "001", "Beydavi"),
                "002-001" to TefsirTanimi("002-001", "002", "001", "Gizli"),
            ),
        )
        val adaylar = TopluIndirmeModeli.adaylar(katalog)
        // Devre dışı kaynağın tefsiri listelenmez; kaynak ve ada göre sıralı
        assertEquals(listOf("001-001", "001-002"), adaylar.map { it.kimlik })
        assertEquals(listOf("001-002"), TopluIndirmeModeli.suz(adaylar, "taberi").map { it.kimlik })
        assertEquals(adaylar, TopluIndirmeModeli.suz(adaylar, "  "))
    }

    @Test fun seciliYokkenBaslatmakIndirmez() = runTest {
        val k = UygulamaKapsayici(FakeFileSystem(), SahtePlatform(), backgroundScope)
        k.topluIndirme.baslat()
        assertEquals(false, k.topluIndirme.isi.suruyor)
        // 114 surenin hepsi, ilk ve son ayet dahil
        val ayetler = TopluIndirmeModeli.TUM_AYETLER
        assertEquals((1..114).toSet(), ayetler.map { it.sure }.toSet())
        assertTrue(ayetler.first().let { it.sure == 1 && it.ayet == 1 } && ayetler.last().let { it.sure == 114 && it.ayet == 6 })
    }
}
