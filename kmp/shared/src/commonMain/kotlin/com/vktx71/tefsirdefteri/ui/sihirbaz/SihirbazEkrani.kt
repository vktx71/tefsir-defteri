package com.vktx71.tefsirdefteri.ui.sihirbaz

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.kaynak.KaynakKatalogu
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.adim_ayetler
import com.vktx71.tefsirdefteri.kaynaklar.adim_bilgi
import com.vktx71.tefsirdefteri.kaynaklar.adim_durumu
import com.vktx71.tefsirdefteri.kaynaklar.adim_indirme
import com.vktx71.tefsirdefteri.kaynaklar.adim_tefsirler
import com.vktx71.tefsirdefteri.kaynaklar.defter_aciklama_etiketi
import com.vktx71.tefsirdefteri.kaynaklar.defter_ad_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.defter_ad_bos
import com.vktx71.tefsirdefteri.kaynaklar.defter_ad_etiketi
import com.vktx71.tefsirdefteri.kaynaklar.defter_olusturulamadi
import com.vktx71.tefsirdefteri.kaynaklar.defteri_ac
import com.vktx71.tefsirdefteri.kaynaklar.geri
import com.vktx71.tefsirdefteri.kaynaklar.ileri
import com.vktx71.tefsirdefteri.kaynaklar.istege_bagli
import com.vktx71.tefsirdefteri.kaynaklar.olustur_ve_indir
import com.vktx71.tefsirdefteri.kaynaklar.otomatik_yonlendirme
import com.vktx71.tefsirdefteri.kaynaklar.otomatik_yonlendirme_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.sihirbazi_kapat
import com.vktx71.tefsirdefteri.kaynaklar.yeni_defter
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_sonucu
import com.vktx71.tefsirdefteri.kaynaklar.yonlendirme_taraniyor
import com.vktx71.tefsirdefteri.ui.GeriTusu
import com.vktx71.tefsirdefteri.ui.bilesen.AnahtarSatiri
import com.vktx71.tefsirdefteri.ui.bilesen.IcerikSutunu
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeDurumu
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeDurumuGorunumu
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeIsi
import com.vktx71.tefsirdefteri.ui.bilesen.IpucluDugme
import com.vktx71.tefsirdefteri.ui.hataMetni
import com.vktx71.tefsirdefteri.ui.secim.AyetSecici
import com.vktx71.tefsirdefteri.ui.secim.TefsirSecici
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import com.vktx71.tefsirdefteri.yonlendirme.YonlendirmeTaramasi
import com.vktx71.tefsirdefteri.yonlendirme.cozulmemisYonlendirmeSayisi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.Path
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Yönlendirme taramasının sihirbazdaki sonucu. */
sealed interface TaramaDurumu {
    data object Yok : TaramaDurumu
    data object Suruyor : TaramaDurumu
    data class Bitti(val bulunan: Int, val cozulmemis: Int) : TaramaDurumu
}

/** Dört adımlı defter oluşturma sihirbazının durumu. */
class SihirbazModeli(private val k: UygulamaKapsayici) {
    companion object {
        const val ADIM_SAYISI = 4
    }

    var adim by mutableIntStateOf(0)
    var ad by mutableStateOf("")
    var aciklama by mutableStateOf("")
    var ayetler by mutableStateOf<List<AyetRef>>(emptyList())
    var tefsirler by mutableStateOf<List<String>>(emptyList())
    var otomatikYonlendirme by mutableStateOf(true)
    var olusturmaHatasi by mutableStateOf<String?>(null)
        private set
    var olusan by mutableStateOf<Path?>(null)
        private set
    var tarama by mutableStateOf<TaramaDurumu>(TaramaDurumu.Yok)
        private set
    val indirme = IndirmeIsi(k)

    fun ileriGecebilir(): Boolean = when (adim) {
        0 -> ad.isNotBlank()
        1 -> ayetler.isNotEmpty()
        2 -> tefsirler.isNotEmpty()
        else -> false
    }

    /** Defteri oluşturur, tefsirleri indirir, istenirse yönlendirme taraması yapar. */
    suspend fun olusturVeIndir() {
        olusturmaHatasi = null
        adim = 3
        val dosya = try {
            withContext(Dispatchers.IO) {
                k.depo.olustur(ad.trim(), aciklama.trim(), ayetler, tefsirler, k.ayarlar.varsayilanGruplama)
            }
        } catch (e: Exception) {
            olusturmaHatasi = hataMetni(e)
            adim = 2
            return
        }
        olusan = dosya.yol
        k.defterlerDegisti()
        indirme.indir(k.kaynaklar.indirmeListesi(dosya.defter.ayetler, dosya.defter.tefsirler))
        if (otomatikYonlendirme) tara()
    }

    suspend fun yenidenDene() {
        indirme.yenidenDene()
        if (otomatikYonlendirme) tara()
    }

    private suspend fun tara() {
        val yol = olusan ?: return
        tarama = TaramaDurumu.Suruyor
        tarama = withContext(Dispatchers.Default) {
            runCatching {
                val d = k.depo.ac(yol).defter
                val bulunan = YonlendirmeTaramasi(k.kaynaklar.icerikOkuyucu(), k.kaynaklar.katalog).tara(d)
                TaramaDurumu.Bitti(bulunan.size, d.cozulmemisYonlendirmeSayisi(bulunan))
            }.getOrDefault(TaramaDurumu.Yok)
        }
    }
}

@Composable
fun SihirbazRotasi(k: UygulamaKapsayici, onKapat: () -> Unit, onDefterAc: (Path) -> Unit) {
    val model = remember(k) { SihirbazModeli(k) }
    val kapsam = rememberCoroutineScope()
    GeriTusu {
        if (model.adim in 1..2) model.adim-- else onKapat()
    }
    SihirbazEkrani(
        model = model,
        katalog = k.kaynaklar.katalog,
        onKapat = onKapat,
        onOlustur = { kapsam.launch { model.olusturVeIndir() } },
        onYenidenDene = { kapsam.launch { model.yenidenDene() } },
        onDefterAc = { model.olusan?.let(onDefterAc) },
    )
}

private val ADIM_ADLARI: List<StringResource> = listOf(Res.string.adim_bilgi, Res.string.adim_ayetler, Res.string.adim_tefsirler, Res.string.adim_indirme)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SihirbazEkrani(
    model: SihirbazModeli,
    katalog: KaynakKatalogu,
    onKapat: () -> Unit,
    onOlustur: () -> Unit,
    onYenidenDene: () -> Unit,
    onDefterAc: () -> Unit,
) {
    val adimAdi = stringResource(ADIM_ADLARI[model.adim])
    val adimDurumu = stringResource(Res.string.adim_durumu, model.adim + 1, SihirbazModeli.ADIM_SAYISI, adimAdi)
    Scaffold(
        modifier = Modifier.semantics { paneTitle = adimDurumu },
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(stringResource(Res.string.yeni_defter), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) },
                    navigationIcon = { IpucluDugme(Icons.Outlined.Close, stringResource(Res.string.sihirbazi_kapat), onKapat) },
                )
                // Adım metni çubuğun altında: büyük yazıda sabit yükseklikli başlıkta kesilmez
                Text(
                    adimDurumu,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.xs),
                )
                LinearProgressIndicator(
                    progress = { (model.adim + 1f) / SihirbazModeli.ADIM_SAYISI },
                    modifier = Modifier.fillMaxWidth().semantics { stateDescription = adimDurumu },
                )
            }
        },
        bottomBar = { AltDugmeler(model, onOlustur, onDefterAc) },
    ) { ic ->
        Box(Modifier.padding(ic).fillMaxSize().imePadding()) {
            when (model.adim) {
                0 -> BilgiAdimi(model)
                1 -> IcerikSutunu { AyetSecici(model.ayetler, { model.ayetler = it }) }
                2 -> IcerikSutunu {
                    // Hata, süzgeçler, yönlendirme anahtarı ve liste tek kaydırılabilir listede:
                    // büyük yazıda sabit bir alan listeyi ezemez
                    TefsirSecici(
                        katalog, model.tefsirler, { model.tefsirler = it }, Modifier.fillMaxSize(),
                        ekIcerik = {
                            Column {
                                model.olusturmaHatasi?.let {
                                    Text(
                                        stringResource(Res.string.defter_olusturulamadi, it),
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(MaterialTheme.bosluk.ekranKenari).semantics { liveRegion = LiveRegionMode.Assertive },
                                    )
                                }
                                AnahtarSatiri(
                                    stringResource(Res.string.otomatik_yonlendirme),
                                    stringResource(Res.string.otomatik_yonlendirme_aciklama),
                                    model.otomatikYonlendirme,
                                    { model.otomatikYonlendirme = it },
                                )
                                HorizontalDivider()
                            }
                        },
                    )
                }
                else -> IcerikSutunu {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()).padding(vertical = MaterialTheme.bosluk.l),
                        verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.m),
                    ) {
                        IndirmeDurumuGorunumu(model.indirme.durum, onYenidenDene)
                        when (val t = model.tarama) {
                            TaramaDurumu.Yok -> Unit
                            TaramaDurumu.Suruyor -> Text(
                                stringResource(Res.string.yonlendirme_taraniyor),
                                modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari).semantics { liveRegion = LiveRegionMode.Polite },
                            )
                            is TaramaDurumu.Bitti -> Text(
                                stringResource(Res.string.yonlendirme_sonucu, t.bulunan, t.cozulmemis),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari).semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BilgiAdimi(model: SihirbazModeli) {
    IcerikSutunu {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(MaterialTheme.bosluk.ekranKenari),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.l),
        ) {
            var dokunuldu by remember { mutableStateOf(false) }
            val bosHata = dokunuldu && model.ad.isBlank()
            OutlinedTextField(
                value = model.ad,
                onValueChange = { model.ad = it; dokunuldu = true },
                label = { Text(stringResource(Res.string.defter_ad_etiketi)) },
                supportingText = { Text(stringResource(if (bosHata) Res.string.defter_ad_bos else Res.string.defter_ad_aciklama)) },
                isError = bosHata,
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = model.aciklama,
                onValueChange = { model.aciklama = it },
                label = { Text(stringResource(Res.string.defter_aciklama_etiketi)) },
                supportingText = { Text(stringResource(Res.string.istege_bagli)) },
                minLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AltDugmeler(model: SihirbazModeli, onOlustur: () -> Unit, onDefterAc: () -> Unit) {
    Surface(tonalElevation = MaterialTheme.bosluk.xs) {
        // Tek satır, kompakt: düğmeler alanı paylaşır, uzun etiket kendi düğmesinde ortalı sarar
        val dar = androidx.compose.foundation.layout.PaddingValues(horizontal = MaterialTheme.bosluk.m, vertical = MaterialTheme.bosluk.s)
        val etiket: @Composable (String) -> Unit = { Text(it, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
        androidx.compose.foundation.layout.Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.s),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.m, androidx.compose.ui.Alignment.End),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            val m = Modifier.weight(1f, fill = false)
            if (model.adim in 1..2) {
                OutlinedButton(onClick = { model.adim-- }, modifier = m, contentPadding = dar) { etiket(stringResource(Res.string.geri)) }
            }
            when (model.adim) {
                0, 1 -> Button(onClick = { model.adim++ }, enabled = model.ileriGecebilir(), modifier = m, contentPadding = dar) { etiket(stringResource(Res.string.ileri)) }
                2 -> Button(onClick = onOlustur, enabled = model.ileriGecebilir(), modifier = m, contentPadding = dar) { etiket(stringResource(Res.string.olustur_ve_indir)) }
                else -> Button(
                    onClick = onDefterAc,
                    enabled = model.olusan != null && !model.indirme.suruyor && model.tarama != TaramaDurumu.Suruyor,
                    modifier = m, contentPadding = dar,
                ) { etiket(stringResource(Res.string.defteri_ac)) }
            }
        }
    }
}
