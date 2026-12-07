package com.vktx71.tefsirdefteri.ui.bilesen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.hatalilari_yeniden_dene
import com.vktx71.tefsirdefteri.kaynaklar.indirme_iptal_ayrinti
import com.vktx71.tefsirdefteri.kaynaklar.indirme_iptal_ediliyor
import com.vktx71.tefsirdefteri.kaynaklar.indirme_bekliyor
import com.vktx71.tefsirdefteri.kaynaklar.indirme_ilerleme
import com.vktx71.tefsirdefteri.kaynaklar.indirme_son_oge
import com.vktx71.tefsirdefteri.kaynaklar.indirme_tamamlandi_sayili
import com.vktx71.tefsirdefteri.kaynaklar.iptal
import com.vktx71.tefsirdefteri.kaynaklar.kapat
import com.vktx71.tefsirdefteri.kaynaklar.kutuk_bos
import com.vktx71.tefsirdefteri.kaynaklar.kutuk_bulunamayanlar
import com.vktx71.tefsirdefteri.kaynaklar.kutuk_hatalar
import com.vktx71.tefsirdefteri.kaynaklar.kutuk_indirilenler
import com.vktx71.tefsirdefteri.kaynaklar.onbellek_taraniyor
import com.vktx71.tefsirdefteri.kaynaklar.yeniden_dene
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import org.jetbrains.compose.resources.stringResource

/**
 * Arka plan indirmesinin ayrıntısı (Python `BackgroundDownloadDetailDialog`):
 * durum, ilerleme, önbellek tarama fazı ve indirme sürerken canlı akan üç
 * sekmeli kütük. Okumayı kesmeyen pencerede (masaüstü) ya da iletişim
 * kutusunda (Android) gösterilir; kendi kaydırmasını yapar.
 * Tamamlandığında sorunlu öğe varsa ilgili sekme kendiliğinden açılır.
 */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ColumnScope.IndirmeDetayIcerigi(
    isi: IndirmeIsi,
    onIptal: () -> Unit,
    onYenidenDene: () -> Unit,
    onKapat: () -> Unit,
) {
    val durum = isi.durum
    val kutuk = isi.kutuk
    var sekme by rememberSaveable { mutableStateOf(kutuk.acilacakSekme()) }
    val bitti = durum is IndirmeDurumu.Bitti
    LaunchedEffect(bitti) { if (bitti && kutuk.sorunVar) sekme = kutuk.acilacakSekme() }

    Column(
        Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.s)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s),
    ) {
        val metin = when {
            isi.taraniyor -> stringResource(Res.string.onbellek_taraniyor)
            durum is IndirmeDurumu.Suruyor -> stringResource(Res.string.indirme_ilerleme, durum.biten, durum.toplam)
            // Bitince başlık sekmelerdeki sayılardan kurulur: "hazır" sayısı ile toplam sekmelerle birebir tutar
            durum is IndirmeDurumu.Bitti -> stringResource(Res.string.indirme_tamamlandi_sayili, kutuk.sayi(KutukSekmesi.INDIRILENLER), kutuk.toplam)
            durum is IndirmeDurumu.IptalEdildi -> stringResource(Res.string.indirme_iptal_ayrinti, durum.biten, durum.toplam)
            durum is IndirmeDurumu.Hata -> durum.mesaj
            else -> stringResource(Res.string.indirme_bekliyor)
        }
        Text(metin, style = MaterialTheme.typography.titleMedium)
        when {
            isi.taraniyor -> LinearProgressIndicator(Modifier.fillMaxWidth().semantics { contentDescription = metin })
            durum is IndirmeDurumu.Suruyor -> LinearProgressIndicator(
                progress = { if (durum.toplam == 0) 1f else durum.biten.toFloat() / durum.toplam },
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = metin },
            )
        }
        if (durum is IndirmeDurumu.Suruyor) {
            durum.son?.let { Text(stringResource(Res.string.indirme_son_oge, it.etiket()), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (isi.iptalIstendi) Text(stringResource(Res.string.indirme_iptal_ediliyor), style = MaterialTheme.typography.bodyMedium)
        }
    }
    // Dar ekranda sekme adı kelime ortasından bölünmesin: tek satır, sığmazsa satır kaydırılır
    androidx.compose.material3.PrimaryScrollableTabRow(selectedTabIndex = sekme.ordinal, edgePadding = MaterialTheme.bosluk.xs) {
        for (s in KutukSekmesi.entries) {
            Tab(selected = s == sekme, onClick = { sekme = s }, text = { Text(kutukSekmeAdi(s, kutuk.sayi(s)), maxLines = 1, softWrap = false) })
        }
    }
    val bos = kutuk.sayi(sekme) == 0
    if (bos) {
        Text(
            stringResource(Res.string.kutuk_bos),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(MaterialTheme.bosluk.ekranKenari),
        )
    } else {
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            when (sekme) {
                KutukSekmesi.INDIRILENLER -> items(kutuk.indirilenler.toList()) { SatirMetni(it.etiket(), null) }
                KutukSekmesi.BULUNAMAYANLAR -> items(kutuk.bulunamayanlar.toList()) { BasarisizSatir(it) }
                KutukSekmesi.HATALAR -> items(kutuk.hatalar.toList()) { BasarisizSatir(it) }
            }
        }
    }
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.s),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s, androidx.compose.ui.Alignment.End),
    ) {
        if (durum is IndirmeDurumu.Suruyor) {
            TextButton(onClick = onIptal, enabled = !isi.iptalIstendi) {
                Icon(Icons.Outlined.Close, contentDescription = null)
                Text(stringResource(Res.string.iptal), Modifier.padding(start = MaterialTheme.bosluk.s))
            }
        }
        val hataSayisi = (durum as? IndirmeDurumu.Bitti)?.ozet?.hataAlanlar?.size ?: 0
        if (hataSayisi > 0 || durum is IndirmeDurumu.Hata || durum is IndirmeDurumu.IptalEdildi) {
            FilledTonalButton(onClick = onYenidenDene) {
                Icon(Icons.Outlined.Refresh, contentDescription = null)
                Text(
                    if (hataSayisi > 0) stringResource(Res.string.hatalilari_yeniden_dene, hataSayisi) else stringResource(Res.string.yeniden_dene),
                    Modifier.padding(start = MaterialTheme.bosluk.s),
                )
            }
        }
        TextButton(onClick = onKapat) { Text(stringResource(Res.string.kapat)) }
    }
}

@Composable
fun kutukSekmeAdi(s: KutukSekmesi, sayi: Int): String = stringResource(
    when (s) {
        KutukSekmesi.INDIRILENLER -> Res.string.kutuk_indirilenler
        KutukSekmesi.BULUNAMAYANLAR -> Res.string.kutuk_bulunamayanlar
        KutukSekmesi.HATALAR -> Res.string.kutuk_hatalar
    },
    sayi,
)
