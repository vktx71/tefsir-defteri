package com.vktx71.tefsirdefteri.kaynak

import io.ktor.client.HttpClient
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.contentLength
import io.ktor.utils.io.readRemaining
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import kotlinx.io.readByteArray

/** Ktor tabanlı gerçek istemci; motoru platform verir ([platformHttpIstemcisi]). */
class KtorHttpIstemcisi(
    private val istemci: HttpClient = platformHttpIstemcisi(),
    /**
     * Kaynak tanımı "verify_ssl": false dediğinde kullanılan, sertifika
     * doğrulaması kapalı istemci (Python net_guard verify=False). Yalnız
     * gerektiğinde kurulur; ağ hedefi denetimleri bunda da aynıdır.
     */
    dogrulamasiz: () -> HttpClient = { platformHttpIstemcisi(sslDogrula = false) },
) : HttpIstemcisi {
    private val dogrulamasizIstemci by lazy(dogrulamasiz)

    override suspend fun getir(adres: String, enCokBayt: Long, sslDogrula: Boolean): HttpYaniti {
        val istemci = if (sslDogrula) istemci else dogrulamasizIstemci
        try {
            return istemci.prepareGet(adres) {
                header(HttpHeaders.UserAgent, KULLANICI_ARACISI)
            }.execute { yanit ->
                val durum = yanit.status.value
                val konum = yanit.headers[HttpHeaders.Location]
                val bildirilen = yanit.contentLength()
                if (durum in HttpYaniti.YONLENDIRME_KODLARI || (bildirilen ?: 0L) > enCokBayt) {
                    return@execute HttpYaniti(durum, ByteArray(0), konum, bildirilen)
                }
                val govde = yanit.bodyAsChannel().readRemaining(enCokBayt + 1).readByteArray()
                if (govde.size > enCokBayt) throw AgEngeli("Yanıt boyut sınırını aştı: $enCokBayt bayt")
                HttpYaniti(durum, govde, konum, bildirilen)
            }
        } catch (e: HttpRequestTimeoutException) {
            throw AgZamanAsimi("Zaman aşımı", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: AgEngeli) {
            throw e
        } catch (e: ConnectTimeoutException) {
            throw AgZamanAsimi("Bağlantı zaman aşımı", e)
        } catch (e: SocketTimeoutException) {
            throw AgZamanAsimi("Okuma zaman aşımı", e)
        } catch (e: AgHatasi) {
            throw e
        } catch (e: IOException) {
            throw agHatasinaCevir(e)
        }
    }

    companion object {
        const val KULLANICI_ARACISI =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

        /** Masaüstündeki (10, 30) saniyelik bağlantı ve okuma süreleri. */
        fun HttpClient.ortakAyarlar(): HttpClient = config {
            followRedirects = false
            expectSuccess = false
            install(HttpTimeout) {
                connectTimeoutMillis = 10_000
                socketTimeoutMillis = 30_000
                requestTimeoutMillis = 120_000
            }
        }
    }
}

/** Platformun HTTP motoruyla (OkHttp) kurulmuş istemci; [sslDogrula] false ise sertifika doğrulanmaz. */
expect fun platformHttpIstemcisi(sslDogrula: Boolean = true): HttpClient
