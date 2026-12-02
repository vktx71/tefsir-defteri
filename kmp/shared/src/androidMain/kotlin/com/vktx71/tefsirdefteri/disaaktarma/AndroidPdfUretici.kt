package com.vktx71.tefsirdefteri.disaaktarma

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.print.PdfYazdirmaKoprusu
import android.print.PrintAttributes
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * WebView tabanlı PDF üretici. HTML [PdfHtmlUretici] ile kurulur, geçici
 * dosyadan yüklenir ve yazdırma bağdaştırıcısıyla iletişim kutusu
 * göstermeden PDF'e basılır. Ağ ve dosya erişimi kapalıdır; yalnız
 * geçici HTML ve gömülü data: kaynakları yüklenir.
 *
 * Gerçek cihazda takılmayı önleyen üç kural:
 * - WebView boyutsuz ve pencereye bağlı değilken Chromium yazdırma
 *   hattı (onLayout/onWrite) hiç geri çağırmayabiliyor. Etkinlik varsa
 *   WebView, ekran dışına kaydırılmış ve erişilebilirlikten gizlenmiş
 *   olarak etkinliğin içerik görünümüne eklenir; etkinlik yoksa elle
 *   ölçülüp yerleştirilir.
 * - Görünmeyen WebView'ın çizici süreci önemsiz sayılır; Android 14 ve
 *   sonrasında dondurulabildiği için önceliği "önemli" yapılır.
 * - Her aşamanın zaman aşımı vardır; çizici çökerse ya da süre dolarsa
 *   üretim hata ile biter, sonsuza kadar beklemez.
 */
class AndroidPdfUretici(
    private val baglam: Context,
    private val htmlUretici: PdfHtmlUretici = PdfHtmlUretici(),
    /** Ön plandaki etkinlik; WebView geçici olarak onun penceresine bağlanır. */
    private val etkinlik: () -> Activity? = { null },
) {
    companion object {
        /** Sayfa yüklenip düzen oturana kadar en uzun bekleme. */
        const val YUKLEME_ZAMAN_ASIMI_MS = 90_000L

        /** PDF'in dosyaya yazılması için en uzun bekleme (büyük defterler dahil). */
        const val YAZMA_ZAMAN_ASIMI_MS = 5 * 60_000L

        /** WebView'ın geçici boyutu (A4 oranı). Yazdırmada sayfa düzenini PrintAttributes belirler. */
        private const val GENISLIK = 1240
        private const val YUKSEKLIK = 1754
    }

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
        val pay = 100 / ciktilar.size
        for ((i, cikti) in ciktilar.withIndex()) {
            val (yol, tekTema) = cikti
            val taban = i * pay
            ilerleme(taban + pay / 10, DisaAktarmaAdimi.ISLENIYOR)
            val html = withContext(Dispatchers.Default) {
                htmlUretici.uret(ad, aciklama, ogeler, tekTema, kapak, yaziTipleri, secenekler)
            }
            ilerleme(taban + pay / 4, DisaAktarmaAdimi.ISLENIYOR)
            val dosya = File(yol.toString())
            htmldenPdf(html, dosya) { asama -> ilerleme(taban + pay * asama / 100, DisaAktarmaAdimi.ISLENIYOR) }
            yazilan += dosya
            ilerleme(taban + pay, DisaAktarmaAdimi.ISLENIYOR)
        }
        ilerleme(100, DisaAktarmaAdimi.TAMAMLANDI)
        return yazilan
    }

    /**
     * Hazır HTML'i [hedef] PDF dosyasına basar (atomik: önce geçici dosya).
     * [asama] tek PDF içinde yüzde verir: 50 yüklendi, 60 yazılıyor.
     */
    suspend fun htmldenPdf(html: String, hedef: File, asama: (Int) -> Unit = {}) {
        val calisma = File(baglam.cacheDir, "pdf-uretim").apply { mkdirs() }
        val kaynak = File.createTempFile("belge", ".html", calisma)
        val gecici = File(hedef.parentFile ?: calisma, ".${hedef.name}.yaziliyor")
        try {
            withContext(Dispatchers.IO) {
                kaynak.writeText(html, Charsets.UTF_8)
                hedef.parentFile?.mkdirs()
            }
            withContext(Dispatchers.Main) { bas(kaynak, gecici, asama) }
            withContext(Dispatchers.IO) {
                if (!gecici.exists() || gecici.length() == 0L) throw IOException("PDF boş yazıldı")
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

    /** Ön planda, kapanmamış etkinliğin içerik görünümü; yoksa null. */
    private fun icerikGorunumu(): ViewGroup? {
        val e = etkinlik() ?: return null
        if (e.isFinishing || e.isDestroyed) return null
        return e.findViewById(android.R.id.content)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun bas(kaynak: File, cikti: File, asama: (Int) -> Unit) = suspendCancellableCoroutine { devam ->
        val isleyici = Handler(Looper.getMainLooper())
        val iptal = CancellationSignal()
        val izinliAdres = android.net.Uri.fromFile(kaynak).toString()
        val ust = icerikGorunumu()
        val gorunum = WebView(ust?.context ?: baglam)
        var bitti = false
        var yazmaBasladi = false
        var tanimlayici: ParcelFileDescriptor? = null

        fun bitir(hata: Throwable?) {
            if (bitti) return
            bitti = true
            isleyici.removeCallbacksAndMessages(null)
            if (hata != null) runCatching { iptal.cancel() }
            runCatching { tanimlayici?.close() }
            runCatching { gorunum.stopLoading() }
            runCatching { (gorunum.parent as? ViewGroup)?.removeView(gorunum) }
            runCatching { gorunum.destroy() }
            if (!devam.isActive) return
            if (hata == null) devam.resume(Unit) else devam.resumeWithException(hata)
        }

        fun zamanAsimi(ms: Long, ileti: String) {
            isleyici.removeCallbacksAndMessages(null)
            isleyici.postDelayed({ bitir(IOException(ileti)) }, ms)
        }

        fun yazdir() {
            if (bitti || yazmaBasladi) return
            yazmaBasladi = true
            asama(60)
            zamanAsimi(YAZMA_ZAMAN_ASIMI_MS, "PDF yazımı zaman aşımına uğradı")
            try {
                val bagdastirici = gorunum.createPrintDocumentAdapter("Tefsir Defteri")
                val nitelikler = PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setResolution(PrintAttributes.Resolution("pdf", "pdf", 300, 300))
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                    .build()
                val fd = ParcelFileDescriptor.open(
                    cikti,
                    ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_TRUNCATE or ParcelFileDescriptor.MODE_READ_WRITE,
                )
                tanimlayici = fd
                PdfYazdirmaKoprusu.yaz(bagdastirici, nitelikler, fd, iptal) { hata ->
                    // Geri çağrı ana iş parçacığında gelir; yine de güvenli olsun
                    isleyici.post { bitir(hata?.let { IOException(it) }) }
                }
            } catch (e: Exception) {
                bitir(e)
            }
        }

        fun sayfaHazir() {
            if (bitti || yazmaBasladi) return
            asama(50)
            // Yazı tiplerinin ve düzenin oturması için kısa bekleme; çizim
            // için görünümü geçersiz kıl (pencereye bağlı değilse elle yerleştir)
            gorunum.invalidate()
            isleyici.postDelayed({ yazdir() }, 400)
        }

        devam.invokeOnCancellation {
            // Ayrı Handler: zaman aşımı temizliği bu iletiyi silmesin
            Handler(Looper.getMainLooper()).post { bitir(CancellationException("PDF üretimi iptal edildi")) }
        }

        with(gorunum.settings) {
            javaScriptEnabled = false
            allowFileAccess = true // yalnız geçici HTML; diğer adresler aşağıda engellenir
            allowContentAccess = false
            blockNetworkLoads = true
            loadsImagesAutomatically = true
            offscreenPreRaster = true
        }
        if (Build.VERSION.SDK_INT >= 26) {
            // Görünmeyen WebView'ın çizici süreci dondurulmasın
            gorunum.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
        }
        gorunum.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, istek: WebResourceRequest): WebResourceResponse? {
                val adres = istek.url.toString()
                if (adres == izinliAdres || adres.startsWith("data:")) return null
                return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
            }

            override fun shouldOverrideUrlLoading(view: WebView, istek: WebResourceRequest): Boolean = true

            override fun onPageFinished(view: WebView, url: String?) = sayfaHazir()

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                bitir(IOException("PDF hazırlanırken WebView çizicisi kapandı (bellek yetmemiş olabilir)"))
                return true
            }
        }
        gorunum.webChromeClient = object : WebChromeClient() {
            // Bazı sürümlerde onPageFinished gecikiyor; yüzde 100 de hazır sayılır
            override fun onProgressChanged(view: WebView, yuzde: Int) {
                if (yuzde >= 100) sayfaHazir()
            }
        }

        // Pencereye bağla ya da elle boyutlandır: boyutsuz WebView yazdırmada takılabiliyor
        gorunum.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        gorunum.isFocusable = false
        gorunum.isFocusableInTouchMode = false
        if (ust != null) {
            gorunum.translationX = -(GENISLIK + 100f)
            gorunum.translationY = -(YUKSEKLIK + 100f)
            ust.addView(gorunum, 0, ViewGroup.LayoutParams(GENISLIK, YUKSEKLIK))
        } else {
            gorunum.measure(
                View.MeasureSpec.makeMeasureSpec(GENISLIK, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(YUKSEKLIK, View.MeasureSpec.EXACTLY),
            )
            gorunum.layout(0, 0, GENISLIK, YUKSEKLIK)
        }
        zamanAsimi(YUKLEME_ZAMAN_ASIMI_MS, "PDF için sayfa yüklenemedi (zaman aşımı)")
        gorunum.loadUrl(izinliAdres)
    }
}
