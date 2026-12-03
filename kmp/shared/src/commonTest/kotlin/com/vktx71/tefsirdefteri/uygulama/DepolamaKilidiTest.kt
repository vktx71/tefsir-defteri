package com.vktx71.tefsirdefteri.uygulama

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DepolamaKilidiTest {
    /** O01: taşıma başlamış yazının bitmesini bekler, sonra gelen yazı taşıma bitene kadar bekler. */
    @Test fun ozelIsPaylasimliIsleriBekletirVeBekler() = runTest {
        val kilit = DepolamaKilidi()
        val olaylar = mutableListOf<String>()
        val yaziKapisi = CompletableDeferred<Unit>()
        val tasimaKapisi = CompletableDeferred<Unit>()

        val yazi1 = launch { kilit.paylasimli { olaylar += "yazi1-basladi"; yaziKapisi.await(); olaylar += "yazi1-bitti" } }
        testScheduler.advanceUntilIdle()
        val tasima = launch { kilit.ozel { olaylar += "tasima-basladi"; tasimaKapisi.await(); olaylar += "tasima-bitti" } }
        testScheduler.advanceUntilIdle()
        assertTrue(kilit.ozelSuruyor.value)
        val yazi2 = launch { kilit.paylasimli { olaylar += "yazi2" } }
        testScheduler.advanceUntilIdle()
        // Taşıma başlamış yazıyı bekliyor; yeni yazı kuyrukta
        assertEquals(listOf("yazi1-basladi"), olaylar)

        yaziKapisi.complete(Unit)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("yazi1-basladi", "yazi1-bitti", "tasima-basladi"), olaylar)

        tasimaKapisi.complete(Unit)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("yazi1-basladi", "yazi1-bitti", "tasima-basladi", "tasima-bitti", "yazi2"), olaylar)
        assertFalse(kilit.ozelSuruyor.value)
        listOf(yazi1, tasima, yazi2).forEach { it.join() }
    }

    @Test fun paylasimliIslerBirbiriniBeklemez() = runTest {
        val kilit = DepolamaKilidi()
        val kapi = CompletableDeferred<Unit>()
        val a = async { kilit.paylasimli { kapi.await(); 1 } }
        val b = async { kilit.paylasimli { 2 } }
        testScheduler.advanceUntilIdle()
        assertTrue(b.isCompleted)
        kapi.complete(Unit)
        assertEquals(1, a.await())
    }

    /** İç içe çağrı (taşıma içinden ayar kaydı, üretim içinden defter okuma) kilitlenmez. */
    @Test fun icIceCagriKilitlenmez() = runTest {
        val kilit = DepolamaKilidi()
        assertEquals(3, kilit.paylasimli { kilit.paylasimli { 3 } })
        assertEquals(4, kilit.ozel { kilit.paylasimli { 4 } })
    }

    @Test fun iptalEdilenIsKilidiBirakir() = runTest {
        val kilit = DepolamaKilidi()
        val is_ = launch { kilit.paylasimli { CompletableDeferred<Unit>().await() } }
        testScheduler.advanceUntilIdle()
        is_.cancel()
        testScheduler.advanceUntilIdle()
        assertEquals(5, kilit.ozel { 5 })
    }
}
