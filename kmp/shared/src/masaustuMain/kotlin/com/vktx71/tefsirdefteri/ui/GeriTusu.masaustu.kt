package com.vktx71.tefsirdefteri.ui

import androidx.compose.runtime.Composable

/** Masaüstünde geri tuşu yok; pencere düğmeleri kullanılır. */
@Composable
actual fun GeriTusu(etkin: Boolean, onGeri: () -> Unit) = Unit
