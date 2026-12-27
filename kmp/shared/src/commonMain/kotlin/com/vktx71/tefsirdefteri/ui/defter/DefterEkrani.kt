package com.vktx71.tefsirdefteri.ui.defter

import com.vktx71.tefsirdefteri.okuma.AcmaYeri
import com.vktx71.tefsirdefteri.kaynaklar.*
import com.vktx71.tefsirdefteri.ui.tema.kapUstuRengi
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import com.vktx71.tefsirdefteri.okuma.AgacEylemi
import com.vktx71.tefsirdefteri.okuma.AyetOzeti
import com.vktx71.tefsirdefteri.ui.bilesen.sagTiklamaKonumlu
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.offset
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import org.jetbrains.compose.resources.getString
import com.vktx71.tefsirdefteri.kaynaklar.agac_menu
import com.vktx71.tefsirdefteri.kaynaklar.agac_yeni_panelde_ac
import com.vktx71.tefsirdefteri.kaynaklar.agac_yeni_sekmede_ac
import com.vktx71.tefsirdefteri.kaynaklar.agac_yeniden_indir
import com.vktx71.tefsirdefteri.kaynaklar.agac_kaynagi_ac
import com.vktx71.tefsirdefteri.kaynaklar.agac_sureyi_yok_say
import com.vktx71.tefsirdefteri.kaynaklar.agac_sure_yok_saymayi_geri_al
import com.vktx71.tefsirdefteri.kaynaklar.agac_diger_tefsirlerde_yok_say
import com.vktx71.tefsirdefteri.kaynaklar.agac_diger_tefsirlerde_geri_al
import com.vktx71.tefsirdefteri.kaynaklar.agac_tefsirde_yok_say
import com.vktx71.tefsirdefteri.kaynaklar.agac_bu_ayeti_listeleme
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import com.vktx71.tefsirdefteri.kaynaklar.agac_tefsirde_geri_al
import com.vktx71.tefsirdefteri.kaynaklar.agac_ayeti_cikar
import com.vktx71.tefsirdefteri.kaynaklar.agac_sureyi_cikar
import com.vktx71.tefsirdefteri.kaynaklar.agac_tefsiri_cikar
import com.vktx71.tefsirdefteri.kaynaklar.cikar_onay_baslik
import com.vktx71.tefsirdefteri.kaynaklar.cikar_onay_ayet
import com.vktx71.tefsirdefteri.kaynaklar.cikar_onay_sure
import com.vktx71.tefsirdefteri.kaynaklar.cikar_onay_tefsir
import com.vktx71.tefsirdefteri.kaynaklar.cikar
import com.vktx71.tefsirdefteri.kaynaklar.kaynak_acilamadi
import com.vktx71.tefsirdefteri.kaynaklar.yeniden_indirme_tamam
import com.vktx71.tefsirdefteri.kaynaklar.yeniden_indirme_hatali
import com.vktx71.tefsirdefteri.kaynaklar.yeniden_indirme_iptal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import com.vktx71.tefsirdefteri.kaynaklar.degisikligi_yeniden_uygula
import com.vktx71.tefsirdefteri.kaynaklar.eksik_disa_aktarma_baslik
import com.vktx71.tefsirdefteri.kaynaklar.eksik_disa_aktarma_metni
import com.vktx71.tefsirdefteri.kaynaklar.eksiklerle_uret
import com.vktx71.tefsirdefteri.kaynaklar.yeniden_dene
import com.vktx71.tefsirdefteri.kaynaklar.vazgec
import com.vktx71.tefsirdefteri.kaynaklar.dali_kapat
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.CloudOff
import com.vktx71.tefsirdefteri.ui.bilesen.BolumIndirmeDurumu
import com.vktx71.tefsirdefteri.kaynaklar.bolum_hazir
import com.vktx71.tefsirdefteri.kaynaklar.bolum_indiriliyor
import com.vktx71.tefsirdefteri.kaynaklar.bolum_sirada
import com.vktx71.tefsirdefteri.kaynaklar.bolum_hata
import com.vktx71.tefsirdefteri.kaynaklar.bolum_indirilmedi
import com.vktx71.tefsirdefteri.kaynaklar.dali_ac
import androidx.compose.foundation.selection.selectableGroup
import com.vktx71.tefsirdefteri.ui.bilesen.SecimSatiri
import com.vktx71.tefsirdefteri.ui.bilesen.buyukYaziMi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.dp
import com.vktx71.tefsirdefteri.okuma.AgacGezinme
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuOpen
import androidx.compose.material.icons.automirrored.outlined.ArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_sayaci_bekliyor
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_sayaci_taraniyor
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_sayaci
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeDurumu
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.cekirdek.OkumaSekmesi
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.agac_ayete_gore
import com.vktx71.tefsirdefteri.kaynaklar.agac_basligi
import com.vktx71.tefsirdefteri.kaynaklar.bolme_sigmadi
import com.vktx71.tefsirdefteri.kaynaklar.agac_bos
import com.vktx71.tefsirdefteri.kaynaklar.agac_tefsire_gore
import com.vktx71.tefsirdefteri.kaynaklar.agaci_ac
import com.vktx71.tefsirdefteri.kaynaklar.agaci_daralt
import com.vktx71.tefsirdefteri.kaynaklar.agaci_goster
import com.vktx71.tefsirdefteri.kaynaklar.agacta_ara
import com.vktx71.tefsirdefteri.kaynaklar.aramayi_temizle
import com.vktx71.tefsirdefteri.kaynaklar.defterlere_don
import com.vktx71.tefsirdefteri.kaynaklar.dugum_acik
import com.vktx71.tefsirdefteri.kaynaklar.dugum_kapali
import com.vktx71.tefsirdefteri.kaynaklar.dugum_alt_sayisi
import com.vktx71.tefsirdefteri.kaynaklar.dugum_alt_tefsir_sayisi
import com.vktx71.tefsirdefteri.kaynaklar.oku_etiketi
import com.vktx71.tefsirdefteri.kaynaklar.okunuyor
import com.vktx71.tefsirdefteri.kaynaklar.sag_panelde_ac
import com.vktx71.tefsirdefteri.kaynaklar.sekme_defter
import com.vktx71.tefsirdefteri.kaynaklar.sekme_disa_aktar
import com.vktx71.tefsirdefteri.kaynaklar.sekme_okuma
import com.vktx71.tefsirdefteri.kaynaklar.yok_sayildi
import com.vktx71.tefsirdefteri.okuma.AgacSatiri
import com.vktx71.tefsirdefteri.okuma.DefterAgaci
import com.vktx71.tefsirdefteri.ui.GeriTusu
import com.vktx71.tefsirdefteri.ui.bilesen.EkranDurumu
import com.vktx71.tefsirdefteri.ui.bilesen.HataGorunumu
import com.vktx71.tefsirdefteri.ui.bilesen.IpucluDugme
import com.vktx71.tefsirdefteri.ui.bilesen.YukleniyorGorunumu
import com.vktx71.tefsirdefteri.ui.tema.LocalPencere
import com.vktx71.tefsirdefteri.ui.tema.LocalYatayPencere
import com.vktx71.tefsirdefteri.ui.tema.PencereSinifi
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okio.Path
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

enum class DefterSekmesi(val ad: StringResource) {
    OKUMA(Res.string.sekme_okuma),
    DISA_AKTAR(Res.string.sekme_disa_aktar),
    DEFTER(Res.string.sekme_defter),
}

@Composable
fun DefterRotasi(k: UygulamaKapsayici, yol: Path, onGeri: () -> Unit, eksikleriIndir: Boolean = false) {
    val model = remember(yol) { DefterModeli(k, yol) }
    val kapsam = rememberCoroutineScope()
    LaunchedEffect(yol) {
        model.yukle()
        // Defter beklemeden açılır; eksikler arka planda kendiliğinden iner (sihirbazdan gelen
        // ve var olan defter; Madde 26). Çok büyük kapsamda önce onay sorulur.
        // Ekran kapsamında koşar ki sekme ya da çekmece değişince yarıda kalmasın.
        if (model.defter != null) kapsam.launch { model.otomatikIndir() }
    }
    when (val d = model.durum) {
        EkranDurumu.Yukleniyor -> YukleniyorGorunumu()
        is EkranDurumu.Hata -> Column(Modifier.fillMaxSize()) {
            IpucluDugme(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(Res.string.defterlere_don), onGeri)
            HataGorunumu(d.mesaj, { kapsam.launch { model.yukle() } })
        }
        is EkranDurumu.Dolu -> DefterEkrani(k, model, onGeri)
    }
}

/**
 * Defter çalışma ekranı: alt gezinme çubuğunda Okuma, Dışa Aktar ve
 * Defter sekmeleri. Ağaç dar pencerede soldan açılan çekmecede, orta ve
 * geniş pencerede solda sabit (daraltılabilir) paneldedir.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DefterEkrani(k: UygulamaKapsayici, model: DefterModeli, onGeri: () -> Unit) {
    val defter = model.defter ?: return
    val kapsam = rememberCoroutineScope()
    var sekme by rememberSaveable { mutableStateOf(DefterSekmesi.OKUMA) }
    val pencere = LocalPencere.current
    val dar = pencere == PencereSinifi.DAR
    // Tablet ya da geniş ekran yan tutulunca ağaç açık, dik tutulunca kapalı
    // başlar; döndürünce bu varsayılana döner, düğmeyle her an açılıp kapanır.
    val yatay = LocalYatayPencere.current
    var panelAcik by rememberSaveable(yatay) { mutableStateOf(yatay) }
    val cekmece = rememberDrawerState(DrawerValue.Closed)
    val bildirim = remember { SnackbarHostState() }
    // Tam ekran okuma modu (Madde 17): üst çubuk, alt gezinme ve ağaç gizlenir; geri tuşu ya da düğme çıkarır
    var okumaModu by rememberSaveable { mutableStateOf(false) }

    // Açılışta ve defter ya da indirme durumu değişince eksik bölümleri denetle
    val indirmeBitti = model.indirme.durum is IndirmeDurumu.Bitti
    LaunchedEffect(defter.ayetler, defter.tefsirler, defter.yokSayilanlar, indirmeBitti) { model.eksikleriDenetle() }
    // Yönlendirme taraması arka planda (masaüstüyle aynı): açılışta ve her
    // indirme bitince; indirme sürerken istek bekletilir. Tarama ekran
    // kapsamında koşar ki sekme değişince yarıda kalmasın.
    val indirmeSuruyor = model.indirme.suruyor
    // Ayet, tefsir ya da kaynak kataloğu değişince süren tarama eski kapsamda takılı kalmaz; baştan başlar
    LaunchedEffect(indirmeSuruyor, model.kapsamSurumu, defter.ayetler, defter.tefsirler, k.katalogSurumu) {
        kapsam.launch { model.taramaKapsamiDegisti() }
    }

    // Okuma durumu (sekmeler, etkin sekme, bölme, açık düğümler) defterle
    // saklanır; sık değişiklikte diske bir kez yazılsın diye gecikmeli.
    LaunchedEffect(model.sekmeler, model.etkinSekme, model.ikinciSekme, model.acikDugumler) {
        delay(800)
        model.okumaDurumunuKaydet()
    }

    val yenidenUygulaEtiketi = stringResource(Res.string.degisikligi_yeniden_uygula)
    val bolmeSigmadiMetni = stringResource(Res.string.bolme_sigmadi)
    LaunchedEffect(model.kayitHatasi) {
        val hata = model.kayitHatasi ?: return@LaunchedEffect
        model.kayitHatasi = null
        // Çakışmada kullanıcının değişikliği kaybolmaz: güncel deftere yeniden uygulanabilir
        if (model.bekleyenDegisiklik != null) {
            val sonuc = bildirim.showSnackbar(hata, actionLabel = yenidenUygulaEtiketi, duration = SnackbarDuration.Indefinite, withDismissAction = true)
            if (sonuc == SnackbarResult.ActionPerformed) model.cakisaniYenidenUygula() else model.cakisaniBirak()
        } else {
            bildirim.showSnackbar(hata)
        }
    }
    model.eksikliDisaAktarmaSorusu?.let { n ->
        AlertDialog(
            onDismissRequest = model::eksikliDisaAktarmadanVazgec,
            title = { Text(stringResource(Res.string.eksik_disa_aktarma_baslik)) },
            text = { Text(stringResource(Res.string.eksik_disa_aktarma_metni, n), Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { kapsam.launch { model.eksikliDisaAktarmayiYenidenDene() } }) { Text(stringResource(Res.string.yeniden_dene)) } },
            dismissButton = {
                Row {
                    TextButton(onClick = model::eksikliDisaAktarmadanVazgec) { Text(stringResource(Res.string.vazgec)) }
                    TextButton(onClick = { kapsam.launch { model.eksiklerleDisaAktar() } }) { Text(stringResource(Res.string.eksiklerle_uret)) }
                }
            },
        )
    }
    DefterOrtakPencereleri(k, model, kapsam)
    // Ekrandan çıkarken kaydedilmemiş ad ve açıklama kaybolmaz (Madde 13); uygulama kapsamında yazılır
    androidx.compose.runtime.DisposableEffect(model) {
        onDispose { if (model.bilgiTaslagiVar) k.kapsam.launch { runCatching { model.bilgiTaslaginiKaydet() } } }
    }
    GeriTusu(etkin = dar && cekmece.isOpen) { kapsam.launch { cekmece.close() } }
    GeriTusu(etkin = !(dar && cekmece.isOpen) && !okumaModu, onGeri = onGeri)
    GeriTusu(etkin = okumaModu) { okumaModu = false }

    val yaprakSecildi: (OkumaSekmesi, AcmaYeri) -> Unit = { s, yer ->
        // Normal tıklama etkin sekmede açar; yeni sekme ve sağ panel ayrı eylemdir (Madde 41)
        when (yer) {
            AcmaYeri.ETKIN_SEKME -> model.etkinSekmedeAc(s)
            AcmaYeri.YENI_SEKME -> model.sekmeAc(s)
            AcmaYeri.YENI_PANEL -> model.sagPaneldeAc(s)
        }
        kapsam.launch { model.eksikseIndir(s) }
        sekme = DefterSekmesi.OKUMA
        // Okumaya geçilir: çekmece kapanır; orta genişlikte yeni panel sığsın diye ağaç paneli daralır
        if (dar) kapsam.launch { cekmece.close() }
        else if (yer == AcmaYeri.YENI_PANEL && pencere != PencereSinifi.GENIS) panelAcik = false
    }
    val agac: @Composable () -> Unit = {
        AgacPaneli(
            k, model, onYaprak = yaprakSecildi, bolunmus = model.ikinciSekme != null,
            ekranKapsami = kapsam, bildir = { bildirim.showSnackbar(it) },
            // Geniş tablette "Yeni panelde aç" sağ panelde açar
            yeniPanelEylemi = !dar,
        )
    }

    val altCubuk: @Composable () -> Unit = {
        NavigationBar {
            for (s in DefterSekmesi.entries) {
                NavigationBarItem(
                    selected = sekme == s,
                    onClick = { sekme = s },
                    icon = {
                        val simge: @Composable () -> Unit = {
                            Icon(
                                when (s) {
                                    DefterSekmesi.OKUMA -> Icons.AutoMirrored.Outlined.MenuBook
                                    DefterSekmesi.DISA_AKTAR -> Icons.Outlined.FileUpload
                                    DefterSekmesi.DEFTER -> Icons.Outlined.EditNote
                                },
                                contentDescription = null,
                            )
                        }
                        if (s == DefterSekmesi.DEFTER) YonlendirmeRozeti(model, simge) else simge()
                    },
                    label = { Text(stringResource(s.ad), textAlign = androidx.compose.ui.text.style.TextAlign.Center) },
                    alwaysShowLabel = true,
                )
            }
        }
    }

    // Sekme içeriği ve üst çubuk; alt çubuk dışarıda, tam genişliktedir.
    val icerik: @Composable () -> Unit = {
        Scaffold(
            topBar = {
                if (!okumaModu) TopAppBar(
                    title = { Text(defter.ad, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                    actions = {
                        if (sekme == DefterSekmesi.OKUMA) {
                            IpucluDugme(Icons.Outlined.Fullscreen, stringResource(Res.string.tam_ekran_okuma), { okumaModu = true })
                        }
                    },
                    navigationIcon = {
                        Row {
                            IpucluDugme(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(Res.string.defterlere_don), onGeri)
                            if (dar) {
                                IpucluDugme(Icons.Outlined.Menu, stringResource(Res.string.agaci_ac), { kapsam.launch { cekmece.open() } })
                            } else {
                                IpucluDugme(
                                    if (panelAcik) Icons.AutoMirrored.Outlined.MenuOpen else Icons.Outlined.Menu,
                                    stringResource(if (panelAcik) Res.string.agaci_daralt else Res.string.agaci_goster),
                                    { panelAcik = !panelAcik },
                                )
                            }
                        }
                    },
                )
            },
            snackbarHost = { SnackbarHost(bildirim) },
            floatingActionButton = {
                if (okumaModu) {
                    val cik = stringResource(Res.string.tam_ekran_okumadan_cik)
                    androidx.compose.material3.SmallFloatingActionButton(
                        onClick = { okumaModu = false },
                        modifier = Modifier.semantics { contentDescription = cik },
                    ) { Icon(Icons.Outlined.FullscreenExit, contentDescription = null) }
                }
            },
            contentWindowInsets = WindowInsets(0),
        ) { ic ->
            // Tam ekran okumada üst çubuk yok; sekme satırı durum çubuğunun altına iner
            Column(Modifier.padding(ic).then(if (okumaModu) Modifier.statusBarsPadding() else Modifier).fillMaxSize().semantics { paneTitle = defter.ad }) {
                // Dışa Aktar sekmesinin kendi eksik kartı var; orada tekrarlanmaz
                val uyariGorunur = sekme != DefterSekmesi.DISA_AKTAR && model.indirmeSeridiGorunur && !okumaModu
                if (uyariGorunur) {
                    EksikIndirmeUyarisi(model, onIndir = { kapsam.launch { model.eksikleriIndir() } })
                }
                IndirmeDetayiIletisimi(model, onYenidenDene = { kapsam.launch { model.yenidenDene() } })
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (sekme) {
                        DefterSekmesi.OKUMA -> OkumaSekmesiRotasi(
                            k, model, onAgaciAc = { if (dar) kapsam.launch { cekmece.open() } else panelAcik = true },
                            onBolmeSigmadi = { kapsam.launch { bildirim.showSnackbar(bolmeSigmadiMetni) } },
                        )
                        DefterSekmesi.DISA_AKTAR -> DisaAktarSekmesiRotasi(k, model, ekranKapsami = kapsam)
                        DefterSekmesi.DEFTER -> DefterBilgiSekmesiRotasi(k, model, ekranKapsami = kapsam)
                    }
                }
            }
        }
    }

    // Telefonda ve tablette gezinme her zaman ekranın altındadır. Geniş
    // pencerede solda yalnız ağaç paneli sabit durur.
    val govde: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                if (!dar && panelAcik && !okumaModu) {
                    // Ağaç pencerenin en çok %40'ını alır; okuma alanının panel kararı kalan genişliğe göre verilir
                    Surface(MaterialTheme.bosluk.yanPanelGenisligi().fillMaxHeight(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Box(Modifier.statusBarsPadding()) { agac() }
                    }
                    VerticalDivider()
                }
                Box(Modifier.weight(1f)) { icerik() }
            }
            if (!okumaModu) altCubuk()
        }
    }

    if (dar) {
        // Çekmece açılınca klavye kendiliğinden açılmasın
        val klavye = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
        LaunchedEffect(cekmece.targetValue) { if (cekmece.targetValue == DrawerValue.Open) klavye?.hide() }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // Dik telefonda ağaç kullanılabilir genişlikte açılır (ekranın %85'i, en çok 360 dp)
            val cekmeceGenisligi = minOf(maxWidth * CEKMECE_ORANI, CEKMECE_EN_COK)
            ModalNavigationDrawer(
                drawerState = cekmece,
                drawerContent = {
                    ModalDrawerSheet(Modifier.width(cekmeceGenisligi)) { agac() }
                },
                content = govde,
            )
        }
    } else {
        govde()
    }
}

/** Sure, ayet ve tefsir ağacı: arama, gruplama ve düzleştirilmiş tembel liste. */
@Composable
fun AgacPaneli(
    k: UygulamaKapsayici,
    model: DefterModeli,
    onYaprak: (OkumaSekmesi, AcmaYeri) -> Unit,
    bolunmus: Boolean,
    /** Uzun süren işler (yeniden indirme) ekran kapsamında koşar; çekmece kapanınca yarıda kalmaz. */
    ekranKapsami: CoroutineScope,
    bildir: suspend (String) -> Unit,
    /** Masaüstünde Ctrl+F arama kutusuna buradan odaklanır. */
    aramaOdagi: androidx.compose.ui.focus.FocusRequester? = null,
    /** Masaüstü: yaprak menüsünde "Yeni panelde aç" (onYaprak ikinci değeri true ile çağrılır). */
    yeniPanelEylemi: Boolean = false,
    /**
     * Masaüstü klavye gezinmesi: verilirse ağaç listesi tek odak durağı olur
     * ve ok tuşları, Home/End, Enter/Boşluk ile Menu (Shift+F10) tuşları
     * işlenir; F6 bu odağa gelir.
     */
    listeOdagi: androidx.compose.ui.focus.FocusRequester? = null,
) {
    val defter = model.defter ?: return
    val kapsam = rememberCoroutineScope()
    val katalog = k.kaynaklar.katalog
    // Ağaçta tefsir "Ad (itikad, amel) (Kaynak)" biçiminde görünür (Madde 38)
    val tefsirAdi: (String) -> String = com.vktx71.tefsirdefteri.ui.secim.tefsirTamAdiSaglayici(katalog)
    val tarayici = LocalUriHandler.current
    var onaylanacak by remember { mutableStateOf<AgacEylemi?>(null) }
    val eylemiYap: (AgacEylemi) -> Unit = { e ->
        when (e) {
            is AgacEylemi.YeniSekmedeAc -> onYaprak(e.sekme, AcmaYeri.YENI_SEKME)
            is AgacEylemi.YeniPaneldeAc -> onYaprak(e.sekme, AcmaYeri.YENI_PANEL)
            is AgacEylemi.YenidenIndir -> ekranKapsami.launch {
                val ozet = model.yenidenIndir(e.ayetler, e.tefsirler) ?: return@launch
                val hazir = ozet.indirilen + ozet.onbellekte
                bildir(
                    when {
                        ozet.iptalEdildi -> getString(Res.string.yeniden_indirme_iptal)
                        ozet.hataAlan > 0 -> getString(Res.string.yeniden_indirme_hatali, hazir, ozet.hataAlan)
                        else -> getString(Res.string.yeniden_indirme_tamam, hazir)
                    },
                )
            }
            is AgacEylemi.KaynagiAc -> {
                val adres = model.kaynakAdresi(e.sekme)
                val acildi = adres != null && runCatching { tarayici.openUri(adres) }.isSuccess
                if (!acildi) ekranKapsami.launch { bildir(getString(Res.string.kaynak_acilamadi)) }
            }
            is AgacEylemi.YokSay -> kapsam.launch { model.yokSay(e) }
            is AgacEylemi.DigerTefsirlerdeYokSay -> kapsam.launch { model.digerTefsirlerdeYokSay(e) }
            is AgacEylemi.AyetleriCikar, is AgacEylemi.TefsiriCikar -> onaylanacak = e
        }
    }
    val satirlar = remember(defter, model.agacGruplamasi, model.acikDugumler, model.agacArama, k.katalogSurumu, model.agacYokSayilanlariGoster, tefsirAdi) {
        DefterAgaci.satirlar(defter, model.agacGruplamasi, model.acikDugumler, model.agacArama, model.agacYokSayilanlariGoster, tefsirAdi)
    }
    val etkin = model.sekmeler.getOrNull(model.etkinSekme)
    val sagdanSola = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    Column(Modifier.fillMaxSize()) {
        // Başlık ve hızlı ekleme düğmeleri (Python ağaç üst çubuğu): okumadan ayrılmadan ayet ya da tefsir eklenir
        // Dar çekmecede başlık harf harf kırılmasın: sığmazsa düğmeler alt satıra iner.
        // Başlık odaklanabilir ilk öğedir; çekmece açılınca odak arama kutusuna gidip klavyeyi açmaz.
        val baslikMetni: @Composable (Modifier) -> Unit = { m ->
            Text(
                stringResource(Res.string.agac_basligi),
                style = MaterialTheme.typography.titleMedium,
                modifier = m.semantics { heading() }.focusable(),
            )
        }
        val ustDugmeler: @Composable () -> Unit = {
            IpucluDugme(Icons.AutoMirrored.Outlined.PlaylistAdd, stringResource(Res.string.agac_ayet_ekle), { model.ayetEklemeAcik = true })
            IpucluDugme(Icons.Outlined.LibraryAdd, stringResource(Res.string.agac_tefsir_ekle), { model.tefsirEklemeAcik = true })
            // Yok sayılan bölümler varsayılan gizlidir; bu düğmeyle gösterilir (Madde 41)
            IpucluDugme(
                if (model.agacYokSayilanlariGoster) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                stringResource(if (model.agacYokSayilanlariGoster) Res.string.agac_yok_sayilanlari_gizle else Res.string.agac_yok_sayilanlari_goster),
                { model.agacYokSayilanlariGoster = !model.agacYokSayilanlariGoster },
            )
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val kenar = Modifier.padding(start = MaterialTheme.bosluk.l, end = MaterialTheme.bosluk.s, top = MaterialTheme.bosluk.s, bottom = MaterialTheme.bosluk.s)
            if (maxWidth >= AGAC_BASLIK_TEK_SATIR) {
                Row(Modifier.fillMaxWidth().then(kenar), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    baslikMetni(Modifier.weight(1f))
                    ustDugmeler()
                }
            } else {
                Column(Modifier.fillMaxWidth().then(kenar)) {
                    baslikMetni(Modifier.fillMaxWidth())
                    Row(Modifier.align(androidx.compose.ui.Alignment.End)) { ustDugmeler() }
                }
            }
        }
        OutlinedTextField(
            value = model.agacArama,
            onValueChange = { model.agacArama = it },
            label = { Text(stringResource(Res.string.agacta_ara)) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = if (model.agacArama.isNotEmpty()) {
                { IpucluDugme(Icons.Outlined.Clear, stringResource(Res.string.aramayi_temizle), { model.agacArama = "" }) }
            } else null,
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.bosluk.l)
                .then(if (aramaOdagi != null) Modifier.focusRequester(aramaOdagi) else Modifier),
        )
        val secenekler = listOf(Gruplama.AYETE_GORE to Res.string.agac_ayete_gore, Gruplama.TEFSIRE_GORE to Res.string.agac_tefsire_gore)
        if (buyukYaziMi()) {
            // Büyük yazıda iki parçalı düğme dar panele sığmaz; seçenekler alt alta
            Column(Modifier.selectableGroup()) {
                for ((g, ad) in secenekler) SecimSatiri(stringResource(ad), model.agacGruplamasi == g, { kapsam.launch { model.gruplamaDegistir(g) } })
            }
        } else {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(MaterialTheme.bosluk.l)) {
                secenekler.forEachIndexed { i, (g, ad) ->
                    SegmentedButton(
                        selected = model.agacGruplamasi == g,
                        onClick = { kapsam.launch { model.gruplamaDegistir(g) } },
                        shape = SegmentedButtonDefaults.itemShape(i, secenekler.size),
                        label = { Text(stringResource(ad)) },
                    )
                }
    }
        }
        if (satirlar.isEmpty()) {
            Text(
                stringResource(Res.string.agac_bos),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(MaterialTheme.bosluk.l),
            )
        }
        val listeDurumu = androidx.compose.foundation.lazy.rememberLazyListState()
        var odakKimligi by remember { mutableStateOf<String?>(null) }
        var odakIndeksi by remember { mutableStateOf(-1) }
        var listeOdakta by remember { mutableStateOf(false) }
        var menuIstegi by remember { mutableStateOf<String?>(null) }
        // Liste değişince (dal açılıp kapanınca, arama) odak aynı satırda kalır
        LaunchedEffect(satirlar) { if (odakIndeksi >= 0) odakIndeksi = AgacGezinme.odagiKoru(satirlar, odakKimligi, odakIndeksi) }
        LaunchedEffect(odakIndeksi, listeOdakta) {
            if (!listeOdakta || odakIndeksi < 0) return@LaunchedEffect
            val gorunen = listeDurumu.layoutInfo.visibleItemsInfo
            val ilk = gorunen.firstOrNull()?.index ?: 0
            val son = gorunen.lastOrNull()?.index ?: 0
            if (odakIndeksi < ilk || odakIndeksi >= son) listeDurumu.scrollToItem(odakIndeksi)
        }
        val odakliSatir = satirlar.getOrNull(odakIndeksi)
        val odakDurumu = odakliSatir?.let { o ->
            buildList {
                add(o.baslik)
                if (o.acilabilir) add(stringResource(if (o.acik) Res.string.dugum_acik else Res.string.dugum_kapali))
                if (o.sekme != null && etkin?.ayet == o.sekme.ayet && etkin.tefsir == o.sekme.tefsir) add(stringResource(Res.string.okunuyor))
                if (o.yokSayildi) add(stringResource(Res.string.yok_sayildi))
            }.joinToString(", ")
        }
        val agacEtiketi = stringResource(Res.string.agac_basligi)
        fun odaklan(i: Int) {
            odakIndeksi = i
            odakKimligi = satirlar.getOrNull(i)?.kimlik
        }
        val klavye = if (listeOdagi == null) Modifier else Modifier
            .focusRequester(listeOdagi)
            .onFocusChanged {
                listeOdakta = it.isFocused
                // İlk odakta okunan bölümün satırı, yoksa ilk satır
                if (it.isFocused && odakliSatir == null && satirlar.isNotEmpty()) {
                    odaklan(satirlar.indexOfFirst { r -> r.sekme != null && r.sekme == etkin?.copy(etkin = r.sekme.etkin) }.takeIf { i -> i >= 0 } ?: 0)
                }
            }
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val t = when {
                    e.key == Key.DirectionUp -> AgacGezinme.Tus.YUKARI
                    e.key == Key.DirectionDown -> AgacGezinme.Tus.ASAGI
                    // Sağdan sola arayüzde dal oku sola bakar; açma ve kapatma yönü de çevrilir (Carbon Kü-2)
                    e.key == Key.DirectionRight -> AgacGezinme.yatayTus(ileri = true, sagdanSola = sagdanSola)
                    e.key == Key.DirectionLeft -> AgacGezinme.yatayTus(ileri = false, sagdanSola = sagdanSola)
                    e.key == Key.MoveHome -> AgacGezinme.Tus.BAS
                    e.key == Key.MoveEnd -> AgacGezinme.Tus.SON
                    e.key == Key.Enter || e.key == Key.NumPadEnter || e.key == Key.Spacebar -> AgacGezinme.Tus.ETKINLESTIR
                    e.key == Key.Menu || (e.key == Key.F10 && e.isShiftPressed) -> AgacGezinme.Tus.MENU
                    else -> return@onPreviewKeyEvent false
                }
                when (val r = AgacGezinme.tus(satirlar, odakIndeksi, t)) {
                    is AgacGezinme.Sonuc.Git -> odaklan(r.indeks)
                    is AgacGezinme.Sonuc.DalDegistir ->
                        model.acikDugumler = if (r.ac) model.acikDugumler + r.kimlik else model.acikDugumler - r.kimlik
                    is AgacGezinme.Sonuc.Etkinlestir -> {
                        val sekme = r.satir.sekme
                        if (sekme != null) onYaprak(sekme, AcmaYeri.ETKIN_SEKME)
                        else if (r.satir.acilabilir) model.acikDugumler = if (r.satir.acik) model.acikDugumler - r.satir.kimlik else model.acikDugumler + r.satir.kimlik
                    }
                    is AgacGezinme.Sonuc.Menu -> menuIstegi = r.satir.kimlik
                    AgacGezinme.Sonuc.Yok -> Unit
                }
                true
            }
            .focusable()
            .semantics {
                contentDescription = agacEtiketi
                odakDurumu?.let { stateDescription = it }
                liveRegion = LiveRegionMode.Polite
            }
        LazyColumn(Modifier.weight(1f).then(klavye), state = listeDurumu) {
            itemsIndexed(satirlar, key = { _, it -> it.kimlik }) { i, s ->
                AgacSatirGorunumu(
                    klavyeOdagi = listeOdagi != null && listeOdakta && i == odakIndeksi,
                    tekDurak = listeOdagi != null,
                    menuIstendi = menuIstegi == s.kimlik,
                    onMenuIstegiAlindi = { menuIstegi = null },
                    // Fareyle seçim de odağı ağaca ve o satıra verir (Python QTreeWidget gibi)
                    onTiklandi = { if (listeOdagi != null) { odaklan(i); runCatching { listeOdagi.requestFocus() } } },
                    s = s,
                    etkin = s.sekme != null && etkin?.ayet == s.sekme.ayet && etkin.tefsir == s.sekme.tefsir,
                    indirmeDurumu = s.sekme?.let(model::bolumDurumu),
                    bolunmus = bolunmus,
                    onDugum = { model.acikDugumler = if (s.acik) model.acikDugumler - s.kimlik else model.acikDugumler + s.kimlik },
                    onYaprak = onYaprak,
                    eylemler = DefterAgaci.eylemler(defter, model.agacGruplamasi, s) { model.kaynakAdresi(it) != null }.let { l ->
                        val sekme = s.sekme
                        if (yeniPanelEylemi && sekme != null) l.toMutableList().apply { add(1, AgacEylemi.YeniPaneldeAc(sekme)) } else l
                    },
                    tefsirAdi = tefsirAdi,
                    onEylem = eylemiYap,
                )
            }
        }
    }
    onaylanacak?.let { e ->
        CikarmaOnayi(e, tefsirAdi, onVazgec = { onaylanacak = null }) {
            onaylanacak = null
            kapsam.launch {
                when (e) {
                    is AgacEylemi.AyetleriCikar -> model.ayetleriCikar(e.ayetler)
                    is AgacEylemi.TefsiriCikar -> model.tefsirCikar(e.tefsir)
                    else -> Unit
                }
            }
        }
    }
}

/** Defterden çıkarma onayı: ayet, sure ya da tefsir. */
@Composable
private fun CikarmaOnayi(e: AgacEylemi, tefsirAdi: (String) -> String, onVazgec: () -> Unit, onCikar: () -> Unit) {
    val metin = when (e) {
        is AgacEylemi.AyetleriCikar -> if (e.sure != null) {
            stringResource(Res.string.cikar_onay_sure, DefterAgaci.sureAdi(e.sure), e.ayetler.size)
        } else {
            stringResource(Res.string.cikar_onay_ayet, AyetOzeti.ozetle(e.ayetler))
        }
        is AgacEylemi.TefsiriCikar -> stringResource(Res.string.cikar_onay_tefsir, tefsirAdi(e.tefsir))
        else -> return
    }
    val baslik = stringResource(Res.string.cikar_onay_baslik)
    AlertDialog(
        onDismissRequest = onVazgec,
        title = { Text(baslik) },
        text = { Text(metin, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = onCikar) { Text(stringResource(Res.string.cikar)) } },
        dismissButton = { TextButton(onClick = onVazgec) { Text(stringResource(Res.string.vazgec)) } },
        modifier = Modifier.semantics { paneTitle = baslik },
    )
}

/** Menüde ve TalkBack özel eyleminde görünen etiket. */
@Composable
private fun eylemEtiketi(e: AgacEylemi, tefsirAdi: (String) -> String): String = when (e) {
    is AgacEylemi.YeniSekmedeAc -> stringResource(Res.string.agac_yeni_sekmede_ac)
    is AgacEylemi.YeniPaneldeAc -> stringResource(Res.string.agac_yeni_panelde_ac)
    is AgacEylemi.YenidenIndir -> stringResource(Res.string.agac_yeniden_indir)
    is AgacEylemi.KaynagiAc -> stringResource(Res.string.agac_kaynagi_ac)
    is AgacEylemi.YokSay -> when {
        e.ayetler == null -> stringResource(if (e.geriAl) Res.string.agac_sure_yok_saymayi_geri_al else Res.string.agac_sureyi_yok_say)
        // Ayet düğümünde her tefsir ayrı satırdır; tefsirin adı yazılır
        else -> stringResource(if (e.geriAl) Res.string.agac_tefsirde_geri_al else Res.string.agac_tefsirde_yok_say, tefsirAdi(e.tefsir))
    }
    is AgacEylemi.DigerTefsirlerdeYokSay -> stringResource(if (e.geriAl) Res.string.agac_diger_tefsirlerde_geri_al else Res.string.agac_diger_tefsirlerde_yok_say)
    is AgacEylemi.AyetleriCikar -> stringResource(if (e.sure != null) Res.string.agac_sureyi_cikar else Res.string.agac_ayeti_cikar)
    is AgacEylemi.TefsiriCikar -> stringResource(Res.string.agac_tefsiri_cikar)
}

private fun eylemSimgesi(e: AgacEylemi): ImageVector = when (e) {
    is AgacEylemi.YeniSekmedeAc -> Icons.AutoMirrored.Outlined.OpenInNew
    is AgacEylemi.YeniPaneldeAc -> Icons.Outlined.ViewColumn
    is AgacEylemi.YenidenIndir -> Icons.Outlined.Refresh
    is AgacEylemi.KaynagiAc -> Icons.Outlined.Language
    is AgacEylemi.YokSay -> if (e.geriAl) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff
    is AgacEylemi.DigerTefsirlerdeYokSay -> if (e.geriAl) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff
    is AgacEylemi.AyetleriCikar, is AgacEylemi.TefsiriCikar -> Icons.Outlined.RemoveCircleOutline
}

/**
 * Satırın üç nokta düğmesi ve açılır menüsü. Masaüstünde satıra sağ
 * tıklamak da aynı menüyü açar; ekran okuyucu aynı eylemlere satırın
 * özel eylemlerinden ulaşır.
 */
@Composable
private fun AgacMenusu(
    baslik: String,
    menu: List<Pair<AgacEylemi, String>>,
    acik: Boolean,
    onAcik: (Boolean) -> Unit,
    onEylem: (AgacEylemi) -> Unit,
) {
    Box {
        IpucluDugme(Icons.Outlined.MoreVert, stringResource(Res.string.agac_menu, baslik), { onAcik(true) })
        AgacMenuListesi(menu, acik, onAcik, onEylem)
    }
}

/**
 * Ağaç satırının bağlam menüsü. Bağlı olduğu (anchor) kutunun altında
 * açılır; sağ tıkta bu kutu imlecin konumuna konur.
 */
@Composable
private fun AgacMenuListesi(
    menu: List<Pair<AgacEylemi, String>>,
    acik: Boolean,
    onAcik: (Boolean) -> Unit,
    onEylem: (AgacEylemi) -> Unit,
) {
    // Ayet düğümünde tefsir başına yok sayma satırları "Bu ayeti listeleme" altında toplanır
    // (Python alt menüsü; Madde 24); başlığa basınca altındakiler açılır ya da kapanır
    val (altlar, ustler) = agacMenusunuBol(menu)
    var altAcik by remember(acik) { mutableStateOf(false) }
    DropdownMenu(expanded = acik, onDismissRequest = { onAcik(false) }) {
        for ((e, etiket) in ustler) {
            DropdownMenuItem(
                text = { Text(etiket) },
                onClick = { onAcik(false); onEylem(e) },
                leadingIcon = { Icon(eylemSimgesi(e), contentDescription = null) },
            )
        }
        if (altlar.isNotEmpty()) {
            val altBaslik = stringResource(Res.string.agac_bu_ayeti_listeleme)
            DropdownMenuItem(
                text = { Text(altBaslik) },
                onClick = { altAcik = !altAcik },
                leadingIcon = { Icon(Icons.Outlined.VisibilityOff, contentDescription = null) },
                trailingIcon = {
                    Icon(if (altAcik) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null)
                },
                modifier = Modifier.semantics { if (altAcik) collapse { altAcik = false; true } else expand { altAcik = true; true } },
            )
            if (altAcik) for ((e, etiket) in altlar) {
                DropdownMenuItem(
                    text = { Text(etiket) },
                    onClick = { onAcik(false); onEylem(e) },
                    leadingIcon = { Icon(eylemSimgesi(e), contentDescription = null) },
                    modifier = Modifier.padding(start = MaterialTheme.bosluk.l),
                )
            }
        }
    }
}

@Composable
private fun AgacSatirGorunumu(
    klavyeOdagi: Boolean,
    tekDurak: Boolean,
    menuIstendi: Boolean,
    onMenuIstegiAlindi: () -> Unit,
    onTiklandi: () -> Unit,
    s: AgacSatiri,
    etkin: Boolean,
    indirmeDurumu: BolumIndirmeDurumu?,
    bolunmus: Boolean,
    onDugum: () -> Unit,
    onYaprak: (OkumaSekmesi, AcmaYeri) -> Unit,
    eylemler: List<AgacEylemi>,
    tefsirAdi: (String) -> String,
    onEylem: (AgacEylemi) -> Unit,
) {
    val girinti = MaterialTheme.bosluk.girinti * s.derinlik
    var menuAcik by remember { mutableStateOf(false) }
    // Sağ tıkla açılan menünün imleç konumu (satıra göre piksel); null ise menü üç nokta düğmesinde açılır
    var imlecKonumu by remember { mutableStateOf<Offset?>(null) }
    // Menu tuşu (Shift+F10) odaklı satırın bağlam menüsünü açar
    LaunchedEffect(menuIstendi) {
        if (menuIstendi) {
            if (eylemler.isNotEmpty()) { imlecKonumu = null; menuAcik = true }
            onMenuIstegiAlindi()
        }
    }
    val menuyuAc: (Offset) -> Unit = { k -> if (eylemler.isNotEmpty()) { imlecKonumu = k; menuAcik = true } }
    val menu = eylemler.map { it to eylemEtiketi(it, tefsirAdi) }
    val ozelEylemler = menu.map { (e, etiket) -> CustomAccessibilityAction(etiket) { onEylem(e); true } }
    val menuDugmesi: @Composable () -> Unit = {
        Box(if (tekDurak) Modifier.focusProperties { canFocus = false } else Modifier) {
            AgacMenusu(s.baslik, menu, menuAcik && imlecKonumu == null, { menuAcik = it; if (it) imlecKonumu = null }, onEylem)
        }
    }
    val durakModu = Modifier
        .then(if (tekDurak) Modifier.focusProperties { canFocus = false } else Modifier)
        .then(
            // Bağlam menüsü açıkken işlem yapılan satır kalın kenarlıkla belli olur
            when {
                menuAcik -> Modifier.border(3.dp, MaterialTheme.colorScheme.tertiary)
                klavyeOdagi -> Modifier.border(2.dp, MaterialTheme.colorScheme.primary)
                else -> Modifier
            },
        )
    // Seçili satırın bütün yazı ve simgeleri kabın kendi rengini alır (yüksek kontrastta da okunur)
    val zemin = when {
        etkin -> MaterialTheme.colorScheme.secondaryContainer
        menuAcik -> MaterialTheme.colorScheme.surfaceContainerHighest
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val yazi = MaterialTheme.colorScheme.kapUstuRengi(zemin)
    val renkler = ListItemDefaults.colors(
        containerColor = zemin,
        headlineColor = yazi,
        supportingColor = if (etkin) yazi else MaterialTheme.colorScheme.onSurfaceVariant,
        leadingIconColor = yazi,
        trailingIconColor = yazi,
    )
    val sekme = s.sekme
    Box {
    if (sekme == null) {
        val durum = stringResource(if (s.acik) Res.string.dugum_acik else Res.string.dugum_kapali)
        ListItem(
            headlineContent = { Text(s.baslik) },
            supportingContent = if (!s.acik) { { Text(stringResource(if (s.altTefsirSayisi) Res.string.dugum_alt_tefsir_sayisi else Res.string.dugum_alt_sayisi, s.altSayisi)) } } else null,
            leadingContent = { Icon(if (s.acik) Icons.Outlined.ExpandMore else Icons.AutoMirrored.Outlined.ArrowRight, contentDescription = null) },
            trailingContent = if (menu.isNotEmpty()) menuDugmesi else null,
            colors = renkler,
            modifier = durakModu
                .sagTiklamaKonumlu(menuyuAc)
                .clickable(onClickLabel = stringResource(if (s.acik) Res.string.dali_kapat else Res.string.dali_ac)) { onTiklandi(); onDugum() }
                .semantics {
                    stateDescription = durum
                    if (ozelEylemler.isNotEmpty()) customActions = ozelEylemler
                }
                .padding(start = girinti),
        )
    } else {
        val okuEtiketi = stringResource(Res.string.oku_etiketi)
        val sagEtiketi = stringResource(Res.string.sag_panelde_ac)
        val indirmeMetni = indirmeDurumu?.let { bolumDurumuMetni(it) }
        // Hazır olmayan bölümün durumu görünür alt satırda da yazılır
        val bulunamadi = indirmeDurumu == BolumIndirmeDurumu.BULUNAMADI
        val indirmeUyarisi = indirmeMetni?.takeIf { indirmeDurumu != BolumIndirmeDurumu.HAZIR && !bulunamadi }
        // Kaynakta olmayan bölüm " [mevcut değil]" ekiyle ve gri görünür (Madde 37)
        val baslik = if (bulunamadi) s.baslik + " [" + stringResource(Res.string.mevcut_degil_eki) + "]" else s.baslik
        val durum = buildList {
            if (etkin) add(stringResource(Res.string.okunuyor))
            indirmeMetni?.let(::add)
            if (s.yokSayildi) add(stringResource(Res.string.yok_sayildi))
        }.joinToString(", ")
        val altSatir = listOfNotNull(indirmeUyarisi, if (s.yokSayildi) stringResource(Res.string.yok_sayildi) else null).joinToString(" · ")
        ListItem(
            headlineContent = { Text(baslik, color = if ((s.yokSayildi || bulunamadi) && !etkin) MaterialTheme.colorScheme.onSurfaceVariant else yazi) },
            supportingContent = if (altSatir.isNotEmpty()) { { Text(altSatir) } } else null,
            trailingContent = {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    if (indirmeUyarisi != null) indirmeDurumu?.let { BolumDurumuSimgesi(it) }
                    if (s.yokSayildi) Icon(Icons.Outlined.VisibilityOff, contentDescription = null)
                    if (menu.isNotEmpty()) menuDugmesi()
                }
            },
            colors = renkler,
            modifier = durakModu
                .sagTiklamaKonumlu(menuyuAc)
                .clickable(onClickLabel = okuEtiketi) { onTiklandi(); onYaprak(sekme, AcmaYeri.ETKIN_SEKME) }
                .semantics {
                    selected = etkin
                    if (durum.isNotEmpty()) stateDescription = durum
                    customActions = buildList {
                        if (bolunmus) add(CustomAccessibilityAction(sagEtiketi) { onYaprak(sekme, AcmaYeri.YENI_PANEL); true })
                        addAll(ozelEylemler)
                    }
                }
                .padding(start = girinti),
        )
    }
        // Sağ tık menüsü: sıfır boyutlu bağlantı kutusu imlecin konumuna konur, menü onun hemen altında açılır
        imlecKonumu?.let { k ->
            Box(Modifier.offset { IntOffset(k.x.roundToInt(), k.y.roundToInt()) }) {
                AgacMenuListesi(menu, menuAcik, { menuAcik = it; if (!it) imlecKonumu = null }, onEylem)
            }
        }
    }
}

@Composable
fun bolumDurumuMetni(d: BolumIndirmeDurumu): String = stringResource(
    when (d) {
        BolumIndirmeDurumu.HAZIR -> Res.string.bolum_hazir
        BolumIndirmeDurumu.INDIRILIYOR -> Res.string.bolum_indiriliyor
        BolumIndirmeDurumu.SIRADA -> Res.string.bolum_sirada
        BolumIndirmeDurumu.HATA -> Res.string.bolum_hata
        BolumIndirmeDurumu.INDIRILMEDI -> Res.string.bolum_indirilmedi
        BolumIndirmeDurumu.BULUNAMADI -> Res.string.mevcut_degil_durumu
    },
)

/** Ağaç yaprağındaki küçük indirme simgesi; anlamı stateDescription'da, simge sessizdir. */
@Composable
private fun BolumDurumuSimgesi(d: BolumIndirmeDurumu) {
    val boy = Modifier.size(MaterialTheme.bosluk.l)
    when (d) {
        BolumIndirmeDurumu.INDIRILIYOR -> CircularProgressIndicator(boy, strokeWidth = MaterialTheme.bosluk.xs / 2)
        BolumIndirmeDurumu.SIRADA -> Icon(Icons.Outlined.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        BolumIndirmeDurumu.HATA -> Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        BolumIndirmeDurumu.INDIRILMEDI -> Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        BolumIndirmeDurumu.HAZIR, BolumIndirmeDurumu.BULUNAMADI -> Unit
    }
}

/** Sekme başlığı: "Bakara 255 · Tefsir adı". */
fun sekmeEtiketi(s: OkumaSekmesi, tefsirAdi: String): String = "${DefterAgaci.sureAdi(s.ayet.sure)} ${s.ayet.ayet} · $tefsirAdi"

/**
 * Defter sekmesi simgesindeki çözülmemiş yönlendirme sayacı (masaüstü
 * durum çubuğundaki CrossRefStatusButton). Sayı sıfırsa rozet gizlenir;
 * ekran okuyucu sayıyı ve tarama durumunu sekme durumu olarak duyar.
 */
@Composable
private fun YonlendirmeRozeti(model: DefterModeli, simge: @Composable () -> Unit) {
    val n = model.cozulmemisYonlendirme
    val durum = yonlendirmeDurumMetni(model)
    val gorunur = n > 0 || model.yonlendirme is YonlendirmeDurumu.Suruyor || model.yonlendirme == YonlendirmeDurumu.IndirmeBekleniyor
    Box(Modifier.semantics { if (gorunur) stateDescription = durum }) {
        BadgedBox(badge = { if (n > 0) Badge { Text(n.toString()) } }) { simge() }
    }
}

/**
 * Yönlendirme taramasının durum metni (Python crossref_status_button):
 * çözülmemiş sayı, tarama sürüyorsa "taranıyor", indirme bekleniyorsa
 * "indirme bitince taranacak". Sıfır da yazılır.
 */
@Composable
fun yonlendirmeDurumMetni(model: DefterModeli): String {
    val n = model.cozulmemisYonlendirme
    return when (model.yonlendirme) {
        is YonlendirmeDurumu.Suruyor -> stringResource(Res.string.yonlendirme_sayaci_taraniyor, n)
        YonlendirmeDurumu.IndirmeBekleniyor -> stringResource(Res.string.yonlendirme_sayaci_bekliyor, n)
        else -> stringResource(Res.string.yonlendirme_sayaci, n)
    }
}

/**
 * Menüyü ikiye böler: ayet düğümündeki tefsir başına yok sayma satırları
 * (ikiden çoksa) alt bölüme, kalanlar ana menüye. Saf işlevdir.
 */
internal fun <T> agacMenusunuBol(menu: List<Pair<AgacEylemi, T>>): Pair<List<Pair<AgacEylemi, T>>, List<Pair<AgacEylemi, T>>> {
    val altlar = menu.filter { (e, _) -> e is AgacEylemi.YokSay && e.ayetler != null }
    return if (altlar.size < 2) emptyList<Pair<AgacEylemi, T>>() to menu else altlar to menu.filterNot { it in altlar }
}

/** Dik telefonda ağaç çekmecesi ekran genişliğinin bu oranıyla açılır. */
private const val CEKMECE_ORANI = 0.85f
private val CEKMECE_EN_COK = 360.dp
/** Ağaç başlığı ile üç düğmenin tek satıra sığdığı en dar genişlik. */
private val AGAC_BASLIK_TEK_SATIR = 300.dp
