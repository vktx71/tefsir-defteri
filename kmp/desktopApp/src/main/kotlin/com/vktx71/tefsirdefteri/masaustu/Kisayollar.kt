package com.vktx71.tefsirdefteri.masaustu

import androidx.compose.ui.input.key.Key

/** Menüden ya da klavyeden verilen masaüstü komutları. */
enum class Komut {
    SONRAKI_BOLGE, ONCEKI_BOLGE,
    SEKMEYI_KAPAT, SONRAKI_SEKME, ONCEKI_SEKME,
    PANEL_EKLE, PANELI_KAPAT,
    ARA, METINDE_ARA, AGACI_AC_KAPA,
    ONCEKI_BOLUM, SONRAKI_BOLUM,
    YAZI_BUYUT, YAZI_KUCULT,
    DISA_AKTAR, DEFTER_BILGISI, AYARLAR,
    YENI_DEFTER, DEFTER_AC, DEFTERI_KAPAT, CIKIS,
    TAM_EKRAN, KISAYOLLAR, GERI,
    KAYDET, AYET_EKLE, TEFSIR_EKLE,
    SONRAKI_ESLESME, ONCEKI_ESLESME,
    TUMUNU_YENIDEN_INDIR,
    // Araçlar menüsündeki biçime özel dışa aktarma ve yönlendirme taraması (Madde 19)
    EPUB_OLUSTUR, PDF_OLUSTUR, HTML_OLUSTUR, YONLENDIRME_TARAMASI,
}

/**
 * Tuş birleşimi ile komut eşlemesi (Python sürümündeki QShortcut'lar).
 * Saf işlevdir; pencere olay sınıfına bağlı değildir, birim testle sınanır.
 */
object Kisayollar {
    fun coz(tus: Key, ctrl: Boolean, shift: Boolean, alt: Boolean): Komut? {
        // Ctrl ve Alt birlikte AltGr demektir (Windows); komut sayılmaz
        if (ctrl && alt) return null
        if (!ctrl && !alt) return when (tus) {
            Key.F6 -> if (shift) Komut.ONCEKI_BOLGE else Komut.SONRAKI_BOLGE
            Key.F11 -> if (shift) null else Komut.TAM_EKRAN
            Key.F1 -> if (shift) null else Komut.KISAYOLLAR
            // F3 / Shift+F3 metin içi aramada her yerden çalışır (Madde 36)
            Key.F3 -> if (shift) Komut.ONCEKI_ESLESME else Komut.SONRAKI_ESLESME
            Key.Escape -> if (shift) null else Komut.GERI
            else -> null
        }
        if (alt) return when (tus) {
            Key.DirectionLeft -> if (shift) null else Komut.ONCEKI_BOLUM
            Key.DirectionRight -> if (shift) null else Komut.SONRAKI_BOLUM
            else -> null
        }
        // Yalnız Ctrl (Shift ile ya da Shift'siz)
        return when (tus) {
            Key.Tab -> if (shift) Komut.ONCEKI_SEKME else Komut.SONRAKI_SEKME
            Key.PageDown -> if (shift) null else Komut.SONRAKI_SEKME
            Key.PageUp -> if (shift) null else Komut.ONCEKI_SEKME
            Key.W -> if (shift) Komut.PANELI_KAPAT else Komut.SEKMEYI_KAPAT
            // Ctrl+F okuma panelinde metin içi arama (panel boşsa ya da ağaçtaysa ağaç araması); Ctrl+Shift+F her zaman ağaç
            Key.F -> if (shift) Komut.ARA else Komut.METINDE_ARA
            Key.T -> if (shift) null else Komut.PANEL_EKLE
            Key.E -> if (shift) null else Komut.DISA_AKTAR
            Key.I -> if (shift) null else Komut.DEFTER_BILGISI
            Key.Comma -> if (shift) null else Komut.AYARLAR
            Key.N -> if (shift) null else Komut.YENI_DEFTER
            Key.O -> if (shift) null else Komut.DEFTER_AC
            Key.B -> if (shift) null else Komut.AGACI_AC_KAPA
            Key.Q -> if (shift) null else Komut.CIKIS
            Key.S -> if (shift) null else Komut.KAYDET
            // Ctrl++ çoğu klavyede Ctrl+= ya da Ctrl+Shift+= olarak gelir
            Key.Plus, Key.Equals, Key.NumPadAdd -> Komut.YAZI_BUYUT
            Key.Minus, Key.NumPadSubtract -> if (shift) null else Komut.YAZI_KUCULT
            else -> null
        }
    }

    /** Menüde ve yardımda gösterilen tuş adı. */
    fun etiket(k: Komut): String? = when (k) {
        Komut.SONRAKI_BOLGE -> "F6"
        Komut.ONCEKI_BOLGE -> "Shift+F6"
        Komut.SEKMEYI_KAPAT -> "Ctrl+W"
        Komut.SONRAKI_SEKME -> "Ctrl+Tab"
        Komut.ONCEKI_SEKME -> "Ctrl+Shift+Tab"
        Komut.PANEL_EKLE -> "Ctrl+T"
        Komut.PANELI_KAPAT -> "Ctrl+Shift+W"
        Komut.ARA -> "Ctrl+Shift+F"
        Komut.METINDE_ARA -> "Ctrl+F"
        Komut.AGACI_AC_KAPA -> "Ctrl+B"
        Komut.ONCEKI_BOLUM -> "Alt+←"
        Komut.SONRAKI_BOLUM -> "Alt+→"
        Komut.YAZI_BUYUT -> "Ctrl++"
        Komut.YAZI_KUCULT -> "Ctrl+-"
        Komut.DISA_AKTAR -> "Ctrl+E"
        Komut.DEFTER_BILGISI -> "Ctrl+I"
        Komut.AYARLAR -> "Ctrl+,"
        Komut.YENI_DEFTER -> "Ctrl+N"
        Komut.DEFTER_AC -> "Ctrl+O"
        Komut.CIKIS -> "Ctrl+Q"
        Komut.TAM_EKRAN -> "F11"
        Komut.KISAYOLLAR -> "F1"
        Komut.GERI -> "Esc"
        Komut.KAYDET -> "Ctrl+S"
        Komut.SONRAKI_ESLESME -> "F3"
        Komut.ONCEKI_ESLESME -> "Shift+F3"
        Komut.DEFTERI_KAPAT, Komut.AYET_EKLE, Komut.TEFSIR_EKLE, Komut.TUMUNU_YENIDEN_INDIR,
        Komut.EPUB_OLUSTUR, Komut.PDF_OLUSTUR, Komut.HTML_OLUSTUR, Komut.YONLENDIRME_TARAMASI -> null
    }

    /** Alt+harf menü erişim tuşu için harf; harf tuşu değilse null. */
    fun harf(tus: Key): Char? = HARFLER[tus]

    private val HARFLER: Map<Key, Char> = mapOf(
        Key.A to 'A', Key.B to 'B', Key.C to 'C', Key.D to 'D', Key.E to 'E', Key.F to 'F', Key.G to 'G',
        Key.H to 'H', Key.I to 'I', Key.J to 'J', Key.K to 'K', Key.L to 'L', Key.M to 'M', Key.N to 'N',
        Key.O to 'O', Key.P to 'P', Key.Q to 'Q', Key.R to 'R', Key.S to 'S', Key.T to 'T', Key.U to 'U',
        Key.V to 'V', Key.W to 'W', Key.X to 'X', Key.Y to 'Y', Key.Z to 'Z',
    )
}

/**
 * Odak bölgeleri: ağaç (görünürse) ve okuma panelleri. F6 bunlar arasında
 * döngüsel geçer; ağaç gizliyse yalnız paneller dolaşılır.
 */
object OdakBolgeleri {
    /** -1 ağaç, 0.. panel sırası. */
    fun sonraki(simdiki: Int, panelSayisi: Int, agacGorunur: Boolean, yon: Int): Int {
        val bolgeler = buildList {
            if (agacGorunur) add(-1)
            addAll(0 until panelSayisi)
        }
        if (bolgeler.isEmpty()) return simdiki
        val i = bolgeler.indexOf(simdiki).let { if (it < 0) (if (yon > 0) -1 else 0) else it }
        return bolgeler[(i + yon).mod(bolgeler.size)]
    }
}
