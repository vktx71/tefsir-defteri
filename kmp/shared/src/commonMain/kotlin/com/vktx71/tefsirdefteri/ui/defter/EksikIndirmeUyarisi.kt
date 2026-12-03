package com.vktx71.tefsirdefteri.ui.defter

import com.vktx71.tefsirdefteri.ui.tema.kapUstuMetinDugmesiRenkleri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Close
import com.vktx71.tefsirdefteri.kaynaklar.iptal
import com.vktx71.tefsirdefteri.kaynaklar.indirme_iptal_ediliyor
import com.vktx71.tefsirdefteri.kaynaklar.indiriliyor_sayac
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.disa_aktar_eksik_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.disa_aktar_eksik_atla
import com.vktx71.tefsirdefteri.kaynaklar.disa_aktar_eksik_baslik
import com.vktx71.tefsirdefteri.kaynaklar.disa_aktar_eksik_once_indir
import com.vktx71.tefsirdefteri.kaynaklar.eksik_bolum_uyarisi
import com.vktx71.tefsirdefteri.kaynaklar.eksikler_indiriliyor
import com.vktx71.tefsirdefteri.kaynaklar.eksikleri_indir
import com.vktx71.tefsirdefteri.kaynaklar.kapat
import com.vktx71.tefsirdefteri.kaynaklar.vazgec
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeDurumu
import org.jetbrains.compose.resources.stringResource

/**
 * Defterin üstünde, sekmelerden bağımsız görünen eksik indirme uyarısı.
 * Defter açılınca yapılan denetimde önbellekte olmayan bölüm varsa
 * çıkar; tek dokunuşla eksikler indirilir. İndirme sürerken ilerleme
 * gösterir.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EksikIndirmeUyarisi(model: DefterModeli, onIndir: () -> Unit, modifier: Modifier = Modifier) {
    val toplam = model.eksikSayilari?.second ?: 0
    val eksik = model.eksikBolumSayisi
    val durum = model.indirme.durum
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.tertiaryContainer) {
        Column(
            Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.s),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s),
        ) {
            if (durum is IndirmeDurumu.Suruyor) {
                val iptalEdiliyor = model.indirme.iptalIstendi
                Text(
                    when {
                        iptalEdiliyor -> stringResource(Res.string.indirme_iptal_ediliyor)
                        model.yenidenIndiriliyor -> stringResource(Res.string.indiriliyor_sayac, durum.biten, durum.toplam)
                        else -> stringResource(Res.string.eksikler_indiriliyor, durum.biten, durum.toplam)
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                LinearProgressIndicator(
                    progress = { if (durum.toplam > 0) durum.biten.toFloat() / durum.toplam else 0f },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                // İptal edilince o ana kadar inenler önbellekte kalır
                TextButton(
                    onClick = model::indirmeyiIptalEt,
                    enabled = !iptalEdiliyor,
                    colors = kapUstuMetinDugmesiRenkleri(),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null)
                    Text(stringResource(Res.string.iptal), Modifier.padding(start = MaterialTheme.bosluk.s))
                }
            } else {
                Text(
                    stringResource(Res.string.eksik_bolum_uyarisi, eksik, toplam),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
                    FilledTonalButton(onClick = onIndir) {
                        Icon(Icons.Outlined.Download, contentDescription = null)
                        Text(stringResource(Res.string.eksikleri_indir), Modifier.padding(start = MaterialTheme.bosluk.s))
                    }
                    TextButton(onClick = { model.eksikUyarisiKapatildi = true }, colors = kapUstuMetinDugmesiRenkleri()) {
                        Text(stringResource(Res.string.kapat))
                    }
                }
            }
        }
    }
}

/**
 * Dışa aktarmadan önce eksik bölüm onayı: önce eksikleri indirip dışa
 * aktarmak, eksikleri atlayıp sürdürmek ya da vazgeçmek. Uzun etiketler
 * büyük yazı ölçeğinde de sığsın diye düğmeler alt alta dizilir.
 */
@Composable
fun EksikDisaAktarmaDiyalogu(
    eksik: Int,
    toplam: Int,
    onOnceIndir: () -> Unit,
    onAtla: () -> Unit,
    onVazgec: () -> Unit,
) {
    val baslik = stringResource(Res.string.disa_aktar_eksik_baslik)
    AlertDialog(
        onDismissRequest = onVazgec,
        title = { Text(baslik) },
        text = {
            Text(
                stringResource(Res.string.disa_aktar_eksik_aciklama, eksik, toplam),
                Modifier.verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = {
            Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                TextButton(onClick = onOnceIndir) { Text(stringResource(Res.string.disa_aktar_eksik_once_indir)) }
                TextButton(onClick = onAtla) { Text(stringResource(Res.string.disa_aktar_eksik_atla)) }
                TextButton(onClick = onVazgec) { Text(stringResource(Res.string.vazgec)) }
            }
        },
        modifier = Modifier.semantics { paneTitle = baslik },
    )
}
