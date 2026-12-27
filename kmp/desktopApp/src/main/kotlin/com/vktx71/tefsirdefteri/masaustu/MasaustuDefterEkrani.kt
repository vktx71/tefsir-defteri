package com.vktx71.tefsirdefteri.masaustu

import com.vktx71.tefsirdefteri.kaynaklar.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.focusable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuOpen
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.FilterChip
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import com.vktx71.tefsirdefteri.cekirdek.PanelYonu
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.ms_kaydedildi
import com.vktx71.tefsirdefteri.kaynaklar.ms_ad_bos_kaydedilmedi
import com.vktx71.tefsirdefteri.kaynaklar.ms_tam_ekran_ipucu
import com.vktx71.tefsirdefteri.kaynaklar.agaci_daralt
import com.vktx71.tefsirdefteri.kaynaklar.agaci_goster
import com.vktx71.tefsirdefteri.kaynaklar.defterlere_don
import com.vktx71.tefsirdefteri.kaynaklar.degisikligi_yeniden_uygula
import com.vktx71.tefsirdefteri.kaynaklar.eksik_disa_aktarma_baslik
import com.vktx71.tefsirdefteri.kaynaklar.eksik_disa_aktarma_metni
import com.vktx71.tefsirdefteri.kaynaklar.eksiklerle_uret
import com.vktx71.tefsirdefteri.kaynaklar.ms_agac_etkin_duyuru
import com.vktx71.tefsirdefteri.kaynaklar.ms_bos_panel
import com.vktx71.tefsirdefteri.kaynaklar.ms_panel_adi
import com.vktx71.tefsirdefteri.kaynaklar.ms_panel_ekle
import com.vktx71.tefsirdefteri.kaynaklar.ms_panel_etkin_duyuru
import com.vktx71.tefsirdefteri.kaynaklar.sekme_ayarlar
import com.vktx71.tefsirdefteri.kaynaklar.sekme_defter
import com.vktx71.tefsirdefteri.kaynaklar.sekme_disa_aktar
import com.vktx71.tefsirdefteri.kaynaklar.sekme_okuma
import com.vktx71.tefsirdefteri.kaynaklar.vazgec
import com.vktx71.tefsirdefteri.kaynaklar.yeniden_dene
import com.vktx71.tefsirdefteri.okuma.DefterAgaci
import com.vktx71.tefsirdefteri.okuma.PanelDuzeni
import com.vktx71.tefsirdefteri.ui.bilesen.EkranDurumu
import com.vktx71.tefsirdefteri.ui.bilesen.HataGorunumu
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeDurumu
import com.vktx71.tefsirdefteri.ui.bilesen.IpucluDugme
import com.vktx71.tefsirdefteri.ui.bilesen.YukleniyorGorunumu
import com.vktx71.tefsirdefteri.ui.defter.AgacPaneli
import com.vktx71.tefsirdefteri.ui.defter.DefterBilgiSekmesiRotasi
import com.vktx71.tefsirdefteri.ui.defter.DefterOrtakPencereleri
import com.vktx71.tefsirdefteri.ui.defter.DefterModeli
import com.vktx71.tefsirdefteri.ui.defter.DisaAktarSekmesiRotasi
import com.vktx71.tefsirdefteri.ui.defter.EksikIndirmeUyarisi
import com.vktx71.tefsirdefteri.ui.defter.sekmeEtiketi
import com.vktx71.tefsirdefteri.ui.defter.yonlendirmeDurumMetni
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okio.Path
import org.jetbrains.compose.resources.stringResource

/** Defter ekranının sağ alanında gösterilen görünüm. */
enum class DefterGorunumu { OKUMA, DISA_AKTAR, DEFTER }

@Composable
fun MasaustuDefterRotasi(k: UygulamaKapsayici, y: KomutYonlendirici, oturum: DefterOturumu, eksikleriIndir: Boolean, onKapat: () -> Unit) {
    val model = oturum.model
    val kapsam = oturum.kapsam
    LaunchedEffect(oturum) {
        // Ayarlar'dan dönünce yeniden yüklenmez; model ve işler oturumda sürer
        if (oturum.yuklendi) return@LaunchedEffect
        oturum.yuklendi = true
        model.yukle()
        // Var olan defter açılınca da eksikler kendiliğinden iner (Madde 26); büyük kapsamda onay sorulur
        if (model.defter != null) kapsam.launch { model.otomatikIndir() }
    }
    when (val d = model.durum) {
        EkranDurumu.Yukleniyor -> YukleniyorGorunumu()
        is EkranDurumu.Hata -> Column(Modifier.fillMaxSize()) {
            IpucluDugme(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(Res.string.defterlere_don), onKapat)
            HataGorunumu(d.mesaj, { kapsam.launch { model.yukle() } })
        }
        is EkranDurumu.Dolu -> MasaustuDefterEkrani(k, y, oturum, onKapat)
    }
}

/**
 * Defter çalışma ekranı (Python MainWindow): solda sabit, daraltılabilir
 * ağaç; sağda birden çok bağımsız okuma paneli, her panelde kendi
 * sekmeleri. Ağaçtan seçilen bölüm etkin panelde sekme olarak açılır.
 * Dışa aktarma ve defter bilgisi aynı alanda, üst çubuktaki seçiciyle
 * ya da kısayolla açılır; Esc okumaya döndürür.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MasaustuDefterEkrani(k: UygulamaKapsayici, y: KomutYonlendirici, oturum: DefterOturumu, onKapat: () -> Unit) {
    val model = oturum.model
    val defter = model.defter ?: return
    // Uzun işler oturum kapsamında: Ayarlar'a gidip dönmek onları kesmez
    val kapsam = oturum.kapsam
    val bildirim = remember { SnackbarHostState() }
    // Ekran yeniden kurulunca (Ayarlar'dan dönüş) düzen ve görünüm oturumdan sürer
    var duzen by remember(oturum) { mutableStateOf(oturum.duzen ?: PanelDuzeni.coz(defter.arayuzDurumu, defter)) }
    var gorunum by oturum::gorunum
    var agacAcik by oturum::agacAcik
    /** -1 ağaç, 0.. panel; F6 bu sırayla dolaşır. */
    var odak by oturum::odak
    var aramaIstegi by remember { mutableStateOf(0) }
    /** Panel kimliğine göre metin içi arama (Ctrl+F) istek sayacı. */
    val metinAramaIstekleri = remember { androidx.compose.runtime.mutableStateMapOf<String, Int>() }
    /** Panel kimliğine göre F3 / Shift+F3 isteği: sayaç ve yön. */
    val eslesmeIstekleri = remember { androidx.compose.runtime.mutableStateMapOf<String, Pair<Int, Int>>() }
    var odakIstegi by remember { mutableStateOf<Int?>(null) }
    val agacOdagi = remember { FocusRequester() }
    val aramaOdagi = remember { FocusRequester() }
    val panelOdaklari = remember { mutableMapOf<String, FocusRequester>() }
    fun panelOdagi(kimlik: String) = panelOdaklari.getOrPut(kimlik) { FocusRequester() }
    val sira = remember(defter) { DefterAgaci.okumaSirasi(defter) }
    val tefsirAdi: (String) -> String = { k.kaynaklar.katalog.tefsir(it)?.ad ?: it }

    SideEffect {
        // Gövde düzeni okuduğu için her düzen değişikliğinde çalışır
        oturum.duzen = duzen
        y.yanYanaMi = duzen.yon == PanelYonu.YATAY
        y.baslik = "${defter.ad} · Tefsir Defteri"
        // Ağaç etkin panelin etkin sekmesini vurgular
        model.etkinPaneliYansit(duzen.aktif.sekmeler, duzen.aktif.etkin)
    }
    // Ayet ya da tefsir çıkarılınca o bölümlerin sekmeleri kapanır
    LaunchedEffect(defter) { duzen = duzen.deftereUyarla(defter) }
    // Okuma düzeni defterle saklanır (Python ile aynı biçim); sık değişiklikte bir kez yazılır.
    // Çıkışta ve ekrandan ayrılırken bu gecikme beklenmez (DefterOturumu.kaydet).
    LaunchedEffect(duzen, model.acikDugumler) {
        delay(800)
        oturum.kaydet()
    }
    DisposableEffect(oturum) {
        onDispose { kapsam.launch { oturum.kaydet() } }
    }
    val indirmeBitti = model.indirme.durum is IndirmeDurumu.Bitti
    LaunchedEffect(defter.ayetler, defter.tefsirler, defter.yokSayilanlar, indirmeBitti) { model.eksikleriDenetle() }
    val indirmeSuruyor = model.indirme.suruyor
    LaunchedEffect(indirmeSuruyor, model.kapsamSurumu, defter.ayetler, defter.tefsirler, k.katalogSurumu) {
        kapsam.launch { model.taramaKapsamiDegisti() }
    }

    val yenidenUygulaEtiketi = stringResource(Res.string.degisikligi_yeniden_uygula)
    LaunchedEffect(model.kayitHatasi) {
        val hata = model.kayitHatasi ?: return@LaunchedEffect
        model.kayitHatasi = null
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
    // Odak istekleri bir sonraki çizimden sonra uygulanır (bölge o an kurulmamış olabilir)
    LaunchedEffect(odakIstegi) {
        val b = odakIstegi ?: return@LaunchedEffect
        odakIstegi = null
        runCatching {
            if (b < 0) agacOdagi.requestFocus() else duzen.paneller.getOrNull(b)?.let { panelOdagi(it.kimlik).requestFocus() }
        }
    }
    LaunchedEffect(aramaIstegi) {
        if (aramaIstegi > 0) runCatching { aramaOdagi.requestFocus() }
    }

    fun bolgeyeGit(b: Int) {
        gorunum = DefterGorunumu.OKUMA
        odak = b
        if (b >= 0) duzen = duzen.panelSec(b)
        odakIstegi = b
    }

    fun agactaAra() {
        gorunum = DefterGorunumu.OKUMA
        agacAcik = true
        odak = -1
        aramaIstegi++
    }

    /** Görünmeyen okuma alanını değiştiren komutlar; okuma dışındaki görünümde önce okumaya dönülür. */
    fun okumadaMi(): Boolean {
        if (gorunum == DefterGorunumu.OKUMA) return true
        gorunum = DefterGorunumu.OKUMA
        return false
    }

    val kaydedildiMetni = stringResource(Res.string.ms_kaydedildi)
    val adBosMetni = stringResource(Res.string.ms_ad_bos_kaydedilmedi)
    val islev by rememberUpdatedState<(Komut) -> Boolean> { komut ->
        // Eksik bölüm sorusu açıkken Esc onu kapatır; öteki komutlar arkadaki ekrana gitmez
        if (model.eksikliDisaAktarmaSorusu != null) {
            if (komut == Komut.GERI) model.eksikliDisaAktarmadanVazgec()
            return@rememberUpdatedState komut != Komut.CIKIS && komut != Komut.TAM_EKRAN
        }
        when (komut) {
            Komut.SONRAKI_BOLGE, Komut.ONCEKI_BOLGE -> {
                val yon = if (komut == Komut.SONRAKI_BOLGE) 1 else -1
                val simdiki = if (odak < 0 && agacAcik) -1 else duzen.etkinPanel
                bolgeyeGit(OdakBolgeleri.sonraki(simdiki, duzen.paneller.size, agacAcik, yon))
                true
            }
            Komut.SEKMEYI_KAPAT -> { if (okumadaMi()) duzen = duzen.etkinSekmeyiKapat(); true }
            Komut.SONRAKI_SEKME -> { if (okumadaMi()) duzen = duzen.sonrakiSekme(1); true }
            Komut.ONCEKI_SEKME -> { if (okumadaMi()) duzen = duzen.sonrakiSekme(-1); true }
            Komut.PANEL_EKLE -> {
                if (duzen.panelEklenebilir) { duzen = duzen.panelEkle(); bolgeyeGit(duzen.etkinPanel) }
                true
            }
            Komut.PANELI_KAPAT -> {
                if (okumadaMi()) { duzen = duzen.panelKapat(); bolgeyeGit(duzen.etkinPanel) }
                true
            }
            Komut.ARA -> { agactaAra(); true }
            Komut.METINDE_ARA -> {
                // Okuma panelinde (ağaç odakta değilken) ve panelde açık bölüm varken metin içinde arar;
                // yoksa eskisi gibi ağaçta arar
                val pd = duzen.paneller.getOrNull(duzen.etkinPanel)
                val agactaMi = odak < 0 && agacAcik
                if (gorunum == DefterGorunumu.OKUMA && !agactaMi && pd?.etkinSekme != null) {
                    metinAramaIstekleri[pd.kimlik] = (metinAramaIstekleri[pd.kimlik] ?: 0) + 1
                    odak = duzen.etkinPanel
                } else {
                    agactaAra()
                }
                true
            }
            Komut.SONRAKI_ESLESME, Komut.ONCEKI_ESLESME -> {
                val pd = duzen.paneller.getOrNull(duzen.etkinPanel)
                if (gorunum == DefterGorunumu.OKUMA && pd?.etkinSekme != null) {
                    val eski = eslesmeIstekleri[pd.kimlik]?.first ?: 0
                    eslesmeIstekleri[pd.kimlik] = (eski + 1) to (if (komut == Komut.SONRAKI_ESLESME) 1 else -1)
                }
                true
            }
            Komut.AGACI_AC_KAPA -> {
                agacAcik = !agacAcik
                if (!agacAcik && odak < 0) bolgeyeGit(duzen.etkinPanel)
                true
            }
            Komut.ONCEKI_BOLUM -> { if (okumadaMi()) duzen = duzen.komsuyaGec(duzen.etkinPanel, sira, -1, model.yokSayilanMi(defter)); true }
            Komut.SONRAKI_BOLUM -> { if (okumadaMi()) duzen = duzen.komsuyaGec(duzen.etkinPanel, sira, 1, model.yokSayilanMi(defter)); true }
            Komut.YAZI_BUYUT -> { if (okumadaMi()) duzen = duzen.olcekDegistir(duzen.etkinPanel, 1); true }
            Komut.YAZI_KUCULT -> { if (okumadaMi()) duzen = duzen.olcekDegistir(duzen.etkinPanel, -1); true }
            Komut.DISA_AKTAR -> {
                gorunum = if (gorunum == DefterGorunumu.DISA_AKTAR) DefterGorunumu.OKUMA else DefterGorunumu.DISA_AKTAR
                true
            }
            Komut.DEFTER_BILGISI -> {
                gorunum = if (gorunum == DefterGorunumu.DEFTER) DefterGorunumu.OKUMA else DefterGorunumu.DEFTER
                true
            }
            Komut.GERI -> if (gorunum != DefterGorunumu.OKUMA) { gorunum = DefterGorunumu.OKUMA; true } else false
            // Dosya > Kaydet (Ctrl+S): yazılmamış ad ve açıklama ile okuma düzeni hemen diske yazılır
            Komut.KAYDET -> {
                kapsam.launch {
                    val adTamam = model.bilgiTaslaginiKaydet()
                    oturum.kaydet()
                    if (model.kayitHatasi == null) bildirim.showSnackbar(if (adTamam) kaydedildiMetni else adBosMetni)
                }
                true
            }
            Komut.AYET_EKLE -> { model.ayetEklemeAcik = true; true }
            Komut.TEFSIR_EKLE -> { model.tefsirEklemeAcik = true; true }
            Komut.TUMUNU_YENIDEN_INDIR -> { model.tumunuYenidenIndirSorusu = true; true }
            // Araçlar menüsünden biçime özel dışa aktarma: yalnız o biçim seçili açılır (Madde 19)
            Komut.EPUB_OLUSTUR, Komut.PDF_OLUSTUR, Komut.HTML_OLUSTUR -> {
                model.istenenBicim = when (komut) {
                    Komut.EPUB_OLUSTUR -> com.vktx71.tefsirdefteri.cekirdek.DisaAktarmaBicimi.EPUB
                    Komut.PDF_OLUSTUR -> com.vktx71.tefsirdefteri.cekirdek.DisaAktarmaBicimi.PDF
                    else -> com.vktx71.tefsirdefteri.cekirdek.DisaAktarmaBicimi.HTML
                }
                gorunum = DefterGorunumu.DISA_AKTAR
                true
            }
            // Araçlar > Yönlendirme Taraması: tarama başlar, sonuçlar Defter görünümünde
            Komut.YONLENDIRME_TARAMASI -> {
                gorunum = DefterGorunumu.DEFTER
                kapsam.launch { model.yonlendirmeTaramasiIste(genis = model.genisTarama) }
                true
            }
            else -> false
        }
    }
    DisposableEffect(y) {
        y.ekran = { islev(it) }
        y.yerlesimIslevi = { yatay -> duzen = duzen.yonDegistir(if (yatay) PanelYonu.YATAY else PanelYonu.DIKEY) }
        y.panelSayisiIslevi = { n ->
            gorunum = DefterGorunumu.OKUMA
            duzen = duzen.panelSayisiAyarla(n)
        }
        onDispose {
            y.ekran = null
            y.yerlesimIslevi = null
            y.panelSayisiIslevi = null
            y.panelSayisi = 0
        }
    }
    SideEffect { y.panelSayisi = duzen.paneller.size }

    // Durum çubuğu: etkin bölge ekran okuyucuya da duyurulur (Python describe_panel)
    val aktif = duzen.aktif
    val panelAdi = stringResource(Res.string.ms_panel_adi, duzen.etkinPanel + 1)
    val bosMetni = stringResource(Res.string.ms_bos_panel)
    val duyuru = if (odak < 0 && agacAcik) stringResource(Res.string.ms_agac_etkin_duyuru)
    else stringResource(Res.string.ms_panel_etkin_duyuru, panelAdi, aktif.etkinSekme?.let { sekmeEtiketi(it, tefsirAdi(it.tefsir)) } ?: bosMetni)

    // Tam ekran okuma modu (F11): üst çubuk, ağaç ve durum çubuğu gizlenir; çıkış ipucu bir süre görünür
    val okumaModu = y.okumaModu
    val tamEkranIpucu = stringResource(Res.string.ms_tam_ekran_ipucu)
    LaunchedEffect(okumaModu) {
        if (okumaModu) bildirim.showSnackbar(tamEkranIpucu, duration = SnackbarDuration.Short)
    }
    Scaffold(
        topBar = {
            if (!okumaModu) TopAppBar(
                title = { Text(defter.ad, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                navigationIcon = {
                    Row {
                        IpucluDugme(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(Res.string.defterlere_don), onKapat)
                        IpucluDugme(
                            if (agacAcik) Icons.AutoMirrored.Outlined.MenuOpen else Icons.Outlined.Menu,
                            stringResource(if (agacAcik) Res.string.agaci_daralt else Res.string.agaci_goster),
                            { islev(Komut.AGACI_AC_KAPA) },
                        )
                    }
                },
                actions = {
                    val secenekler = listOf(
                        DefterGorunumu.OKUMA to stringResource(Res.string.sekme_okuma),
                        DefterGorunumu.DISA_AKTAR to stringResource(Res.string.sekme_disa_aktar),
                        DefterGorunumu.DEFTER to stringResource(Res.string.sekme_defter) +
                            (model.cozulmemisYonlendirme.takeIf { it > 0 }?.let { " ($it)" } ?: ""),
                    )
                    // Sekme gibi davranan seçici; etiketler kırpılmadan sığar
                    Row(
                        Modifier.selectableGroup(),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(MaterialTheme.bosluk.s),
                    ) {
                        for ((g, ad) in secenekler) {
                            FilterChip(
                                selected = gorunum == g,
                                onClick = { gorunum = g },
                                label = { Text(ad, maxLines = 1, softWrap = false) },
                                modifier = Modifier.semantics { role = Role.Tab },
                            )
                        }
                    }
                    IpucluDugme(Icons.Outlined.ViewColumn, stringResource(Res.string.ms_panel_ekle), { islev(Komut.PANEL_EKLE) }, etkin = duzen.panelEklenebilir)
                    IpucluDugme(Icons.Outlined.Settings, stringResource(Res.string.sekme_ayarlar), { y.calistir(Komut.AYARLAR) })
                },
            )
        },
        snackbarHost = { SnackbarHost(bildirim) },
        bottomBar = {
            if (!okumaModu) Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(
                    duyuru,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                        .padding(horizontal = MaterialTheme.bosluk.l, vertical = MaterialTheme.bosluk.xs)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
                // Yönlendirme taraması durumu her zaman görünür; tıklayınca Defter görünümü açılır
                val yonDurum = yonlendirmeDurumMetni(model)
                val yonAciklama = stringResource(Res.string.yonlendirme_durum_dugmesi_aciklama)
                androidx.compose.material3.TextButton(
                    onClick = { gorunum = DefterGorunumu.DEFTER },
                    modifier = Modifier.semantics {
                        liveRegion = LiveRegionMode.Polite
                        stateDescription = yonAciklama
                    },
                ) { Text(yonDurum, style = MaterialTheme.typography.bodyMedium, maxLines = 1) }
                }
            }
        },
    ) { ic ->
        Column(Modifier.padding(ic).fillMaxSize().semantics { paneTitle = defter.ad }) {
            val uyariGorunur = gorunum != DefterGorunumu.DISA_AKTAR && model.indirmeSeridiGorunur && !okumaModu
            if (uyariGorunur) EksikIndirmeUyarisi(model, onIndir = { kapsam.launch { model.eksikleriIndir() } })
            IndirmeDetayPenceresi(model, onYenidenDene = { kapsam.launch { model.yenidenDene() } })
            Row(Modifier.weight(1f).fillMaxWidth()) {
                if (agacAcik && !okumaModu) {
                    val yogunluk = androidx.compose.ui.platform.LocalDensity.current
                    var olculenGenislik by remember { mutableStateOf(0f) }
                    val genislikModu = oturum.agacGenisligi?.let { Modifier.width(it.dp) } ?: MaterialTheme.bosluk.yanPanelGenisligi()
                    Surface(
                        genislikModu.fillMaxHeight().onSizeChanged { olculenGenislik = with(yogunluk) { it.width.toDp().value } },
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        // F6 odağı ağacın satır listesine gelir (tek durak, ok tuşlarıyla gezinilir)
                        Box(Modifier.onFocusChanged { if (it.hasFocus) odak = -1 }) {
                            AgacPaneli(
                                k, model,
                                onYaprak = { s, yer ->
                                    // Normal tıklama etkin sekmede açar; yeni sekme ve yeni panel menüdedir (Madde 41)
                                    duzen = when (yer) {
                                        com.vktx71.tefsirdefteri.okuma.AcmaYeri.ETKIN_SEKME -> duzen.etkinSekmedeAc(s)
                                        com.vktx71.tefsirdefteri.okuma.AcmaYeri.YENI_SEKME -> duzen.sekmeAc(s)
                                        com.vktx71.tefsirdefteri.okuma.AcmaYeri.YENI_PANEL -> duzen.yeniPaneldeAc(s)
                                    }
                                    gorunum = DefterGorunumu.OKUMA
                                    if (yer == com.vktx71.tefsirdefteri.okuma.AcmaYeri.YENI_PANEL) bolgeyeGit(duzen.etkinPanel)
                                    kapsam.launch { model.eksikseIndir(s) }
                                },
                                bolunmus = false,
                                yeniPanelEylemi = true,
                                ekranKapsami = kapsam,
                                bildir = { bildirim.showSnackbar(it) },
                                aramaOdagi = aramaOdagi,
                                listeOdagi = agacOdagi,
                            )
                        }
                    }
                    // Ağaç ile okuma alanı arasındaki bölücü sürüklenerek genişletilir (Madde 42)
                    SurukleBolucu(dikey = true, etiket = stringResource(Res.string.bolucu_agac), onKaydir = { px ->
                        val su = oturum.agacGenisligi ?: olculenGenislik
                        oturum.agacGenisligi = (su + with(yogunluk) { px.toDp().value }).coerceIn(AGAC_EN_DAR, AGAC_EN_GENIS)
                    })
                }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    when (gorunum) {
                        DefterGorunumu.OKUMA -> OkumaAlani(
                            k, model, duzen, sira, tefsirAdi,
                            paylar = oturum.panelPaylari,
                            odakIcin = ::panelOdagi,
                            aramaIstegi = { metinAramaIstekleri[it] ?: 0 },
                            eslesmeIstegi = { eslesmeIstekleri[it] ?: (0 to 1) },
                            odakBolgesi = odak,
                            onDuzen = { donustur -> duzen = donustur(duzen) },
                            onPanelOdaklandi = { i -> odak = i; if (duzen.etkinPanel != i) duzen = duzen.panelSec(i) },
                            isKapsami = kapsam,
                            escKaydi = y::escIsleyicisiEkle,
                        )
                        DefterGorunumu.DISA_AKTAR -> DisaAktarSekmesiRotasi(k, model, ekranKapsami = kapsam)
                        DefterGorunumu.DEFTER -> DefterBilgiSekmesiRotasi(k, model, ekranKapsami = kapsam)
                    }
                }
            }
        }
    }
}

/** Paneller yan yana ya da alt alta; her panel eşit pay alır. */
@Composable
private fun OkumaAlani(
    k: UygulamaKapsayici,
    model: DefterModeli,
    duzen: PanelDuzeni,
    sira: List<com.vktx71.tefsirdefteri.cekirdek.OkumaSekmesi>,
    tefsirAdi: (String) -> String,
    /** Panel kimliğine göre bölücüyle ayarlanan pay (Madde 42). */
    paylar: MutableMap<String, Float>,
    odakIcin: (String) -> FocusRequester,
    aramaIstegi: (String) -> Int,
    eslesmeIstegi: (String) -> Pair<Int, Int>,
    odakBolgesi: Int,
    onDuzen: ((PanelDuzeni) -> PanelDuzeni) -> Unit,
    onPanelOdaklandi: (Int) -> Unit,
    isKapsami: kotlinx.coroutines.CoroutineScope,
    escKaydi: ((() -> Boolean) -> (() -> Unit))? = null,
) {
    val panel: @Composable (Int, Modifier) -> Unit = { i, m ->
        val pd = duzen.paneller[i]
        OkumaPaneliGorunumu(
            k, model, i, pd,
            etkin = i == duzen.etkinPanel,
            odakta = i == duzen.etkinPanel && odakBolgesi >= 0,
            komsuOnce = duzen.komsuVarMi(i, sira, -1, model.defter?.let(model::yokSayilanMi) ?: { false }),
            komsuSonra = duzen.komsuVarMi(i, sira, 1, model.defter?.let(model::yokSayilanMi) ?: { false }),
            tekPanel = duzen.paneller.size == 1,
            tefsirAdi = tefsirAdi,
            odak = odakIcin(pd.kimlik),
            onDuzen = onDuzen,
            sira = sira,
            onOdaklandi = { onPanelOdaklandi(i) },
            isKapsami = isKapsami,
            modifier = m,
            aramaIstegi = aramaIstegi(pd.kimlik),
            eslesmeIstegi = eslesmeIstegi(pd.kimlik),
            panelSayisi = duzen.paneller.size,
            escKaydi = escKaydi,
        )
    }
    val kimlikler = duzen.paneller.map { it.kimlik }
    fun pay(i: Int) = paylar[kimlikler[i]] ?: 1f
    var alanBoyu by remember { mutableStateOf(1) }
    val bolucuEtiketi = stringResource(Res.string.bolucu_panel)
    // Bölücü sürüklenince iki komşu panelin payı aktarılır; hiçbir panel %10'un altına inmez
    fun aktar(i: Int, px: Float) {
        val toplam = kimlikler.indices.sumOf { pay(it).toDouble() }.toFloat()
        val fark = px / alanBoyu.coerceAtLeast(1) * toplam
        val enAz = toplam * PANEL_EN_AZ_ORAN
        val once = pay(i - 1); val sonra = pay(i)
        val d = fark.coerceIn(enAz - once, sonra - enAz)
        paylar[kimlikler[i - 1]] = once + d
        paylar[kimlikler[i]] = sonra - d
    }
    if (duzen.yon == PanelYonu.YATAY) {
        Row(Modifier.fillMaxSize().onSizeChanged { alanBoyu = it.width }) {
            for (i in duzen.paneller.indices) {
                if (i > 0) SurukleBolucu(dikey = true, etiket = bolucuEtiketi, onKaydir = { aktar(i, it) })
                // Anahtar panel kimliğidir: panel kapanınca öbürlerinin durumu karışmaz
                androidx.compose.runtime.key(duzen.paneller[i].kimlik) { panel(i, Modifier.weight(pay(i)).fillMaxHeight()) }
            }
        }
    } else {
        Column(Modifier.fillMaxSize().onSizeChanged { alanBoyu = it.height }) {
            for (i in duzen.paneller.indices) {
                if (i > 0) SurukleBolucu(dikey = false, etiket = bolucuEtiketi, onKaydir = { aktar(i, it) })
                androidx.compose.runtime.key(duzen.paneller[i].kimlik) { panel(i, Modifier.weight(pay(i)).fillMaxWidth()) }
            }
        }
    }
}

/** Bölücüyle ağaç genişliği sınırları (dp). */
private const val AGAC_EN_DAR = 180f
private const val AGAC_EN_GENIS = 720f

/** Bir panelin toplam paydaki en küçük oranı. */
private const val PANEL_EN_AZ_ORAN = 0.1f
