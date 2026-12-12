package com.vktx71.tefsirdefteri.masaustu

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition

/** Tam ekrandan önceki pencere durumu; çıkışta olduğu gibi geri konur. */
data class OncekiPencere(
    val yerlesim: WindowPlacement,
    val konum: WindowPosition,
    val boyut: DpSize,
)

/**
 * F11 / Esc tam ekran durum makinesi. Girişte pencerenin yerleşimi, konumu
 * ve boyutu bir kez saklanır (tam ekrandayken ikinci giriş üzerine yazmaz);
 * çıkış saklanan durumu verir ve makineyi sıfırlar. F11 ve Esc aynı yolu
 * kullanır. Saf mantıktır; AWT/Win32 işini çağıran taraf yapar.
 */
class TamEkranDurumu {
    var onceki: OncekiPencere? = null
        private set

    val tamEkranda: Boolean get() = onceki != null

    /** Tam ekrana girer; zaten tam ekrandaysa ya da şu anki yerleşim tam ekransa false. */
    fun gir(simdiki: OncekiPencere): Boolean {
        if (onceki != null || simdiki.yerlesim == WindowPlacement.Fullscreen) return false
        onceki = simdiki
        return true
    }

    /** Tam ekrandan çıkar; dönülecek durumu verir (tam ekranda değilse null). */
    fun cik(): OncekiPencere? = onceki.also { onceki = null }

    fun degistir(simdiki: OncekiPencere): OncekiPencere? = if (tamEkranda) cik() else { gir(simdiki); null }
}
