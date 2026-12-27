package com.vktx71.tefsirdefteri.ui.defter

import com.vktx71.tefsirdefteri.kaynaklar.*
import com.vktx71.tefsirdefteri.yonlendirme.SupheSebebi
import com.vktx71.tefsirdefteri.cekirdek.listelenmeyenler
import com.vktx71.tefsirdefteri.ui.bilesen.IsaretSatiri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.ayet_yoneticisi
import com.vktx71.tefsirdefteri.kaynaklar.uygula
import com.vktx71.tefsirdefteri.kaynaklar.tefsir_yukari
import com.vktx71.tefsirdefteri.kaynaklar.tefsir_asagi
import com.vktx71.tefsirdefteri.kaynaklar.tefsir_sira_durumu
import com.vktx71.tefsirdefteri.kaynaklar.tam_yonlendirmeleri_yok_say
import com.vktx71.tefsirdefteri.kaynaklar.tam_yonlendirme_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.tam_yonlendirme_sonuc
import com.vktx71.tefsirdefteri.kaynaklar.tam_yonlendirme_isaret
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_kelimeleri_gizle
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_kelimeleri_goster
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_kelimesi_etiketi
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_kelimesi_varsayilan_yok
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_kelimesi_varsayilan
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_kelimesi_varsayilana_don
import com.vktx71.tefsirdefteri.kaynaklar.ayet_ekle
import com.vktx71.tefsirdefteri.kaynaklar.ayetleri_gizle
import com.vktx71.tefsirdefteri.kaynaklar.ayetleri_goster
import com.vktx71.tefsirdefteri.kaynaklar.ayetler_basligi
import com.vktx71.tefsirdefteri.kaynaklar.ayeti_cikar
import com.vktx71.tefsirdefteri.kaynaklar.defter_aciklama_etiketi
import com.vktx71.tefsirdefteri.kaynaklar.defter_ad_etiketi
import com.vktx71.tefsirdefteri.kaynaklar.defter_bilgisi_basligi
import com.vktx71.tefsirdefteri.kaynaklar.ekle
import com.vktx71.tefsirdefteri.kaynaklar.eksikleri_indir
import com.vktx71.tefsirdefteri.kaynaklar.indirme_durumu_basligi
import com.vktx71.tefsirdefteri.kaynaklar.indirme_sayisi
import com.vktx71.tefsirdefteri.kaynaklar.kaydet
import com.vktx71.tefsirdefteri.kaynaklar.kapat
import com.vktx71.tefsirdefteri.kaynaklar.supheli_atif
import com.vktx71.tefsirdefteri.kaynaklar.tefsir_ekle
import com.vktx71.tefsirdefteri.kaynaklar.tefsiri_cikar
import com.vktx71.tefsirdefteri.kaynaklar.tefsirler_basligi
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_atif
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_bulunamadi
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_bulunan_yok_sayilanli
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_indirme_bekleniyor
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_durum_var
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_durum_yok
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_durum_yok_sayildi
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_durum_supheli
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_ayeti_ekle
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirmeyi_yok_say
import com.vktx71.tefsirdefteri.kaynaklar.ayeti_tefsirde_gizle
import com.vktx71.tefsirdefteri.kaynaklar.ayet_gizlemeyi_geri_al
import com.vktx71.tefsirdefteri.kaynaklar.once_hedef_ayeti_ekle
import com.vktx71.tefsirdefteri.yonlendirme.kaynakAyetGizliMi
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_ayeti_kaldir
import com.vktx71.tefsirdefteri.kaynaklar.yok_saymayi_geri_al
import com.vktx71.tefsirdefteri.kaynaklar.yok_sayilanlari_goster
import com.vktx71.tefsirdefteri.kaynaklar.genis_tarama
import com.vktx71.tefsirdefteri.kaynaklar.genis_tarama_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_basligi
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_bulunan
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_tara
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_taranmadi
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_taraniyor_sayi
import com.vktx71.tefsirdefteri.okuma.AyetOzeti
import com.vktx71.tefsirdefteri.okuma.DefterAgaci
import com.vktx71.tefsirdefteri.ui.bilesen.BolumBasligi
import com.vktx71.tefsirdefteri.ui.bilesen.IcerikSutunu
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeDurumu
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeDurumuGorunumu
import com.vktx71.tefsirdefteri.ui.bilesen.IpucluDugme
import com.vktx71.tefsirdefteri.ui.bilesen.SatirIciHata
import com.vktx71.tefsirdefteri.ui.secim.AyetSecici
import com.vktx71.tefsirdefteri.ui.secim.TefsirSecici
import com.vktx71.tefsirdefteri.ui.secim.tefsirAciklamasi
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import com.vktx71.tefsirdefteri.yonlendirme.BulunanYonlendirme
import com.vktx71.tefsirdefteri.ui.bilesen.AnahtarSatiri
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Defter sekmesi: ad ve açıklama, ayet ve tefsir ekleme ve çıkarma,
 * indirme durumu ve yönlendirme taraması.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DefterBilgiSekmesiRotasi(k: UygulamaKapsayici, model: DefterModeli, ekranKapsami: kotlinx.coroutines.CoroutineScope) {
    val defter = model.defter ?: return
    val kapsam = rememberCoroutineScope()
    val katalog = k.kaynaklar.katalog
    // Taslak modelde durur: sekme ya da görünüm değişince ve Ctrl+S'e kadar kaybolmaz (Madde 13)
    val ad = model.taslakAd ?: defter.ad
    val aciklama = model.taslakAciklama ?: defter.aciklama
    var ayetlerAcik by rememberSaveable { mutableStateOf(false) }
    val indirmeBitti = model.indirme.durum is IndirmeDurumu.Bitti
    val sayilar by produceState<Pair<Int, Int>?>(null, defter.ayetler, defter.tefsirler, defter.yokSayilanlar, indirmeBitti) { value = model.indirmeSayilari() }

    IcerikSutunu {
        LazyColumn(Modifier.fillMaxSize()) {
            item(key = "bilgi") {
                BolumBasligi(stringResource(Res.string.defter_bilgisi_basligi))
                Column(Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari), verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
                    OutlinedTextField(
                        ad, { model.taslakAd = it }, label = { Text(stringResource(Res.string.defter_ad_etiketi)) }, singleLine = true,
                        isError = ad.isBlank(), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        aciklama, { model.taslakAciklama = it }, label = { Text(stringResource(Res.string.defter_aciklama_etiketi)) }, minLines = 2,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { kapsam.launch { model.bilgiTaslaginiKaydet() } },
                        enabled = ad.isNotBlank() && model.bilgiTaslagiVar,
                    ) { Text(stringResource(Res.string.kaydet)) }
                }
            }
            item(key = "ayetler-baslik") {
                HorizontalDivider(Modifier.padding(vertical = MaterialTheme.bosluk.m))
                BolumBasligi(stringResource(Res.string.ayetler_basligi, defter.ayetler.size))
                Text(
                    AyetOzeti.ozetle(defter.ayetler),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari),
                )
                FlowRow(Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari), horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
                    FilledTonalButton(onClick = { model.ayetEklemeAcik = true }) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Text(stringResource(Res.string.ayet_ekle), Modifier.padding(start = MaterialTheme.bosluk.s))
                    }
                    if (defter.ayetler.isNotEmpty()) {
                        TextButton(onClick = { ayetlerAcik = !ayetlerAcik }) {
                            Text(stringResource(if (ayetlerAcik) Res.string.ayetleri_gizle else Res.string.ayetleri_goster, defter.ayetler.size))
                        }
                    }
                }
            }
            if (ayetlerAcik) {
                items(defter.ayetler, key = { "a-${it.sure}-${it.ayet}" }) { a ->
                    val ad_ = "${DefterAgaci.sureAdi(a.sure)} ${a.ayet}"
                    val cikar = stringResource(Res.string.ayeti_cikar, ad_)
                    ListItem(
                        headlineContent = { Text(ad_) },
                        trailingContent = { IpucluDugme(Icons.Outlined.Delete, cikar, { kapsam.launch { model.ayetCikar(a) } }) },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.semantics(mergeDescendants = true) {
                            customActions = listOf(CustomAccessibilityAction(cikar) { kapsam.launch { model.ayetCikar(a) }; true })
                        },
                    )
                }
            }
            item(key = "tefsirler-baslik") {
                HorizontalDivider(Modifier.padding(vertical = MaterialTheme.bosluk.m))
                BolumBasligi(stringResource(Res.string.tefsirler_basligi, defter.tefsirler.size))
                FilledTonalButton(onClick = { model.tefsirEklemeAcik = true }, modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari)) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Text(stringResource(Res.string.tefsir_ekle), Modifier.padding(start = MaterialTheme.bosluk.s))
                }
            }
            val tefsirSirasi = defter.tefsirSirasi.ifEmpty { defter.tefsirler }
            itemsIndexed(tefsirSirasi, key = { _, t -> "t-$t" }) { i, t ->
                val tanim = katalog.tefsir(t)
                val ad_ = tanim?.ad ?: t
                val cikar = stringResource(Res.string.tefsiri_cikar, ad_)
                val yukari = stringResource(Res.string.tefsir_yukari, ad_)
                val asagi = stringResource(Res.string.tefsir_asagi, ad_)
                val sira = stringResource(Res.string.tefsir_sira_durumu, i + 1, tefsirSirasi.size)
                ListItem(
                    headlineContent = { Text(ad_) },
                    supportingContent = tanim?.let { { Text(tefsirAciklamasi(it, katalog)) } },
                    trailingContent = {
                        Row {
                            // Okuma ve çıktı sırası (Python tafsir_order); ekran okuyucuda özel eylem olarak da var
                            if (tefsirSirasi.size > 1) {
                                IpucluDugme(Icons.Outlined.ArrowUpward, yukari, { kapsam.launch { model.tefsirSirasiniTasi(t, -1) } }, etkin = i > 0)
                                IpucluDugme(Icons.Outlined.ArrowDownward, asagi, { kapsam.launch { model.tefsirSirasiniTasi(t, 1) } }, etkin = i < tefsirSirasi.lastIndex)
                            }
                            IpucluDugme(Icons.Outlined.Delete, cikar, { kapsam.launch { model.tefsirCikar(t) } })
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        stateDescription = sira
                        customActions = buildList {
                            if (i > 0) add(CustomAccessibilityAction(yukari) { kapsam.launch { model.tefsirSirasiniTasi(t, -1) }; true })
                            if (i < tefsirSirasi.lastIndex) add(CustomAccessibilityAction(asagi) { kapsam.launch { model.tefsirSirasiniTasi(t, 1) }; true })
                            add(CustomAccessibilityAction(cikar) { kapsam.launch { model.tefsirCikar(t) }; true })
                        }
                    },
                )
            }
            item(key = "listelenmeyenler") {
                ListelenmeyenlerBolumu(model, katalog, kapsam)
            }
            item(key = "indirme") {
                HorizontalDivider(Modifier.padding(vertical = MaterialTheme.bosluk.m))
                BolumBasligi(stringResource(Res.string.indirme_durumu_basligi))
                sayilar?.let { (h, n) ->
                    Text(
                        stringResource(Res.string.indirme_sayisi, h, n),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    if (h < n) {
                        FilledTonalButton(
                            onClick = { kapsam.launch { model.eksikleriIndir() } },
                            enabled = !model.indirme.suruyor,
                            modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.s),
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null)
                            Text(stringResource(Res.string.eksikleri_indir), Modifier.padding(start = MaterialTheme.bosluk.s))
                        }
                    }
                }
                if (model.indirme.durum != IndirmeDurumu.Bekliyor) {
                    IndirmeDurumuGorunumu(model.indirme.durum, { kapsam.launch { model.yenidenDene() } })
                }
                // Bütün defteri kaynaktan yeniden indir (Python Araçlar menüsü); önce onay sorulur
                if (defter.ayetler.isNotEmpty() && defter.tefsirler.isNotEmpty()) {
                    TextButton(
                        onClick = { model.tumunuYenidenIndirSorusu = true },
                        enabled = !model.indirme.suruyor,
                        modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari),
                    ) { Text(stringResource(Res.string.tumunu_yeniden_indir_menu)) }
                }
            }
            item(key = "yonlendirme-baslik") {
                HorizontalDivider(Modifier.padding(vertical = MaterialTheme.bosluk.m))
                BolumBasligi(stringResource(Res.string.yonlendirme_basligi))
                YonlendirmeUstu(model, onTara = { ekranKapsami.launch { model.yonlendirmeTara() } })
                TamYonlendirmeBolumu(model, ekranKapsami)
                YonlendirmeKelimeleri(model, kapsam)
            }
            items(model.gorunenYonlendirmeler(), key = { "y-${it.kimlik}" }) { r ->
                YonlendirmeSatiri(
                    r, katalog.tefsir(r.tefsir)?.ad ?: r.tefsirAdi,
                    defterde = r.hedef in defter.ayetler,
                    yokSayildi = defter.yonlendirmeYokSayildiMi(r.kimlik),
                    onAyetiDegistir = { kapsam.launch { model.yonlendirmeAyetiniDegistir(r) } },
                    onYokSay = { kapsam.launch { model.yonlendirmeyiYokSay(r) } },
                    ayetGizli = defter.kaynakAyetGizliMi(r),
                    onAyetiGizle = { kapsam.launch { model.kaynakAyetGizlemeyiDegistir(r) } },
                )
            }
            item(key = "son") { Box(Modifier.padding(bottom = MaterialTheme.bosluk.xxl)) }
        }
    }

}

/**
 * Defterin okuma ekranından da açılan ortak pencereleri: ayet ekle,
 * tefsir ekle (Düzenle menüsü ve ağaç çubuğu) ve büyük indirme onayı.
 * Eklenen ayet ve tefsirlerin eksikleri kendiliğinden iner (Madde 26).
 */
@Composable
fun DefterOrtakPencereleri(k: UygulamaKapsayici, model: DefterModeli, ekranKapsami: kotlinx.coroutines.CoroutineScope) {
    val defter = model.defter ?: return
    val katalog = k.kaynaklar.katalog
    if (model.tumunuYenidenIndirSorusu) {
        val baslik = stringResource(Res.string.tumunu_yeniden_indir_baslik)
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { model.tumunuYenidenIndirSorusu = false },
            title = { Text(baslik) },
            text = { Text(stringResource(Res.string.tumunu_yeniden_indir_sorusu, defter.ayetler.size, defter.tefsirler.size)) },
            confirmButton = {
                TextButton(onClick = {
                    model.tumunuYenidenIndirSorusu = false
                    ekranKapsami.launch { model.tumunuYenidenIndir() }
                }) { Text(stringResource(Res.string.tumunu_yeniden_indir_evet)) }
            },
            dismissButton = { TextButton(onClick = { model.tumunuYenidenIndirSorusu = false }) { Text(stringResource(Res.string.vazgec)) } },
            modifier = Modifier.semantics { paneTitle = baslik },
        )
    }
    if (model.ayetEklemeAcik) {
        // Ayet yöneticisi (Python ayah_manager_dialog): defterdeki ayetler seçili açılır;
        // işareti kaldırılanlar toplu çıkar, yeni seçilenler eklenir (Madde 23)
        val mevcut = model.defter?.ayetler.orEmpty()
        SecimDiyalogu(
            baslik = stringResource(Res.string.ayet_yoneticisi),
            onKapat = { model.ayetEklemeAcik = false },
            baslangic = mevcut,
            onayEtiketi = stringResource(Res.string.uygula),
            onOnayla = { secim ->
                val fark = AyetFarki.hesapla(mevcut, secim)
                ekranKapsami.launch {
                    if (fark.cikan.isNotEmpty()) model.ayetleriCikar(fark.cikan)
                    if (fark.eklenen.isNotEmpty()) {
                        model.ayetEkle(fark.eklenen)
                        launch { model.otomatikIndir(ayetler = fark.eklenen) }
                    }
                    if (!fark.bos) model.yonlendirmeTaramasiIste()
                }
            },
        ) { secim, degisti -> AyetSecici(secim, degisti, Modifier.fillMaxSize()) }
    }
    if (model.tefsirEklemeAcik) {
        SecimDiyalogu(
            baslik = stringResource(Res.string.tefsir_ekle),
            onKapat = { model.tefsirEklemeAcik = false },
            baslangic = emptyList<String>(),
            onOnayla = { yeni ->
                ekranKapsami.launch {
                    model.tefsirEkle(yeni)
                    launch { model.otomatikIndir(tefsirler = yeni) }
                    model.yonlendirmeTaramasiIste()
                }
            },
        ) { secim, degisti -> TefsirSecici(
                katalog, secim, degisti, Modifier.fillMaxSize(), haric = defter.tefsirler.toSet(),
                sabitler = k.ayarlar.sabitTefsirler, sabitlemeDegistir = k::tefsirSabitlemeDegistir,
            ) }
    }
    model.buyukIndirmeOnayi?.let { b ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = model::buyukIndirmedenVazgec,
            title = { Text(stringResource(Res.string.buyuk_indirme_baslik)) },
            text = { Text(stringResource(Res.string.buyuk_indirme_metni, b.ayetSayisi, b.tefsirSayisi, b.ogeler.size)) },
            confirmButton = { TextButton(onClick = { ekranKapsami.launch { model.buyukIndirmeyiOnayla() } }) { Text(stringResource(Res.string.buyuk_indirme_basla)) } },
            dismissButton = { TextButton(onClick = model::buyukIndirmedenVazgec) { Text(stringResource(Res.string.vazgec)) } },
        )
    }
}

@Composable
private fun YonlendirmeUstu(model: DefterModeli, onTara: () -> Unit) {
    val d = model.defter ?: return
    Column(Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari), verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
        when (val y = model.yonlendirme) {
            is YonlendirmeDurumu.Suruyor -> {
                val metin = stringResource(Res.string.yonlendirme_taraniyor_sayi, y.taranan, y.toplam)
                Text(metin, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                LinearProgressIndicator(
                    progress = { if (y.toplam == 0) 0f else y.taranan.toFloat() / y.toplam },
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = metin },
                )
            }
            YonlendirmeDurumu.IndirmeBekleniyor -> Text(
                stringResource(Res.string.yonlendirme_indirme_bekleniyor),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            is YonlendirmeDurumu.Hata -> SatirIciHata(y.mesaj, onTara, Modifier.padding(horizontal = MaterialTheme.bosluk.sifir))
            YonlendirmeDurumu.Bosta -> Unit
        }
        // Özet (masaüstü CROSSREF_FOUND / CROSSREF_FOUND_WITH_IGNORED / CROSSREF_NO_RESULT)
        if (model.yonlendirme !is YonlendirmeDurumu.Suruyor) {
            val hepsi = model.yonlendirmeSonuclari
            val ozet = when {
                hepsi == null -> if (model.yonlendirme == YonlendirmeDurumu.Bosta) stringResource(Res.string.yonlendirme_taranmadi) else null
                hepsi.isEmpty() -> stringResource(Res.string.yonlendirme_bulunamadi)
                else -> {
                    val yokSayilan = hepsi.count { d.yonlendirmeYokSayildiMi(it.kimlik) }
                    val cozulmemis = model.cozulmemisYonlendirme
                    if (yokSayilan > 0) stringResource(Res.string.yonlendirme_bulunan_yok_sayilanli, hepsi.size, hepsi.size - yokSayilan, yokSayilan, cozulmemis)
                    else stringResource(Res.string.yonlendirme_bulunan, hepsi.size, cozulmemis)
                }
            }
            ozet?.let { Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
        }
        AnahtarSatiri(
            stringResource(Res.string.genis_tarama),
            stringResource(Res.string.genis_tarama_aciklama),
            model.genisTarama,
            { model.genisTarama = it },
            Modifier.padding(horizontal = MaterialTheme.bosluk.sifir),
        )
        if (model.yonlendirme !is YonlendirmeDurumu.Suruyor) {
            OutlinedButton(onClick = onTara) {
                Icon(Icons.Outlined.TravelExplore, contentDescription = null)
                Text(stringResource(Res.string.yonlendirme_tara), Modifier.padding(start = MaterialTheme.bosluk.s))
            }
        }
        if (!model.yonlendirmeSonuclari.isNullOrEmpty()) {
            AnahtarSatiri(
                stringResource(Res.string.yok_sayilanlari_goster),
                null,
                model.yokSayilanlariGoster,
                { model.yokSayilanlariGoster = it },
                Modifier.padding(horizontal = MaterialTheme.bosluk.sifir),
            )
        }
    }
}

/**
 * Yalnız yönlendirmeden ibaret ayetleri toplu yok sayma: toplu tefsir
 * edilen ayetlerde ilk ayetlerin "6. ayete bakınız" gibi boş bölümleri
 * okumada ve çıktıda yer kaplamasın.
 */
@Composable
private fun TamYonlendirmeBolumu(model: DefterModeli, ekranKapsami: kotlinx.coroutines.CoroutineScope) {
    if (model.yonlendirme is YonlendirmeDurumu.Suruyor) return
    var sonuc by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val sayi = model.tamYonlendirmeSayisi
    Column(
        Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.s),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.xs),
    ) {
        FilledTonalButton(
            onClick = { ekranKapsami.launch { model.tamYonlendirmeleriYokSay()?.let { sonuc = it.yokSayilanlar.size to it.atlananlar.size } } },
            enabled = model.yonlendirmeSonuclari == null || sayi > 0,
        ) {
            Icon(Icons.Outlined.VisibilityOff, contentDescription = null)
            Text(stringResource(Res.string.tam_yonlendirmeleri_yok_say, sayi), Modifier.padding(start = MaterialTheme.bosluk.s))
        }
        Text(
            stringResource(Res.string.tam_yonlendirme_aciklama),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        sonuc?.let { (y, a) ->
            Text(
                stringResource(Res.string.tam_yonlendirme_sonuc, y, a),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

/**
 * Kaynak başına yönlendirme arama kelimeleri (Python crossref_keywords):
 * bu deftere özgüdür, virgülle ayrılır; boş bırakılan kaynak taranmaz.
 */
@Composable
private fun YonlendirmeKelimeleri(model: DefterModeli, kapsam: kotlinx.coroutines.CoroutineScope) {
    val d = model.defter ?: return
    var acik by rememberSaveable { mutableStateOf(false) }
    val kelimeler = remember(d.yonlendirmeKelimeleri, d.tefsirSirasi, d.tefsirler) { model.kaynakKelimeleri() }
    if (kelimeler.isEmpty()) return
    Column(Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari), verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
        TextButton(onClick = { acik = !acik }) {
            Text(stringResource(if (acik) Res.string.yonlendirme_kelimeleri_gizle else Res.string.yonlendirme_kelimeleri_goster))
        }
        if (!acik) return@Column
        for ((kaynak, kk) in kelimeler) {
            var metin by remember(kaynak, kk.kelime) { mutableStateOf(kk.kelime) }
            val ozel = kaynak in d.yonlendirmeKelimeleri
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.xs)) {
                OutlinedTextField(
                    metin, { metin = it },
                    label = { Text(stringResource(Res.string.yonlendirme_kelimesi_etiketi, kk.ad)) },
                    supportingText = {
                        Text(
                            if (kk.varsayilan.isBlank()) stringResource(Res.string.yonlendirme_kelimesi_varsayilan_yok)
                            else stringResource(Res.string.yonlendirme_kelimesi_varsayilan, kk.varsayilan),
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
                    OutlinedButton(
                        onClick = { kapsam.launch { model.yonlendirmeKelimesiAyarla(kaynak, metin) } },
                        enabled = metin.trim() != kk.kelime,
                    ) { Text(stringResource(Res.string.kaydet)) }
                    if (ozel) {
                        TextButton(onClick = { kapsam.launch { model.yonlendirmeKelimesiAyarla(kaynak, null) } }) {
                            Text(stringResource(Res.string.yonlendirme_kelimesi_varsayilana_don))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun YonlendirmeSatiri(
    r: BulunanYonlendirme,
    tefsirAdi: String,
    defterde: Boolean,
    yokSayildi: Boolean,
    onAyetiDegistir: () -> Unit,
    onYokSay: () -> Unit,
    ayetGizli: Boolean,
    onAyetiGizle: () -> Unit,
) {
    val sure = DefterAgaci.sureAdi(r.sure)
    val baslik = stringResource(Res.string.yonlendirme_atif, tefsirAdi, sure, r.ayet, r.hedefAyet)
    val ayetEtiketi = stringResource(if (defterde) Res.string.yonlendirme_ayeti_kaldir else Res.string.yonlendirme_ayeti_ekle)
    val yokSayEtiketi = stringResource(if (yokSayildi) Res.string.yok_saymayi_geri_al else Res.string.yonlendirmeyi_yok_say)
    val gizleEtiketi = stringResource(if (ayetGizli) Res.string.ayet_gizlemeyi_geri_al else Res.string.ayeti_tefsirde_gizle)
    // İçeriği yalnız bu yönlendirmeden ibaret ayette gizleme asıl iştir: öne çıkar
    val gizleOnde = r.tamYonlendirme && !r.supheli
    // Durum kolonu (masaüstü crossref_status_text): yok sayma önce gelir, şüphe işareti korunur
    val temel = stringResource(
        when {
            yokSayildi -> Res.string.yonlendirme_durum_yok_sayildi
            defterde -> Res.string.yonlendirme_durum_var
            else -> Res.string.yonlendirme_durum_yok
        },
    )
    val durum = if (r.supheli && !yokSayildi) stringResource(Res.string.yonlendirme_durum_supheli, temel) else temel
    // Özel şüphe sebebi (Python crossref_dialog): dipnot, kitap adı ya da cilt/sayfa
    val supheli = if (r.supheli) {
        r.supheSebebi?.let { sebep ->
            stringResource(
                Res.string.supheli_atif_sebepli,
                stringResource(
                    when (sebep) {
                        SupheSebebi.DIPNOT -> Res.string.suphe_dipnot
                        SupheSebebi.KITAP_ADI -> Res.string.suphe_kitap_adi
                        SupheSebebi.CILT_SAYFA -> Res.string.suphe_cilt_sayfa
                    },
                ),
            )
        } ?: stringResource(Res.string.supheli_atif)
    } else {
        null
    }
    var baglamAcik by rememberSaveable(r.kimlik) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.s)
            .semantics(mergeDescendants = true) {
                customActions = run {
                    val ayet = CustomAccessibilityAction(ayetEtiketi) { onAyetiDegistir(); true }
                    val gizle = CustomAccessibilityAction(gizleEtiketi) { onAyetiGizle(); true }
                    val yokSay = CustomAccessibilityAction(yokSayEtiketi) { onYokSay(); true }
                    if (gizleOnde) listOf(gizle, ayet, yokSay) else listOf(ayet, gizle, yokSay)
                }
            },
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.xs),
    ) {
        Text(baslik, style = MaterialTheme.typography.titleSmall)
        Text(durum, style = MaterialTheme.typography.bodyMedium, color = if (r.supheli && !yokSayildi) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant)
        supheli?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary) }
        if (r.tamYonlendirme && !r.supheli) {
            Text(stringResource(Res.string.tam_yonlendirme_isaret), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!defterde) {
            Text(stringResource(Res.string.once_hedef_ayeti_ekle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (r.parca.isNotBlank() && !baglamAcik) Text(r.parca, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Geniş bağlam (iki yandan 300 karakter): atfın künye mi gerçek yönlendirme mi olduğu buradan anlaşılır
        if (baglamAcik && r.baglam.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    r.baglam, style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(MaterialTheme.bosluk.s).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
            if (gizleOnde) {
                Button(onClick = onAyetiGizle) { Text(gizleEtiketi) }
                FilledTonalButton(onClick = onAyetiDegistir) { Text(ayetEtiketi) }
            } else {
                FilledTonalButton(onClick = onAyetiDegistir) { Text(ayetEtiketi) }
                OutlinedButton(onClick = onAyetiGizle) { Text(gizleEtiketi) }
            }
            TextButton(onClick = onYokSay) { Text(yokSayEtiketi) }
            if (r.baglam.isNotBlank()) {
                TextButton(onClick = { baglamAcik = !baglamAcik }) {
                    Text(stringResource(if (baglamAcik) Res.string.baglami_gizle else Res.string.baglami_goster))
                }
            }
        }
    }
}

/** Tam ekran seçim penceresi; seçim onaylanınca geri verilir. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> SecimDiyalogu(
    baslik: String,
    onKapat: () -> Unit,
    baslangic: List<T>,
    onOnayla: (List<T>) -> Unit,
    onayEtiketi: String? = null,
    secici: @Composable (List<T>, (List<T>) -> Unit) -> Unit,
) {
    var secim by remember { mutableStateOf(baslangic) }
    Dialog(onDismissRequest = onKapat, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().semantics { paneTitle = baslik }) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text(baslik, modifier = Modifier.semantics { heading() }) },
                        navigationIcon = { IpucluDugme(Icons.Outlined.Close, stringResource(Res.string.kapat), onKapat) },
                        actions = {
                            TextButton(onClick = { onOnayla(secim); onKapat() }, enabled = secim.isNotEmpty() && secim != baslangic) {
                                Text(onayEtiketi ?: stringResource(Res.string.ekle))
                            }
                        },
                    )
                },
            ) { ic -> Box(Modifier.padding(ic).fillMaxSize()) { secici(secim) { secim = it } } }
        }
    }
}

/**
 * Listelenmeyenler (Python ayah_manager_dialog): yok sayılmış bütün
 * ayetler ve tam sure yok saymaları tefsir adlarıyla tek listede;
 * Tümünü Seç, Tümünü Kaldır ve seçilenleri Geri Al.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ListelenmeyenlerBolumu(model: DefterModeli, katalog: com.vktx71.tefsirdefteri.kaynak.KaynakKatalogu, kapsam: kotlinx.coroutines.CoroutineScope) {
    val d = model.defter ?: return
    val liste = remember(d.yokSayilanlar, d.tefsirSirasi) { d.listelenmeyenler() }
    var acik by rememberSaveable { mutableStateOf(false) }
    var secili by remember(liste) { mutableStateOf(emptySet<String>()) }
    HorizontalDivider(Modifier.padding(vertical = MaterialTheme.bosluk.m))
    BolumBasligi(stringResource(Res.string.listelenmeyenler_basligi, liste.size))
    if (liste.isEmpty()) {
        Text(
            stringResource(Res.string.listelenmeyen_yok),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari),
        )
        return
    }
    TextButton(onClick = { acik = !acik }, modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari)) {
        Text(stringResource(if (acik) Res.string.listelenmeyenleri_gizle else Res.string.listelenmeyenleri_goster, liste.size))
    }
    if (!acik) return
    FlowRow(Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari), horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
        TextButton(onClick = { secili = liste.map { it.anahtar }.toSet() }, enabled = secili.size < liste.size) { Text(stringResource(Res.string.tumunu_sec)) }
        TextButton(onClick = { secili = emptySet() }, enabled = secili.isNotEmpty()) { Text(stringResource(Res.string.tumunu_kaldir)) }
        FilledTonalButton(
            onClick = {
                val secilenler = liste.filter { it.anahtar in secili }
                secili = emptySet()
                kapsam.launch { model.listelenmeyenleriGeriAl(secilenler) }
            },
            enabled = secili.isNotEmpty(),
        ) { Text(stringResource(Res.string.listelenmeyenleri_geri_al, secili.size)) }
    }
    val tumSure = stringResource(Res.string.listelenmeyen_tum_sure)
    for (o in liste) {
        val yer = if (o.ayet == null) "${DefterAgaci.sureAdi(o.sure)} ($tumSure)" else "${DefterAgaci.sureAdi(o.sure)} ${o.ayet}"
        IsaretSatiri(
            yer,
            o.anahtar in secili,
            { s -> secili = if (s) secili + o.anahtar else secili - o.anahtar },
            aciklama = o.tefsirler.joinToString(", ") { katalog.tefsir(it)?.ad ?: it },
        )
    }
}

/** Ayet yöneticisinde eski ve yeni seçimin farkı; saf işlevdir. */
internal data class AyetFarki(val eklenen: List<AyetRef>, val cikan: List<AyetRef>) {
    val bos: Boolean get() = eklenen.isEmpty() && cikan.isEmpty()

    companion object {
        fun hesapla(eski: List<AyetRef>, yeni: List<AyetRef>): AyetFarki {
            val e = eski.toSet()
            val y = yeni.toSet()
            return AyetFarki(yeni.filter { it !in e }.distinct().sorted(), eski.filter { it !in y }.distinct().sorted())
        }
    }
}
