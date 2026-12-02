package com.vktx71.tefsirdefteri.ui.giris

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.BelgeAdiOnerisi
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.DisaAktarmaBicimi
import com.vktx71.tefsirdefteri.cekirdek.DosyaAdi
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.cekirdek.KapakAyari
import com.vktx71.tefsirdefteri.disaaktarma.PdfTema
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.adim_ayetler
import com.vktx71.tefsirdefteri.kaynaklar.adim_durumu
import com.vktx71.tefsirdefteri.kaynaklar.adim_tefsirler
import com.vktx71.tefsirdefteri.kaynaklar.bildirim_basligi
import com.vktx71.tefsirdefteri.kaynaklar.bildirim_metni
import com.vktx71.tefsirdefteri.kaynaklar.geri
import com.vktx71.tefsirdefteri.kaynaklar.hizli_adim_bicim
import com.vktx71.tefsirdefteri.kaynaklar.hizli_belge_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.hizli_belge_adi
import com.vktx71.tefsirdefteri.kaynaklar.hizli_belge_ad_onerisi
import com.vktx71.tefsirdefteri.kaynaklar.hizli_belge_varsayilan_ad
import com.vktx71.tefsirdefteri.kaynaklar.hizli_uret
import com.vktx71.tefsirdefteri.kaynaklar.ileri
import com.vktx71.tefsirdefteri.kaynaklar.sekme_hizli_belge
import com.vktx71.tefsirdefteri.kaynaklar.yeni_hizli_belge
import com.vktx71.tefsirdefteri.kaynaklar.uretilen_hizli_belgeler
import com.vktx71.tefsirdefteri.ui.bilesen.UretilenBelgelerBolumu
import com.vktx71.tefsirdefteri.ui.HIZLI_BELGE_ANAHTARI
import com.vktx71.tefsirdefteri.ui.bilesen.DisaAktarmaSecenekleri
import com.vktx71.tefsirdefteri.ui.bilesen.IcerikSutunu
import com.vktx71.tefsirdefteri.ui.bilesen.UretimDurumKarti
import com.vktx71.tefsirdefteri.ui.hataMetni
import com.vktx71.tefsirdefteri.ui.secim.AyetSecici
import com.vktx71.tefsirdefteri.ui.secim.TefsirSecici
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import com.vktx71.tefsirdefteri.uygulama.DisaAktarmaIstegi
import com.vktx71.tefsirdefteri.uygulama.UretimDurumu
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/** Hızlı belgenin seçimleri; defter kaydedilmez. */
class HizliBelgeModeli(k: UygulamaKapsayici) {
    var adim by mutableIntStateOf(0)
    var ad by mutableStateOf("")
    var ayetler by mutableStateOf<List<AyetRef>>(emptyList())
    var tefsirler by mutableStateOf<List<String>>(emptyList())
    var bicimler by mutableStateOf<Set<DisaAktarmaBicimi>>(k.ayarlar.varsayilanBicimler)
    var gruplama by mutableStateOf<Gruplama>(k.ayarlar.varsayilanGruplama)
    var pdfTema by mutableStateOf<PdfTema>(k.ayarlar.pdfTema)

    fun sifirla() {
        adim = 0; ad = ""; ayetler = emptyList(); tefsirler = emptyList()
    }
}

/**
 * Hızlı Belge: defter açmadan ayet, tefsir ve biçim seçip kitap üretir.
 * Eksik tefsirler önce indirilir; çıktı defter klasöründeki
 * Hizli-Belgeler klasörüne yazılır. Üretim arka planda sürer.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HizliBelgeSekmesi(k: UygulamaKapsayici) {
    val m = remember(k) { HizliBelgeModeli(k) }
    val uretim = k.uretimler[HIZLI_BELGE_ANAHTARI]
    val varsayilanAd = stringResource(Res.string.hizli_belge_varsayilan_ad)
    // Ad boş bırakılırsa seçilen ayetlerden öneri ("Kevser", "Bakara 255")
    val onerilenAd = remember(m.ayetler, varsayilanAd) { BelgeAdiOnerisi.oner(m.ayetler).ifBlank { varsayilanAd } }
    val adlar = listOf(Res.string.adim_ayetler, Res.string.adim_tefsirler, Res.string.hizli_adim_bicim)
    val adimDurumu = stringResource(Res.string.adim_durumu, m.adim + 1, adlar.size, stringResource(adlar[m.adim]))

    Scaffold(
        topBar = {
            Column {
                TopAppBar(title = { Text(stringResource(Res.string.sekme_hizli_belge), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }) })
                // Adım metni çubuğun altında: büyük yazıda sabit yükseklikli başlıkta kesilmez
                Text(
                    adimDurumu,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.xs),
                )
                LinearProgressIndicator(progress = { (m.adim + 1f) / adlar.size }, modifier = Modifier.fillMaxWidth().semantics { stateDescription = adimDurumu })
            }
        },
        bottomBar = {
            Surface(tonalElevation = MaterialTheme.bosluk.xs) {
                // Büyük yazıda düğmeler yan yana sığmazsa alt satıra iner
                FlowRow(
                    Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.m),
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.m, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s),
                ) {
                    if (m.adim > 0) OutlinedButton(onClick = { m.adim-- }) { Text(stringResource(Res.string.geri)) }
                    when (m.adim) {
                        0 -> Button(onClick = { m.adim++ }, enabled = m.ayetler.isNotEmpty()) { Text(stringResource(Res.string.ileri)) }
                        1 -> Button(onClick = { m.adim++ }, enabled = m.tefsirler.isNotEmpty()) { Text(stringResource(Res.string.ileri)) }
                        else -> Button(
                            onClick = { hizliBelgeUret(k, m, m.ad.trim().ifBlank { onerilenAd }) },
                            enabled = uretim !is UretimDurumu.Suruyor && m.bicimler.isNotEmpty(),
                        ) { Text(stringResource(Res.string.hizli_uret)) }
                    }
                }
            }
        },
    ) { ic ->
        Box(Modifier.padding(ic).fillMaxSize().imePadding()) {
            when (m.adim) {
                0 -> IcerikSutunu { AyetSecici(m.ayetler, { m.ayetler = it }) }
                1 -> IcerikSutunu { TefsirSecici(k.kaynaklar.katalog, m.tefsirler, { m.tefsirler = it }, sabitler = k.ayarlar.sabitTefsirler, sabitlemeDegistir = k::tefsirSabitlemeDegistir) }
                else -> IcerikSutunu {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = MaterialTheme.bosluk.s), verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
                        // Üretim kartı en üstte: düğmeye basınca ilerleme, Aç ve Paylaş hemen görünür
                        if (uretim != null) {
                            UretimDurumKarti(
                                uretim,
                                onAc = { k.platform.dosyayiAc(it) },
                                onPaylas = { k.platform.paylas(it) },
                                onKapat = { k.uretimiUnut(HIZLI_BELGE_ANAHTARI) },
                                onIptal = { k.uretimiIptalEt(HIZLI_BELGE_ANAHTARI) },
                                modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari),
                            )
                            if (uretim is UretimDurumu.Bitti) {
                                OutlinedButton(onClick = { k.uretimiUnut(HIZLI_BELGE_ANAHTARI); m.sifirla() }, modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari)) {
                                    Text(stringResource(Res.string.yeni_hizli_belge))
                                }
                            }
                        }
                        Text(stringResource(Res.string.hizli_belge_aciklama), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari))
                        OutlinedTextField(
                            m.ad, { m.ad = it }, label = { Text(stringResource(Res.string.hizli_belge_adi)) },
                            placeholder = { Text(onerilenAd) }, singleLine = true,
                            supportingText = if (m.ad.isBlank()) { { Text(stringResource(Res.string.hizli_belge_ad_onerisi, onerilenAd)) } } else null,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.bosluk.ekranKenari),
                        )
                        DisaAktarmaSecenekleri(m.bicimler, { m.bicimler = it }, m.gruplama, { m.gruplama = it }, m.pdfTema, { m.pdfTema = it })
                        UretilenBelgelerBolumu(
                            k, k.hizliBelgeKlasoru, Res.string.uretilen_hizli_belgeler,
                            yenile = uretim as? UretimDurumu.Bitti,
                            modifier = Modifier.padding(top = MaterialTheme.bosluk.m),
                        )
                    }
                }
            }
        }
    }
}

/** İndirme yarı, dışa aktarma yarı ilerleme sayılır. */
private fun hizliBelgeUret(k: UygulamaKapsayici, m: HizliBelgeModeli, ad: String) {
    val defter = Defter(ad = ad, gruplama = m.gruplama).ayetEkle(m.ayetler).tefsirEkle(m.tefsirler)
    val istek = DisaAktarmaIstegi(m.bicimler, m.gruplama, m.pdfTema, KapakAyari())
    val cikis = k.hizliBelgeKlasoru / DosyaAdi.guvenli(ad, "hizli-belge")
    k.uretimBaslat(
        anahtar = HIZLI_BELGE_ANAHTARI,
        bildirim = { d -> getString(Res.string.bildirim_basligi, ad) to getString(Res.string.bildirim_metni, d.size) },
        hataMetni = ::hataMetni,
        herZamanBildir = true,
    ) { ilerleme ->
        val liste = k.kaynaklar.indirmeListesi(defter.ayetler, defter.tefsirler)
        withContext(Dispatchers.IO) {
            k.kaynaklar.indirmeYoneticisi.indir(liste, { i -> ilerleme(0.5f * (i.toplam - i.kalan) / i.toplam.coerceAtLeast(1)) })
        }
        k.disaAktarici().uret(defter, cikis, null, istek) { ilerleme(0.5f + it / 2) }
    }
}
