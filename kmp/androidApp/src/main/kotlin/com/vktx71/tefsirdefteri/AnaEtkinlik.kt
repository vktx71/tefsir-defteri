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
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.vktx71.tefsirdefteri.ui.tema.koyuMu

class AnaEtkinlik : ComponentActivity() {
    private lateinit var kopru: EtkinlikKoprusu

    private val uygulama get() = application as TefsirDefteriUygulamasi

    override fun attachBaseContext(taban: Context) {
        // API 33 öncesinde uygulama içi dil, etkinlik bağlamına buradan uygulanır
        val app = taban.applicationContext as? TefsirDefteriUygulamasi
        // Kapsayıcı ilk açılışta sistem dilini algılar (ayar dosyası yokken Türkçeye düşülmez)
        val dil = app?.let { runCatching { it.kapsayici.ayarlar.dil }.getOrNull() }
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
        // Önceki çalışma çöktüyse günlük yolu bir kez bildirilir (Madde 11)
        uygulama.oncekiCokmeGunlugu?.let { yol ->
            uygulama.oncekiCokmeGunlugu = null
            lifecycleScope.launch {
                val metin = com.vktx71.tefsirdefteri.ui.BildirimMetinleri.oncekiCokme(yol)
                android.widget.Toast.makeText(this@AnaEtkinlik, metin, android.widget.Toast.LENGTH_LONG).show()
            }
        }
        if (savedInstanceState == null) defterIstegiIsle(intent)
        setContent {
            SistemCubuklari(k.ayarlar.tema.koyuMu())
            UygulamaKoku(k)
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        defterIstegiIsle(intent)
    }

    /**
     * Dosya yöneticisinden ya da ekten açılan .tdp (ACTION_VIEW): içerik
     * okunur, defter klasörüne alınır ve açılır. Hata kullanıcıya bildirilir.
     */
    private fun defterIstegiIsle(intent: android.content.Intent?) {
        if (intent?.action != android.content.Intent.ACTION_VIEW) return
        val uri = intent.data ?: return
        val k = uygulama.kapsayici
        lifecycleScope.launch {
            val sonuc = runCatching {
                val bayt = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.use { girdi ->
                        val sinir = com.vktx71.tefsirdefteri.cekirdek.DefterJson.EN_BUYUK_DOSYA_BAYT
                        val tampon = java.io.ByteArrayOutputStream()
                        val parca = ByteArray(64 * 1024)
                        var toplam = 0L
                        while (true) {
                            val n = girdi.read(parca)
                            if (n < 0) break
                            toplam += n
                            if (toplam > sinir) throw com.vktx71.tefsirdefteri.cekirdek.DefterHatasi.CokBuyuk(toplam)
                            tampon.write(parca, 0, n)
                        }
                        tampon.toByteArray()
                    } ?: throw java.io.FileNotFoundException(uri.toString())
                }
                k.defterIceAktar(bayt)
            }
            val metin = com.vktx71.tefsirdefteri.ui.BildirimMetinleri.iceAktarma(sonuc)
            android.widget.Toast.makeText(this@AnaEtkinlik, metin, android.widget.Toast.LENGTH_LONG).show()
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
