package com.vktx71.tefsirdefteri.ui.tema

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Renkli kaplar üstündeki yazı, dört şemanın hepsinde (yüksek kontrast
 * dahil) WCAG AA eşiğini (4,5:1) geçmeli. Seçili ağaç satırı, panel
 * başlığı ve uyarı bantları yazı rengini [kapUstuRengi] ile alır.
 */
class KapRenkleriTest {
    private val semalar = mapOf(
        "açık" to AcikSema,
        "koyu" to KaranlikSema,
        "açık yüksek kontrast" to AcikYuksekKontrastSema,
        "koyu yüksek kontrast" to KaranlikYuksekKontrastSema,
    )

    private fun oran(a: Color, b: Color): Double {
        val (acik, koyu) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (acik + 0.05) / (koyu + 0.05)
    }

    private fun ColorScheme.kaplar() = mapOf(
        "primaryContainer" to primaryContainer,
        "secondaryContainer" to secondaryContainer,
        "tertiaryContainer" to tertiaryContainer,
        "errorContainer" to errorContainer,
        "surfaceContainer" to surfaceContainer,
        "surfaceContainerLow" to surfaceContainerLow,
    )

    @Test fun kapUstuYaziHerSemadaOkunur() {
        for ((ad, sema) in semalar) for ((kapAdi, kap) in sema.kaplar()) {
            val o = oran(sema.kapUstuRengi(kap), kap)
            assertTrue(o >= 4.5, "$ad şemada $kapAdi üstündeki yazı oranı $o")
        }
    }

    @Test fun eskiVarsayilanRenklerYuksekKontrastKaplardaOkunmuyordu() {
        // Düzeltilen hatanın kanıtı: primary ve onSurface kabın üstünde yetersiz
        val k = KaranlikYuksekKontrastSema
        assertTrue(oran(k.primary, k.primaryContainer) < 4.5)
        assertTrue(oran(k.onSurface, k.secondaryContainer) < 4.5)
        assertTrue(oran(k.kapUstuRengi(k.primaryContainer), k.primaryContainer) >= 4.5)
    }
}
