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
import okio.Path.Companion.toPath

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

    /** Önbellek taşınmadan önce süren indirme durdurulamadı; hiçbir şey değişmedi. */
    data object OnbellekMesgul : TasimaDurumu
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
    /** Bu oturumda kullanıcının seçtiği çıktı klasörleri (Hızlı Belge kayıt yeri); init içinde de okunur. */
    private val oturumKlasorleri = mutableSetOf<Path>()

    companion object {
        const val DEFTER_KLASORU = "Defterler"
        const val HIZLI_BELGE_KLASORU = "Hizli-Belgeler"
        private const val AYAR_DOSYASI = "ayarlar.json"
        private const val TASIMA_GUNLUGU = "depolama-tasima.json"
        private const val DEFTER_KLASORU_GUNLUGU = "klasor-tasima-defter.json"
        private const val ONBELLEK_KLASORU_GUNLUGU = "klasor-tasima-onbellek.json"
        private const val ONBELLEK_YER_GUNLUGU = "depolama-tasima-onbellek.json"
        private const val YEREL_KAYNAK_YER_GUNLUGU = "depolama-tasima-yerel-kaynak.json"
        /** Android: hafıza kartındaki önbellek ve yerel kaynak klasörleri. */
        const val KART_ONBELLEK_KLASORU = "onbellek"
        const val KART_YEREL_KAYNAK_KLASORU = "yerel-kaynaklar"
        /** Önbellekte uygulamanın dokunduğu tek alt klasör (Python `<cache_dir>/sources`). */
        const val ONBELLEK_ALT_KLASORU = "sources"
    }

    /** Taşınan içerik; Ayarlar ekranı ilerleme ve sonuç metnini buna göre yazar. */
    enum class TasimaKonusu { DEFTER, ONBELLEK, YEREL_KAYNAK }

    /** Ayarlar'dan seçilebilen klasörler (masaüstü). */
    enum class KlasorTuru { DEFTER, ONBELLEK }

    private val ayarDeposu = AyarDeposu(fs, platform.ayarKlasoru / AYAR_DOSYASI)
    val tasiyici = DefterTasiyici(fs, platform.ayarKlasoru / TASIMA_GUNLUGU)
    private val klasorTasiyicilari = mapOf(
        KlasorTuru.DEFTER to DefterTasiyici(fs, platform.ayarKlasoru / DEFTER_KLASORU_GUNLUGU),
        KlasorTuru.ONBELLEK to DefterTasiyici(fs, platform.ayarKlasoru / ONBELLEK_KLASORU_GUNLUGU),
    )
    /** Android depolama taşımasında önbellek ve yerel kaynak klasörlerinin taşıyıcıları. */
    private val onbellekYerTasiyici = DefterTasiyici(fs, platform.ayarKlasoru / ONBELLEK_YER_GUNLUGU)
    private val yerelKaynakYerTasiyici = DefterTasiyici(fs, platform.ayarKlasoru / YEREL_KAYNAK_YER_GUNLUGU)

    /** Defter klasörü değişince eski köklerden yenilerine eşleme; açık defter oturumları yolu buradan günceller. */
    private val tasinanDefterKokleri = mutableListOf<Pair<Path, Path>>()

    /** Defter yazıları, silmeler, üretimler (paylaşımlı) ile taşımanın (özel) eşgüdümü. */
    val depolamaKilidi = DepolamaKilidi()

    /** İndirmeler (paylaşımlı) ile önbellek temizliği ve taşımasının (özel) eşgüdümü. */
    val onbellekKilidi = DepolamaKilidi()

    /** Süren arka plan indirmeleri; önbellek temizliği ve taşıması öncesinde durdurulur. */
    val indirmeKaydi = IndirmeKaydi()

    /** Oturumdaki ilk arka plan indirmesinde ayrıntı ipucu gösterildi mi (Python ilk indirme balonu). */
    var ilkIndirmeIpucuGosterildi = false

    /** Uygulama içi güncelleyici (açılışta ve Yardım menüsünden denetim). */
    val guncelleme by lazy { com.vktx71.tefsirdefteri.ui.giris.GuncellemeModeli(this) }

    /** Ayarlar'daki toplu tefsir indirmesi; ekran kapansa da uygulama boyunca sürer. */
    val topluIndirme by lazy { com.vktx71.tefsirdefteri.ui.giris.TopluIndirmeModeli(this) }

    /** Önbellek temizliğinin sonucu; Ayarlar ekranı kullanıcıya bildirir. */
    sealed interface OnbellekTemizlemeSonucu {
        data object Tamam : OnbellekTemizlemeSonucu

        /** Süren indirme durdurulamadı; hiçbir dosya silinmedi. */
        data object Mesgul : OnbellekTemizlemeSonucu

        /** [kalan] dosya silinemedi ya da silme [mesaj] hatasıyla kesildi. */
        data class Hata(val kalan: Int, val mesaj: String?) : OnbellekTemizlemeSonucu
    }

    /**
     * Önbelleği temizler. Önce süren indirmeler durdurulup bitmeleri
     * beklenir; durmazlarsa hiçbir şey silinmez. Silinemeyen dosyalar
     * sonuçta bildirilir.
     */
    suspend fun onbellegiTemizle(): OnbellekTemizlemeSonucu {
        if (!indirmeKaydi.hepsiniDurdur()) return OnbellekTemizlemeSonucu.Mesgul
        return onbellekKilidi.ozel {
            withContext(Dispatchers.IO) {
                try {
                    val kalan = kaynaklar.onbellek.temizle()
                    if (kalan == 0) OnbellekTemizlemeSonucu.Tamam else OnbellekTemizlemeSonucu.Hata(kalan, null)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    OnbellekTemizlemeSonucu.Hata(0, e.message ?: e::class.simpleName)
                }
            }
        }
    }

    /** Ayar dosyası yoktu: ilk açılış (dil sistemden algılanır ve dosya hemen yazılır). */
    val ilkAcilis: Boolean = !fs.exists(platform.ayarKlasoru / AYAR_DOSYASI)

    var ayarlar by mutableStateOf(
        if (ilkAcilis) UygulamaAyarlari(dil = DilEslesmesi.ilkAcilisDili(platform.sistemDilEtiketleri()), dilSistemden = true)
        else ayarDeposu.oku().let { a ->
            // "Sistem dili" seçiliyse dil her açılışta sistemden yeniden bulunur
            if (a.dilSistemden) a.copy(dil = DilEslesmesi.ilkAcilisDili(platform.sistemDilEtiketleri())) else a
        },
    )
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

    /** Son (ya da süren) taşımanın konusu; ekran "defterler" ya da "önbellek" metnini seçer. */
    var tasimaKonusu by mutableStateOf(TasimaKonusu.DEFTER)
        private set
    private var tasimaIsi: Job? = null

    init {
        // İlk açılışta algılanan dil kalıcı olsun; Android etkinliği dili bu dosyadan okur.
        // Küçük dosya, başka iş başlamadan yazılır: arka plan işleriyle yarışmaz
        if (ilkAcilis) ayarKayitHatasi = !ayarDeposu.yaz(ayarlar)
        hazirla()
        yarimKalanTasimayiTamamla()
        yarimKalanKlasorTasimalariniTamamla()
        izinleriGuncelle()
    }

    fun hazirla() {
        hazirlik = HazirlikDurumu.Yukleniyor
        kapsam.launch {
            hazirlik = try {
                val katalog = paketliKatalog()
                _kaynaklar = withContext(Dispatchers.IO) {
                    TefsirKaynaklari(fs, onbellekKoku, platform.ayarKlasoru, katalog)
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
        ayarlar = yeni.copy(
            dil = ayarlar.dil,
            dilSistemden = ayarlar.dilSistemden,
            depolamaYeri = ayarlar.depolamaYeri,
            defterKlasoru = ayarlar.defterKlasoru,
            onbellekKlasoru = ayarlar.onbellekKlasoru,
            disDefterler = ayarlar.disDefterler,
            onbellekYeri = ayarlar.onbellekYeri,
            yerelKaynakYeri = ayarlar.yerelKaynakYeri,
            sonAcilmalar = ayarlar.sonAcilmalar,
            gizlenenDefterler = ayarlar.gizlenenDefterler,
        )
        kapsam.launch { ayarlariDiskeYaz() }
    }

    /** Ayarın bir alanını o anki son ayarlar üzerinden değiştirir (eski kopya gönderilemez). */
    private fun ayarGuncelle(f: (UygulamaAyarlari) -> UygulamaAyarlari) {
        val yeni = f(ayarlar)
        if (yeni == ayarlar) return
        ayarlar = yeni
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
        if (yeni.dilSistemden && !eski.dilSistemden) platform.sistemDiliniUygula(yeni.dil)
        else if (yeni.dil != eski.dil || (!yeni.dilSistemden && eski.dilSistemden)) platform.diliUygula(yeni.dil)
        return true
    }

    /**
     * Platformun kendi dil ayarı (Android 13+) değişti: ayar dosyasındaki
     * dil ona uydurulur. Platform dili zaten uygulanmış olduğundan
     * [PlatformHizmetleri.diliUygula] çağrılmaz.
     */
    fun platformDiliniEsitle(dil: UygulamaDili, sistemden: Boolean) {
        if (ayarlar.dil == dil && ayarlar.dilSistemden == sistemden) return
        ayarlar = ayarlar.copy(dil = dil, dilSistemden = sistemden)
        kapsam.launch { ayarlariDiskeYaz() }
    }

    /**
     * Ayarlar'daki dil seçimi: null "Sistem dili"dir (dil sistemden bulunur
     * ve sonraki açılışlarda da sistemi izler), değilse elle seçilen dil.
     */
    suspend fun diliSec(dil: UygulamaDili?): Boolean {
        val yeni = if (dil == null) {
            ayarlar.copy(dil = DilEslesmesi.ilkAcilisDili(platform.sistemDilEtiketleri()), dilSistemden = true)
        } else {
            ayarlar.copy(dil = dil, dilSistemden = false)
        }
        if (yeni == ayarlar) return true
        return ayarlariKaydet(yeni)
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
        secilmisKlasor(KlasorTuru.DEFTER) ?: varsayilanDefterKoku(yer)

    private fun varsayilanDefterKoku(yer: DepolamaYeri = etkinDepolama): Path =
        (platform.depolamaKokleri()[yer] ?: platform.depolamaKokleri().getValue(DepolamaYeri.TELEFON)) / DEFTER_KLASORU

    /**
     * Önbellek kökü: Ayarlar'da seçilen klasör (masaüstü), Android'de
     * hafıza kartına taşınmışsa karttaki klasör, yoksa platformun önbelleği.
     */
    val onbellekKoku: Path
        get() = secilmisKlasor(KlasorTuru.ONBELLEK) ?: kartKoku(ayarlar.onbellekYeri, KART_ONBELLEK_KLASORU) ?: platform.onbellekKlasoru

    /** Yerel kaynak kopyalarının kökü: Android'de hafıza kartına taşınmışsa karttaki klasör. */
    val yerelKaynakKoku: Path
        get() = kartKoku(ayarlar.yerelKaynakYeri, KART_YEREL_KAYNAK_KLASORU) ?: platform.yerelKaynakKlasoru

    /** Android: [yer] hafıza kartıysa ve kart takılıysa karttaki [alt] klasörü; değilse null (telefon). */
    private fun kartKoku(yer: DepolamaYeri?, alt: String): Path? {
        if (yer != DepolamaYeri.HAFIZA_KARTI || !platform.depolamaYeriSecilebilir) return null
        return platform.depolamaKokleri()[yer]?.let { it / alt }
    }

    /** [yer] için önbellek ya da yerel kaynak kökü (telefon: platformun klasörü). */
    private fun yerKoku(yer: DepolamaYeri, alt: String, telefon: Path): Path =
        kartKoku(yer, alt) ?: telefon

    /** Ayarlarda seçilmiş klasör; platform klasör seçimini desteklemiyorsa ya da seçilmediyse null. */
    fun secilmisKlasor(tur: KlasorTuru): Path? {
        if (!platform.klasorSecilebilir) return null
        val s = when (tur) {
            KlasorTuru.DEFTER -> ayarlar.defterKlasoru
            KlasorTuru.ONBELLEK -> ayarlar.onbellekKlasoru
        }
        return s?.takeIf { it.isNotBlank() }?.toPath()
    }

    /** Klasörün şu anki yeri (seçilmiş ya da varsayılan). */
    fun klasorYolu(tur: KlasorTuru): Path = when (tur) {
        KlasorTuru.DEFTER -> defterKoku()
        KlasorTuru.ONBELLEK -> onbellekKoku
    }

    /** Klasörün varsayılan yeri. */
    fun varsayilanKlasor(tur: KlasorTuru): Path = when (tur) {
        KlasorTuru.DEFTER -> varsayilanDefterKoku()
        KlasorTuru.ONBELLEK -> platform.onbellekKlasoru
    }

    val depo: DefterDeposu get() = depoIcin(defterKoku())

    /** [kok] altındaki defterler için depo; sahiplik kaydı ayar klasöründedir. */
    fun depoIcin(kok: Path): DefterDeposu = DefterDeposu(fs, kok, sahiplikKaydi = platform.ayarKlasoru / DefterDeposu.SAHIPLIK_DOSYASI)

    val hizliBelgeKlasoru: Path get() = defterKoku() / HIZLI_BELGE_KLASORU

    fun disaAktarici(): DisaAktarici = DisaAktarici(fs, kaynaklar, platform)

    /**
     * Eski bir depolama kökünün altındaki yolu etkin köke çevirir. Ekran
     * bir defter yolunu taşımadan önce almış olabilir; yazmadan hemen
     * önce (depolama kilidi içinde) bu yolla güncel konuma bağlanır.
     */
    fun guncelYol(yol: Path): Path {
        // Masaüstünde defter klasörü değiştirildiyse eski klasördeki yol yenisine bağlanır (sırayla)
        var yol = yol
        for ((eski, yeni) in tasinanDefterKokleri) {
            if (yol == eski) yol = yeni
            else if (yol.toString().startsWith("$eski/") || yol.toString().startsWith("$eski\\")) yol = yeni / yol.relativeTo(eski)
        }
        val etkin = defterKoku()
        if (yol == etkin || yol.toString().startsWith("$etkin/")) return yol
        // Masaüstünde tek depolama kökü vardır; seçilmiş klasör dışındaki yol (dış defter) olduğu gibi kalır
        if (platform.klasorSecilebilir) return yol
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

    /**
     * Defteri siler; bozuk defter de silinebilir. Klasör uygulamanınsa
     * bütün klasör, değilse yalnız defter dosyası gider
     * ([DefterDeposu.klasorSahipliMi]).
     */
    suspend fun defterSil(yol: Path): Boolean = depolamada {
        val g = guncelYol(yol)
        defterKilidi(g).withLock { depo.sil(g) != null }
    }.also { if (it) disDefterKaldir(yol) }

    // --- Dışarıdan açılan defterler ---

    /**
     * Uygulama dışından açılması istenen defter (Android ACTION_VIEW).
     * Gezinme bunu görünce defteri açar ve [acilacakDefteriAl] ile temizler.
     */
    var acilacakDefter by mutableStateOf<Path?>(null)
        private set

    fun acilacakDefteriAl(): Path? = acilacakDefter.also { acilacakDefter = null }

    /** .tdp içeriğini defter klasörüne alır ve açılmak üzere işaretler (Android dosya ilişkilendirmesi). */
    suspend fun defterIceAktar(bayt: ByteArray): Path {
        val d = depolamada { depo.iceAktar(bayt) }
        defterlerDegisti()
        acilacakDefter = d.yol
        return d.yol
    }

    /** Defter, etkin defter klasörünün dışında mı. */
    fun disDefterMi(tdp: Path): Boolean {
        val kok = defterKoku().toString()
        val y = tdp.toString()
        return !(y.startsWith("$kok/") || y.startsWith("$kok\\"))
    }

    /**
     * Klasör dışından açılan defteri (Python'dan kalan ya da başka yerdeki
     * .tdp) listeye ekler: Defterler ekranında görünür, çıktıları açılıp
     * paylaşılabilir. Defter klasöründeki defter için bir şey yapmaz.
     */
    fun disDefterEkle(tdp: Path) {
        if (!disDefterMi(tdp)) return
        val s = tdp.toString()
        ayarGuncelle { a -> a.copy(disDefterler = (listOf(s) + (a.disDefterler - s)).take(UygulamaAyarlari.EN_COK_DIS_DEFTER)) }
        izinleriGuncelle()
        defterlerDegisti()
    }

    /** Defter açıldı: son açılma zamanı kaydedilir (karşılama listesi buna göre sıralanır). */
    fun defterAcildi(tdp: Path) {
        ayarGuncelle { it.defterAcildi(tdp.toString(), kotlin.time.Clock.System.now().toEpochMilliseconds()) }
    }

    /**
     * Defteri karşılama listesinden kaldırır, dosyaya dokunmaz (Python
     * "Son Projelerden Kaldır"). Dış defter kayıttan çıkar; defter
     * klasöründeki defter gizlenir ve yeniden açılınca listeye döner.
     */
    fun listedenKaldir(tdp: Path) {
        if (tdp.toString() in ayarlar.disDefterler) {
            disDefterKaldir(tdp)
            return
        }
        val s = tdp.toString()
        ayarGuncelle { a -> a.copy(gizlenenDefterler = (a.gizlenenDefterler - s) + s) }
        defterlerDegisti()
    }

    /** Gizlenen defterlerin hepsini listeye geri getirir. */
    fun gizlenenleriGoster() {
        if (ayarlar.gizlenenDefterler.isEmpty()) return
        ayarGuncelle { it.copy(gizlenenDefterler = emptyList()) }
        defterlerDegisti()
    }

    /** Dış defteri listeden kaldırır; dosyaya dokunmaz. */
    fun disDefterKaldir(tdp: Path) {
        val s = tdp.toString()
        if (s !in ayarlar.disDefterler) return
        ayarGuncelle { a -> a.copy(disDefterler = a.disDefterler - s) }
        izinleriGuncelle()
        defterlerDegisti()
    }

    /** Sihirbazda tam yönlendirmelerin yok sayılması istenen ve henüz uygulanmamış defterler. */
    private val tamYonlendirmeBekleyenler = mutableSetOf<String>()

    fun tamYonlendirmeBekle(tdp: Path) { tamYonlendirmeBekleyenler += tdp.toString() }
    fun tamYonlendirmeBekliyorMu(tdp: Path): Boolean = tdp.toString() in tamYonlendirmeBekleyenler
    fun tamYonlendirmeBeklemesiniKaldir(tdp: Path) { tamYonlendirmeBekleyenler -= tdp.toString() }

    /** Kullanıcının seçtiği çıktı klasörünü açma ve paylaşma izinlerine ekler. */
    fun ciktiKlasoruIzinle(klasor: Path) {
        if (oturumKlasorleri.add(klasor)) izinleriGuncelle()
    }

    /** Dosya açma ve paylaşma izinlerini seçilmiş klasör ve dış defterlerle günceller. */
    fun izinleriGuncelle() {
        val kokler = buildList {
            if (platform.klasorSecilebilir) add(defterKoku())
            addAll(oturumKlasorleri)
            for (d in ayarlar.disDefterler) d.toPath().parent?.takeIf { it.segments.size >= 2 }?.let(::add)
        }.distinct()
        platform.ekIzinliKokleriAyarla(kokler)
    }

    // --- Masaüstü klasör seçimi ---

    /**
     * Defter ya da önbellek klasörünü değiştirir. [yeni] null ise
     * varsayılana döner. [tasi] true ise sıra: içerik yeni klasöre kopyalanır
     * ve her dosya doğrulanır, yeni yer ayara kalıcı yazılır, en son eski
     * kopya silinir ([DefterTasiyici]). false ise hiçbir dosya taşınmaz,
     * yalnız ayar değişir (Python sürümünün klasörünü kullanmak için).
     * Hata olursa ayar değişmez, eski yerdeki dosyalar yerinde kalır.
     * Durum [tasima] ile izlenir.
     */
    fun klasoruDegistir(tur: KlasorTuru, yeni: Path?, tasi: Boolean, eskiyiSil: Boolean = false) {
        if (!platform.klasorSecilebilir || tasimaIsi?.isActive == true) return
        tasimaKonusu = if (tur == KlasorTuru.ONBELLEK) TasimaKonusu.ONBELLEK else TasimaKonusu.DEFTER
        tasima = TasimaDurumu.Suruyor(TasimaIlerlemesi(TasimaIlerlemesi.Asama.KOPYALANIYOR, 0, 0))
        tasimaIsi = kapsam.launch {
            // Önbellek değişecekse süren indirmeler önce durur; eski klasöre yazmayı sürdürmezler
            if (tur == KlasorTuru.ONBELLEK && !indirmeKaydi.hepsiniDurdur()) {
                tasima = TasimaDurumu.OnbellekMesgul
                return@launch
            }
            val kilit: suspend (suspend () -> TasimaDurumu) -> TasimaDurumu =
                if (tur == KlasorTuru.ONBELLEK) { b -> onbellekKilidi.ozel { b() } } else { b -> b() }
            tasima = try {
                kilit { depolamaKilidi.ozel {
                    withContext(Dispatchers.IO) {
                        val kaynak = klasorYolu(tur)
                        val hedef = yeni ?: varsayilanKlasor(tur)
                        if (hedef == kaynak) return@withContext TasimaDurumu.Bitti
                        klasorCakismasiniDenetle(kaynak, hedef)
                        val kaydet: suspend (Path) -> Boolean = { h -> klasorAyariniKaydet(tur, h) }
                        // Önbellekte yalnız uygulamanın "sources" alt klasörü taşınır ya da silinir;
                        // aynı klasördeki başka dosyalara dokunulmaz (Python cache_move_dialog)
                        val alt: (Path) -> Path = { tasinanAltKlasor(tur, it) }
                        val sonuc = if (!tasi) {
                            fs.createDirectories(hedef)
                            if (!kaydet(hedef)) throw TasimaHatasi("Klasör seçimi kaydedilemedi")
                            if (eskiyiSil && tur == KlasorTuru.ONBELLEK) {
                                tasima = TasimaDurumu.Suruyor(TasimaIlerlemesi(TasimaIlerlemesi.Asama.ESKISI_SILINIYOR, 0, 0))
                                eskiOnbellegiSil(alt(kaynak))
                            } else TasimaSonucu.Tamamlandi
                        } else {
                            val t = klasorTasiyicilari.getValue(tur)
                            t.temizligiYenidenDene()?.let {
                                if (it is TasimaSonucu.TemizlikEksik) {
                                    throw TasimaHatasi("Önceki taşımanın eski kopyası temizlenemedi (${it.kalan} dosya)")
                                }
                            }
                            t.tasi(alt(kaynak), alt(hedef), DepolamaYeri.TELEFON, ayariKaydet = { kaydet(hedef) }) { tasima = TasimaDurumu.Suruyor(it) }
                        }
                        klasorDegisti(tur, kaynak, hedef, tasindi = tasi)
                        sonucDurumu(sonuc)
                    }
                } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Ham (İngilizce) dosya sistemi iletisi gösterilmez; yerelleştirilebilir neden yazılır
                TasimaDurumu.Hata((e as? TasimaHatasi)?.message ?: DefterTasiyici.nedenMetni(e))
            } finally {
                defterlerDegisti()
            }
        }
    }

    /** Taşıyıcıya verilen klasör: önbellekte yalnız "sources" alt klasörü, defterde kökün kendisi. */
    private fun tasinanAltKlasor(tur: KlasorTuru, kok: Path): Path =
        if (tur == KlasorTuru.ONBELLEK) kok / ONBELLEK_ALT_KLASORU else kok

    /**
     * Eski önbelleğin "sources" klasörünü siler (Python "Taşıma, eski
     * önbelleği sil"). Silinemeyen dosyalar temizlik eksiği olarak döner.
     */
    private fun eskiOnbellegiSil(sources: Path): TasimaSonucu {
        if (fs.metadataOrNull(sources)?.isDirectory != true) return TasimaSonucu.Tamamlandi
        runCatching { fs.deleteRecursively(sources) }
        if (!fs.exists(sources)) return TasimaSonucu.Tamamlandi
        val kalan = runCatching { fs.listRecursively(sources).count { fs.metadataOrNull(it)?.isRegularFile == true } }.getOrDefault(1)
        return TasimaSonucu.TemizlikEksik(sources, kalan.coerceAtLeast(1))
    }

    /** Yeni klasör eskisinin içinde ya da onu kapsayan bir klasör olamaz; kopya kendi içine taşar. */
    private fun klasorCakismasiniDenetle(kaynak: Path, hedef: Path) {
        fun icindeMi(ic: Path, dis: Path): Boolean {
            val i = ic.normalized().toString().trimEnd('/', '\\')
            val d = dis.normalized().toString().trimEnd('/', '\\')
            return i == d || i.startsWith("$d/") || i.startsWith("$d\\")
        }
        if (icindeMi(hedef, kaynak) || icindeMi(kaynak, hedef)) {
            throw TasimaHatasi("Yeni klasör eskisinin içinde ya da onu içeren bir klasör olamaz: $hedef")
        }
        if (fs.metadataOrNull(hedef)?.let { !it.isDirectory } == true) throw TasimaHatasi("Seçilen yol bir klasör değil: $hedef")
    }

    private suspend fun klasorAyariniKaydet(tur: KlasorTuru, hedef: Path): Boolean {
        val deger = hedef.toString().takeIf { hedef != varsayilanKlasor(tur) }
        return ayarlariKaydet(
            when (tur) {
                KlasorTuru.DEFTER -> ayarlar.copy(defterKlasoru = deger)
                KlasorTuru.ONBELLEK -> ayarlar.copy(onbellekKlasoru = deger)
            },
        )
    }

    /** Ayar değiştikten sonra: defter yolları yeni köke bağlanır, önbellek kaynakları yeni klasörle kurulur. */
    private suspend fun klasorDegisti(tur: KlasorTuru, eski: Path, yeni: Path, tasindi: Boolean) {
        when (tur) {
            KlasorTuru.DEFTER -> {
                // Yalnız ayar değiştiyse eski defterler yerinde durur; açık oturumlar eski yola yazmaya devam eder
                if (tasindi) tasinanDefterKokleri += eski to yeni
                izinleriGuncelle()
            }
            KlasorTuru.ONBELLEK -> kaynaklariYenidenKur()
        }
    }

    /**
     * Kaynakları (önbellek kökü değişince) ekranı yükleniyor durumuna
     * düşürmeden yeniden kurar; açık defterler yeni önbellekten okur.
     */
    private suspend fun kaynaklariYenidenKur() {
        val katalog = _kaynaklar?.katalog ?: return
        _kaynaklar = withContext(Dispatchers.IO) { TefsirKaynaklari(fs, onbellekKoku, platform.ayarKlasoru, katalog) }
        katalogSurumu++
    }

    /** Günlükteki taşıma hedefinden ayara yazılacak kök (önbellekte "sources" üst klasörü). */
    internal fun gunlukHedefKoku(tur: KlasorTuru, hedef: Path): Path =
        if (tur == KlasorTuru.ONBELLEK && hedef.name == ONBELLEK_ALT_KLASORU) hedef.parent ?: hedef else hedef

    /** Süreç klasör taşıması sırasında sonlandıysa günlüğe göre geri alır ya da temizliği bitirir. */
    private fun yarimKalanKlasorTasimalariniTamamla() {
        val bekleyen = klasorTasiyicilari.filterValues { it.bekleyenGunluk() != null }
        if (bekleyen.isEmpty() || !platform.klasorSecilebilir) return
        kapsam.launch {
            for ((tur, t) in bekleyen) {
                val sonuc = runCatching {
                    depolamaKilidi.ozel {
                        withContext(Dispatchers.IO) {
                            t.yarimKalaniTamamla(
                                // Günlükteki hedef taşınan alt klasördür (önbellekte <kök>/sources);
                                // ayar ise kökü tutar: karşılaştırma ve geri yazma buna göre
                                ayarYeniMi = { g -> tasinanAltKlasor(tur, klasorYolu(tur)).toString() == g.hedef },
                                ayariUygula = { g -> klasorAyariniKaydet(tur, gunlukHedefKoku(tur, g.hedef.toPath())) },
                            )
                        }
                    }
                }.getOrNull()
                if (sonuc is TasimaSonucu.TemizlikEksik) tasima = sonucDurumu(sonuc)
                if (tur == KlasorTuru.ONBELLEK) runCatching { kaynaklariYenidenKur() }
            }
            izinleriGuncelle()
            defterlerDegisti()
        }
    }

    /**
     * Defter klasörünü yeni yere taşımayı başlatır. Taşıma uygulama
     * kapsamında sürer; ekrandan çıkmak onu kesmez. Sıra: doğrulanmış
     * kopya, yeni yerin kalıcı kaydı, eski kopyanın temizliği. Hata olursa
     * ayar değişmez ve eski yerdeki defterler yerinde kalır.
     */
    fun depolamayiTasi(yeni: DepolamaYeri) {
        if (tasimaIsi?.isActive == true) return
        tasimaKonusu = TasimaKonusu.DEFTER
        tasima = TasimaDurumu.Suruyor(TasimaIlerlemesi(TasimaIlerlemesi.Asama.KOPYALANIYOR, 0, 0))
        tasimaIsi = kapsam.launch {
            // Android: önbellek de taşınacağı için süren indirmeler önce durur
            if (platform.depolamaYeriSecilebilir && !indirmeKaydi.hepsiniDurdur()) {
                tasima = TasimaDurumu.OnbellekMesgul
                return@launch
            }
            tasima = try {
                onbellekKilidi.ozel { depolamaKilidi.ozel {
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
                        if (sonuc is TasimaSonucu.TemizlikEksik) return@withContext sonucDurumu(sonuc)
                        // Asıl disk alanını tutan önbellek ve yerel kaynak kopyaları da aynı yere gider (Madde 6)
                        ekVerileriTasi(yeni)
                    }
                } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                TasimaDurumu.Hata(e.message ?: e::class.simpleName.orEmpty())
            } finally {
                defterlerDegisti()
            }
        }
    }

    /**
     * Android: önbelleğin "sources" klasörünü ve yerel kaynak kopyalarını
     * [yeni] yere taşır. Her biri kendi işlem günlüğüyle doğrulanarak
     * kopyalanır; yeni yer ayara yazıldıktan sonra eskisi silinir. Yerel
     * kaynak kayıtlarındaki yollar yeni köke bağlanır. Çağıran önbellek ve
     * depolama kilitlerini tutar.
     */
    private suspend fun ekVerileriTasi(yeni: DepolamaYeri): TasimaDurumu {
        if (!platform.depolamaYeriSecilebilir) return TasimaDurumu.Bitti
        // Önbellek
        val eskiOnbellek = onbellekKoku
        val yeniOnbellek = yerKoku(yeni, KART_ONBELLEK_KLASORU, platform.onbellekKlasoru)
        if (eskiOnbellek != yeniOnbellek) {
            tasimaKonusu = TasimaKonusu.ONBELLEK
            tasima = TasimaDurumu.Suruyor(TasimaIlerlemesi(TasimaIlerlemesi.Asama.KOPYALANIYOR, 0, 0))
            onbellekYerTasiyici.temizligiYenidenDene()
            val s = onbellekYerTasiyici.tasi(
                eskiOnbellek / ONBELLEK_ALT_KLASORU, yeniOnbellek / ONBELLEK_ALT_KLASORU, yeni,
                ayariKaydet = { yer -> ayarlariKaydet(ayarlar.copy(onbellekYeri = yer.takeIf { it == DepolamaYeri.HAFIZA_KARTI })) },
            ) { tasima = TasimaDurumu.Suruyor(it) }
            kaynaklariYenidenKur()
            if (s is TasimaSonucu.TemizlikEksik) return sonucDurumu(s)
        }
        // Yerel kaynak kopyaları (kullanıcının başka yerdeki klasörleri kopyalanmaz)
        val eskiYerel = yerelKaynakKoku
        val yeniYerel = yerKoku(yeni, KART_YEREL_KAYNAK_KLASORU, platform.yerelKaynakKlasoru)
        if (eskiYerel != yeniYerel) {
            tasimaKonusu = TasimaKonusu.YEREL_KAYNAK
            tasima = TasimaDurumu.Suruyor(TasimaIlerlemesi(TasimaIlerlemesi.Asama.KOPYALANIYOR, 0, 0))
            yerelKaynakYerTasiyici.temizligiYenidenDene()
            val kayit = _kaynaklar?.yerelKaynaklar ?: com.vktx71.tefsirdefteri.kaynak.YerelKaynaklar(fs, platform.ayarKlasoru)
            val s = yerelKaynakYerTasiyici.tasi(
                eskiYerel, yeniYerel, yeni,
                ayariKaydet = { yer ->
                    val once = ayarlar
                    ayarlariKaydet(ayarlar.copy(yerelKaynakYeri = yer.takeIf { it == DepolamaYeri.HAFIZA_KARTI })) &&
                        (runCatching { kayit.kokuDegistir(eskiYerel, yeniYerel) }.isSuccess || run { ayarlariKaydet(once); false })
                },
            ) { tasima = TasimaDurumu.Suruyor(it) }
            _kaynaklar?.yenile()
            katalogDegisti()
            if (s is TasimaSonucu.TemizlikEksik) return sonucDurumu(s)
        }
        tasimaKonusu = TasimaKonusu.DEFTER
        return TasimaDurumu.Bitti
    }

    /** Eski yerde kalan dosyaların silinmesini yeniden dener. */
    fun tasimaTemizliginiYenidenDene() {
        if (tasimaIsi?.isActive == true) return
        tasimaIsi = kapsam.launch {
            tasima = try {
                depolamaKilidi.ozel {
                    withContext(Dispatchers.IO) {
                        val sonuclar = (listOf(tasiyici, onbellekYerTasiyici, yerelKaynakYerTasiyici) + klasorTasiyicilari.values)
                            .mapNotNull { it.temizligiYenidenDene() }
                        sonuclar.firstOrNull { it is TasimaSonucu.TemizlikEksik }?.let(::sonucDurumu) ?: TasimaDurumu.Bitti
                    }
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
        if (tasiyici.bekleyenGunluk() == null && onbellekYerTasiyici.bekleyenGunluk() == null) return
        tasimaIsi = kapsam.launch {
            val sonuc = runCatching {
                depolamaKilidi.ozel {
                    withContext(Dispatchers.IO) {
                        tasiyici.yarimKalaniTamamla(ayarlar.depolamaYeri) { yer -> ayarlariKaydet(ayarlar.copy(depolamaYeri = yer)) }
                            ?: onbellekYerTasiyici.yarimKalaniTamamla(ayarlar.onbellekYeri ?: DepolamaYeri.TELEFON) { yer ->
                                ayarlariKaydet(ayarlar.copy(onbellekYeri = yer.takeIf { it == DepolamaYeri.HAFIZA_KARTI }))
                            }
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
