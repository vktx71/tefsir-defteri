package com.vktx71.tefsirdefteri.ui.sihirbaz

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.cekirdek.KapakTuru
import com.vktx71.tefsirdefteri.kaynaklar.*
import com.vktx71.tefsirdefteri.ui.bilesen.SecimSatiri
import org.jetbrains.compose.resources.decodeToImageBitmap
import com.vktx71.tefsirdefteri.ui.TaslakModeli
import com.vktx71.tefsirdefteri.ui.rememberTaslakModeli
import com.vktx71.tefsirdefteri.ui.ayetlerMetni
import com.vktx71.tefsirdefteri.ui.ayetlerCoz
import com.vktx71.tefsirdefteri.ui.listeMetni
import com.vktx71.tefsirdefteri.ui.listeCoz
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
import com.vktx71.tefsirdefteri.kaynaklar.adim_tefsirler
import com.vktx71.tefsirdefteri.kaynaklar.defter_aciklama_etiketi
import com.vktx71.tefsirdefteri.kaynaklar.defter_ad_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.defter_ad_bos
import com.vktx71.tefsirdefteri.kaynaklar.defter_ad_etiketi
import com.vktx71.tefsirdefteri.kaynaklar.defter_olusturulamadi
import com.vktx71.tefsirdefteri.kaynaklar.geri
import com.vktx71.tefsirdefteri.kaynaklar.ileri
import com.vktx71.tefsirdefteri.kaynaklar.istege_bagli
import com.vktx71.tefsirdefteri.kaynaklar.olustur_ve_indir
import com.vktx71.tefsirdefteri.kaynaklar.sihirbazi_kapat
import com.vktx71.tefsirdefteri.kaynaklar.yeni_defter
import com.vktx71.tefsirdefteri.ui.GeriTusu
import com.vktx71.tefsirdefteri.ui.bilesen.IcerikSutunu
import com.vktx71.tefsirdefteri.ui.bilesen.IpucluDugme
import com.vktx71.tefsirdefteri.ui.hataMetni
import com.vktx71.tefsirdefteri.ui.secim.AyetSecici
import com.vktx71.tefsirdefteri.ui.secim.TefsirSecici
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import kotlinx.coroutines.launch
import okio.Path
import okio.Path.Companion.toPath
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Üç adımlı defter oluşturma sihirbazının durumu. Kapsayıcıda yaşar;
 * etkinlik yeniden kurulunca ya da süreç geri gelince taslak kaybolmaz.
 */
class SihirbazModeli(private val k: UygulamaKapsayici) : TaslakModeli {
    /** Ayarlardaki sabit tefsirler (seçicide en üstte). */
    val sabitTefsirler: List<String> get() = k.ayarlar.sabitTefsirler

    fun tefsirSabitlemeDegistir(kimlik: String) = k.tefsirSabitlemeDegistir(kimlik)

    companion object {
        const val ADIM_SAYISI = 3
    }

    var adim by mutableIntStateOf(0)
    var ad by mutableStateOf("")
    var aciklama by mutableStateOf("")
    var ayetler by mutableStateOf<List<AyetRef>>(emptyList())
    /** Sabitlenen tefsirler baştan seçili gelir (Madde 22). */
    var tefsirler by mutableStateOf<List<String>>(
        runCatching { k.ayarlar.sabitTefsirler.filter { k.kaynaklar.katalog.tefsir(it) != null } }.getOrDefault(emptyList()),
    )

    /** Masaüstü: defterin oluşturulacağı özel klasör (Python "Gözat..."); null ise defter klasörü. */
    var ozelKlasor by mutableStateOf<String?>(null)

    /** Gruplama (Python "Tefsir Bazlı / Ayet Bazlı"); Ayarlar'daki varsayılanla başlar. */
    var gruplama by mutableStateOf(k.ayarlar.varsayilanGruplama)

    /** İndirme ve ilk taramadan sonra yalnız yönlendirme olan ayetler kendiliğinden yok sayılsın mı. */
    var tamYonlendirmeleriYokSay by mutableStateOf(false)

    /** Kapak türü (Otomatik / Elle Yükle / Kapak Yok). */
    var kapakTuru by mutableStateOf(com.vktx71.tefsirdefteri.cekirdek.KapakTuru.OTOMATIK)

    /** Elle seçilen ve doğrulanan kapak görseli; oluşturulunca defter klasörüne yazılır. */
    var ozelKapak by mutableStateOf<com.vktx71.tefsirdefteri.disaaktarma.KapakGorseli?>(null)

    /** Kapak seçimi hatası (çok büyük ya da geçersiz görsel). */
    var kapakHatasi by mutableStateOf<String?>(null)

    val klasorSecilebilir: Boolean get() = k.platform.klasorSecilebilir

    /** Kapak görseli seçer ve doğrular; hata [kapakHatasi] ile gösterilir. */
    suspend fun kapakSec(cokBuyukMetni: String, gecersizMetni: String) {
        kapakHatasi = null
        val bayt = try {
            k.platform.gorselSec() ?: return
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: com.vktx71.tefsirdefteri.kapak.KapakBoyutHatasi) {
            kapakHatasi = cokBuyukMetni; return
        } catch (_: Exception) {
            kapakHatasi = gecersizMetni; return
        }
        val g = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            com.vktx71.tefsirdefteri.kapak.KapakDosyasi.dogrula(k.platform.kapakUretici, bayt)
        }
        if (g == null) kapakHatasi = gecersizMetni
        else {
            ozelKapak = g
            kapakTuru = com.vktx71.tefsirdefteri.cekirdek.KapakTuru.OZEL
        }
    }

    /** Masaüstü klasör seçici. */
    suspend fun klasorSec(baslik: String) {
        k.platform.klasorSec(baslik)?.let { ozelKlasor = it.toString() }
    }
    var olusturmaHatasi by mutableStateOf<String?>(null)
        private set
    /** Oluşturma sürüyor; düğme iki kez basılamasın. */
    var olusturuluyor by mutableStateOf(false)
        private set

    override fun taslak(): List<String> = listOf(
        adim.toString(), ad, aciklama, ayetlerMetni(ayetler), listeMetni(tefsirler),
        ozelKlasor.orEmpty(), gruplama.name, if (kapakTuru == com.vktx71.tefsirdefteri.cekirdek.KapakTuru.OZEL) com.vktx71.tefsirdefteri.cekirdek.KapakTuru.OTOMATIK.name else kapakTuru.name,
        tamYonlendirmeleriYokSay.toString(),
    )

    override fun geriYukle(taslak: List<String>) {
        if (taslak.size < 5) return
        adim = taslak[0].toIntOrNull()?.coerceIn(0, ADIM_SAYISI - 1) ?: 0
        ad = taslak[1]
        aciklama = taslak[2]
        ayetler = ayetlerCoz(taslak[3])
        tefsirler = listeCoz(taslak[4])
        // Eski taslaklarda yeni alanlar yoktur; varsayılanları kalır
        taslak.getOrNull(5)?.takeIf { it.isNotBlank() }?.let { ozelKlasor = it }
        taslak.getOrNull(6)?.let { g -> com.vktx71.tefsirdefteri.cekirdek.Gruplama.entries.firstOrNull { it.name == g }?.let { gruplama = it } }
        taslak.getOrNull(7)?.let { t -> com.vktx71.tefsirdefteri.cekirdek.KapakTuru.entries.firstOrNull { it.name == t }?.let { kapakTuru = it } }
        tamYonlendirmeleriYokSay = taslak.getOrNull(8) == "true"
    }

    fun ileriGecebilir(): Boolean = when (adim) {
        0 -> ad.isNotBlank() && ad.length <= com.vktx71.tefsirdefteri.cekirdek.DefterJson.EN_UZUN_METIN &&
            aciklama.length <= com.vktx71.tefsirdefteri.cekirdek.DefterJson.EN_UZUN_ACIKLAMA &&
            (kapakTuru != com.vktx71.tefsirdefteri.cekirdek.KapakTuru.OZEL || ozelKapak != null)
        1 -> ayetler.isNotEmpty()
        2 -> tefsirler.isNotEmpty() && !olusturuluyor
        else -> false
    }

    /**
     * Defteri oluşturup yolunu döndürür; hata olursa null. İndirme burada
     * yapılmaz: defter hemen açılır, eksik bölümler orada arka planda iner.
     */
    suspend fun olustur(): Path? {
        olusturmaHatasi = null
        olusturuluyor = true
        return try {
            // Depolama kilidi altında: taşıma sürüyorsa bitince yeni köke yazılır
            val kapak = ozelKapak
            val tur = if (kapakTuru == com.vktx71.tefsirdefteri.cekirdek.KapakTuru.OZEL && kapak == null) com.vktx71.tefsirdefteri.cekirdek.KapakTuru.OTOMATIK else kapakTuru
            val dosya = k.depolamada {
                // Özel klasör seçildiyse defter onun altında açılır ve dış defter olarak listelenir
                val depo = ozelKlasor?.let { k.depoIcin(it.toPath()) } ?: k.depo
                val d = depo.olustur(ad.trim(), aciklama.trim(), ayetler, tefsirler, gruplama,
                    if (tur == com.vktx71.tefsirdefteri.cekirdek.KapakTuru.OZEL) com.vktx71.tefsirdefteri.cekirdek.KapakTuru.OTOMATIK else tur)
                if (tur == com.vktx71.tefsirdefteri.cekirdek.KapakTuru.OZEL && kapak != null) {
                    // Elle yüklenen kapak defter klasörüne yazılır ve deftere işlenir
                    var son = d
                    com.vktx71.tefsirdefteri.kapak.KapakDosyasi.degistir(k.fs, d.yol.parent!!, kapak, null) { yeni ->
                        son = depo.kaydet(d, d.defter.copy(kapak = com.vktx71.tefsirdefteri.cekirdek.KapakAyari(com.vktx71.tefsirdefteri.cekirdek.KapakTuru.OZEL, yeni)))
                        true
                    }
                    son
                } else d
            }
            if (ozelKlasor != null) k.disDefterEkle(dosya.yol)
            if (tamYonlendirmeleriYokSay) k.tamYonlendirmeBekle(dosya.yol)
            k.defterlerDegisti()
            dosya.yol
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            olusturmaHatasi = hataMetni(e)
            null
        } finally {
            olusturuluyor = false
        }
    }
}

/** [onDefterAc] ikinci değişkeni: defter açılınca eksikler arka planda indirilsin. */
@Composable
fun SihirbazRotasi(k: UygulamaKapsayici, onKapat: () -> Unit, onDefterAc: (Path, Boolean) -> Unit) {
    val model = rememberTaslakModeli(k, SIHIRBAZ_MODELI) { SihirbazModeli(k) }
    val kapsam = rememberCoroutineScope()
    val kapat = { k.ekranModeliniBirak(SIHIRBAZ_MODELI); onKapat() }
    GeriTusu {
        if (model.adim in 1..2) model.adim-- else kapat()
    }
    SihirbazEkrani(
        model = model,
        katalog = k.kaynaklar.katalog,
        onKapat = kapat,
        onOlustur = {
            kapsam.launch {
                model.olustur()?.let {
                    k.ekranModeliniBirak(SIHIRBAZ_MODELI)
                    onDefterAc(it, true)
                }
            }
        },
    )
}

private const val SIHIRBAZ_MODELI = "sihirbaz"

private val ADIM_ADLARI: List<StringResource> = listOf(Res.string.adim_bilgi, Res.string.adim_ayetler, Res.string.adim_tefsirler)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SihirbazEkrani(
    model: SihirbazModeli,
    katalog: KaynakKatalogu,
    onKapat: () -> Unit,
    onOlustur: () -> Unit,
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
        bottomBar = { AltDugmeler(model, onOlustur) },
    ) { ic ->
        Box(Modifier.padding(ic).fillMaxSize().imePadding()) {
            when (model.adim) {
                0 -> BilgiAdimi(model)
                1 -> IcerikSutunu { AyetSecici(model.ayetler, { model.ayetler = it }) }
                else -> IcerikSutunu {
                    // Hata, süzgeçler ve liste tek kaydırılabilir listede:
                    // büyük yazıda sabit bir alan listeyi ezemez
                    TefsirSecici(
                        katalog, model.tefsirler, { model.tefsirler = it }, Modifier.fillMaxSize(),
                        sabitler = model.sabitTefsirler, sabitlemeDegistir = model::tefsirSabitlemeDegistir,
                        ekIcerik = {
                            Column {
                                model.olusturmaHatasi?.let {
                                    Text(
                                        stringResource(Res.string.defter_olusturulamadi, it),
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(MaterialTheme.bosluk.ekranKenari).semantics { liveRegion = LiveRegionMode.Assertive },
                                    )
                                }
                                HorizontalDivider()
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun BilgiAdimi(model: SihirbazModeli) {
    val kapsam = rememberCoroutineScope()
    val adSiniri = com.vktx71.tefsirdefteri.cekirdek.DefterJson.EN_UZUN_METIN
    val aciklamaSiniri = com.vktx71.tefsirdefteri.cekirdek.DefterJson.EN_UZUN_ACIKLAMA
    IcerikSutunu {
        Column(
            // Alt düğme çubuğunun üstünde son öğe (Gözat, kapak önizlemesi) tam görünene dek kaydırılabilir
            Modifier.verticalScroll(rememberScrollState()).padding(MaterialTheme.bosluk.ekranKenari).padding(bottom = MaterialTheme.bosluk.xl),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.l),
        ) {
            var dokunuldu by remember { mutableStateOf(false) }
            val bosHata = dokunuldu && model.ad.isBlank()
            // Yazarken sınır denetlenir (Python 2000 karakter); fazlası girilmez, sayaç görünür
            OutlinedTextField(
                value = model.ad,
                onValueChange = { model.ad = it.take(adSiniri); dokunuldu = true },
                label = { Text(stringResource(Res.string.defter_ad_etiketi)) },
                supportingText = {
                    Text(
                        if (bosHata) stringResource(Res.string.defter_ad_bos)
                        else stringResource(Res.string.defter_ad_aciklama) + " · " + stringResource(Res.string.karakter_sayaci, model.ad.length, adSiniri),
                    )
                },
                isError = bosHata || model.ad.length >= adSiniri,
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = model.aciklama,
                onValueChange = { model.aciklama = it.take(aciklamaSiniri) },
                label = { Text(stringResource(Res.string.defter_aciklama_etiketi)) },
                supportingText = {
                    Text(stringResource(Res.string.istege_bagli) + " · " + stringResource(Res.string.karakter_sayaci, model.aciklama.length, aciklamaSiniri))
                },
                isError = model.aciklama.length >= aciklamaSiniri,
                minLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            // Konum (masaüstü): özel klasör seçilebilir
            if (model.klasorSecilebilir) {
                val secBasligi = stringResource(Res.string.sihirbaz_konum_sec)
                Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.xs)) {
                    Text(stringResource(Res.string.sihirbaz_konum_basligi), style = MaterialTheme.typography.labelLarge, modifier = Modifier.semantics { heading() })
                    Text(
                        model.ozelKlasor ?: stringResource(Res.string.sihirbaz_konum_varsayilan),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    androidx.compose.foundation.layout.Row(
                        Modifier.padding(vertical = MaterialTheme.bosluk.xs),
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        OutlinedButton(onClick = { kapsam.launch { model.klasorSec(secBasligi) } }) { Text(stringResource(Res.string.gozat), maxLines = 1) }
                        if (model.ozelKlasor != null) {
                            androidx.compose.material3.TextButton(onClick = { model.ozelKlasor = null }) { Text(stringResource(Res.string.klasor_varsayilana_don)) }
                        }
                    }
                }
            }
            // Gruplama
            Column(Modifier.selectableGroup()) {
                Text(stringResource(Res.string.gruplama_basligi), style = MaterialTheme.typography.labelLarge, modifier = Modifier.semantics { heading() })
                SecimSatiri(
                    stringResource(Res.string.gruplama_tefsire_gore), model.gruplama == Gruplama.TEFSIRE_GORE, { model.gruplama = Gruplama.TEFSIRE_GORE },
                    aciklama = stringResource(Res.string.gruplama_tefsire_gore_aciklama),
                )
                SecimSatiri(
                    stringResource(Res.string.gruplama_ayete_gore), model.gruplama == Gruplama.AYETE_GORE, { model.gruplama = Gruplama.AYETE_GORE },
                    aciklama = stringResource(Res.string.gruplama_ayete_gore_aciklama),
                )
            }
            com.vktx71.tefsirdefteri.ui.bilesen.IsaretSatiri(
                stringResource(Res.string.tam_yonlendirmeleri_atla), model.tamYonlendirmeleriYokSay, { model.tamYonlendirmeleriYokSay = it },
                aciklama = stringResource(Res.string.tam_yonlendirmeleri_atla_sihirbaz),
            )
            // Kapak ve canlı önizleme
            val cokBuyuk = stringResource(Res.string.kapak_cok_buyuk_kisa)
            val gecersiz = stringResource(Res.string.kapak_gecersiz_kisa)
            Column(Modifier.selectableGroup()) {
                Text(stringResource(Res.string.sihirbaz_kapak_basligi), style = MaterialTheme.typography.labelLarge, modifier = Modifier.semantics { heading() })
                SecimSatiri(stringResource(Res.string.sihirbaz_kapak_otomatik), model.kapakTuru == KapakTuru.OTOMATIK, { model.kapakTuru = KapakTuru.OTOMATIK })
                SecimSatiri(
                    stringResource(Res.string.sihirbaz_kapak_elle), model.kapakTuru == KapakTuru.OZEL,
                    { if (model.ozelKapak != null) model.kapakTuru = KapakTuru.OZEL else kapsam.launch { model.kapakSec(cokBuyuk, gecersiz) } },
                )
                SecimSatiri(stringResource(Res.string.sihirbaz_kapak_yok), model.kapakTuru == KapakTuru.YOK, { model.kapakTuru = KapakTuru.YOK })
            }
            if (model.kapakTuru == KapakTuru.OZEL || model.ozelKapak != null) {
                OutlinedButton(onClick = { kapsam.launch { model.kapakSec(cokBuyuk, gecersiz) } }) { Text(stringResource(Res.string.sihirbaz_kapak_sec)) }
            }
            model.kapakHatasi?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive })
            }
            KapakOnizlemesi(model)
        }
    }
}

/** Seçilen kapağın canlı önizlemesi: otomatikte şablon ve yazılan ad, elle seçilende görsel. */
@Composable
private fun KapakOnizlemesi(model: SihirbazModeli) {
    if (model.kapakTuru == KapakTuru.YOK) return
    val ozel = model.ozelKapak
    val resim by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, model.kapakTuru, ozel) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching {
                if (model.kapakTuru == KapakTuru.OZEL) ozel?.bayt?.decodeToImageBitmap()
                else com.vktx71.tefsirdefteri.disaaktarma.DisaAktarmaKaynaklari.kapakSablonu()?.decodeToImageBitmap()
            }.getOrNull()
        }
    }
    val etiket = stringResource(Res.string.sihirbaz_kapak_onizleme)
    androidx.compose.foundation.layout.Box(
        Modifier.size(width = 120.dp, height = 180.dp).clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant).semantics { contentDescription = etiket },
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        resim?.let { androidx.compose.foundation.Image(it, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
        if (model.kapakTuru == KapakTuru.OTOMATIK) {
            Column(Modifier.padding(8.dp), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                Text(
                    model.ad.ifBlank { "…" }, maxLines = 4, overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    style = MaterialTheme.typography.labelLarge, color = androidx.compose.ui.graphics.Color.White,
                )
                if (model.aciklama.isNotBlank()) {
                    Text(
                        model.aciklama, maxLines = 3, overflow = TextOverflow.Ellipsis,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall, color = androidx.compose.ui.graphics.Color.White,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AltDugmeler(model: SihirbazModeli, onOlustur: () -> Unit) {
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
            if (model.adim < SihirbazModeli.ADIM_SAYISI - 1) {
                Button(onClick = { model.adim++ }, enabled = model.ileriGecebilir(), modifier = m, contentPadding = dar) { etiket(stringResource(Res.string.ileri)) }
            } else {
                Button(onClick = onOlustur, enabled = model.ileriGecebilir(), modifier = m, contentPadding = dar) { etiket(stringResource(Res.string.olustur_ve_indir)) }
            }
        }
    }
}
