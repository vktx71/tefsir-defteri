package com.vktx71.tefsirdefteri.uygulama

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vktx71.tefsirdefteri.cekirdek.DefterDeposu
import com.vktx71.tefsirdefteri.kaynak.TefsirKaynaklari
import com.vktx71.tefsirdefteri.kaynak.paketliKatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path

/** Uzun süren bir üretimin durumu; ekran kapansa da kapsayıcıda yaşar. */
sealed interface UretimDurumu {
    data class Suruyor(val oran: Float) : UretimDurumu
    data class Bitti(val dosyalar: List<Path>) : UretimDurumu
    data class Hata(val mesaj: String) : UretimDurumu
}

/** Kaynak kataloğunun yüklenme durumu. */
sealed interface HazirlikDurumu {
    data object Yukleniyor : HazirlikDurumu
    data object Hazir : HazirlikDurumu
    data class Hata(val mesaj: String) : HazirlikDurumu
}

/**
 * Uygulamanın süreç boyunca yaşayan bağımlılıkları: ayarlar, depolama,
 * kaynaklar, defter deposu ve arka planda süren dışa aktarmalar.
 * Etkinlik yeniden kurulsa da (dil değişimi gibi) aynı nesne kullanılır.
 */
class UygulamaKapsayici(
    val fs: FileSystem,
    val platform: PlatformHizmetleri,
    val kapsam: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    companion object {
        const val DEFTER_KLASORU = "Defterler"
        const val HIZLI_BELGE_KLASORU = "Hizli-Belgeler"
        private const val AYAR_DOSYASI = "ayarlar.json"
    }

    private val ayarDeposu = AyarDeposu(fs, platform.ayarKlasoru / AYAR_DOSYASI)
    val tasiyici = DefterTasiyici(fs)

    var ayarlar by mutableStateOf(ayarDeposu.oku())
        private set

    var hazirlik by mutableStateOf<HazirlikDurumu>(HazirlikDurumu.Yukleniyor)
        private set

    private var _kaynaklar: TefsirKaynaklari? = null
    val kaynaklar: TefsirKaynaklari get() = _kaynaklar ?: error("Kaynaklar henüz hazır değil")

    /** Katalog değişince (yerel kaynak eklenip silinince) artar; ekranlar yeniden okur. */
    var katalogSurumu by mutableIntStateOf(0)
        private set

    /** Defter eklenip silinince ya da taşınınca artar; liste yenilenir. */
    var defterlerSurumu by mutableIntStateOf(0)
        private set

    val uretimler = mutableStateMapOf<String, UretimDurumu>()
    private val uretimIsleri = mutableMapOf<String, Job>()

    init {
        hazirla()
    }

    fun hazirla() {
        hazirlik = HazirlikDurumu.Yukleniyor
        kapsam.launch {
            hazirlik = try {
                val katalog = paketliKatalog()
                _kaynaklar = withContext(Dispatchers.IO) {
                    TefsirKaynaklari(fs, platform.onbellekKlasoru, platform.ayarKlasoru, katalog)
                }
                katalogSurumu++
                HazirlikDurumu.Hazir
            } catch (e: Exception) {
                HazirlikDurumu.Hata(e.message ?: e.toString())
            }
        }
    }

    fun ayarlariDegistir(yeni: UygulamaAyarlari) {
        val eskiDil = ayarlar.dil
        ayarlar = yeni
        kapsam.launch(Dispatchers.IO) { ayarDeposu.yaz(yeni) }
        if (yeni.dil != eskiDil) platform.diliUygula(yeni.dil)
    }

    /** Tefsiri sabitler ya da sabitlemeyi kaldırır; ayar dosyasına kalıcı yazılır. */
    fun tefsirSabitlemeDegistir(kimlik: String) {
        ayarlariDegistir(ayarlar.sabitlemeDegistir(kimlik))
    }

    // --- Depolama ---

    /** Seçili yer; seçilmediyse hafıza kartı varsa o. Seçilen yer artık yoksa telefon hafızası. */
    val etkinDepolama: DepolamaYeri
        get() {
            val kokler = platform.depolamaKokleri()
            val secili = ayarlar.depolamaYeri
                ?: if (DepolamaYeri.HAFIZA_KARTI in kokler) DepolamaYeri.HAFIZA_KARTI else DepolamaYeri.TELEFON
            return if (secili in kokler) secili else DepolamaYeri.TELEFON
        }

    /** Ayarlarda hafıza kartı seçili ama kart takılı değil. */
    val secilenDepolamaYok: Boolean
        get() = ayarlar.depolamaYeri?.let { it !in platform.depolamaKokleri() } == true

    fun defterKoku(yer: DepolamaYeri = etkinDepolama): Path =
        (platform.depolamaKokleri()[yer] ?: platform.depolamaKokleri().getValue(DepolamaYeri.TELEFON)) / DEFTER_KLASORU

    val depo: DefterDeposu get() = DefterDeposu(fs, defterKoku())

    val hizliBelgeKlasoru: Path get() = defterKoku() / HIZLI_BELGE_KLASORU

    fun disaAktarici(): DisaAktarici = DisaAktarici(fs, kaynaklar, platform)

    /**
     * Defter klasörünü yeni yere taşır, başarılı olunca ayarı değiştirir.
     * Hata olursa ayar değişmez ve eski yerdeki defterler yerinde kalır.
     */
    suspend fun depolamayiTasi(yeni: DepolamaYeri, ilerleme: (TasimaIlerlemesi) -> Unit) {
        val eski = etkinDepolama
        if (eski == yeni) return
        withContext(Dispatchers.IO) { tasiyici.tasi(defterKoku(eski), defterKoku(yeni), ilerleme) }
        ayarlariDegistir(ayarlar.copy(depolamaYeri = yeni))
        defterlerDegisti()
    }

    fun defterlerDegisti() {
        defterlerSurumu++
    }

    fun katalogDegisti() {
        katalogSurumu++
    }

    // --- Arka plan üretimleri ---

    /**
     * Anahtar başına tek üretim çalışır. Uygulama arka plandaysa bitince
     * Aç ve Paylaş düğmeli bildirim gösterilir.
     */
    fun uretimBaslat(
        anahtar: String,
        /** Bildirimin başlığı ve metni; yalnız arka planda bitince çağrılır. */
        bildirim: suspend (List<Path>) -> Pair<String, String>,
        hataMetni: (Throwable) -> String,
        /** true: uygulama ön plandayken de bitiş bildirimi gösterilir (Hızlı Belge). */
        herZamanBildir: Boolean = false,
        is_: suspend ((Float) -> Unit) -> List<Path>,
    ) {
        if (uretimler[anahtar] is UretimDurumu.Suruyor) return
        uretimler[anahtar] = UretimDurumu.Suruyor(0f)
        uretimIsleri[anahtar] = kapsam.launch {
            runCatching { platform.bildirimIzniIste() }
            val sonuc = try {
                val dosyalar = is_ { uretimler[anahtar] = UretimDurumu.Suruyor(it) }
                UretimDurumu.Bitti(dosyalar)
            } catch (e: kotlinx.coroutines.CancellationException) {
                uretimler.remove(anahtar)
                throw e
            } catch (e: Throwable) {
                UretimDurumu.Hata(hataMetni(e))
            }
            uretimler[anahtar] = sonuc
            if (sonuc is UretimDurumu.Bitti && (herZamanBildir || !platform.onPlanda)) {
                runCatching {
                    val (baslik, metin) = bildirim(sonuc.dosyalar)
                    platform.uretimBildirimi(baslik, metin, sonuc.dosyalar)
                }
            }
        }
    }

    fun uretimiIptalEt(anahtar: String) {
        uretimIsleri.remove(anahtar)?.cancel()
        uretimler.remove(anahtar)
    }

    fun uretimiUnut(anahtar: String) {
        if (uretimler[anahtar] !is UretimDurumu.Suruyor) uretimler.remove(anahtar)
    }
}
