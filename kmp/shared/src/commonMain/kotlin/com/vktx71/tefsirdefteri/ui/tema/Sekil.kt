package com.vktx71.tefsirdefteri.ui.tema

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Köşe yarıçapları; ekranlar MaterialTheme.shapes kullanır. */
val UygulamaSekilleri = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),   // kart
    large = RoundedCornerShape(16.dp),    // alt sayfa, iletişim kutusu
    extraLarge = RoundedCornerShape(28.dp),
)
