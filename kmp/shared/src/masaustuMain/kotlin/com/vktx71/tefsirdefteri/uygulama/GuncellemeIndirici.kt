package com.vktx71.tefsirdefteri.uygulama

import com.vktx71.tefsirdefteri.guncelleme.Guncelleme
import com.vktx71.tefsirdefteri.guncelleme.GuncellemeHatasi
import com.vktx71.tefsirdefteri.guncelleme.KurulumDosyasi
import com.vktx71.tefsirdefteri.guncelleme.KurulumTuru
import java.io.File
import java.io.InputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.Duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/**
 * Windows kurulum dosyasını indirir ve SHA-256 ile doğrular (Python
 * `download_installer`). Yalnız izinli GitHub sunucularına yönlendirme
 * izlenir; özet yoksa ya da tutmazsa dosya silinir ve kurucu çalışmaz.
 */
object GuncellemeIndirici {
    private const val EN_COK_KURULUM = 1L shl 30
    private const val EN_COK_OZET = 4096L
    private const val EN_COK_YONLENDIRME = 5

    private val istemci: HttpClient by lazy {
        HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(15)).build()
    }

    private fun ac(adres: String): Pair<HttpResponse<InputStream>, Long> {
        var guncel = adres
        repeat(EN_COK_YONLENDIRME + 1) {
            if (!Guncelleme.izinliMi(guncel)) throw GuncellemeHatasi("İzin verilmeyen adres: $guncel")
            val istek = HttpRequest.newBuilder(URI(guncel)).timeout(Duration.ofMinutes(10)).header("User-Agent", "tefsir-defteri").GET().build()
            val y = istemci.send(istek, HttpResponse.BodyHandlers.ofInputStream())
            if (y.statusCode() in setOf(301, 302, 303, 307, 308)) {
                y.body().close()
                val konum = y.headers().firstValue("location").orElse(null) ?: throw GuncellemeHatasi("Yönlendirme adresi yok")
                guncel = URI(guncel).resolve(konum).toString()
                return@repeat
            }
            if (y.statusCode() != 200) {
                y.body().close()
                throw GuncellemeHatasi("İndirme başarısız (HTTP ${y.statusCode()})")
            }
            return y to y.headers().firstValueAsLong("content-length").orElse(-1)
        }
        throw GuncellemeHatasi("Çok fazla yönlendirme")
    }

    /** Beklenen özet: varlığın "digest" alanı, yoksa yanındaki .sha256 dosyası. */
    suspend fun beklenenOzet(d: KurulumDosyasi): String = withContext(Dispatchers.IO) {
        d.ozet ?: d.ozetAdresi?.let { adres ->
            val (y, _) = ac(adres)
            val metin = y.body().use { it.readNBytes(EN_COK_OZET.toInt()) }.decodeToString()
            Guncelleme.ozetDosyasiniCoz(metin)
        } ?: throw GuncellemeHatasi("Yayında SHA-256 özeti yok; kurulum doğrulanamaz")
    }

    suspend fun indirVeDogrula(d: KurulumDosyasi, klasor: File, ilerleme: (Long, Long) -> Unit): File = withContext(Dispatchers.IO) {
        val beklenen = beklenenOzet(d)
        klasor.mkdirs()
        // Ad etiketin sürümünden üretilmiştir; yine de yol ayıracı içeremez
        val hedef = File(klasor, d.ad.substringAfterLast('/').substringAfterLast('\\'))
        val parca = File(klasor, hedef.name + ".part")
        val ozet = MessageDigest.getInstance("SHA-256")
        try {
            val (y, uzunluk) = ac(d.adres)
            val toplam = if (uzunluk > 0) uzunluk else d.boyut
            if (toplam > EN_COK_KURULUM) throw GuncellemeHatasi("Kurulum dosyası beklenenden büyük")
            var inen = 0L
            y.body().use { girdi ->
                parca.outputStream().use { cikti ->
                    val tampon = ByteArray(64 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = girdi.read(tampon)
                        if (n < 0) break
                        inen += n
                        if (inen > EN_COK_KURULUM) throw GuncellemeHatasi("Kurulum dosyası beklenenden büyük")
                        ozet.update(tampon, 0, n)
                        cikti.write(tampon, 0, n)
                        ilerleme(inen, toplam)
                    }
                }
            }
            val gercek = ozet.digest().joinToString("") { "%02x".format(it) }
            if (gercek != beklenen) throw GuncellemeHatasi("SHA-256 özeti tutmadı; dosya bozuk ya da değiştirilmiş")
            Files.move(parca.toPath(), hedef.toPath(), StandardCopyOption.REPLACE_EXISTING)
            hedef
        } finally {
            parca.delete()
        }
    }

    /**
     * Kurucuyu başlatır. MSI msiexec ile pasif kipte; Python'un Inno Setup
     * kurucusu sessiz kipte (dosyaları kilitleyen uygulamayı kapatır, bitince
     * yeniden açar); jpackage EXE kurucusu doğrudan.
     */
    fun kurucuyuBaslat(kurucu: File, tur: KurulumTuru) {
        val komut = when (tur) {
            KurulumTuru.MSI -> listOf("msiexec", "/i", kurucu.absolutePath, "/passive", "/norestart")
            KurulumTuru.INNO -> listOf(kurucu.absolutePath, "/SILENT", "/NORESTART", "/CLOSEAPPLICATIONS", "/RESTARTAPPLICATIONS", "/SP-")
            KurulumTuru.EXE -> listOf(kurucu.absolutePath)
        }
        ProcessBuilder(komut).directory(kurucu.parentFile).start()
    }
}
