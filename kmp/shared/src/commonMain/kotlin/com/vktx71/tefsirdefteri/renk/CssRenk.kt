package com.vktx71.tefsirdefteri.renk

import kotlin.math.PI
import kotlin.math.round

/** Ayrıştırılmış CSS rengi: [rgb] 0xRRGGBB, [alfa] 0..1. */
data class CssRengi(val rgb: Int, val alfa: Double = 1.0) {
    val kirmizi: Int get() = (rgb shr 16) and 0xFF
    val yesil: Int get() = (rgb shr 8) and 0xFF
    val mavi: Int get() = rgb and 0xFF
    val alfaVar: Boolean get() = alfa < 1.0
}

/**
 * CSS değerindeki renk belirteci.
 * - [Renk]: çözülen renk; [metin] kaynaktaki yazımıdır.
 * - [Desteklenmeyen]: renk olduğu belli ama çözülemeyen yazım (lab(),
 *   oklch(), color-mix(), bozuk rgb()/hsl(), 5 ya da 7 haneli hex gibi).
 *   Koyu temada bu renk okunabilir tema rengine döndürülmelidir.
 * - [Degisken]: var(...); değeri bilinmez.
 */
sealed interface RenkBelirteci {
    val metin: String

    data class Renk(override val metin: String, val renk: CssRengi, val alfaMetni: String? = null) : RenkBelirteci
    data class Desteklenmeyen(override val metin: String) : RenkBelirteci
    data class Degisken(override val metin: String) : RenkBelirteci
}

/**
 * Sınırlı ve hata döndüren CSS renk ayrıştırıcısı. Hiçbir girdide
 * istisna atmaz: sayı taşması, çok uzun bileşen ya da bozuk sözdizimi
 * renk yerine null (ya da [RenkBelirteci.Desteklenmeyen]) verir.
 *
 * Desteklenen yazımlar: #rgb, #rgba, #rrggbb, #rrggbbaa; rgb()/rgba()
 * ve hsl()/hsla() hem virgüllü eski hem boşluklu yeni sözdizimiyle
 * (`rgb(10 20 30 / 50%)`, yüzdeli bileşen, ondalık, `none`, açı birimi);
 * 148 isimli renk.
 */
object CssRenk {
    /** Tek bileşen metninin üst sınırı; daha uzunu geçersizdir. */
    private const val EN_UZUN_BILESEN = 32

    /** Fonksiyon içi parantez derinliği sınırı. */
    private const val EN_DERIN_PARANTEZ = 32

    /** Rengi bilinen ama çözülmeyen renk fonksiyonları. */
    private val DESTEKLENMEYEN_FONKSIYONLAR = setOf(
        "lab", "lch", "oklab", "oklch", "color", "color-mix", "hwb", "light-dark", "device-cmyk", "contrast-color",
    )
    private val ANAHTAR_KELIMELER = setOf("transparent", "currentcolor", "inherit", "initial", "unset", "revert", "none")
    private val SAYI = Regex("^[+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)(?:[eE][+-]?\\d+)?$")

    /** Tek bir renk yazımını çözer (#hex, rgb(), hsl(), isimli); değilse ya da desteklenmiyorsa null. */
    fun ayristir(deger: String): CssRengi? {
        val d = deger.trim()
        if (d.isEmpty() || d.length > 256) return null
        val b = belirtecler(d)
        val tek = b.singleOrNull() ?: return null
        if (tek.second.metin.length != d.length) return null
        return (tek.second as? RenkBelirteci.Renk)?.renk
    }

    /**
     * [deger] içindeki renk belirteçlerini [donustur] ile değiştirir;
     * donustur null dönerse belirteç olduğu gibi kalır. url(...) içine
     * girilmez; gradyan gibi öteki fonksiyonların içindeki renkler de
     * bulunur.
     */
    fun degistir(deger: String, donustur: (RenkBelirteci) -> String?): String {
        val liste = belirtecler(deger)
        if (liste.isEmpty()) return deger
        val sb = StringBuilder(deger.length)
        var son = 0
        for ((konum, b) in liste) {
            sb.append(deger, son, konum)
            sb.append(donustur(b) ?: b.metin)
            son = konum + b.metin.length
        }
        sb.append(deger, son, deger.length)
        return sb.toString()
    }

    /** Değerdeki renk belirteçleri ve başlangıç konumları; tek geçiş, özyinelemesiz. */
    fun belirtecler(deger: String): List<Pair<Int, RenkBelirteci>> {
        val sonuc = mutableListOf<Pair<Int, RenkBelirteci>>()
        val n = deger.length
        var i = 0
        while (i < n) {
            val c = deger[i]
            when {
                c == '#' -> {
                    var j = i + 1
                    while (j < n && (deger[j].isLetterOrDigit() || deger[j] == '-' || deger[j] == '_')) j++
                    val metin = deger.substring(i, j)
                    val hex = metin.substring(1)
                    val renk = hexCoz(hex)
                    sonuc += i to when {
                        renk != null -> RenkBelirteci.Renk(metin, renk)
                        else -> RenkBelirteci.Desteklenmeyen(metin)
                    }
                    i = maxOf(j, i + 1)
                }
                c.isLetter() || (c == '-' && i + 1 < n && (deger[i + 1].isLetter() || deger[i + 1] == '-')) -> {
                    // Tanımlayıcı başında harf ya da rakam ile bitişik bir önceki karakter olmamalı
                    val oncekiBitisik = i > 0 && (deger[i - 1].isLetterOrDigit() || deger[i - 1] == '-' || deger[i - 1] == '_' || deger[i - 1] == '.')
                    var j = i
                    while (j < n && (deger[j].isLetterOrDigit() || deger[j] == '-' || deger[j] == '_')) j++
                    val ad = deger.substring(i, j)
                    val kucuk = ad.lowercase()
                    if (j < n && deger[j] == '(') {
                        val kapanis = kapanisBul(deger, j)
                        when {
                            kucuk == "url" -> i = kapanis
                            kucuk == "var" || kucuk == "env" -> {
                                sonuc += i to RenkBelirteci.Degisken(deger.substring(i, kapanis))
                                i = kapanis
                            }
                            kucuk in setOf("rgb", "rgba", "hsl", "hsla") -> {
                                val metin = deger.substring(i, kapanis)
                                val ic = if (kapanis <= n && metin.endsWith(")")) metin.substring(ad.length + 1, metin.length - 1) else null
                                val b = ic?.let { fonksiyonCoz(kucuk, it, metin) }
                                sonuc += i to (b ?: RenkBelirteci.Desteklenmeyen(metin))
                                i = kapanis
                            }
                            kucuk in DESTEKLENMEYEN_FONKSIYONLAR -> {
                                sonuc += i to RenkBelirteci.Desteklenmeyen(deger.substring(i, kapanis))
                                i = kapanis
                            }
                            // Gradyan, calc gibi fonksiyonların içi taranmaya devam eder
                            else -> i = j + 1
                        }
                    } else {
                        if (!oncekiBitisik && kucuk !in ANAHTAR_KELIMELER) {
                            KontrastKoruma.ISIMLI_RENKLER[kucuk]?.let { sonuc += i to RenkBelirteci.Renk(ad, CssRengi(it)) }
                        }
                        i = j
                    }
                }
                c.isDigit() || c == '.' -> {
                    // Sayı ve birimi ("12px", "1e3") tanımlayıcı sayılmaz
                    var j = i
                    while (j < n && (deger[j].isLetterOrDigit() || deger[j] == '.' || deger[j] == '%' || deger[j] == '-')) j++
                    i = maxOf(j, i + 1)
                }
                else -> i++
            }
        }
        return sonuc
    }

    /** [ac] konumundaki '(' için eşleşen ')' sonrasının konumu; kapanmıyorsa metnin sonu. */
    private fun kapanisBul(s: String, ac: Int): Int {
        var derinlik = 0
        var i = ac
        while (i < s.length) {
            when (s[i]) {
                '(' -> {
                    derinlik++
                    if (derinlik > EN_DERIN_PARANTEZ) return s.length
                }
                ')' -> {
                    derinlik--
                    if (derinlik == 0) return i + 1
                }
            }
            i++
        }
        return s.length
    }

    private fun hexCoz(hex: String): CssRengi? {
        if (hex.isEmpty() || !hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        fun cift(s: String) = s.map { "$it$it" }.joinToString("")
        val tam = when (hex.length) {
            3, 4 -> cift(hex)
            6, 8 -> hex
            else -> return null
        }
        val rgb = tam.substring(0, 6).toInt(16)
        val alfa = if (tam.length == 8) tam.substring(6, 8).toInt(16) / 255.0 else 1.0
        return CssRengi(rgb, alfa)
    }

    private sealed interface Bilesen {
        data class Sayi(val deger: Double) : Bilesen
        data class Yuzde(val deger: Double) : Bilesen
        data class Aci(val derece: Double) : Bilesen
        data object Yok : Bilesen
    }

    private fun bilesenCoz(m: String): Bilesen? {
        val t = m.trim().lowercase()
        if (t.isEmpty() || t.length > EN_UZUN_BILESEN) return null
        if (t == "none") return Bilesen.Yok
        fun sayi(s: String): Double? = s.takeIf { SAYI.matches(it) }?.toDoubleOrNull()?.takeIf { it.isFinite() }
        if (t.endsWith("%")) return sayi(t.dropLast(1))?.let { Bilesen.Yuzde(it) }
        for ((birim, carpan) in listOf("deg" to 1.0, "grad" to 0.9, "rad" to 180.0 / PI, "turn" to 360.0)) {
            if (t.endsWith(birim)) return sayi(t.dropLast(birim.length))?.let { Bilesen.Aci(it * carpan) }
        }
        return sayi(t)?.let { Bilesen.Sayi(it) }
    }

    /** rgb()/hsl() içi; eski (virgüllü) ve yeni (boşluklu, "/ alfa") sözdizimi. */
    private fun fonksiyonCoz(ad: String, ic: String, metin: String): RenkBelirteci.Renk? {
        if (ic.length > 4 * EN_UZUN_BILESEN + 8) return null
        val virgullu = ',' in ic
        val parcalar: List<String>
        var alfaParca: String? = null
        if (virgullu) {
            if ('/' in ic) return null
            parcalar = ic.split(',').map { it.trim() }
            if (parcalar.size != 3 && parcalar.size != 4) return null
            if (parcalar.size == 4) alfaParca = parcalar[3]
        } else {
            val bolu = ic.split('/')
            if (bolu.size > 2) return null
            parcalar = bolu[0].trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (parcalar.size != 3) return null
            if (bolu.size == 2) alfaParca = bolu[1].trim().ifEmpty { return null }
        }
        val b = parcalar.take(3).map { bilesenCoz(it) ?: return null }
        val alfa = when (val a = alfaParca?.let { bilesenCoz(it) ?: return null }) {
            null -> 1.0
            is Bilesen.Sayi -> a.deger
            is Bilesen.Yuzde -> a.deger / 100.0
            Bilesen.Yok -> 0.0
            is Bilesen.Aci -> return null
        }.coerceIn(0.0, 1.0)
        val rgb = if (ad.startsWith("rgb")) {
            val k = b.map { x ->
                when (x) {
                    is Bilesen.Sayi -> x.deger
                    is Bilesen.Yuzde -> x.deger * 255.0 / 100.0
                    Bilesen.Yok -> 0.0
                    is Bilesen.Aci -> return null
                }.coerceIn(0.0, 255.0)
            }
            (kanal(k[0]) shl 16) or (kanal(k[1]) shl 8) or kanal(k[2])
        } else {
            val ton = when (val h = b[0]) {
                is Bilesen.Sayi -> h.deger
                is Bilesen.Aci -> h.derece
                Bilesen.Yok -> 0.0
                is Bilesen.Yuzde -> return null
            }
            fun oran(x: Bilesen): Double? = when (x) {
                is Bilesen.Yuzde -> x.deger / 100.0
                is Bilesen.Sayi -> x.deger / 100.0
                Bilesen.Yok -> 0.0
                is Bilesen.Aci -> null
            }?.coerceIn(0.0, 1.0)
            val s = oran(b[1]) ?: return null
            val l = oran(b[2]) ?: return null
            val (r, g, bb) = Hls.hlsdenRgb((ton / 360.0).mod(1.0), l, s)
            (kanal(r * 255) shl 16) or (kanal(g * 255) shl 8) or kanal(bb * 255)
        }
        // Eski "rgba(r, g, b, 0.5)" yazımının alfa metni çıktıda aynen korunur (masaüstü uyumu)
        val eski = virgullu && ad.startsWith("rgb") && b.all { it is Bilesen.Sayi } &&
            parcalar.take(3).all { p -> p.all { it.isDigit() } }
        val alfaMetni = if (eski && alfaParca != null && alfaParca.all { it.isDigit() || it == '.' }) alfaParca else null
        return RenkBelirteci.Renk(metin, CssRengi(rgb, alfa), alfaMetni)
    }

    private fun kanal(v: Double): Int = round(v).toInt().coerceIn(0, 255)
}
