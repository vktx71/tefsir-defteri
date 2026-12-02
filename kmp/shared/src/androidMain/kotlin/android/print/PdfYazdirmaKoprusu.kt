package android.print

import android.os.CancellationSignal
import android.os.ParcelFileDescriptor

/**
 * WebView yazdırma bağdaştırıcısını kullanıcıya iletişim kutusu
 * göstermeden dosyaya yazdırır. LayoutResultCallback ve
 * WriteResultCallback yapıcıları SDK'da paket-özel göründüğü için bu
 * sınıf android.print paketindedir. Geri çağrılar ana iş parçacığında
 * gelir; [bitti] hata yoksa null alır.
 */
internal object PdfYazdirmaKoprusu {
    fun yaz(
        bagdastirici: PrintDocumentAdapter,
        nitelikler: PrintAttributes,
        hedef: ParcelFileDescriptor,
        iptal: CancellationSignal,
        bitti: (String?) -> Unit,
    ) {
        bagdastirici.onStart()
        bagdastirici.onLayout(null, nitelikler, iptal, object : PrintDocumentAdapter.LayoutResultCallback() {
            override fun onLayoutFinished(info: PrintDocumentInfo?, changed: Boolean) {
                bagdastirici.onWrite(arrayOf(PageRange.ALL_PAGES), hedef, iptal, object : PrintDocumentAdapter.WriteResultCallback() {
                    override fun onWriteFinished(pages: Array<out PageRange>?) {
                        bagdastirici.onFinish()
                        bitti(null)
                    }

                    override fun onWriteFailed(error: CharSequence?) {
                        bagdastirici.onFinish()
                        bitti(error?.toString() ?: "PDF yazılamadı")
                    }

                    override fun onWriteCancelled() {
                        bagdastirici.onFinish()
                        bitti("PDF yazımı iptal edildi")
                    }
                })
            }

            override fun onLayoutFailed(error: CharSequence?) {
                bagdastirici.onFinish()
                bitti(error?.toString() ?: "PDF sayfa düzeni kurulamadı")
            }

            override fun onLayoutCancelled() {
                bagdastirici.onFinish()
                bitti("PDF sayfa düzeni iptal edildi")
            }
        }, null)
    }
}
