package com.vktx71.tefsirdefteri.cli

import com.vktx71.tefsirdefteri.cekirdek.DefterHatasi
import com.vktx71.tefsirdefteri.uygulama.MasaustuPlatformHizmetleri
import kotlin.system.exitProcess

/** Sürüm: jar bildirgesinden; geliştirme sırasında "geliştirme". */
val SURUM: String = CliUygulamasi::class.java.`package`?.implementationVersion ?: "geliştirme"

/**
 * Komut satırının giriş noktası: ayrıştırır, komutu çalıştırır ve
 * çıkış kodunu döndürür. Ortam ancak bir komut çalışacaksa kurulur;
 * "--help" ve kullanım hataları diske dokunmaz.
 */
class CliUygulamasi(
    private val cikti: Cikti,
    private val ortamKur: () -> CliOrtami = { CliOrtami(MasaustuPlatformHizmetleri(SURUM).apply { pythondanGocEt() }) },
    private val girdi: () -> String? = { readlnOrNull() },
) {
    fun calistir(argv: List<String>): Int {
        val sonuc = try {
            Ayristirici.ayristir(Tanimlar.KOK, argv)
        } catch (e: KullanimHatasi) {
            cikti.hata(Ayristirici.kullanim(e.komutYolu))
            cikti.hata("HATA: ${e.message}")
            return 2
        }
        return when (sonuc) {
            is Ayristirilan.Yardim -> {
                cikti.yaz(Ayristirici.yardimMetni(sonuc.yol))
                0
            }
            Ayristirilan.Surum -> {
                cikti.yaz("${Ayristirici.PROGRAM} $SURUM")
                0
            }
            is Ayristirilan.Calistir -> try {
                Komutlar(ortamKur(), cikti, girdi).calistir(sonuc.argumanlar)
            } catch (e: CliHatasi) {
                cikti.hata("HATA: ${e.message}")
                e.kod
            } catch (e: DefterHatasi) {
                cikti.hata("HATA: ${e.message}" + (e.cause?.message?.let { " ($it)" } ?: ""))
                1
            } catch (e: Exception) {
                // Belgelendiği gibi hata "HATA:" önekiyle yazılır, iz dökümü basılmaz
                cikti.hata("HATA: ${e.message ?: e::class.simpleName}")
                1
            }
        }
    }
}

/** Ctrl+C (SIGINT) çıkış kodu; Python KeyboardInterrupt gibi 128 + 2. */
const val KESINTI_KODU = 130

fun main(args: Array<String>) {
    // Ctrl+C: JVM kapanış kancalarını çalıştırıp 130 ile çıkar (Python KeyboardInterrupt; Madde 71)
    runCatching {
        sun.misc.Signal.handle(sun.misc.Signal("INT")) { exitProcess(KESINTI_KODU) }
    }
    val kod = CliUygulamasi(SistemCiktisi()).calistir(args.toList())
    // Ktor ve OkHttp iş parçacıkları süreci açık tutmasın
    exitProcess(kod)
}
