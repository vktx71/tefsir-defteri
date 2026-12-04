package com.vktx71.tefsirdefteri.ui.bilesen

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.TextButton
import com.vktx71.tefsirdefteri.kaynaklar.indirme_iptal_ayrinti
import com.vktx71.tefsirdefteri.kaynaklar.daha_fazla_goster
import com.vktx71.tefsirdefteri.kaynaklar.yeniden_dene
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Close
import com.vktx71.tefsirdefteri.kaynaklar.iptal
import com.vktx71.tefsirdefteri.kaynaklar.indirme_iptal_ediliyor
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
import com.vktx71.tefsirdefteri.uygulama.DurdurulabilirIndirme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

sealed interface IndirmeDurumu {
    data object Bekliyor : IndirmeDurumu
    data class Suruyor(val biten: Int, val toplam: Int, val son: IndirmeOgesi?) : IndirmeDurumu
    data class Bitti(val ozet: IndirmeOzeti, val ogeler: List<IndirmeOgesi>) : IndirmeDurumu {
        /** Önbellekte olan (indirilen ya da önceden var olan) öğeler. */
        val hazirlar: List<IndirmeOgesi> by lazy {
            val eksik = HashSet<OnbellekAnahtari>().apply { (ozet.bulunamayanlar + ozet.hataAlanlar).forEach { add(it.oge.anahtar) } }
            ogeler.filter { it.anahtar !in eksik }
        }
    }

    /** Kullanıcı ya da ekran indirmeyi durdurdu; [biten] öğe tamamlanmıştı. */
    data class IptalEdildi(val biten: Int, val toplam: Int) : IndirmeDurumu
    data class Hata(val mesaj: String) : IndirmeDurumu
}

/** Tek bölümün (ayet × tefsir) arka plandaki indirme durumu; ağaç ve okuma paneli kullanır. */
/** [BULUNAMADI]: önbellekte kaynakta yok işareti var (Madde 37). */
enum class BolumIndirmeDurumu { HAZIR, INDIRILIYOR, SIRADA, HATA, INDIRILMEDI, BULUNAMADI }

/**
 * İndirme yöneticisini arayüz durumuna bağlar; sihirbaz, hızlı belge ve
 * defter sekmesi kullanır.
 *
 * Tek sahip: aynı anda tek çalıştırma yürür, sonraki istek öncekinin
 * bitmesini bekler; böylece önceki denemenin temizliği yenisinin kuyruğunu
 * silemez. Her çalıştırma kimlik alır ve durum yalnız güncel çalıştırmadan
 * yazılır. Öğe kümeleri anlık durum haritalarında tutulur; büyük listelerde
 * her tamamlamada liste kopyalanmaz.
 */
class IndirmeIsi(private val k: UygulamaKapsayici) : DurdurulabilirIndirme {
    var durum by mutableStateOf<IndirmeDurumu>(IndirmeDurumu.Bekliyor)
        private set

    private val sira = Mutex()
    private var calistirma = 0L

    /** Son istek; genel hata ekranındaki "yeniden dene" onu yeniden çalıştırır. */
    private var sonIstek: List<IndirmeOgesi> = emptyList()

    private val _bekleyenler = mutableStateMapOf<OnbellekAnahtari, Unit>()
    private val _hatalilar = mutableStateMapOf<OnbellekAnahtari, Unit>()
    private val _bitenler = mutableStateMapOf<OnbellekAnahtari, Unit>()

    /** Kaynak başına kuyruk sırası ve o kaynakta sıradaki (indirilen) öğenin konumu. */
    private var kuyruklar: Map<String, List<OnbellekAnahtari>> = emptyMap()
    private val onundekiler = mutableStateMapOf<String, Int>()

    /**
     * Canlı kütük (Python `DownloadLogTabs`): çalıştırma sürerken öğe
     * bittikçe dolar, yeni çalıştırmada sıfırlanır.
     */
    val kutuk = IndirmeKutugu()

    /** Önbellek ön taraması sürüyor (henüz indirilecek öğeler belirlenmedi). */
    var taraniyor by mutableStateOf(false)
        private set

    /** Son çalıştırmada hata alan öğeler; yeni çalıştırmada sıfırlanır. */
    val hatalilar: Set<OnbellekAnahtari> get() = _hatalilar.keys

    /** Bu çalıştırmada hatasız biten öğeler (inen ya da kaynakta bulunamayan). */
    val bitenler: Set<OnbellekAnahtari> get() = _bitenler.keys

    override val suruyor: Boolean get() = durum is IndirmeDurumu.Suruyor

    /**
     * Kullanıcı süren indirmeyi durdurmak istedi. Her kaynak elindeki
     * öğeyi bitirip durur; o ana kadar inenler önbellekte kalır.
     */
    var iptalIstendi by mutableStateOf(false)
        private set

    /** Süren çalıştırmanın iptal olayı; iptal edilince öğe ortasındaki işler de durur. */
    private var iptalOlayi = kotlinx.coroutines.CompletableDeferred<Unit>()

    override fun iptalEt() {
        if (suruyor) {
            iptalIstendi = true
            iptalOlayi.complete(Unit)
        }
    }

    /**
     * Öğenin bu çalıştırmadaki durumu; çalıştırmanın bilmediği öğe için
     * null. Her kaynak kuyruğunu sırayla indirdiğinden kaynağın ilk
     * bekleyen öğesi indiriliyor, ötekiler sırada sayılır.
     */
    fun ogeDurumu(anahtar: OnbellekAnahtari): BolumIndirmeDurumu? {
        if (anahtar in _hatalilar) return BolumIndirmeDurumu.HATA
        if (anahtar in _bitenler) return BolumIndirmeDurumu.HAZIR
        if (anahtar !in _bekleyenler) return null
        val i = onundekiler[anahtar.kaynak]
        val ilk = i?.let { kuyruklar[anahtar.kaynak]?.getOrNull(it) }
        return if (suruyor && ilk == anahtar) BolumIndirmeDurumu.INDIRILIYOR else BolumIndirmeDurumu.SIRADA
    }

    suspend fun indir(ogeler: List<IndirmeOgesi>): IndirmeOzeti? = sira.withLock {
        val tekil = ogeler.distinctBy { it.anahtar }
        sonIstek = tekil
        calistir(tekil, tekil, onTara = true) { ilerle, bitti -> k.kaynaklar.indirmeYoneticisi.indir(tekil, ilerle, bitti, { iptalIstendi }, iptalOlayi = iptalOlayi) }
    }

    /**
     * Önbellekte olsalar da öğeleri kaynaktan yeniden indirir. Eski içerik
     * yenisi başarıyla gelene kadar korunur (bkz. IndirmeYoneticisi.indir).
     */
    suspend fun yenidenIndir(ogeler: List<IndirmeOgesi>): IndirmeOzeti? = sira.withLock {
        val tekil = ogeler.distinctBy { it.anahtar }
        sonIstek = tekil
        calistir(tekil, tekil, onTara = false) { ilerle, bitti ->
            k.kaynaklar.indirmeYoneticisi.indir(tekil, ilerle, bitti, { iptalIstendi }, zorla = true, iptalOlayi = iptalOlayi)
        }
    }

    /** Bitmiş çalıştırmada hata alanları, genel hatada son isteğin tamamını yeniden dener. */
    suspend fun yenidenDene(): IndirmeOzeti? {
        val genelHata = sira.withLock {
            when (val d = durum) {
                is IndirmeDurumu.Bitti -> {
                    val tekrar = d.ozet.yenidenDenenecekler()
                    if (tekrar.isEmpty()) return d.ozet
                    return calistir(tekrar, d.ogeler, onTara = false) { ilerle, bitti ->
                        k.kaynaklar.indirmeYoneticisi.yenidenDene(d.ozet, ilerle, bitti, { iptalIstendi }, iptalOlayi)
                    }
                }
                is IndirmeDurumu.Hata, is IndirmeDurumu.IptalEdildi -> true
                else -> false
            }
        }
        return if (genelHata && sonIstek.isNotEmpty()) indir(sonIstek) else null
    }

    private fun sifirlaKumeler() {
        kutuk.sifirla()
        _bekleyenler.clear()
        _hatalilar.clear()
        _bitenler.clear()
        onundekiler.clear()
        kuyruklar = emptyMap()
    }

    private fun ogeBitti(kimlik: Long, oge: IndirmeOgesi, sonuc: OgeSonucu) {
        if (kimlik != calistirma) return
        _bekleyenler.remove(oge.anahtar)
        kutuk.ekle(oge, sonuc)
        if (sonuc is OgeSonucu.Hata) _hatalilar[oge.anahtar] = Unit else _bitenler[oge.anahtar] = Unit
        // Kaynağın sıradaki öğesini ilerlet (biten ya da önceden bitmiş öğeleri atla)
        val kuyruk = kuyruklar[oge.kaynak] ?: return
        var i = onundekiler[oge.kaynak] ?: 0
        while (i < kuyruk.size && kuyruk[i] !in _bekleyenler) i++
        onundekiler[oge.kaynak] = i
    }

    /**
     * Çalıştırmanın tamamı (önbellek ön taraması dahil) tek hata ve iptal
     * sınırı içindedir: tarama hata verirse durum "sürüyor"da takılmaz.
     */
    private suspend fun calistir(
        bekleyenAdaylari: List<IndirmeOgesi>,
        hepsi: List<IndirmeOgesi>,
        onTara: Boolean,
        is_: suspend ((com.vktx71.tefsirdefteri.cekirdek.IndirmeIlerlemesi) -> Unit, (IndirmeOgesi, OgeSonucu) -> Unit) -> IndirmeOzeti,
    ): IndirmeOzeti? = k.onbellekKilidi.paylasimli {
        // Önbellek temizlenir ya da taşınırken yeni indirme başlamaz; sürenler kayıttan durdurulur
        k.indirmeKaydi.basladi(this)
        try {
            calistirKilitte(bekleyenAdaylari, hepsi, onTara, is_)
        } finally {
            k.indirmeKaydi.bitti(this)
        }
    }

    private suspend fun calistirKilitte(
        bekleyenAdaylari: List<IndirmeOgesi>,
        hepsi: List<IndirmeOgesi>,
        onTara: Boolean,
        is_: suspend ((com.vktx71.tefsirdefteri.cekirdek.IndirmeIlerlemesi) -> Unit, (IndirmeOgesi, OgeSonucu) -> Unit) -> IndirmeOzeti,
    ): IndirmeOzeti? {
        val kimlik = ++calistirma
        iptalIstendi = false
        iptalOlayi = kotlinx.coroutines.CompletableDeferred()
        var biten = 0
        val toplam = bekleyenAdaylari.size
        sifirlaKumeler()
        durum = IndirmeDurumu.Suruyor(0, toplam, null)
        return try {
            val bekleyen = if (onTara) {
                taraniyor = true
                try {
                    withContext(Dispatchers.IO) { bekleyenAdaylari.filter { !k.kaynaklar.onbellek.varMi(it.anahtar) } }
                } finally {
                    taraniyor = false
                }
            } else bekleyenAdaylari
            bekleyen.forEach { _bekleyenler[it.anahtar] = Unit }
            kuyruklar = bekleyen.groupBy({ it.kaynak }, { it.anahtar })
            kuyruklar.keys.forEach { onundekiler[it] = 0 }
            val ozet = withContext(Dispatchers.IO) {
                is_({ i ->
                    biten = i.toplam - i.kalan
                    if (kimlik == calistirma) durum = IndirmeDurumu.Suruyor(biten, i.toplam, i.sonOge)
                }, { o, s -> ogeBitti(kimlik, o, s) })
            }
            durum = if (ozet.iptalEdildi) IndirmeDurumu.IptalEdildi(ozet.islenen, toplam) else IndirmeDurumu.Bitti(ozet, hepsi)
            ozet
        } catch (e: kotlinx.coroutines.CancellationException) {
            durum = IndirmeDurumu.IptalEdildi(biten, toplam)
            throw e
        } catch (e: Exception) {
            durum = IndirmeDurumu.Hata(hataMetni(e))
            null
        } finally {
            _bekleyenler.clear()
            if (kimlik == calistirma) iptalIstendi = false
        }
    }

    fun sifirla() {
        durum = IndirmeDurumu.Bekliyor
        sifirlaKumeler()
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

internal fun IndirmeOgesi.etiket(): String = "${tefsirAdi ?: tefsir} — ${DefterAgaci.sureAdi(ayet.sure)} ${ayet.ayet}"

/**
 * İndirme durumunun gövdesi: sürerken ilerleme; bitince indirilenler,
 * kaynakta bulunamayanlar ve hata alanlar ayrı bölümlerde. Kaydırılan
 * bir sütunun içine konur.
 */
@Composable
fun IndirmeDurumuGorunumu(
    durum: IndirmeDurumu,
    onYenidenDene: () -> Unit,
    modifier: Modifier = Modifier,
    /** Doluysa süren indirmede "İptal" düğmesi görünür; o ana kadar inenler korunur. */
    onIptal: (() -> Unit)? = null,
    iptalEdiliyor: Boolean = false,
) {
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
                    if (iptalEdiliyor) Text(stringResource(Res.string.indirme_iptal_ediliyor), style = MaterialTheme.typography.bodyMedium)
                }
                if (onIptal != null) {
                    TextButton(
                        onClick = onIptal,
                        enabled = !iptalEdiliyor,
                        modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari),
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = null)
                        Text(stringResource(Res.string.iptal), Modifier.padding(start = MaterialTheme.bosluk.s))
                    }
                }
            }
            is IndirmeDurumu.Hata -> SatirIciHata(durum.mesaj, onYenidenDene)
            is IndirmeDurumu.IptalEdildi -> {
                Text(
                    stringResource(Res.string.indirme_iptal_ayrinti, durum.biten, durum.toplam),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari).semantics { liveRegion = LiveRegionMode.Polite },
                )
                FilledTonalButton(onClick = onYenidenDene, modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari)) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null)
                    Text(stringResource(Res.string.yeniden_dene), Modifier.padding(start = MaterialTheme.bosluk.s))
                }
            }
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
                    KademeliListe(o.bulunamayanlar) { BasarisizSatir(it) }
                }
                if (o.hataAlanlar.isNotEmpty()) {
                    BolumBasligi(stringResource(Res.string.hata_alan_basligi, o.hataAlanlar.size))
                    FilledTonalButton(onClick = onYenidenDene, modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari)) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null)
                        Text(stringResource(Res.string.hatalilari_yeniden_dene, o.hataAlanlar.size), Modifier.padding(start = MaterialTheme.bosluk.s))
                    }
                    KademeliListe(o.hataAlanlar) { BasarisizSatir(it) }
                }
            }
        }
    }
}

/**
 * Uzun satır listesi parça parça bileşime girer: ilk [ADIM] satır, sonra
 * "daha fazla göster" ile birer adım. Gövde zaten kaydırılan bir sütunun
 * içinde olduğundan iç içe tembel liste kullanılamaz; bu sınır binlerce
 * satırın tek seferde ölçülmesini önler.
 */
@Composable
private fun <T> KademeliListe(liste: List<T>, satir: @Composable (T) -> Unit) {
    var gosterilen by rememberSaveable(liste.size) { mutableIntStateOf(ADIM) }
    for (x in liste.take(gosterilen)) satir(x)
    if (liste.size > gosterilen) {
        TextButton(onClick = { gosterilen += ADIM }, modifier = Modifier.padding(horizontal = MaterialTheme.bosluk.ekranKenari)) {
            Text(stringResource(Res.string.daha_fazla_goster, liste.size - gosterilen))
        }
    }
}

private const val ADIM = 50

@Composable
internal fun BasarisizSatir(b: BasarisizOge) = SatirMetni(b.oge.etiket(), sebepMetni(b.sebep))

@Composable
internal fun SatirMetni(baslik: String, aciklama: String?) {
    ListItem(
        headlineContent = { Text(baslik) },
        supportingContent = aciklama?.let { { Text(it) } },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.semantics(mergeDescendants = true) {},
    )
}
