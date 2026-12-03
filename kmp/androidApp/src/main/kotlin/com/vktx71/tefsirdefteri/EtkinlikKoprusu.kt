package com.vktx71.tefsirdefteri

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.vktx71.tefsirdefteri.uygulama.BirlesikIstek
import com.vktx71.tefsirdefteri.uygulama.SonucSahibi

/**
 * Etkinlik sonuçlarının uygulama ölçeğindeki sahibi. Bekleyen istekler
 * burada durur, etkinlik örneğinde değil: etkinlik yeniden kurulunca
 * Android sonucu yeni etkinliğin aynı sıradaki başlatıcısına teslim
 * eder ve o da sonucu buraya iletir.
 */
class EtkinlikSonuclari {
    companion object {
        const val GORSEL = "gorsel"
        const val KLASOR = "klasor"
        const val ZIP = "zip"
    }

    /** Galeri, klasör ve ZIP seçicileri: aynı anda tek seçici. */
    val seciciler = SonucSahibi<Uri?>(null)

    /** Bildirim izni: eşzamanlı istekler tek pencerede birleşir. */
    val izin = BirlesikIstek(false)

    /** Etkinlik gerçekten kapandı; bekleyenler boş sonuçla biter. */
    fun vazgec() {
        seciciler.vazgec()
        izin.vazgec()
    }
}

/**
 * Bir etkinliğin sonuç başlatıcıları. Başlatıcılar etkinlik oluşturulurken
 * her seferinde aynı sırayla kaydedilir; Android bekleyen sonucu bu
 * sıradan bulduğu için yeniden kurulan etkinlik de sonucu alır. Sonuçlar
 * [EtkinlikSonuclari]'na gider; köprü yalnız başlatır.
 */
class EtkinlikKoprusu(val etkinlik: ComponentActivity, sonuclar: EtkinlikSonuclari) {
    private val gorsel: ActivityResultLauncher<PickVisualMediaRequest> =
        etkinlik.registerForActivityResult(ActivityResultContracts.PickVisualMedia()) {
            sonuclar.seciciler.teslim(EtkinlikSonuclari.GORSEL, it)
        }
    private val klasor: ActivityResultLauncher<Uri?> =
        etkinlik.registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) {
            sonuclar.seciciler.teslim(EtkinlikSonuclari.KLASOR, it)
        }
    private val zip: ActivityResultLauncher<Array<String>> =
        etkinlik.registerForActivityResult(ActivityResultContracts.OpenDocument()) {
            sonuclar.seciciler.teslim(EtkinlikSonuclari.ZIP, it)
        }
    private val izin: ActivityResultLauncher<String> =
        etkinlik.registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            sonuclar.izin.teslim(it)
        }

    /** Seçici türüne göre başlatır; [tur] [EtkinlikSonuclari] sabitlerinden biri. */
    fun seciciBaslat(tur: String) {
        when (tur) {
            EtkinlikSonuclari.GORSEL -> gorsel.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            EtkinlikSonuclari.KLASOR -> klasor.launch(null)
            EtkinlikSonuclari.ZIP -> zip.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
            else -> error("Bilinmeyen seçici: $tur")
        }
    }

    fun izinBaslat(izinAdi: String) = izin.launch(izinAdi)
}
