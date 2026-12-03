package android.print

import android.os.CancellationSignal
import android.os.ParcelFileDescriptor

/**
 * WebView yazdırma bağdaştırıcısını kullanıcıya iletişim kutusu
 * göstermeden dosyaya yazdırır. LayoutResultCallback ve
 * WriteResultCallback yapıcıları SDK'da paket-özel (gizli) olduğu için bu
 * sınıf android.print paketindedir.
 *
 * Bu yol Android'in herkese açık sözleşmesinde değildir. Genel
 * seçenekler değerlendirildi: PrintManager kullanıcıya sistem yazdırma
 * ekranını açtırır (her PDF için ayrı onay, "ikisi birden"de iki kez);
 * WebView çizimini PdfDocument sayfalarına bölmek CSS sayfa sonlarını,
 * kenar boşluklarını ve seçilebilir/aranabilir Arapça metni kaybettirir.
 * Bu yüzden köprü korunur, ama sınırları kapatılır:
 * - Yapıcılara erişim [kullanilabilir] ile yansıma üzerinden bir kez
 *   denetlenir; erişim kapalıysa yazdırmaya hiç girilmez.
 * - Geri çağrı nesneleri yazdırma başlamadan, eşzamanlı olarak kurulur;
 *   yapıcıda doğabilecek LinkageError [yaz] içinde yakalanır.
 * - Bağdaştırıcı çağrılarının hepsi Throwable sınırıyla sarılıdır; hata
 *   açıklayıcı ileti olarak [bitti] işlevine gider, süreç çökmez.
 * Geri çağrılar ana iş parçacığında gelir; [bitti] hata yoksa null alır
 * ve en fazla bir kez çağrılır.
 */
internal object PdfYazdirmaKoprusu {
    /** Sistem bu yolu kapatmışsa kullanıcıya gösterilecek açıklama. */
    const val ERISILEMEZ_ILETI =
        "Bu Android sürümü PDF yazdırma arayüzüne erişime izin vermiyor; PDF yerine EPUB ya da HTML seçin"

    /**
     * Gizli yapıcılara çalışma zamanında erişilebiliyor mu. Android SDK
     * dışı arayüz kısıtı yapıcıyı engellerse yansıma onu göremez.
     */
    val kullanilabilir: Boolean by lazy {
        runCatching {
            PrintDocumentAdapter.LayoutResultCallback::class.java.getDeclaredConstructor()
            PrintDocumentAdapter.WriteResultCallback::class.java.getDeclaredConstructor()
        }.isSuccess
    }

    fun yaz(
        bagdastirici: PrintDocumentAdapter,
        nitelikler: PrintAttributes,
        hedef: ParcelFileDescriptor,
        iptal: CancellationSignal,
        bitti: (String?) -> Unit,
    ) {
        var bildirildi = false
        fun bildir(hata: String?) {
            if (bildirildi) return
            bildirildi = true
            runCatching { bagdastirici.onFinish() }
            bitti(hata)
        }

        fun hataIletisi(t: Throwable): String = when (t) {
            is LinkageError, is SecurityException -> ERISILEMEZ_ILETI
            else -> t.message ?: t::class.java.simpleName
        }

        if (!kullanilabilir) {
            bitti(ERISILEMEZ_ILETI)
            return
        }
        try {
            val yazma = object : PrintDocumentAdapter.WriteResultCallback() {
                override fun onWriteFinished(pages: Array<out PageRange>?) = bildir(null)
                override fun onWriteFailed(error: CharSequence?) = bildir(error?.toString() ?: "PDF yazılamadı")
                override fun onWriteCancelled() = bildir("PDF yazımı iptal edildi")
            }
            val duzen = object : PrintDocumentAdapter.LayoutResultCallback() {
                override fun onLayoutFinished(info: PrintDocumentInfo?, changed: Boolean) {
                    try {
                        bagdastirici.onWrite(arrayOf(PageRange.ALL_PAGES), hedef, iptal, yazma)
                    } catch (t: Throwable) {
                        bildir(hataIletisi(t))
                    }
                }

                override fun onLayoutFailed(error: CharSequence?) = bildir(error?.toString() ?: "PDF sayfa düzeni kurulamadı")
                override fun onLayoutCancelled() = bildir("PDF sayfa düzeni iptal edildi")
            }
            bagdastirici.onStart()
            bagdastirici.onLayout(null, nitelikler, iptal, duzen, null)
        } catch (t: Throwable) {
            bildir(hataIletisi(t))
        }
    }
}
