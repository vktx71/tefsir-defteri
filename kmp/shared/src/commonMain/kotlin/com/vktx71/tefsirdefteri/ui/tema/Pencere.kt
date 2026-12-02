package com.vktx71.tefsirdefteri.ui.tema

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Pencere genişlik sınıfı (Material pencere boyutu sınıfları). Karar
 * cihaza göre değil, uygulamaya ayrılan pencere genişliğine göre verilir.
 */
enum class PencereSinifi {
    /** 600 dp altı: telefon dik. */
    DAR,
    /** 600 ile 840 dp arası: küçük tablet, katlanır açık, telefon yan. */
    ORTA,
    /** 840 dp ve üstü: tablet yan, geniş ekran. */
    GENIS;

    companion object {
        val ORTA_ALT_SINIR: Dp = 600.dp
        val GENIS_ALT_SINIR: Dp = 840.dp

        fun genisliktenBul(genislik: Dp): PencereSinifi = when {
            genislik >= GENIS_ALT_SINIR -> GENIS
            genislik >= ORTA_ALT_SINIR -> ORTA
            else -> DAR
        }
    }
}

val LocalPencere = staticCompositionLocalOf { PencereSinifi.DAR }

/** Pencere yan (yatay) mı: genişlik yükseklikten büyükse true. Ağaç panelinin varsayılanı buna bakar. */
val LocalYatayPencere = staticCompositionLocalOf { false }
