package com.vktx71.tefsirdefteri.ui

import androidx.compose.runtime.Composable

/** Sistem geri tuşunu ve geri hareketini yakalar. */
@Composable
expect fun GeriTusu(etkin: Boolean = true, onGeri: () -> Unit)
