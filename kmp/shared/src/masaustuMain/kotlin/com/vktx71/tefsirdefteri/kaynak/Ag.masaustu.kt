package com.vktx71.tefsirdefteri.kaynak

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

actual fun agHatasinaCevir(e: Throwable): AgHatasi = AgHataCevirici.cevir(e, jvmAgIstisnasi(e), null)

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

