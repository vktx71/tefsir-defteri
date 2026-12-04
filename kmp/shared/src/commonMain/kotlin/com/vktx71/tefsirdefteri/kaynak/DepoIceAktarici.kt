package com.vktx71.tefsirdefteri.kaynak

import kotlin.uuid.Uuid
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okio.Buffer
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Source
import okio.buffer

/** İçe aktarılan depo için üst sınırlar; aşılınca aktarma [IceAktarmaHatasi] ile durur. */
data class IceAktarmaSinirlari(
    /** Diske gerçekte yazılan toplam bayt. */
    val toplamBayt: Long = 1L shl 30,
    /** Tek dosyanın en büyük boyutu. */
    val tekDosyaBayt: Long = 64L shl 20,
    /** Dosya ve klasör girdilerinin toplam sayısı. */
    val girdiSayisi: Int = 200_000,
    /** Depo kökünden itibaren en çok yol parçası. */
    val derinlik: Int = 16,
    /** Tek yol parçasının UTF-8 bayt uzunluğu. */
    val adUzunlugu: Int = 255,
)

class IceAktarmaHatasi(mesaj: String) : IOException(mesaj)

/**
 * ZIP ya da klasörden gelen yerel kaynak deposunu güvenle kopyalar.
 *
 * Girdiler önce [hedef] ile aynı üst klasörde rastgele adlı gizli bir
 * geçici alana yazılır. Yazılan bayt, girdi sayısı ve derinlik kopyalama
 * sırasında sınırlanır; aynı adlı iki dosya ve dosya ile klasör çakışması
 * reddedilir. Künye bulunup doğrulandıktan sonra künyeyi taşıyan klasör
 * tek hamlede [hedef] adına taşınır. Hata ya da iptalde geçici alan silinir,
 * [hedef] hiç oluşmaz.
 *
 * [denetle] düzenli aralıklarla çağrılır; iptal için istisna atmalıdır
 * (ör. `job.ensureActive()`).
 */
class DepoIceAktarici(
    private val fs: FileSystem,
    private val hedef: Path,
    private val sinirlar: IceAktarmaSinirlari = IceAktarmaSinirlari(),
    private val denetle: () -> Unit = {},
) {
    companion object {
        const val GECICI_ON_EK = ".ice-aktarma-"

        /** Künye en çok bu kadar alt klasörde aranır (kök dahil değil). */
        const val KUNYE_DERINLIGI = 2

        private const val TAMPON = 64 * 1024L
        private const val ESKI_GECICI_MS = 24L * 60 * 60 * 1000

        /**
         * ZIP girdi adını yol parçalarına böler. Mutlak yol, üst klasör
         * ve sürücü harfi reddedilir; boş ve "." parçaları atılır.
         */
        /**
         * [kok] ya da en çok [KUNYE_DERINLIGI] alt düzeyinde künyeyi taşıyan
         * tek klasörü bulur; yoksa ya da birden çoksa [IceAktarmaHatasi].
         */
        fun kunyeKokunuBul(fs: FileSystem, kok: Path, denetle: () -> Unit = {}): Path {
            var duzey = listOf(kok)
            repeat(KUNYE_DERINLIGI + 1) {
                denetle()
                val adaylar = duzey.filter { fs.metadataOrNull(it / YerelKaynaklar.KUNYE_DOSYASI)?.isRegularFile == true }
                when {
                    adaylar.size == 1 -> return adaylar.single()
                    adaylar.size > 1 -> throw IceAktarmaHatasi("Seçilen yerde birden çok ${YerelKaynaklar.KUNYE_DOSYASI} var")
                }
                duzey = duzey.flatMap { d -> fs.list(d).filter { fs.metadataOrNull(it)?.isDirectory == true && fs.metadataOrNull(it)?.symlinkTarget == null } }
            }
            throw IceAktarmaHatasi("Seçilen yerde ${YerelKaynaklar.KUNYE_DOSYASI} bulunamadı")
        }

        fun parcalara(ad: String): List<String> {
            if (ad.startsWith("/") || ad.startsWith("\\")) throw IceAktarmaHatasi("ZIP içinde mutlak yol: $ad")
            val parcalar = ad.split('/', '\\').filter { it.isNotEmpty() && it != "." }
            if (parcalar.any { it == ".." }) throw IceAktarmaHatasi("ZIP içinde geçersiz yol: $ad")
            if (parcalar.firstOrNull()?.let { it.length == 2 && it[1] == ':' } == true) {
                throw IceAktarmaHatasi("ZIP içinde sürücülü yol: $ad")
            }
            return parcalar
        }
    }

    /**
     * Geçici alanı kurar, [doldur] ile girdileri yazdırır, künyeyi
     * doğrular ve depoyu [hedef] olarak yayımlar. Dönen yol [hedef]dir.
     */
    fun aktar(doldur: (Oturum) -> Unit): Path {
        val ust = hedef.parent ?: throw IceAktarmaHatasi("Geçersiz hedef: $hedef")
        if (fs.exists(hedef)) throw IceAktarmaHatasi("Hedef klasör zaten var: $hedef")
        fs.createDirectories(ust)
        eskiGecicileriTemizle(ust)
        val gecici = ust / "$GECICI_ON_EK${Uuid.random().toHexString()}"
        fs.createDirectory(gecici, mustCreate = true)
        try {
            doldur(Oturum(gecici))
            denetle()
            val kok = kunyeKokunuBul(gecici)
            val kunye = YerelKaynaklar(fs, gecici).kunyeOku(kok)
            icerigiDenetle(kok, kunye)
            denetle()
            if (fs.exists(hedef)) throw IceAktarmaHatasi("Hedef klasör zaten var: $hedef")
            fs.atomicMove(kok, hedef)
            return hedef
        } finally {
            // Künye alt klasördeyse geri kalan sarmalayıcı da gider; iptal ve hatada her şey
            runCatching { if (fs.exists(gecici)) fs.deleteRecursively(gecici) }
        }
    }

    /** Süreç öldüğü için kalmış eski geçici alanlar; yeni (süren) olanlara dokunulmaz. */
    private fun eskiGecicileriTemizle(ust: Path) {
        val simdi = kotlin.time.Clock.System.now().toEpochMilliseconds()
        runCatching {
            fs.list(ust).filter { it.name.startsWith(GECICI_ON_EK) }.forEach { y ->
                val zaman = fs.metadataOrNull(y)?.lastModifiedAtMillis ?: return@forEach
                if (simdi - zaman > ESKI_GECICI_MS) runCatching { fs.deleteRecursively(y) }
            }
        }
    }

    private fun kunyeKokunuBul(gecici: Path): Path = kunyeKokunuBul(fs, gecici, denetle)

    /** Künyedeki her tefsirin klasörü depoda bulunmalı. */
    private fun icerigiDenetle(kok: Path, kunye: JsonObject) {
        val tefsirler = kunye["tefsirler"] as? JsonArray ?: return
        for (t in tefsirler) {
            val dizin = ((t as? JsonObject)?.get("dizin") as? JsonPrimitive)?.contentOrNull ?: continue
            val parcalar = dizin.split('/', '\\').filter { it.isNotEmpty() && it != "." }
            val yol = parcalar.fold(kok) { y, p -> y / p }
            if (fs.metadataOrNull(yol)?.isDirectory != true) {
                throw IceAktarmaHatasi("${YerelKaynaklar.KUNYE_DOSYASI} içindeki '$dizin' klasörü depoda yok")
            }
        }
    }

    /** Geçici alana yazan oturum; sınırları ve ad çakışmalarını yazarken denetler. */
    inner class Oturum internal constructor(private val kok: Path) {
        private var girdi = 0
        private var toplam = 0L

        // Büyük/küçük harf duyarsız: harf duyarsız disklerde sessiz üzerine yazma olmasın
        private val dosyalar = HashSet<String>()
        private val klasorler = HashSet<String>()

        val yazilanBayt: Long get() = toplam
        val girdiSayisi: Int get() = girdi

        private fun anahtar(parcalar: List<String>, n: Int = parcalar.size) =
            parcalar.subList(0, n).joinToString("/") { it.lowercase() }

        private fun dogrula(parcalar: List<String>) {
            if (parcalar.isEmpty()) throw IceAktarmaHatasi("Boş yol")
            if (parcalar.size > sinirlar.derinlik) {
                throw IceAktarmaHatasi("Klasör derinliği ${sinirlar.derinlik} sınırını aşıyor: ${parcalar.joinToString("/")}")
            }
            for (p in parcalar) {
                val gecerli = p.isNotBlank() && p != "." && p != ".." && '/' !in p && '\\' !in p && '\u0000' !in p &&
                    p.encodeToByteArray().size <= sinirlar.adUzunlugu
                if (!gecerli) throw IceAktarmaHatasi("Geçersiz dosya adı: $p")
            }
        }

        private fun girdiEkle() {
            girdi++
            if (girdi > sinirlar.girdiSayisi) throw IceAktarmaHatasi("Girdi sayısı ${sinirlar.girdiSayisi} sınırını aşıyor")
        }

        /** Üst klasörleri kaydeder; aynı yolda dosya varsa çakışmadır. */
        private fun ustleriKaydet(parcalar: List<String>, dahil: Int) {
            for (n in 1..dahil) {
                val a = anahtar(parcalar, n)
                if (a in dosyalar) throw IceAktarmaHatasi("Dosya ile klasör çakışıyor: ${parcalar.take(n).joinToString("/")}")
                klasorler += a
            }
        }

        private fun yol(parcalar: List<String>): Path = parcalar.fold(kok) { y, p -> y / p }

        /** Klasör girdisi; aynı klasörün yinelenmesi zararsızdır. */
        fun klasor(parcalar: List<String>) {
            denetle()
            dogrula(parcalar)
            if (anahtar(parcalar) in klasorler) return
            girdiEkle()
            ustleriKaydet(parcalar, parcalar.size)
            fs.createDirectories(yol(parcalar))
        }

        /**
         * Dosya girdisi: [kaynak] sonuna kadar okunur ama kapatılmaz
         * (ZIP akışı gibi sahibi çağırandır).
         */
        fun dosya(parcalar: List<String>, kaynak: Source) {
            denetle()
            dogrula(parcalar)
            val a = anahtar(parcalar)
            if (a in dosyalar) throw IceAktarmaHatasi("Aynı adlı iki dosya: ${parcalar.joinToString("/")}")
            if (a in klasorler) throw IceAktarmaHatasi("Dosya ile klasör çakışıyor: ${parcalar.joinToString("/")}")
            girdiEkle()
            ustleriKaydet(parcalar, parcalar.size - 1)
            dosyalar += a
            val y = yol(parcalar)
            y.parent?.let { fs.createDirectories(it) }
            val tampon = Buffer()
            var tek = 0L
            fs.sink(y, mustCreate = true).buffer().use { cikti ->
                while (true) {
                    val n = kaynak.read(tampon, TAMPON)
                    if (n < 0) break
                    tek += n
                    toplam += n
                    if (tek > sinirlar.tekDosyaBayt) {
                        throw IceAktarmaHatasi("Dosya ${sinirlar.tekDosyaBayt / (1024 * 1024)} MB sınırını aşıyor: ${parcalar.joinToString("/")}")
                    }
                    if (toplam > sinirlar.toplamBayt) {
                        throw IceAktarmaHatasi("Depo ${sinirlar.toplamBayt / (1024 * 1024)} MB sınırını aşıyor")
                    }
                    cikti.write(tampon, n)
                    denetle()
                }
            }
        }
    }
}
