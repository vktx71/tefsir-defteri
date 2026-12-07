package com.vktx71.tefsirdefteri.masaustu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.vktx71.tefsirdefteri.uygulama.OkumaYaziTipi
import com.vktx71.tefsirdefteri.ui.defter.IcerikDurumu
import com.vktx71.tefsirdefteri.ui.defter.OkumaMetni
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Carbon Ö-2 / Neon Ö1: çoklu panelde sayfa içi bağlantı (#dipnot) yalnız
 * tıklandığı panelin listesini kaydırır. Eskiden dosya düzeyindeki ortak
 * liste durumu son çizilen paneli gösterdiği için öteki panel kayıyordu.
 */
@OptIn(ExperimentalTestApi::class)
class PanelCapaArayuzTest {
    private fun sayfa(ek: String): String = buildString {
        append("<p><a href=\"#son$ek\">BAGLANTI-$ek</a></p>")
        append("<p>ILK-$ek</p>")
        repeat(60) { append("<p>Doldurma paragrafı $it $ek uzunca bir satır metni.</p>") }
        append("<p id=\"son$ek\">HEDEF-$ek</p>")
    }

    private fun androidx.compose.ui.test.ComposeUiTest.gorunur(metin: String): Boolean =
        onAllNodesWithText(metin, substring = true).fetchSemanticsNodes().isNotEmpty()

    @Test fun capaYalnizKendiPaneliniKaydirir() = runDesktopComposeUiTest(width = 900, height = 500) {
        // B paneli A'dan sonra açılır: en son çizilen panel B olur (eski hatanın koşulu)
        var bGoster by androidx.compose.runtime.mutableStateOf(false)
        setContent {
            Row(Modifier.height(500.dp)) {
                Box(Modifier.width(450.dp).fillMaxHeight()) {
                    OkumaMetni(IcerikDurumu.Metin(sayfa("A"), "tr"), koyu = false, olcek = 1f, tip = OkumaYaziTipi.VARSAYILAN)
                }
                if (bGoster) Box(Modifier.width(450.dp).fillMaxHeight()) {
                    OkumaMetni(IcerikDurumu.Metin(sayfa("B"), "tr"), koyu = false, olcek = 1f, tip = OkumaYaziTipi.VARSAYILAN)
                }
            }
        }
        waitUntil(timeoutMillis = 10_000) { gorunur("BAGLANTI-A") }
        bGoster = true
        waitUntil(timeoutMillis = 10_000) { gorunur("BAGLANTI-B") }
        assertTrue(!gorunur("HEDEF-A") && !gorunur("HEDEF-B"))
        // Bağlantı satırın başında: düğümün sol kenarına yakın tıklanır
        onNodeWithText("BAGLANTI-A", substring = true).performMouseInput { click(androidx.compose.ui.geometry.Offset(30f, centerY)) }
        waitUntil(timeoutMillis = 10_000) { gorunur("HEDEF-A") }
        waitForIdle()
        // Öteki panel yerinde kalır: başı görünür, hedefi görünmez
        assertTrue(gorunur("ILK-B"), "B paneli kaymamalı")
        assertTrue(!gorunur("HEDEF-B"), "B paneli kaymamalı")
    }
}
