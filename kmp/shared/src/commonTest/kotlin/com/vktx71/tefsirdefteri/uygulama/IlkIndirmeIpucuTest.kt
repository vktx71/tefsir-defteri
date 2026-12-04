package com.vktx71.tefsirdefteri.uygulama

import com.vktx71.tefsirdefteri.ui.defter.DefterModeli
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Madde 25: oturumdaki ilk arka plan indirmesinde ipucu bir kez gösterilir (defterler arasında da). */
class IlkIndirmeIpucuTest {
    @Test fun ipucuOturumdaBirKezVerilir() = runTest {
        val k = UygulamaKapsayici(FakeFileSystem(), SahtePlatform(), backgroundScope)
        val a = DefterModeli(k, "/defterler/a.tdp".toPath())
        val b = DefterModeli(k, "/defterler/b.tdp".toPath())
        assertTrue(a.ilkIndirmeIpucunuAl())
        assertFalse(a.ilkIndirmeIpucunuAl())
        assertFalse(b.ilkIndirmeIpucunuAl())
    }
}
