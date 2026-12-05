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

private fun Char.arapYazisiMi(): Boolean =
    this in '\u0600'..'\u06FF' || this in '\u0750'..'\u077F' || this in '\u08A0'..'\u08FF' ||
        this in '\uFB50'..'\uFDFF' || this in '\uFE70'..'\uFEFE'

/**
 * Metindeki Arap yazılı parçaların aralıkları; parçalar arasındaki boşluk
 * aynı parçaya katılır (besmele tek aralık olur). Saf işlevdir.
 */
fun arapcaAraliklari(metin: String): List<IntRange> {
    val sonuc = mutableListOf<IntRange>()
    var bas = -1
    var son = -1
    for ((i, c) in metin.withIndex()) {
        when {
            c.arapYazisiMi() -> { if (bas < 0) bas = i; son = i }
            c.isWhitespace() && bas >= 0 -> Unit
            bas >= 0 -> { sonuc += bas..son; bas = -1 }
        }
    }
    if (bas >= 0) sonuc += bas..son
    return sonuc
}

/**
 * Okuma önizlemesi (Ayarlar): Arapça parçalar okuma ekranındaki gibi Amiri
 * ile çizilir; "Sistem" seçiliyse sistem yazı tipi kalır (Madde 10).
 */
@Composable
fun okumaOnizlemesi(metin: String, tip: OkumaYaziTipi): androidx.compose.ui.text.AnnotatedString {
    if (tip == OkumaYaziTipi.SISTEM) return androidx.compose.ui.text.AnnotatedString(metin)
    val amiri = amiriAilesi()
    return androidx.compose.ui.text.buildAnnotatedString {
        append(metin)
        for (r in arapcaAraliklari(metin)) {
            addStyle(androidx.compose.ui.text.SpanStyle(fontFamily = amiri), r.first, r.last + 1)
        }
    }
}
