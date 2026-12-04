package com.vktx71.tefsirdefteri.masaustu

import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.beklenmeyen_hata_baslik
import com.vktx71.tefsirdefteri.kaynaklar.beklenmeyen_hata_kapaniyor
import com.vktx71.tefsirdefteri.kaynaklar.beklenmeyen_hata_metni
import com.vktx71.tefsirdefteri.uygulama.HataGunlugu
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import javax.swing.JOptionPane
import javax.swing.SwingUtilities
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString

/**
 * Yakalanmayan istisna yakalayıcısı (Python main.py `sys.excepthook`):
 * döküm `hata-gunlugu.txt` dosyasına yazılır ve kullanıcıya günlük yolu
 * gösterilir. Arka plan iş parçacığındaki hata süreci sonlandırmaz;
 * pencere çizimindeki (Compose) hata kurtarılamadığı için bildirildikten
 * sonra uygulama kapanır.
 */
object HataYakalayici {
    @Volatile private var gunluk: HataGunlugu? = null
    @Volatile private var mesgul = false

    fun kur(g: HataGunlugu) {
        gunluk = g
        Thread.setDefaultUncaughtExceptionHandler { _, e -> isle(e, kapanacak = false) }
    }

    /** Dökümü yazar ve (aynı anda tek pencere) kullanıcıya bildirir. */
    fun isle(e: Throwable, kapanacak: Boolean) {
        val metin = e.stackTraceToString()
        runCatching { System.err.print(metin) }
        val yol = gunluk?.yaz(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString(), metin)
        if (mesgul) return
        mesgul = true
        val goster = {
            try {
                val (baslik, ileti) = runBlocking {
                    val ek = if (kapanacak) "\n\n" + getString(Res.string.beklenmeyen_hata_kapaniyor) else ""
                    getString(Res.string.beklenmeyen_hata_baslik) to
                        getString(Res.string.beklenmeyen_hata_metni, e.message ?: e::class.simpleName.orEmpty(), yol?.toString() ?: "-") + ek
                }
                JOptionPane.showMessageDialog(null, ileti, baslik, JOptionPane.ERROR_MESSAGE)
            } catch (_: Throwable) {
                // Ekran yoksa (başsız ortam) yalnız günlük kalır
            } finally {
                mesgul = false
            }
        }
        if (kapanacak || SwingUtilities.isEventDispatchThread()) goster() else SwingUtilities.invokeLater(goster)
    }
}
