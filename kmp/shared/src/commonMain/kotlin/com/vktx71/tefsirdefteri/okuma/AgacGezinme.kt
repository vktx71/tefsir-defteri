package com.vktx71.tefsirdefteri.okuma

/**
 * Ağaçta klavye gezinmesi (Python QTreeWidget davranışı): Yukarı/Aşağı
 * satır, Home/End ilk/son satır, Sağ kapalı dalı açar ya da açık dalın
 * ilk çocuğuna iner, Sol açık dalı kapatır ya da üst düğüme çıkar.
 * Yalnız karar verir; durumu ekran uygular.
 */
object AgacGezinme {
    enum class Tus { YUKARI, ASAGI, SAG, SOL, BAS, SON, ETKINLESTIR, MENU }

    /**
     * Fiziksel Sağ/Sol okunun ağaç tuşu: soldan sağa düzende Sağ açar (SAG),
     * sağdan sola (Arapça arayüz) düzende Sol açar; dal okunun yönüyle uyumlu.
     */
    fun yatayTus(ileri: Boolean, sagdanSola: Boolean): Tus = if (ileri != sagdanSola) Tus.SAG else Tus.SOL

    sealed interface Sonuc {
        /** Odak [indeks] satırına geçer. */
        data class Git(val indeks: Int) : Sonuc
        /** [kimlik] düğümü açılır (true) ya da kapanır (false); odak yerinde kalır. */
        data class DalDegistir(val kimlik: String, val ac: Boolean) : Sonuc
        /** Yaprak okunur ya da düğüm açılıp kapanır. */
        data class Etkinlestir(val satir: AgacSatiri) : Sonuc
        /** Satırın bağlam menüsü açılır. */
        data class Menu(val satir: AgacSatiri) : Sonuc
        data object Yok : Sonuc
    }

    fun tus(satirlar: List<AgacSatiri>, odak: Int, t: Tus): Sonuc {
        if (satirlar.isEmpty()) return Sonuc.Yok
        val i = odak.coerceIn(0, satirlar.lastIndex)
        val s = satirlar[i]
        // Odak listede değilse ilk tuş onu görünür bir satıra yerleştirir
        if (odak !in satirlar.indices && t != Tus.BAS && t != Tus.SON) return Sonuc.Git(i)
        return when (t) {
            Tus.YUKARI -> if (i > 0) Sonuc.Git(i - 1) else Sonuc.Yok
            Tus.ASAGI -> if (i < satirlar.lastIndex) Sonuc.Git(i + 1) else Sonuc.Yok
            Tus.BAS -> Sonuc.Git(0)
            Tus.SON -> Sonuc.Git(satirlar.lastIndex)
            Tus.SAG -> when {
                s.acilabilir && !s.acik -> Sonuc.DalDegistir(s.kimlik, true)
                s.acilabilir && i < satirlar.lastIndex && satirlar[i + 1].derinlik > s.derinlik -> Sonuc.Git(i + 1)
                else -> Sonuc.Yok
            }
            Tus.SOL -> when {
                s.acilabilir && s.acik -> Sonuc.DalDegistir(s.kimlik, false)
                else -> ustIndeksi(satirlar, i)?.let { Sonuc.Git(it) } ?: Sonuc.Yok
            }
            Tus.ETKINLESTIR -> Sonuc.Etkinlestir(s)
            Tus.MENU -> Sonuc.Menu(s)
        }
    }

    /** [i] satırının üst düğümü: geriye doğru ilk daha sığ satır. */
    fun ustIndeksi(satirlar: List<AgacSatiri>, i: Int): Int? {
        val d = satirlar.getOrNull(i)?.derinlik ?: return null
        for (j in i - 1 downTo 0) if (satirlar[j].derinlik < d) return j
        return null
    }

    /** Liste yenilenince odak aynı kimlikli satırda kalır; yoksa yakın konumda. */
    fun odagiKoru(satirlar: List<AgacSatiri>, kimlik: String?, eskiIndeks: Int): Int {
        if (satirlar.isEmpty()) return -1
        if (kimlik != null) satirlar.indexOfFirst { it.kimlik == kimlik }.takeIf { it >= 0 }?.let { return it }
        return eskiIndeks.coerceIn(0, satirlar.lastIndex)
    }
}
