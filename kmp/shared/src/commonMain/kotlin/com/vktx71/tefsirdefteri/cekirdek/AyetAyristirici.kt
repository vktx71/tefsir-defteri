package com.vktx71.tefsirdefteri.cekirdek

/**
 * Ayrıştırma hatası. Metin içermez; arayüz kendi diliyle iletiye çevirir.
 */
sealed interface AyristirmaHatasi {
    /** Girdi boş ya da yalnız ayırıcılardan oluşuyor. */
    data object Bos : AyristirmaHatasi

    /** Sure numarası 1-114 dışında ya da bu adla sure yok. */
    data class SureBulunamadi(val girdi: String) : AyristirmaHatasi

    /** Ad birden fazla sureye uyuyor ("fat" gibi). */
    data class BelirsizSure(val girdi: String, val adaylar: List<Sure>) : AyristirmaHatasi

    /** Ayet bölümü okunamadı ("2:abc" gibi). */
    data class GecersizBicim(val parca: String) : AyristirmaHatasi

    /** Aralık surenin dışında ya da ters ("2:300", "2:5-1"). */
    data class GecersizAyet(val sure: Sure, val bas: Int, val son: Int) : AyristirmaHatasi
}

sealed interface AyristirmaSonucu {
    /** Ayetler girdideki sırayla, tekrarsız. */
    data class Basarili(val ayetler: List<AyetRef>) : AyristirmaSonucu
    data class Hatali(val hata: AyristirmaHatasi) : AyristirmaSonucu
}

/**
 * Hızlı ayet girişi.
 *
 * Desteklenen biçimler (büyük küçük harf ve Türkçe harf önemsiz):
 * - "2:255", "2/255", "2 255", "Bakara 255", "Bakara:255"
 * - "2:1-5", "Bakara 1-5", "2:1-5,255" (aralık ve liste)
 * - "2", "2:*", "Bakara" (surenin tamamı)
 * - "*", "tümü", "hepsi": 114 surenin tamamı
 * - Birden fazla bölüm noktalı virgül ya da satır sonuyla:
 *   "1; 2:255; 112". Virgülden sonra yeni bir sure adı ya da "s:a"
 *   gelirse o da yeni bölüm sayılır: "Bakara 255, Âl-i İmrân 5".
 *
 * Masaüstü komut satırındaki `--ayahs` belirtimi (src/cli.py
 * parse_ayah_spec) bu biçimin alt kümesidir.
 */
object AyetAyristirici {

    private val AYET_KISMI = Regex("""^(.+?)[\s:/]+(\*|\d+(?:\s*[-–—]\s*\d+)?(?:\s*,\s*\d+(?:\s*[-–—]\s*\d+)?)*)$""")
    private val SAYI_PARCASI = Regex("""^\d+(?:\s*[-–—]\s*\d+)?$""")
    private val ARALIK = Regex("""^(\d+)(?:\s*[-–—]\s*(\d+))?$""")

    /** Bütün Kur'an'ı seçen kelimeler (Python "Tümü -> Tümünü Seç"; Madde 23). */
    private val TUMU = setOf("*", "tümü", "tumu", "hepsi", "all", "الكل")

    /** Hızlı girişin anlamı: ekleme ya da baştaki "--" ile çıkarma (Python "--4-8"). */
    data class HizliGiris(val cikar: Boolean, val sonuc: AyristirmaSonucu)

    /**
     * Hızlı giriş kutusu: "--2:4-8" ya da "--Bakara 4-8" seçimden çıkarır;
     * öteki girişler [ayristir] ile eklenir.
     */
    fun hizliGiris(metin: String): HizliGiris {
        val t = metin.trim()
        if (t.startsWith("--")) return HizliGiris(true, ayristir(t.removePrefix("--")))
        return HizliGiris(false, ayristir(t))
    }

    /** 114 surenin bütün ayetleri. */
    fun tumKuran(): List<AyetRef> = Sureler.hepsi.flatMap { it.ayetler() }

    fun ayristir(metin: String): AyristirmaSonucu {
        if (metin.trim().lowercase() in TUMU) return AyristirmaSonucu.Basarili(tumKuran())
        val bolumler = bolumlereAyir(metin)
        if (bolumler.isEmpty()) return AyristirmaSonucu.Hatali(AyristirmaHatasi.Bos)

        val sonuc = LinkedHashSet<AyetRef>()
        for (bolum in bolumler) {
            when (val r = bolumuAyristir(bolum)) {
                is AyristirmaSonucu.Hatali -> return r
                is AyristirmaSonucu.Basarili -> sonuc.addAll(r.ayetler)
            }
        }
        if (sonuc.isEmpty()) return AyristirmaSonucu.Hatali(AyristirmaHatasi.Bos)
        return AyristirmaSonucu.Basarili(sonuc.toList())
    }

    /** Hata ayrıntısı gerekmiyorsa kısa yol. */
    fun ayristirVeyaNull(metin: String): List<AyetRef>? =
        (ayristir(metin) as? AyristirmaSonucu.Basarili)?.ayetler

    private fun bolumlereAyir(metin: String): List<String> {
        val bolumler = mutableListOf<String>()
        for (ana in metin.split(';', '\n', '\r')) {
            var gecerli: String? = null
            for (ham in ana.split(',')) {
                val parca = ham.trim()
                if (parca.isEmpty()) continue
                val onceki = gecerli
                // Yalnız sayı ya da aralık olan parça önceki bölümün ayet
                // listesine eklenir; önceki bölümde ayet kısmı yoksa
                // ("1, 2" gibi) yeni bir sure sayılır.
                gecerli = if (onceki != null && SAYI_PARCASI.matches(parca) && ayetKismiVar(onceki)) {
                    "$onceki,$parca"
                } else {
                    if (onceki != null) bolumler += onceki
                    parca
                }
            }
            gecerli?.let { bolumler += it }
        }
        return bolumler
    }

    private fun ayetKismiVar(bolum: String): Boolean = AYET_KISMI.matches(bolum)

    private fun bolumuAyristir(bolum: String): AyristirmaSonucu {
        val eslesme = AYET_KISMI.matchEntire(bolum)
        val surePart: String
        val ayetPart: String
        if (eslesme != null) {
            surePart = eslesme.groupValues[1].trim()
            ayetPart = eslesme.groupValues[2].trim()
        } else {
            // "Bakara" ya da "2:" gibi; sondaki ayırıcılar atılır
            surePart = bolum.trimEnd(':', '/', ' ').trim()
            ayetPart = "*"
            if (surePart.contains(':') || surePart.contains('/')) {
                return AyristirmaSonucu.Hatali(AyristirmaHatasi.GecersizBicim(bolum))
            }
        }

        val sure = when (val s = sureCoz(surePart)) {
            is SureCozumu.Bulundu -> s.sure
            is SureCozumu.Hata -> return AyristirmaSonucu.Hatali(s.hata)
        }

        if (ayetPart == "*") return AyristirmaSonucu.Basarili(sure.ayetler())

        val ayetler = mutableListOf<AyetRef>()
        for (ham in ayetPart.split(',')) {
            val parca = ham.trim()
            if (parca.isEmpty()) continue
            val m = ARALIK.matchEntire(parca)
                ?: return AyristirmaSonucu.Hatali(AyristirmaHatasi.GecersizBicim(parca))
            val bas = m.groupValues[1].toIntOrNull()
            val son = m.groupValues[2].ifEmpty { m.groupValues[1] }.toIntOrNull()
            if (bas == null || son == null || bas < 1 || son > sure.ayetSayisi || bas > son) {
                return AyristirmaSonucu.Hatali(
                    AyristirmaHatasi.GecersizAyet(sure, bas ?: -1, son ?: -1)
                )
            }
            for (a in bas..son) ayetler += AyetRef(sure.no, a)
        }
        return AyristirmaSonucu.Basarili(ayetler)
    }

    private sealed interface SureCozumu {
        data class Bulundu(val sure: Sure) : SureCozumu
        data class Hata(val hata: AyristirmaHatasi) : SureCozumu
    }

    private fun sureCoz(girdi: String): SureCozumu {
        if (girdi.isEmpty()) return SureCozumu.Hata(AyristirmaHatasi.SureBulunamadi(girdi))
        if (girdi.all { it.isDigit() }) {
            val sure = girdi.toIntOrNull()?.let { Sureler.bul(it) }
                ?: return SureCozumu.Hata(AyristirmaHatasi.SureBulunamadi(girdi))
            return SureCozumu.Bulundu(sure)
        }
        val adaylar = Sureler.adlaAra(girdi)
        return when (adaylar.size) {
            0 -> SureCozumu.Hata(AyristirmaHatasi.SureBulunamadi(girdi))
            1 -> SureCozumu.Bulundu(adaylar.single())
            else -> SureCozumu.Hata(AyristirmaHatasi.BelirsizSure(girdi, adaylar))
        }
    }
}
