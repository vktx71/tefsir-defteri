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

/**
 * AWT pencere zeminini tema zeminine eşitler. Swing'in varsayılan açık gri
 * zemini, Compose yüzeyinin örtmediği kenar piksellerinde (DPI ölçeklemesi,
 * tam ekran geçişi) görünmesin diye pencere, kök bölme, katmanlı bölme ve
 * içerik bölmesi aynı renge boyanır.
 */
internal object PencereZemini {
    fun uygula(pencere: Window, argb: Int) {
        val renk = java.awt.Color(argb, true).let { java.awt.Color(it.red, it.green, it.blue) }
        pencere.background = renk
        (pencere as? javax.swing.RootPaneContainer)?.let { k ->
            k.rootPane.background = renk
            k.layeredPane.background = renk
            k.contentPane.background = renk
        }
        pencere.repaint()
    }
}

/**
 * Windows'ta tam ekranı gerçekten çerçevesiz yapar. Compose'un tam ekranı
 * Windows'ta süslemeli pencerede başlık çubuğunu ve görev çubuğunu açık
 * bırakır; burada başlık ve kenarlık biçemleri kaldırılır, pencere bulunduğu
 * ekranın tamamına yerleştirilir. Çıkışta eski biçem geri verilir.
 * Windows dışında hiçbir şey yapmaz; hata uygulamaya taşınmaz.
 */
internal object WindowsTamEkran {
    private val windowsMu = System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)

    @Suppress("FunctionName")
    private interface User32 : Library {
        fun GetWindowLongW(hwnd: Pointer, indeks: Int): Int
        fun SetWindowLongW(hwnd: Pointer, indeks: Int, deger: Int): Int
        fun MonitorFromWindow(hwnd: Pointer, bayrak: Int): Pointer?
        fun GetMonitorInfoW(ekran: Pointer, bilgi: IntArray): Boolean
        fun SetWindowPos(hwnd: Pointer, sonra: Pointer?, x: Int, y: Int, cx: Int, cy: Int, bayraklar: Int): Boolean
    }

    private val user32: User32? by lazy { if (windowsMu) runCatching { Native.load("user32", User32::class.java) }.getOrNull() else null }

    private const val GWL_STYLE = -16
    private const val WS_CAPTION = 0x00C00000
    private const val WS_THICKFRAME = 0x00040000
    private const val MONITOR_DEFAULTTONEAREST = 2
    private const val SWP_NOSIZE = 0x0001
    private const val SWP_NOMOVE = 0x0002
    private const val SWP_NOZORDER = 0x0004
    private const val SWP_FRAMECHANGED = 0x0020
    private const val SWP_SHOWWINDOW = 0x0040
    private const val SWP_NOOWNERZORDER = 0x0200

    /** Çerçevesi kaldırılmış pencerelerin eski biçemi. */
    private val eskiBicem = java.util.WeakHashMap<Window, Int>()

    /** Tam ekran biçemi: başlık ve boyutlandırma kenarı çıkarılır (saf, test edilir). */
    internal fun tamEkranBicemi(bicem: Int): Int = bicem and (WS_CAPTION or WS_THICKFRAME).inv()

    /** HWND_NOTOPMOST: tam ekranda kalmış olası "en üstte" durumu çıkışta kaldırılır. */
    private val HWND_NOTOPMOST = Pointer(-2L)

    /**
     * Biçem, tam ekran yerleşimi uygulanmadan ÖNCE saklanır. Eskiden biçem AWT
     * tam ekran geçişinden sonra okunuyordu; o anda başlık zaten kaldırılmış
     * olabildiğinden çıkışta çerçevesiz biçem "geri" veriliyordu.
     */
    fun bicemiKaydet(pencere: Window) {
        if (!windowsMu || !pencere.isDisplayable) return
        runCatching {
            val u = user32 ?: return
            val hwnd = Native.getWindowPointer(pencere) ?: return
            eskiBicem.putIfAbsent(pencere, u.GetWindowLongW(hwnd, GWL_STYLE))
        }
    }

    fun uygula(pencere: Window, tamEkran: Boolean) {
        if (!windowsMu || !pencere.isDisplayable) return
        runCatching {
            val u = user32 ?: return
            val hwnd = Native.getWindowPointer(pencere) ?: return
            if (tamEkran) {
                val bicem = eskiBicem.getOrPut(pencere) { u.GetWindowLongW(hwnd, GWL_STYLE) }
                u.SetWindowLongW(hwnd, GWL_STYLE, tamEkranBicemi(bicem))
                val ekran = u.MonitorFromWindow(hwnd, MONITOR_DEFAULTTONEAREST) ?: return
                // MONITORINFO: cbSize, rcMonitor (4), rcWork (4), dwFlags = 10 int
                val bilgi = IntArray(10).also { it[0] = 40 }
                if (!u.GetMonitorInfoW(ekran, bilgi)) return
                u.SetWindowPos(
                    hwnd, null, bilgi[1], bilgi[2], bilgi[3] - bilgi[1], bilgi[4] - bilgi[2],
                    SWP_FRAMECHANGED or SWP_NOOWNERZORDER or SWP_SHOWWINDOW,
                )
            } else {
                val kayitli = eskiBicem.remove(pencere)
                // Kayıt yoksa bile başlık ve kenar zorla geri eklenir: pencere çerçevesiz kalmaz
                val bicem = (kayitli ?: u.GetWindowLongW(hwnd, GWL_STYLE)) or WS_CAPTION or WS_THICKFRAME
                u.SetWindowLongW(hwnd, GWL_STYLE, bicem)
                u.SetWindowPos(hwnd, HWND_NOTOPMOST, 0, 0, 0, 0, SWP_NOMOVE or SWP_NOSIZE or SWP_FRAMECHANGED or SWP_SHOWWINDOW)
            }
        }
    }
}

/**
 * Tam ekrandan çıkışta pencerenin boş ya da kırpık kalmaması için AWT
 * yerleşimini ve Compose yüzeyini baştan kurar. [boyutuDurt] verilirse
 * boyut bir piksel değiştirilip geri alınır: Windows'ta biçem geri
 * verildikten sonra AWT kenar paylarını ve Compose çizim yüzeyini ancak
 * gerçek bir boyut olayıyla yeniler.
 */
internal object PencereYenileme {
    /**
     * Tam ekrandan çıkışta AWT durumunu sırayla geri koyar: önce tam ekran
     * penceresi bırakılır, sonra (biçem geri verildikten sonra) büyütülmüşse
     * MAXIMIZED_BOTH, değilse NORMAL ve saklanan sınırlar uygulanır.
     */
    fun tamEkrandanDon(pencere: Window, onceki: OncekiPencere) {
        if (!pencere.isDisplayable) return
        runCatching {
            val aygit = pencere.graphicsConfiguration?.device
            if (aygit?.fullScreenWindow === pencere) aygit.fullScreenWindow = null
            pencere.isAlwaysOnTop = false
            val cerceve = pencere as? java.awt.Frame ?: return
            if (onceki.yerlesim == androidx.compose.ui.window.WindowPlacement.Maximized) {
                cerceve.extendedState = java.awt.Frame.MAXIMIZED_BOTH
            } else {
                cerceve.extendedState = java.awt.Frame.NORMAL
                val k = onceki.konum
                if (k is androidx.compose.ui.window.WindowPosition.Absolute) {
                    cerceve.setBounds(k.x.value.toInt(), k.y.value.toInt(), onceki.boyut.width.value.toInt(), onceki.boyut.height.value.toInt())
                } else {
                    cerceve.setSize(onceki.boyut.width.value.toInt(), onceki.boyut.height.value.toInt())
                }
            }
        }
    }

    fun yenile(pencere: Window, boyutuDurt: Boolean = false) {
        if (!pencere.isDisplayable) return
        runCatching {
            if (boyutuDurt && pencere is java.awt.Frame && pencere.extendedState == java.awt.Frame.NORMAL) {
                val r = pencere.bounds
                pencere.setSize(r.width, r.height + 1)
                pencere.bounds = r
            }
            pencere.invalidate()
            pencere.validate()
            (pencere as? javax.swing.RootPaneContainer)?.let { k ->
                k.rootPane.revalidate()
                k.contentPane.revalidate()
                k.rootPane.repaint()
            }
            pencere.repaint()
        }
    }
}

