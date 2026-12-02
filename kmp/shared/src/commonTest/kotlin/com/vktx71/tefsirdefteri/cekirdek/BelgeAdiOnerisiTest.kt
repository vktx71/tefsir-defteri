package com.vktx71.tefsirdefteri.cekirdek

import kotlin.test.Test
import kotlin.test.assertEquals

class BelgeAdiOnerisiTest {
    private fun ayetler(sure: Int, vararg a: Int) = a.map { AyetRef(sure, it) }

    @Test fun bosSecimBosAd() = assertEquals("", BelgeAdiOnerisi.oner(emptyList()))

    @Test fun tekAyet() = assertEquals("Bakara 255", BelgeAdiOnerisi.oner(ayetler(2, 255)))

    @Test fun tamSureYalnizAd() = assertEquals("Kevser", BelgeAdiOnerisi.oner(ayetler(108, 3, 1, 2)))

    @Test fun araliklarBirlestirilir() =
        assertEquals("Bakara 1-3, 5, 7-8", BelgeAdiOnerisi.oner(ayetler(2, 8, 1, 2, 3, 5, 7, 2)))

    @Test fun birkacSureSirali() =
        assertEquals("Fâtiha, Bakara 1-2", BelgeAdiOnerisi.oner(ayetler(2, 1, 2) + ayetler(1, 1, 2, 3, 4, 5, 6, 7)))

    @Test fun coksureIlkVeSon() =
        assertEquals("Fâtiha - Nâs", BelgeAdiOnerisi.oner(listOf(AyetRef(114, 1), AyetRef(1, 1), AyetRef(2, 1), AyetRef(3, 1))))
}
