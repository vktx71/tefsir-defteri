package com.vktx71.tefsirdefteri

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.vktx71.tefsirdefteri.ui.GorunumTercihleri
import com.vktx71.tefsirdefteri.ui.UygulamaKoku
import com.vktx71.tefsirdefteri.ui.tema.TemaSecimi
import com.vktx71.tefsirdefteri.ui.tema.UygulamaTemasi
import com.vktx71.tefsirdefteri.ui.tema.koyuMu

class AnaEtkinlik : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var temaAdi by rememberSaveable { mutableStateOf(TemaSecimi.KOYU.name) }
            var dinamik by rememberSaveable { mutableStateOf(true) }
            var yuksekKontrast by rememberSaveable { mutableStateOf(false) }
            val tercihler = GorunumTercihleri(TemaSecimi.valueOf(temaAdi), dinamik, yuksekKontrast)

            SistemCubuklari(tercihler.tema.koyuMu())
            UygulamaTemasi(
                secim = tercihler.tema,
                dinamikRenk = tercihler.dinamikRenk,
                yuksekKontrast = tercihler.yuksekKontrast,
            ) {
                UygulamaKoku(
                    surum = BuildConfig.VERSION_NAME,
                    tercihler = tercihler,
                    onTercihlerDegisti = {
                        temaAdi = it.tema.name
                        dinamik = it.dinamikRenk
                        yuksekKontrast = it.yuksekKontrast
                    },
                )
            }
        }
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
