package com.vktx71.tefsirdefteri

import android.app.Application
import com.vktx71.tefsirdefteri.kaynak.AndroidAgDurumu
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import okio.FileSystem

/** Süreç boyunca tek kapsayıcı: dil değişip etkinlik yeniden kurulsa da işler sürer. */
class TefsirDefteriUygulamasi : Application() {
    lateinit var platform: AndroidPlatformHizmetleri
        private set
    val kapsayici: UygulamaKapsayici by lazy { UygulamaKapsayici(FileSystem.SYSTEM, platform) }

    override fun onCreate() {
        super.onCreate()
        AndroidAgDurumu.kur(this)
        platform = AndroidPlatformHizmetleri(this)
    }
}
