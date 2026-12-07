package com.vktx71.tefsirdefteri.ui.bilesen

import androidx.compose.runtime.mutableStateListOf
import com.vktx71.tefsirdefteri.cekirdek.BasarisizOge
import com.vktx71.tefsirdefteri.cekirdek.IndirmeOgesi
import com.vktx71.tefsirdefteri.cekirdek.IndirmeOzeti
import com.vktx71.tefsirdefteri.cekirdek.OgeSonucu

/** Kütüğün üç sekmesi; Python `DownloadLogTabs` sırasıyla. */
enum class KutukSekmesi { INDIRILENLER, BULUNAMAYANLAR, HATALAR }

/**
 * İndirme sürerken canlı dolan üç liste: hazır olanlar (indirilen ya da
 * önbellekte bulunan), kaynakta
 * bulunamayanlar ve hata alanlar. Öğe sonuçları geldikçe eklenir; ekran
 * yalnız tamamlanınca değil, indirme sürerken de bunları gösterir.
 */
class IndirmeKutugu {
    private val _indirilenler = mutableStateListOf<IndirmeOgesi>()
    private val _bulunamayanlar = mutableStateListOf<BasarisizOge>()
    private val _hatalar = mutableStateListOf<BasarisizOge>()

    val indirilenler: List<IndirmeOgesi> get() = _indirilenler
    val bulunamayanlar: List<BasarisizOge> get() = _bulunamayanlar
    val hatalar: List<BasarisizOge> get() = _hatalar

    fun ekle(oge: IndirmeOgesi, sonuc: OgeSonucu) {
        when (sonuc) {
            OgeSonucu.Indirildi, OgeSonucu.Onbellekte -> _indirilenler += oge
            is OgeSonucu.Bulunamadi -> _bulunamayanlar += BasarisizOge(oge, sonuc.sebep)
            is OgeSonucu.Hata -> _hatalar += BasarisizOge(oge, sonuc.sebep)
        }
    }

    /**
     * İndirme bitince özetteki bulunamayan ve hata alan öğelerden kütükte
     * olmayanları ekler: önbellekteki "kaynakta yok" işaretçileri öğe
     * sonucu olarak bildirilmez ama listede görünmelidir.
     */
    fun ozettenTamamla(ozet: IndirmeOzeti) {
        val bilinen = (_bulunamayanlar.map { it.oge.anahtar } + _hatalar.map { it.oge.anahtar }).toHashSet()
        for (b in ozet.bulunamayanlar) if (bilinen.add(b.oge.anahtar)) _bulunamayanlar += b
        for (b in ozet.hataAlanlar) if (bilinen.add(b.oge.anahtar)) _hatalar += b
    }

    fun sifirla() {
        _indirilenler.clear()
        _bulunamayanlar.clear()
        _hatalar.clear()
    }

    fun sayi(s: KutukSekmesi): Int = when (s) {
        KutukSekmesi.INDIRILENLER -> _indirilenler.size
        KutukSekmesi.BULUNAMAYANLAR -> _bulunamayanlar.size
        KutukSekmesi.HATALAR -> _hatalar.size
    }

    /** Üç listedeki öğelerin toplamı; ilerleme başlığındaki "biten" sayısıyla aynıdır. */
    val toplam: Int get() = _indirilenler.size + _bulunamayanlar.size + _hatalar.size

    /** Sorunlu öğe var mı (kaynakta yok ya da hata). */
    val sorunVar: Boolean get() = _bulunamayanlar.isNotEmpty() || _hatalar.isNotEmpty()

    /**
     * Ayrıntı penceresinin açılacağı sekme: hata varsa Hatalar, yoksa
     * bulunamayan varsa Kaynakta Olmayanlar, yoksa İndirilenler. Python
     * sürümü tek bir sorunlu öğede de sorunlu sekmeyi açar.
     */
    fun acilacakSekme(): KutukSekmesi = when {
        _hatalar.isNotEmpty() -> KutukSekmesi.HATALAR
        _bulunamayanlar.isNotEmpty() -> KutukSekmesi.BULUNAMAYANLAR
        else -> KutukSekmesi.INDIRILENLER
    }
}
