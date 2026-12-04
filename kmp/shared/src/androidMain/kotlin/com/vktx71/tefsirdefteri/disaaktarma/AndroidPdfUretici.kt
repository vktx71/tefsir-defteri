package com.vktx71.tefsirdefteri.disaaktarma

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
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
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import okio.Path.Companion.toPath
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * WebView tabanlı PDF üretici. HTML [PdfHtmlUretici] ile kurulur ve
 * yazdırma bağdaştırıcısıyla iletişim kutusu göstermeden PDF'e basılır
 * (neden bu yolun seçildiği [PdfYazdirmaKoprusu] belgesinde).
 *
 * Güvenlik: WebView dosya, içerik ve ağ erişimi kapalı çalışır. Belge
 * file:// ile değil, yapay bir https kökeninden ([BELGE_KOKENI]) yüklenir;
 * o kökende yalnız bu üretimin hazırladığı tek belge sunulur, başka her
 * istek boş yanıt alır.
 *
 * Gerçek cihazda takılmayı önleyen kurallar:
 * - WebView boyutsuz ve pencereye bağlı değilken Chromium yazdırma
 *   hattı (onLayout/onWrite) hiç geri çağırmayabiliyor. Etkinlik varsa
 *   WebView, ekran dışına kaydırılmış ve erişilebilirlikten gizlenmiş
 *   olarak etkinliğin içerik görünümüne eklenir; etkinlik yoksa elle
 *   ölçülüp yerleştirilir.
 * - Etkinlik kapanırsa (geri, döndürme) WebView pencereden ayrılır; bu
 *   anda üretim tek temizleme yolundan bitirilir, kapanan etkinlik
 *   tutulmaz ve PDF baştan, o an geçerli etkinlikle (yoksa elle
 *   yerleştirilerek) yeniden başlatılır.
 * - Görünmeyen WebView'ın çizici süreci önemsiz sayılır; dondurulmasın
 *   diye önceliği "önemli" yapılır.
 * - Yazdırma, sayfanın çizildiğini bildiren görsel durum sinyalinden
 *   sonra başlar; sinyal gelmezse yedek süre dolunca başlar.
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

        /** Belgenin sunulduğu yapay köken; .invalid alan adı hiçbir ağda çözülmez. */
        const val BELGE_KOKENI = "https://tefsirdefteri.invalid/"

        /** Etkinlik kapandığında PDF'in baştan kaç kez daha deneneceği. */
        private const val EN_FAZLA_YENIDEN_BASLATMA = 2

        /** Görsel durum sinyalinden sonra yazı tiplerinin oturması için kısa bekleme. */
        private const val CIZIM_SONRASI_MS = 250L

        /** Görsel durum sinyali gelmezse yazdırmaya geçmeden önceki en uzun bekleme. */
        private const val CIZIM_YEDEK_MS = 3_000L

        /** WebView'ın geçici boyutu (A4 oranı). Yazdırmada sayfa düzenini PrintAttributes belirler. */
        private const val GENISLIK = 1240
        private const val YUKSEKLIK = 1754
    }

    /** WebView'ın bağlı olduğu etkinlik kapandı; üretim baştan başlatılabilir. */
    private class EtkinlikKapandi : IOException("PDF hazırlanırken uygulama ekranı kapandı")

    /**
     * Temaya göre bir ya da iki PDF üretir ("ikisi birden" açık ve
     * "-koyu" ekli koyu dosya). Dönüş: yazılan dosyalar. İkinci dosya hata
     * verirse birincisi diskte kalır; ayrı sonuç için her temayı ayrı
     * çağırın (DisaAktarici böyle yapar).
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
            currentCoroutineContext().ensureActive()
            val (yol, tekTema) = cikti
            val taban = i * pay
            ilerleme(taban + pay / 10, DisaAktarmaAdimi.ISLENIYOR)
            val html = withContext(Dispatchers.Default) {
                val b = coroutineContext
                htmlUretici.uret(ad, aciklama, ogeler, tekTema, kapak, yaziTipleri, secenekler) { b.ensureActive() }
            }
            ilerleme(taban + pay / 4, DisaAktarmaAdimi.ISLENIYOR)
            val dosya = File(yol.toString())
            val imler = htmlUretici.yerImleri(ad, ogeler, secenekler)
            htmldenPdf(html, dosya, imler) { asama -> ilerleme(taban + pay * asama / 100, DisaAktarmaAdimi.ISLENIYOR) }
            yazilan += dosya
            ilerleme(taban + pay, DisaAktarmaAdimi.ISLENIYOR)
        }
        ilerleme(100, DisaAktarmaAdimi.TAMAMLANDI)
        return yazilan
    }

    /**
     * Hazır HTML'i [hedef] PDF dosyasına basar. PDF hedefle aynı klasörde
     * bu denemeye özgü geçici dosyaya yazılır ve atomik olarak yerine
     * konur; iptal edilen ya da yarıda kalan üretim önceki PDF'e dokunmaz.
     * [asama] tek PDF içinde yüzde verir: 50 yüklendi, 60 yazılıyor.
     */
    suspend fun htmldenPdf(html: String, hedef: File, yerImleri: List<Pair<String, String>> = emptyList(), asama: (Int) -> Unit = {}) {
        val calisma = File(baglam.cacheDir, "pdf-uretim").apply { mkdirs() }
        var kaynak: File? = null
        var gecici: File? = null
        try {
            withContext(Dispatchers.IO) {
                kaynak = File.createTempFile("belge", ".html", calisma).also { it.writeText(html, Charsets.UTF_8) }
                gecici = PdfYayimlama.geciciDosya(hedef)
            }
            var yenidenBaslatma = 0
            while (true) {
                try {
                    withContext(Dispatchers.Main) { bas(kaynak!!, gecici!!, asama) }
                    break
                } catch (e: EtkinlikKapandi) {
                    // Güvenli nokta: geçici PDF kesilip baştan yazılır
                    if (++yenidenBaslatma > EN_FAZLA_YENIDEN_BASLATMA) throw e
                }
            }
            currentCoroutineContext().ensureActive()
            withContext(Dispatchers.IO) {
                // WebView yer imi yazmaz; kimlikli öğelerin adlandırılmış hedeflerine yer imi bağlanır
                if (yerImleri.isNotEmpty()) {
                    val g = gecici!!
                    val (yeni, sayi) = PdfYerImleri.ekle(g.readBytes(), yerImleri)
                    if (sayi > 0) g.writeBytes(yeni)
                }
                PdfYayimlama.yayimla(gecici!!, hedef)
            }
        } finally {
            kaynak?.delete()
            gecici?.let { if (it.exists()) it.delete() }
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
        // Her üretimin adresi ayrıdır; kökende bundan başka belge sunulmaz
        val belgeAdresi = BELGE_KOKENI + "pdf/" + kaynak.name
        val ust = icerikGorunumu()
        val gorunum = WebView(ust?.context ?: baglam)
        var bitti = false
        var yazmaBasladi = false
        var cizimBekleniyor = false
        var tanimlayici: ParcelFileDescriptor? = null
        var ayrilmaDinleyicisi: View.OnAttachStateChangeListener? = null

        // Tek temizleme yolu: başarı, hata, iptal, zaman aşımı ve etkinlik kapanışı buradan geçer
        fun bitir(hata: Throwable?) {
            if (bitti) return
            bitti = true
            isleyici.removeCallbacksAndMessages(null)
            ayrilmaDinleyicisi?.let { runCatching { gorunum.removeOnAttachStateChangeListener(it) } }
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
            } catch (t: Throwable) {
                // LinkageError da buraya düşer; süreç çökmez, açıklayıcı hata döner
                val ileti = if (t is LinkageError) PdfYazdirmaKoprusu.ERISILEMEZ_ILETI else t.message ?: "PDF yazdırılamadı"
                bitir(IOException(ileti, t))
            }
        }

        fun sayfaHazir() {
            if (bitti || yazmaBasladi || cizimBekleniyor) return
            cizimBekleniyor = true
            asama(50)
            // Çizim için görünümü geçersiz kıl; yazdırma, belge ekrana
            // çizildiğinde (görsel durum sinyali) ya da yedek süre dolunca başlar
            gorunum.invalidate()
            isleyici.postDelayed({ yazdir() }, CIZIM_YEDEK_MS)
            runCatching {
                gorunum.postVisualStateCallback(0L, object : WebView.VisualStateCallback() {
                    override fun onComplete(requestId: Long) {
                        if (!bitti && !yazmaBasladi) isleyici.postDelayed({ yazdir() }, CIZIM_SONRASI_MS)
                    }
                })
            }
        }

        devam.invokeOnCancellation {
            // Ayrı Handler: zaman aşımı temizliği bu iletiyi silmesin
            Handler(Looper.getMainLooper()).post { bitir(CancellationException("PDF üretimi iptal edildi")) }
        }

        with(gorunum.settings) {
            javaScriptEnabled = false
            allowFileAccess = false
            allowContentAccess = false
            blockNetworkLoads = true
            safeBrowsingEnabled = false // yalnız yerel, uygulamanın ürettiği belge
            loadsImagesAutomatically = true
            offscreenPreRaster = true
        }
        // Görünmeyen WebView'ın çizici süreci dondurulmasın
        gorunum.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
        gorunum.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, istek: WebResourceRequest): WebResourceResponse? {
                val adres = istek.url.toString()
                if (adres.startsWith("data:")) return null
                if (adres == belgeAdresi && istek.method.equals("GET", ignoreCase = true)) {
                    val akis = runCatching { FileInputStream(kaynak) }.getOrNull()
                    if (akis != null) {
                        return WebResourceResponse("text/html", "utf-8", 200, "OK", mapOf("Cache-Control" to "no-store"), akis)
                    }
                }
                return WebResourceResponse("text/plain", "utf-8", 403, "Forbidden", emptyMap(), ByteArrayInputStream(ByteArray(0)))
            }

            override fun shouldOverrideUrlLoading(view: WebView, istek: WebResourceRequest): Boolean = true

            override fun onReceivedError(view: WebView, istek: WebResourceRequest, hata: WebResourceError) {
                if (istek.isForMainFrame) bitir(IOException("PDF için belge yüklenemedi: ${hata.description}"))
            }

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
            // Etkinlik kapanınca pencere ayrılır: kapanan etkinliği tutmadan bitir, üst katman yeniden başlatır
            val dinleyici = object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {}
                override fun onViewDetachedFromWindow(v: View) = bitir(EtkinlikKapandi())
            }
            ayrilmaDinleyicisi = dinleyici
            gorunum.addOnAttachStateChangeListener(dinleyici)
        } else {
            gorunum.measure(
                View.MeasureSpec.makeMeasureSpec(GENISLIK, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(YUKSEKLIK, View.MeasureSpec.EXACTLY),
            )
            gorunum.layout(0, 0, GENISLIK, YUKSEKLIK)
        }
        zamanAsimi(YUKLEME_ZAMAN_ASIMI_MS, "PDF için sayfa yüklenemedi (zaman aşımı)")
        gorunum.loadUrl(belgeAdresi)
    }
}
