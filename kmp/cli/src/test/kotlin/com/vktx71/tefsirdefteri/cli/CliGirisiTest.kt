package com.vktx71.tefsirdefteri.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Madde 60: masaüstü girişinden komut satırına geçiş. */
class CliGirisiTest {
    @Test fun altKomutVeCliBayragiCliyeGider() {
        assertEquals(listOf("export", "a.tdp"), CliGirisi.cliArgumanlari(listOf("export", "a.tdp")))
        assertEquals(listOf("recent"), CliGirisi.cliArgumanlari(listOf("--cli", "recent")))
        assertEquals(listOf("liste"), CliGirisi.cliArgumanlari(listOf("liste")))
        assertEquals(listOf("--version"), CliGirisi.cliArgumanlari(listOf("--version")))
    }

    @Test fun defterVeBosArgumanPencereAcar() {
        assertNull(CliGirisi.cliArgumanlari(emptyList()))
        assertNull(CliGirisi.cliArgumanlari(listOf("/tmp/defter.tdp")))
        assertNull(CliGirisi.cliArgumanlari(listOf("bilinmeyen-komut")))
    }
}
