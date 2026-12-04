package com.vktx71.tefsirdefteri.masaustu

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.bolucu_daralt
import com.vktx71.tefsirdefteri.kaynaklar.bolucu_genislet
import org.jetbrains.compose.resources.stringResource
import java.awt.Cursor

/**
 * Fareyle sürüklenen bölücü (Python QSplitter, Madde 42). [dikey] true ise
 * yan yana iki alanın arasındaki dikey çizgidir ve yatay sürüklenir.
 * Klavyeyle de kullanılır: odaktayken ok tuşları [adimDp] kadar kaydırır;
 * ekran okuyucuya "Genişlet / Daralt" özel eylemleri sunulur. [onKaydir]
 * piksel cinsinden, öndeki alanı büyüten yönde artı değer alır (sağdan
 * sola düzende yön çevrilir).
 */
@Composable
fun SurukleBolucu(
    dikey: Boolean,
    etiket: String,
    onKaydir: (Float) -> Unit,
    adimDp: Float = 24f,
) {
    val kaydir by rememberUpdatedState(onKaydir)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl && dikey
    val yonlu: (Float) -> Unit = { d -> kaydir(if (rtl) -d else d) }
    val adim = with(LocalDensity.current) { adimDp.dp.toPx() }
    val etkilesim = remember { MutableInteractionSource() }
    val odakta by etkilesim.collectIsFocusedAsState()
    val ustunde by etkilesim.collectIsHoveredAsState()
    val genislet = stringResource(Res.string.bolucu_genislet)
    val daralt = stringResource(Res.string.bolucu_daralt)
    val vurgulu = odakta || ustunde
    val cizgiRengi = if (vurgulu) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val imlec = PointerIcon(Cursor(if (dikey) Cursor.E_RESIZE_CURSOR else Cursor.N_RESIZE_CURSOR))
    Box(
        (if (dikey) Modifier.width(7.dp).fillMaxHeight() else Modifier.height(7.dp).fillMaxWidth())
            .pointerHoverIcon(imlec)
            .hoverable(etkilesim)
            .draggable(
                rememberDraggableState { yonlu(it) },
                orientation = if (dikey) Orientation.Horizontal else Orientation.Vertical,
                interactionSource = etkilesim,
            )
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (e.key) {
                    Key.DirectionRight, Key.DirectionDown -> { yonlu(adim); true }
                    Key.DirectionLeft, Key.DirectionUp -> { yonlu(-adim); true }
                    else -> false
                }
            }
            .focusable(interactionSource = etkilesim)
            .semantics {
                contentDescription = etiket
                customActions = listOf(
                    CustomAccessibilityAction(genislet) { kaydir(adim); true },
                    CustomAccessibilityAction(daralt) { kaydir(-adim); true },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        val kalinlik = if (vurgulu) 3.dp else 1.dp
        Box((if (dikey) Modifier.width(kalinlik).fillMaxHeight() else Modifier.height(kalinlik).fillMaxWidth()).background(cizgiRengi))
    }
}
