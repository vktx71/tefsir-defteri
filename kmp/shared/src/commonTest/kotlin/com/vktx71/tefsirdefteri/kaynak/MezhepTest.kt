package com.vktx71.tefsirdefteri.kaynak

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MezhepTest {
    @Test
    fun ehliSunnetAyrimi() {
        val t = TefsirTanimi("x", "001", "1", "Ad", itikad = "Maturidi", amel = "Hanefi")
        assertTrue(t.mezhepVar); assertFalse(t.ehliSunnetDisi)
        assertTrue(t.copy(itikad = "Mutezile").ehliSunnetDisi)
        assertFalse(t.copy(itikad = "", amel = "").mezhepVar)
    }
}
