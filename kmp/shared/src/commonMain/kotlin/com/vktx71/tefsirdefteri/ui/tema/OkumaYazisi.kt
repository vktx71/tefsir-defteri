package com.vktx71.tefsirdefteri.ui.tema

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.amiri_bold
import com.vktx71.tefsirdefteri.kaynaklar.amiri_regular
import com.vktx71.tefsirdefteri.uygulama.OkumaYaziTipi
import org.jetbrains.compose.resources.Font

/** Gömülü Amiri ailesi; Arapça metin bununla gösterilir. */
@Composable
fun amiriAilesi(): FontFamily = FontFamily(
    Font(Res.font.amiri_regular, FontWeight.Normal),
    Font(Res.font.amiri_bold, FontWeight.Bold),
)

/** Okuma yazı tipi ayarının Arapça dışı metin için aile karşılığı. */
fun OkumaYaziTipi.latinAilesi(): FontFamily = when (this) {
    OkumaYaziTipi.TIRNAKLI -> FontFamily.Serif
    OkumaYaziTipi.VARSAYILAN, OkumaYaziTipi.SISTEM -> FontFamily.Default
}

/**
 * Okuma gövde yazısı: temanın bodyLarge stili ayardaki ölçekle büyütülür;
 * satır yüksekliği de aynı oranda büyür ki satırlar üst üste binmesin.
 */
@Composable
fun okumaStili(olcek: Float, tip: OkumaYaziTipi): TextStyle {
    val g = MaterialTheme.typography.bodyLarge
    return g.copy(fontSize = g.fontSize * olcek, lineHeight = g.lineHeight * (olcek * 1.15f), fontFamily = tip.latinAilesi())
}

/** Okuma başlık yazısı. */
@Composable
fun okumaBaslikStili(olcek: Float, tip: OkumaYaziTipi): TextStyle {
    val g = MaterialTheme.typography.titleLarge
    return g.copy(fontSize = g.fontSize * olcek, lineHeight = g.lineHeight * olcek, fontFamily = tip.latinAilesi())
}
