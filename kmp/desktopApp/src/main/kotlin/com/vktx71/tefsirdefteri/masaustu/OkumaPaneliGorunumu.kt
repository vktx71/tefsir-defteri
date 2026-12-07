package com.vktx71.tefsirdefteri.masaustu

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vktx71.tefsirdefteri.kaynaklar.*
import com.vktx71.tefsirdefteri.kaynaklar.agac_yeni_panelde_ac
import com.vktx71.tefsirdefteri.kaynaklar.ms_acik_sekmeler
import com.vktx71.tefsirdefteri.kaynaklar.ms_diger_sekmeleri_kapat
import com.vktx71.tefsirdefteri.kaynaklar.ms_sekme_sayaci
import com.vktx71.tefsirdefteri.ui.bilesen.sagTiklama
import com.vktx71.tefsirdefteri.ui.tema.kapUstuMetinDugmesiRenkleri
import com.vktx71.tefsirdefteri.ui.tema.kapUstuRengi
import kotlinx.coroutines.CoroutineScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.vktx71.tefsirdefteri.kaynaklar.ms_aramayi_kapat
import com.vktx71.tefsirdefteri.kaynaklar.ms_eslesme_sayaci
import com.vktx71.tefsirdefteri.kaynaklar.ms_eslesme_yok
import com.vktx71.tefsirdefteri.kaynaklar.ms_metinde_ara_alani
import com.vktx71.tefsirdefteri.kaynaklar.ms_onceki_eslesme
import com.vktx71.tefsirdefteri.kaynaklar.ms_sonraki_eslesme
import com.vktx71.tefsirdefteri.ui.defter.MetinArayici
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
import com.vktx71.tefsirdefteri.kaynaklar.ilk_bolumden_basla
import com.vktx71.tefsirdefteri.kaynaklar.kapak_onizleme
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
import com.vktx71.tefsirdefteri.ui.defter.MetinAramaCubugu
import com.vktx71.tefsirdefteri.ui.defter.bolumDurumuMetni
import com.vktx71.tefsirdefteri.ui.defter.sekmeEtiketi
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import com.vktx71.tefsirdefteri.ui.tema.koyuMu
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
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
    /** Panelden başlatılan indirme ekran kapsamında sürer; sekme kapanınca kesilmez. */
    isKapsami: CoroutineScope,
    modifier: Modifier = Modifier,
    /** Ctrl+F sayacı: her artışta metin içi arama çubuğu açılır ve odak alır. */
    aramaIstegi: Int = 0,
    /** F3 / Shift+F3 isteği (sayaç, yön); arama kapalıysa açar, açıksa eşleşmeler arasında gezer. */
    eslesmeIstegi: Pair<Int, Int> = 0 to 1,
    panelSayisi: Int = 1,
    /**
     * Pencere Esc'sini önce bu panele verir (KomutYonlendirici.escIsleyicisiEkle):
     * arama çubuğu açıkken ya da tümü seçiliyken Esc tam ekrandan çıkmadan önce onu kapatır.
     */
    escKaydi: ((() -> Boolean) -> (() -> Unit))? = null,
) {
    var aramaAcik by remember { mutableStateOf(false) }
    // Ctrl+A: tembel listede ekran dışı paragraflar dahil bütün bölüm seçili sayılır (Madde 35)
    var tumuSecili by remember { mutableStateOf(false) }
    if (escKaydi != null && (aramaAcik || tumuSecili)) {
        androidx.compose.runtime.DisposableEffect(escKaydi) {
            val kaldir = escKaydi {
                when {
                    aramaAcik -> { aramaAcik = false; runCatching { odak.requestFocus() }; true }
                    tumuSecili -> { tumuSecili = false; true }
                    else -> false
                }
            }
            onDispose { kaldir() }
        }
    }
    var kopyaIstegi by remember { mutableIntStateOf(0) }
    var aramaOdakta by remember { mutableStateOf(false) }
    var sorgu by remember { mutableStateOf(TextFieldValue("")) }
    var etkinEslesme by remember { mutableIntStateOf(0) }
    var eslesmeSayisi by remember { mutableIntStateOf(0) }
    // Panel yeniden kurulunca (Ayarlar'dan dönüş) eski istek aramayı kendiliğinden açmasın
    var islenenIstek by remember { mutableIntStateOf(aramaIstegi) }
    LaunchedEffect(aramaIstegi) {
        if (aramaIstegi > islenenIstek) {
            islenenIstek = aramaIstegi
            aramaAcik = true
            // Yeniden Ctrl+F: önceki sorgu seçili gelir, hemen üzerine yazılabilir
            sorgu = sorgu.copy(selection = TextRange(0, sorgu.text.length))
        }
    }
    var islenenEslesme by remember { mutableIntStateOf(eslesmeIstegi.first) }
    val panelAdi = stringResource(Res.string.ms_panel_adi, indeks + 1)
    val tumunuSecEtiketi = stringResource(Res.string.tumunu_sec)
    val tumunuKopyalaEtiketi = stringResource(Res.string.tumunu_kopyala)
    val etkinMetni = stringResource(Res.string.ms_etkin_panel)
    Column(
        modifier
            .pointerInput(indeks) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        // Sağ tık seçimi bozmaz: "Tümünü seç"ten sonra bağlam menüsünden kopyalanabilsin (Carbon O-2)
                        if (e.type == PointerEventType.Press) { onOdaklandi(); if (!e.buttons.isSecondaryPressed) tumuSecili = false }
                    }
                }
            }
            .onFocusChanged { if (it.hasFocus) onOdaklandi() }
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown || aramaOdakta) return@onPreviewKeyEvent false
                when {
                    e.isCtrlPressed && e.key == Key.A && pd.etkinSekme != null -> { tumuSecili = true; true }
                    e.isCtrlPressed && e.key == Key.C && tumuSecili -> { kopyaIstegi++; true }
                    e.key == Key.Escape && tumuSecili -> { tumuSecili = false; true }
                    else -> { if (!e.isCtrlPressed && !e.isShiftPressed) tumuSecili = false; false }
                }
            }
            .focusRequester(odak)
            .focusable()
            .semantics {
                paneTitle = panelAdi
                if (etkin) stateDescription = etkinMetni
            },
    ) {
        PanelBasligi(pd, indeks, panelAdi, etkin, odakta, tekPanel, tefsirAdi, onDuzen, panelSayisi)
        HorizontalDivider()
        val s = pd.etkinSekme
        if (s == null) {
            // Boş panelde defter kapağı ve "İlk ayetten başla" (Python boş okuma paneli; Madde 33)
            val defter = model.defter
            val ilk = remember(defter) { defter?.let { com.vktx71.tefsirdefteri.okuma.DefterAgaci.okumaSirasi(it).firstOrNull() } }
            BosGorunum(
                ikon = Icons.AutoMirrored.Outlined.MenuBook,
                baslik = stringResource(Res.string.ms_panel_bos_baslik),
                aciklama = stringResource(Res.string.ms_panel_bos_aciklama),
                eylemEtiketi = if (ilk != null) stringResource(Res.string.ilk_bolumden_basla) else null,
                eylem = ilk?.let { b -> { onDuzen { d -> d.panelSec(indeks).sekmeAc(b, indeks) }; isKapsami.launch { model.eksikseIndir(b) } } },
                gorsel = com.vktx71.tefsirdefteri.ui.defter.kapakOnizlemesi(k, model),
                gorselAciklamasi = stringResource(Res.string.kapak_onizleme),
            )
            return@Column
        }
        PanelAracCubugu(k, model, indeks, pd, s, komsuOnce, komsuSonra, tefsirAdi, sira, onDuzen)
        HorizontalDivider()
        // Sekme değişince arama ilk eşleşmeden başlar
        LaunchedEffect(s) { etkinEslesme = 0; eslesmeSayisi = 0; tumuSecili = false }
        LaunchedEffect(eslesmeIstegi) {
            if (eslesmeIstegi.first > islenenEslesme) {
                islenenEslesme = eslesmeIstegi.first
                if (!aramaAcik || sorgu.text.isBlank()) aramaAcik = true
                else etkinEslesme = MetinArayici.komsu(etkinEslesme, eslesmeSayisi, eslesmeIstegi.second)
            }
        }
        if (aramaAcik) Box(Modifier.onFocusChanged { aramaOdakta = it.hasFocus }) {
            MetinAramaCubugu(
                sorgu = sorgu,
                onSorgu = { yeni -> if (yeni.text != sorgu.text) etkinEslesme = 0; sorgu = yeni },
                etkin = etkinEslesme,
                sayi = eslesmeSayisi,
                istek = aramaIstegi,
                onGit = { yon -> etkinEslesme = MetinArayici.komsu(etkinEslesme, eslesmeSayisi, yon) },
                onKapat = {
                    aramaAcik = false
                    runCatching { odak.requestFocus() }
                },
            )
        }
        if (aramaAcik) {
            HorizontalDivider()
        }
        // Sağ tık menüsü seçim olmadan da "Tümünü seç / Tümünü kopyala" sunar (Madde 35).
        // Metnin seçim kapsayıcısı sağ tıkı kendi menüsüyle karşıladığından öğeler
        // ContextMenuDataProvider ile o menüye de eklenir; dış alan boş listeyle yalnız bunları gösterir.
        Box(Modifier.weight(1f).fillMaxWidth()) {
        androidx.compose.foundation.ContextMenuDataProvider(items = {
            listOf(
                androidx.compose.foundation.ContextMenuItem(tumunuSecEtiketi) { tumuSecili = true },
                androidx.compose.foundation.ContextMenuItem(tumunuKopyalaEtiketi) { kopyaIstegi++ },
            )
        }) {
        androidx.compose.foundation.ContextMenuArea(items = { emptyList() }) {
        Box(Modifier.fillMaxSize()) {
            PanelIcerigi(
                k, model, s, pd.kimlik, pd.olcek, isKapsami,
                tumuSecili = tumuSecili,
                kopyaIstegi = kopyaIstegi,
                arama = if (aramaAcik) sorgu.text else "",
                etkinEslesme = etkinEslesme,
                onEslesmeSayisi = { n ->
                    eslesmeSayisi = n
                    if (etkinEslesme >= n) etkinEslesme = 0
                },
            )
        }
        }
        }
        }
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
    panelSayisi: Int,
) {
    val renk = when {
        odakta -> MaterialTheme.colorScheme.primaryContainer
        etkin -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    // Başlıktaki her yazı ve simge kabın kendi rengini alır (yüksek kontrastta da okunur)
    Surface(color = renk, contentColor = MaterialTheme.colorScheme.kapUstuRengi(renk)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                panelAdi,
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.m).semantics {
                    heading()
                    selected = etkin
                },
            )
            if (pd.sekmeler.isNotEmpty()) {
                SekmeListesi(pd, indeks, tefsirAdi, onDuzen)
                SekmeCubugu(pd, indeks, panelSayisi, tefsirAdi, onDuzen, Modifier.weight(1f))
            } else {
                Spacer(Modifier.weight(1f))
            }
            // Sekme kapatma düğmesiyle karışmasın diye panel kapatma ayrı durur
            VerticalDivider(Modifier.height(MaterialTheme.bosluk.xl).padding(horizontal = MaterialTheme.bosluk.xs))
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

/**
 * Sekme sayacı ("2/5") ve bütün açık sekmelerin açılır listesi. Dar
 * panelde sekme çubuğu tek sekme gösterse de kaç sekme olduğu ve
 * hangisinde durulduğu görülür; gizli sekmeye listeden geçilir.
 */
@Composable
private fun SekmeListesi(
    pd: OkumaPaneliDurumu,
    indeks: Int,
    tefsirAdi: (String) -> String,
    onDuzen: ((PanelDuzeni) -> PanelDuzeni) -> Unit,
) {
    var acik by remember { mutableStateOf(false) }
    val sayac = stringResource(Res.string.ms_sekme_sayaci, pd.etkin + 1, pd.sekmeler.size)
    val aciklama = stringResource(Res.string.ms_acik_sekmeler, pd.sekmeler.size)
    Box {
        TextButton(
            onClick = { acik = true },
            colors = kapUstuMetinDugmesiRenkleri(),
            modifier = Modifier.semantics { contentDescription = "$aciklama, $sayac" },
        ) {
            Text(sayac, style = MaterialTheme.typography.labelLarge)
            Icon(Icons.Outlined.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = acik, onDismissRequest = { acik = false }) {
            pd.sekmeler.forEachIndexed { j, s ->
                val etiket = sekmeEtiketi(s, tefsirAdi(s.tefsir))
                DropdownMenuItem(
                    text = { Text(etiket, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = LISTE_ETIKETI_EN_GENIS)) },
                    onClick = { acik = false; onDuzen { it.sekmeSec(indeks, j) } },
                    leadingIcon = if (j == pd.etkin) { { Icon(Icons.Outlined.Check, contentDescription = null) } } else null,
                    modifier = Modifier.semantics { selected = j == pd.etkin },
                )
            }
        }
    }
}

/**
 * Panelin kendi sekmeleri; her sekmede kapatma düğmesi, sağ tık menüsü
 * (kapat, diğerlerini kapat, yeni panelde aç), orta tıkla kapatma ve aynı
 * eylemler ekran okuyucu için özel eylem olarak.
 */
@Composable
private fun SekmeCubugu(
    pd: OkumaPaneliDurumu,
    indeks: Int,
    panelSayisi: Int,
    tefsirAdi: (String) -> String,
    onDuzen: ((PanelDuzeni) -> PanelDuzeni) -> Unit,
    modifier: Modifier,
) {
    val kapatEtiketi = stringResource(Res.string.sekmeyi_kapat)
    val digerleriEtiketi = stringResource(Res.string.ms_diger_sekmeleri_kapat)
    val yeniPanelEtiketi = stringResource(Res.string.agac_yeni_panelde_ac)
    val solaEtiketi = stringResource(Res.string.sekmeyi_sola_tasi)
    val sagaEtiketi = stringResource(Res.string.sekmeyi_saga_tasi)
    val sonrakiPanelEtiketi = stringResource(Res.string.sekmeyi_sonraki_panele_tasi)
    val oncekiPanelEtiketi = stringResource(Res.string.sekmeyi_onceki_panele_tasi)
    val esik = with(androidx.compose.ui.platform.LocalDensity.current) { 48.dp.toPx() }
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val yazi = LocalContentColor.current
    val secili = pd.etkin.coerceIn(0, pd.sekmeler.lastIndex)
    var menu by remember { mutableStateOf<Int?>(null) }
    // Dar panelde etiket sabit 220 dp'ye uzanıp kenarda kesilmesin: çubuğun genişliğine göre üç noktayla kısalır
    BoxWithConstraints(modifier) {
    val etiketEnGenis = minOf(SEKME_ETIKETI_EN_GENIS, (maxWidth - SEKME_SABIT_PAYI).coerceAtLeast(SEKME_ETIKETI_EN_DAR))
    PrimaryScrollableTabRow(
        selectedTabIndex = secili,
        modifier = Modifier.fillMaxWidth(),
        edgePadding = MaterialTheme.bosluk.s,
        containerColor = Color.Transparent,
        contentColor = yazi,
        indicator = {
            TabRowDefaults.PrimaryIndicator(
                Modifier.tabIndicatorOffset(secili, matchContentSize = false),
                width = Dp.Unspecified,
                color = yazi,
            )
        },
    ) {
        pd.sekmeler.forEachIndexed { j, s ->
            val etiket = sekmeEtiketi(s, tefsirAdi(s.tefsir))
            val kapat = { onDuzen { it.sekmeKapat(indeks, j) } }
            val digerleri = { onDuzen { it.digerSekmeleriKapat(indeks, j) } }
            val yeniPanel = { onDuzen { it.panelSec(indeks).yeniPaneldeAc(s) } }
            // Sekme sırası ve paneller arası taşıma (Madde 42): menü, ekran okuyucu eylemi ve fareyle sürükleme
            val tasimalar = buildList {
                if (j > 0) add(solaEtiketi to { onDuzen { it.sekmeyiKaydir(indeks, j, -1) } })
                if (j < pd.sekmeler.lastIndex) add(sagaEtiketi to { onDuzen { it.sekmeyiKaydir(indeks, j, 1) } })
                if (indeks > 0) add(oncekiPanelEtiketi to { onDuzen { it.sekmeyiPaneleTasi(indeks, j, indeks - 1) } })
                if (indeks < panelSayisi - 1) add(sonrakiPanelEtiketi to { onDuzen { it.sekmeyiPaneleTasi(indeks, j, indeks + 1) } })
            }
            val guncelJ = androidx.compose.runtime.rememberUpdatedState(j)
            val guncelSayi = androidx.compose.runtime.rememberUpdatedState(pd.sekmeler.size)
            androidx.compose.runtime.key(s.ayet, s.tefsir) {
            Box(
                Modifier.pointerInput(indeks) {
                    var birikim = 0f
                    detectHorizontalDragGestures(onDragEnd = { birikim = 0f }, onDragCancel = { birikim = 0f }) { degisim, d ->
                        degisim.consume()
                        birikim += if (rtl) -d else d
                        val su = guncelJ.value
                        if (birikim > esik && su < guncelSayi.value - 1) { onDuzen { it.sekmeyiKaydir(indeks, su, 1) }; birikim = 0f }
                        else if (birikim < -esik && su > 0) { onDuzen { it.sekmeyiKaydir(indeks, su, -1) }; birikim = 0f }
                    }
                },
            ) {
                Tab(
                    selected = j == pd.etkin,
                    onClick = { onDuzen { it.sekmeSec(indeks, j) } },
                    selectedContentColor = yazi,
                    unselectedContentColor = yazi,
                    modifier = Modifier
                        .sagTiklama { menu = j }
                        .ortaTiklama(kapat)
                        .semantics {
                            customActions = buildList {
                                add(CustomAccessibilityAction(kapatEtiketi) { kapat(); true })
                                if (pd.sekmeler.size > 1) add(CustomAccessibilityAction(digerleriEtiketi) { digerleri(); true })
                                add(CustomAccessibilityAction(yeniPanelEtiketi) { yeniPanel(); true })
                                tasimalar.forEach { (etiket, eylem) -> add(CustomAccessibilityAction(etiket) { eylem(); true }) }
                            }
                        },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = MaterialTheme.bosluk.m)) {
                        Text(
                            etiket, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.widthIn(max = etiketEnGenis),
                        )
                        IpucluDugme(Icons.Outlined.Close, stringResource(Res.string.sekmeyi_kapat_adli, etiket), kapat)
                    }
                }
                DropdownMenu(expanded = menu == j, onDismissRequest = { menu = null }) {
                    DropdownMenuItem(
                        text = { Text(kapatEtiketi) },
                        onClick = { menu = null; kapat() },
                        leadingIcon = { Icon(Icons.Outlined.Close, contentDescription = null) },
                    )
                    if (pd.sekmeler.size > 1) {
                        DropdownMenuItem(
                            text = { Text(digerleriEtiketi) },
                            onClick = { menu = null; digerleri() },
                            leadingIcon = { Icon(Icons.Outlined.ClearAll, contentDescription = null) },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(yeniPanelEtiketi) },
                        onClick = { menu = null; yeniPanel() },
                        leadingIcon = { Icon(Icons.Outlined.ViewColumn, contentDescription = null) },
                    )
                    tasimalar.forEach { (etiket, eylem) ->
                        DropdownMenuItem(text = { Text(etiket) }, onClick = { menu = null; eylem() })
                    }
                }
            }
            }
        }
    }
    }
}

/** Dar panelde tek sekme bütün çubuğu kaplamasın diye etiket genişliği sınırı. */
private val SEKME_ETIKETI_EN_GENIS = 220.dp

/** Dar panelde sekme etiketinin inebileceği en küçük genişlik. */
private val SEKME_ETIKETI_EN_DAR = 48.dp

/** Sekmede etiket dışındaki yer: kapatma düğmesi, iç boşluk ve çubuk kenar payları. */
private val SEKME_SABIT_PAYI = 84.dp

/** Açık sekmeler listesinde uzun adların kısaldığı genişlik. */
private val LISTE_ETIKETI_EN_GENIS = 360.dp

/** Farenin orta düğmesiyle tıklama (tarayıcılardaki gibi sekme kapatma). */
private fun Modifier.ortaTiklama(onOrtaTik: () -> Unit): Modifier = pointerInput(onOrtaTik) {
    awaitPointerEventScope {
        while (true) {
            val olay = awaitPointerEvent()
            if (olay.type == PointerEventType.Press && olay.buttons.isTertiaryPressed) {
                olay.changes.forEach { it.consume() }
                onOrtaTik()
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
        // Panel başlığında mezhep ve kaynak da görünür (Madde 38)
        val tamAd = com.vktx71.tefsirdefteri.ui.secim.tefsirTamAdiSaglayici(k.kaynaklar.katalog)
        Text(tamAd(s.tefsir), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            IpucluDugme(Icons.AutoMirrored.Outlined.NavigateBefore, stringResource(Res.string.onceki_bolum), { onDuzen { d -> model.defter?.let { d.komsuyaGec(indeks, sira, -1, model.yokSayilanMi(it)) } ?: d } }, etkin = komsuOnce)
            IpucluDugme(Icons.AutoMirrored.Outlined.NavigateNext, stringResource(Res.string.sonraki_bolum), { onDuzen { d -> model.defter?.let { d.komsuyaGec(indeks, sira, 1, model.yokSayilanMi(it)) } ?: d } }, etkin = komsuSonra)
            IpucluDugme(
                Icons.Outlined.TextDecrease, stringResource(Res.string.yazi_kucult),
                { onDuzen { it.olcekDegistir(indeks, -1) } }, etkin = pd.olcek > PanelDuzeni.EN_KUCUK_OLCEK,
            )
            // Görünen metin kısa, ekran okuyucu tam açıklamayı duyar
            // Gerçek okuma boyutu gösterilir (Ayarlar'daki boyut × panelin çarpanı); yeni panel Ayarlar'la aynı yüzdeyi gösterir
            val yuzde = "${PanelDuzeni.gorunenYuzde(k.ayarlar.okumaOlcegi, pd.olcek)}%"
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
private fun PanelIcerigi(
    k: UygulamaKapsayici,
    model: DefterModeli,
    s: OkumaSekmesi,
    panelKimligi: String,
    panelOlcegi: Float,
    isKapsami: CoroutineScope,
    tumuSecili: Boolean,
    kopyaIstegi: Int,
    arama: String,
    etkinEslesme: Int,
    onEslesmeSayisi: (Int) -> Unit,
) {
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
                // İndirme sürerken de gösterilir; bölüm sıraya alınır (Madde 41)
                eylemEtiketi = if (sirada) null else stringResource(Res.string.bolumu_indir),
                eylem = if (sirada) null else { { isKapsami.launch { model.bolumuIndir(s) } } },
            )
        }
        IcerikDurumu.KaynaktaYok -> BosGorunum(Icons.AutoMirrored.Outlined.MenuBook, stringResource(Res.string.icerik_kaynakta_yok), "")
        is IcerikDurumu.Hata -> HataGorunumu(i.mesaj, { kapsam.launch { model.yukle() } })
        is IcerikDurumu.Metin -> OkumaMetni(
            i, koyu, ayarlar.okumaOlcegi * panelOlcegi, ayarlar.okumaYaziTipi, arama, etkinEslesme, onEslesmeSayisi,
            konumAnahtari = com.vktx71.tefsirdefteri.okuma.KaydirmaHafizasi.anahtar(panelKimligi, s),
            hafiza = model.kaydirmaHafizasi,
            tumuSecili = tumuSecili,
            kopyaIstegi = kopyaIstegi,
        )
    }
    // Metin yokken (indirilmemiş, hata) sayaç sıfırlanır
    if (icerik !is IcerikDurumu.Metin) LaunchedEffect(Unit) { onEslesmeSayisi(0) }
}


