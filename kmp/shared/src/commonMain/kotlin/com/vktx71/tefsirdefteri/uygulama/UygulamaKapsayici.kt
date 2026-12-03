package com.vktx71.tefsirdefteri.uygulama

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.DefterDeposu
import com.vktx71.tefsirdefteri.cekirdek.DefterDosyasi
import com.vktx71.tefsirdefteri.kaynak.TefsirKaynaklari
import com.vktx71.tefsirdefteri.kaynak.paketliKatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path

/** Uzun süren bir üretimin durumu; ekran kapansa da kapsayıcıda yaşar. */
sealed interface UretimDurumu {
    data class Suruyor(val oran: Float) : UretimDurumu

    /** [uyarilar]: kitap üretildi ama eksik ya da hatalı kısım var; kullanıcıya açıkça gösterilir. */
    data class Bitti(val dosyalar: List<Path>, val uyarilar: List<String> = emptyList()) : UretimDurumu
    data class Hata(val mesaj: String) : UretimDurumu
}

/** Üretim işinin sonucu: üretilen dosyalar ve kullanıcıya gösterilecek uyarılar. */
data class UretimSonucu(val dosyalar: List<Path>, val uyarilar: List<String> = emptyList())

/** Kaynak kataloğunun yüklenme durumu. */
sealed interface HazirlikDurumu {
    data object Yukleniyor : HazirlikDurumu
    data object Hazir : HazirlikDurumu
    data class Hata(val mesaj: String) : HazirlikDurumu
}

/** Depolama taşımasının durumu; taşıma uygulama ölçeğinde sürer, ekran yalnız gözler. */
sealed interface TasimaDurumu {
    data class Suruyor(val ilerleme: TasimaIlerlemesi) : TasimaDurumu
    data object Bitti : TasimaDurumu

    /** Defterler yeni yerde, ama eski yerde [kalan] dosya silinemedi; temizlik yeniden denenebilir. */
    data class TemizlikEksik(val kalan: Int) : TasimaDurumu
    data class Hata(val mesaj: String) : TasimaDurumu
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
        private const val TASIMA_GUNLUGU = "depolama-tasima.json"
    }

    private val ayarDeposu = AyarDeposu(fs, platform.ayarKlasoru / AYAR_DOSYASI)
    val tasiyici = DefterTasiyici(fs, platform.ayarKlasoru / TASIMA_GUNLUGU)

    /** Defter yazıları, silmeler, üretimler (paylaşımlı) ile taşımanın (özel) eşgüdümü. */
    val depolamaKilidi = DepolamaKilidi()

    var ayarlar by mutableStateOf(ayarDeposu.oku())
        private set

    /** Son ayar kaydı diske yazılamadıysa true; Ayarlar ekranı uyarı ve yeniden deneme gösterir. */
    var ayarKayitHatasi by mutableStateOf(false)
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

    private class UretimIsi(val kimlik: Long, val job: Job)

    private val uretimIsleri = mutableStateMapOf<String, UretimIsi>()
    private var uretimSayaci = 0L

    var tasima by mutableStateOf<TasimaDurumu?>(null)
        private set
    private var tasimaIsi: Job? = null

    init {
        hazirla()
        yarimKalanTasimayiTamamla()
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

    // --- Ayarlar ---

    private val ayarYazici = Mutex()

    /**
     * Bellekteki son ayarları diske yazar. Tek yazıcı sırayla çalışır ve
     * her seferinde o anki son ayarları yazar; böylece geç biten eski bir
     * kayıt yenisinin üzerine yazamaz. İptal edilemez.
     */
    private suspend fun ayarlariDiskeYaz(): Boolean = withContext(NonCancellable + Dispatchers.IO) {
        ayarYazici.withLock {
            val ok = ayarDeposu.yaz(ayarlar)
            ayarKayitHatasi = !ok
            ok
        }
    }

    /**
     * Görünüm ayarları gibi anında uygulanan değişiklikler: bellekte hemen
     * geçerli olur, disk kaydı arka planda sıralanır. Dil ve depolama yeri
     * gibi diskle birlikte etkinleşmesi gerekenler yalnız [ayarlariKaydet]
     * ile değişir; burada her zaman güncel değerleri korunur (ekran eski
     * bir kopya gönderse de taşımanın yazdığı yer geri alınmaz).
     */
    fun ayarlariDegistir(yeni: UygulamaAyarlari) {
        ayarlar = yeni.copy(dil = ayarlar.dil, depolamaYeri = ayarlar.depolamaYeri)
        kapsam.launch { ayarlariDiskeYaz() }
    }

    /**
     * Ayarı diske yazar ve ancak yazma başarılıysa etkinleştirir; dil
     * değiştiyse platforma da uygulatır. Yazılamazsa bellekteki ayar eski
     * haline döner ve false döner. Çağıranın bağlamında (ana iş parçacığı)
     * dil uygulanır.
     */
    suspend fun ayarlariKaydet(yeni: UygulamaAyarlari): Boolean {
        val eski = ayarlar
        ayarlar = yeni
        val ok = ayarlariDiskeYaz()
        if (!ok) {
            if (ayarlar == yeni) ayarlar = eski
            return false
        }
        if (yeni.dil != eski.dil) platform.diliUygula(yeni.dil)
        return true
    }

    /** Ayar ekranındaki "yeniden dene": bellekteki son ayarları yeniden yazar. */
    fun ayarKaydiniYenidenDene() {
        kapsam.launch { ayarlariDiskeYaz() }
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
     * Eski bir depolama kökünün altındaki yolu etkin köke çevirir. Ekran
     * bir defter yolunu taşımadan önce almış olabilir; yazmadan hemen
     * önce (depolama kilidi içinde) bu yolla güncel konuma bağlanır.
     */
    fun guncelYol(yol: Path): Path {
        val etkin = defterKoku()
        if (yol == etkin || yol.toString().startsWith("$etkin/")) return yol
        for (kok in platform.depolamaKokleri().values.map { it / DEFTER_KLASORU }) {
            if (kok == etkin) continue
            if (yol == kok) return etkin
            if (yol.toString().startsWith("$kok/")) return etkin / yol.relativeTo(kok)
        }
        return yol
    }

    /**
     * Defter deposuna yazan ya da okuyan işi depolama kilidi altında, Girdi/Çıktı
     * iş parçacığında çalıştırır. Taşıma sürüyorsa bitmesini bekler; blok
     * yolları kilidin içinde hesaplamalıdır ([depo], [guncelYol]).
     */
    suspend fun <T> depolamada(blok: suspend () -> T): T =
        depolamaKilidi.paylasimli { withContext(Dispatchers.IO) { blok() } }

    private val defterKilitleriKilidi = Mutex()
    private val defterKilitleri = mutableMapOf<Path, Mutex>()

    private suspend fun defterKilidi(yol: Path): Mutex =
        defterKilitleriKilidi.withLock { defterKilitleri.getOrPut(yol) { Mutex() } }

    /** Defter dosyasını okur; yol taşımadan önce alındıysa güncel köke çevrilir. */
    suspend fun defterAc(yol: Path): DefterDosyasi = depolamada {
        val g = guncelYol(yol)
        defterKilidi(g).withLock { depo.ac(g) }
    }

    /**
     * Defteri kaydeder. Aynı defterin okuma, çakışma denetimi, yedek ve
     * atomik değiştirme adımları yol başına sıralıdır; iki kayıt aynı
     * disk özeti üzerinden yarışmaz.
     */
    suspend fun defterKaydet(dosya: DefterDosyasi, defter: Defter): DefterDosyasi = depolamada {
        val g = guncelYol(dosya.yol)
        defterKilidi(g).withLock { depo.kaydet(dosya.copy(yol = g), defter) }
    }

    /** Defteri siler (yalnız sahiplik işaretçisi olan klasör). */
    suspend fun defterSil(yol: Path): Boolean = depolamada {
        val g = guncelYol(yol)
        defterKilidi(g).withLock { depo.sil(depo.ac(g)) }
    }

    /**
     * Defter klasörünü yeni yere taşımayı başlatır. Taşıma uygulama
     * kapsamında sürer; ekrandan çıkmak onu kesmez. Sıra: doğrulanmış
     * kopya, yeni yerin kalıcı kaydı, eski kopyanın temizliği. Hata olursa
     * ayar değişmez ve eski yerdeki defterler yerinde kalır.
     */
    fun depolamayiTasi(yeni: DepolamaYeri) {
        if (tasimaIsi?.isActive == true) return
        tasima = TasimaDurumu.Suruyor(TasimaIlerlemesi(TasimaIlerlemesi.Asama.KOPYALANIYOR, 0, 0))
        tasimaIsi = kapsam.launch {
            tasima = try {
                depolamaKilidi.ozel {
                    withContext(Dispatchers.IO) {
                        // Önceki taşımanın yarım kalan temizliği varsa önce o biter
                        val bekleyen = tasiyici.temizligiYenidenDene()
                        if (bekleyen is TasimaSonucu.TemizlikEksik) {
                            throw TasimaHatasi("Önceki taşımanın eski kopyası temizlenemedi (${bekleyen.kalan} dosya)")
                        }
                        val eski = etkinDepolama
                        if (eski == yeni) return@withContext TasimaDurumu.Bitti
                        val sonuc = tasiyici.tasi(
                            kaynak = defterKoku(eski),
                            hedef = defterKoku(yeni),
                            yeniYer = yeni,
                            ayariKaydet = { yer -> ayarlariKaydet(ayarlar.copy(depolamaYeri = yer)) },
                        ) { tasima = TasimaDurumu.Suruyor(it) }
                        sonucDurumu(sonuc)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                TasimaDurumu.Hata(e.message ?: e::class.simpleName.orEmpty())
            } finally {
                defterlerDegisti()
            }
        }
    }

    /** Eski yerde kalan dosyaların silinmesini yeniden dener. */
    fun tasimaTemizliginiYenidenDene() {
        if (tasimaIsi?.isActive == true) return
        tasimaIsi = kapsam.launch {
            tasima = try {
                depolamaKilidi.ozel {
                    withContext(Dispatchers.IO) { tasiyici.temizligiYenidenDene()?.let(::sonucDurumu) ?: TasimaDurumu.Bitti }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                TasimaDurumu.Hata(e.message ?: e::class.simpleName.orEmpty())
            }
        }
    }

    fun tasimaDurumunuUnut() {
        if (tasima !is TasimaDurumu.Suruyor) tasima = null
    }

    private fun sonucDurumu(s: TasimaSonucu): TasimaDurumu = when (s) {
        TasimaSonucu.Tamamlandi -> TasimaDurumu.Bitti
        is TasimaSonucu.TemizlikEksik -> TasimaDurumu.TemizlikEksik(s.kalan)
    }

    /** Süreç taşıma sırasında sonlandıysa işlem günlüğüne göre geri alır ya da temizliği bitirir. */
    private fun yarimKalanTasimayiTamamla() {
        if (tasiyici.bekleyenGunluk() == null) return
        tasimaIsi = kapsam.launch {
            val sonuc = runCatching {
                depolamaKilidi.ozel {
                    withContext(Dispatchers.IO) {
                        tasiyici.yarimKalaniTamamla(ayarlar.depolamaYeri) { yer -> ayarlariKaydet(ayarlar.copy(depolamaYeri = yer)) }
                    }
                }
            }.getOrNull()
            if (sonuc is TasimaSonucu.TemizlikEksik) tasima = sonucDurumu(sonuc)
            defterlerDegisti()
        }
    }

    // --- Ekran modelleri ---

    private val ekranModelleri = mutableMapOf<String, Any>()

    /**
     * Ekrandan uzun yaşaması gereken taslak modeli (sihirbaz, Hızlı Belge).
     * Etkinlik yeniden kurulsa da aynı nesne döner; bkz. ui.rememberTaslakModeli.
     */
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> ekranModeli(anahtar: String, yeni: () -> T): T = ekranModelleri.getOrPut(anahtar, yeni) as T

    /** Taslak işini bitiren ekran (sihirbaz kapanınca) modeli bırakır; bir sonraki açılış boş başlar. */
    fun ekranModeliniBirak(anahtar: String) {
        ekranModelleri.remove(anahtar)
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
     *
     * Her deneme kimlik alır ve yalnız kendi durumunu değiştirir: iptal
     * edilen eski denemenin bitişi yenisinin durumunu silemez. Aynı anahtarla
     * yeni deneme, eskisi tamamen durana kadar bekler; böylece aynı hedef
     * dosyalara iki deneme birden yazmaz. [is_] defter klasörüne yazan
     * kısmını [depolamada] içinde çalıştırmalıdır: taşıma sürüyorsa
     * bitmesi beklenir ve çıktı yolu güncel köke göre hesaplanır.
     */
    fun uretimBaslat(
        anahtar: String,
        /** Bildirimin başlığı ve metni; yalnız arka planda bitince çağrılır. */
        bildirim: suspend (List<Path>) -> Pair<String, String>,
        hataMetni: (Throwable) -> String,
        /** true: uygulama ön plandayken de bitiş bildirimi gösterilir (Hızlı Belge). */
        herZamanBildir: Boolean = false,
        is_: suspend ((Float) -> Unit) -> UretimSonucu,
    ) {
        if (uretimler[anahtar] is UretimDurumu.Suruyor) return
        val onceki = uretimIsleri[anahtar]?.job
        val kimlik = ++uretimSayaci
        fun sahibim() = uretimIsleri[anahtar]?.kimlik == kimlik
        fun yaz(d: UretimDurumu) { if (sahibim()) uretimler[anahtar] = d }

        uretimler[anahtar] = UretimDurumu.Suruyor(0f)
        // Bildirim izni üretimi bekletmez; izin istemi ayrı yürür
        kapsam.launch { runCatching { platform.bildirimIzniIste() } }
        val job = kapsam.launch(start = CoroutineStart.LAZY) {
            try {
                onceki?.cancel()
                onceki?.join()
                val sonuc = try {
                    val s = is_ { yaz(UretimDurumu.Suruyor(it)) }
                    UretimDurumu.Bitti(s.dosyalar, s.uyarilar)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    UretimDurumu.Hata(hataMetni(e))
                }
                yaz(sonuc)
                if (sonuc is UretimDurumu.Bitti && sahibim() && (herZamanBildir || !platform.onPlanda)) {
                    runCatching {
                        val (baslik, metin) = bildirim(sonuc.dosyalar)
                        platform.uretimBildirimi(baslik, metin, sonuc.dosyalar)
                    }
                }
            } catch (e: CancellationException) {
                if (sahibim()) uretimler.remove(anahtar)
                throw e
            } finally {
                if (sahibim()) uretimIsleri.remove(anahtar)
            }
        }
        uretimIsleri[anahtar] = UretimIsi(kimlik, job)
        job.start()
    }

    /** Üretimi iptal eder; durum hemen kalkar, iş kaydı iş tamamen durunca silinir. */
    fun uretimiIptalEt(anahtar: String) {
        uretimIsleri[anahtar]?.job?.cancel()
        uretimler.remove(anahtar)
    }

    fun uretimiUnut(anahtar: String) {
        if (uretimler[anahtar] !is UretimDurumu.Suruyor) uretimler.remove(anahtar)
    }
}
