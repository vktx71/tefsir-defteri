package com.vktx71.tefsirdefteri.ui.bilesen

import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Farenin sağ düğmesine basılınca [onSagTik] çağrılır (masaüstü ve fare
 * bağlı tablet). Dokunmatik ekranı etkilemez; aynı işin dokunarak
 * erişilen karşılığı (üç nokta düğmesi) ayrıca bulunmalıdır.
 */
fun Modifier.sagTiklama(onSagTik: () -> Unit): Modifier = composed {
    val guncel by rememberUpdatedState(onSagTik)
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val olay = awaitPointerEvent()
                if (olay.type == PointerEventType.Press && olay.buttons.isSecondaryPressed) {
                    olay.changes.forEach { it.consume() }
                    guncel()
                }
            }
        }
    }
}
