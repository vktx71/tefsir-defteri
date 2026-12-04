package com.vktx71.tefsirdefteri.uygulama

import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** Madde 4: önbellek temizliği ve taşıması öncesinde süren indirmeler durdurulur. */
class IndirmeKaydiTest {
    private class SahteIndirme(var durmaGecikmesi: Long? = 100) : DurdurulabilirIndirme {
        override var suruyor = true
        var iptalIstendi = false
        override fun iptalEt() {
            iptalIstendi = true
        }
    }

    @Test fun surenIndirmeIptalEdilirVeBitmesiBeklenir() = runTest {
        val kayit = IndirmeKaydi()
        val i = SahteIndirme()
        kayit.basladi(i)
        launch {
            while (!i.iptalIstendi) delay(10)
            delay(200)
            i.suruyor = false
        }
        assertTrue(kayit.hepsiniDurdur(5.seconds))
        assertTrue(i.iptalIstendi)
        assertFalse(i.suruyor)
    }

    @Test fun durmayanIndirmedeSureDolarVeYanlisDoner() = runTest {
        val kayit = IndirmeKaydi()
        val i = SahteIndirme()
        kayit.basladi(i)
        assertFalse(kayit.hepsiniDurdur(1.seconds))
        assertTrue(kayit.surenVar)
    }

    @Test fun bitenIndirmeKayittanCikar() = runTest {
        val kayit = IndirmeKaydi()
        val i = SahteIndirme()
        kayit.basladi(i)
        kayit.bitti(i)
        assertFalse(kayit.surenVar)
        assertTrue(kayit.hepsiniDurdur(1.seconds))
        assertFalse(i.iptalIstendi)
    }
}
