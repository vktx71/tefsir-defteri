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
