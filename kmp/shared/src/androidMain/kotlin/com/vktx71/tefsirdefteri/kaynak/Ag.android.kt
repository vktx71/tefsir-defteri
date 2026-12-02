package com.vktx71.tefsirdefteri.kaynak

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import com.vktx71.tefsirdefteri.kaynak.KtorHttpIstemcisi.Companion.ortakAyarlar
import java.net.InetAddress
import java.net.UnknownHostException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

actual suspend fun adresleriCoz(ad: String): List<ByteArray>? = withContext(Dispatchers.IO) {
    try {
        InetAddress.getAllByName(ad).map { it.address }
    } catch (_: UnknownHostException) {
        null
    } catch (_: SecurityException) {
        null
    }
}

actual fun platformHttpIstemcisi(): HttpClient = HttpClient(OkHttp) {
    engine {
        config {
            // Yönlendirmeler GuvenliIstemci içinde elle izlenir
            followRedirects(false)
            followSslRedirects(false)
        }
    }
}.ortakAyarlar()

/**
 * Cihazın gerçek bağlantı durumu; "İnternet bağlantısı yok" iletisi
 * yalnız burada ağ yok denirse gösterilir. Uygulama açılışında [kur]
 * çağrılır; kurulmamışsa durum bilinmez sayılır.
 */
object AndroidAgDurumu {
    @SuppressLint("StaticFieldLeak")
    private var baglam: Context? = null

    fun kur(baglam: Context) {
        this.baglam = baglam.applicationContext
    }

    /** true: internet var, false: yok, null: bilinmiyor. */
    fun internetVarMi(): Boolean? {
        val cm = baglam?.getSystemService(ConnectivityManager::class.java) ?: return null
        return try {
            val ag = cm.activeNetwork ?: return false
            val yetenek = cm.getNetworkCapabilities(ag) ?: return false
            yetenek.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: SecurityException) {
            null
        }
    }
}

actual fun agHatasinaCevir(e: Throwable): AgHatasi =
    AgHataCevirici.cevir(e, jvmAgIstisnasi(e), AndroidAgDurumu.internetVarMi())

/** JVM/Android istisna hiyerarşisinden kaba sınıf; neden zinciri de taranır. */
internal fun jvmAgIstisnasi(e: Throwable): HamAgIstisnasi {
    var x: Throwable? = e
    var derinlik = 0
    while (x != null && derinlik++ < 8) {
        when (x) {
            is AdCozulemedi, is java.net.UnknownHostException -> return HamAgIstisnasi.AD_COZULEMEDI
            is javax.net.ssl.SSLException, is java.security.cert.CertificateException -> return HamAgIstisnasi.SSL
            is java.net.UnknownServiceException -> return HamAgIstisnasi.SIFRESIZ_ENGELLI
            is java.net.ConnectException ->
                return if (x.message.orEmpty().contains("refused", ignoreCase = true)) HamAgIstisnasi.BAGLANTI_REDDEDILDI
                else HamAgIstisnasi.BAGLANTI_KURULAMADI
            is java.net.NoRouteToHostException, is java.net.PortUnreachableException -> return HamAgIstisnasi.BAGLANTI_KURULAMADI
        }
        x = x.cause
    }
    return HamAgIstisnasi.DIGER
}

