package com.vktx71.tefsirdefteri.uygulama

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.DefterDeposu
import com.vktx71.tefsirdefteri.ui.defter.DefterModeli
import com.vktx71.tefsirdefteri.ui.defter.YonlendirmeDurumu
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Yönlendirme taraması eski ilerlemede takılı kalmaz; kapsam değişince sıfırlanır. */
class YonlendirmeTaramaDurumuTest {
    private val fs = FakeFileSystem()
    private val platform = SahtePlatform()

    private suspend fun model(k: UygulamaKapsayici): DefterModeli {
        val d = withContext(Dispatchers.Default) { DefterDeposu(fs, k.defterKoku()).olustur("Tarama") }
        return DefterModeli(k, d.yol).also { it.yukle() }
    }

    @Test fun taramaBitinceDurumBostaVeEskiIlerlemeYokSayilir() = runTest {
        val k = UygulamaKapsayici(fs, platform, backgroundScope)
        val m = model(k)
        m.yonlendirmeTaramasiIste()
        assertFalse(m.yonlendirme is YonlendirmeDurumu.Suruyor, "tarama bitti ama ilerleme kaldı: ${m.yonlendirme}")
        // Biten taramanın geç gelen bildirimi "16 ayetten 8" durumunu geri getirmez
        val eski = m.taramaKusagi
        m.taramaIlerlemesi(eski, 8, 16)
        m.taramaIlerlemesi(eski - 1, 8, 16)
        assertFalse(m.yonlendirme is YonlendirmeDurumu.Suruyor, "tarama bitti ama ilerleme kaldı: ${m.yonlendirme}")
    }

    @Test fun kapsamDegisinceTaramaYenilenirVeTakiliKalmaz() = runTest {
        val k = UygulamaKapsayici(fs, platform, backgroundScope)
        val m = model(k)
        m.yonlendirmeTaramasiIste()
        val ilk = m.taramaKusagi
        // Ayet çıkarılınca (kapsam daralır) tarama yeniden yapılır, eski ilerleme kalmaz
        m.taramaKapsamiDegisti()
        assertTrue(m.taramaKusagi > ilk, "kapsam değişince yeni tarama kuşağı başlamalı")
        assertFalse(m.yonlendirme is YonlendirmeDurumu.Suruyor)
        assertEquals(emptyList(), m.yonlendirmeSonuclari.orEmpty().filter { AyetRef(it.sure, it.ayet) !in m.defter!!.ayetler })
    }
}
