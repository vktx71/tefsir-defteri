package com.vktx71.tefsirdefteri.ui.giris

import com.vktx71.tefsirdefteri.ui.bilesen.buyukYaziMi
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.TextDecrease
import androidx.compose.material.icons.outlined.TextIncrease
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.vktx71.tefsirdefteri.kaynak.KaynakTanimi
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.klasor_sec
import com.vktx71.tefsirdefteri.kaynaklar.klasor_defter
import com.vktx71.tefsirdefteri.kaynaklar.klasor_onbellek
import com.vktx71.tefsirdefteri.kaynaklar.klasor_degistir_baslik
import com.vktx71.tefsirdefteri.kaynaklar.klasor_degistir_metni
import com.vktx71.tefsirdefteri.kaynaklar.klasor_yalniz_degistir
import com.vktx71.tefsirdefteri.kaynaklar.klasor_degistir_etiketi
import com.vktx71.tefsirdefteri.kaynaklar.klasor_varsayilana_don
import com.vktx71.tefsirdefteri.kaynaklar.klasor_degistir
import com.vktx71.tefsirdefteri.kaynaklar.geri
import com.vktx71.tefsirdefteri.kaynaklar.*
import com.vktx71.tefsirdefteri.ui.bilesen.AnahtarSatiri
import com.vktx71.tefsirdefteri.kaynaklar.guncelleme_ayari
import com.vktx71.tefsirdefteri.kaynaklar.guncelleme_magaza
import com.vktx71.tefsirdefteri.kaynaklar.guncelleme_simdi_denetle
import com.vktx71.tefsirdefteri.ui.bilesen.BolumBasligi
import com.vktx71.tefsirdefteri.ui.bilesen.DisaAktarmaSecenekleri
import com.vktx71.tefsirdefteri.ui.bilesen.IcerikSutunu
import com.vktx71.tefsirdefteri.ui.bilesen.IpucluDugme
import com.vktx71.tefsirdefteri.ui.bilesen.SecimSatiri
import com.vktx71.tefsirdefteri.ui.hataMetni
import com.vktx71.tefsirdefteri.ui.secim.dilAdi
import com.vktx71.tefsirdefteri.ui.secim.mezhepEtiketi
import com.vktx71.tefsirdefteri.ui.tema.TemaSecimi
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import com.vktx71.tefsirdefteri.ui.tema.dinamikRenkDestekleniyor
import com.vktx71.tefsirdefteri.ui.tema.okumaStili
import com.vktx71.tefsirdefteri.uygulama.DepolamaYeri
import com.vktx71.tefsirdefteri.uygulama.KaynakSecimTuru
import com.vktx71.tefsirdefteri.uygulama.OkumaYaziTipi
import com.vktx71.tefsirdefteri.uygulama.TasimaDurumu
import com.vktx71.tefsirdefteri.uygulama.TasimaIlerlemesi
import com.vktx71.tefsirdefteri.uygulama.UygulamaDili
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import okio.Path.Companion.toPath
import kotlin.time.Clock

/** Bayt sayısının okunur biçimi (Türkçe ondalık virgülüyle). */
fun boyutMetni(bayt: Long): String {
    val birimler = listOf("B", "KB", "MB", "GB")
    var d = bayt.toDouble()
    var i = 0
    while (d >= 1024 && i < birimler.lastIndex) { d /= 1024; i++ }
    val yuvarli = (d * 10).roundToInt() / 10.0
    val metin = if (i == 0) bayt.toString() else yuvarli.toString().replace('.', ',')
    return "$metin ${birimler[i]}"
}

sealed interface KaynakEklemeDurumu {
    data object Suruyor : KaynakEklemeDurumu
    data object Bitti : KaynakEklemeDurumu
    data class Hata(val mesaj: String) : KaynakEklemeDurumu
}

/**
 * Ayarlar sekmesinin uzun işleri: önbellek ve yerel kaynaklar. Depolama
 * taşıması kapsayıcıda yürür (k.tasima); sekme yalnız gözler, sekmeden
 * çıkmak taşımayı kesmez.
 */
class AyarlarModeli(private val k: UygulamaKapsayici) {
    var kaynakEkleme by mutableStateOf<KaynakEklemeDurumu?>(null)
        private set
    /** Önbellek ya da kaynak değişince artar; boyut bilgisi yeniden okunur. */
    var yenileme by mutableIntStateOf(0)
        private set

    suspend fun onbellekBilgisi(): Pair<Long, Int> = withContext(Dispatchers.IO) {
        runCatching { k.kaynaklar.onbellek.boyut() to k.kaynaklar.onbellek.dosyaSayisi() }.getOrDefault(0L to 0)
    }

    /** Son önbellek temizliğinin sonucu; null iken temizlik yapılmadı ya da sürüyor. */
    var temizlemeSonucu by mutableStateOf<UygulamaKapsayici.OnbellekTemizlemeSonucu?>(null)
        private set
    var temizleniyor by mutableStateOf(false)
        private set

    /** Süren indirmeleri durdurup önbelleği temizler; hatalar [temizlemeSonucu] ile bildirilir. */
    suspend fun onbellegiTemizle() {
        temizleniyor = true
        temizlemeSonucu = null
        try {
            temizlemeSonucu = k.onbellegiTemizle()
        } finally {
            temizleniyor = false
            yenileme++
        }
    }

    suspend fun kaynakEkle(tur: KaynakSecimTuru) {
        val hedef = k.yerelKaynakKoku / "depo-${Clock.System.now().toEpochMilliseconds()}"
        kaynakEkleme = KaynakEklemeDurumu.Suruyor
        kaynakEkleme = try {
            val kok = k.platform.kaynakDeposuSec(tur, hedef)
            if (kok == null) {
                null
            } else {
                withContext(Dispatchers.IO) {
                    val oncekiler = k.kaynaklar.yerelKaynaklar.kayitlar().values.toSet()
                    try {
                        k.kaynaklar.yerelKaynakEkle(kok)
                    } catch (e: Throwable) {
                        // Katalog kaydı olmadıysa (hata ya da iptal) uygulamanın açtığı kopya geride kalmaz;
                        // yerinde bağlanan kullanıcı klasörüne (uygulama klasörü dışı) dokunulmaz
                        withContext(kotlinx.coroutines.NonCancellable) {
                            runCatching { k.fs.deleteRecursively(hedef) }
                            // Dizin sınırıyla denetlenir: "yerel-kaynaklar-arsivim" gibi aynı önekli kullanıcı klasörü silinmez
                            if (kok !in oncekiler && com.vktx71.tefsirdefteri.uygulama.PaylasimDenetimi.altindaMi(kok, k.yerelKaynakKoku)) {
                                runCatching { k.fs.deleteRecursively(kok) }
                            }
                        }
                        throw e
                    }
                }
                k.katalogDegisti()
                KaynakEklemeDurumu.Bitti
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            kaynakEkleme = null
            throw e
        } catch (e: Exception) {
            KaynakEklemeDurumu.Hata(hataMetni(e))
        }
        yenileme++
    }

    suspend fun kaynakSil(kimlik: String) {
        withContext(Dispatchers.IO) {
            val yol = k.kaynaklar.yerelKaynaklar.kayitlar()[kimlik]
            k.kaynaklar.yerelKaynakSil(kimlik)
            // Yalnız uygulamanın kendi kopyası silinir; kullanıcının başka yerdeki deposuna dokunulmaz
            if (yol != null && com.vktx71.tefsirdefteri.uygulama.PaylasimDenetimi.altindaMi(yol, k.yerelKaynakKoku)) {
                runCatching { k.fs.deleteRecursively(yol) }
            }
        }
        k.katalogDegisti()
        yenileme++
    }
}

/** Bu yazı ölçeğinden sonra yan yana seçenekler alt alta dizilir. */

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AyarlarSekmesi(
    k: UygulamaKapsayici,
    /** Verilirse üst çubukta geri düğmesi çıkar (masaüstünde defterden açılan ayarlar). */
    onGeri: (() -> Unit)? = null,
) {
    val model = remember(k) { AyarlarModeli(k) }
    val kapsam = rememberCoroutineScope()
    val a = k.ayarlar
    fun degistir(yeni: com.vktx71.tefsirdefteri.uygulama.UygulamaAyarlari) = k.ayarlariDegistir(yeni)
    // Dil diske yazılınca etkinleşir; yazılamazsa eski dil kalır ve uyarı görünür
    // null: "Sistem dili"
    fun diliDegistir(dil: UygulamaDili?) {
        kapsam.launch { k.diliSec(dil) }
    }
    var tasinacak by remember { mutableStateOf<DepolamaYeri?>(null) }
    var onbellekOnayi by remember { mutableStateOf(false) }
    var silinecekKaynak by remember { mutableStateOf<KaynakTanimi?>(null) }
    var kaynaklarAcik by rememberSaveable { mutableStateOf(false) }
    val onbellek by produceState<Pair<Long, Int>?>(null, model.yenileme, k.katalogSurumu) { value = model.onbellekBilgisi() }
    // Masaüstü klasör değişikliği onayı: tür ve seçilen yol (null: varsayılana dön)
    var klasorDegisimi by remember { mutableStateOf<Pair<UygulamaKapsayici.KlasorTuru, okio.Path?>?>(null) }
    val kokler = k.platform.depolamaKokleri()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.sekme_ayarlar), modifier = Modifier.semantics { heading() }) },
                navigationIcon = { if (onGeri != null) IpucluDugme(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(Res.string.geri), onGeri) },
            )
        },
    ) { ic ->
        IcerikSutunu(Modifier.padding(ic)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = MaterialTheme.bosluk.xxl)) {
                if (k.ayarKayitHatasi) {
                    // Disk kaydı başarısız: ayar bu oturumda geçerli ama yeniden açılışta kaybolabilir
                    Column(
                        Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.s)
                            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive },
                        verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s),
                    ) {
                        Text(stringResource(Res.string.ayar_kaydedilemedi), color = MaterialTheme.colorScheme.error)
                        OutlinedButton(onClick = k::ayarKaydiniYenidenDene) { Text(stringResource(Res.string.yeniden_dene)) }
                    }
                }
                // --- Uygulama dili --- (her platformda ekranın en üstünde; seçim anında uygulanır)
                BolumBasligi(stringResource(Res.string.uygulama_dili))
                Column(Modifier.selectableGroup()) {
                    SecimSatiri(stringResource(Res.string.dil_secenek_sistem), a.dilSistemden, { diliDegistir(null) })
                    SecimSatiri(stringResource(Res.string.dil_secenek_tr), !a.dilSistemden && a.dil == UygulamaDili.TURKCE, { diliDegistir(UygulamaDili.TURKCE) })
                    SecimSatiri(stringResource(Res.string.dil_secenek_en), !a.dilSistemden && a.dil == UygulamaDili.INGILIZCE, { diliDegistir(UygulamaDili.INGILIZCE) })
                    SecimSatiri(stringResource(Res.string.dil_secenek_ar), !a.dilSistemden && a.dil == UygulamaDili.ARAPCA, { diliDegistir(UygulamaDili.ARAPCA) })
                }
                Text(stringResource(Res.string.dil_notu), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari))
                HorizontalDivider(Modifier.padding(vertical = MaterialTheme.bosluk.m))
                // --- Görünüm ---
                BolumBasligi(stringResource(Res.string.gorunum_basligi))
                Text(stringResource(Res.string.tema_basligi), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari).semantics { heading() })
                val temalar: List<Pair<TemaSecimi, StringResource>> = listOf(
                    TemaSecimi.KOYU to Res.string.tema_koyu, TemaSecimi.ACIK to Res.string.tema_acik, TemaSecimi.SISTEM to Res.string.tema_sistem,
                )
                if (buyukYaziMi()) {
                    // Büyük yazıda üç parçalı düğme dar telefona sığmaz; seçenekler alt alta dizilir
                    Column(Modifier.selectableGroup()) {
                        for ((t, ad) in temalar) SecimSatiri(stringResource(ad), a.tema == t, { degistir(a.copy(tema = t)) })
                    }
                } else {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.s)) {
                        temalar.forEachIndexed { i, (t, ad) ->
                            SegmentedButton(
                                selected = a.tema == t, onClick = { degistir(a.copy(tema = t)) },
                                shape = SegmentedButtonDefaults.itemShape(i, temalar.size), label = { Text(stringResource(ad)) },
                            )
                        }
                    }
                }
                if (dinamikRenkDestekleniyor) {
                    AnahtarSatiri(
                        stringResource(Res.string.dinamik_renk), stringResource(Res.string.dinamik_renk_aciklama),
                        a.dinamikRenk && !a.yuksekKontrast, { degistir(a.copy(dinamikRenk = it)) }, etkin = !a.yuksekKontrast,
                    )
                }
                AnahtarSatiri(stringResource(Res.string.yuksek_kontrast), stringResource(Res.string.yuksek_kontrast_aciklama), a.yuksekKontrast, { degistir(a.copy(yuksekKontrast = it)) })
                val olcekMetni = stringResource(Res.string.okuma_olcek_degeri, (a.okumaOlcegi * 100).roundToInt())
                ListItem(
                    headlineContent = { Text(stringResource(Res.string.okuma_yazi_boyutu)) },
                    supportingContent = {
                        Column {
                            Text(olcekMetni)
                            Text(stringResource(Res.string.okuma_olcek_aciklama), style = MaterialTheme.typography.bodySmall)
                        }
                    },
                    trailingContent = {
                        FlowRow {
                            IpucluDugme(Icons.Outlined.TextDecrease, stringResource(Res.string.yazi_kucult), { degistir(a.olcekDegistir(-1)) }, etkin = a.okumaOlcegi > com.vktx71.tefsirdefteri.uygulama.UygulamaAyarlari.EN_KUCUK_OLCEK)
                            IpucluDugme(Icons.Outlined.TextIncrease, stringResource(Res.string.yazi_buyut), { degistir(a.olcekDegistir(1)) }, etkin = a.okumaOlcegi < com.vktx71.tefsirdefteri.uygulama.UygulamaAyarlari.EN_BUYUK_OLCEK)
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.semantics { stateDescription = olcekMetni },
                )
                Text(
                    com.vktx71.tefsirdefteri.ui.tema.okumaOnizlemesi(stringResource(Res.string.okuma_ornek), a.okumaYaziTipi),
                    style = okumaStili(a.okumaOlcegi, a.okumaYaziTipi),
                    modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari),
                )
                Text(stringResource(Res.string.okuma_yazi_tipi), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = MaterialTheme.bosluk.ekranKenari, top = MaterialTheme.bosluk.l).semantics { heading() })
                Column(Modifier.selectableGroup()) {
                    SecimSatiri(stringResource(Res.string.yazi_tipi_varsayilan), a.okumaYaziTipi == OkumaYaziTipi.VARSAYILAN, { degistir(a.copy(okumaYaziTipi = OkumaYaziTipi.VARSAYILAN)) })
                    SecimSatiri(stringResource(Res.string.yazi_tipi_tirnakli), a.okumaYaziTipi == OkumaYaziTipi.TIRNAKLI, { degistir(a.copy(okumaYaziTipi = OkumaYaziTipi.TIRNAKLI)) })
                    SecimSatiri(stringResource(Res.string.yazi_tipi_sistem), a.okumaYaziTipi == OkumaYaziTipi.SISTEM, { degistir(a.copy(okumaYaziTipi = OkumaYaziTipi.SISTEM)) })
                }

                // --- Depolama ---
                HorizontalDivider(Modifier.padding(vertical = MaterialTheme.bosluk.m))
                BolumBasligi(stringResource(Res.string.depolama_basligi))
                val etkin = k.etkinDepolama
                val tasimaSuruyor = k.tasima is TasimaDurumu.Suruyor
                // Hafıza kartı ve telefon hafızası seçimi yalnız Android'de vardır
                if (k.platform.depolamaYeriSecilebilir) Column(Modifier.selectableGroup()) {
                    SecimSatiri(
                        stringResource(Res.string.depolama_kart), etkin == DepolamaYeri.HAFIZA_KARTI,
                        { if (etkin != DepolamaYeri.HAFIZA_KARTI && DepolamaYeri.HAFIZA_KARTI in kokler && !tasimaSuruyor) tasinacak = DepolamaYeri.HAFIZA_KARTI },
                        aciklama = if (DepolamaYeri.HAFIZA_KARTI in kokler) null else stringResource(Res.string.depolama_kart_yok),
                    )
                    SecimSatiri(
                        stringResource(Res.string.depolama_telefon), etkin == DepolamaYeri.TELEFON,
                        { if (etkin != DepolamaYeri.TELEFON && !tasimaSuruyor) tasinacak = DepolamaYeri.TELEFON },
                    )
                }
                if (k.platform.depolamaYeriSecilebilir && k.secilenDepolamaYok) {
                    Text(stringResource(Res.string.depolama_secili_yok), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari))
                }
                // Masaüstünde sonuç, işlemi başlatan klasör satırının altında gösterilir
                // (Opus Ö3: ileti görünür alanın dışında kalmasın)
                val satirdaGosterilir = k.platform.klasorSecilebilir && k.tasimaKonusu != UygulamaKapsayici.TasimaKonusu.YEREL_KAYNAK
                if (!satirdaGosterilir) TasimaGorunumu(k.tasima, k.tasimaKonusu, onTemizligiYenidenDene = k::tasimaTemizliginiYenidenDene)
                if (k.platform.klasorSecilebilir) {
                    // Masaüstü: defter ve önbellek klasörü seçilir, içerik güvenle taşınır
                    val klasorSecBasligi = stringResource(Res.string.klasor_sec)
                    for (tur in UygulamaKapsayici.KlasorTuru.entries) {
                        KlasorSatiri(
                            k, tur, etkin = !tasimaSuruyor,
                            onSec = { kapsam.launch { k.platform.klasorSec(klasorSecBasligi)?.let { klasorDegisimi = tur to it } } },
                            onVarsayilan = { klasorDegisimi = tur to null },
                            onElleYol = { klasorDegisimi = tur to it },
                            sonuc = {
                                val konu = if (tur == UygulamaKapsayici.KlasorTuru.ONBELLEK) UygulamaKapsayici.TasimaKonusu.ONBELLEK else UygulamaKapsayici.TasimaKonusu.DEFTER
                                if (satirdaGosterilir && k.tasimaKonusu == konu) {
                                    TasimaGorunumu(k.tasima, k.tasimaKonusu, onTemizligiYenidenDene = k::tasimaTemizliginiYenidenDene, gorunureGetir = true)
                                }
                            },
                        )
                    }
                } else {
                    Text(
                        stringResource(Res.string.defter_klasoru, k.defterKoku().toString()),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.s),
                    )
                }
                onbellek?.let { (boyut, sayi) ->
                    Text(
                        stringResource(Res.string.onbellek_boyutu, boyutMetni(boyut), sayi),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                OutlinedButton(
                    onClick = { onbellekOnayi = true },
                    enabled = (onbellek?.second ?: 0) > 0 && !model.temizleniyor,
                    modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.s),
                ) { Text(stringResource(Res.string.onbellegi_temizle)) }
                OnbellekTemizlemeGorunumu(model.temizleniyor, model.temizlemeSonucu)
                // Güncelleyici (Madde 59): açılış denetimi ayarı ve elle denetim
                val gm = k.guncelleme
                if (gm.denetlenebilir) {
                    AnahtarSatiri(stringResource(Res.string.guncelleme_ayari), null, a.guncellemeleriDenetle, { degistir(a.copy(guncellemeleriDenetle = it)) })
                    OutlinedButton(
                        onClick = gm::elleDenetle,
                        modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.s),
                    ) { Text(stringResource(Res.string.guncelleme_simdi_denetle)) }
                } else {
                    Text(
                        stringResource(Res.string.guncelleme_magaza),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari),
                    )
                }
                // Projeden bağımsız toplu indirme (Madde 62)
                TopluIndirmeBolumu(k.topluIndirme, Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.s))

                // --- Kaynaklar ---
                HorizontalDivider(Modifier.padding(vertical = MaterialTheme.bosluk.m))
                BolumBasligi(stringResource(Res.string.kaynaklar_basligi))
                KaynaklarBolumu(k, model, kaynaklarAcik, { kaynaklarAcik = !kaynaklarAcik }, onSil = { silinecekKaynak = it })
                UygulamaYonlendirmeKelimeleri(k)

                // --- Dışa aktarma varsayılanları ---
                HorizontalDivider(Modifier.padding(vertical = MaterialTheme.bosluk.m))
                BolumBasligi(stringResource(Res.string.disa_aktarma_varsayilanlari))
                DisaAktarmaSecenekleri(
                    a.varsayilanBicimler, { degistir(a.copy(varsayilanBicimler = it)) },
                    a.varsayilanGruplama, { degistir(a.copy(varsayilanGruplama = it)) },
                    a.pdfTema, { degistir(a.copy(pdfTema = it)) },
                    pdfTemaHepGorunur = true,
                )

                // --- Hakkında ---
                HorizontalDivider(Modifier.padding(vertical = MaterialTheme.bosluk.m))
                BolumBasligi(stringResource(Res.string.hakkinda_basligi))
                Column(Modifier.padding(MaterialTheme.bosluk.ekranKenari).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.xs)) {
                    Text(stringResource(Res.string.uygulama_adi), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(Res.string.surum, k.platform.surum), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(Res.string.uygulama_aciklamasi), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    tasinacak?.let { yer ->
        val yerAdi = stringResource(if (yer == DepolamaYeri.HAFIZA_KARTI) Res.string.depolama_kart else Res.string.depolama_telefon)
        AlertDialog(
            onDismissRequest = { tasinacak = null },
            title = { Text(stringResource(Res.string.depolama_tasima_onay_baslik)) },
            text = { Text(stringResource(Res.string.depolama_tasima_onay, yerAdi), Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { tasinacak = null; k.depolamayiTasi(yer) }) { Text(stringResource(Res.string.tasi)) } },
            dismissButton = { TextButton(onClick = { tasinacak = null }) { Text(stringResource(Res.string.vazgec)) } },
        )
    }
    klasorDegisimi?.let { (tur, yol) ->
        val hedef = yol ?: k.varsayilanKlasor(tur)
        val turAdi = stringResource(if (tur == UygulamaKapsayici.KlasorTuru.DEFTER) Res.string.klasor_defter else Res.string.klasor_onbellek)
        AlertDialog(
            onDismissRequest = { klasorDegisimi = null },
            title = { Text(stringResource(Res.string.klasor_degistir_baslik, turAdi)) },
            text = {
                Text(
                    stringResource(
                        if (tur == UygulamaKapsayici.KlasorTuru.ONBELLEK) Res.string.onbellek_degistir_metni else Res.string.klasor_degistir_metni,
                        hedef.toString(),
                    ),
                    Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = { klasorDegisimi = null; k.klasoruDegistir(tur, yol, tasi = true) }) { Text(stringResource(Res.string.tasi)) }
            },
            dismissButton = {
                // Önbellekte üç seçenek (Python cache_move_dialog): taşı, taşıma ve eskiyi sil, taşıma ve eskisi kalsın
                FlowRow {
                    if (tur == UygulamaKapsayici.KlasorTuru.ONBELLEK) {
                        TextButton(onClick = { klasorDegisimi = null; k.klasoruDegistir(tur, yol, tasi = false, eskiyiSil = true) }) {
                            Text(stringResource(Res.string.onbellek_tasima_eskiyi_sil))
                        }
                    }
                    TextButton(onClick = { klasorDegisimi = null; k.klasoruDegistir(tur, yol, tasi = false) }) {
                        Text(stringResource(if (tur == UygulamaKapsayici.KlasorTuru.ONBELLEK) Res.string.onbellek_tasima_eski_kalsin else Res.string.klasor_yalniz_degistir))
                    }
                    TextButton(onClick = { klasorDegisimi = null }) { Text(stringResource(Res.string.vazgec)) }
                }
            },
        )
    }
    if (onbellekOnayi) {
        AlertDialog(
            onDismissRequest = { onbellekOnayi = false },
            title = { Text(stringResource(Res.string.onbellek_temizle_baslik)) },
            text = { Text(stringResource(Res.string.onbellek_temizle_onay), Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { onbellekOnayi = false; kapsam.launch { model.onbellegiTemizle() } }) { Text(stringResource(Res.string.temizle)) } },
            dismissButton = { TextButton(onClick = { onbellekOnayi = false }) { Text(stringResource(Res.string.vazgec)) } },
        )
    }
    silinecekKaynak?.let { kt ->
        AlertDialog(
            onDismissRequest = { silinecekKaynak = null },
            title = { Text(stringResource(Res.string.yerel_kaynak_sil_baslik)) },
            text = { Text(stringResource(Res.string.yerel_kaynak_sil_onay, kt.ad), Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { silinecekKaynak = null; kapsam.launch { model.kaynakSil(kt.kimlik) } }) { Text(stringResource(Res.string.sil)) } },
            dismissButton = { TextButton(onClick = { silinecekKaynak = null }) { Text(stringResource(Res.string.vazgec)) } },
        )
    }
}

/** Masaüstü klasör satırı: şu anki yol, "Değiştir" ve (seçilmişse) "Varsayılana dön". */
@Composable
private fun KlasorSatiri(
    k: UygulamaKapsayici,
    tur: UygulamaKapsayici.KlasorTuru,
    etkin: Boolean,
    onSec: () -> Unit,
    onVarsayilan: () -> Unit,
    /** Klavyeyle yazılan yol (Python yol alanına elle yazma). */
    onElleYol: (okio.Path) -> Unit,
    /** Bu klasörün taşıma sonucu; düğmelerin hemen altında çizilir. */
    sonuc: @Composable () -> Unit = {},
) {
    val ad = stringResource(if (tur == UygulamaKapsayici.KlasorTuru.DEFTER) Res.string.klasor_defter else Res.string.klasor_onbellek)
    val yol = k.klasorYolu(tur).toString()
    val degistir = stringResource(Res.string.klasor_degistir_etiketi, ad)
    val varsayilan = stringResource(Res.string.klasor_varsayilana_don)
    val secilmis = k.secilmisKlasor(tur) != null
    Column(
        Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.s),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.xs),
    ) {
        Text(ad, style = MaterialTheme.typography.labelLarge, modifier = Modifier.semantics { heading() })
        Text(yol, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
            OutlinedButton(onClick = onSec, enabled = etkin, modifier = Modifier.semantics { contentDescription = degistir }) {
                Text(stringResource(Res.string.klasor_degistir))
            }
            if (secilmis) TextButton(onClick = onVarsayilan, enabled = etkin) { Text(varsayilan) }
        }
        // Elle yol girişi: yazılan yol uygulanınca aynı onay penceresi açılır
        var elle by remember(yol) { mutableStateOf(yol) }
        var gecersiz by remember(yol) { mutableStateOf(false) }
        val uygula = {
            elle.trim().takeIf { it.isNotEmpty() && it != yol }?.let { m ->
                val p = com.vktx71.tefsirdefteri.uygulama.elleYazilanYol(m, k.platform.evKlasoru)
                gecersiz = p == null
                if (p != null && p.toString() != yol) onElleYol(p)
            }
            Unit
        }
        androidx.compose.material3.OutlinedTextField(
            elle, { elle = it; gecersiz = false },
            label = { Text(stringResource(Res.string.klasor_elle_yol, ad)) },
            singleLine = true,
            isError = gecersiz,
            supportingText = if (gecersiz) { { Text(stringResource(Res.string.klasor_elle_gecersiz)) } } else null,
            enabled = etkin,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { uygula() }),
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(onClick = uygula, enabled = etkin && elle.trim().let { it.isNotEmpty() && it != yol }) {
            Text(stringResource(Res.string.klasor_elle_uygula))
        }
        sonuc()
    }
}

@Composable
private fun OnbellekTemizlemeGorunumu(suruyor: Boolean, sonuc: UygulamaKapsayici.OnbellekTemizlemeSonucu?) {
    val (metin, hata) = when {
        suruyor -> stringResource(Res.string.onbellek_temizleniyor) to false
        sonuc == null -> return
        sonuc == UygulamaKapsayici.OnbellekTemizlemeSonucu.Tamam -> stringResource(Res.string.onbellek_temizlendi) to false
        sonuc == UygulamaKapsayici.OnbellekTemizlemeSonucu.Mesgul -> stringResource(Res.string.onbellek_mesgul) to true
        sonuc is UygulamaKapsayici.OnbellekTemizlemeSonucu.Hata && sonuc.mesaj != null ->
            stringResource(Res.string.onbellek_temizleme_hatasi, sonuc.mesaj) to true
        sonuc is UygulamaKapsayici.OnbellekTemizlemeSonucu.Hata -> stringResource(Res.string.onbellek_temizleme_eksik, sonuc.kalan) to true
        else -> return
    }
    Text(
        metin,
        style = MaterialTheme.typography.bodyMedium,
        color = if (hata) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari).semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun TasimaGorunumu(
    d: TasimaDurumu?,
    konu: UygulamaKapsayici.TasimaKonusu,
    onTemizligiYenidenDene: () -> Unit,
    /** Sonuç değişince kaydırma alanında görünür yere getirilsin mi. */
    gorunureGetir: Boolean = false,
) {
    if (d == null) return
    val defter = konu == UygulamaKapsayici.TasimaKonusu.DEFTER
    val getirici = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    if (gorunureGetir) {
        val sonucTuru = d !is TasimaDurumu.Suruyor
        androidx.compose.runtime.LaunchedEffect(d::class, sonucTuru) { runCatching { getirici.bringIntoView() } }
    }
    Column(
        Modifier.fillMaxWidth().then(if (gorunureGetir) Modifier.bringIntoViewRequester(getirici) else Modifier).padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.s).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s),
    ) {
        when (d) {
            is TasimaDurumu.Suruyor -> {
                val asama = stringResource(
                    when (d.ilerleme.asama) {
                        TasimaIlerlemesi.Asama.KOPYALANIYOR -> when (konu) {
                            UygulamaKapsayici.TasimaKonusu.DEFTER -> Res.string.tasima_kopyalaniyor
                            UygulamaKapsayici.TasimaKonusu.ONBELLEK -> Res.string.onbellek_kopyalaniyor
                            UygulamaKapsayici.TasimaKonusu.YEREL_KAYNAK -> Res.string.yerel_kaynak_kopyalaniyor
                        }
                        TasimaIlerlemesi.Asama.DOGRULANIYOR -> Res.string.tasima_dogrulaniyor
                        TasimaIlerlemesi.Asama.KAYDEDILIYOR -> Res.string.tasima_kaydediliyor
                        else -> Res.string.tasima_siliniyor
                    },
                )
                val yuzdeMetni = stringResource(Res.string.yuzde, (d.ilerleme.oran * 100).roundToInt())
                Text(asama, style = MaterialTheme.typography.titleSmall)
                LinearProgressIndicator(progress = { d.ilerleme.oran }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "$asama, $yuzdeMetni" })
                Text("$yuzdeMetni · ${boyutMetni(d.ilerleme.islenenBayt)} / ${boyutMetni(d.ilerleme.toplamBayt)}", style = MaterialTheme.typography.bodyMedium)
            }
            TasimaDurumu.Bitti -> Text(stringResource(if (defter) Res.string.tasima_tamam else Res.string.onbellek_tasima_tamam), color = MaterialTheme.colorScheme.primary)
            is TasimaDurumu.Hata -> Text(stringResource(if (defter) Res.string.tasima_hata else Res.string.onbellek_tasima_hata, com.vktx71.tefsirdefteri.ui.YerelMetinler.cevir(d.mesaj)), color = MaterialTheme.colorScheme.error)
            TasimaDurumu.OnbellekMesgul -> Text(stringResource(Res.string.onbellek_mesgul), color = MaterialTheme.colorScheme.error)
            is TasimaDurumu.TemizlikEksik -> {
                Text(stringResource(if (defter) Res.string.tasima_temizlik_eksik else Res.string.onbellek_temizlik_eksik, d.kalan), color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = onTemizligiYenidenDene) { Text(stringResource(Res.string.tasima_temizligi_yeniden_dene)) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KaynaklarBolumu(k: UygulamaKapsayici, model: AyarlarModeli, acik: Boolean, onAcKapa: () -> Unit, onSil: (KaynakTanimi) -> Unit) {
    val surum = k.katalogSurumu
    val katalog = remember(surum) { k.kaynaklar.katalog }
    val kapsam = rememberCoroutineScope()
    val tefsirSayisi = remember(katalog) { katalog.tefsirler.values.groupingBy { it.kaynak }.eachCount() }
    val yereller = remember(katalog) { katalog.kaynaklar.values.filter { it.yerelMi }.sortedBy { it.kimlik } }
    val uyarilar = remember(surum) { k.kaynaklar.uyarilar }

    Text(
        stringResource(Res.string.kaynak_sayisi, katalog.kaynaklar.size, katalog.tefsirler.size),
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari),
    )
    for (u in uyarilar) Text(stringResource(Res.string.kaynak_uyarisi, u), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari))

    Text(stringResource(Res.string.yerel_kaynaklar_basligi), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = MaterialTheme.bosluk.ekranKenari, top = MaterialTheme.bosluk.m).semantics { heading() })
    if (yereller.isEmpty()) {
        Text(stringResource(Res.string.yerel_kaynak_yok), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari))
    }
    for (y in yereller) {
        val silEtiketi = stringResource(Res.string.yerel_kaynak_sil, y.ad)
        ListItem(
            headlineContent = { Text(y.ad) },
            supportingContent = { Text(stringResource(Res.string.kaynak_tefsir_sayisi, tefsirSayisi[y.kimlik] ?: 0, dilAdi(y.dil))) },
            trailingContent = { IpucluDugme(Icons.Outlined.Delete, silEtiketi, { onSil(y) }) },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.semantics(mergeDescendants = true) { customActions = listOf(CustomAccessibilityAction(silEtiketi) { onSil(y); true }) },
        )
    }
    Text(stringResource(Res.string.yerel_kaynak_aciklama), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.s))
    val ekleniyor = model.kaynakEkleme == KaynakEklemeDurumu.Suruyor
    FlowRow(Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari), horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s), itemVerticalAlignment = Alignment.CenterVertically) {
        FilledTonalButton(onClick = { kapsam.launch { model.kaynakEkle(KaynakSecimTuru.KLASOR) } }, enabled = !ekleniyor) {
            Icon(Icons.Outlined.FolderOpen, contentDescription = null)
            Text(stringResource(Res.string.yerel_kaynak_ekle_klasor), Modifier.padding(start = MaterialTheme.bosluk.s))
        }
        FilledTonalButton(onClick = { kapsam.launch { model.kaynakEkle(KaynakSecimTuru.ZIP) } }, enabled = !ekleniyor) {
            Icon(Icons.Outlined.FolderZip, contentDescription = null)
            Text(stringResource(Res.string.yerel_kaynak_ekle_zip), Modifier.padding(start = MaterialTheme.bosluk.s))
        }
    }
    when (val d = model.kaynakEkleme) {
        KaynakEklemeDurumu.Suruyor -> Text(stringResource(Res.string.yerel_kaynak_ekleniyor), modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari).semantics { liveRegion = LiveRegionMode.Polite })
        KaynakEklemeDurumu.Bitti -> Text(stringResource(Res.string.yerel_kaynak_eklendi), color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari).semantics { liveRegion = LiveRegionMode.Polite })
        is KaynakEklemeDurumu.Hata -> Text(stringResource(Res.string.yerel_kaynak_eklenemedi, d.mesaj), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari).semantics { liveRegion = LiveRegionMode.Assertive })
        null -> Unit
    }

    TextButton(onClick = onAcKapa, modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.s)) {
        Text(stringResource(if (acik) Res.string.kaynaklari_gizle else Res.string.kaynaklari_goster))
    }
    if (acik) {
        Text(stringResource(Res.string.tum_kaynaklar_basligi), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari).semantics { heading() })
        for (kt in katalog.kaynaklar.values.sortedBy { it.ad }) {
            val eserler = katalog.tefsirler.values.filter { it.kaynak == kt.kimlik }.sortedBy { it.ad }
            ListItem(
                headlineContent = { Text(kt.ad) },
                supportingContent = {
                    Column {
                        Text(stringResource(Res.string.kaynak_tefsir_sayisi, tefsirSayisi[kt.kimlik] ?: 0, dilAdi(kt.dil)))
                        // Her eserin alt satırı: müellif · mezhep (mezhep yalnız biliniyorsa)
                        for (t in eserler) {
                            val m = mezhepEtiketi(t)
                            val ek = listOf(t.yazar, m).filter { it.isNotBlank() }.joinToString(" · ")
                            Text(if (ek.isEmpty()) t.ad else "${t.ad} — $ek", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.semantics(mergeDescendants = true) {},
            )
        }
    }
}

/**
 * Uygulama genelinde kaynak başına yönlendirme arama kelimeleri (Python
 * Ayarlar penceresi `crossref_keywords`). Defter ayarı yoksa bütün
 * defterlerde ve CLI taramasında geçerlidir; katalog varsayılanına eşit
 * kelime kaydedilmez.
 */
@Composable
private fun UygulamaYonlendirmeKelimeleri(k: UygulamaKapsayici) {
    var acik by rememberSaveable { mutableStateOf(false) }
    val katalog = remember(k.katalogSurumu) { k.kaynaklar.katalog }
    val kaynaklar = remember(katalog) { katalog.kaynaklar.values.sortedBy { it.ad } }
    val kayitli = k.ayarlar.yonlendirmeKelimeleri
    TextButton(onClick = { acik = !acik }, modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.s)) {
        Text(stringResource(if (acik) Res.string.uygulama_yonlendirme_gizle else Res.string.uygulama_yonlendirme_goster))
    }
    if (!acik) return
    Text(
        stringResource(Res.string.uygulama_yonlendirme_aciklama),
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari),
    )
    for (kt in kaynaklar) {
        val varsayilan = kt.yonlendirmeKelimesi
        val gecerli = kayitli[kt.kimlik] ?: varsayilan
        var metin by remember(kt.kimlik, gecerli) { mutableStateOf(gecerli) }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.xs),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.xs),
        ) {
            androidx.compose.material3.OutlinedTextField(
                metin, { metin = it },
                label = { Text(stringResource(Res.string.yonlendirme_kelimesi_etiketi, kt.ad)) },
                supportingText = {
                    Text(
                        if (varsayilan.isBlank()) stringResource(Res.string.yonlendirme_kelimesi_varsayilan_yok)
                        else stringResource(Res.string.yonlendirme_kelimesi_varsayilan, varsayilan),
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
                OutlinedButton(
                    onClick = { k.ayarlariDegistir(k.ayarlar.yonlendirmeKelimesiAyarla(kt.kimlik, metin, varsayilan)) },
                    enabled = metin.trim() != gecerli,
                ) { Text(stringResource(Res.string.kaydet)) }
                if (kt.kimlik in kayitli) {
                    TextButton(onClick = { k.ayarlariDegistir(k.ayarlar.yonlendirmeKelimesiAyarla(kt.kimlik, null, varsayilan)) }) {
                        Text(stringResource(Res.string.yonlendirme_kelimesi_varsayilana_don))
                    }
                }
            }
        }
    }
}
