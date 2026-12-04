package com.vktx71.tefsirdefteri.masaustu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.rememberWindowState
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.indirme_ayrinti_basligi
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeDetayIcerigi
import com.vktx71.tefsirdefteri.ui.defter.DefterModeli
import org.jetbrains.compose.resources.stringResource

/**
 * Okumayı kesmeyen (modeless) indirme ayrıntı penceresi; Python
 * `BackgroundDownloadDetailDialog`. Ana pencere kullanılmaya devam eder,
 * kütük indirme sürerken canlı akar. Tema ve dil ana pencereden gelir.
 */
@Composable
fun IndirmeDetayPenceresi(model: DefterModeli, onYenidenDene: () -> Unit) {
    if (!model.indirmeDetayiAcik) return
    val baslik = stringResource(Res.string.indirme_ayrinti_basligi)
    // Python sürümündeki en küçük boyut (500 × 400) taban alınır
    Window(
        onCloseRequest = { model.indirmeDetayiAcik = false },
        state = rememberWindowState(width = 560.dp, height = 480.dp),
        title = "$baslik — ${model.defter?.ad.orEmpty()}",
    ) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                IndirmeDetayIcerigi(
                    model.indirme,
                    onIptal = model::indirmeyiIptalEt,
                    onYenidenDene = onYenidenDene,
                    onKapat = { model.indirmeDetayiAcik = false },
                )
            }
        }
    }
}
