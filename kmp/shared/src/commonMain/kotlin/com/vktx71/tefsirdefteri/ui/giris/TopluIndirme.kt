package com.vktx71.tefsirdefteri.ui.giris

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.IndirmeOgesi
import com.vktx71.tefsirdefteri.cekirdek.Sureler
import com.vktx71.tefsirdefteri.cekirdek.aramaIcinSadelestir
import com.vktx71.tefsirdefteri.kaynak.KaynakKatalogu
import com.vktx71.tefsirdefteri.kaynak.TefsirTanimi
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.kapat
import com.vktx71.tefsirdefteri.kaynaklar.toplu_indir_ara
import com.vktx71.tefsirdefteri.kaynaklar.toplu_indir_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.toplu_indir_baslat
import com.vktx71.tefsirdefteri.kaynaklar.toplu_indir_basligi
import com.vktx71.tefsirdefteri.kaynaklar.toplu_indir_dugmesi
import com.vktx71.tefsirdefteri.kaynaklar.toplu_indir_hicbiri
import com.vktx71.tefsirdefteri.kaynaklar.toplu_indir_ozet
import com.vktx71.tefsirdefteri.kaynaklar.toplu_indir_suruyor
import com.vktx71.tefsirdefteri.kaynaklar.toplu_indir_tumu
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeDurumu
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeDurumuGorunumu
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeIsi
import com.vktx71.tefsirdefteri.ui.bilesen.IsaretSatiri
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Projeden bağımsız toplu tefsir indirme (Python `BulkDownloadDialog`):
 * seçilen tefsirlerin 114 suresinin tamamı çevrimdışı okuma için önbelleğe
 * iner. İndirme uygulama kapsamında sürer; pencere ya da Ayarlar kapansa da
 * yarıda kalmaz. Önbellek temizliği ve taşıması onu da durdurur.
 */
class TopluIndirmeModeli(private val k: UygulamaKapsayici) {
    val isi = IndirmeIsi(k)
    var secili by mutableStateOf<Set<String>>(emptySet())
    var pencereAcik by mutableStateOf(false)

    /** Etkin kaynakların tefsirleri; kaynak ve ada göre sıralı. */
    fun adaylar(): List<TefsirTanimi> = adaylar(k.kaynaklar.katalog)

    fun ogeler(secim: Set<String> = secili): List<IndirmeOgesi> =
        k.kaynaklar.indirmeListesi(TUM_AYETLER, secim.sorted())

    fun baslat() {
        if (isi.suruyor || secili.isEmpty()) return
        val liste = ogeler()
        k.kapsam.launch { isi.indir(liste) }
    }

    fun yenidenDene() {
        if (isi.suruyor) return
        k.kapsam.launch { isi.yenidenDene() }
    }

    companion object {
        /** Kur'an'ın bütün ayetleri (114 sure). */
        val TUM_AYETLER: List<AyetRef> by lazy { (1..114).flatMap { Sureler.bul(it)!!.ayetler() } }

        fun adaylar(katalog: KaynakKatalogu): List<TefsirTanimi> = katalog.tefsirler.values
            .filter { katalog.kaynak(it.kaynak)?.etkin == true }
            .sortedWith(compareBy({ it.kaynak }, { it.ad }))

        /** Arama: ad, yazar ya da kimlikte geçenler (Türkçe harf ve hareke duyarsız). */
        fun suz(liste: List<TefsirTanimi>, arama: String): List<TefsirTanimi> {
            val a = aramaIcinSadelestir(arama.trim())
            if (a.isEmpty()) return liste
            return liste.filter { t -> listOf(t.ad, t.yazar, t.kimlik).any { a in aramaIcinSadelestir(it) } }
        }
    }
}

/** Ayarlar'daki toplu indirme bölümü: açıklama, durum ve pencereyi açan düğme. */
@Composable
fun TopluIndirmeBolumu(m: TopluIndirmeModeli, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
        Text(stringResource(Res.string.toplu_indir_aciklama), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (m.isi.suruyor) {
            Text(
                stringResource(Res.string.toplu_indir_suruyor),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        OutlinedButton(onClick = { m.pencereAcik = true }) { Text(stringResource(Res.string.toplu_indir_dugmesi)) }
    }
    if (m.pencereAcik) TopluIndirmePenceresi(m)
}

@Composable
private fun TopluIndirmePenceresi(m: TopluIndirmeModeli) {
    val baslik = stringResource(Res.string.toplu_indir_basligi)
    val adaylar = remember { m.adaylar() }
    var arama by remember { mutableStateOf("") }
    val gorunen = remember(adaylar, arama) { TopluIndirmeModeli.suz(adaylar, arama) }
    val suruyor = m.isi.suruyor
    val bolumSayisi = m.secili.size * TopluIndirmeModeli.TUM_AYETLER.size
    AlertDialog(
        onDismissRequest = { m.pencereAcik = false },
        title = { Text(baslik) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
                if (m.isi.durum !is IndirmeDurumu.Bekliyor) {
                    IndirmeDurumuGorunumu(
                        m.isi.durum,
                        onYenidenDene = m::yenidenDene,
                        onIptal = if (suruyor) m.isi::iptalEt else null,
                        iptalEdiliyor = m.isi.iptalIstendi,
                    )
                }
                if (!suruyor) {
                    OutlinedTextField(
                        value = arama,
                        onValueChange = { arama = it },
                        label = { Text(stringResource(Res.string.toplu_indir_ara)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
                        TextButton(onClick = { m.secili = m.secili + gorunen.map { it.kimlik } }) { Text(stringResource(Res.string.toplu_indir_tumu)) }
                        TextButton(onClick = { m.secili = m.secili - gorunen.map { it.kimlik }.toSet() }) { Text(stringResource(Res.string.toplu_indir_hicbiri)) }
                    }
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(gorunen, key = { it.kimlik }) { t ->
                            IsaretSatiri(
                                "${t.ad} [${t.dil}]",
                                t.kimlik in m.secili,
                                { sec -> m.secili = if (sec) m.secili + t.kimlik else m.secili - t.kimlik },
                            )
                        }
                    }
                    Text(
                        stringResource(Res.string.toplu_indir_ozet, m.secili.size, bolumSayisi),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        },
        confirmButton = {
            if (!suruyor) Button(onClick = { m.baslat() }, enabled = m.secili.isNotEmpty()) { Text(stringResource(Res.string.toplu_indir_baslat)) }
        },
        dismissButton = {
            // Kapatınca indirme arka planda sürer
            TextButton(onClick = { m.pencereAcik = false }) { Text(stringResource(Res.string.kapat)) }
        },
        modifier = Modifier.semantics { paneTitle = baslik },
    )
}
