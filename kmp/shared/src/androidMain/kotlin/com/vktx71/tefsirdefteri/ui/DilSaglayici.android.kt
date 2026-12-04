package com.vktx71.tefsirdefteri.ui

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import com.vktx71.tefsirdefteri.uygulama.UygulamaDili
import java.util.Locale

@Composable
actual fun DilSaglayici(dil: UygulamaDili, icerik: @Composable () -> Unit) {
    val yerel = remember(dil) { Locale.forLanguageTag(dil.etiket) }
    // Biçimleyiciler (tarih, sayı) de aynı dili kullansın
    if (Locale.getDefault() != yerel) Locale.setDefault(yerel)
    // Sure adları ve çekirdek hata iletileri de arayüz dilinde gösterilir
    com.vktx71.tefsirdefteri.cekirdek.Sureler.gorunumDili = dil.etiket
    androidx.compose.runtime.LaunchedEffect(dil) { YerelMetinler.yukle(dil) }
    val taban = LocalConfiguration.current
    val ayar = remember(taban, yerel) {
        Configuration(taban).apply {
            setLocale(yerel)
            setLayoutDirection(yerel)
        }
    }
    CompositionLocalProvider(
        LocalConfiguration provides ayar,
        LocalLayoutDirection provides if (dil.sagdanSolaMi) LayoutDirection.Rtl else LayoutDirection.Ltr,
        content = icerik,
    )
}
