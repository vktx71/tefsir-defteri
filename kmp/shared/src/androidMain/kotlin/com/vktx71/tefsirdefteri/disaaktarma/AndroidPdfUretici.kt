package com.vktx71.tefsirdefteri.disaaktarma

import android.annotation.SuppressLint
import android.content.Context
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PdfYazdirmaKoprusu
import android.print.PrintAttributes
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import okio.Path.Companion.toPath
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * WebView tabanlı PDF üretici. HTML [PdfHtmlUretici] ile kurulur, geçici
 * dosyadan yüklenir ve yazdırma bağdaştırıcısıyla iletişim kutusu
 * göstermeden PDF'e basılır. Ağ ve dosya erişimi kapalıdır; yalnız
 * geçici HTML ve gömülü data: kaynakları yüklenir.
 */
class AndroidPdfUretici(
    private val baglam: Context,
    private val htmlUretici: PdfHtmlUretici = PdfHtmlUretici(),
) {
    /**
     * Temaya göre bir ya da iki PDF üretir ("ikisi birden" açık ve
     * "-koyu" ekli koyu dosya). Dönüş: yazılan dosyalar.
     */
    suspend fun uret(
        hedef: File,
        ad: String,
        aciklama: String,
        ogeler: List<DisaAktarmaOgesi>,
        tema: PdfTema,
        kapak: KapakGorseli? = null,
        yaziTipleri: List<YaziTipi> = emptyList(),
        secenekler: PdfSecenekleri = PdfSecenekleri(),
        ilerleme: DisaAktarmaIlerlemesi = { _, _ -> },
    ): List<File> {
        ilerleme(0, DisaAktarmaAdimi.HAZIRLANIYOR)
        val ciktilar = PdfTema.ciktilar(hedef.path.toPath(), tema)
        val yazilan = mutableListOf<File>()
        for ((i, cikti) in ciktilar.withIndex()) {
            val (yol, tekTema) = cikti
            ilerleme(10 + i * 80 / ciktilar.size, DisaAktarmaAdimi.ISLENIYOR)
            val html = withContext(Dispatchers.Default) {
                htmlUretici.uret(ad, aciklama, ogeler, tekTema, kapak, yaziTipleri, secenekler)
            }
            val dosya = File(yol.toString())
            htmldenPdf(html, dosya)
            yazilan += dosya
        }
        ilerleme(100, DisaAktarmaAdimi.TAMAMLANDI)
        return yazilan
    }

    /** Hazır HTML'i [hedef] PDF dosyasına basar (atomik: önce geçici dosya). */
    suspend fun htmldenPdf(html: String, hedef: File) {
        val calisma = File(baglam.cacheDir, "pdf-uretim").apply { mkdirs() }
        val kaynak = File.createTempFile("belge", ".html", calisma)
        val gecici = File(hedef.parentFile ?: calisma, ".${hedef.name}.yaziliyor")
        try {
            withContext(Dispatchers.IO) {
                kaynak.writeText(html, Charsets.UTF_8)
                hedef.parentFile?.mkdirs()
            }
            withContext(Dispatchers.Main) { bas(kaynak, gecici) }
            withContext(Dispatchers.IO) {
                if (!gecici.renameTo(hedef)) {
                    gecici.copyTo(hedef, overwrite = true)
                    gecici.delete()
                }
            }
        } finally {
            kaynak.delete()
            if (gecici.exists()) gecici.delete()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun bas(kaynak: File, cikti: File) = suspendCancellableCoroutine { devam ->
        val iptal = CancellationSignal()
        val izinliAdres = android.net.Uri.fromFile(kaynak).toString()
        val gorunum = WebView(baglam)
        var bitti = false
        fun bitir(hata: Throwable?) {
            if (bitti) return
            bitti = true
            gorunum.stopLoading()
            gorunum.destroy()
            if (!devam.isActive) return
            if (hata == null) devam.resume(Unit) else devam.resumeWithException(hata)
        }
        devam.invokeOnCancellation { iptal.cancel() }
        with(gorunum.settings) {
            javaScriptEnabled = false
            allowFileAccess = true // yalnız geçici HTML; diğer adresler aşağıda engellenir
            allowContentAccess = false
            blockNetworkLoads = true
            loadsImagesAutomatically = true
        }
        gorunum.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, istek: WebResourceRequest): WebResourceResponse? {
                val adres = istek.url.toString()
                if (adres == izinliAdres || adres.startsWith("data:")) return null
                return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
            }

            override fun shouldOverrideUrlLoading(view: WebView, istek: WebResourceRequest): Boolean = true

            override fun onPageFinished(view: WebView, url: String?) {
                if (bitti) return
                // Yazı tiplerinin ve düzenin oturması için kısa bekleme
                view.postDelayed({
                    if (bitti) return@postDelayed
                    try {
                        val bagdastirici = view.createPrintDocumentAdapter("Tefsir Defteri")
                        val nitelikler = PrintAttributes.Builder()
                            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                            .setResolution(PrintAttributes.Resolution("pdf", "pdf", 300, 300))
                            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                            .build()
                        val tanimlayici = ParcelFileDescriptor.open(
                            cikti,
                            ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_TRUNCATE or ParcelFileDescriptor.MODE_READ_WRITE,
                        )
                        PdfYazdirmaKoprusu.yaz(bagdastirici, nitelikler, tanimlayici, iptal) { hata ->
                            runCatching { tanimlayici.close() }
                            bitir(hata?.let { IOException(it) })
                        }
                    } catch (e: Exception) {
                        bitir(e)
                    }
                }, 300)
            }
        }
        gorunum.loadUrl(izinliAdres)
    }
}
