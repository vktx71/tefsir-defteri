package com.vktx71.tefsirdefteri

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.CompletableDeferred

/**
 * Etkinlik sonuç başlatıcılarını askıya alınabilir işlevlere çevirir.
 * Başlatıcılar etkinlik oluşturulurken kaydedilmek zorundadır; bu yüzden
 * köprü onCreate içinde kurulur. Aynı anda tek istek beklenir.
 */
class EtkinlikKoprusu(val etkinlik: ComponentActivity) {
    private var gorselBekleyen: CompletableDeferred<Uri?>? = null
    private var klasorBekleyen: CompletableDeferred<Uri?>? = null
    private var zipBekleyen: CompletableDeferred<Uri?>? = null
    private var izinBekleyen: CompletableDeferred<Boolean>? = null

    private val gorsel = etkinlik.registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { gorselBekleyen?.complete(it) }
    private val klasor = etkinlik.registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { klasorBekleyen?.complete(it) }
    private val zip = etkinlik.registerForActivityResult(ActivityResultContracts.OpenDocument()) { zipBekleyen?.complete(it) }
    private val izin = etkinlik.registerForActivityResult(ActivityResultContracts.RequestPermission()) { izinBekleyen?.complete(it) }

    suspend fun gorselSec(): Uri? {
        val d = CompletableDeferred<Uri?>().also { gorselBekleyen = it }
        gorsel.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        return d.await()
    }

    suspend fun klasorSec(): Uri? {
        val d = CompletableDeferred<Uri?>().also { klasorBekleyen = it }
        klasor.launch(null)
        return d.await()
    }

    suspend fun zipSec(): Uri? {
        val d = CompletableDeferred<Uri?>().also { zipBekleyen = it }
        zip.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
        return d.await()
    }

    suspend fun izinIste(izinAdi: String): Boolean {
        val d = CompletableDeferred<Boolean>().also { izinBekleyen = it }
        izin.launch(izinAdi)
        return d.await()
    }

    /** Etkinlik kapanırken bekleyen istekler boş sonuçla biter. */
    fun kapat() {
        gorselBekleyen?.complete(null)
        klasorBekleyen?.complete(null)
        zipBekleyen?.complete(null)
        izinBekleyen?.complete(false)
    }
}
