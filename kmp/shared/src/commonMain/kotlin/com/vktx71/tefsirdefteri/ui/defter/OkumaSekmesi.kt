package com.vktx71.tefsirdefteri.ui.defter

import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.decodeToImageBitmap
import androidx.compose.ui.unit.em
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.unit.dp
import com.vktx71.tefsirdefteri.okuma.OkumaParcasi

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalDensity
import com.vktx71.tefsirdefteri.ui.tema.Yerlesim
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.NavigateBefore
import androidx.compose.material.icons.automirrored.outlined.NavigateNext
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.TextDecrease
import androidx.compose.material.icons.outlined.TextIncrease
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import com.vktx71.tefsirdefteri.cekirdek.OkumaSekmesi
import com.vktx71.tefsirdefteri.kaynaklar.*
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Search
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.bolum_bicimlenemedi
import com.vktx71.tefsirdefteri.kaynaklar.bolumu_indir
import com.vktx71.tefsirdefteri.kaynaklar.ilk_bolumden_basla
import com.vktx71.tefsirdefteri.kaynaklar.kapak_onizleme
import com.vktx71.tefsirdefteri.kaynaklar.icerik_indirilmemis
import com.vktx71.tefsirdefteri.kaynaklar.icerik_kaynakta_yok
import com.vktx71.tefsirdefteri.kaynaklar.karsilastirmayi_ac
import com.vktx71.tefsirdefteri.kaynaklar.sekmeyi_kapat_adli
import com.vktx71.tefsirdefteri.kaynaklar.karsilastirmayi_kapat
import com.vktx71.tefsirdefteri.kaynaklar.okuma_bos_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.okuma_bos_aciklama_dokunmatik
import com.vktx71.tefsirdefteri.ui.tema.dokunmatikPlatform
import com.vktx71.tefsirdefteri.kaynaklar.okuma_bos_baslik
import com.vktx71.tefsirdefteri.kaynaklar.onceki_bolum
import com.vktx71.tefsirdefteri.kaynaklar.sag_panel
import com.vktx71.tefsirdefteri.kaynaklar.sekmeyi_kapat
import com.vktx71.tefsirdefteri.kaynaklar.sol_panel
import com.vktx71.tefsirdefteri.kaynaklar.sonraki_bolum
import com.vktx71.tefsirdefteri.kaynaklar.yazi_buyut
import com.vktx71.tefsirdefteri.kaynaklar.yazi_kucult
import com.vktx71.tefsirdefteri.kaynaklar.yok_say
import com.vktx71.tefsirdefteri.kaynaklar.yok_sayildi
import com.vktx71.tefsirdefteri.kaynaklar.yok_sayildi_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.yok_saymayi_geri_al
import com.vktx71.tefsirdefteri.kaynaklar.agaci_ac
import com.vktx71.tefsirdefteri.okuma.BlokTuru
import com.vktx71.tefsirdefteri.okuma.DefterAgaci
import com.vktx71.tefsirdefteri.okuma.OkumaBicimleyici
import com.vktx71.tefsirdefteri.okuma.OkumaBlogu
import com.vktx71.tefsirdefteri.ui.bilesen.BosGorunum
import com.vktx71.tefsirdefteri.ui.bilesen.HataGorunumu
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeDurumu
import com.vktx71.tefsirdefteri.ui.bilesen.BolumIndirmeDurumu
import com.vktx71.tefsirdefteri.ui.bilesen.IpucluDugme
import com.vktx71.tefsirdefteri.ui.bilesen.YukleniyorGorunumu
import com.vktx71.tefsirdefteri.ui.bilesen.sebepMetni
import com.vktx71.tefsirdefteri.ui.tema.amiriAilesi
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import com.vktx71.tefsirdefteri.ui.tema.koyuMu
import com.vktx71.tefsirdefteri.ui.tema.okumaBaslikStili
import com.vktx71.tefsirdefteri.ui.tema.okumaStili
import com.vktx71.tefsirdefteri.uygulama.OkumaYaziTipi
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

@Composable
fun OkumaSekmesiRotasi(k: UygulamaKapsayici, model: DefterModeli, onAgaciAc: () -> Unit, onBolmeSigmadi: () -> Unit = {}) {
    val defter = model.defter ?: return
    val tefsirAdi: (String) -> String = { k.kaynaklar.katalog.tefsir(it)?.ad ?: it }

    if (model.sekmeler.isEmpty()) {
        val ilk = remember(defter) { DefterAgaci.okumaSirasi(defter).firstOrNull() }
        BosGorunum(
            ikon = Icons.AutoMirrored.Outlined.MenuBook,
            baslik = stringResource(Res.string.okuma_bos_baslik),
            aciklama = stringResource(if (dokunmatikPlatform) Res.string.okuma_bos_aciklama_dokunmatik else Res.string.okuma_bos_aciklama),
            eylemEtiketi = stringResource(if (ilk != null) Res.string.ilk_bolumden_basla else Res.string.agaci_ac),
            eylem = { if (ilk != null) model.sekmeAc(ilk) else onAgaciAc() },
            gorsel = kapakOnizlemesi(k, model),
            gorselAciklamasi = stringResource(Res.string.kapak_onizleme),
        )
        return
    }

    // İki panel kararı pencere sınıfına değil, ağaçtan sonra kalan genişliğe ve
    // etkin yazı ölçeğine (sistem yazı boyutu x okuma ölçeği) göre verilir
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val yaziOlcegi = LocalDensity.current.fontScale * k.ayarlar.okumaOlcegi
        val genis = Yerlesim.ikiPanelSigarMi(maxWidth, yaziOlcegi)
        // Sığmayan karşılaştırma kapatılır; ağaçtaki "karşılaştırma panelinde aç" eylemi görünmeyen panele gitmesin
        LaunchedEffect(genis, model.ikinciSekme) {
            if (!genis && model.ikinciSekme != null) {
                model.bolmeyiDegistir()
                onBolmeSigmadi()
            }
        }
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SekmeCubugu(model, tefsirAdi, Modifier.weight(1f))
                if (genis && model.sekmeler.size >= 2) {
                    val bolunmus = model.ikinciSekme != null
                    IpucluDugme(
                        Icons.Outlined.ViewColumn,
                        stringResource(if (bolunmus) Res.string.karsilastirmayi_kapat else Res.string.karsilastirmayi_ac),
                        model::bolmeyiDegistir,
                    )
                }
            }
            HorizontalDivider()
            val ikinci = model.ikinciSekme
            if (genis && ikinci != null) {
                Row(Modifier.fillMaxSize()) {
                    OkumaPaneli(k, model, sagPanel = false, tefsirAdi, Modifier.weight(1f), stringResource(Res.string.sol_panel))
                    VerticalDivider()
                    Column(Modifier.weight(1f)) {
                        IkinciPanelSecici(model, tefsirAdi)
                        OkumaPaneli(k, model, sagPanel = true, tefsirAdi, Modifier.weight(1f), stringResource(Res.string.sag_panel))
                    }
                }
            } else {
                OkumaPaneli(k, model, sagPanel = false, tefsirAdi, Modifier.fillMaxSize(), null)
            }
        }
    }
}

/** Üstte kaydırılabilir sekme çubuğu; her sekmede kapatma düğmesi. */
@Composable
private fun SekmeCubugu(model: DefterModeli, tefsirAdi: (String) -> String, modifier: Modifier) {
    val kapatEtiketi = stringResource(Res.string.sekmeyi_kapat)
    PrimaryScrollableTabRow(selectedTabIndex = model.etkinSekme.coerceIn(0, model.sekmeler.lastIndex), modifier = modifier, edgePadding = MaterialTheme.bosluk.s) {
        model.sekmeler.forEachIndexed { i, s ->
            val etiket = sekmeEtiketi(s, tefsirAdi(s.tefsir))
            Tab(
                selected = i == model.etkinSekme,
                onClick = { model.sekmeSec(i) },
                modifier = Modifier.semantics { customActions = listOf(CustomAccessibilityAction(kapatEtiketi) { model.sekmeKapat(i); true }) },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = MaterialTheme.bosluk.m)) {
                    Text(etiket, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
                    IpucluDugme(Icons.Outlined.Close, stringResource(Res.string.sekmeyi_kapat_adli, etiket), { model.sekmeKapat(i) })
                }
            }
        }
    }
}

/** Sağ panelde hangi sekmenin okunacağı; açık sekmeler arasında tek dokunuşla seçilir. */
@Composable
private fun IkinciPanelSecici(model: DefterModeli, tefsirAdi: (String) -> String) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = MaterialTheme.bosluk.s), horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
        model.sekmeler.forEachIndexed { i, s ->
            androidx.compose.material3.FilterChip(
                selected = i == model.ikinciSekme,
                onClick = { model.sekmeSec(i, sagPanel = true) },
                label = { Text(sekmeEtiketi(s, tefsirAdi(s.tefsir)), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }
    }
}

/** Tek tefsir bölümünün okuma paneli: araç çubuğu ve içerik. */
@Composable
private fun OkumaPaneli(
    k: UygulamaKapsayici,
    model: DefterModeli,
    sagPanel: Boolean,
    tefsirAdi: (String) -> String,
    modifier: Modifier,
    panelAdi: String?,
) {
    val defter = model.defter ?: return
    val kapsam = rememberCoroutineScope()
    val idx = if (sagPanel) model.ikinciSekme ?: return else model.etkinSekme
    val s = model.sekmeler.getOrNull(idx) ?: return
    val ayarlar = k.ayarlar
    val yokSayildi = defter.yokSayildiMi(s.tefsir, s.ayet.sure, s.ayet.ayet)
    val koyu = ayarlar.tema.koyuMu()
    val indirmeBitti = model.indirme.durum is IndirmeDurumu.Bitti
    // Android metin içi arama ve tümünü kopyalama (Madde 35, 36)
    var aramaAcik by remember { mutableStateOf(false) }
    var sorgu by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue("")) }
    var etkinEslesme by remember { mutableStateOf(0) }
    var eslesmeSayisi by remember { mutableStateOf(0) }
    var aramaIstegi by remember { mutableStateOf(0) }
    var kopyaIstegi by remember { mutableStateOf(0) }
    LaunchedEffect(s) { etkinEslesme = 0; eslesmeSayisi = 0 }

    // Bölüm arka planda inerken açıldıysa inmesi bittiği anda metin kendiliğinden yenilenir
    val bolumDurumu = model.bolumDurumu(s)
    val icerik by produceState<IcerikDurumu>(IcerikDurumu.Yukleniyor, s, indirmeBitti, bolumDurumu, model.icerikSurumu) {
        value = IcerikDurumu.Yukleniyor
        value = model.icerikOku(s)
    }

    BoxWithConstraints(modifier) {
        // Büyük yazıda ve yatay ekranda üst kontroller okuma alanını yutmasın:
        // panelin en çok %40'ını alır, sığmayan kısmı kendi içinde kaydırılır
        val ustSinir = maxHeight * UST_KONTROL_EN_COK_ORANI
        val kisa = maxHeight < KISA_PANEL_YUKSEKLIGI
        Column(Modifier.fillMaxSize()) {
            // Yatay telefonda (kısa yükseklik) düğme satırı hiç kesilmez: yalnız başlık ve
            // açıklama kendi içinde kaydırılır, düğmeler her zaman tam yükseklikte kalır
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.heightIn(max = maxOf(ustSinir, UST_KONTROL_EN_AZ))) {
                Column(Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.bosluk.l, vertical = if (kisa) MaterialTheme.bosluk.xs else MaterialTheme.bosluk.s)) {
                Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState())) {
                    Text(
                        listOfNotNull(panelAdi, "${DefterAgaci.sureAdi(s.ayet.sure)} ${s.ayet.ayet}").joinToString(": "),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = if (kisa) 1 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        com.vktx71.tefsirdefteri.ui.secim.tefsirTamAdiSaglayici(k.kaynaklar.katalog)(s.tefsir),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (kisa) 1 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (yokSayildi) {
                        Text(
                            stringResource(Res.string.yok_sayildi_aciklama),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
                    Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                        IpucluDugme(Icons.AutoMirrored.Outlined.NavigateBefore, stringResource(Res.string.onceki_bolum), { model.komsuyaGec(-1, sagPanel) }, etkin = model.komsuVarMi(-1, sagPanel))
                        IpucluDugme(Icons.AutoMirrored.Outlined.NavigateNext, stringResource(Res.string.sonraki_bolum), { model.komsuyaGec(1, sagPanel) }, etkin = model.komsuVarMi(1, sagPanel))
                        IpucluDugme(Icons.Outlined.TextDecrease, stringResource(Res.string.yazi_kucult), { k.ayarlariDegistir(ayarlar.olcekDegistir(-1)) })
                        IpucluDugme(Icons.Outlined.TextIncrease, stringResource(Res.string.yazi_buyut), { k.ayarlariDegistir(ayarlar.olcekDegistir(1)) })
                        val yokSayEtiketi = stringResource(if (yokSayildi) Res.string.yok_saymayi_geri_al else Res.string.yok_say)
                        val durum = if (yokSayildi) stringResource(Res.string.yok_sayildi) else ""
                        IpucluDugme(
                            if (yokSayildi) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                            yokSayEtiketi,
                            { kapsam.launch { model.yokSaymayiDegistir(s) } },
                            modifier = Modifier.semantics { if (durum.isNotEmpty()) stateDescription = durum },
                        )
                        IpucluDugme(Icons.Outlined.Search, stringResource(Res.string.metinde_ara_dugmesi), {
                            aramaAcik = !aramaAcik
                            if (aramaAcik) aramaIstegi++
                        }, etkin = icerik is IcerikDurumu.Metin)
                        IpucluDugme(Icons.Outlined.ContentCopy, stringResource(Res.string.tumunu_kopyala), { kopyaIstegi++ }, etkin = icerik is IcerikDurumu.Metin)
                    }
                }
            }
            if (aramaAcik && icerik is IcerikDurumu.Metin) {
                MetinAramaCubugu(
                    sorgu = sorgu,
                    onSorgu = { yeni -> if (yeni.text != sorgu.text) etkinEslesme = 0; sorgu = yeni },
                    etkin = etkinEslesme,
                    sayi = eslesmeSayisi,
                    istek = aramaIstegi,
                    onGit = { yon -> etkinEslesme = MetinArayici.komsu(etkinEslesme, eslesmeSayisi, yon) },
                    onKapat = { aramaAcik = false },
                )
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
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
                            eylemEtiketi = if (sirada) null else stringResource(Res.string.bolumu_indir),
                            eylem = if (sirada) null else { { kapsam.launch { model.bolumuIndir(s) } } },
                        )
                    }
                    IcerikDurumu.KaynaktaYok -> BosGorunum(Icons.AutoMirrored.Outlined.MenuBook, stringResource(Res.string.icerik_kaynakta_yok), "")
                    is IcerikDurumu.Hata -> HataGorunumu(i.mesaj, { kapsam.launch { model.yukle() } })
                    is IcerikDurumu.Metin -> OkumaMetni(
                        i, koyu, ayarlar.okumaOlcegi, ayarlar.okumaYaziTipi,
                        arama = if (aramaAcik) sorgu.text else "",
                        etkinEslesme = etkinEslesme,
                        onEslesmeSayisi = { n -> eslesmeSayisi = n; if (etkinEslesme >= n) etkinEslesme = 0 },
                        kopyaIstegi = kopyaIstegi,
                        konumAnahtari = com.vktx71.tefsirdefteri.okuma.KaydirmaHafizasi.anahtar(if (sagPanel) "sag" else "sol", s),
                        hafiza = model.kaydirmaHafizasi,
                    )
                }
            }
        }
    }
}

/** Okuma panelinin üst kontrollerine (başlık, araç düğmeleri) ayrılan en büyük yükseklik oranı. */
private const val UST_KONTROL_EN_COK_ORANI = 0.4f
/** Düğme satırı (48 dp) ve tek satırlık başlık her zaman sığsın. */
private val UST_KONTROL_EN_AZ = 96.dp
/** Bu yükseklikten kısa okuma panelinde (yatay telefon) başlıklar tek satıra iner. */
private val KISA_PANEL_YUKSEKLIGI = 360.dp

/**
 * Tefsir metni: yerli Compose metni; Arapça Amiri ile sağdan sola, diğerleri soldan sağa. Masaüstü panelleri de kullanır.
 * [arama] boş değilse eşleşmeler vurgulanır, [etkinEslesme] ayrıca belirginleşir ve görünür alana kaydırılır;
 * eşleşme sayısı [onEslesmeSayisi] ile bildirilir.
 */
@Composable
fun OkumaMetni(
    i: IcerikDurumu.Metin,
    koyu: Boolean,
    olcek: Float,
    tip: OkumaYaziTipi,
    arama: String = "",
    etkinEslesme: Int = 0,
    onEslesmeSayisi: (Int) -> Unit = {},
    konumAnahtari: String? = null,
    hafiza: com.vktx71.tefsirdefteri.okuma.KaydirmaHafizasi? = null,
    /** Tüm metin seçili gösterilir (Ctrl+A; tembel listede ekran dışı paragraflar da kopyalanır, Madde 35). */
    tumuSecili: Boolean = false,
    /** Her artışta bölümün tamamı panoya kopyalanır. */
    kopyaIstegi: Int = 0,
) {
    var bicim by remember(i, koyu) { mutableStateOf<BicimDurumu>(BicimDurumu.Hazirlaniyor) }
    var deneme by remember(i, koyu) { mutableStateOf(0) }
    LaunchedEffect(i, koyu, deneme) {
        bicim = BicimDurumu.Hazirlaniyor
        // Bozuk bir bölüm uygulamayı kapatmaz; hata yalnız bu bölümün yerinde gösterilir
        bicim = try {
            BicimDurumu.Hazir(withContext(Dispatchers.Default) { OkumaBicimleyici.donustur(i.html, i.dil, koyu) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            BicimDurumu.Hata(e.message ?: e::class.simpleName.orEmpty())
        }
    }
    val liste = when (val d = bicim) {
        BicimDurumu.Hazirlaniyor -> return YukleniyorGorunumu()
        is BicimDurumu.Hata -> {
            val baslik = stringResource(Res.string.bolum_bicimlenemedi)
            return HataGorunumu(listOf(baslik, d.ayrinti).filter { it.isNotBlank() }.joinToString(": "), { deneme++ })
        }
        is BicimDurumu.Hazir -> d.bloklar
    }
    val amiri = if (tip == OkumaYaziTipi.SISTEM) null else amiriAilesi()
    // Çeviriyazı parçaları aramaya katılmaz: çok kelimeli Arapça ibare bulunur (Madde 36)
    val eslesmeler = remember(liste, arama) { MetinArayici.bul(liste.map(::blokMetni), arama, liste.map(::ceviriAraliklari)) }
    val panoYoneticisi = androidx.compose.ui.platform.LocalClipboardManager.current
    LaunchedEffect(kopyaIstegi) {
        if (kopyaIstegi > 0) panoYoneticisi.setText(AnnotatedString(liste.joinToString("\n\n") { it.duzMetin }.trim()))
    }
    // Uzun paragrafta eşleşmenin satırına inmek için her bloğun metin yerleşimi
    val yerlesimler = remember(liste) { HashMap<Int, androidx.compose.ui.text.TextLayoutResult>() }
    val capaBloklari = remember(liste) { liste.withIndex().flatMap { (bi, b) -> b.capalar.map { it to bi } }.toMap() }
    val kaydirmaKapsami = rememberCoroutineScope()
    val guncelSayiBildirimi by rememberUpdatedState(onEslesmeSayisi)
    LaunchedEffect(eslesmeler) { guncelSayiBildirimi(eslesmeler.size) }
    // Sekmeye dönülünce kaldığı yerden sürer (Madde 34); konum sekme anahtarıyla saklanır
    val listeDurumu = remember(konumAnahtari, hafiza) {
        val k = if (konumAnahtari != null && hafiza != null) hafiza.oku(konumAnahtari) else null
        LazyListState(k?.oge ?: 0, k?.kayma ?: 0)
    }
    if (konumAnahtari != null && hafiza != null) {
        LaunchedEffect(listeDurumu, konumAnahtari) {
            snapshotFlow { listeDurumu.firstVisibleItemIndex to listeDurumu.firstVisibleItemScrollOffset }
                .collect { (oge, kayma) -> hafiza.yaz(konumAnahtari, com.vktx71.tefsirdefteri.okuma.KaydirmaHafizasi.Konum(oge, kayma)) }
        }
    }
    // Sayfa içi bağlantı (#dipnot) yalnız bu panelin listesini kaydırır; çoklu
    // panelde her panel kendi listesini yakalar (dosya düzeyinde ortak durum yok)
    val guncelListe by rememberUpdatedState(listeDurumu)
    val guncelCapalar by rememberUpdatedState(capaBloklari)
    val baglantiyaGit: (String) -> Unit = remember {
        { hedef -> guncelCapalar[hedef]?.let { bi -> kaydirmaKapsami.launch { guncelListe.animateScrollToItem(bi + 1) } } }
    }
    val etkin = eslesmeler.getOrNull(etkinEslesme)
    LaunchedEffect(etkin) {
        if (etkin == null) return@LaunchedEffect
        // İlk öğe üst boşluktur; blok sırası bir kayar
        listeDurumu.animateScrollToItem(etkin.blok + 1)
        // Uzun paragrafta eşleşme alt satırlardaysa paragrafın içine de kaydırılır
        var yerlesim = yerlesimler[etkin.blok]
        var bekleme = 0
        while (yerlesim == null && bekleme++ < 10) {
            androidx.compose.runtime.withFrameNanos { }
            yerlesim = yerlesimler[etkin.blok]
        }
        if (yerlesim != null) {
            val ust = yerlesim.getBoundingBox(etkin.bas.coerceIn(0, (yerlesim.layoutInput.text.length - 1).coerceAtLeast(0))).top
            val pay = MetinArayici.icKaydirma(ust, listeDurumu.layoutInfo.viewportSize.height)
            if (pay > 0) listeDurumu.animateScrollToItem(etkin.blok + 1, pay)
        }
    }
    val secimVurgusu = SpanStyle(background = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
    val vurgu = SpanStyle(background = MaterialTheme.colorScheme.tertiaryContainer, color = MaterialTheme.colorScheme.onTertiaryContainer)
    val etkinVurgu = SpanStyle(background = MaterialTheme.colorScheme.primary, color = MaterialTheme.colorScheme.onPrimary)
    val govde = okumaStili(olcek, tip)
    val baslik = okumaBaslikStili(olcek, tip)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        SelectionContainer {
            LazyColumn(
                state = listeDurumu,
                modifier = Modifier.fillMaxSize().padding(horizontal = MaterialTheme.bosluk.ekranKenari),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.m),
            ) {
                item { Spacer(Modifier.height(MaterialTheme.bosluk.s)) }
                itemsIndexed(liste) { bi, b ->
                    // h1-h6 ayrı boyda; <pre> eş aralıklı (Madde 33)
                    val tabanStil = when {
                        b.tur == BlokTuru.BASLIK -> baslik.copy(
                            fontSize = baslik.fontSize * baslikOlcegi(b.baslikDuzeyi),
                            lineHeight = baslik.lineHeight * baslikOlcegi(b.baslikDuzeyi),
                        )
                        b.onBicimli -> govde.copy(fontFamily = FontFamily.Monospace)
                        else -> govde
                    }
                    val stil = tabanStil.copy(
                        textDirection = if (b.sagdanSola) TextDirection.Rtl else TextDirection.Ltr,
                        textAlign = when (b.hizalama) {
                            com.vktx71.tefsirdefteri.okuma.Hizalama.ORTA -> TextAlign.Center
                            com.vktx71.tefsirdefteri.okuma.Hizalama.SON -> TextAlign.End
                            com.vktx71.tefsirdefteri.okuma.Hizalama.IKI_YANA -> TextAlign.Justify
                            else -> TextAlign.Start
                        },
                        fontFamily = if (b.sagdanSola && amiri != null) amiri else tabanStil.fontFamily,
                        // Sağdan sola blok Arapça dil bilgisiyle ve Python gibi geniş satır aralığıyla (line-height: 2)
                        localeList = if (b.sagdanSola) androidx.compose.ui.text.intl.LocaleList("ar") else tabanStil.localeList,
                        lineHeight = if (b.sagdanSola) 2.em else tabanStil.lineHeight,
                    )
                    val bloktakiler = eslesmeler.filter { it.blok == bi }
                    val girintiPayi = MaterialTheme.bosluk.l * b.girinti
                    val tablo = b.tablo
                    if (tablo != null) {
                        TabloGorunumu(tablo, stil, govde, amiri, bloktakiler, etkin, vurgu, etkinVurgu)
                        return@itemsIndexed
                    }
                    // <hr> ayırıcı çizgi ve gömülü görsel (Madde 32)
                    if (b.tur == BlokTuru.CIZGI) {
                        androidx.compose.material3.HorizontalDivider(Modifier.padding(start = girintiPayi, top = MaterialTheme.bosluk.s, bottom = MaterialTheme.bosluk.s))
                        return@itemsIndexed
                    }
                    if (b.tur == BlokTuru.GORSEL) {
                        SatirIciGorsel(b, Modifier.padding(start = girintiPayi))
                        return@itemsIndexed
                    }
                    val yalin = remember(b, amiri) { annotated(b, amiri, baglantiyaGit) }
                    val metin = if (bloktakiler.isEmpty() && !tumuSecili) yalin else remember(yalin, bloktakiler, etkin, vurgu, etkinVurgu, tumuSecili) {
                        AnnotatedString.Builder(yalin).apply {
                            if (tumuSecili) addStyle(secimVurgusu, 0, yalin.length)
                            for (e in bloktakiler) addStyle(if (e == etkin) etkinVurgu else vurgu, e.bas, e.son)
                        }.toAnnotatedString()
                    }
                    // Blok kendi yönünde dizilir: arayüz dili ne olursa olsun Arapça
                    // metin sağdan, Türkçe metin soldan başlar; girinti de ona uyar.
                    CompositionLocalProvider(LocalLayoutDirection provides if (b.sagdanSola) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                        val zemin = b.zemin?.let(::argbRengi)
                        Text(
                            metin,
                            style = stil,
                            color = if (b.tur == BlokTuru.ALINTI) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            onTextLayout = { yerlesimler[bi] = it },
                            modifier = Modifier.fillMaxWidth().then(
                                if (b.tur == BlokTuru.BASLIK) Modifier.semantics { heading() } else Modifier,
                            // İç içe liste ve alıntı her düzeyde bir girinti (Madde 31)
                            ).padding(start = girintiPayi)
                                .then(
                                    // Bilgi kutusu kendi zeminiyle çizilir; içindeki açık yazı okunur kalır
                                    if (zemin != null) Modifier.background(zemin, MaterialTheme.shapes.small).padding(MaterialTheme.bosluk.s) else Modifier,
                                ),
                        )
                    }
                }
                item { Spacer(Modifier.height(MaterialTheme.bosluk.xxl)) }
            }
        }
    }
}

/** Bölüm metninin yerli metne çevrilme durumu. */
private sealed interface BicimDurumu {
    data object Hazirlaniyor : BicimDurumu
    class Hazir(val bloklar: List<OkumaBlogu>) : BicimDurumu
    class Hata(val ayrinti: String) : BicimDurumu
}

/**
 * Bloğun düz metni; [annotated] ile birebir aynı karakter dizisidir (arama
 * konumları buna göre). Tabloda hücreler [tabloHucreKonumlari] sırasıyla
 * sekme ve satır sonuyla birleşir.
 */
private fun blokMetni(b: OkumaBlogu): String = b.duzMetin

/** Son çizilen okuma listesinin durumu; bağlantı tıklaması kaydırmak için kullanır. */

/** Bloğun düz metninde çeviriyazı parçalarının aralıkları (aramada atlanır). */
internal fun ceviriAraliklari(b: OkumaBlogu): List<IntRange> {
    if (b.tablo != null || b.parcalar.none { it.ceviriYazi }) return emptyList()
    val sonuc = mutableListOf<IntRange>()
    var konum = b.onEk.length
    for (p in b.parcalar) {
        if (p.ceviriYazi && p.metin.isNotEmpty()) sonuc += konum until konum + p.metin.length
        konum += p.metin.length
    }
    return sonuc
}

/** Gömülü görsel; `alt` metni ekran okuyucuya verilir. Çözülemezse alt metni yazılır. */
@Composable
private fun SatirIciGorsel(b: OkumaBlogu, modifier: Modifier) {
    val resim = remember(b) { runCatching { b.gorsel?.decodeToImageBitmap() }.getOrNull() }
    if (resim == null) {
        if (b.gorselAlt.isNotBlank()) Text("[${b.gorselAlt}]", modifier = modifier)
        return
    }
    androidx.compose.foundation.Image(
        resim,
        contentDescription = b.gorselAlt.ifBlank { null },
        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
        modifier = modifier.fillMaxWidth().heightIn(max = 480.dp),
    )
}

/** Tablo hücrelerinin blok düz metnindeki başlangıç konumları (yer tutucular hariç, satır sırasıyla). */
internal fun tabloHucreKonumlari(t: com.vktx71.tefsirdefteri.okuma.OkumaTablosu): List<List<Int>> {
    var konum = 0
    return t.satirlar.mapIndexed { si, satir ->
        if (si > 0) konum++ // satır sonu
        var ilk = true
        satir.map { h ->
            if (h.yerTutucu) -1 else {
                if (!ilk) konum++ // sekme
                ilk = false
                val bas = konum
                konum += h.duzMetin.length
                bas
            }
        }
    }
}

private fun argbRengi(argb: Int): Color = Color(
    red = (argb shr 16) and 0xFF, green = (argb shr 8) and 0xFF, blue = argb and 0xFF, alpha = (argb ushr 24) and 0xFF,
)

/**
 * Tablo ızgarası (Madde 28): hücreler kenarlıklı, başlık hücreleri kalın,
 * sütun birleştirmesi genişlikle, satır birleştirmesi alttaki boş yer
 * tutucuyla çizilir. Hücre zemini korunur. Arama vurgusu hücre içinde gösterilir.
 */
@Composable
private fun TabloGorunumu(
    t: com.vktx71.tefsirdefteri.okuma.OkumaTablosu,
    stil: androidx.compose.ui.text.TextStyle,
    govde: androidx.compose.ui.text.TextStyle,
    amiri: FontFamily?,
    eslesmeler: List<MetinEslesmesi>,
    etkin: MetinEslesmesi?,
    vurgu: SpanStyle,
    etkinVurgu: SpanStyle,
) {
    val kenar = MaterialTheme.colorScheme.outline
    val konumlar = remember(t) { tabloHucreKonumlari(t) }
    val sutun = t.sutunSayisi.coerceAtLeast(1)
    val enAzHucre = 72.dp
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Çok sütunlu tablo dar ekranda sıkışmaz; yatay kaydırılır
        val genislik = maxOf(maxWidth, enAzHucre * sutun)
        val kaydirma = rememberScrollState()
        CompositionLocalProvider(LocalLayoutDirection provides if (stil.textDirection == TextDirection.Rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            Column(
                Modifier.horizontalScroll(kaydirma).width(genislik).border(1.dp, kenar),
            ) {
                t.satirlar.forEachIndexed { si, satir ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        satir.forEachIndexed { hi, h ->
                            val zemin = h.zemin?.let(::argbRengi)
                            Box(
                                Modifier.weight(h.sutunAraligi.toFloat()).fillMaxHeight()
                                    .then(if (h.yerTutucu) Modifier else Modifier.border(0.5.dp, kenar))
                                    .then(if (zemin != null) Modifier.background(zemin) else Modifier)
                                    .padding(MaterialTheme.bosluk.s),
                            ) {
                                if (!h.yerTutucu && h.parcalar.isNotEmpty()) {
                                    val bas = konumlar[si][hi]
                                    val yalin = remember(h, amiri) { parcalarAnnotated(h.parcalar, amiri) }
                                    val son = bas + h.duzMetin.length
                                    val icindekiler = eslesmeler.filter { it.bas < son && it.son > bas }
                                    val metin = if (icindekiler.isEmpty()) yalin else AnnotatedString.Builder(yalin).apply {
                                        for (e in icindekiler) {
                                            addStyle(if (e == etkin) etkinVurgu else vurgu, (e.bas - bas).coerceAtLeast(0), (e.son - bas).coerceAtMost(h.duzMetin.length))
                                        }
                                    }.toAnnotatedString()
                                    CompositionLocalProvider(LocalLayoutDirection provides if (h.sagdanSola) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                                        Text(
                                            metin,
                                            style = govde.copy(
                                                textDirection = if (h.sagdanSola) TextDirection.Rtl else TextDirection.Ltr,
                                                fontFamily = if (h.sagdanSola && amiri != null) amiri else govde.fontFamily,
                                                fontWeight = if (h.baslik) FontWeight.Bold else govde.fontWeight,
                                                localeList = if (h.sagdanSola) androidx.compose.ui.text.intl.LocaleList("ar") else govde.localeList,
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun annotated(b: OkumaBlogu, amiri: FontFamily?, baglantiyaGit: ((String) -> Unit)? = null): AnnotatedString =
    parcalarAnnotated(b.parcalar, amiri, b.onEk, baglantiyaGit)

private fun parcalarAnnotated(
    parcalar: List<OkumaParcasi>,
    amiri: FontFamily?,
    onEk: String = "",
    baglantiyaGit: ((String) -> Unit)? = null,
): AnnotatedString = buildAnnotatedString {
    append(onEk)
    for (p in parcalar) {
        val stil = SpanStyle(
            fontWeight = if (p.kalin) FontWeight.Bold else null,
            fontStyle = if (p.egik) FontStyle.Italic else null,
            textDecoration = when {
                p.altiCizili && p.ustuCizili -> TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
                p.altiCizili -> TextDecoration.Underline
                p.ustuCizili -> TextDecoration.LineThrough
                else -> null
            },
            color = p.renk?.let { Color(red = (it shr 16) and 0xFF, green = (it shr 8) and 0xFF, blue = it and 0xFF) } ?: Color.Unspecified,
            fontFamily = if (p.arapca) amiri else if (p.esAralikli) FontFamily.Monospace else null,
            // Ekran okuyucu Arapça ibarede dil değiştirsin; Amiri gövdeye göre küçük kalmasın (Python 1.2em)
            localeList = if (p.arapca) androidx.compose.ui.text.intl.LocaleList("ar") else null,
            fontSize = if (p.arapca) 1.2.em else androidx.compose.ui.unit.TextUnit.Unspecified,
            // Satır içi zemin (vurgu kutusu) korunur (Madde 29)
            background = p.zemin?.let(::argbRengi) ?: Color.Unspecified,
            // Dipnot üst ve alt simgeleri küçülüp kayar, kelimeye yapışmaz (Madde 32)
            baselineShift = when {
                p.ust -> androidx.compose.ui.text.style.BaselineShift.Superscript
                p.alt -> androidx.compose.ui.text.style.BaselineShift.Subscript
                else -> null
            },
        ).let { if (p.ust || p.alt) it.copy(fontSize = 0.75.em) else it }
        val hedef = p.baglanti
        if (hedef != null && baglantiyaGit != null) {
            // Sayfa içi bağlantı (#dipnot): tıklanınca hedef bloğa kaydırılır
            withLink(androidx.compose.ui.text.LinkAnnotation.Clickable(hedef) { baglantiyaGit(hedef) }) {
                withStyle(stil) { append(p.metin) }
            }
        } else {
            withStyle(stil) { append(p.metin) }
        }
    }
}

/**
 * Başlık düzeyine göre boy çarpanı (titleLarge tabanına göre): h1 en
 * büyük, h6 gövdeye yakın; düzey bilinmiyorsa (0) h2 sayılır.
 */
internal fun baslikOlcegi(duzey: Int): Float = when (duzey) {
    1 -> 1.3f
    0, 2 -> 1.15f
    3 -> 1.0f
    4 -> 0.92f
    5 -> 0.85f
    else -> 0.8f
}
