package com.vktx71.tefsirdefteri.masaustu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Menü ve klavye komutlarını o an ekrandaki işleyiciye iletir. Önce
 * açık ekran (defter), sonra gezinme, en son pencere komutları denenir;
 * işleyen ilk katman komutu tüketir.
 */
class KomutYonlendirici {
    var baslik by mutableStateOf("Tefsir Defteri")
    var defterAcik by mutableStateOf(false)
    var hakkindaAcik by mutableStateOf(false)
    var kisayollarAcik by mutableStateOf(false)

    /** Açık ekranın işleyicisi (defter çalışma ekranı). */
    var ekran: ((Komut) -> Boolean)? = null

    /** Gezinme kökünün işleyicisi (yeni defter, ayarlar, geri). */
    var gezinme: (Komut) -> Boolean = { false }

    /** Pencere işleyicisi (tam ekran, çıkış). */
    var kok: (Komut) -> Boolean = { false }

    /** Panel yerleşimi: yan yana (true) ya da alt alta. */
    var yerlesimIslevi: ((Boolean) -> Unit)? = null

    fun yanYana(yatay: Boolean) {
        yerlesimIslevi?.invoke(yatay)
    }

    fun calistir(komut: Komut): Boolean {
        if (ekran?.invoke(komut) == true) return true
        if (gezinme(komut)) return true
        if (kok(komut)) return true
        return when (komut) {
            Komut.KISAYOLLAR -> { kisayollarAcik = true; true }
            Komut.GERI -> if (kisayollarAcik || hakkindaAcik) { kisayollarAcik = false; hakkindaAcik = false; true } else false
            else -> false
        }
    }
}
