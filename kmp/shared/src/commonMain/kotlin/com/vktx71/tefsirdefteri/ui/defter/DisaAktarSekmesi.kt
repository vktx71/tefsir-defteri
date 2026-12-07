package com.vktx71.tefsirdefteri.ui.defter

import com.vktx71.tefsirdefteri.cekirdek.UretilenBelge
import com.vktx71.tefsirdefteri.cekirdek.UretilenBelgeler
import com.vktx71.tefsirdefteri.ui.bilesen.GuncelBelgelerKarti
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
import androidx.compose.ui.semantics.paneTitle
import com.vktx71.tefsirdefteri.cekirdek.KapakAyari
import com.vktx71.tefsirdefteri.cekirdek.KapakTuru
import com.vktx71.tefsirdefteri.kapak.KapakBoyutHatasi
import com.vktx71.tefsirdefteri.kapak.KapakDosyasi
import com.vktx71.tefsirdefteri.kapak.KapakKaynagi
import com.vktx71.tefsirdefteri.kapak.OtomatikKapak
import com.vktx71.tefsirdefteri.kaynaklar.kapak_cok_buyuk
import com.vktx71.tefsirdefteri.kaynaklar.kapak_gecersiz
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.disa_aktar_indirmeden_sonra
import com.vktx71.tefsirdefteri.kaynaklar.disa_aktar
import com.vktx71.tefsirdefteri.kaynaklar.disa_aktar_kuyruga_al
import com.vktx71.tefsirdefteri.kaynaklar.disa_aktarma_kuyrukta
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.kaynaklar.dosyadan_gorsel_sec
import androidx.compose.ui.Alignment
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
import com.vktx71.tefsirdefteri.ui.bilesen.BicimAyarlari
import com.vktx71.tefsirdefteri.ui.bilesen.IcerikSutunu
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeDurumu
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeDurumuGorunumu
import com.vktx71.tefsirdefteri.ui.bilesen.SecimSatiri
import com.vktx71.tefsirdefteri.ui.bilesen.IsaretSatiri
import com.vktx71.tefsirdefteri.kaynaklar.tekrarlari_birlestir
import com.vktx71.tefsirdefteri.kaynaklar.tam_yonlendirmeleri_atla
import com.vktx71.tefsirdefteri.kaynaklar.tam_yonlendirmeleri_atla_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.tekrarlari_birlestir_aciklama
import com.vktx71.tefsirdefteri.ui.bilesen.UretimDurumKarti
import com.vktx71.tefsirdefteri.ui.defterUretimAnahtari
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import com.vktx71.tefsirdefteri.uygulama.DisaAktarmaIstegi
import com.vktx71.tefsirdefteri.uygulama.disaAktarmaHedefleri
import com.vktx71.tefsirdefteri.kaynaklar.uzerine_yaz
import com.vktx71.tefsirdefteri.kaynaklar.uzerine_yazma_baslik
import com.vktx71.tefsirdefteri.kaynaklar.uzerine_yazma_sorusu
import com.vktx71.tefsirdefteri.kaynaklar.vazgec
import com.vktx71.tefsirdefteri.uygulama.UretimDurumu
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import com.vktx71.tefsirdefteri.cekirdek.DefterDeposu
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalResourceApi::class)
/**
 * Defterin kapak görseli (otomatik kapağın canlı önizlemesi ya da özel
 * kapak); dışa aktarma ekranı ve boş okuma paneli kullanır (Madde 33).
 */
@Composable
fun kapakOnizlemesi(k: UygulamaKapsayici, model: DefterModeli): ImageBitmap? {
    val defter = model.defter ?: return null
    val klasor = model.klasor ?: return null
    val kapakResmi by produceState<ImageBitmap?>(null, defter.kapak, defter.guncellenme, defter.ad, defter.aciklama) {
        value = withContext(Dispatchers.IO) {
            // Otomatik kapağın canlı önizlemesi: dışa aktarmada basılacak görselin aynısı
            if (defter.kapak.tur == KapakTuru.OTOMATIK) {
                val uretici = k.platform.kapakUretici ?: return@withContext null
                return@withContext runCatching {
                    OtomatikKapak.png(uretici, k.fs, defter.ad, defter.aciklama, klasor).decodeToImageBitmap()
                }.getOrNull()
            }
            defter.kapak.ozelDosya?.takeIf { defter.kapak.tur == KapakTuru.OZEL }?.let { ad ->
                // Yalnız defter klasöründeki geçerli kapak, boyut sınırıyla ve doğrulanarak okunur
                runCatching {
                    val bayt = KapakDosyasi.oku(k.fs, klasor, ad) ?: return@runCatching null
                    val uretici = k.platform.kapakUretici
                    val gosterilecek = if (uretici != null) uretici.hazirla(KapakKaynagi.Bayt(bayt))?.bayt else bayt
                    gosterilecek?.decodeToImageBitmap()
                }.getOrNull()
            }
        }
    }
    return kapakResmi
}

@Composable
fun DisaAktarSekmesiRotasi(k: UygulamaKapsayici, model: DefterModeli, ekranKapsami: CoroutineScope) {
    val defter = model.defter ?: return
    val klasor = model.klasor ?: return
    val kapsam = rememberCoroutineScope()
    // Menüden istenen biçim, yoksa defterin son biçimi, yoksa ayardaki varsayılan (Madde 51)
    var bicimler by remember { mutableStateOf(model.baslangicBicimleri(k.ayarlar.varsayilanBicimler)) }
    LaunchedEffect(model.istenenBicim) {
        model.istenenBicim?.let { bicimler = setOf(it); model.istenenBicim = null }
    }
    var pdfTema by remember { mutableStateOf(k.ayarlar.pdfTema) }
    var birlestir by remember { mutableStateOf(true) }
    var tamYonlendirmeAtla by remember { mutableStateOf(false) }
    var gorselHatasi by remember { mutableStateOf<KapakSecimHatasi?>(null) }
    val anahtar = defterUretimAnahtari(model.yol)
    val uretim = k.uretimler[anahtar]
    val sayilar = model.eksikSayilari
    var eksikOnayi by remember { mutableStateOf<DisaAktarmaIstegi?>(null) }
    var uzerineYazmaOnayi by remember { mutableStateOf<Pair<DisaAktarmaIstegi, List<okio.Path>>?>(null) }
    val kapakResmi = kapakOnizlemesi(k, model)
    val ciktiKlasoru = klasor / DefterDeposu.DISA_AKTARMA_KLASORU
    val degisme = model.degismeZamani
    val guncelBelgeler by produceState(emptyList<UretilenBelge>(), ciktiKlasoru, degisme, uretim) {
        value = withContext(Dispatchers.IO) { UretilenBelgeler.guncelBelgeler(UretilenBelgeler.listele(k.fs, ciktiKlasoru), degisme) }
    }
    // Seçim ekran kapsamında koşar: sekme değişince yarıda kalmasın
    val kapakSec: () -> Unit = {
        ekranKapsami.launch {
            gorselHatasi = null
            gorselHatasi = gorselSecVeKaydet(k, model, klasor)
        }
    }

    // Kuyruktaki istek indirme bitince olağan akışla (üzerine yazma ve eksik sorusu dahil) üretilir
    LaunchedEffect(model.indirme.suruyor, model.kuyruktakiDisaAktarma) {
        val istek = model.kuyruktakiDisaAktarma ?: return@LaunchedEffect
        if (model.indirme.suruyor) return@LaunchedEffect
        model.kuyruktakiDisaAktarma = null
        val varOlan = withContext(Dispatchers.IO) {
            runCatching { disaAktarmaHedefleri(defter, ciktiKlasoru, klasor, istek).filter { k.fs.exists(it) } }.getOrDefault(emptyList())
        }
        if (varOlan.isNotEmpty()) uzerineYazmaOnayi = istek to varOlan
        else uretimeGec(model, istek, ekranKapsami) { eksikOnayi = it }
    }
    val kaydirma = rememberScrollState()
    // Üretim başlayınca ya da bitince sonuç kartı en üstte görünsün diye sayfa başa kayar
    val uretimEvresi = uretim?.let { it::class }
    LaunchedEffect(uretimEvresi) { if (uretimEvresi != null) kaydirma.animateScrollTo(0) }
    Column(Modifier.fillMaxSize()) {
    IcerikSutunu(Modifier.weight(1f)) {
        Column(
            Modifier.verticalScroll(kaydirma).padding(vertical = MaterialTheme.bosluk.s),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s),
        ) {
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
            // Defter son üretimden beri değişmediyse en son belgeler en üstte, yeniden üretmeden açılır;
            // bu oturumdaki üretimin kartı açıkken onun yerine o görünür
            if (uretim == null && guncelBelgeler.isNotEmpty()) {
                GuncelBelgelerKarti(
                    guncelBelgeler,
                    onAc = { k.platform.dosyayiAc(it.yol) },
                    onPaylas = { k.platform.paylas(listOf(it.yol)) },
                    modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari),
                )
            }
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
                IndirmeDurumuGorunumu(
                    model.indirme.durum, { kapsam.launch { model.yenidenDene() } },
                    onIptal = model::indirmeyiIptalEt, iptalEdiliyor = model.indirme.iptalIstendi,
                )
            }
            DisaAktarmaSecenekleri(
                bicimler, { bicimler = it },
                defter.gruplama, { g -> kapsam.launch { model.gruplamaDegistir(g) } },
                pdfTema, { pdfTema = it },
            )
            IsaretSatiri(
                stringResource(Res.string.tekrarlari_birlestir), birlestir, { birlestir = it },
                aciklama = stringResource(Res.string.tekrarlari_birlestir_aciklama),
            )
            IsaretSatiri(
                stringResource(Res.string.tam_yonlendirmeleri_atla), tamYonlendirmeAtla, { tamYonlendirmeAtla = it },
                aciklama = stringResource(Res.string.tam_yonlendirmeleri_atla_aciklama),
            )
            BicimAyarlari(bicimler, defter.disaAktarma) { yeni -> kapsam.launch { model.degistir { it.copy(disaAktarma = yeni) } } }
            BolumBasligi(stringResource(Res.string.kapak_basligi))
            // Tek kapak seçimi: otomatik, özel görsel ya da kapaksız. Biçim bazlı kapak bayrakları (PDF, EPUB)
            // bu seçime göre yazılır; ayrıca "kapak ekle" kutusu yoktur
            val kapakTuru = gorunenKapakTuru(defter)
            val kapakSecimi: (KapakTuru) -> Unit = { tur ->
                kapsam.launch { model.degistir { kapakSeciminiUygula(it, tur) } }
            }
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
                SecimSatiri(
                    stringResource(Res.string.kapak_otomatik), kapakTuru == KapakTuru.OTOMATIK,
                    { kapakSecimi(KapakTuru.OTOMATIK) },
                    aciklama = stringResource(Res.string.kapak_otomatik_aciklama),
                )
                SecimSatiri(
                    stringResource(Res.string.kapak_galeri), kapakTuru == KapakTuru.OZEL,
                    {
                        // Görsel yoksa önce seçtirilir; seçilince kapak özel olur
                        if (defter.kapak.ozelDosya != null) kapakSecimi(KapakTuru.OZEL)
                        else kapakSec()
                    },
                )
                SecimSatiri(
                    stringResource(Res.string.kapak_yok), kapakTuru == KapakTuru.YOK,
                    { kapakSecimi(KapakTuru.YOK) },
                )
            }
            // Görsel değiştirme düğmesi yalnız özel görsel seçiliyken görünür
            if (kapakTuru == KapakTuru.OZEL) {
                FilledTonalButton(
                    onClick = kapakSec,
                    modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari),
                ) {
                    Icon(Icons.Outlined.Image, contentDescription = null)
                    Text(
                        stringResource(if (k.platform.gorselDosyadanSecilir) Res.string.dosyadan_gorsel_sec else Res.string.galeriden_sec),
                        Modifier.padding(start = MaterialTheme.bosluk.s),
                    )
                }
            }
            gorselHatasi?.let { hata ->
                Text(
                    stringResource(
                        when (hata) {
                            KapakSecimHatasi.COK_BUYUK -> Res.string.kapak_cok_buyuk
                            KapakSecimHatasi.GECERSIZ -> Res.string.kapak_gecersiz
                            KapakSecimHatasi.KAYDEDILEMEDI -> Res.string.gorsel_kaydedilemedi
                        },
                    ),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari).semantics { liveRegion = LiveRegionMode.Assertive },
                )
            }
            if (kapakTuru != KapakTuru.YOK) kapakResmi?.let {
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
            // Kart kapatılsa da önceki çıktılara buradan ulaşılır
            UretilenBelgelerBolumu(
                k, klasor / DefterDeposu.DISA_AKTARMA_KLASORU, Res.string.uretilen_belgeler,
                yenile = uretim as? UretimDurumu.Bitti,
                modifier = Modifier.padding(top = MaterialTheme.bosluk.m),
            )
        }
    }
    // "Dışa aktar" düğmesi ekranın altında sabittir (Hızlı Belge gibi); uzun sayfa kaydırılmadan erişilir
    Surface(tonalElevation = MaterialTheme.bosluk.xs) {
        IcerikSutunu {
            Column(
                Modifier.padding(vertical = MaterialTheme.bosluk.m),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s),
            ) {
                model.kuyruktakiDisaAktarma?.let {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari).semantics { liveRegion = LiveRegionMode.Polite },
                    ) {
                        Text(stringResource(Res.string.disa_aktarma_kuyrukta), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        TextButton(onClick = { model.kuyruktakiDisaAktarma = null }) { Text(stringResource(Res.string.vazgec)) }
                    }
                }
                Button(
                    onClick = {
                        val istek = DisaAktarmaIstegi(
                            bicimler, defter.gruplama, pdfTema, defter.kapak, tekrarlariBirlestir = birlestir,
                            tamYonlendirmeleriAtla = tamYonlendirmeAtla, yonlendirmeKelimeleri = k.ayarlar.yonlendirmeKelimeleri,
                        )
                        // İndirme sürerken üretim kuyruğa alınır; indirme bitince kendiliğinden başlar
                        if (model.indirme.suruyor) {
                            model.kuyruktakiDisaAktarma = istek
                            return@Button
                        }
                        ekranKapsami.launch {
                            // Var olan çıktıların üzerine sormadan yazılmaz (Python export_dialog)
                            val varOlan = withContext(Dispatchers.IO) {
                                runCatching { disaAktarmaHedefleri(defter, ciktiKlasoru, klasor, istek).filter { k.fs.exists(it) } }.getOrDefault(emptyList())
                            }
                            if (varOlan.isNotEmpty()) uzerineYazmaOnayi = istek to varOlan
                            else uretimeGec(model, istek, ekranKapsami) { eksikOnayi = it }
                        }
                    },
                    enabled = uretim !is UretimDurumu.Suruyor && model.kuyruktakiDisaAktarma == null,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.bosluk.ekranKenari),
                ) {
                    Icon(Icons.Outlined.FileUpload, contentDescription = null)
                    Text(
                        stringResource(if (model.indirme.suruyor) Res.string.disa_aktar_kuyruga_al else Res.string.disa_aktar),
                        Modifier.padding(start = MaterialTheme.bosluk.s),
                    )
                }
            }
        }
    }
    }
    EksikOnayiGoster(model, eksikOnayi, ekranKapsami) { eksikOnayi = null }
    uzerineYazmaOnayi?.let { (istek, yollar) ->
        UzerineYazmaDiyalogu(
            yollar.map { it.toString() },
            onYaz = {
                uzerineYazmaOnayi = null
                uretimeGec(model, istek, ekranKapsami) { eksikOnayi = it }
            },
            onVazgec = { uzerineYazmaOnayi = null },
        )
    }
}

/** Eksik bölüm varsa önce onay sorulur, yoksa üretim başlar. */
private fun uretimeGec(model: DefterModeli, istek: DisaAktarmaIstegi, ekranKapsami: CoroutineScope, eksikSor: (DisaAktarmaIstegi) -> Unit) {
    if (model.eksikBolumSayisi > 0) eksikSor(istek)
    else ekranKapsami.launch { model.disaAktar(istek, onceIndir = false) }
}

/** "Dosya var, üzerine yazılsın mı?" sorusu; varsayılan seçim vazgeçmektir. */
@Composable
fun UzerineYazmaDiyalogu(yollar: List<String>, onYaz: () -> Unit, onVazgec: () -> Unit) {
    val baslik = stringResource(Res.string.uzerine_yazma_baslik)
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onVazgec,
        title = { Text(baslik) },
        text = {
            Text(
                stringResource(Res.string.uzerine_yazma_sorusu, yollar.joinToString("\n")),
                Modifier.verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onYaz) { Text(stringResource(Res.string.uzerine_yaz)) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onVazgec) { Text(stringResource(Res.string.vazgec)) } },
        modifier = Modifier.semantics { paneTitle = baslik },
    )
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

/** Kapak seçiminde kullanıcıya gösterilen hata. */
private enum class KapakSecimHatasi { COK_BUYUK, GECERSIZ, KAYDEDILEMEDI }

/**
 * Galeriden (masaüstünde dosyadan) görsel seçtirir, doğrulayıp gömmeye hazır biçime çevirir ve
 * deftere kaydeder. Seçici, okuma ve doğrulama hataları ekrana döner;
 * eski kapak ancak defter yeni adla kaydedildikten sonra silinir.
 * Vazgeçilirse ya da her şey yolundaysa null.
 */
private suspend fun gorselSecVeKaydet(k: UygulamaKapsayici, model: DefterModeli, klasor: okio.Path): KapakSecimHatasi? {
    val bayt = try {
        k.platform.gorselSec() ?: return null
    } catch (e: CancellationException) {
        throw e
    } catch (_: KapakBoyutHatasi) {
        return KapakSecimHatasi.COK_BUYUK
    } catch (_: Exception) {
        return KapakSecimHatasi.GECERSIZ
    }
    val gorsel = withContext(Dispatchers.Default) { KapakDosyasi.dogrula(k.platform.kapakUretici, bayt) }
        ?: return KapakSecimHatasi.GECERSIZ
    val eski = model.defter?.kapak?.ozelDosya
    val ad = KapakDosyasi.degistir(k.fs, klasor, gorsel, eski) { yeni ->
        model.degistir { kapakSeciminiUygula(it.copy(kapak = KapakAyari(KapakTuru.OZEL, yeni)), KapakTuru.OZEL) }
        model.defter?.kapak?.ozelDosya == yeni
    }
    return if (ad == null) KapakSecimHatasi.KAYDEDILEMEDI else null
}

/**
 * Ekranda seçili görünen kapak türü. Kapak türü otomatik ya da özel olsa
 * bile eski bir defterde PDF ve EPUB kapak bayraklarının ikisi de
 * kapalıysa çıktıda kapak yoktur; bu durumda "Kapaksız" seçili görünür.
 * Görseli olmayan özel kapak otomatik sayılır.
 */
internal fun gorunenKapakTuru(defter: Defter): KapakTuru = when {
    defter.kapak.tur == KapakTuru.YOK -> KapakTuru.YOK
    !defter.disaAktarma.pdf.kapak && !defter.disaAktarma.epub.kapak -> KapakTuru.YOK
    defter.kapak.tur == KapakTuru.OZEL && defter.kapak.ozelDosya == null -> KapakTuru.OTOMATIK
    else -> defter.kapak.tur
}

/**
 * Tek kapak seçimini deftere uygular: kapak türü yazılır, PDF ve EPUB kapak
 * bayrakları seçime göre açılır ya da kapanır ki çıktı ekrandaki seçimle
 * tutsun. Özel görsel dosyası saklanır (yeniden seçilince kullanılır).
 */
internal fun kapakSeciminiUygula(defter: Defter, tur: KapakTuru): Defter {
    val dahil = tur != KapakTuru.YOK
    val d = defter.disaAktarma
    return defter.copy(
        kapak = KapakAyari(tur, defter.kapak.ozelDosya),
        disaAktarma = d.copy(pdf = d.pdf.copy(kapak = dahil), epub = d.epub.copy(kapak = dahil)),
    )
}
