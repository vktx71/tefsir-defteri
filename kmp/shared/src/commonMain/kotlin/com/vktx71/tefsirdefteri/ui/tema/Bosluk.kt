package com.vktx71.tefsirdefteri.ui.tema

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Boşluk tokenları: dört dp ızgarası (4, 8, 12, 16, 24, 32, 48).
 * Grup içi boşluk gruplar arası boşluktan küçük tutulur.
 */
@Immutable
data class Bosluk(
    val sifir: Dp = 0.dp,
    val xs: Dp = 4.dp,
    val s: Dp = 8.dp,
    val m: Dp = 12.dp,
    val l: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    val xxxl: Dp = 48.dp,
    /** Ekran kenar payı: telefonda 16, orta boy ve geniş pencerede 24. */
    val ekranKenari: Dp = 16.dp,
    /** En küçük dokunma hedefi. */
    val dokunmaHedefi: Dp = 48.dp,
    /** Tablette sabit duran ağaç paneli ve telefondaki çekmece genişliği. */
    val yanPanel: Dp = 320.dp,
    /** Okunur satır uzunluğu için içerik sütununun en büyük genişliği. */
    val icerikSutunu: Dp = 720.dp,
    /** Uyumlu ızgarada bir kartın en küçük genişliği. */
    val kartEnKucuk: Dp = 280.dp,
    /** Ağaçta bir derinlik adımının girintisi. */
    val girinti: Dp = 24.dp,
    /** Kapak önizlemesinin yüksekliği. */
    val kapakOnizleme: Dp = 160.dp,
) {
    companion object {
        val Telefon = Bosluk()
        val Genis = Bosluk(ekranKenari = 24.dp)
    }
}

val LocalBosluk = staticCompositionLocalOf { Bosluk.Telefon }

val MaterialTheme.bosluk: Bosluk
    @Composable @ReadOnlyComposable get() = LocalBosluk.current
