package com.vktx71.tefsirdefteri.ui.secim

import com.vktx71.tefsirdefteri.ui.bilesen.buyukYaziMi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import com.vktx71.tefsirdefteri.kaynaklar.kapat
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalDensity
import com.vktx71.tefsirdefteri.ui.tema.Yerlesim
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import com.vktx71.tefsirdefteri.kaynaklar.ayet_sozdizimi_baslik
import com.vktx71.tefsirdefteri.kaynaklar.ayet_sozdizimi_metni
import com.vktx71.tefsirdefteri.kaynaklar.tum_sureleri_sec
import com.vktx71.tefsirdefteri.cekirdek.AyetAyristirici
import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.AyristirmaHatasi
import com.vktx71.tefsirdefteri.cekirdek.AyristirmaSonucu
import com.vktx71.tefsirdefteri.cekirdek.Nuzul
import com.vktx71.tefsirdefteri.cekirdek.Sure
import com.vktx71.tefsirdefteri.cekirdek.Sureler
import com.vktx71.tefsirdefteri.cekirdek.aramaIcinSadelestir
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.aramayi_temizle
import com.vktx71.tefsirdefteri.kaynaklar.ayet_araligi_bas
import com.vktx71.tefsirdefteri.kaynaklar.ayet_araligi_ekle
import com.vktx71.tefsirdefteri.kaynaklar.ayet_araligi_gecersiz
import com.vktx71.tefsirdefteri.kaynaklar.ayet_araligi_son
import com.vktx71.tefsirdefteri.kaynaklar.ayet_no
import com.vktx71.tefsirdefteri.kaynaklar.ayet_secimi_bos
import com.vktx71.tefsirdefteri.kaynaklar.ayristirma_belirsiz
import com.vktx71.tefsirdefteri.kaynaklar.ayristirma_bicim
import com.vktx71.tefsirdefteri.kaynaklar.ayristirma_bos
import com.vktx71.tefsirdefteri.kaynaklar.ayristirma_gecersiz_ayet
import com.vktx71.tefsirdefteri.kaynaklar.ayristirma_sure_yok
import com.vktx71.tefsirdefteri.kaynaklar.ekle
import com.vktx71.tefsirdefteri.kaynaklar.hizli_ayet_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.hizli_ayet_etiketi
import com.vktx71.tefsirdefteri.kaynaklar.medeni
import com.vktx71.tefsirdefteri.kaynaklar.mekki
import com.vktx71.tefsirdefteri.kaynaklar.secili
import com.vktx71.tefsirdefteri.kaynaklar.secili_ayet_sayisi
import com.vktx71.tefsirdefteri.kaynaklar.secimi_temizle
import com.vktx71.tefsirdefteri.kaynaklar.sure_ac_etiketi
import com.vktx71.tefsirdefteri.kaynaklar.sure_ara
import com.vktx71.tefsirdefteri.kaynaklar.sure_bilgisi
import com.vktx71.tefsirdefteri.kaynaklar.sure_secimini_kaldir
import com.vktx71.tefsirdefteri.kaynaklar.sure_secili_sayisi
import com.vktx71.tefsirdefteri.kaynaklar.sureler_basligi
import com.vktx71.tefsirdefteri.kaynaklar.tek_tek_ayet
import com.vktx71.tefsirdefteri.kaynaklar.tum_sureyi_cikar
import com.vktx71.tefsirdefteri.kaynaklar.tum_sureyi_ekle
import com.vktx71.tefsirdefteri.kaynaklar.durum_secili_degil
import com.vktx71.tefsirdefteri.okuma.AyetOzeti
import com.vktx71.tefsirdefteri.ui.bilesen.BolumBasligi
import com.vktx71.tefsirdefteri.ui.bilesen.IpucluDugme
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import org.jetbrains.compose.resources.stringResource

/** Ayrıştırma hatasının kullanıcı metni. */
@Composable
fun ayristirmaHatasiMetni(h: AyristirmaHatasi): String = when (h) {
    AyristirmaHatasi.Bos -> stringResource(Res.string.ayristirma_bos)
    is AyristirmaHatasi.SureBulunamadi -> stringResource(Res.string.ayristirma_sure_yok, h.girdi)
    is AyristirmaHatasi.BelirsizSure -> stringResource(Res.string.ayristirma_belirsiz, h.girdi, h.adaylar.joinToString(", ") { it.gorunenAd })
    is AyristirmaHatasi.GecersizBicim -> stringResource(Res.string.ayristirma_bicim, h.parca)
    is AyristirmaHatasi.GecersizAyet -> stringResource(Res.string.ayristirma_gecersiz_ayet, h.sure.gorunenAd, h.sure.ayetSayisi)
}

/**
 * Ayet seçimi: hızlı arama ("Bakara 255", "2:255", "2:1-5"), sure
 * listesinden tüm sure, aralık ya da tek tek ayet. Seçim sıralı tutulur.
 * Kendi tembel listesidir; kaydırılan bir kabın içine konmaz.
 */
@Composable
fun AyetSecici(secili: List<AyetRef>, degisti: (List<AyetRef>) -> Unit, modifier: Modifier = Modifier) {
    val seciliKume = remember(secili) { secili.toSet() }
    fun ekle(yeni: Collection<AyetRef>) = degisti((seciliKume + yeni).sorted())
    fun cikar(silinen: Collection<AyetRef>) = degisti((seciliKume - silinen.toSet()).sorted())

    var hizli by rememberSaveable { mutableStateOf("") }
    var hizliHata by remember { mutableStateOf<AyristirmaHatasi?>(null) }
    var sureArama by rememberSaveable { mutableStateOf("") }
    var acikSure by rememberSaveable { mutableStateOf<Int?>(null) }

    val sureler = remember(sureArama) {
        val a = sureArama.trim()
        if (a.isEmpty()) Sureler.hepsi
        else a.toIntOrNull()?.let { n -> listOfNotNull(Sureler.bul(n)) }
            ?: aramaIcinSadelestir(a).let { sade ->
                // Arapça arama sadeleştirmede boşalır; o zaman yalnız ad araması geçerli
                Sureler.hepsi.filter { (sade.isNotEmpty() && aramaIcinSadelestir(it.gorunenAd).contains(sade)) || it in Sureler.adlaAra(a) }
            }
    }
    val sureBasina = remember(secili) { secili.groupBy { it.sure } }

    var yardimAcik by remember { mutableStateOf(false) }

    fun hizliEkle() {
        // "?" sözdizimi yardımını açar (Python aralık yardımı; Madde 23)
        if (hizli.trim() == "?") { yardimAcik = true; hizli = ""; return }
        val g = AyetAyristirici.hizliGiris(hizli)
        when (val s = g.sonuc) {
            is AyristirmaSonucu.Basarili -> {
                if (g.cikar) cikar(s.ayetler) else ekle(s.ayetler)
                hizli = ""; hizliHata = null
            }
            is AyristirmaSonucu.Hatali -> hizliHata = s.hata
        }
    }
    if (yardimAcik) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { yardimAcik = false },
            title = { Text(stringResource(Res.string.ayet_sozdizimi_baslik)) },
            text = { Text(stringResource(Res.string.ayet_sozdizimi_metni), Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { yardimAcik = false }) { Text(stringResource(Res.string.kapat)) } },
        )
    }

    LazyColumn(modifier.fillMaxWidth()) {
        item(key = "hizli") {
            Column(Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.s)) {
                val hataMetni = hizliHata?.let { ayristirmaHatasiMetni(it) }
                val alan: @Composable (Modifier) -> Unit = { m ->
                    OutlinedTextField(
                        value = hizli,
                        onValueChange = { hizli = it; hizliHata = null },
                        label = { Text(stringResource(Res.string.hizli_ayet_etiketi)) },
                        supportingText = { Text(hataMetni ?: stringResource(Res.string.hizli_ayet_aciklama)) },
                        isError = hataMetni != null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { hizliEkle() }),
                        trailingIcon = {
                            IpucluDugme(Icons.AutoMirrored.Outlined.HelpOutline, stringResource(Res.string.ayet_sozdizimi_baslik), { yardimAcik = true })
                        },
                        modifier = m,
                    )
                }
                val dugme: @Composable (Modifier) -> Unit = { m ->
                    FilledTonalButton(onClick = ::hizliEkle, enabled = hizli.isNotBlank(), modifier = m) {
                        Text(stringResource(Res.string.ekle))
                    }
                }
                if (buyukYaziMi()) {
                    // Büyük yazıda alan daralıp etiketi kesilmesin diye düğme alta iner
                    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
                        alan(Modifier.fillMaxWidth())
                        dugme(Modifier)
                    }
                } else {
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
                        alan(Modifier.weight(1f))
                        dugme(Modifier.padding(top = MaterialTheme.bosluk.s))
                    }
                }
            }
        }
        item(key = "secim") {
            SecimOzeti(secili, sureBasina, onSureKaldir = { s -> cikar(sureBasina[s].orEmpty()) }, onTemizle = { degisti(emptyList()) })
        }
        item(key = "sureler-baslik") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.weight(1f)) { BolumBasligi(stringResource(Res.string.sureler_basligi)) }
                // 114 surenin tamamı tek dokunuşla (Python "Tümü -> Tümünü Seç")
                androidx.compose.material3.TextButton(
                    onClick = { ekle(AyetAyristirici.tumKuran()) },
                    modifier = Modifier.padding(end = MaterialTheme.bosluk.ekranKenari),
                ) { Text(stringResource(Res.string.tum_sureleri_sec)) }
            }
            OutlinedTextField(
                value = sureArama,
                onValueChange = { sureArama = it },
                label = { Text(stringResource(Res.string.sure_ara)) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = if (sureArama.isNotEmpty()) {
                    { IpucluDugme(Icons.Outlined.Clear, stringResource(Res.string.aramayi_temizle), { sureArama = "" }) }
                } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.bosluk.ekranKenari),
            )
        }
        items(sureler, key = { "sure-${it.no}" }) { s ->
            SureSatiri(
                sure = s,
                seciliSayi = sureBasina[s.no]?.size ?: 0,
                onAc = { acikSure = s.no },
                onTumunuEkle = { ekle(s.ayetler()) },
                onKaldir = { cikar(sureBasina[s.no].orEmpty()) },
            )
        }
    }

    acikSure?.let { no ->
        Sureler.bul(no)?.let { s ->
            SureAyetSayfasi(
                sure = s,
                secili = sureBasina[no].orEmpty().map { it.ayet }.toSet(),
                onEkle = { ayetler -> ekle(ayetler.map { AyetRef(no, it) }) },
                onCikar = { ayetler -> cikar(ayetler.map { AyetRef(no, it) }) },
                onKapat = { acikSure = null },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SecimOzeti(
    secili: List<AyetRef>,
    sureBasina: Map<Int, List<AyetRef>>,
    onSureKaldir: (Int) -> Unit,
    onTemizle: () -> Unit,
) {
    Column(Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.s)) {
        Text(
            if (secili.isEmpty()) stringResource(Res.string.ayet_secimi_bos) else stringResource(Res.string.secili_ayet_sayisi, secili.size),
            style = MaterialTheme.typography.titleSmall,
        )
        if (secili.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
                for ((s, l) in sureBasina.entries.sortedBy { it.key }) {
                    val ozet = AyetOzeti.sureOzeti(s, l.map { it.ayet })
                    val kaldir = stringResource(Res.string.sure_secimini_kaldir, ozet)
                    FilterChip(
                        selected = true,
                        onClick = { onSureKaldir(s) },
                        label = { Text(ozet) },
                        // Çipe dokunmak seçimi kaldırır; TalkBack bunu ikon açıklamasından duyar
                        trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = kaldir) },
                        modifier = Modifier.semantics { customActions = listOf(CustomAccessibilityAction(kaldir) { onSureKaldir(s); true }) },
                    )
                }
            }
            TextButton(onClick = onTemizle) { Text(stringResource(Res.string.secimi_temizle)) }
        }
    }
}

@Composable
private fun SureSatiri(sure: Sure, seciliSayi: Int, onAc: () -> Unit, onTumunuEkle: () -> Unit, onKaldir: () -> Unit) {
    val nuzul = stringResource(if (sure.nuzul == Nuzul.MEKKI) Res.string.mekki else Res.string.medeni)
    val acEtiketi = stringResource(Res.string.sure_ac_etiketi)
    val tumunuEkle = stringResource(Res.string.tum_sureyi_ekle)
    val kaldir = stringResource(Res.string.sure_secimini_kaldir, sure.gorunenAd)
    val durum = if (seciliSayi > 0) stringResource(Res.string.sure_secili_sayisi, seciliSayi) else stringResource(Res.string.durum_secili_degil)
    ListItem(
        headlineContent = { Text("${sure.no}. ${sure.gorunenAd}") },
        supportingContent = { Text(stringResource(Res.string.sure_bilgisi, sure.ayetSayisi, nuzul)) },
        trailingContent = if (seciliSayi > 0) { { Badge { Text(seciliSayi.toString()) } } } else null,
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .clickable(onClickLabel = acEtiketi, onClick = onAc)
            .semantics {
                stateDescription = durum
                customActions = buildList {
                    add(CustomAccessibilityAction(tumunuEkle) { onTumunuEkle(); true })
                    if (seciliSayi > 0) add(CustomAccessibilityAction(kaldir) { onKaldir(); true })
                }
            },
    )
}

/** Tek surenin ayetleri: tüm sure, aralık ve tek tek seçim. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SureAyetSayfasi(
    sure: Sure,
    secili: Set<Int>,
    onEkle: (Collection<Int>) -> Unit,
    onCikar: (Collection<Int>) -> Unit,
    onKapat: () -> Unit,
) {
    val durum = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var bas by rememberSaveable { mutableStateOf("") }
    var son by rememberSaveable { mutableStateOf("") }
    var aralikHata by remember { mutableStateOf(false) }
    val tum = 1..sure.ayetSayisi
    ModalBottomSheet(onDismissRequest = onKapat, sheetState = durum, modifier = Modifier.semantics { paneTitle = sure.gorunenAd }) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = MaterialTheme.bosluk.ekranKenari).padding(bottom = MaterialTheme.bosluk.xl),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.m),
        ) {
            BolumBasligi("${sure.no}. ${sure.gorunenAd}", kenarli = false)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
                FilledTonalButton(onClick = { onEkle(tum.toList()) }) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Text(stringResource(Res.string.tum_sureyi_ekle), Modifier.padding(start = MaterialTheme.bosluk.s))
                }
                if (secili.isNotEmpty()) OutlinedButton(onClick = { onCikar(tum.toList()) }) { Text(stringResource(Res.string.tum_sureyi_cikar)) }
            }
            // Dar pencerede ya da büyük yazıda iki alan ve düğme alt alta dizilir;
            // tek satıra sıkıştırılmış alanlarda etiket ve rakam okunmaz olur
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val yanYana = Yerlesim.sigarMi(maxWidth, Yerlesim.ARALIK_SATIRI_EN_AZ, LocalDensity.current.fontScale)
                val sayi = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
                val alanAyari = if (yanYana) Modifier else Modifier.fillMaxWidth()
                val basAlani: @Composable (Modifier) -> Unit = { m ->
                    OutlinedTextField(bas, { bas = it.filter(Char::isDigit); aralikHata = false }, label = { Text(stringResource(Res.string.ayet_araligi_bas)) }, singleLine = true, keyboardOptions = sayi, isError = aralikHata, modifier = m.then(alanAyari))
                }
                val sonAlani: @Composable (Modifier) -> Unit = { m ->
                    OutlinedTextField(son, { son = it.filter(Char::isDigit); aralikHata = false }, label = { Text(stringResource(Res.string.ayet_araligi_son)) }, singleLine = true, keyboardOptions = sayi, isError = aralikHata, modifier = m.then(alanAyari))
                }
                val ekleDugmesi: @Composable (Modifier) -> Unit = { m ->
                    FilledTonalButton(
                        onClick = {
                            val b = bas.toIntOrNull()
                            val s = son.toIntOrNull() ?: b
                            if (b == null || s == null || b < 1 || s > sure.ayetSayisi || b > s) aralikHata = true
                            else { onEkle((b..s).toList()); bas = ""; son = "" }
                        },
                        enabled = bas.isNotBlank(),
                        modifier = m,
                    ) { Text(stringResource(Res.string.ayet_araligi_ekle)) }
                }
                if (yanYana) {
                    Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s), verticalAlignment = Alignment.Top) {
                        basAlani(Modifier.weight(1f))
                        sonAlani(Modifier.weight(1f))
                        ekleDugmesi(Modifier.padding(top = MaterialTheme.bosluk.s))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
                        basAlani(Modifier)
                        sonAlani(Modifier)
                        ekleDugmesi(Modifier)
                    }
                }
            }
            if (aralikHata) Text(stringResource(Res.string.ayet_araligi_gecersiz, sure.ayetSayisi), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            BolumBasligi(stringResource(Res.string.tek_tek_ayet), kenarli = false)
            val seciliEtiketi = stringResource(Res.string.secili)
            val degilEtiketi = stringResource(Res.string.durum_secili_degil)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
                for (a in tum) {
                    val s = a in secili
                    val ad = stringResource(Res.string.ayet_no, sure.gorunenAd, a)
                    FilterChip(
                        selected = s,
                        onClick = { if (s) onCikar(listOf(a)) else onEkle(listOf(a)) },
                        label = { Text(a.toString()) },
                        modifier = Modifier.semantics {
                            contentDescription = ad
                            stateDescription = if (s) seciliEtiketi else degilEtiketi
                        },
                    )
                }
            }
        }
    }
}
