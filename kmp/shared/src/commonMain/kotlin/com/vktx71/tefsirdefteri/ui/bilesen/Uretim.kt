package com.vktx71.tefsirdefteri.ui.bilesen

import androidx.compose.material3.LocalContentColor
import com.vktx71.tefsirdefteri.ui.tema.kapUstuCerceveliDugmeRenkleri
import com.vktx71.tefsirdefteri.ui.tema.kapUstuMetinDugmesiRenkleri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.dosyayi_ac
import com.vktx71.tefsirdefteri.kaynaklar.iptal
import com.vktx71.tefsirdefteri.kaynaklar.kapat
import com.vktx71.tefsirdefteri.kaynaklar.paylas
import com.vktx71.tefsirdefteri.kaynaklar.uretim_bitti
import com.vktx71.tefsirdefteri.kaynaklar.uretim_hata
import com.vktx71.tefsirdefteri.kaynaklar.uretim_suruyor
import com.vktx71.tefsirdefteri.kaynaklar.yuzde
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import com.vktx71.tefsirdefteri.uygulama.UretimDurumu
import okio.Path
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * Dışa aktarma üretiminin durumu: sürerken ilerleme, bitince her dosya
 * için Aç ve hepsi için Paylaş, hata olunca kalıcı hata metni.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UretimDurumKarti(
    durum: UretimDurumu,
    onAc: (Path) -> Unit,
    onPaylas: (List<Path>) -> Unit,
    onKapat: () -> Unit,
    onIptal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val renkler = when (durum) {
        is UretimDurumu.Hata -> CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        else -> CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    }
    Card(modifier.fillMaxWidth(), colors = renkler) {
        Column(
            Modifier.padding(MaterialTheme.bosluk.l),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s),
        ) {
            when (durum) {
                is UretimDurumu.Suruyor -> {
                    val yuzdeMetni = stringResource(Res.string.yuzde, (durum.oran * 100).roundToInt())
                    Text(stringResource(Res.string.uretim_suruyor), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    LinearProgressIndicator(
                        progress = { durum.oran },
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = yuzdeMetni },
                        color = LocalContentColor.current,
                    )
                    Text(yuzdeMetni, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = onIptal, colors = kapUstuMetinDugmesiRenkleri()) { Text(stringResource(Res.string.iptal)) }
                }
                is UretimDurumu.Bitti -> {
                    Text(stringResource(Res.string.uretim_bitti), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    // Eksik ya da hatalı kısım varsa kitap başarı gibi sunulmaz
                    for (u in durum.uyarilar) {
                        // Kabın kendi yazı rengi: error rengi kap üstünde yüksek kontrastta okunmuyordu
                        Text(u, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                    for (d in durum.dosyalar) {
                        val acEtiketi = stringResource(Res.string.dosyayi_ac, d.name)
                        OutlinedButton(onClick = { onAc(d) }, colors = kapUstuCerceveliDugmeRenkleri(), modifier = Modifier.fillMaxWidth().semantics { contentDescription = acEtiketi }) {
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
                            Text(d.name, modifier = Modifier.padding(start = MaterialTheme.bosluk.s))
                        }
                    }
                    // Kart bitince uzayabilir (dosya düğmeleri, uyarılar); Paylaş ve Kapat
                    // kaydırılabilir kapta görünür alana getirilir, alt kenarda kesik kalmaz
                    val gorunur = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
                    LaunchedEffect(durum) {
                        kotlinx.coroutines.delay(400)
                        runCatching { gorunur.bringIntoView() }
                    }
                    FlowRow(
                        Modifier.bringIntoViewRequester(gorunur),
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s),
                    ) {
                        Button(onClick = { onPaylas(durum.dosyalar) }) {
                            Icon(Icons.Outlined.Share, contentDescription = null)
                            Text(stringResource(Res.string.paylas), modifier = Modifier.padding(start = MaterialTheme.bosluk.s))
                        }
                        TextButton(onClick = onKapat, colors = kapUstuMetinDugmesiRenkleri()) { Text(stringResource(Res.string.kapat)) }
                    }
                }
                is UretimDurumu.Hata -> {
                    Text(stringResource(Res.string.uretim_hata), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    Text(durum.mesaj, style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = onKapat, colors = kapUstuMetinDugmesiRenkleri()) { Text(stringResource(Res.string.kapat)) }
                }
            }
        }
    }
}
