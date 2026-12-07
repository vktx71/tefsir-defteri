package com.vktx71.tefsirdefteri.masaustu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Opus O5: dar menüde iki satıra kırılan öğe kırpılmaz, tek satırlık öğe sıkı (32 dp) kalır. */
@OptIn(ExperimentalTestApi::class)
class MenuSatiriArayuzTest {
    @Test fun uzunOgeBuyurKisaOgeSikiKalir() = runDesktopComposeUiTest(width = 400, height = 400) {
        setContent {
            Column(Modifier.width(150.dp)) {
                KompaktOge("Kısa", onClick = {}, modifier = Modifier.testTag("kisa"))
                KompaktOge("Ağacı göster ya da gizle uzun öğe metni", onClick = {}, modifier = Modifier.testTag("uzun"))
            }
        }
        waitForIdle()
        val kisa = onNodeWithTag("kisa").getBoundsInRoot()
        val uzun = onNodeWithTag("uzun").getBoundsInRoot()
        assertEquals(32f, (kisa.bottom - kisa.top).value, 0.5f)
        assertTrue((uzun.bottom - uzun.top).value > 40f, "uzun öğe ${uzun.bottom - uzun.top}")
    }
}
