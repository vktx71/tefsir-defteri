package com.vktx71.tefsirdefteri.ui.bilesen

import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.heading
import com.vktx71.tefsirdefteri.kaynaklar.guncel_belgeler_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.guncel_belgeler_basligi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.vktx71.tefsirdefteri.cekirdek.UretilenBelge
import com.vktx71.tefsirdefteri.cekirdek.UretilenBelgeler
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.ac
import com.vktx71.tefsirdefteri.kaynaklar.belge_bilgisi
import com.vktx71.tefsirdefteri.kaynaklar.belge_paylas
import com.vktx71.tefsirdefteri.kaynaklar.belge_sil
import com.vktx71.tefsirdefteri.kaynaklar.belge_sil_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.belge_sil_baslik
import com.vktx71.tefsirdefteri.kaynaklar.belge_silinemedi
import com.vktx71.tefsirdefteri.kaynaklar.dosyayi_ac
import com.vktx71.tefsirdefteri.kaynaklar.paylas
import com.vktx71.tefsirdefteri.kaynaklar.sil
import com.vktx71.tefsirdefteri.kaynaklar.uretilen_belge_yok
import com.vktx71.tefsirdefteri.kaynaklar.vazgec
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import com.vktx71.tefsirdefteri.ui.yerelTarihSaat
import com.vktx71.tefsirdefteri.uygulama.DosyaIslemSonucu
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.Path
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * [klasor] altında üretilmiş EPUB, PDF ve HTML dosyalarının listesi; her
 * satırda Aç, Paylaş ve onaylı Sil. [yenile] değişince (ör. üretim bitince)
 * liste yeniden okunur.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UretilenBelgelerBolumu(
    k: UygulamaKapsayici,
    klasor: Path,
    baslik: StringResource,
    yenile: Any?,
    modifier: Modifier = Modifier,
) {
    val kapsam = rememberCoroutineScope()
    var surum by remember { mutableIntStateOf(0) }
    var silinecek by remember { mutableStateOf<UretilenBelge?>(null) }
    var silmeHatasi by remember { mutableStateOf(false) }
    val belgeler by produceState(emptyList<UretilenBelge>(), klasor, yenile, surum) {
        value = withContext(Dispatchers.IO) { UretilenBelgeler.listele(k.fs, klasor) }
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
        BolumBasligi(stringResource(baslik))
        if (belgeler.isEmpty()) {
            Text(
                stringResource(Res.string.uretilen_belge_yok),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari),
            )
        }
        if (silmeHatasi) {
            Text(
                stringResource(Res.string.belge_silinemedi), color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari).semantics { liveRegion = LiveRegionMode.Assertive },
            )
        }
        // Hata iletisini platform duyurur (TalkBack dahil); silinmiş dosya listeden de düşsün
        fun sonuc(s: DosyaIslemSonucu) {
            if (s == DosyaIslemSonucu.DOSYA_YOK) surum++
        }
        for (b in belgeler) {
            BelgeSatiri(
                b,
                onAc = { sonuc(k.platform.dosyayiAc(b.yol)) },
                onPaylas = { sonuc(k.platform.paylas(listOf(b.yol))) },
                onSil = { silinecek = b },
                modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari),
            )
        }
    }

    silinecek?.let { b ->
        AlertDialog(
            onDismissRequest = { silinecek = null },
            title = { Text(stringResource(Res.string.belge_sil_baslik)) },
            text = { Text(stringResource(Res.string.belge_sil_aciklama, b.yol.name), Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = {
                TextButton(onClick = {
                    silinecek = null
                    kapsam.launch {
                        silmeHatasi = !withContext(Dispatchers.IO) { UretilenBelgeler.sil(k.fs, b.yol, klasor) }
                        surum++
                    }
                }) { Text(stringResource(Res.string.sil)) }
            },
            dismissButton = { TextButton(onClick = { silinecek = null }) { Text(stringResource(Res.string.vazgec)) } },
            modifier = Modifier.semantics { paneTitle = b.yol.name },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BelgeSatiri(
    b: UretilenBelge,
    onAc: () -> Unit,
    onPaylas: () -> Unit,
    onSil: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val ad = b.yol.name
    val tarih = if (b.zaman > 0) yerelTarihSaat(b.zaman) else ""
    val bilgi = stringResource(Res.string.belge_bilgisi, b.bicim.name, UretilenBelgeler.boyutMetni(b.boyut), tarih).trimEnd(' ', '·')
    val acEtiketi = stringResource(Res.string.dosyayi_ac, ad)
    val paylasEtiketi = stringResource(Res.string.belge_paylas, ad)
    val silEtiketi = stringResource(Res.string.belge_sil, ad)
    OutlinedCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(MaterialTheme.bosluk.m), verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.xs)) {
            // Ad ve bilgi tek odakta okunur; düğmeler ayrıca TalkBack eylemi olarak da sunulur
            Column(
                Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                    customActions = listOfNotNull(
                        CustomAccessibilityAction(acEtiketi) { onAc(); true },
                        CustomAccessibilityAction(paylasEtiketi) { onPaylas(); true },
                        onSil?.let { sil -> CustomAccessibilityAction(silEtiketi) { sil(); true } },
                    )
                },
            ) {
                Text(ad, style = MaterialTheme.typography.titleSmall)
                Text(bilgi, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.xs),
            ) {
                FilledTonalButton(onClick = onAc, modifier = Modifier.semantics { contentDescription = acEtiketi }) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
                    Text(stringResource(Res.string.ac), Modifier.padding(start = MaterialTheme.bosluk.s))
                }
                OutlinedButton(onClick = onPaylas, modifier = Modifier.semantics { contentDescription = paylasEtiketi }) {
                    Icon(Icons.Outlined.Share, contentDescription = null)
                    Text(stringResource(Res.string.paylas), Modifier.padding(start = MaterialTheme.bosluk.s))
                }
                if (onSil != null) {
                    TextButton(onClick = onSil, modifier = Modifier.semantics { contentDescription = silEtiketi }) {
                        Icon(Icons.Outlined.Delete, contentDescription = null)
                        Text(stringResource(Res.string.sil), Modifier.padding(start = MaterialTheme.bosluk.s))
                    }
                }
            }
        }
    }
}

/**
 * Defter son üretimden beri değişmediyse Dışa Aktar ekranının üstünde
 * duran "Güncel belgeler hazır" kartı: son üretimin belgeleri yeniden
 * üretmeye gerek kalmadan doğrudan açılır ya da paylaşılır. Silme burada
 * yoktur; aşağıdaki tam listede durur.
 */
@Composable
fun GuncelBelgelerKarti(
    belgeler: List<UretilenBelge>,
    onAc: (UretilenBelge) -> Unit,
    onPaylas: (UretilenBelge) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (belgeler.isEmpty()) return
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(MaterialTheme.bosluk.l), verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.TaskAlt, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(
                    stringResource(Res.string.guncel_belgeler_basligi),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(start = MaterialTheme.bosluk.s).semantics { heading() },
                )
            }
            Text(
                stringResource(Res.string.guncel_belgeler_aciklama),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            for (b in belgeler) BelgeSatiri(b, onAc = { onAc(b) }, onPaylas = { onPaylas(b) }, onSil = null)
        }
    }
}
