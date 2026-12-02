package com.vktx71.tefsirdefteri.kaynak

/**
 * Python str.format alt kümesi: "{ad}" ve "{ad:03d}" yer tutucuları.
 * Biçimsiz alan değeri olduğu gibi yazar (Int verilirse sayı, metin
 * verilirse metin); biçimli alan sayıya çevrilemeyen metni olduğu gibi
 * bırakır.
 */
object Sablon {
    private val YER_TUTUCU = Regex("""\{([a-zA-Z_][a-zA-Z0-9_]*)(?::(0?)(\d*)d)?\}""")

    class SablonHatasi(mesaj: String) : IllegalArgumentException(mesaj)

    fun doldur(kalip: String, degerler: Map<String, Any>): String =
        YER_TUTUCU.replace(kalip) { m ->
            val ad = m.groupValues[1]
            val deger = degerler[ad] ?: throw SablonHatasi("Bilinmeyen yer tutucu: $ad")
            val genislikMetni = m.groupValues[3]
            val sayi = when (deger) {
                is Int -> deger
                else -> deger.toString().trim().toIntOrNull()
            }
            if (m.groupValues[0].contains(':')) {
                // Biçimli alan sayı ister; Python metin için ValueError verir, burada metin olduğu gibi kalır
                if (sayi == null) return@replace deger.toString()
                val genislik = genislikMetni.toIntOrNull() ?: 0
                val dolgu = if (m.groupValues[2] == "0") '0' else ' '
                val mutlak = kotlin.math.abs(sayi.toLong()).toString()
                val isaret = if (sayi < 0) "-" else ""
                if (dolgu == '0') isaret + mutlak.padStart(genislik - isaret.length, '0')
                else (isaret + mutlak).padStart(genislik, ' ')
            } else {
                deger.toString()
            }
        }
}
