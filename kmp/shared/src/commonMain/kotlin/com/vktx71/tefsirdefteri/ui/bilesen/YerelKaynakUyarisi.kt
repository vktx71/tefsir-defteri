package com.vktx71.tefsirdefteri.ui.bilesen

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.tamam
import com.vktx71.tefsirdefteri.kaynaklar.yerel_kaynak_uyari_baslik
import com.vktx71.tefsirdefteri.kaynaklar.yerel_kaynak_uyari_metni
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import org.jetbrains.compose.resources.stringResource

/**
 * Açılışta erişilemeyen yerel kaynaklar (bağlı olmayan harici disk gibi)
 * bir kez bildirilir; o kaynağın tefsirleri neden görünmüyor anlaşılır
 * (Python main_window açılış uyarısı; Madde 69).
 */
@Composable
fun YerelKaynakUyarisi(k: UygulamaKapsayici) {
    val uyarilar = remember(k) { k.kaynaklar.uyarilar }
    var acik by remember(k) { mutableStateOf(uyarilar.isNotEmpty()) }
    if (!acik) return
    val baslik = stringResource(Res.string.yerel_kaynak_uyari_baslik)
    AlertDialog(
        onDismissRequest = { acik = false },
        title = { Text(baslik) },
        text = {
            Text(
                stringResource(Res.string.yerel_kaynak_uyari_metni, uyarilar.joinToString("\n")),
                Modifier.verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = { TextButton(onClick = { acik = false }) { Text(stringResource(Res.string.tamam)) } },
        modifier = Modifier.semantics { paneTitle = baslik },
    )
}
