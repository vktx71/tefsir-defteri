package com.vktx71.tefsirdefteri.masaustu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vktx71.tefsirdefteri.okuma.PanelDuzeni
import com.vktx71.tefsirdefteri.uygulama.UretimDurumu
import com.vktx71.tefsirdefteri.ui.defter.DefterModeli
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import okio.Path

/**
 * Gezinme yığınındaki bir defterin ekrandan bağımsız durumu: model,
 * uzun işlerin (indirme, dışa aktarma bekleyişi) kapsamı ve okuma
 * düzeni. Defterin üstüne Ayarlar ya da yeni defter sihirbazı açılınca
 * defter ekranı kompozisyondan çıkar; oturum yaşamaya devam eder, iş
 * iptal olmaz, dönüşte düzen, görünüm, ağaç araması ve açık düğümler
 * yerinde bulunur. Oturum ancak defter yığından çıkınca kapanır.
 */
class DefterOturumu(val k: UygulamaKapsayici, val yol: Path, kapsam: CoroutineScope? = null) {
    val model = DefterModeli(k, yol)

    /** Defterin uzun işleri; ekran değil oturum kapanınca iptal olur. */
    val kapsam: CoroutineScope = kapsam ?: CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** İlk yükleme ve "eksikleri indir" isteği yalnız bir kez yapılır. */
    var yuklendi = false

    /** Son okuma düzeni; ekran her değişiklikte yazar, kapanış kaydı buradan okur. */
    var duzen: PanelDuzeni? = null

    // Ekran durumları oturumda tutulur; ekran yeniden kurulunca kaldığı yerden sürer
    var gorunum by mutableStateOf(DefterGorunumu.OKUMA)
    var agacAcik by mutableStateOf(true)

    /** Bölücüyle ayarlanan ağaç genişliği (dp); null ise varsayılan (Madde 42). */
    var agacGenisligi by mutableStateOf<Float?>(null)

    /** Panel kimliğine göre bölücüyle ayarlanan pay; olmayan 1 sayılır. */
    val panelPaylari = androidx.compose.runtime.mutableStateMapOf<String, Float>()

    /** -1 ağaç, 0.. panel. */
    var odak by mutableStateOf(0)

    /** Kapanışta yarıda kalacak iş var mı: indirme ya da indirmeyi bekleyen dışa aktarma. */
    val isVar: Boolean get() = model.indirme.suruyor || model.disaAktarmaBekliyor

    /** Okuma düzenini ve açık düğümleri gecikmeyi beklemeden diske yazar. */
    suspend fun kaydet() {
        if (model.defter == null || model.saltOkunur) return
        // Kaydedilmemiş ad ve açıklama defter kapanırken kaybolmaz (Madde 13)
        if (model.bilgiTaslagiVar) runCatching { model.bilgiTaslaginiKaydet() }
        val d = duzen ?: return
        model.arayuzDurumunuKaydet(d.arayuzDurumuna(model.acikDugumler.toList()))
    }

    fun kapat() {
        kapsam.cancel()
    }
}

/**
 * Yığındaki defterlerin oturumları. Yığından çıkan defterin oturumu
 * son düzeni yazıldıktan sonra kapanır.
 */
class DefterOturumlari(private val yeniOturum: (Path) -> DefterOturumu) {
    private val acik = LinkedHashMap<Path, DefterOturumu>()

    val oturumlar: Collection<DefterOturumu> get() = acik.values

    fun al(yol: Path): DefterOturumu = acik.getOrPut(yol) { yeniOturum(yol) }

    /** Yığında artık bulunmayan defterlerin oturumlarını ayırır ve döndürür (kaydedip kapatmak çağırana düşer). */
    fun ayikla(yigin: List<MasaustuRota>): List<DefterOturumu> {
        val kalan = yigin.filterIsInstance<MasaustuRota.Defter>().map { it.yol }.toSet()
        val cikan = acik.filterKeys { it !in kalan }.values.toList()
        cikan.forEach { acik.remove(it.yol) }
        return cikan
    }

    /** Herhangi bir defterde ya da uygulama genelinde süren iş var mı. */
    fun isVar(k: UygulamaKapsayici): Boolean =
        acik.values.any { it.isVar } || k.uretimler.values.any { it is UretimDurumu.Suruyor }

    /**
     * Açık defterlerin son düzenini yazar; kaydedilemeyen defterlerin
     * "ad: hata" satırlarını döndürür (kapanışta kullanıcıya sorulur).
     */
    suspend fun hepsiniKaydet(): List<String> = acik.values.toList().mapNotNull { o ->
        val hata = runCatching { o.kaydet() }.exceptionOrNull()?.let { it.message ?: it.toString() } ?: o.model.sonKayitHatasi
        hata?.let { "${o.model.defter?.ad ?: o.yol.name}: $it" }
    }
}
