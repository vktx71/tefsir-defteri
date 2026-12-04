package com.vktx71.tefsirdefteri.ui.defter

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vktx71.tefsirdefteri.kaynaklar.*
import com.vktx71.tefsirdefteri.ui.bilesen.IpucluDugme
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import org.jetbrains.compose.resources.stringResource

/**
 * Okuma panelinde metin içi arama (masaüstü ve Android): Enter ya da F3 sonraki, Shift+Enter ya da
 * Shift+F3 önceki eşleşme, Esc kapatır ve odağı panele geri verir. Eşleşme
 * sayacı ekran okuyucuya kibarca duyurulur.
 */
@Composable
fun MetinAramaCubugu(
    sorgu: TextFieldValue,
    onSorgu: (TextFieldValue) -> Unit,
    etkin: Int,
    sayi: Int,
    istek: Int,
    onGit: (Int) -> Unit,
    onKapat: () -> Unit,
) {
    val alan = remember { FocusRequester() }
    LaunchedEffect(istek) { runCatching { alan.requestFocus() } }
    val sayac = when {
        sorgu.text.isBlank() -> ""
        sayi == 0 -> stringResource(Res.string.ms_eslesme_yok)
        else -> stringResource(Res.string.ms_eslesme_sayaci, etkin + 1, sayi)
    }
    val alanModifier = Modifier
        .focusRequester(alan)
        .onPreviewKeyEvent { e ->
            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (e.key) {
                Key.Enter, Key.NumPadEnter, Key.F3 -> { onGit(if (e.isShiftPressed) -1 else 1); true }
                Key.Escape -> { onKapat(); true }
                else -> false
            }
        }
    val aramaAlani: @Composable (Modifier) -> Unit = { m ->
        OutlinedTextField(
            value = sorgu,
            onValueChange = onSorgu,
            singleLine = true,
            placeholder = { Text(stringResource(Res.string.ms_metinde_ara_alani), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            modifier = m.then(alanModifier),
        )
    }
    val sayacVeDugmeler: @Composable (Modifier) -> Unit = { m ->
        Text(
            sayac,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelLarge,
            modifier = m.padding(horizontal = MaterialTheme.bosluk.s).semantics { liveRegion = LiveRegionMode.Polite },
        )
        IpucluDugme(Icons.Outlined.KeyboardArrowUp, stringResource(Res.string.ms_onceki_eslesme), { onGit(-1) }, etkin = sayi > 1)
        IpucluDugme(Icons.Outlined.KeyboardArrowDown, stringResource(Res.string.ms_sonraki_eslesme), { onGit(1) }, etkin = sayi > 1)
        IpucluDugme(Icons.Outlined.Close, stringResource(Res.string.ms_aramayi_kapat), onKapat)
    }
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.bosluk.s, vertical = MaterialTheme.bosluk.xs),
        ) {
            // Dar panelde metin kutusu üst satırı tam kaplar; sayaç ve düğmeler alt satıra iner.
            // Aynı alan iki yerleşimde de kullanıldığı için odak ve yazılan metin korunur.
            if (maxWidth < ARAMA_TEK_SATIR_EN_AZ) {
                Column(Modifier.fillMaxWidth()) {
                    aramaAlani(Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        sayacVeDugmeler(Modifier.weight(1f))
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    aramaAlani(Modifier.weight(1f))
                    sayacVeDugmeler(Modifier)
                }
            }
        }
    }
}

/** Arama çubuğunun tek satıra sığdığı en dar genişlik; altında iki satıra bölünür. */
private val ARAMA_TEK_SATIR_EN_AZ = 420.dp
