package com.vktx71.tefsirdefteri

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.vktx71.tefsirdefteri.ui.UygulamaKoku
import com.vktx71.tefsirdefteri.ui.tema.koyuMu
import com.vktx71.tefsirdefteri.uygulama.AyarDeposu
import okio.FileSystem

class AnaEtkinlik : ComponentActivity() {
    private lateinit var kopru: EtkinlikKoprusu

    private val uygulama get() = application as TefsirDefteriUygulamasi

    override fun attachBaseContext(taban: Context) {
        // API 33 öncesinde uygulama içi dil, etkinlik bağlamına buradan uygulanır
        val app = taban.applicationContext as? TefsirDefteriUygulamasi
        val dil = app?.let { runCatching { AyarDeposu(FileSystem.SYSTEM, it.platform.ayarKlasoru / "ayarlar.json").oku().dil }.getOrNull() }
        super.attachBaseContext(if (app != null && dil != null) app.platform.dilliBaglam(taban, dil) else taban)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Başlatıcılar her oluşturmada aynı sırayla kaydedilir; bekleyen sonuç yeni etkinliğe gelir
        kopru = EtkinlikKoprusu(this, uygulama.platform.sonuclar)
        uygulama.platform.kopru = kopru
        val k = uygulama.kapsayici
        // API 33+: Android'in uygulama dili tek kaynak; ayar dosyası ilk çizimden önce ona uyar
        uygulama.platform.diliEsitle(k)
        setContent {
            SistemCubuklari(k.ayarlar.tema.koyuMu())
            UygulamaKoku(k)
        }
    }

    override fun onDestroy() {
        if (uygulama.platform.kopru === kopru) uygulama.platform.kopru = null
        // Yeniden kurulmak için yıkılan etkinliğin bekleyen sonuçları korunur
        if (isFinishing && !isChangingConfigurations) uygulama.platform.sonuclar.vazgec()
        super.onDestroy()
    }

    /**
     * Durum ve gezinme çubuğu simgeleri uygulama içi temaya uyar; sistemin
     * gece moduna bakılmaz, böylece Android 8 ve 9'da da doğru görünür.
     */
    @Composable
    private fun SistemCubuklari(koyu: Boolean) {
        LaunchedEffect(koyu) {
            val stil = if (koyu) SystemBarStyle.dark(Color.TRANSPARENT)
            else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            enableEdgeToEdge(statusBarStyle = stil, navigationBarStyle = stil)
        }
    }
}
