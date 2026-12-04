package com.vktx71.tefsirdefteri.okuma

import com.vktx71.tefsirdefteri.cekirdek.OkumaSekmesi

/**
 * Okuma sekmelerinin kaydırma konumu (ilk görünen öğe ve piksel kayması).
 * Python her sekmeye ayrı görünüm ayırdığından sekme değişince konum
 * korunur; burada aynı davranış için konum sekme anahtarıyla saklanır.
 * En çok [sinir] anahtar tutulur, en eski kullanılan düşer.
 */
class KaydirmaHafizasi(private val sinir: Int = 256) {
    data class Konum(val oge: Int, val kayma: Int)

    private val konumlar = LinkedHashMap<String, Konum>()

    fun oku(anahtar: String): Konum = konumlar[anahtar]?.also {
        // Okunan anahtar en yeni sayılır
        konumlar.remove(anahtar)
        konumlar[anahtar] = it
    } ?: Konum(0, 0)

    fun yaz(anahtar: String, konum: Konum) {
        konumlar.remove(anahtar)
        if (konum.oge <= 0 && konum.kayma <= 0) return
        konumlar[anahtar] = konum
        while (konumlar.size > sinir) konumlar.remove(konumlar.keys.first())
    }

    val boyut: Int get() = konumlar.size

    companion object {
        /** Panel ([panel]: masaüstü panel kimliği ya da mobilde sol/sağ) ve sekme başına anahtar. */
        fun anahtar(panel: String, s: OkumaSekmesi): String = "$panel|${s.tefsir}|${s.ayet.sure}:${s.ayet.ayet}"
    }
}
