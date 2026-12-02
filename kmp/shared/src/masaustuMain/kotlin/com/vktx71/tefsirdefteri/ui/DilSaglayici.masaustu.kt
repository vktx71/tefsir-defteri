package com.vktx71.tefsirdefteri.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.vktx71.tefsirdefteri.uygulama.UygulamaDili
import java.util.Locale

@Composable
actual fun DilSaglayici(dil: UygulamaDili, icerik: @Composable () -> Unit) {
    val yerel = Locale.forLanguageTag(dil.etiket)
    if (Locale.getDefault() != yerel) Locale.setDefault(yerel)
    // Masaüstü kaynakları varsayılan yerelden okur; dil değişince ağaç yeniden kurulur
    key(dil) {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (dil.sagdanSolaMi) LayoutDirection.Rtl else LayoutDirection.Ltr,
            content = icerik,
        )
    }
}
