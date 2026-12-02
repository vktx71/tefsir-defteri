package com.vktx71.tefsirdefteri.ui.bilesen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vktx71.tefsirdefteri.cekirdek.BasarisizOge
import com.vktx71.tefsirdefteri.cekirdek.IndirmeOgesi
import com.vktx71.tefsirdefteri.cekirdek.IndirmeOzeti
import com.vktx71.tefsirdefteri.cekirdek.IndirmeSebebi
import com.vktx71.tefsirdefteri.cekirdek.OgeSonucu
import com.vktx71.tefsirdefteri.cekirdek.OnbellekAnahtari
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.hatalilari_yeniden_dene
import com.vktx71.tefsirdefteri.kaynaklar.indirilen_basligi
import com.vktx71.tefsirdefteri.kaynaklar.indirilen_satiri
import com.vktx71.tefsirdefteri.kaynaklar.indirme_bekliyor
import com.vktx71.tefsirdefteri.kaynaklar.indirme_ilerleme
import com.vktx71.tefsirdefteri.kaynaklar.indirme_iptal_edildi
import com.vktx71.tefsirdefteri.kaynaklar.indirme_son_oge
import com.vktx71.tefsirdefteri.kaynaklar.indirme_suruyor
import com.vktx71.tefsirdefteri.kaynaklar.indirme_tamamlandi
import com.vktx71.tefsirdefteri.kaynaklar.hata_alan_basligi
import com.vktx71.tefsirdefteri.kaynaklar.bulunamayan_basligi
import com.vktx71.tefsirdefteri.kaynaklar.sebep_baglanti
import com.vktx71.tefsirdefteri.kaynaklar.sebep_baglanti_hatasi
import com.vktx71.tefsirdefteri.kaynaklar.sebep_ssl
import com.vktx71.tefsirdefteri.kaynaklar.sebep_sunucuya_ulasilamadi
import com.vktx71.tefsirdefteri.kaynaklar.sebep_diger
import com.vktx71.tefsirdefteri.kaynaklar.sebep_icerik
import com.vktx71.tefsirdefteri.kaynaklar.sebep_kaynakta_yok
import com.vktx71.tefsirdefteri.kaynaklar.sebep_sunucu
import com.vktx71.tefsirdefteri.kaynaklar.sebep_zaman
import com.vktx71.tefsirdefteri.okuma.AyetOzeti
import com.vktx71.tefsirdefteri.okuma.DefterAgaci
import com.vktx71.tefsirdefteri.ui.hataMetni
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

sealed interface IndirmeDurumu {
    data object Bekliyor : IndirmeDurumu
    data class Suruyor(val biten: Int, val toplam: Int, val son: IndirmeOgesi?) : IndirmeDurumu
    data class Bitti(val ozet: IndirmeOzeti, val ogeler: List<IndirmeOgesi>) : IndirmeDurumu {
        /** Önbellekte olan (indirilen ya da önceden var olan) öğeler. */
        val hazirlar: List<IndirmeOgesi>
            get() {
                val eksik = (ozet.bulunamayanlar + ozet.hataAlanlar).map { it.oge.anahtar }.toSet()
                return ogeler.filter { it.anahtar !in eksik }
            }
    }
    data class Hata(val mesaj: String) : IndirmeDurumu
}

/** Tek bölümün (ayet × tefsir) arka plandaki indirme durumu; ağaç ve okuma paneli kullanır. */
enum class BolumIndirmeDurumu { HAZIR, INDIRILIYOR, SIRADA, HATA, INDIRILMEDI }

/** İndirme yöneticisini arayüz durumuna bağlar; sihirbaz, hızlı belge ve defter sekmesi kullanır. */
class IndirmeIsi(private val k: UygulamaKapsayici) {
    var durum by mutableStateOf<IndirmeDurumu>(IndirmeDurumu.Bekliyor)
        private set

    /** Bu çalıştırmada henüz bitmemiş öğeler, kuyruk sırasıyla. */
    var bekleyenler by mutableStateOf<List<IndirmeOgesi>>(emptyList())
        private set

    /** Son çalıştırmada hata alan öğeler; yeni çalıştırmada sıfırlanır. */
    var hatalilar by mutableStateOf<Set<OnbellekAnahtari>>(emptySet())
        private set

    /** Bu çalıştırmada hatasız biten öğeler (inen ya da kaynakta bulunamayan). */
    var bitenler by mutableStateOf<Set<OnbellekAnahtari>>(emptySet())
        private set

    val suruyor: Boolean get() = durum is IndirmeDurumu.Suruyor

    /**
     * Öğenin bu çalıştırmadaki durumu; çalıştırmanın bilmediği öğe için
     * null. Her kaynak kuyruğunu sırayla indirdiğinden kaynağın ilk
     * bekleyen öğesi indiriliyor, ötekiler sırada sayılır.
     */
    fun ogeDurumu(anahtar: OnbellekAnahtari): BolumIndirmeDurumu? {
        if (anahtar in hatalilar) return BolumIndirmeDurumu.HATA
        if (anahtar in bitenler) return BolumIndirmeDurumu.HAZIR
        val bekleyen = bekleyenler
        if (bekleyen.none { it.anahtar == anahtar }) return null
        val ilk = bekleyen.firstOrNull { it.kaynak == anahtar.kaynak }
        return if (suruyor && ilk?.anahtar == anahtar) BolumIndirmeDurumu.INDIRILIYOR else BolumIndirmeDurumu.SIRADA
    }

    suspend fun indir(ogeler: List<IndirmeOgesi>): IndirmeOzeti? {
        val tekil = ogeler.distinctBy { it.anahtar }
        durum = IndirmeDurumu.Suruyor(0, tekil.size, null)
        hatalilar = emptySet()
        bitenler = emptySet()
        bekleyenler = withContext(Dispatchers.IO) { tekil.filter { !k.kaynaklar.onbellek.varMi(it.anahtar) } }
        return calistir(tekil) { ilerle, bitti -> k.kaynaklar.indirmeYoneticisi.indir(tekil, ilerle, bitti) }
    }

    suspend fun yenidenDene(): IndirmeOzeti? {
        val onceki = durum as? IndirmeDurumu.Bitti ?: return null
        val tekrar = onceki.ozet.yenidenDenenecekler()
        if (tekrar.isEmpty()) return onceki.ozet
        durum = IndirmeDurumu.Suruyor(0, tekrar.size, null)
        hatalilar = emptySet()
        bitenler = emptySet()
        bekleyenler = tekrar
        return calistir(onceki.ogeler) { ilerle, bitti -> k.kaynaklar.indirmeYoneticisi.yenidenDene(onceki.ozet, ilerle, bitti) }
    }

    private fun ogeBitti(oge: IndirmeOgesi, sonuc: OgeSonucu) {
        bekleyenler = bekleyenler.filter { it.anahtar != oge.anahtar }
        if (sonuc is OgeSonucu.Hata) hatalilar = hatalilar + oge.anahtar else bitenler = bitenler + oge.anahtar
    }

    private suspend fun calistir(
        hepsi: List<IndirmeOgesi>,
        is_: suspend ((com.vktx71.tefsirdefteri.cekirdek.IndirmeIlerlemesi) -> Unit, (IndirmeOgesi, OgeSonucu) -> Unit) -> IndirmeOzeti,
    ): IndirmeOzeti? = try {
        val ozet = withContext(Dispatchers.IO) {
            is_({ i -> durum = IndirmeDurumu.Suruyor(i.toplam - i.kalan, i.toplam, i.sonOge) }, ::ogeBitti)
        }
        durum = IndirmeDurumu.Bitti(ozet, hepsi)
        ozet
    } catch (e: kotlinx.coroutines.CancellationException) {
        durum = IndirmeDurumu.Bekliyor
        throw e
    } catch (e: Exception) {
        durum = IndirmeDurumu.Hata(hataMetni(e))
        null
    } finally {
        bekleyenler = emptyList()
    }

    fun sifirla() {
        durum = IndirmeDurumu.Bekliyor
        bekleyenler = emptyList()
        hatalilar = emptySet()
        bitenler = emptySet()
    }
}

@Composable
fun sebepMetni(s: IndirmeSebebi): String = when (s) {
    IndirmeSebebi.KaynaktaYok -> stringResource(Res.string.sebep_kaynakta_yok)
    IndirmeSebebi.BaglantiYok -> stringResource(Res.string.sebep_baglanti)
    is IndirmeSebebi.SunucuyaUlasilamadi -> stringResource(Res.string.sebep_sunucuya_ulasilamadi, s.ayrinti)
    is IndirmeSebebi.GuvenliBaglantiHatasi -> stringResource(Res.string.sebep_ssl, s.ayrinti)
    is IndirmeSebebi.BaglantiHatasi -> stringResource(Res.string.sebep_baglanti_hatasi, s.ayrinti)
    IndirmeSebebi.ZamanAsimi -> stringResource(Res.string.sebep_zaman)
    is IndirmeSebebi.SunucuHatasi -> stringResource(Res.string.sebep_sunucu, s.durumKodu)
    IndirmeSebebi.IcerikAyiklanamadi -> stringResource(Res.string.sebep_icerik)
    is IndirmeSebebi.Diger -> stringResource(Res.string.sebep_diger, s.ayrinti)
}

private fun IndirmeOgesi.etiket(): String = "${tefsirAdi ?: tefsir} — ${DefterAgaci.sureAdi(ayet.sure)} ${ayet.ayet}"

/**
 * İndirme durumunun gövdesi: sürerken ilerleme; bitince indirilenler,
 * kaynakta bulunamayanlar ve hata alanlar ayrı bölümlerde. Kaydırılan
 * bir sütunun içine konur.
 */
@Composable
fun IndirmeDurumuGorunumu(durum: IndirmeDurumu, onYenidenDene: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
        when (durum) {
            IndirmeDurumu.Bekliyor -> Text(
                stringResource(Res.string.indirme_bekliyor),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari),
            )
            is IndirmeDurumu.Suruyor -> {
                val metin = stringResource(Res.string.indirme_ilerleme, durum.biten, durum.toplam)
                Column(
                    Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s),
                ) {
                    Text(stringResource(Res.string.indirme_suruyor), style = MaterialTheme.typography.titleMedium)
                    LinearProgressIndicator(
                        progress = { if (durum.toplam == 0) 1f else durum.biten.toFloat() / durum.toplam },
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = metin },
                    )
                    Text(metin, style = MaterialTheme.typography.bodyLarge)
                    durum.son?.let { Text(stringResource(Res.string.indirme_son_oge, it.etiket()), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            is IndirmeDurumu.Hata -> SatirIciHata(durum.mesaj, onYenidenDene)
            is IndirmeDurumu.Bitti -> {
                val o = durum.ozet
                Text(
                    stringResource(if (o.iptalEdildi) Res.string.indirme_iptal_edildi else Res.string.indirme_tamamlandi),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari).semantics { liveRegion = LiveRegionMode.Polite },
                )
                val hazir = durum.hazirlar
                BolumBasligi(stringResource(Res.string.indirilen_basligi, hazir.size))
                for ((ad, l) in hazir.groupBy { it.tefsirAdi ?: it.tefsir }) {
                    SatirMetni(stringResource(Res.string.indirilen_satiri, ad, l.size), AyetOzeti.ozetle(l.map { it.ayet }))
                }
                if (o.bulunamayanlar.isNotEmpty()) {
                    BolumBasligi(stringResource(Res.string.bulunamayan_basligi, o.bulunamayanlar.size))
                    for (b in o.bulunamayanlar) BasarisizSatir(b)
                }
                if (o.hataAlanlar.isNotEmpty()) {
                    BolumBasligi(stringResource(Res.string.hata_alan_basligi, o.hataAlanlar.size))
                    FilledTonalButton(onClick = onYenidenDene, modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari)) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null)
                        Text(stringResource(Res.string.hatalilari_yeniden_dene, o.hataAlanlar.size), Modifier.padding(start = MaterialTheme.bosluk.s))
                    }
                    for (b in o.hataAlanlar) BasarisizSatir(b)
                }
            }
        }
    }
}

@Composable
private fun BasarisizSatir(b: BasarisizOge) = SatirMetni(b.oge.etiket(), sebepMetni(b.sebep))

@Composable
private fun SatirMetni(baslik: String, aciklama: String) {
    ListItem(
        headlineContent = { Text(baslik) },
        supportingContent = { Text(aciklama) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.semantics(mergeDescendants = true) {},
    )
}
