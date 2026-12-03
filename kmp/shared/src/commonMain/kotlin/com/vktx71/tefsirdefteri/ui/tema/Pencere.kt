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

/**
 * Yerleşim kararları pencere sınıfına değil, öğeye kalan gerçek genişliğe
 * ve etkin yazı ölçeğine göre verilir: yüzde 200 yazıda 600 dp'lik bir
 * pencere, ağaç paneli açıkken iki okuma paneli taşıyamaz.
 */
object Yerlesim {
    /** Bir okuma panelinin yazı ölçeği 1 iken okunur kalacağı en küçük genişlik. */
    val OKUMA_PANELI_EN_AZ: Dp = 240.dp

    /** Ayet aralığı satırının (iki sayı alanı ve düğme) yan yana sığacağı en küçük genişlik. */
    val ARALIK_SATIRI_EN_AZ: Dp = 400.dp

    /** Yan ağaç paneli pencerenin bu oranından geniş olmaz. */
    const val YAN_PANEL_EN_COK_ORANI: Float = 0.4f

    /** [genislik], [gereken] genişliği [yaziOlcegi] ile büyütülmüş haliyle taşıyor mu (ölçek 1'in altına inmez). */
    fun sigarMi(genislik: Dp, gereken: Dp, yaziOlcegi: Float): Boolean {
        val olcek = if (yaziOlcegi.isFinite()) yaziOlcegi.coerceAtLeast(1f) else 1f
        return genislik >= gereken * olcek
    }

    /** Kalan genişlik iki okuma panelini etkin yazı ölçeğiyle taşıyor mu. */
    fun ikiPanelSigarMi(kalanGenislik: Dp, yaziOlcegi: Float): Boolean =
        sigarMi(kalanGenislik, OKUMA_PANELI_EN_AZ * 2, yaziOlcegi)
}

/** Pencere yan (yatay) mı: genişlik yükseklikten büyükse true. Ağaç panelinin varsayılanı buna bakar. */
val LocalYatayPencere = staticCompositionLocalOf { false }
