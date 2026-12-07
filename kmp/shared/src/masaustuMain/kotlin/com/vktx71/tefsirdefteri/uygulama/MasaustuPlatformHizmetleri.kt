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

/**
 * Masaüstü klasörleri: ayar, önbellek, uygulama verisi (yerel kaynak
 * kopyaları) ve defter deposunun kökü ([defter]; altında "Defterler").
 */
data class MasaustuKlasorleri(val ayar: Path, val onbellek: Path, val veri: Path, val defter: Path = veri) {
    companion object {
        private const val AD = "tefsir-defteri-kmp"
        /** Python sürümüyle aynı önbellek klasörü adı; düzen aynı olduğu için iki sürüm ortak kullanır. */
        const val BELGELER_ONBELLEK = "Tefsir Defteri Kaynaklar"
        /** Defterlerin Belgeler altındaki kökü (altında "Defterler" ve hızlı belgeler). */
        const val BELGELER_DEFTER = "Tefsir Defteri"

        /**
         * Ayarlar Linux'ta XDG_CONFIG_HOME, Windows'ta APPDATA altındadır.
         * İndirilen tefsirler ve defterler, sistem temizleyicileri silmesin
         * ve kullanıcı görsün diye Belgeler klasöründe durur (Python
         * get_cache_dir ve get_default_project_dir): önbellek
         * "Belgeler/Tefsir Defteri Kaynaklar", defterler "Belgeler/Tefsir
         * Defteri/Defterler". Belgeler klasörü XDG_DOCUMENTS_DIR, Windows
         * kayıt defteri (Shell Folders\Personal) ve user-dirs.dirs ile
         * bulunur; yazılamazsa eski gizli uygulama klasörlerine düşülür.
         * Önceki sürümün eski yerinde içerik varsa o yer korunur.
         * TEFSIR_DEFTERI_KOK verilirse hepsi onun altına kurulur
         * (taşınabilir kullanım ve testler); TEFSIR_DEFTERI_VERI yalnız
         * defter kökünü değiştirir (Flatpak) ve yalnız yazılabiliyorsa.
         */
        fun bul(
            ortam: Map<String, String> = System.getenv(),
            ev: String = System.getProperty("user.home"),
            windows: Boolean = System.getProperty("os.name").orEmpty().lowercase().startsWith("windows"),
            windowsBelgeler: () -> String? = ::windowsBelgeleriOku,
            yazilabilir: (File) -> Boolean = ::yazilabilirMi,
        ): MasaustuKlasorleri =
            temelKlasorler(ortam, ev, windows, windowsBelgeler, yazilabilir).let { k ->
                // Yalnız defter kökü değişir; hata günlüğü ve yerel kaynak kopyaları uygulama
                // veri klasöründe kalır. Yazılamayan yol (Flatpak'te izinsiz klasör) yok sayılır.
                ortam["TEFSIR_DEFTERI_VERI"]?.takeIf { it.isNotBlank() }
                    ?.let { File(it).absoluteFile }?.takeIf(yazilabilir)
                    ?.let { v -> k.copy(defter = v.toOkioPath()) } ?: k
            }

        private fun temelKlasorler(
            ortam: Map<String, String>,
            ev: String,
            windows: Boolean,
            windowsBelgeler: () -> String?,
            yazilabilir: (File) -> Boolean,
        ): MasaustuKlasorleri {
            ortam["TEFSIR_DEFTERI_KOK"]?.takeIf { it.isNotBlank() }?.let { k ->
                val kok = File(k).absoluteFile.toOkioPath()
                return MasaustuKlasorleri(kok / "ayarlar", kok / "onbellek", kok / "veri")
            }
            fun ortamYolu(ad: String, yedek: String): File =
                File(ortam[ad]?.takeIf { it.isNotBlank() } ?: File(ev, yedek).path)
            val eski = if (windows) {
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
            val belgeler = belgelerKlasoru(ortam, ev, windows, windowsBelgeler)
            fun doluMu(p: Path) = File(p.toString()).let { it.isDirectory && !it.list().isNullOrEmpty() }
            // Önceki sürümde indirilmiş önbellek ya da defter varsa yeri değişmez
            val onbellek = if (doluMu(eski.onbellek / "sources")) eski.onbellek
            else File(belgeler, BELGELER_ONBELLEK).takeIf(yazilabilir)?.toOkioPath() ?: eski.onbellek
            val defter = if (doluMu(eski.veri / UygulamaKapsayici.DEFTER_KLASORU)) eski.veri
            else File(belgeler, BELGELER_DEFTER).takeIf(yazilabilir)?.toOkioPath() ?: eski.veri
            return eski.copy(onbellek = onbellek, defter = defter)
        }

        /**
         * Kullanıcının Belgeler klasörü: XDG_DOCUMENTS_DIR, Windows kayıt
         * defteri, user-dirs.dirs, ev dizininde var olan Belgeler ya da
         * Documents; hiçbiri yoksa Linux'ta ~/Belgeler, Windows'ta ~/Documents.
         */
        fun belgelerKlasoru(
            ortam: Map<String, String>,
            ev: String,
            windows: Boolean,
            windowsBelgeler: () -> String? = { null },
        ): File {
            fun genislet(d: String): String = d.trim().trim('"')
                .replace("\$HOME", ev).replace("\${HOME}", ev)
                .let { if (it.startsWith("~/")) ev + it.substring(1) else it }
                .let { v -> Regex("%([^%]+)%").replace(v) { m -> ortam[m.groupValues[1]] ?: m.value } }
            ortam["XDG_DOCUMENTS_DIR"]?.takeIf { it.isNotBlank() }?.let(::genislet)
                ?.let(::File)?.takeIf { it.isAbsolute }?.let { return it }
            if (windows) {
                windowsBelgeler()?.takeIf { it.isNotBlank() }?.let(::genislet)
                    ?.let(::File)?.takeIf { it.isAbsolute }?.let { return it }
                return File(ev, "Documents")
            }
            val ayar = File(ortam["XDG_CONFIG_HOME"]?.takeIf { it.isNotBlank() } ?: File(ev, ".config").path, "user-dirs.dirs")
            runCatching { ayar.readLines() }.getOrDefault(emptyList()).forEach { satir ->
                val t = satir.trim()
                if (t.startsWith("XDG_DOCUMENTS_DIR=")) {
                    File(genislet(t.substringAfter('='))).takeIf { it.isAbsolute }?.let { return it }
                }
            }
            for (ad in listOf("Belgeler", "Documents")) File(ev, ad).takeIf { it.isDirectory }?.let { return it }
            return File(ev, "Belgeler")
        }

        /** Windows kayıt defterinden Belgeler klasörü (OneDrive'a yönlendirilmiş olabilir). */
        private fun windowsBelgeleriOku(): String? = runCatching {
            val p = ProcessBuilder(
                "reg", "query", "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\Shell Folders", "/v", "Personal",
            ).redirectErrorStream(true).start()
            if (!p.waitFor(3, java.util.concurrent.TimeUnit.SECONDS)) { p.destroyForcibly(); return@runCatching null }
            p.inputStream.bufferedReader().readLines()
                .firstOrNull { it.trim().startsWith("Personal") }
                ?.substringAfter("REG_SZ", "")?.trim()?.takeIf { it.isNotEmpty() }
        }.getOrNull()

        /** Klasör oluşturulabiliyor ve içine yazılabiliyorsa true; değilse eski yere düşülür. */
        fun yazilabilirMi(f: File): Boolean = runCatching {
            f.mkdirs()
            if (!f.isDirectory) return@runCatching false
            val deneme = File.createTempFile(".yazma-denemesi", null, f)
            deneme.delete()
            true
        }.getOrDefault(false)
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
    override val evKlasoru: String? get() = System.getProperty("user.home")
    override val onbellekKlasoru: Path get() = klasorler.onbellek
    override val yerelKaynakKlasoru: Path get() = klasorler.veri / "yerel-kaynaklar"

    /** Süreç başındaki sistem yereli; uygulama Locale.setDefault ile değiştirmeden önce alınır. */
    private val sistemYereli: Locale = Locale.getDefault()

    override fun sistemDilEtiketleri(): List<String> = buildList {
        // LANGUAGE (GNU, öncelik listesi) ve JVM'in yereli
        System.getenv("LANGUAGE")?.split(':')?.filter { it.isNotBlank() }?.let(::addAll)
        add(sistemYereli.toLanguageTag())
    }

    /**
     * Python sürümünün ayarlarını ilk açılışta bir kez alır ([PythonGocu]).
     * Taşınabilir kullanımda (TEFSIR_DEFTERI_KOK) çalışmaz. Python ayar
     * klasörü: Linux'ta XDG_CONFIG_HOME/tefsir-defteri, Windows'ta
     * APPDATA\tefsir-defteri.
     */
    fun pythondanGocEt(
        fs: FileSystem = FileSystem.SYSTEM,
        ortam: Map<String, String> = System.getenv(),
        ev: String = System.getProperty("user.home"),
    ): PythonGocu.Sonuc? {
        if (!ortam["TEFSIR_DEFTERI_KOK"].isNullOrBlank()) return null
        val windows = System.getProperty("os.name").orEmpty().lowercase().startsWith("windows")
        val taban = if (windows) ortam["APPDATA"]?.takeIf { it.isNotBlank() } ?: File(ev, "AppData/Roaming").path
        else ortam["XDG_CONFIG_HOME"]?.takeIf { it.isNotBlank() } ?: File(ev, ".config").path
        val pythonAyar = File(taban, "tefsir-defteri").toOkioPath()
        return runCatching {
            PythonGocu(fs).gocEt(
                pythonAyar, ayarKlasoru, onbellekKlasoru,
                DilEslesmesi.ilkAcilisDili(sistemDilEtiketleri()),
                // Python'un varsayılan proje klasörü (settings.json'da yazmıyorsa)
                pythonVarsayilanProjeKlasoru = File(MasaustuKlasorleri.belgelerKlasoru(ortam, ev, windows), "Tefsir Defteri Projeleri").toOkioPath(),
            )
        }.getOrNull()
    }

    /** Masaüstünde tek depolama yeri vardır. */
    override fun depolamaKokleri(): Map<DepolamaYeri, Path> = mapOf(DepolamaYeri.TELEFON to klasorler.defter)

    /** Hafıza kartı ya da telefon hafızası seçimi masaüstünde yoktur. */
    override val depolamaYeriSecilebilir: Boolean get() = false

    /** Masaüstünde defter ve önbellek klasörü Ayarlar'dan seçilir. */
    override val klasorSecilebilir: Boolean get() = true
    override val gorselDosyadanSecilir: Boolean get() = true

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
        val f = dosyaSecici?.invoke(com.vktx71.tefsirdefteri.ui.YerelMetinler.gorselSecBasligi, listOf("png", "jpg", "jpeg", "webp"), false) ?: return null
        return withContext(Dispatchers.IO) {
            if (f.length() > com.vktx71.tefsirdefteri.kapak.KapakDosyasi.EN_BUYUK_BAYT) {
                throw com.vktx71.tefsirdefteri.kapak.KapakBoyutHatasi(com.vktx71.tefsirdefteri.kapak.KapakDosyasi.EN_BUYUK_BAYT)
            }
            f.readBytes()
        }
    }

    override suspend fun kaynakDeposuSec(tur: KaynakSecimTuru, hedefKlasor: Path): Path? {
        val f = when (tur) {
            KaynakSecimTuru.KLASOR -> dosyaSecici?.invoke(com.vktx71.tefsirdefteri.ui.YerelMetinler.kaynakKlasoruBasligi, emptyList(), true)
            KaynakSecimTuru.ZIP -> dosyaSecici?.invoke(com.vktx71.tefsirdefteri.ui.YerelMetinler.kaynakZipBasligi, listOf("zip"), false)
        } ?: return null
        return kaynakDeposunuAktar(f, tur, hedefKlasor)
    }

    /**
     * Seçilmiş depoyu bağlar. Klasör kopyalanmaz, yerinde bağlanır (Python
     * `base_path`): kaynaktaki düzeltmeler anında yansır, disk iki kat
     * harcanmaz, boyut sınırı yoktur ve aynı klasör yeniden eklenince aynı
     * kimlik döner. ZIP ise [hedefKlasor]ün yanındaki, ZIP yoluna göre sabit
     * adlı klasöre açılır; aynı ZIP yeniden eklenince eski açılımın yerine
     * geçer (kimlik değişmez, mükerrer kopya olmaz).
     */
    suspend fun kaynakDeposunuAktar(f: File, tur: KaynakSecimTuru, hedefKlasor: Path): Path = withContext(Dispatchers.IO) {
        val is_: Job = coroutineContext.job
        when (tur) {
            KaynakSecimTuru.KLASOR -> {
                val kok = f.canonicalFile
                if (!kok.isDirectory) throw IOException("Klasör bulunamadı: $f")
                DepoIceAktarici.kunyeKokunuBul(FileSystem.SYSTEM, kok.toOkioPath(), denetle = { is_.ensureActive() })
            }
            KaynakSecimTuru.ZIP -> {
                val ust = hedefKlasor.parent ?: hedefKlasor
                val hedef = ust / zipKlasorAdi(f)
                val yeni = if (FileSystem.SYSTEM.exists(hedef)) ust / "${hedef.name}.yeni-${System.nanoTime()}" else hedef
                zipiAc(f, yeni, is_)
                if (yeni != hedef) {
                    // Güncelleme: yeni açılım tamamlandıktan sonra eskisinin yerine geçer
                    try {
                        FileSystem.SYSTEM.deleteRecursively(hedef)
                        FileSystem.SYSTEM.atomicMove(yeni, hedef)
                    } catch (e: IOException) {
                        runCatching { FileSystem.SYSTEM.deleteRecursively(yeni) }
                        throw e
                    }
                }
                hedef
            }
        }
    }

    private fun zipiAc(f: File, hedef: Path, is_: Job): Path =
        DepoIceAktarici(FileSystem.SYSTEM, hedef, denetle = { is_.ensureActive() }).aktar { o ->
            ZipInputStream(f.inputStream().buffered()).use { z ->
                val kaynak = z.source()
                while (true) {
                    val girdi = z.nextEntry ?: break
                    val parcalar = DepoIceAktarici.parcalara(girdi.name)
                    if (parcalar.isEmpty()) continue
                    if (girdi.isDirectory) o.klasor(parcalar) else o.dosya(parcalar, kaynak)
                }
            }
        }

    /**
     * Windows mağaza (MSIX) paketi kimliğiyle mi çalışıyor; masaüstü girişi
     * işletim sistemine sorup ayarlar. Öyleyse güncellemeleri mağaza yönetir.
     */
    var msixPaketi: Boolean = false

    /** Paketle gelen (jpackage) kurulum mu; geliştirme çalıştırmasında kendini güncellemez. */
    var paketliKurulum: Boolean = System.getProperty("jpackage.app-path") != null

    private val windowsMu: Boolean get() = System.getProperty("os.name").orEmpty().startsWith("Windows")

    override val guncellemeDenetlenebilir: Boolean get() = !msixPaketi

    override fun kurulumAdlari(surum: String): List<String> =
        if (windowsMu && paketliKurulum && !msixPaketi) com.vktx71.tefsirdefteri.guncelleme.Guncelleme.windowsKurulumAdlari(surum) else emptyList()

    override suspend fun guncellemeyiKur(
        dosya: com.vktx71.tefsirdefteri.guncelleme.KurulumDosyasi,
        ilerleme: (Long, Long) -> Unit,
    ) {
        if (!windowsMu || msixPaketi) throw UnsupportedOperationException("Kurulum yalnız klasik Windows kurulumunda başlatılabilir")
        val kurucu = GuncellemeIndirici.indirVeDogrula(dosya, File(System.getProperty("java.io.tmpdir"), "tefsir-defteri-guncelleme"), ilerleme)
        GuncellemeIndirici.kurucuyuBaslat(kurucu, dosya.tur)
    }

    /** ZIP'in açılacağı sabit klasör adı: dosyanın tam yolundan türetilir. */
    internal fun zipKlasorAdi(f: File): String =
        "zip-" + f.canonicalPath.encodeToByteArray().let { okio.ByteString.of(*it) }.sha256().hex().take(16)

    override fun diliUygula(dil: UygulamaDili) {
        Locale.setDefault(Locale.forLanguageTag(dil.etiket))
    }
}
