package com.vktx71.tefsirdefteri.ui.secim

import androidx.compose.ui.semantics.customActions
import com.vktx71.tefsirdefteri.kaynaklar.*
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.ui.semantics.stateDescription
import com.vktx71.tefsirdefteri.kaynaklar.dil_ps
import com.vktx71.tefsirdefteri.kaynaklar.sabitlenen_tefsirler
import com.vktx71.tefsirdefteri.kaynaklar.secim_sirasi_basligi
import com.vktx71.tefsirdefteri.kaynaklar.tefsir_yukari
import com.vktx71.tefsirdefteri.kaynaklar.tefsir_asagi
import com.vktx71.tefsirdefteri.kaynaklar.tefsir_sira_durumu
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.vktx71.tefsirdefteri.cekirdek.aramaIcinSadelestir
import com.vktx71.tefsirdefteri.kaynak.KaynakKatalogu
import com.vktx71.tefsirdefteri.kaynak.TefsirTanimi
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.aramayi_temizle
import com.vktx71.tefsirdefteri.kaynaklar.dil_ar
import com.vktx71.tefsirdefteri.kaynaklar.dil_en
import com.vktx71.tefsirdefteri.kaynaklar.dil_filtresi
import com.vktx71.tefsirdefteri.kaynaklar.dil_tr
import com.vktx71.tefsirdefteri.kaynaklar.dil_ur
import com.vktx71.tefsirdefteri.kaynaklar.dil_bn
import com.vktx71.tefsirdefteri.kaynaklar.dil_ru
import com.vktx71.tefsirdefteri.kaynaklar.dil_ku
import com.vktx71.tefsirdefteri.kaynaklar.dil_fa
import com.vktx71.tefsirdefteri.kaynaklar.dil_id
import com.vktx71.tefsirdefteri.kaynaklar.dil_fr
import com.vktx71.tefsirdefteri.kaynaklar.dil_de
import com.vktx71.tefsirdefteri.kaynaklar.dil_tumu
import com.vktx71.tefsirdefteri.kaynaklar.mezhep_amelde
import com.vktx71.tefsirdefteri.kaynaklar.mezhep_ehli_sunnet_disi
import com.vktx71.tefsirdefteri.kaynaklar.gorunenleri_sec
import com.vktx71.tefsirdefteri.kaynaklar.secili_tefsir_sayisi
import com.vktx71.tefsirdefteri.kaynaklar.secimi_temizle
import com.vktx71.tefsirdefteri.kaynaklar.sabit_tefsir_etiketi
import com.vktx71.tefsirdefteri.kaynaklar.tefsiri_sabitle
import com.vktx71.tefsirdefteri.kaynaklar.tefsir_sabitlemeyi_kaldir
import com.vktx71.tefsirdefteri.kaynaklar.tefsir_ara
import com.vktx71.tefsirdefteri.kaynaklar.tefsir_bulunamadi
import com.vktx71.tefsirdefteri.kaynaklar.yerel_kaynak_etiketi
import com.vktx71.tefsirdefteri.ui.bilesen.IpucluDugme
import com.vktx71.tefsirdefteri.ui.bilesen.IsaretSatiri
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import org.jetbrains.compose.resources.stringResource

/**
 * Sabitlenen tefsirler (sabitleme sırasıyla) listenin başına alınır;
 * diğerlerinin sırası değişmez. Süzgeç önce uygulanmış olmalıdır.
 */
fun sabitlerOnde(liste: List<TefsirTanimi>, sabitler: List<String>): List<TefsirTanimi> {
    if (sabitler.isEmpty()) return liste
    val sira = sabitler.withIndex().associate { (i, k) -> k to i }
    val (onde, kalan) = liste.partition { it.kimlik in sira }
    return onde.sortedBy { sira.getValue(it.kimlik) } + kalan
}

/**
 * Seçicinin bölümleri (Python tafsir_pin_list): önce sabitlenenler, sonra
 * her kaynak kendi başlığı altında; kaynak sırası ilk görünen tefsirin
 * sırasıdır. Boş bölüm yoktur. Bölüm anahtarı null ise sabitler bölümüdür.
 */
fun kaynagaGoreGrupla(liste: List<TefsirTanimi>, sabitler: Set<String>): List<Pair<String?, List<TefsirTanimi>>> {
    val (sabit, kalan) = liste.partition { it.kimlik in sabitler }
    return buildList {
        if (sabit.isNotEmpty()) add(null to sabit)
        kalan.groupBy { it.kaynak }.forEach { (kaynak, ogeler) -> add(kaynak to ogeler) }
    }
}

/** Seçili listede bir öğeyi bir yukarı (-1) ya da aşağı (+1) taşır; sınırda değişmez. */
fun siraTasi(liste: List<String>, kimlik: String, yon: Int): List<String> {
    val i = liste.indexOf(kimlik)
    val j = i + yon
    if (i < 0 || j !in liste.indices) return liste
    return liste.toMutableList().apply { add(j, removeAt(i)) }
}

/** Dil kodunun görünen adı; bilinmeyen kod büyük harfle gösterilir. */
@Composable
fun dilAdi(kod: String): String = when (kod.lowercase()) {
    "tr" -> stringResource(Res.string.dil_tr)
    "ar" -> stringResource(Res.string.dil_ar)
    "en" -> stringResource(Res.string.dil_en)
    "ur" -> stringResource(Res.string.dil_ur)
    "bn" -> stringResource(Res.string.dil_bn)
    "ru" -> stringResource(Res.string.dil_ru)
    "ku" -> stringResource(Res.string.dil_ku)
    "fa" -> stringResource(Res.string.dil_fa)
    "id" -> stringResource(Res.string.dil_id)
    "fr" -> stringResource(Res.string.dil_fr)
    "de" -> stringResource(Res.string.dil_de)
    "ps" -> stringResource(Res.string.dil_ps)
    else -> kod.uppercase()
}

/**
 * Müellifin mezhep etiketi (masaüstü mezhep_label): "Maturidi, Hanefi";
 * itikadı Ehl-i Sünnet dışındaysa açıkça belirtilir. Bilgi yoksa boş.
 */
@Composable
fun mezhepEtiketi(t: TefsirTanimi): String {
    val itikad = t.itikad.trim()
    val amel = t.amel.trim()
    if (t.ehliSunnetDisi) {
        val ilk = stringResource(Res.string.mezhep_ehli_sunnet_disi, itikad)
        return if (amel.isEmpty()) ilk else ilk + ", " + stringResource(Res.string.mezhep_amelde, amel)
    }
    return listOf(itikad, amel).filter { it.isNotEmpty() }.joinToString(", ")
}

/**
 * Ağaçta ve okuma paneli başlığında tefsirin tam adı (Python tree_view):
 * "Ad (itikad, amel) (Kaynak)"; mezhep ya da kaynak yoksa o parça düşer.
 */
fun tefsirTamAdi(ad: String, mezhep: String, kaynakAdi: String?): String = buildString {
    append(ad)
    if (mezhep.isNotBlank()) append(" (").append(mezhep).append(')')
    if (!kaynakAdi.isNullOrBlank()) append(" (").append(kaynakAdi).append(')')
}

/** Kimlikten tam ada çeviren işlev (Madde 38); Ehl-i Sünnet dışı uyarısı dahil. */
@Composable
fun tefsirTamAdiSaglayici(katalog: KaynakKatalogu): (String) -> String {
    val disSablon = stringResource(Res.string.mezhep_ehli_sunnet_disi, "\u0001")
    val amelSablon = stringResource(Res.string.mezhep_amelde, "\u0001")
    return remember(katalog, disSablon, amelSablon) {
        { kimlik ->
            val t = katalog.tefsir(kimlik)
            if (t == null) kimlik
            else {
                val itikad = t.itikad.trim()
                val amel = t.amel.trim()
                val mezhep = if (t.ehliSunnetDisi) {
                    disSablon.replace("\u0001", itikad) + (if (amel.isEmpty()) "" else ", " + amelSablon.replace("\u0001", amel))
                } else listOf(itikad, amel).filter { it.isNotEmpty() }.joinToString(", ")
                tefsirTamAdi(t.ad, mezhep, katalog.kaynak(t.kaynak)?.ad)
            }
        }
    }
}

/** Seçici satırında yazar, mezhep, dil ve yerel kaynak bilgisi. */
@Composable
fun tefsirAciklamasi(t: TefsirTanimi, katalog: KaynakKatalogu): String {
    val mezhep = mezhepEtiketi(t)
    val parcalar = buildList {
        if (t.yazar.isNotBlank()) add(t.yazar)
        if (mezhep.isNotEmpty()) add(mezhep)
        if (t.dil.isNotBlank()) add(dilAdi(t.dil))
        katalog.kaynak(t.kaynak)?.let { k -> if (k.yerelMi) add(stringResource(Res.string.yerel_kaynak_etiketi)) else add(k.ad) }
    }
    return parcalar.joinToString(" · ")
}

/**
 * Tefsir seçimi: dile göre süzme, arama ve çoklu seçim. Seçim sırası
 * korunur (okuma ve dışa aktarma sırası budur). Kendi tembel listesidir.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TefsirSecici(
    katalog: KaynakKatalogu,
    secili: List<String>,
    degisti: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    /** Listede gösterilmeyecekler (defterde zaten olanlar gibi). */
    haric: Set<String> = emptySet(),
    /** Süzgeçlerin altında, listeyle birlikte kayan ek içerik (sihirbazın ayar satırı gibi). */
    ekIcerik: (@Composable () -> Unit)? = null,
    /** Sabitlenen tefsir kimlikleri; listenin en üstünde gösterilir. */
    sabitler: List<String> = emptyList(),
    /** Verilirse her satırda sabitleme düğmesi ve TalkBack eylemi çıkar. */
    sabitlemeDegistir: ((String) -> Unit)? = null,
    /** true ise seçili tefsirlerin sırası Yukarı/Aşağı düğmeleriyle değiştirilir (sihirbaz, Hızlı Belge). */
    siralanabilir: Boolean = false,
) {
    var dil by rememberSaveable { mutableStateOf<String?>(null) }
    var arama by rememberSaveable { mutableStateOf("") }
    val diller = remember(katalog) { katalog.diller() }
    val gorunen = remember(katalog, dil, arama, haric, sabitler) {
        val a = aramaIcinSadelestir(arama)
        val suzulen = katalog.tefsirleriListele(dil).filter { t ->
            t.kimlik !in haric &&
                (a.isEmpty() || aramaIcinSadelestir(t.ad).contains(a) || aramaIcinSadelestir(t.yazar).contains(a))
        }
        sabitlerOnde(suzulen, sabitler)
    }
    val sabitKume = sabitler.toSet()
    val sabitEtiketi = stringResource(Res.string.sabit_tefsir_etiketi)
    val sabitleMetni = stringResource(Res.string.tefsiri_sabitle)
    val kaldirMetni = stringResource(Res.string.tefsir_sabitlemeyi_kaldir)
    val seciliKume = secili.toSet()
    // Sabitleme anında tefsir seçime de eklenir (Python tafsir_pin_list)
    val sabitle: ((String) -> Unit)? = sabitlemeDegistir?.let { f ->
        { id ->
            val sabitlenecek = id !in sabitKume
            f(id)
            if (sabitlenecek && id !in seciliKume && id !in haric) degisti(secili + id)
        }
    }
    val bolumler = remember(gorunen, sabitler) { kaynagaGoreGrupla(gorunen, sabitKume) }
    val sabitlerBasligi = stringResource(Res.string.sabitlenen_tefsirler)

    LazyColumn(modifier.fillMaxWidth()) {
        item(key = "suzgec") {
            Column(
                Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.s),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s),
            ) {
                OutlinedTextField(
                    value = arama,
                    onValueChange = { arama = it },
                    label = { Text(stringResource(Res.string.tefsir_ara)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = if (arama.isNotEmpty()) {
                        { IpucluDugme(Icons.Outlined.Clear, stringResource(Res.string.aramayi_temizle), { arama = "" }) }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(Res.string.dil_filtresi), style = MaterialTheme.typography.labelLarge, modifier = Modifier.semantics { heading() })
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
                    FilterChip(selected = dil == null, onClick = { dil = null }, label = { Text(stringResource(Res.string.dil_tumu)) })
                    for (d in diller) FilterChip(selected = dil == d, onClick = { dil = d }, label = { Text(dilAdi(d)) })
                }
                Text(stringResource(Res.string.secili_tefsir_sayisi, secili.size), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
                    TextButton(
                        onClick = { degisti(secili + gorunen.map { it.kimlik }.filter { it !in seciliKume }) },
                        enabled = gorunen.any { it.kimlik !in seciliKume },
                    ) { Text(stringResource(Res.string.gorunenleri_sec)) }
                    TextButton(onClick = { degisti(emptyList()) }, enabled = secili.isNotEmpty()) { Text(stringResource(Res.string.secimi_temizle)) }
                }
            }
        }
        if (ekIcerik != null) item(key = "ek") { ekIcerik() }
        // Seçim sırası: okuma ve çıktı bu sırayla (Python Yukarı/Aşağı düğmeleri)
        if (siralanabilir && secili.size > 1) {
            item(key = "sira-baslik") {
                Text(
                    stringResource(Res.string.secim_sirasi_basligi),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari, vertical = MaterialTheme.bosluk.s).semantics { heading() },
                )
            }
            items(secili.size, key = { "sira-${secili[it]}" }) { i ->
                val id = secili[i]
                val ad = katalog.tefsir(id)?.ad ?: id
                val yukari = stringResource(Res.string.tefsir_yukari, ad)
                val asagi = stringResource(Res.string.tefsir_asagi, ad)
                val durum = stringResource(Res.string.tefsir_sira_durumu, i + 1, secili.size)
                Row(
                    Modifier.fillMaxWidth().padding(start = MaterialTheme.bosluk.ekranKenari, end = MaterialTheme.bosluk.s)
                        .semantics(mergeDescendants = true) {
                            stateDescription = durum
                            customActions = buildList {
                                if (i > 0) add(CustomAccessibilityAction(yukari) { degisti(siraTasi(secili, id, -1)); true })
                                if (i < secili.lastIndex) add(CustomAccessibilityAction(asagi) { degisti(siraTasi(secili, id, 1)); true })
                            }
                        },
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Text("${i + 1}. $ad", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    IpucluDugme(Icons.Outlined.ArrowUpward, yukari, { degisti(siraTasi(secili, id, -1)) }, etkin = i > 0)
                    IpucluDugme(Icons.Outlined.ArrowDownward, asagi, { degisti(siraTasi(secili, id, 1)) }, etkin = i < secili.lastIndex)
                }
            }
        }
        if (gorunen.isEmpty()) {
            item(key = "bos") {
                Text(
                    stringResource(Res.string.tefsir_bulunamadi),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(MaterialTheme.bosluk.ekranKenari),
                )
            }
        }
        for ((kaynak, ogeler) in bolumler) {
        // Kaynak başlığı (Python kaynak gruplaması); sabitler kendi başlığında
        item(key = "b-${kaynak ?: "*"}") {
            Text(
                if (kaynak == null) sabitlerBasligi else katalog.kaynak(kaynak)?.ad ?: kaynak,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = MaterialTheme.bosluk.ekranKenari, end = MaterialTheme.bosluk.ekranKenari, top = MaterialTheme.bosluk.m).semantics { heading() },
            )
        }
        items(ogeler, key = { it.kimlik }) { t ->
            val sabit = t.kimlik in sabitKume
            val aciklama = tefsirAciklamasi(t, katalog)
            val eylemMetni = if (sabit) kaldirMetni else sabitleMetni
            IsaretSatiri(
                baslik = t.ad,
                aciklama = if (sabit) listOf(sabitEtiketi, aciklama).filter { it.isNotEmpty() }.joinToString(" · ") else aciklama,
                secili = t.kimlik in seciliKume,
                degisti = { s -> degisti(if (s) secili + t.kimlik else secili - t.kimlik) },
                ekEylemler = if (sabitle != null) {
                    listOf(CustomAccessibilityAction(eylemMetni) { sabitle(t.kimlik); true })
                } else emptyList(),
                sonIcerik = sabitle?.let { f ->
                    { IpucluDugme(if (sabit) Icons.Filled.PushPin else Icons.Outlined.PushPin, eylemMetni, { f(t.kimlik) }) }
                },
            )
        }
        }
    }
}
