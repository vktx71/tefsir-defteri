package com.vktx71.tefsirdefteri

import android.app.Application
import com.vktx71.tefsirdefteri.kaynak.AndroidAgDurumu
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import com.vktx71.tefsirdefteri.uygulama.HataGunlugu
import okio.FileSystem
import okio.Path.Companion.toOkioPath

/** Süreç boyunca tek kapsayıcı: dil değişip etkinlik yeniden kurulsa da işler sürer. */
class TefsirDefteriUygulamasi : Application() {
    lateinit var platform: AndroidPlatformHizmetleri
        private set
    val kapsayici: UygulamaKapsayici by lazy { UygulamaKapsayici(FileSystem.SYSTEM, platform) }

    /** Önceki çalışma yakalanmayan istisnayla kapandıysa günlük yolu; ilk etkinlik bir kez bildirir. */
    var oncekiCokmeGunlugu: String? = null

    override fun onCreate() {
        super.onCreate()
        hataYakalayicisiniKur()
        AndroidAgDurumu.kur(this)
        platform = AndroidPlatformHizmetleri(this)
    }

    /**
     * Yakalanmayan istisna `hata-gunlugu.txt` dosyasına yazılır (Python
     * main.py `_log_uncaught`); Android süreci yine sonlandırır, bu yüzden
     * bir işaret dosyası bırakılır ve sonraki açılışta kullanıcıya günlük
     * yolu bildirilir.
     */
    private fun hataYakalayicisiniKur() {
        val gunlukYolu = java.io.File(filesDir, HataGunlugu.DOSYA_ADI)
        val isaret = java.io.File(filesDir, COKME_ISARETI)
        if (isaret.isFile) {
            oncekiCokmeGunlugu = gunlukYolu.path
            isaret.delete()
        }
        val onceki = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                HataGunlugu(FileSystem.SYSTEM, gunlukYolu.toOkioPath()).yaz(java.util.Date().toString(), e.stackTraceToString())
                isaret.writeText("1")
            }
            onceki?.uncaughtException(t, e)
        }
    }

    private companion object {
        const val COKME_ISARETI = "son-cokme"
    }
}
