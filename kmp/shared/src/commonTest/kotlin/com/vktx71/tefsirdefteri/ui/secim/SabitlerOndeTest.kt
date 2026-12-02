package com.vktx71.tefsirdefteri.ui.secim

import com.vktx71.tefsirdefteri.kaynak.TefsirTanimi
import kotlin.test.Test
import kotlin.test.assertEquals

class SabitlerOndeTest {
    private val liste = listOf("a", "b", "c", "d").map { TefsirTanimi(it, "001", it, it.uppercase()) }

    @Test fun sabitYoksaSiraAyni() = assertEquals(listOf("a", "b", "c", "d"), sabitlerOnde(liste, emptyList()).map { it.kimlik })

    @Test fun sabitlerSabitlemeSirasiylaOnde() =
        assertEquals(listOf("d", "b", "a", "c"), sabitlerOnde(liste, listOf("d", "b")).map { it.kimlik })

    @Test fun suzgecDisindakiSabitGorunmez() =
        assertEquals(listOf("b", "a", "c"), sabitlerOnde(liste.take(3), listOf("x", "b")).map { it.kimlik })
}
