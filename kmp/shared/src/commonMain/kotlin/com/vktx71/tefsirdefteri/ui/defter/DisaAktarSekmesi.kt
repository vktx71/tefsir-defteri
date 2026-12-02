package com.vktx71.tefsirdefteri.ui.defter

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vktx71.tefsirdefteri.cekirdek.KapakAyari
import com.vktx71.tefsirdefteri.cekirdek.KapakTuru
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.disa_aktar_indirmeden_sonra
import com.vktx71.tefsirdefteri.kaynaklar.disa_aktar
import com.vktx71.tefsirdefteri.kaynaklar.eksikleri_indir
import com.vktx71.tefsirdefteri.kaynaklar.eksik_bolum_uyarisi
import com.vktx71.tefsirdefteri.kaynaklar.galeriden_sec
import com.vktx71.tefsirdefteri.kaynaklar.gorsel_kaydedilemedi
import com.vktx71.tefsirdefteri.kaynaklar.kapak_basligi
import com.vktx71.tefsirdefteri.kaynaklar.kapak_galeri
import com.vktx71.tefsirdefteri.kaynaklar.kapak_onizleme
import com.vktx71.tefsirdefteri.kaynaklar.kapak_otomatik
import com.vktx71.tefsirdefteri.kaynaklar.kapak_otomatik_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.kapak_yok
import com.vktx71.tefsirdefteri.kaynaklar.cikti_klasoru
import com.vktx71.tefsirdefteri.kaynaklar.uretilen_belgeler
import com.vktx71.tefsirdefteri.ui.bilesen.UretilenBelgelerBolumu
import com.vktx71.tefsirdefteri.ui.bilesen.BolumBasligi
import com.vktx71.tefsirdefteri.ui.bilesen.DisaAktarmaSecenekleri
import com.vktx71.tefsirdefteri.ui.bilesen.IcerikSutunu
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeDurumu
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeDurumuGorunumu
import com.vktx71.tefsirdefteri.ui.bilesen.SecimSatiri
import com.vktx71.tefsirdefteri.ui.bilesen.UretimDurumKarti
import com.vktx71.tefsirdefteri.ui.defterUretimAnahtari
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import com.vktx71.tefsirdefteri.uygulama.DisaAktarmaIstegi
import com.vktx71.tefsirdefteri.uygulama.UretimDurumu
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import com.vktx71.tefsirdefteri.cekirdek.DefterDeposu
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.stringResource

/** Kapak görselini defter klasörüne yazar; dosya adı döner. */
private fun kapakAdi(bayt: ByteArray): String {
    val png = bayt.size > 4 && bayt[0] == 0x89.toByte() && bayt[1] == 'P'.code.toByte() && bayt[2] == 'N'.code.toByte()
    return if (png) "kapak-ozel.png" else "kapak-ozel.jpg"
}

@OptIn(ExperimentalResourceApi::class)
@Composable
fun DisaAktarSekmesiRotasi(k: UygulamaKapsayici, model: DefterModeli, ekranKapsami: CoroutineScope) {
    val defter = model.defter ?: return
    val klasor = model.klasor ?: return
    val kapsam = rememberCoroutineScope()
    var bicimler by remember { mutableStateOf(k.ayarlar.varsayilanBicimler) }
    var pdfTema by remember { mutableStateOf(k.ayarlar.pdfTema) }
    var gorselHatasi by remember { mutableStateOf(false) }
    val anahtar = defterUretimAnahtari(model.yol)
    val uretim = k.uretimler[anahtar]
    val sayilar = model.eksikSayilari
    var eksikOnayi by remember { mutableStateOf<DisaAktarmaIstegi?>(null) }
    val kapakResmi by produceState<ImageBitmap?>(null, defter.kapak, defter.guncellenme) {
        value = withContext(Dispatchers.IO) {
            defter.kapak.ozelDosya?.takeIf { defter.kapak.tur == KapakTuru.OZEL }?.let { ad ->
                runCatching { k.fs.read(klasor / ad) { readByteArray() }.decodeToImageBitmap() }.getOrNull()
            }
        }
    }

    IcerikSutunu {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(vertical = MaterialTheme.bosluk.s),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s),
        ) {
            // Kalan sayı canlıdır; indirme sürerken kart yerine aşağıdaki canlı ilerleme görünür
            val toplam = sayilar?.second ?: 0
            val eksik = model.eksikBolumSayisi
            if (sayilar != null && eksik > 0 && !model.indirme.suruyor) {
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.bosluk.ekranKenari),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                ) {
                    Column(Modifier.padding(MaterialTheme.bosluk.l), verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
                        Text(stringResource(Res.string.eksik_bolum_uyarisi, eksik, toplam), style = MaterialTheme.typography.bodyLarge)
                        FilledTonalButton(onClick = { ekranKapsami.launch { model.eksikleriIndir() } }, enabled = !model.indirme.suruyor) {
                            Text(stringResource(Res.string.eksikleri_indir))
                        }
                    }
                }
            }
            if (model.indirme.durum is IndirmeDurumu.Suruyor) {
                if (model.disaAktarmaBekliyor) {
                    Text(
                        stringResource(Res.string.disa_aktar_indirmeden_sonra),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                IndirmeDurumuGorunumu(model.indirme.durum, { kapsam.launch { model.yenidenDene() } })
            }
            DisaAktarmaSecenekleri(
                bicimler, { bicimler = it },
                defter.gruplama, { g -> kapsam.launch { model.gruplamaDegistir(g) } },
                pdfTema, { pdfTema = it },
            )
            BolumBasligi(stringResource(Res.string.kapak_basligi))
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
                SecimSatiri(
                    stringResource(Res.string.kapak_otomatik), defter.kapak.tur == KapakTuru.OTOMATIK,
                    { kapsam.launch { model.degistir { it.copy(kapak = KapakAyari(KapakTuru.OTOMATIK, it.kapak.ozelDosya)) } } },
                    aciklama = stringResource(Res.string.kapak_otomatik_aciklama),
                )
                SecimSatiri(
                    stringResource(Res.string.kapak_galeri), defter.kapak.tur == KapakTuru.OZEL && defter.kapak.ozelDosya != null,
                    {
                        if (defter.kapak.ozelDosya != null) kapsam.launch { model.degistir { it.copy(kapak = KapakAyari(KapakTuru.OZEL, it.kapak.ozelDosya)) } }
                        else kapsam.launch { gorselSecVeKaydet(k, model, klasor) { gorselHatasi = !it } }
                    },
                )
                SecimSatiri(
                    stringResource(Res.string.kapak_yok), defter.kapak.tur == KapakTuru.YOK,
                    { kapsam.launch { model.degistir { it.copy(kapak = KapakAyari(KapakTuru.YOK, it.kapak.ozelDosya)) } } },
                )
            }
            FilledTonalButton(
                onClick = { kapsam.launch { gorselSecVeKaydet(k, model, klasor) { gorselHatasi = !it } } },
                modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari),
            ) {
                Icon(Icons.Outlined.Image, contentDescription = null)
                Text(stringResource(Res.string.galeriden_sec), Modifier.padding(start = MaterialTheme.bosluk.s))
            }
            if (gorselHatasi) {
                Text(
                    stringResource(Res.string.gorsel_kaydedilemedi), color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari).semantics { liveRegion = LiveRegionMode.Assertive },
                )
            }
            kapakResmi?.let {
                Image(
                    it,
                    contentDescription = stringResource(Res.string.kapak_onizleme),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(MaterialTheme.bosluk.kapakOnizleme).padding(horizontal = MaterialTheme.bosluk.ekranKenari),
                )
            }
            Text(
                stringResource(Res.string.cikti_klasoru, (klasor / DefterDeposu.DISA_AKTARMA_KLASORU).toString()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari),
            )
            Button(
                onClick = {
                    val istek = DisaAktarmaIstegi(bicimler, defter.gruplama, pdfTema, defter.kapak)
                    if (model.eksikBolumSayisi > 0) eksikOnayi = istek
                    else ekranKapsami.launch { model.disaAktar(istek, onceIndir = false) }
                },
                enabled = uretim !is UretimDurumu.Suruyor && !model.indirme.suruyor,
                modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.bosluk.ekranKenari),
            ) {
                Icon(Icons.Outlined.FileUpload, contentDescription = null)
                Text(stringResource(Res.string.disa_aktar), Modifier.padding(start = MaterialTheme.bosluk.s))
            }
            if (uretim != null) {
                UretimDurumKarti(
                    uretim,
                    onAc = { k.platform.dosyayiAc(it) },
                    onPaylas = { k.platform.paylas(it) },
                    onKapat = { k.uretimiUnut(anahtar) },
                    onIptal = { k.uretimiIptalEt(anahtar) },
                    modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari),
                )
            }
            // Kart kapatılsa da önceki çıktılara buradan ulaşılır
            UretilenBelgelerBolumu(
                k, klasor / DefterDeposu.DISA_AKTARMA_KLASORU, Res.string.uretilen_belgeler,
                yenile = uretim as? UretimDurumu.Bitti,
                modifier = Modifier.padding(top = MaterialTheme.bosluk.m),
            )
        }
    }
    EksikOnayiGoster(model, eksikOnayi, ekranKapsami) { eksikOnayi = null }
}

@Composable
private fun EksikOnayiGoster(
    model: DefterModeli,
    istek: DisaAktarmaIstegi?,
    ekranKapsami: CoroutineScope,
    onKapat: () -> Unit,
) {
    istek ?: return
    val toplam = model.eksikSayilari?.second ?: return
    EksikDisaAktarmaDiyalogu(
        eksik = model.eksikBolumSayisi,
        toplam = toplam,
        onOnceIndir = { onKapat(); ekranKapsami.launch { model.disaAktar(istek, onceIndir = true) } },
        onAtla = { onKapat(); ekranKapsami.launch { model.disaAktar(istek, onceIndir = false) } },
        onVazgec = onKapat,
    )
}

private suspend fun gorselSecVeKaydet(k: UygulamaKapsayici, model: DefterModeli, klasor: okio.Path, sonuc: (Boolean) -> Unit) {
    val bayt = k.platform.gorselSec() ?: return
    val ad = kapakAdi(bayt)
    val tamam = withContext(Dispatchers.IO) {
        runCatching {
            // Önceki özel kapak başka uzantıdaysa kalmasın
            listOf("kapak-ozel.png", "kapak-ozel.jpg").filter { it != ad }.forEach { k.fs.delete(klasor / it, mustExist = false) }
            k.fs.write(klasor / ad) { write(bayt) }
        }.isSuccess
    }
    sonuc(tamam)
    if (tamam) model.degistir { it.copy(kapak = KapakAyari(KapakTuru.OZEL, ad)) }
}
