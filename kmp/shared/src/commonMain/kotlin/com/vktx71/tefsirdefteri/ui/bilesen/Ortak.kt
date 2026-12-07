package com.vktx71.tefsirdefteri.ui.bilesen

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.durum_acik
import com.vktx71.tefsirdefteri.kaynaklar.durum_kapali
import com.vktx71.tefsirdefteri.kaynaklar.durum_secili_degil
import com.vktx71.tefsirdefteri.kaynaklar.hata_basligi
import com.vktx71.tefsirdefteri.kaynaklar.secili
import com.vktx71.tefsirdefteri.kaynaklar.yeniden_dene
import com.vktx71.tefsirdefteri.kaynaklar.yukleniyor
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import org.jetbrains.compose.resources.stringResource

/** Veri ekranlarının dört durumu. */
sealed interface EkranDurumu<out T> {
    data object Yukleniyor : EkranDurumu<Nothing>
    data class Hata(val mesaj: String) : EkranDurumu<Nothing>
    data class Dolu<T>(val veri: T) : EkranDurumu<T>
}

/** Ortalanmış, okunur genişlikte sütun; geniş ekranda satırlar sonsuz uzamaz. */
@Composable
fun IcerikSutunu(modifier: Modifier = Modifier, icerik: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = MaterialTheme.bosluk.icerikSutunu).fillMaxWidth()) { icerik() }
    }
}

@Composable
fun YukleniyorGorunumu(mesaj: String? = null, modifier: Modifier = Modifier) {
    val metin = mesaj ?: stringResource(Res.string.yukleniyor)
    Column(
        modifier.fillMaxSize().padding(MaterialTheme.bosluk.xl).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.l, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Text(metin, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    }
}

/** Boş durum: ne yapılacağını söyler, varsa eylem düğmesi taşır. */
@Composable
fun BosGorunum(
    ikon: ImageVector,
    baslik: String,
    aciklama: String,
    modifier: Modifier = Modifier,
    eylemEtiketi: String? = null,
    eylem: (() -> Unit)? = null,
    /** Kaydırılan içeriğin altına eklenecek boşluk (yüzen düğme açıklamayı örtmesin). */
    altBosluk: androidx.compose.ui.unit.Dp = androidx.compose.ui.unit.Dp(0f),
    /** Simge yerine gösterilecek görsel (boş okuma panelinde defter kapağı; Madde 33). */
    gorsel: androidx.compose.ui.graphics.ImageBitmap? = null,
    gorselAciklamasi: String? = null,
) {
    // Kısa alanda (dar telefon, yüksek büyütme, açık indirme şeridi) görsel küçülür ve
    // içerik kaydırılır; eylem düğmesine her boyutta ulaşılır
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxSize()) {
    val gorselSiniri = minOf(MaterialTheme.bosluk.kapakOnizleme, maxHeight * 0.3f)
    val kisa = maxHeight < androidx.compose.ui.unit.Dp(360f)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(if (kisa) MaterialTheme.bosluk.m else MaterialTheme.bosluk.xl).padding(bottom = altBosluk),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.m, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (gorsel != null) {
            androidx.compose.foundation.Image(
                gorsel,
                contentDescription = gorselAciklamasi,
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                modifier = Modifier.heightIn(max = gorselSiniri),
            )
        } else {
            Icon(ikon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        Text(
            baslik,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(aciklama, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (eylemEtiketi != null && eylem != null) {
            Button(onClick = eylem, modifier = Modifier.padding(top = MaterialTheme.bosluk.s)) { Text(eylemEtiketi) }
        }
    }
    }
}

@Composable
fun HataGorunumu(mesaj: String, onYenidenDene: (() -> Unit)?, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(MaterialTheme.bosluk.xl)
            .semantics(mergeDescendants = false) { liveRegion = LiveRegionMode.Assertive },
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.m, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        Text(
            stringResource(Res.string.hata_basligi),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        Text(mesaj, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        if (onYenidenDene != null) {
            FilledTonalButton(onClick = onYenidenDene) { Text(stringResource(Res.string.yeniden_dene)) }
        }
    }
}

/** Bölüm başlığı: TalkBack'te başlıktan başlığa atlanabilir. */
@Composable
fun BolumBasligi(metin: String, modifier: Modifier = Modifier, kenarli: Boolean = true) {
    Text(
        metin,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = if (kenarli) MaterialTheme.bosluk.ekranKenari else MaterialTheme.bosluk.sifir, vertical = MaterialTheme.bosluk.s)
            .semantics { heading() },
    )
}

/** İpuçlu simge düğmesi: yalnız simgeli düğme tek başına bırakılmaz. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IpucluDugme(
    ikon: ImageVector,
    aciklama: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    etkin: Boolean = true,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(aciklama) } },
        state = rememberTooltipState(),
    ) {
        IconButton(onClick = onClick, enabled = etkin, modifier = modifier) {
            Icon(ikon, contentDescription = aciklama)
        }
    }
}

/** Satırın tamamı tek odak birimi ve tek dokunma hedefidir; anahtar satırı izler. */
@Composable
fun AnahtarSatiri(
    baslik: String,
    aciklama: String?,
    acik: Boolean,
    degisti: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    etkin: Boolean = true,
) {
    val durum = stringResource(if (acik) Res.string.durum_acik else Res.string.durum_kapali)
    ListItem(
        headlineContent = { Text(baslik) },
        supportingContent = aciklama?.let { { Text(it) } },
        trailingContent = { Switch(checked = acik, onCheckedChange = null, enabled = etkin) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
            .toggleable(value = acik, enabled = etkin, role = Role.Switch, onValueChange = degisti)
            .semantics { stateDescription = durum },
    )
}

/** Tek seçimli liste satırı (radyo düğmesi satırı izler). */
@Composable
fun SecimSatiri(
    baslik: String,
    secili: Boolean,
    onSec: () -> Unit,
    modifier: Modifier = Modifier,
    aciklama: String? = null,
) {
    ListItem(
        headlineContent = { Text(baslik) },
        supportingContent = aciklama?.let { { Text(it) } },
        leadingContent = { RadioButton(selected = secili, onClick = null) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.selectable(selected = secili, role = Role.RadioButton, onClick = onSec),
    )
}

/**
 * Çoklu seçim satırı. [ekEylemler] TalkBack'in eylemler menüsünde
 * görünür (uzun basma ve kaydırma işlerinin erişilebilir karşılığı).
 */
@Composable
fun IsaretSatiri(
    baslik: String,
    secili: Boolean,
    degisti: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    aciklama: String? = null,
    ekEylemler: List<CustomAccessibilityAction> = emptyList(),
    sonIcerik: (@Composable () -> Unit)? = null,
) {
    val durum = stringResource(if (secili) Res.string.secili else Res.string.durum_secili_degil)
    ListItem(
        headlineContent = { Text(baslik) },
        supportingContent = aciklama?.let { { Text(it) } },
        leadingContent = { Checkbox(checked = secili, onCheckedChange = null) },
        trailingContent = sonIcerik,
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
            .toggleable(value = secili, role = Role.Checkbox, onValueChange = degisti)
            .semantics {
                stateDescription = durum
                if (ekEylemler.isNotEmpty()) customActions = ekEylemler
            },
    )
}

/** Kaydırılan bir sütunun içinde kullanılan kalıcı hata metni ve yeniden deneme düğmesi. */
@Composable
fun SatirIciHata(mesaj: String, onYenidenDene: (() -> Unit)?, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = MaterialTheme.bosluk.ekranKenari)
            .semantics { liveRegion = LiveRegionMode.Assertive },
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s),
    ) {
        Text(stringResource(Res.string.hata_basligi), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
        Text(mesaj, style = MaterialTheme.typography.bodyLarge)
        if (onYenidenDene != null) FilledTonalButton(onClick = onYenidenDene) { Text(stringResource(Res.string.yeniden_dene)) }
    }
}

/** Yazı ölçeği bu eşiği geçince yan yana dizilen denetimler alt alta geçer. */
const val BUYUK_YAZI_ESIGI = 1.5f

/** Sistem yazı ölçeği büyük mü (1.5 ve üstü). */
@Composable
fun buyukYaziMi(): Boolean = LocalDensity.current.fontScale >= BUYUK_YAZI_ESIGI
