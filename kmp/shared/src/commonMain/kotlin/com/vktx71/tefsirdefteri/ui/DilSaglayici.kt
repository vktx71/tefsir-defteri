package com.vktx71.tefsirdefteri.ui

import androidx.compose.runtime.Composable
import com.vktx71.tefsirdefteri.uygulama.UygulamaDili

/**
 * Seçili arayüz dilini kaynak ortamına ve yazı yönüne anında uygular:
 * etkinlik yeniden kurulmadan metinler değişir, Arapçada düzen sağdan
 * sola döner. Platformun kendi dil ayarı (Android'de LocaleManager)
 * ayrıca uygulanır; bu katman ona bağımlı kalmadan doğru sonucu verir.
 */
@Composable
expect fun DilSaglayici(dil: UygulamaDili, icerik: @Composable () -> Unit)

/** Arapça sağdan sola, diğerleri soldan sağa yazılır. */
val UygulamaDili.sagdanSolaMi: Boolean get() = this == UygulamaDili.ARAPCA
