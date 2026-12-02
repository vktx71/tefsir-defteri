package com.vktx71.tefsirdefteri.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable

@Composable
actual fun GeriTusu(etkin: Boolean, onGeri: () -> Unit) = BackHandler(etkin, onGeri)
