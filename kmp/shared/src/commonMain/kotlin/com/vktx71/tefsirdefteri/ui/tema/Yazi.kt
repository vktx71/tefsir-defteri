package com.vktx71.tefsirdefteri.ui.tema

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight

/**
 * Material 3 yazı ölçeği. Hiyerarşi renkle değil kalınlıkla kurulur:
 * başlıklar yarı kalın, gövde normal. Ekran başlığı titleLarge,
 * gövde bodyLarge (16 sp), ikincil bilgi bodyMedium, düğme labelLarge.
 *
 * Şimdilik sistem yazı tipi kullanılır; Arapça okuma yazı tipi okuma
 * ekranıyla birlikte (Aşama 3) composeResources/font altına eklenecek.
 */
val UygulamaYazisi: Typography = Typography().run {
    copy(
        headlineLarge = headlineLarge.copy(fontWeight = FontWeight.SemiBold),
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.SemiBold),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = titleSmall.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}
