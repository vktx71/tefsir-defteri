package com.vktx71.tefsirdefteri.masaustu

import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.NavigateBefore
import androidx.compose.material.icons.automirrored.outlined.NavigateNext
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.TextDecrease
import androidx.compose.material.icons.outlined.TextIncrease
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import com.vktx71.tefsirdefteri.cekirdek.OkumaSekmesi
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.bolumu_indir
import com.vktx71.tefsirdefteri.kaynaklar.icerik_indirilmemis
import com.vktx71.tefsirdefteri.kaynaklar.icerik_kaynakta_yok
import com.vktx71.tefsirdefteri.kaynaklar.ms_etkin_panel
import com.vktx71.tefsirdefteri.kaynaklar.ms_panel_adi
import com.vktx71.tefsirdefteri.kaynaklar.ms_panel_bos_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.ms_panel_bos_baslik
import com.vktx71.tefsirdefteri.kaynaklar.ms_panel_kapat_adli
import com.vktx71.tefsirdefteri.kaynaklar.ms_panel_olcegi
import com.vktx71.tefsirdefteri.kaynaklar.onceki_bolum
import com.vktx71.tefsirdefteri.kaynaklar.sekmeyi_kapat
import com.vktx71.tefsirdefteri.kaynaklar.sekmeyi_kapat_adli
import com.vktx71.tefsirdefteri.kaynaklar.sonraki_bolum
import com.vktx71.tefsirdefteri.kaynaklar.yazi_buyut
import com.vktx71.tefsirdefteri.kaynaklar.yazi_kucult
import com.vktx71.tefsirdefteri.kaynaklar.yok_say
import com.vktx71.tefsirdefteri.kaynaklar.yok_sayildi
import com.vktx71.tefsirdefteri.kaynaklar.yok_sayildi_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.yok_saymayi_geri_al
import com.vktx71.tefsirdefteri.okuma.DefterAgaci
import com.vktx71.tefsirdefteri.okuma.OkumaPaneliDurumu
import com.vktx71.tefsirdefteri.okuma.PanelDuzeni
import com.vktx71.tefsirdefteri.ui.bilesen.BolumIndirmeDurumu
import com.vktx71.tefsirdefteri.ui.bilesen.BosGorunum
import com.vktx71.tefsirdefteri.ui.bilesen.HataGorunumu
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeDurumu
import com.vktx71.tefsirdefteri.ui.bilesen.IpucluDugme
import com.vktx71.tefsirdefteri.ui.bilesen.YukleniyorGorunumu
import com.vktx71.tefsirdefteri.ui.bilesen.sebepMetni
import com.vktx71.tefsirdefteri.ui.defter.DefterModeli
import com.vktx71.tefsirdefteri.ui.defter.IcerikDurumu
import com.vktx71.tefsirdefteri.ui.defter.OkumaMetni
import com.vktx71.tefsirdefteri.ui.defter.bolumDurumuMetni
import com.vktx71.tefsirdefteri.ui.defter.sekmeEtiketi
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import com.vktx71.tefsirdefteri.ui.tema.koyuMu
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Tek okuma paneli (Python ReaderPanel): üstte panel adı, kendi sekme
 * çubuğu ve paneli kapatma düğmesi; altında panele özel araç çubuğu
 * (önceki/sonraki bölüm, yazı boyutu, yok sayma) ve etkin sekmenin
 * metni. Panele tıklamak ya da odaklanmak onu etkin panel yapar.
 */
@Composable
fun OkumaPaneliGorunumu(
    k: UygulamaKapsayici,
    model: DefterModeli,
    indeks: Int,
    pd: OkumaPaneliDurumu,
    etkin: Boolean,
    odakta: Boolean,
    komsuOnce: Boolean,
    komsuSonra: Boolean,
    tekPanel: Boolean,
    tefsirAdi: (String) -> String,
    odak: FocusRequester,
    sira: List<OkumaSekmesi>,
    onDuzen: ((PanelDuzeni) -> PanelDuzeni) -> Unit,
    onOdaklandi: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val panelAdi = stringResource(Res.string.ms_panel_adi, indeks + 1)
    val etkinMetni = stringResource(Res.string.ms_etkin_panel)
    Column(
        modifier
            .pointerInput(indeks) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        if (e.type == PointerEventType.Press) onOdaklandi()
                    }
                }
            }
            .onFocusChanged { if (it.hasFocus) onOdaklandi() }
            .focusRequester(odak)
            .focusable()
            .semantics {
                paneTitle = panelAdi
                if (etkin) stateDescription = etkinMetni
            },
    ) {
        PanelBasligi(pd, indeks, panelAdi, etkin, odakta, tekPanel, tefsirAdi, onDuzen)
        HorizontalDivider()
        val s = pd.etkinSekme
        if (s == null) {
            BosGorunum(
                ikon = Icons.AutoMirrored.Outlined.MenuBook,
                baslik = stringResource(Res.string.ms_panel_bos_baslik),
                aciklama = stringResource(Res.string.ms_panel_bos_aciklama),
                eylemEtiketi = null,
                eylem = null,
            )
            return@Column
        }
        PanelAracCubugu(k, model, indeks, pd, s, komsuOnce, komsuSonra, tefsirAdi, sira, onDuzen)
        HorizontalDivider()
        Box(Modifier.weight(1f).fillMaxWidth()) { PanelIcerigi(k, model, s, pd.olcek) }
    }
}

@Composable
private fun PanelBasligi(
    pd: OkumaPaneliDurumu,
    indeks: Int,
    panelAdi: String,
    etkin: Boolean,
    odakta: Boolean,
    tekPanel: Boolean,
    tefsirAdi: (String) -> String,
    onDuzen: ((PanelDuzeni) -> PanelDuzeni) -> Unit,
) {
    val renk = when {
        odakta -> MaterialTheme.colorScheme.primaryContainer
        etkin -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    Surface(color = renk) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                panelAdi,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.m).semantics {
                    heading()
                    selected = etkin
                },
            )
            if (pd.sekmeler.isNotEmpty()) {
                SekmeCubugu(pd, indeks, tefsirAdi, onDuzen, Modifier.weight(1f))
            } else {
                Spacer(Modifier.weight(1f))
            }
            // Tek panel kapatılınca sekmeleri boşaltılır; panel her zaman en az birdir
            IpucluDugme(
                Icons.Outlined.Close,
                stringResource(Res.string.ms_panel_kapat_adli, panelAdi),
                { onDuzen { it.panelKapat(indeks) } },
                etkin = !tekPanel || pd.sekmeler.isNotEmpty(),
            )
        }
    }
}

/** Panelin kendi sekmeleri; her sekmede kapatma düğmesi ve erişilebilir kapatma eylemi. */
@Composable
private fun SekmeCubugu(
    pd: OkumaPaneliDurumu,
    indeks: Int,
    tefsirAdi: (String) -> String,
    onDuzen: ((PanelDuzeni) -> PanelDuzeni) -> Unit,
    modifier: Modifier,
) {
    val kapatEtiketi = stringResource(Res.string.sekmeyi_kapat)
    PrimaryScrollableTabRow(
        selectedTabIndex = pd.etkin.coerceIn(0, pd.sekmeler.lastIndex),
        modifier = modifier,
        edgePadding = MaterialTheme.bosluk.s,
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
    ) {
        pd.sekmeler.forEachIndexed { j, s ->
            val etiket = sekmeEtiketi(s, tefsirAdi(s.tefsir))
            Tab(
                selected = j == pd.etkin,
                onClick = { onDuzen { it.sekmeSec(indeks, j) } },
                modifier = Modifier.semantics {
                    customActions = listOf(CustomAccessibilityAction(kapatEtiketi) { onDuzen { it.sekmeKapat(indeks, j) }; true })
                },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = MaterialTheme.bosluk.m)) {
                    Text(etiket, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
                    IpucluDugme(Icons.Outlined.Close, stringResource(Res.string.sekmeyi_kapat_adli, etiket), { onDuzen { it.sekmeKapat(indeks, j) } })
                }
            }
        }
    }
}

@Composable
private fun PanelAracCubugu(
    k: UygulamaKapsayici,
    model: DefterModeli,
    indeks: Int,
    pd: OkumaPaneliDurumu,
    s: OkumaSekmesi,
    komsuOnce: Boolean,
    komsuSonra: Boolean,
    tefsirAdi: (String) -> String,
    sira: List<OkumaSekmesi>,
    onDuzen: ((PanelDuzeni) -> PanelDuzeni) -> Unit,
) {
    val defter = model.defter ?: return
    val kapsam = rememberCoroutineScope()
    val yokSayildi = defter.yokSayildiMi(s.tefsir, s.ayet.sure, s.ayet.ayet)
    Column(Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.bosluk.m, vertical = MaterialTheme.bosluk.xs)) {
        Text(
            "${DefterAgaci.sureAdi(s.ayet.sure)} ${s.ayet.ayet}",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(tefsirAdi(s.tefsir), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            IpucluDugme(Icons.AutoMirrored.Outlined.NavigateBefore, stringResource(Res.string.onceki_bolum), { onDuzen { it.komsuyaGec(indeks, sira, -1) } }, etkin = komsuOnce)
            IpucluDugme(Icons.AutoMirrored.Outlined.NavigateNext, stringResource(Res.string.sonraki_bolum), { onDuzen { it.komsuyaGec(indeks, sira, 1) } }, etkin = komsuSonra)
            IpucluDugme(
                Icons.Outlined.TextDecrease, stringResource(Res.string.yazi_kucult),
                { onDuzen { it.olcekDegistir(indeks, -1) } }, etkin = pd.olcek > PanelDuzeni.EN_KUCUK_OLCEK,
            )
            // Görünen metin kısa, ekran okuyucu tam açıklamayı duyar
            val yuzde = "${(pd.olcek * 100).roundToInt()}%"
            val olcekAciklamasi = stringResource(Res.string.ms_panel_olcegi, yuzde)
            Text(
                yuzde,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.semantics {
                    contentDescription = olcekAciklamasi
                    liveRegion = LiveRegionMode.Polite
                },
            )
            IpucluDugme(
                Icons.Outlined.TextIncrease, stringResource(Res.string.yazi_buyut),
                { onDuzen { it.olcekDegistir(indeks, 1) } }, etkin = pd.olcek < PanelDuzeni.EN_BUYUK_OLCEK,
            )
            val yokSayEtiketi = stringResource(if (yokSayildi) Res.string.yok_saymayi_geri_al else Res.string.yok_say)
            val durum = if (yokSayildi) stringResource(Res.string.yok_sayildi) else ""
            IpucluDugme(
                if (yokSayildi) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                yokSayEtiketi,
                { kapsam.launch { model.yokSaymayiDegistir(s) } },
                modifier = Modifier.semantics { if (durum.isNotEmpty()) stateDescription = durum },
            )
        }
        if (yokSayildi) {
            Text(
                stringResource(Res.string.yok_sayildi_aciklama),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

/** Etkin sekmenin içeriği; indirilmemişse panelden indirilebilir. */
@Composable
private fun PanelIcerigi(k: UygulamaKapsayici, model: DefterModeli, s: OkumaSekmesi, panelOlcegi: Float) {
    val kapsam = rememberCoroutineScope()
    val ayarlar = k.ayarlar
    val koyu = ayarlar.tema.koyuMu()
    val indirmeBitti = model.indirme.durum is IndirmeDurumu.Bitti
    val bolumDurumu = model.bolumDurumu(s)
    val icerik by produceState<IcerikDurumu>(IcerikDurumu.Yukleniyor, s, indirmeBitti, bolumDurumu, model.icerikSurumu) {
        value = IcerikDurumu.Yukleniyor
        value = model.icerikOku(s)
    }
    when (val i = icerik) {
        IcerikDurumu.Yukleniyor -> YukleniyorGorunumu()
        IcerikDurumu.Indirilmemis -> {
            val indiriyor = model.indirme.durum is IndirmeDurumu.Suruyor
            val sirada = bolumDurumu == BolumIndirmeDurumu.INDIRILIYOR || bolumDurumu == BolumIndirmeDurumu.SIRADA
            BosGorunum(
                ikon = Icons.Outlined.Download,
                baslik = if (sirada) bolumDurumuMetni(bolumDurumu) else stringResource(Res.string.icerik_indirilmemis),
                aciklama = (model.indirme.durum as? IndirmeDurumu.Bitti)?.ozet?.let { o ->
                    (o.hataAlanlar + o.bulunamayanlar).firstOrNull { it.oge.ayet == s.ayet }?.let { sebepMetni(it.sebep) }
                } ?: "",
                eylemEtiketi = if (indiriyor) null else stringResource(Res.string.bolumu_indir),
                eylem = if (indiriyor) null else { { kapsam.launch { model.bolumuIndir(s) } } },
            )
        }
        IcerikDurumu.KaynaktaYok -> BosGorunum(Icons.AutoMirrored.Outlined.MenuBook, stringResource(Res.string.icerik_kaynakta_yok), "")
        is IcerikDurumu.Hata -> HataGorunumu(i.mesaj, { kapsam.launch { model.yukle() } })
        is IcerikDurumu.Metin -> OkumaMetni(i, koyu, ayarlar.okumaOlcegi * panelOlcegi, ayarlar.okumaYaziTipi)
    }
}
