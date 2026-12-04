package com.vktx71.tefsirdefteri.cli

import com.vktx71.tefsirdefteri.cekirdek.DefterDeposu
import com.vktx71.tefsirdefteri.kaynak.TefsirKaynaklari
import com.vktx71.tefsirdefteri.kaynak.paketliKatalog
import com.vktx71.tefsirdefteri.uygulama.AyarDeposu
import com.vktx71.tefsirdefteri.uygulama.DepolamaYeri
import com.vktx71.tefsirdefteri.uygulama.MasaustuPlatformHizmetleri
import com.vktx71.tefsirdefteri.uygulama.UygulamaAyarlari
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import java.io.PrintStream
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

/** Komutların yazdığı yer; testlerde belleğe yönlendirilir. */
interface Cikti {
    /** Standart çıktıya bir satır. */
    fun yaz(metin: String = "")

    /** Standart hataya bir satır. */
    fun hata(metin: String)
}

/** Konsol çıktısı; UTF-8 yazar. */
class SistemCiktisi(
    private val cikis: PrintStream = PrintStream(System.out, true, Charsets.UTF_8),
    private val hataCikisi: PrintStream = PrintStream(System.err, true, Charsets.UTF_8),
) : Cikti {
    override fun yaz(metin: String) = cikis.println(metin)
    override fun hata(metin: String) = hataCikisi.println(metin)
}

/** Belleğe yazan çıktı (testler ve gömülü kullanım). */
class BellekCiktisi : Cikti {
    private val _cikis = StringBuilder()
    private val _hata = StringBuilder()
    val cikis: String get() = synchronized(this) { _cikis.toString() }
    val hatalar: String get() = synchronized(this) { _hata.toString() }

    override fun yaz(metin: String) { synchronized(this) { _cikis.appendLine(metin) } }
    override fun hata(metin: String) { synchronized(this) { _hata.appendLine(metin) } }
}

/**
 * Komut satırının bağımlılıkları. Klasörler masaüstü uygulamasıyla
 * aynıdır ([MasaustuPlatformHizmetleri]); böylece komut satırında
 * oluşturulan defter arayüzde de görünür. Kaynak kataloğu ilk
 * kullanımda (eşzamanlı) yüklenir; kataloğa ihtiyacı olmayan komutlar
 * onu hiç yüklemez.
 */
class CliOrtami(
    val platform: MasaustuPlatformHizmetleri,
    val fs: FileSystem = FileSystem.SYSTEM,
    kaynaklarKur: ((CliOrtami) -> TefsirKaynaklari)? = null,
) {
    companion object {
        /** [UygulamaKapsayici] içindeki ayar dosyasıyla aynı ad. */
        const val AYAR_DOSYASI = "ayarlar.json"
    }

    val kaynaklar: TefsirKaynaklari by lazy {
        kaynaklarKur?.invoke(this) ?: runBlocking {
            TefsirKaynaklari(fs, onbellekKoku, platform.ayarKlasoru, paketliKatalog())
        }
    }

    /**
     * Varsayılan defter kökü: arayüzdeki "Defterler" klasörü; Ayarlar'da
     * başka bir defter klasörü seçildiyse o.
     */
    val defterKoku: Path
        get() = ayarlar().defterKlasoru?.toPath()
            ?: (platform.depolamaKokleri().getValue(DepolamaYeri.TELEFON) / UygulamaKapsayici.DEFTER_KLASORU)

    /** Önbellek: Ayarlar'da seçilen klasör, yoksa platformun varsayılanı. */
    val onbellekKoku: Path
        get() = ayarlar().onbellekKlasoru?.toPath() ?: platform.onbellekKlasoru

    fun depo(kok: Path = defterKoku): DefterDeposu = DefterDeposu(fs, kok, sahiplikKaydi = platform.ayarKlasoru / DefterDeposu.SAHIPLIK_DOSYASI)

    private val ayarDeposu = AyarDeposu(fs, platform.ayarKlasoru / AYAR_DOSYASI)

    fun ayarlar(): UygulamaAyarlari = ayarDeposu.oku()

    /** Kaydedemezse [CliHatasi]. */
    fun ayarlariKaydet(yeni: UygulamaAyarlari) {
        if (!ayarDeposu.yaz(yeni)) throw CliHatasi("Ayarlar kaydedilemedi: ${platform.ayarKlasoru / AYAR_DOSYASI}")
    }
}

/** Kullanıcıya "HATA: ..." olarak gösterilen, iz dökümü basılmayan hata. */
class CliHatasi(mesaj: String, val kod: Int = 1) : Exception(mesaj)
