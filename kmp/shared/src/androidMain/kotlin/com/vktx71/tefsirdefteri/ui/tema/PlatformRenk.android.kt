package com.vktx71.tefsirdefteri.ui.tema

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

actual val dinamikRenkDestekleniyor: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Composable
actual fun platformRenkSemasi(koyu: Boolean, dinamik: Boolean): ColorScheme? {
    if (!dinamik || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val ctx = LocalContext.current
    return if (koyu) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
}

actual val dokunmatikPlatform: Boolean = true
