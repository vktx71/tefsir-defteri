package com.vktx71.tefsirdefteri.masaustu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Menü ve klavye komutlarını o an ekrandaki işleyiciye iletir. Önce
 * pencerenin kendi iletişim kutuları (kısayollar, hakkında, çıkış onayı),
 * sonra açık ekran (defter), sonra gezinme, en son pencere komutları
 * denenir; işleyen ilk katman komutu tüketir.
 */
class KomutYonlendirici {
    var baslik by mutableStateOf("Tefsir Defteri")
    var defterAcik by mutableStateOf(false)
    /** Karşılamada hiç defter yok: boş durumdaki tek ana düğme yeter, araç çubuğundaki "Yeni defter" gizlenir. */
    var defterlerBos by mutableStateOf(false)
    var hakkindaAcik by mutableStateOf(false)

    /** Yardım > Güncellemeleri Denetle; null ise (mağaza paketi) menüde görünmez. */
    var guncellemeDenetle: (() -> Unit)? = null
    var kisayollarAcik by mutableStateOf(false)
    var cikisOnayiAcik by mutableStateOf(false)

    /**
     * Tam ekran okuma modu (Python F11): menü, defter üst çubuğu, ağaç ve
     * durum çubuğu gizlenir, pencere tam ekran olur; Esc ya da F11 çıkar.
     */
    var okumaModu by mutableStateOf(false)

    /**
     * Pencere tam ekran mı (F11). Defter kapalıyken F11 okuma modu olmadan
     * yalnız pencereyi tam ekran yapar; menü etiketi ve Esc buna bakar.
     */
    var tamEkran by mutableStateOf(false)

    /** Görünüm menüsündeki etiket "Tam ekrandan çık" mı. */
    val tamEkrandaMi: Boolean get() = okumaModu || tamEkran

    /**
     * Esc'yi pencere komutundan (tam ekrandan çıkış) önce kullanacak açık
     * yerel öğeler: panel arama çubuğu, "tümünü seç". En son eklenen önce
     * denenir; true dönen Esc'yi tüketir (Neon: tam ekranda Esc önce aramayı
     * kapatır).
     */
    private val escIsleyicileri = mutableListOf<() -> Boolean>()

    /** Esc işleyicisi ekler; dönen işlev onu kaldırır. */
    fun escIsleyicisiEkle(isleyici: () -> Boolean): () -> Unit {
        escIsleyicileri += isleyici
        return { escIsleyicileri.remove(isleyici) }
    }

    /** Açık üst menünün sırası (Alt erişim tuşları ve Sol/Sağ ok dolaşımı); null kapalı. */
    var acikMenu by mutableStateOf<Int?>(null)

    /** Menülerin erişim harfleri (büyük harf), sırasıyla; menü çubuğu çizilirken dile göre yazılır. */
    var menuHarfleri: List<Char> = emptyList()

    /**
     * Alt+harf: harfi taşıyan menüyü açar. Aynı harfi birden çok menü
     * taşıyorsa (Türkçede Dosya ve Düzenle) art arda basış sıradakine geçer.
     */
    fun menuHarfi(c: Char): Boolean {
        if (okumaModu) return false
        val adaylar = menuHarfleri.withIndex().filter { it.value == c.uppercaseChar() }.map { it.index }
        if (adaylar.isEmpty()) return false
        val simdiki = adaylar.indexOf(acikMenu)
        acikMenu = adaylar[(simdiki + 1).mod(adaylar.size)]
        return true
    }

    /** Yalnız Alt: menü çubuğunu açar (ilk menü) ya da açık menüyü kapatır. */
    fun menuAcKapa() {
        if (okumaModu) return
        acikMenu = if (acikMenu == null && menuHarfleri.isNotEmpty()) 0 else null
    }

    /** Açık menüden yan menüye geçer (Sol/Sağ ok); [yon] +1 sonraki, -1 önceki. */
    fun yanMenu(yon: Int) {
        val i = acikMenu ?: return
        val n = menuHarfleri.size.takeIf { it > 0 } ?: return
        acikMenu = (i + yon).mod(n)
    }

    /** Etkin defterin panel sayısı (Görünüm > Panel sayısı; Madde 18); defter kapalıyken 0. */
    var panelSayisi by mutableStateOf(0)

    /** Panel sayısını doğrudan ayarlar (fazla paneller kapanır, eksikler eklenir). */
    var panelSayisiIslevi: ((Int) -> Unit)? = null

    /** Dosya > Son Defterler: verilen defteri açar (Madde 14); karşılama gezinmesi bağlar. */
    var defterAcIslevi: ((okio.Path) -> Unit)? = null

    /** Etkin defterin panel yerleşimi yan yana mı (menüdeki seçili durum). */
    var yanYanaMi by mutableStateOf(true)

    /** Açık ekranın işleyicisi (defter çalışma ekranı). */
    var ekran: ((Komut) -> Boolean)? = null

    /** Gezinme kökünün işleyicisi (yeni defter, ayarlar, geri). */
    var gezinme: (Komut) -> Boolean = { false }

    /** Pencere işleyicisi (tam ekran). */
    var kok: (Komut) -> Boolean = { false }

    /** Panel yerleşimi: yan yana (true) ya da alt alta. */
    var yerlesimIslevi: ((Boolean) -> Unit)? = null

    /** Süren uzun iş (indirme, dışa aktarma) var mı; çıkışta onay için. */
    var surenIsVar: () -> Boolean = { false }

    /**
     * Çıkmadan önce bekleyen kayıtları (okuma düzeni, açık düğümler)
     * gecikmeyi beklemeden diske yazar. Açık defterler bağlar.
     */
    var kapanisKaydi: suspend () -> List<String> = { emptyList() }

    /**
     * Kapanıştaki son kayıt hataları (Python closeEvent sorusu; Madde 27).
     * Boş değilse çıkış durur, kullanıcıya "yine de çık" sorulur.
     */
    var kapanisHatalari by mutableStateOf<List<String>>(emptyList())

    /** "Yine de çık": kayıt hatasına rağmen kapanır. */
    var zorlaCik: () -> Unit = {}

    /** Kayıttan sonra uygulamayı kapatır (pencere bağlar). */
    var cikisYap: () -> Unit = {}

    /** Pencerenin üstünde kendi iletişim kutularımızdan biri açık mı. */
    val pencereAcik: Boolean get() = kisayollarAcik || hakkindaAcik || cikisOnayiAcik || kapanisHatalari.isNotEmpty()

    fun yanYana(yatay: Boolean) {
        yerlesimIslevi?.invoke(yatay)
    }

    /** Ctrl+Q ve pencere kapatma: iş sürüyorsa önce onay sorulur. */
    fun cikisIste() {
        if (surenIsVar()) cikisOnayiAcik = true else cikisYap()
    }

    fun cikisiOnayla() {
        cikisOnayiAcik = false
        cikisYap()
    }

    fun calistir(komut: Komut): Boolean {
        // İletişim kutusu açıkken Esc yalnız onu kapatır; arkadaki ekrana
        // komut gitmez (görünmeyen panel ya da sekme değişmesin)
        if (pencereAcik) {
            return when (komut) {
                Komut.GERI -> { kisayollarAcik = false; hakkindaAcik = false; cikisOnayiAcik = false; kapanisHatalari = emptyList(); true }
                Komut.CIKIS -> { cikisIste(); true }
                Komut.TAM_EKRAN -> kok(komut)
                else -> true
            }
        }
        if (komut == Komut.GERI && escIsleyicileri.asReversed().any { it() }) return true
        if (ekran?.invoke(komut) == true) return true
        if (gezinme(komut)) return true
        if (kok(komut)) return true
        return when (komut) {
            Komut.KISAYOLLAR -> { kisayollarAcik = true; true }
            Komut.CIKIS -> { cikisIste(); true }
            else -> false
        }
    }
}
