package com.vktx71.tefsirdefteri.ui.giris

import com.vktx71.tefsirdefteri.ui.uretVeOzetle
import com.vktx71.tefsirdefteri.ui.TaslakModeli
import com.vktx71.tefsirdefteri.ui.rememberTaslakModeli
import com.vktx71.tefsirdefteri.ui.ayetlerMetni
import com.vktx71.tefsirdefteri.ui.ayetlerCoz
import com.vktx71.tefsirdefteri.ui.listeMetni
import com.vktx71.tefsirdefteri.ui.listeCoz
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeKutugu
import com.vktx71.tefsirdefteri.ui.bilesen.KutukSekmesi
import com.vktx71.tefsirdefteri.ui.bilesen.kutukSekmeAdi
import com.vktx71.tefsirdefteri.ui.bilesen.SatirMetni
import com.vktx71.tefsirdefteri.ui.bilesen.sebepMetni
import com.vktx71.tefsirdefteri.ui.bilesen.etiket
import com.vktx71.tefsirdefteri.uygulama.cakismayanDosyaAdi
import com.vktx71.tefsirdefteri.kaynaklar.hizli_belge_aciklama_alani
import com.vktx71.tefsirdefteri.kaynaklar.hizli_belge_kayit_yeri
import com.vktx71.tefsirdefteri.kaynaklar.hizli_belge_kayit_yeri_sec
import com.vktx71.tefsirdefteri.kaynaklar.hizli_belge_bulunamayan
import com.vktx71.tefsirdefteri.kaynaklar.gozat
import com.vktx71.tefsirdefteri.kaynaklar.klasor_varsayilana_don
import com.vktx71.tefsirdefteri.kaynaklar.kutuk_bos
import com.vktx71.tefsirdefteri.kaynaklar.kutuk_daha_fazla
import com.vktx71.tefsirdefteri.kaynaklar.tam_yonlendirmeleri_atla
import com.vktx71.tefsirdefteri.kaynaklar.tam_yonlendirmeleri_atla_aciklama
import okio.Path.Companion.toPath
import kotlinx.coroutines.launch
import okio.FileSystem
import okio.Path
import com.vktx71.tefsirdefteri.kaynaklar.yeniden_dene
import com.vktx71.tefsirdefteri.kaynaklar.eksiklerle_uret
import com.vktx71.tefsirdefteri.kaynaklar.hizli_belge_indirilemedi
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
/**
 * Hızlı Belge taslağı. Kapsayıcıda yaşar: alt sekme değişince ya da
 * etkinlik yeniden kurulunca seçimler kaybolmaz; süreç geri gelince
 * küçük taslaktan yüklenir.
 */
class HizliBelgeModeli(k: UygulamaKapsayici) : TaslakModeli {
    var adim by mutableIntStateOf(0)
    var ad by mutableStateOf("")
    /** Kapak ve başlık sayfasında görünen açıklama (Python Hızlı Belge açıklama kutusu). */
    var aciklama by mutableStateOf("")
    /** Masaüstünde kullanıcının seçtiği kayıt klasörü; null ise Hizli-Belgeler. */
    var kayitYeri by mutableStateOf<String?>(null)
    var ayetler by mutableStateOf<List<AyetRef>>(emptyList())
    /** Sabitlenen tefsirler baştan seçili gelir (Python tafsir_pin_list, Madde 22). */
    private val sabitSecim: () -> List<String> = { k.ayarlar.sabitTefsirler.filter { k.kaynaklar.katalog.tefsir(it) != null } }
    var tefsirler by mutableStateOf<List<String>>(runCatching { sabitSecim() }.getOrDefault(emptyList()))
    var bicimler by mutableStateOf<Set<DisaAktarmaBicimi>>(k.ayarlar.varsayilanBicimler)
    var gruplama by mutableStateOf<Gruplama>(k.ayarlar.varsayilanGruplama)
    var pdfTema by mutableStateOf<PdfTema>(k.ayarlar.pdfTema)
    /** Yalnız başka ayete yönlendiren bölümler kitaba alınmasın. */
    var tamYonlendirmeAtla by mutableStateOf(true)

    /** Son üretimde indirilemeyen bölüm sayısı; "yeniden dene" ve "eksiklerle üret" seçeneği gösterilir. */
    var indirilemeyen by mutableStateOf<Int?>(null)

    /** Son üretimde kaynakta bulunamayan bölüm sayısı; üretim durup liste gösterilir. */
    var bulunamayan by mutableStateOf<Int?>(null)

    /** İndirme aşamasının canlı üç sekmeli kütüğü (Python DownloadLogTabs). */
    val kutuk = IndirmeKutugu()

    fun sifirla() {
        adim = 0; ad = ""; aciklama = ""; ayetler = emptyList(); tefsirler = runCatching { sabitSecim() }.getOrDefault(emptyList())
        indirilemeyen = null; bulunamayan = null; kutuk.sifirla()
    }

    override fun taslak(): List<String> = listOf(
        adim.toString(), ad, ayetlerMetni(ayetler), listeMetni(tefsirler),
        listeMetni(bicimler.map { it.name }), gruplama.name, pdfTema.name, aciklama, kayitYeri.orEmpty(), tamYonlendirmeAtla.toString(),
    )

    override fun geriYukle(taslak: List<String>) {
        if (taslak.size < 7) return
        adim = taslak[0].toIntOrNull()?.coerceIn(0, 2) ?: 0
        ad = taslak[1]
        ayetler = ayetlerCoz(taslak[2])
        tefsirler = listeCoz(taslak[3])
        listeCoz(taslak[4]).mapNotNull { b -> DisaAktarmaBicimi.entries.firstOrNull { it.name == b } }.toSet().takeIf { it.isNotEmpty() }?.let { bicimler = it }
        Gruplama.entries.firstOrNull { it.name == taslak[5] }?.let { gruplama = it }
        PdfTema.entries.firstOrNull { it.name == taslak[6] }?.let { pdfTema = it }
        aciklama = taslak.getOrNull(7).orEmpty()
        kayitYeri = taslak.getOrNull(8)?.takeIf { it.isNotBlank() }
        taslak.getOrNull(9)?.let { tamYonlendirmeAtla = it != "false" }
    }
}

private const val HIZLI_BELGE_MODELI = "hizli-belge"

/** Hızlı Belge'de bazı bölümler indirilemedi; kitap sessizce eksik üretilmez. */
private class EksikIndirmeHatasi(val sayi: Int, mesaj: String) : Exception(mesaj)

/**
 * Hızlı Belge: defter açmadan ayet, tefsir ve biçim seçip kitap üretir.
 * Eksik tefsirler önce indirilir; çıktı defter klasöründeki
 * Hizli-Belgeler klasörüne yazılır. Üretim arka planda sürer.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HizliBelgeSekmesi(k: UygulamaKapsayici) {
    val m = rememberTaslakModeli(k, HIZLI_BELGE_MODELI) { HizliBelgeModeli(k) }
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
                            onClick = { hizliBelgeUret(k, m, m.ad.trim().ifBlank { onerilenAd }, eksiklerleDevam = false) },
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
                1 -> IcerikSutunu { TefsirSecici(k.kaynaklar.katalog, m.tefsirler, { m.tefsirler = it }, sabitler = k.ayarlar.sabitTefsirler, sabitlemeDegistir = k::tefsirSabitlemeDegistir, siralanabilir = true) }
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
                            val eksik = m.indirilemeyen
                            if (uretim is UretimDurumu.Hata && (eksik != null || m.bulunamayan != null)) {
                                // İndirilemeyen bölüm var: yeniden dene ya da bilerek eksik üret
                                FlowRow(
                                    Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari),
                                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s),
                                ) {
                                    if ((eksik ?: 0) > 0) {
                                        Button(onClick = { hizliBelgeUret(k, m, m.ad.trim().ifBlank { onerilenAd }, eksiklerleDevam = false) }) {
                                            Text(stringResource(Res.string.yeniden_dene))
                                        }
                                    }
                                    OutlinedButton(onClick = { hizliBelgeUret(k, m, m.ad.trim().ifBlank { onerilenAd }, eksiklerleDevam = true) }) {
                                        Text(stringResource(Res.string.eksiklerle_uret))
                                    }
                                }
                            }
                            // İndirilen, kaynakta bulunamayan ve hata alan bölümler tek tek
                            if (m.kutuk.indirilenler.isNotEmpty() || m.kutuk.sorunVar) HizliBelgeKutugu(m.kutuk)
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
                        OutlinedTextField(
                            m.aciklama, { m.aciklama = it }, label = { Text(stringResource(Res.string.hizli_belge_aciklama_alani)) },
                            minLines = 2, maxLines = 4,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.bosluk.ekranKenari),
                        )
                        if (k.platform.klasorSecilebilir) KayitYeriSecimi(k, m)
                        DisaAktarmaSecenekleri(m.bicimler, { m.bicimler = it }, m.gruplama, { m.gruplama = it }, m.pdfTema, { m.pdfTema = it })
                        com.vktx71.tefsirdefteri.ui.bilesen.IsaretSatiri(
                            stringResource(Res.string.tam_yonlendirmeleri_atla), m.tamYonlendirmeAtla, { m.tamYonlendirmeAtla = it },
                            aciklama = stringResource(Res.string.tam_yonlendirmeleri_atla_aciklama),
                        )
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

/**
 * İndirme yarı, dışa aktarma yarı ilerleme sayılır. İndirilemeyen bölüm
 * varsa ve [eksiklerleDevam] kapalıysa üretim durur, kullanıcıya sorulur.
 * Çıktı her üretimde yeni bir klasöre yazılır: aynı ya da aynı ada
 * indirgenen başlıklar önceki belgelerin üzerine yazmaz. Kullanıcının
 * özgün başlığı belgenin meta verisinde (kitap adı) korunur.
 */
private fun hizliBelgeUret(k: UygulamaKapsayici, m: HizliBelgeModeli, ad: String, eksiklerleDevam: Boolean) {
    val defter = Defter(ad = ad, aciklama = m.aciklama.trim(), gruplama = m.gruplama).ayetEkle(m.ayetler).tefsirEkle(m.tefsirler)
    val istek = DisaAktarmaIstegi(
        m.bicimler, m.gruplama, m.pdfTema, KapakAyari(),
        tamYonlendirmeleriAtla = m.tamYonlendirmeAtla, yonlendirmeKelimeleri = k.ayarlar.yonlendirmeKelimeleri,
    )
    val kayitYeri = m.kayitYeri?.takeIf { k.platform.klasorSecilebilir }?.toPath()
    m.indirilemeyen = null
    m.bulunamayan = null
    m.kutuk.sifirla()
    k.uretimBaslat(
        anahtar = HIZLI_BELGE_ANAHTARI,
        bildirim = { d -> getString(Res.string.bildirim_basligi, ad) to getString(Res.string.bildirim_metni, d.size) },
        hataMetni = ::hataMetni,
        herZamanBildir = true,
    ) { ilerleme ->
        val liste = k.kaynaklar.indirmeListesi(defter.ayetler, defter.tefsirler)
        val ozet = withContext(Dispatchers.IO) {
            k.kaynaklar.indirmeYoneticisi.indir(
                liste,
                { i -> ilerleme(0.5f * (i.toplam - i.kalan) / i.toplam.coerceAtLeast(1)) },
                { oge, sonuc -> m.kutuk.ekle(oge, sonuc) },
            )
        }
        // Önbellekteki "kaynakta yok" işaretçileri öğe sonucu olarak gelmez; kütüğe sonradan eklenir
        m.kutuk.ozettenTamamla(ozet)
        if ((ozet.hataAlan > 0 || ozet.bulunamayan > 0) && !eksiklerleDevam) {
            // Tek bir sorunlu öğede bile durulur; kullanıcı listeyi görüp karar verir (Python)
            m.indirilemeyen = ozet.hataAlan.takeIf { it > 0 }
            m.bulunamayan = ozet.bulunamayan.takeIf { it > 0 }
            val mesaj = if (ozet.hataAlan > 0) getString(Res.string.hizli_belge_indirilemedi, ozet.hataAlan, liste.size)
            else getString(Res.string.hizli_belge_bulunamayan, ozet.bulunamayan, liste.size)
            throw EksikIndirmeHatasi(ozet.hataAlan, mesaj)
        }
        // Yazma depolama kilidi altında: taşıma sürüyorsa bitince güncel köke yazılır.
        // Eksik ve kaynakta olmayan bölümler sonuç kartında sayılarıyla yazar.
        if (kayitYeri != null) {
            // Seçilen klasöre doğrudan; var olan dosyaların üzerine yazılmaz ("ad-1", "ad-2"…)
            k.ciktiKlasoruIzinle(kayitYeri)
            val adli = withContext(Dispatchers.IO) {
                k.fs.createDirectories(kayitYeri)
                istek.copy(dosyaAdi = cakismayanDosyaAdi(k.fs, defter, kayitYeri, istek))
            }
            k.uretVeOzetle(defter, kayitYeri, null, adli) { ilerleme(0.5f + it / 2) }
        } else {
            k.depolamada {
                val cikis = benzersizKlasor(k.fs, k.hizliBelgeKlasoru, DosyaAdi.guvenli(ad, "hizli-belge"))
                k.uretVeOzetle(defter, cikis, null, istek) { ilerleme(0.5f + it / 2) }
            }
        }
    }
}

/**
 * [kok] altında [ad] klasörü varsa "-2", "-3" ekiyle ilk boş adı seçip
 * oluşturur. Depolama kilidi altında çağrılır; Hızlı Belge üretimi tek
 * anahtarla sıralı olduğundan iki üretim aynı adı seçmez.
 */
internal fun benzersizKlasor(fs: FileSystem, kok: Path, ad: String): Path {
    var n = 1
    while (true) {
        val aday = kok / (if (n == 1) ad else "$ad-$n")
        if (!fs.exists(aday)) {
            fs.createDirectories(aday)
            return aday
        }
        n++
    }
}

/** Masaüstü: Hızlı Belge'nin kaydedileceği klasör (Python "Kayıt Yeri" ve "Gözat"). */
@Composable
private fun KayitYeriSecimi(k: UygulamaKapsayici, m: HizliBelgeModeli) {
    val kapsam = androidx.compose.runtime.rememberCoroutineScope()
    val secBasligi = stringResource(Res.string.hizli_belge_kayit_yeri_sec)
    Column(
        Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.xs),
    ) {
        Text(stringResource(Res.string.hizli_belge_kayit_yeri), style = MaterialTheme.typography.labelLarge, modifier = Modifier.semantics { heading() })
        Text(
            m.kayitYeri ?: k.hizliBelgeKlasoru.toString(),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
            OutlinedButton(onClick = { kapsam.launch { k.platform.klasorSec(secBasligi)?.let { m.kayitYeri = it.toString() } } }) {
                Text(stringResource(Res.string.gozat))
            }
            if (m.kayitYeri != null) {
                androidx.compose.material3.TextButton(onClick = { m.kayitYeri = null }) { Text(stringResource(Res.string.klasor_varsayilana_don)) }
            }
        }
    }
}

/** Hızlı Belge indirme aşamasının üç sekmeli kütüğü; kaydırılan sütunun içinde yer alır. */
@Composable
private fun HizliBelgeKutugu(kutuk: IndirmeKutugu) {
    var sekme by remember { mutableStateOf(kutuk.acilacakSekme()) }
    val sorun = kutuk.sorunVar
    androidx.compose.runtime.LaunchedEffect(sorun) { if (sorun) sekme = kutuk.acilacakSekme() }
    Column(Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari)) {
        androidx.compose.material3.PrimaryTabRow(selectedTabIndex = sekme.ordinal) {
            for (s in KutukSekmesi.entries) {
                androidx.compose.material3.Tab(selected = s == sekme, onClick = { sekme = s }, text = { Text(kutukSekmeAdi(s, kutuk.sayi(s))) })
            }
        }
        val satirlar: List<Pair<String, String?>> = when (sekme) {
            KutukSekmesi.INDIRILENLER -> kutuk.indirilenler.map { it.etiket() to null }
            KutukSekmesi.BULUNAMAYANLAR -> kutuk.bulunamayanlar.map { it.oge.etiket() to sebepMetni(it.sebep) }
            KutukSekmesi.HATALAR -> kutuk.hatalar.map { it.oge.etiket() to sebepMetni(it.sebep) }
        }
        if (satirlar.isEmpty()) {
            Text(stringResource(Res.string.kutuk_bos), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = MaterialTheme.bosluk.s))
        } else {
            // Çok uzun listede ekran donmasın: ilk 300 satır, kalanın sayısı
            for ((baslik, aciklama) in satirlar.take(EN_COK_KUTUK_SATIRI)) SatirMetni(baslik, aciklama)
            if (satirlar.size > EN_COK_KUTUK_SATIRI) {
                Text(stringResource(Res.string.kutuk_daha_fazla, satirlar.size - EN_COK_KUTUK_SATIRI), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private const val EN_COK_KUTUK_SATIRI = 300
