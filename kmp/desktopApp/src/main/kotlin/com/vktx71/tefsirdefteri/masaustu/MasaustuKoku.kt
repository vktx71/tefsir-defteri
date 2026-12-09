package com.vktx71.tefsirdefteri.masaustu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.ms_kapanis_kayit_hatasi_baslik
import com.vktx71.tefsirdefteri.kaynaklar.ms_kapanis_kayit_hatasi_metni
import com.vktx71.tefsirdefteri.kaynaklar.defterlere_don
import com.vktx71.tefsirdefteri.kaynaklar.kaynaklar_hazirlaniyor
import com.vktx71.tefsirdefteri.kaynaklar.ms_defter_ac
import com.vktx71.tefsirdefteri.kaynaklar.ms_hakkinda
import com.vktx71.tefsirdefteri.kaynaklar.ms_hakkinda_metni
import com.vktx71.tefsirdefteri.kaynaklar.ms_kapat
import com.vktx71.tefsirdefteri.kaynaklar.ms_kisayol_listesi
import com.vktx71.tefsirdefteri.kaynaklar.ms_kisayollar
import com.vktx71.tefsirdefteri.kaynaklar.sekme_ayarlar
import com.vktx71.tefsirdefteri.kaynaklar.yeni_defter
import com.vktx71.tefsirdefteri.kaynaklar.ms_cikis_onay_baslik
import com.vktx71.tefsirdefteri.kaynaklar.ms_cikis_onay_metni
import com.vktx71.tefsirdefteri.kaynaklar.ms_yine_de_cik
import com.vktx71.tefsirdefteri.kaynaklar.vazgec
import com.vktx71.tefsirdefteri.ui.DilSaglayici
import com.vktx71.tefsirdefteri.ui.GirisSekmesi
import com.vktx71.tefsirdefteri.ui.bilesen.HataGorunumu
import com.vktx71.tefsirdefteri.ui.bilesen.IpucluDugme
import com.vktx71.tefsirdefteri.ui.bilesen.YukleniyorGorunumu
import com.vktx71.tefsirdefteri.ui.giris.AyarlarSekmesi
import com.vktx71.tefsirdefteri.ui.giris.DefterlerSekmesiRotasi
import com.vktx71.tefsirdefteri.ui.giris.HizliBelgeSekmesi
import com.vktx71.tefsirdefteri.ui.sihirbaz.SihirbazRotasi
import com.vktx71.tefsirdefteri.ui.tema.LocalPencere
import com.vktx71.tefsirdefteri.ui.tema.LocalYatayPencere
import com.vktx71.tefsirdefteri.ui.tema.PencereSinifi
import com.vktx71.tefsirdefteri.ui.tema.UygulamaTemasi
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import com.vktx71.tefsirdefteri.uygulama.HazirlikDurumu
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import okio.Path
import org.jetbrains.compose.resources.stringResource

/** Masaüstü gezinme yığınının durakları. */
sealed interface MasaustuRota {
    data class Giris(val sekme: GirisSekmesi = GirisSekmesi.DEFTERLER) : MasaustuRota
    data object Sihirbaz : MasaustuRota
    data class Defter(val yol: Path, val eksikleriIndir: Boolean = false) : MasaustuRota
    data object Ayarlar : MasaustuRota
}

/** Gezinme yığını; saf işlemler birim testle sınanır. */
object Gezinme {
    fun git(y: List<MasaustuRota>, r: MasaustuRota): List<MasaustuRota> =
        if (y.lastOrNull() == r) y else y + r

    /**
     * Dosya > Son Defterler: açık defterden başkasına geçilir; yığında
     * karşılamanın üstünde yalnız yeni defter kalır (geri dönüş listeye).
     */
    fun defterDegistir(y: List<MasaustuRota>, yol: Path): List<MasaustuRota> {
        val hedef = MasaustuRota.Defter(yol)
        if (y.lastOrNull() == hedef) return y
        return y.takeWhile { it is MasaustuRota.Giris }.ifEmpty { listOf(MasaustuRota.Giris()) } + hedef
    }

    fun geri(y: List<MasaustuRota>): List<MasaustuRota> = if (y.size > 1) y.dropLast(1) else y

    /** Sihirbaz yığından çıkar; geri dönüş deftere değil listeye olur. */
    fun sihirbazdanDeftere(y: List<MasaustuRota>, yol: Path, indir: Boolean): List<MasaustuRota> =
        y.filterNot { it == MasaustuRota.Sihirbaz } + MasaustuRota.Defter(yol, indir)
}

/**
 * Masaüstü kökü: ortak tema ve dil, kaynak hazırlığı, gezinme yığını.
 * Python sürümündeki gibi karşılama ekranı ve defter çalışma ekranı.
 */
@Composable
fun MasaustuKoku(
    k: UygulamaKapsayici,
    y: KomutYonlendirici,
    ilkDefter: Path? = null,
    ustCubuk: @Composable () -> Unit = {},
) {
    val a = k.ayarlar
    // Yığın dil sağlayıcısının üstünde tutulur: dil değişince ağaç yeniden kurulur
    // (key(dil)), ama açık ekran (ör. Ayarlar) yerinde kalır
    val yigin = remember {
        mutableStateOf(listOfNotNull(MasaustuRota.Giris(), ilkDefter?.let { MasaustuRota.Defter(it) }))
    }
    UygulamaTemasi(secim = a.tema, dinamikRenk = false, yuksekKontrast = a.yuksekKontrast, genisEkran = true) {
        DilSaglayici(a.dil) {
            // Sağ tık menüsü koyu temada koyu açılır (Madde 35)
            val koyuMenu = androidx.compose.material3.MaterialTheme.colorScheme.surface.let { (it.red + it.green + it.blue) / 3f < 0.5f }
            CompositionLocalProvider(
                LocalPencere provides PencereSinifi.GENIS,
                LocalYatayPencere provides true,
                androidx.compose.foundation.LocalContextMenuRepresentation provides
                    if (koyuMenu) androidx.compose.foundation.DarkDefaultContextMenuRepresentation
                    else androidx.compose.foundation.LightDefaultContextMenuRepresentation,
            ) {
                Surface(Modifier.fillMaxSize()) {
                    androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
                        ustCubuk()
                        androidx.compose.foundation.layout.Box(Modifier.weight(1f).fillMaxSize()) {
                            when (val h = k.hazirlik) {
                                HazirlikDurumu.Yukleniyor -> YukleniyorGorunumu(stringResource(Res.string.kaynaklar_hazirlaniyor))
                                is HazirlikDurumu.Hata -> HataGorunumu(h.mesaj, k::hazirla)
                                HazirlikDurumu.Hazir -> {
                                    MasaustuGezinme(k, y, yigin)
                                    com.vktx71.tefsirdefteri.ui.bilesen.YerelKaynakUyarisi(k)
                                }
                            }
                        }
                    }
                    YardimPencereleri(k, y)
                }
            }
        }
    }
}

@Composable
private fun MasaustuGezinme(k: UygulamaKapsayici, y: KomutYonlendirici, yiginDurumu: androidx.compose.runtime.MutableState<List<MasaustuRota>>) {
    var yigin by yiginDurumu
    // Defter oturumları yığınla yaşar; üstüne Ayarlar ya da sihirbaz açılınca işler sürer
    val oturumlar = remember(k) { DefterOturumlari { DefterOturumu(k, it) } }
    val kapanisKapsami = rememberCoroutineScope()
    LaunchedEffect(yigin) {
        for (o in oturumlar.ayikla(yigin)) {
            // Kapanan defterin son düzeni yazılır, sonra işleri durur
            kapanisKapsami.launch {
                runCatching { o.kaydet() }
                o.kapat()
            }
        }
    }
    DisposableEffect(oturumlar) {
        y.surenIsVar = { oturumlar.isVar(k) }
        y.kapanisKaydi = { oturumlar.hepsiniKaydet() }
        onDispose {
            y.surenIsVar = { false }
            y.kapanisKaydi = { emptyList() }
            oturumlar.ayikla(emptyList()).forEach { it.kapat() }
        }
    }
    val acmaKapsami = rememberCoroutineScope()
    val acmaBasligi = stringResource(Res.string.ms_defter_ac)
    // Dosya > Defter aç (Ctrl+O): herhangi bir klasördeki .tdp (Python'dan kalan defterler dahil) yerinde açılır
    val disaridanAc: () -> Unit = {
        acmaKapsami.launch {
            val yol = k.platform.defterDosyasiSec(acmaBasligi) ?: return@launch
            k.disDefterEkle(yol)
            yigin = Gezinme.git(yigin, MasaustuRota.Defter(yol))
        }
    }
    val ust = yigin.last()
    SideEffect {
        y.defterAcik = ust is MasaustuRota.Defter
        if (ust !is MasaustuRota.Giris || ust.sekme != GirisSekmesi.DEFTERLER) y.defterlerBos = false
        if (ust !is MasaustuRota.Defter) y.baslik = "Tefsir Defteri"
    }
    y.gezinme = { komut ->
        when (komut) {
            Komut.YENI_DEFTER -> { yigin = Gezinme.git(yigin, MasaustuRota.Sihirbaz); true }
            Komut.DEFTER_AC -> { disaridanAc(); true }
            Komut.AYARLAR -> { yigin = Gezinme.git(yigin, MasaustuRota.Ayarlar); true }
            Komut.DEFTERI_KAPAT -> if (yigin.last() is MasaustuRota.Defter) { yigin = Gezinme.geri(yigin); true } else false
            Komut.GERI -> if (yigin.last() is MasaustuRota.Ayarlar) { yigin = Gezinme.geri(yigin); true } else false
            else -> false
        }
    }
    y.defterAcIslevi = { yol ->
        k.disDefterEkle(yol)
        yigin = Gezinme.defterDegistir(yigin, yol)
    }
    val geri = { yigin = Gezinme.geri(yigin) }
    when (ust) {
        is MasaustuRota.Giris -> KarsilamaEkrani(
            k,
            sekme = ust.sekme,
            onSekme = { s -> yigin = yigin.dropLast(1) + MasaustuRota.Giris(s) },
            onDefterAc = { yigin = Gezinme.git(yigin, MasaustuRota.Defter(it)) },
            onYeniDefter = { yigin = Gezinme.git(yigin, MasaustuRota.Sihirbaz) },
            onDisaridanAc = disaridanAc,
            onBosDurum = { y.defterlerBos = it },
        )
        MasaustuRota.Sihirbaz -> SihirbazRotasi(
            k,
            onKapat = geri,
            onDefterAc = { yol, indir -> yigin = Gezinme.sihirbazdanDeftere(yigin, yol, indir) },
        )
        // Anahtar defter yoludur: iki defter arasında geçişte ekran durumu karışmaz
        is MasaustuRota.Defter -> key(ust.yol) {
            MasaustuDefterRotasi(k, y, oturumlar.al(ust.yol), ust.eksikleriIndir, onKapat = geri)
        }
        MasaustuRota.Ayarlar -> AyarlarSekmesi(k, onGeri = geri)
    }
}

/**
 * Karşılama: solda gezinme rayı (Defterler, Hızlı Belge, Ayarlar) ve
 * yeni defter düğmesi; sağda seçilen bölüm. Defter kartları ortak
 * bileşenden gelir.
 */
@Composable
private fun KarsilamaEkrani(
    k: UygulamaKapsayici,
    sekme: GirisSekmesi,
    onSekme: (GirisSekmesi) -> Unit,
    onDefterAc: (Path) -> Unit,
    onYeniDefter: () -> Unit,
    onDisaridanAc: () -> Unit,
    onBosDurum: (Boolean) -> Unit = {},
) {
    Row(Modifier.fillMaxSize()) {
        NavigationRail(
            header = {
                // Defterler sekmesinin kendi "Yeni defter" düğmesi (ya da boş durumdaki tek ana düğmesi) vardır;
                // raydaki düğme yalnız öteki sekmelerde görünür ki aynı düğme ekranda tekrarlanmasın
                if (sekme != GirisSekmesi.DEFTERLER) {
                    ExtendedFloatingActionButton(
                        onClick = onYeniDefter,
                        icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                        text = { Text(stringResource(Res.string.yeni_defter)) },
                        modifier = Modifier.padding(MaterialTheme.bosluk.s),
                    )
                }
            },
            modifier = Modifier.fillMaxHeight(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
                for (s in GirisSekmesi.entries) {
                    NavigationRailItem(
                        selected = sekme == s,
                        onClick = { onSekme(s) },
                        icon = { Icon(s.ikon, contentDescription = null) },
                        label = { Text(stringResource(s.ad)) },
                        alwaysShowLabel = true,
                    )
                }
            }
        }
        VerticalDivider()
        Box(Modifier.weight(1f).fillMaxSize()) {
            when (sekme) {
                GirisSekmesi.DEFTERLER -> DefterlerSekmesiRotasi(k, onDefterAc, onYeniDefter, onDisaridanAc = onDisaridanAc, onBosDurum = onBosDurum)
                GirisSekmesi.HIZLI_BELGE -> HizliBelgeSekmesi(k)
                GirisSekmesi.AYARLAR -> AyarlarSekmesi(k)
            }
        }
    }
}

@Composable
private fun YardimPencereleri(k: UygulamaKapsayici, y: KomutYonlendirici) {
    if (y.kisayollarAcik) {
        AlertDialog(
            onDismissRequest = { y.kisayollarAcik = false },
            icon = { Icon(Icons.Outlined.Keyboard, contentDescription = null) },
            title = { Text(stringResource(Res.string.ms_kisayollar)) },
            text = {
                Text(
                    stringResource(Res.string.ms_kisayol_listesi),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = { TextButton(onClick = { y.kisayollarAcik = false }) { Text(stringResource(Res.string.ms_kapat)) } },
        )
    }
    if (y.hakkindaAcik) {
        AlertDialog(
            onDismissRequest = { y.hakkindaAcik = false },
            title = { Text(stringResource(Res.string.ms_hakkinda)) },
            text = { Text(stringResource(Res.string.ms_hakkinda_metni, k.platform.surum)) },
            confirmButton = { TextButton(onClick = { y.hakkindaAcik = false }) { Text(stringResource(Res.string.ms_kapat)) } },
        )
    }
    // Güncelleyici: açılışta sessiz denetim, Yardım menüsünden elle denetim; kurucu başlayınca uygulama kapanır
    val gm = k.guncelleme
    y.guncellemeDenetle = if (gm.denetlenebilir) gm::elleDenetle else null
    LaunchedEffect(Unit) { gm.acilistaDenetle() }
    LaunchedEffect(gm.durum) { if (gm.durum is com.vktx71.tefsirdefteri.ui.giris.GuncellemeDurumu.KurucuBasladi) y.cikisYap() }
    com.vktx71.tefsirdefteri.ui.giris.GuncellemePenceresi(gm)
    if (y.cikisOnayiAcik) {
        // İndirme ya da dışa aktarma sürerken çıkış: iş yarıda kalır, inenler önbellekte durur
        AlertDialog(
            onDismissRequest = { y.cikisOnayiAcik = false },
            title = { Text(stringResource(Res.string.ms_cikis_onay_baslik)) },
            text = { Text(stringResource(Res.string.ms_cikis_onay_metni), Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = y::cikisiOnayla) { Text(stringResource(Res.string.ms_yine_de_cik)) } },
            dismissButton = { TextButton(onClick = { y.cikisOnayiAcik = false }) { Text(stringResource(Res.string.vazgec)) } },
        )
    }
    if (y.kapanisHatalari.isNotEmpty()) {
        // Kapanıştaki son kayıt başarısız: kullanıcı ya vazgeçip kaydı yeniden dener ya da yine de çıkar
        AlertDialog(
            onDismissRequest = { y.kapanisHatalari = emptyList() },
            title = { Text(stringResource(Res.string.ms_kapanis_kayit_hatasi_baslik)) },
            text = {
                Text(
                    stringResource(Res.string.ms_kapanis_kayit_hatasi_metni, y.kapanisHatalari.joinToString("\n")),
                    Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = { TextButton(onClick = { y.kapanisHatalari = emptyList(); y.zorlaCik() }) { Text(stringResource(Res.string.ms_yine_de_cik)) } },
            dismissButton = { TextButton(onClick = { y.kapanisHatalari = emptyList() }) { Text(stringResource(Res.string.vazgec)) } },
        )
    }
}
