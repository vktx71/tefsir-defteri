package com.vktx71.tefsirdefteri.kaynak

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import com.vktx71.tefsirdefteri.kaynak.KtorHttpIstemcisi.Companion.ortakAyarlar
import java.net.InetAddress
import java.net.Proxy
import java.net.UnknownHostException
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.Response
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

actual fun platformHttpIstemcisi(sslDogrula: Boolean): HttpClient = guvenliHttpIstemcisi(sslDogrula = sslDogrula)

/**
 * Hedef denetimini bağlantının kendisine bağlayan OkHttp istemcisi
 * (masaüstündeki Ag.masaustu.kt ile aynı):
 * - [GuvenliDns] her bağlantıda adı çözer ve genel olmayan adrese
 *   çözülen adı reddeder; denetlenen ile bağlanılan aynı çözümdür.
 * - [BaglantiHedefiDenetimi] kurulmuş soketin IP'sini, şemayı ve portu
 *   yeniden denetler; IP yazılı adreslerde DNS çağrılmadığı için bu da
 *   gerekir.
 * - Vekil sunucu kullanılmaz ([Proxy.NO_PROXY]): vekilde hedef adı vekil
 *   çözer ve gerçek hedefin adresi denetlenemez. Sistem ve Wi-Fi vekil
 *   ayarı bilerek yok sayılır; VPN ağ katmanında çalıştığından etkilenmez.
 * - Yönlendirmeler izlenmez; [GuvenliIstemci] her adımı elle denetler.
 */
internal fun guvenliHttpIstemcisi(dns: Dns = GuvenliDns(), sslDogrula: Boolean = true): HttpClient = HttpClient(OkHttp) {
    engine {
        config {
            followRedirects(false)
            followSslRedirects(false)
            proxy(Proxy.NO_PROXY)
            dns(dns)
            addNetworkInterceptor(BaglantiHedefiDenetimi)
            if (!sslDogrula) dogrulamasizTls()
        }
    }
}.ortakAyarlar()

/**
 * Sertifika ve ana bilgisayar adı doğrulamasını kapatır; yalnız kaynak
 * tanımında "verify_ssl": false olan kaynaklar için (Python verify=False).
 * Adres ve bağlantı hedefi denetimleri yine uygulanır.
 */
@SuppressLint("TrustAllX509TrustManager", "CustomX509TrustManager")
private fun okhttp3.OkHttpClient.Builder.dogrulamasizTls() {
    val guvenen = object : javax.net.ssl.X509TrustManager {
        override fun checkClientTrusted(chain: Array<java.security.cert.X509Certificate>?, authType: String?) {}
        override fun checkServerTrusted(chain: Array<java.security.cert.X509Certificate>?, authType: String?) {}
        override fun getAcceptedIssuers(): Array<java.security.cert.X509Certificate> = emptyArray()
    }
    val baglam = javax.net.ssl.SSLContext.getInstance("TLS").apply { init(null, arrayOf(guvenen), java.security.SecureRandom()) }
    sslSocketFactory(baglam.socketFactory, guvenen)
    hostnameVerifier { _, _ -> true }
}

/** Sistem DNS'inin denetimli sarmalayıcısı; sonuçlardan biri bile yerelse bağlantı kurulmaz. */
internal class GuvenliDns(private val taban: Dns = Dns.SYSTEM) : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        val adresler = taban.lookup(hostname)
        AgKorumasi.cozumuDenetle(hostname, adresler.map { it.address })
        return adresler
    }
}

/** Kurulmuş bağlantının gerçek hedefini (soket IP'si, şema, port) denetleyen ağ arayıcısı. */
internal object BaglantiHedefiDenetimi : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val istek = chain.request()
        val ip = chain.connection()?.route()?.socketAddress?.address?.address
        AgKorumasi.baglantiHedefiniDenetle(istek.url.scheme, istek.url.port, ip)
        return chain.proceed(istek)
    }
}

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

