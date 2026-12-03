package com.vktx71.tefsirdefteri.masaustu

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.ptr.IntByReference
import java.awt.Window

/**
 * Windows'ta başlık çubuğunu uygulama temasına uydurur (DWM'nin
 * "immersive dark mode" özniteliği). Windows dışında, eski Windows'ta ya da
 * yerel kitaplık yüklenemezse hiçbir şey yapmaz; hata uygulamaya taşınmaz.
 */
internal object WindowsBasligi {
    private val windowsMu = System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)

    @Suppress("FunctionName")
    private interface Dwm : Library {
        fun DwmSetWindowAttribute(hwnd: Pointer, oznitelik: Int, deger: IntByReference, boyut: Int): Int
    }

    @Suppress("FunctionName")
    private interface User32 : Library {
        fun SetWindowPos(hwnd: Pointer, sonra: Pointer?, x: Int, y: Int, cx: Int, cy: Int, bayraklar: Int): Boolean
    }

    private val dwm: Dwm? by lazy { if (windowsMu) runCatching { Native.load("dwmapi", Dwm::class.java) }.getOrNull() else null }
    private val user32: User32? by lazy { if (windowsMu) runCatching { Native.load("user32", User32::class.java) }.getOrNull() else null }

    /** Windows 10 20H1 ve sonrası. */
    private const val DWMWA_USE_IMMERSIVE_DARK_MODE = 20
    /** Windows 10 1809-1909 sürümlerindeki belgelenmemiş eski numara. */
    private const val DWMWA_USE_IMMERSIVE_DARK_MODE_ESKI = 19
    /** SWP_NOSIZE | SWP_NOMOVE | SWP_NOZORDER | SWP_NOACTIVATE | SWP_FRAMECHANGED: çerçeve hemen yeniden çizilir. */
    private const val CERCEVEYI_YENILE = 0x0001 or 0x0002 or 0x0004 or 0x0010 or 0x0020

    fun uygula(pencere: Window, koyu: Boolean) {
        if (!windowsMu || !pencere.isDisplayable) return
        runCatching {
            val d = dwm ?: return
            val hwnd = Native.getWindowPointer(pencere) ?: return
            val deger = IntByReference(if (koyu) 1 else 0)
            if (d.DwmSetWindowAttribute(hwnd, DWMWA_USE_IMMERSIVE_DARK_MODE, deger, 4) != 0) {
                d.DwmSetWindowAttribute(hwnd, DWMWA_USE_IMMERSIVE_DARK_MODE_ESKI, deger, 4)
            }
            user32?.SetWindowPos(hwnd, null, 0, 0, 0, 0, CERCEVEYI_YENILE)
        }
    }
}
