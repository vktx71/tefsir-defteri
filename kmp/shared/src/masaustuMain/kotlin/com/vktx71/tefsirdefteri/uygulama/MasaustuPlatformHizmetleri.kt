package com.vktx71.tefsirdefteri.uygulama

import com.vktx71.tefsirdefteri.disaaktarma.MasaustuPdfUretici
import com.vktx71.tefsirdefteri.kapak.KapakUretici
import com.vktx71.tefsirdefteri.kapak.MasaustuGorselIsleyici
import com.vktx71.tefsirdefteri.kapak.MasaustuKapakCizici
import com.vktx71.tefsirdefteri.kaynak.DepoIceAktarici
import java.awt.Desktop
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import okio.source

/** Masaüstü klasörleri: ayar, önbellek ve defter kökü. */
data class MasaustuKlasorleri(val ayar: Path, val onbellek: Path, val veri: Path) {
    companion object {
        private const val AD = "tefsir-defteri-kmp"

        /**
         * Linux'ta XDG, Windows'ta APPDATA/LOCALAPPDATA. Python sürümünün
         * klasörlerinden ayrıdır; iki sürüm birbirinin dosyasını bozmaz.
         * TEFSIR_DEFTERI_KOK ortam değişkeni verilirse hepsi onun altına
         * kurulur (taşınabilir kullanım ve testler). TEFSIR_DEFTERI_VERI
         * yalnız defter kökünü değiştirir: Flatpak başlatıcısı defterleri
         * ve dışa aktarılan belgeleri kullanıcının Belgeler klasörüne
         * koymak için kullanır.
         */
        fun bul(ortam: Map<String, String> = System.getenv(), ev: String = System.getProperty("user.home")): MasaustuKlasorleri =
            temelKlasorler(ortam, ev).let { k ->
                ortam["TEFSIR_DEFTERI_VERI"]?.takeIf { it.isNotBlank() }
                    ?.let { k.copy(veri = File(it).absoluteFile.toOkioPath()) } ?: k
            }

        private fun temelKlasorler(ortam: Map<String, String>, ev: String): MasaustuKlasorleri {
            ortam["TEFSIR_DEFTERI_KOK"]?.takeIf { it.isNotBlank() }?.let { k ->
                val kok = File(k).absoluteFile.toOkioPath()
                return MasaustuKlasorleri(kok / "ayarlar", kok / "onbellek", kok / "veri")
            }
            val windows = System.getProperty("os.name").orEmpty().lowercase().startsWith("windows")
            fun ortamYolu(ad: String, yedek: String): File =
                File(ortam[ad]?.takeIf { it.isNotBlank() } ?: File(ev, yedek).path)
            return if (windows) {
                val roaming = ortamYolu("APPDATA", "AppData/Roaming")
                val yerel = ortamYolu("LOCALAPPDATA", "AppData/Local")
                MasaustuKlasorleri(
                    File(roaming, "TefsirDefteriKMP").toOkioPath(),
                    File(yerel, "TefsirDefteriKMP/onbellek").toOkioPath(),
                    File(yerel, "TefsirDefteriKMP").toOkioPath(),
                )
            } else {
                MasaustuKlasorleri(
                    File(ortamYolu("XDG_CONFIG_HOME", ".config"), AD).toOkioPath(),
                    File(ortamYolu("XDG_CACHE_HOME", ".cache"), AD).toOkioPath(),
                    File(ortamYolu("XDG_DATA_HOME", ".local/share"), AD).toOkioPath(),
                )
            }
        }
    }
}

/**
 * Masaüstü (Linux, Windows) ve komut satırı gerçeklemesi. Pencereye
 * bağlı işler (dosya seçici, bildirim) kancalarla verilir; komut satırı
 * kancaları boş bırakır.
 */
open class MasaustuPlatformHizmetleri(
    override val surum: String,
    val klasorler: MasaustuKlasorleri = MasaustuKlasorleri.bul(),
) : PlatformHizmetleri {
    override val ayarKlasoru: Path get() = klasorler.ayar
    override val onbellekKlasoru: Path get() = klasorler.onbellek
    override val yerelKaynakKlasoru: Path get() = klasorler.veri / "yerel-kaynaklar"

    /** Masaüstünde tek depolama yeri vardır. */
    override fun depolamaKokleri(): Map<DepolamaYeri, Path> = mapOf(DepolamaYeri.TELEFON to klasorler.veri)

    /** Hafıza kartı ya da telefon hafızası seçimi masaüstünde yoktur. */
    override val depolamaYeriSecilebilir: Boolean get() = false

    /** Masaüstünde defter ve önbellek klasörü Ayarlar'dan seçilir. */
    override val klasorSecilebilir: Boolean get() = true

    @Volatile private var ekKokler: List<Path> = emptyList()

    override fun ekIzinliKokleriAyarla(kokler: List<Path>) {
        ekKokler = kokler.toList()
    }

    override suspend fun klasorSec(baslik: String): Path? =
        dosyaSecici?.invoke(baslik, emptyList(), true)?.absoluteFile?.toOkioPath()

    override suspend fun defterDosyasiSec(baslik: String): Path? =
        dosyaSecici?.invoke(baslik, listOf("tdp"), false)?.absoluteFile?.toOkioPath()

    override val pdfBasici: PdfBasici = MasaustuPdfUretici().basici()
    override val kapakUretici: KapakUretici = KapakUretici(MasaustuKapakCizici(), MasaustuGorselIsleyici(), FileSystem.SYSTEM)

    /** Pencere odakta mı; masaüstü uygulaması günceller. */
    @Volatile var odakta: Boolean = true
    override val onPlanda: Boolean get() = odakta

    /** Üretim bitince gösterilecek bildirim (başlık, metin, dosyalar). */
    var bildirimGosterici: ((String, String, List<Path>) -> Unit)? = null

    /** Görsel dosyası seçtirir; null ise seçim yok. */
    var dosyaSecici: (suspend (baslik: String, uzantilar: List<String>, klasorMu: Boolean) -> File?)? = null

    private fun izinli(yol: Path): DosyaIslemSonucu? {
        val f = File(yol.toString())
        if (!f.exists()) return DosyaIslemSonucu.DOSYA_YOK
        val kanonik = runCatching { f.canonicalFile.toOkioPath() }.getOrNull() ?: return DosyaIslemSonucu.HATA
        fun kanonikKok(p: Path): Path = runCatching { File(p.toString()).canonicalFile.toOkioPath() }.getOrDefault(p)
        // Varsayılan defter klasörü, seçilmiş defter klasörü ve dışarıdan açılmış defterlerin klasörleri
        val kokler = PaylasimDenetimi.izinliKokler(depolamaKokleri().values.map(::kanonikKok)) + ekKokler.map(::kanonikKok)
        return if (PaylasimDenetimi.izinliKok(kanonik, kokler) == null) DosyaIslemSonucu.IZIN_YOK else null
    }

    override fun dosyayiAc(yol: Path): DosyaIslemSonucu {
        izinli(yol)?.let { return it }
        return sistemleAc(File(yol.toString()))
    }

    /** Masaüstünde paylaşım, dosyaların bulunduğu klasörü açmaktır. */
    override fun paylas(yollar: List<Path>): DosyaIslemSonucu {
        if (yollar.isEmpty()) return DosyaIslemSonucu.DOSYA_YOK
        for (y in yollar) izinli(y)?.let { return it }
        val klasor = File(yollar.first().toString()).absoluteFile.parentFile ?: return DosyaIslemSonucu.HATA
        return sistemleAc(klasor)
    }

    protected open fun sistemleAc(f: File): DosyaIslemSonucu {
        val d = runCatching { if (Desktop.isDesktopSupported()) Desktop.getDesktop() else null }.getOrNull()
        if (d != null && d.isSupported(Desktop.Action.OPEN)) {
            if (runCatching { d.open(f) }.isSuccess) return DosyaIslemSonucu.TAMAM
        }
        val windows = System.getProperty("os.name").orEmpty().lowercase().startsWith("windows")
        val komut = if (windows) listOf("explorer", f.path) else listOf("xdg-open", f.path)
        return runCatching { ProcessBuilder(komut).inheritIO().start() }
            .fold({ DosyaIslemSonucu.TAMAM }, { DosyaIslemSonucu.UYGULAMA_YOK })
    }

    override fun uretimBildirimi(baslik: String, metin: String, yollar: List<Path>) {
        bildirimGosterici?.invoke(baslik, metin, yollar)
    }

    override suspend fun bildirimIzniIste() = Unit

    override suspend fun gorselSec(): ByteArray? {
        val f = dosyaSecici?.invoke("Görsel", listOf("png", "jpg", "jpeg", "webp"), false) ?: return null
        return withContext(Dispatchers.IO) {
            if (f.length() > com.vktx71.tefsirdefteri.kapak.KapakDosyasi.EN_BUYUK_BAYT) {
                throw com.vktx71.tefsirdefteri.kapak.KapakBoyutHatasi(com.vktx71.tefsirdefteri.kapak.KapakDosyasi.EN_BUYUK_BAYT)
            }
            f.readBytes()
        }
    }

    override suspend fun kaynakDeposuSec(tur: KaynakSecimTuru, hedefKlasor: Path): Path? {
        val f = when (tur) {
            KaynakSecimTuru.KLASOR -> dosyaSecici?.invoke("Kaynak klasörü", emptyList(), true)
            KaynakSecimTuru.ZIP -> dosyaSecici?.invoke("Kaynak ZIP", listOf("zip"), false)
        } ?: return null
        return kaynakDeposunuAktar(f, tur, hedefKlasor)
    }

    /** Seçilmiş klasör ya da ZIP'i sınırlı ve iptal edilebilir biçimde içe aktarır. */
    suspend fun kaynakDeposunuAktar(f: File, tur: KaynakSecimTuru, hedefKlasor: Path): Path = withContext(Dispatchers.IO) {
        val is_: Job = coroutineContext.job
        DepoIceAktarici(FileSystem.SYSTEM, hedefKlasor, denetle = { is_.ensureActive() }).aktar { o ->
            when (tur) {
                KaynakSecimTuru.KLASOR -> klasoruKopyala(o, f, emptyList())
                KaynakSecimTuru.ZIP -> ZipInputStream(f.inputStream().buffered()).use { z ->
                    val kaynak = z.source()
                    while (true) {
                        val girdi = z.nextEntry ?: break
                        val parcalar = DepoIceAktarici.parcalara(girdi.name)
                        if (parcalar.isEmpty()) continue
                        if (girdi.isDirectory) o.klasor(parcalar) else o.dosya(parcalar, kaynak)
                    }
                }
            }
        }
    }

    private fun klasoruKopyala(o: DepoIceAktarici.Oturum, klasor: File, ust: List<String>) {
        val cocuklar = klasor.listFiles() ?: throw IOException("Klasör okunamadı: $klasor")
        for (c in cocuklar.sortedBy { it.name }) {
            // Sembolik bağlantı izlenmez: depo dışına çıkılmasın
            if (java.nio.file.Files.isSymbolicLink(c.toPath())) continue
            val yol = ust + c.name
            if (c.isDirectory) {
                o.klasor(yol)
                klasoruKopyala(o, c, yol)
            } else {
                c.inputStream().use { o.dosya(yol, it.source()) }
            }
        }
    }

    override fun diliUygula(dil: UygulamaDili) {
        Locale.setDefault(Locale.forLanguageTag(dil.etiket))
    }
}
