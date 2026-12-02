package com.vktx71.tefsirdefteri.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.vktx71.tefsirdefteri.cekirdek.Sureler
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.baslik_surumlu
import com.vktx71.tefsirdefteri.kaynaklar.dinamik_renk
import com.vktx71.tefsirdefteri.kaynaklar.dinamik_renk_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.durum_acik
import com.vktx71.tefsirdefteri.kaynaklar.durum_kapali
import com.vktx71.tefsirdefteri.kaynaklar.gorunum_basligi
import com.vktx71.tefsirdefteri.kaynaklar.iskelet_bilgisi
import com.vktx71.tefsirdefteri.kaynaklar.tema_acik
import com.vktx71.tefsirdefteri.kaynaklar.tema_basligi
import com.vktx71.tefsirdefteri.kaynaklar.tema_koyu
import com.vktx71.tefsirdefteri.kaynaklar.tema_sistem
import com.vktx71.tefsirdefteri.kaynaklar.yuksek_kontrast
import com.vktx71.tefsirdefteri.kaynaklar.yuksek_kontrast_aciklama
import com.vktx71.tefsirdefteri.ui.tema.TemaSecimi
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import com.vktx71.tefsirdefteri.ui.tema.dinamikRenkDestekleniyor
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Görünüm tercihleri; kalıcı saklama Ayarlar ekranıyla (Aşama 3) gelecek. */
data class GorunumTercihleri(
    val tema: TemaSecimi = TemaSecimi.KOYU,
    val dinamikRenk: Boolean = true,
    val yuksekKontrast: Boolean = false,
)

/**
 * Aşama 1 iskelet ekranı: tema tokenlarının ve Koyu/Açık/Sisteme göre
 * geçişinin cihazda denenmesi için. Durumsuzdur; durum çağırandadır.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UygulamaKoku(
    surum: String,
    tercihler: GorunumTercihleri,
    onTercihlerDegisti: (GorunumTercihleri) -> Unit,
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(Res.string.baslik_surumlu, surum)) }) },
    ) { ic ->
        Column(
            Modifier
                .padding(ic)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = MaterialTheme.bosluk.l),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.xl),
        ) {
            Text(
                stringResource(Res.string.iskelet_bilgisi, Sureler.SURE_SAYISI, Sureler.TOPLAM_AYET),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari),
            )
            GorunumBolumu(tercihler, onTercihlerDegisti)
        }
    }
}

@Composable
private fun GorunumBolumu(t: GorunumTercihleri, degisti: (GorunumTercihleri) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
        Text(
            stringResource(Res.string.gorunum_basligi),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .padding(horizontal = MaterialTheme.bosluk.ekranKenari)
                .semantics { heading() },
        )
        Text(
            stringResource(Res.string.tema_basligi),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier
                .padding(horizontal = MaterialTheme.bosluk.ekranKenari)
                .semantics { heading() },
        )
        val secenekler: List<Pair<TemaSecimi, StringResource>> = listOf(
            TemaSecimi.KOYU to Res.string.tema_koyu,
            TemaSecimi.ACIK to Res.string.tema_acik,
            TemaSecimi.SISTEM to Res.string.tema_sistem,
        )
        SingleChoiceSegmentedButtonRow(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = MaterialTheme.bosluk.ekranKenari),
        ) {
            secenekler.forEachIndexed { i, (secim, ad) ->
                SegmentedButton(
                    selected = t.tema == secim,
                    onClick = { degisti(t.copy(tema = secim)) },
                    shape = SegmentedButtonDefaults.itemShape(i, secenekler.size),
                    label = { Text(stringResource(ad)) },
                )
            }
        }
        if (dinamikRenkDestekleniyor) {
            AnahtarSatiri(
                baslik = stringResource(Res.string.dinamik_renk),
                aciklama = stringResource(Res.string.dinamik_renk_aciklama),
                acik = t.dinamikRenk && !t.yuksekKontrast,
                etkin = !t.yuksekKontrast,
                degisti = { degisti(t.copy(dinamikRenk = it)) },
            )
        }
        AnahtarSatiri(
            baslik = stringResource(Res.string.yuksek_kontrast),
            aciklama = stringResource(Res.string.yuksek_kontrast_aciklama),
            acik = t.yuksekKontrast,
            degisti = { degisti(t.copy(yuksekKontrast = it)) },
        )
    }
}

/** Satırın tamamı tek odak birimi ve tek dokunma hedefidir; anahtar satırı izler. */
@Composable
private fun AnahtarSatiri(
    baslik: String,
    aciklama: String,
    acik: Boolean,
    degisti: (Boolean) -> Unit,
    etkin: Boolean = true,
) {
    val durum = stringResource(if (acik) Res.string.durum_acik else Res.string.durum_kapali)
    ListItem(
        supportingContent = { Text(aciklama) },
        trailingContent = { Switch(checked = acik, onCheckedChange = null, enabled = etkin) },
        modifier = Modifier
            .toggleable(value = acik, enabled = etkin, role = Role.Switch, onValueChange = degisti)
            .semantics { stateDescription = durum },
    ) {
        Text(baslik)
    }
}
