package com.vktx71.tefsirdefteri.cekirdek

/**
 * Defter: masaüstü uygulamasındaki ".tdp" proje dosyasının karşılığı.
 *
 * Alan adları Türkçedir; JSON'daki İngilizce anahtarlar (masaüstüyle
 * uyum için) [DefterJson] içinde eşlenir. Nesne değişmezdir; her işlem
 * yeni bir Defter döndürür.
 */
data class Defter(
    val surum: String = DefterJson.SEMA_SURUMU,
    val ad: String = "",
    val aciklama: String = "",
    val olusturulma: String = "",
    val guncellenme: String = "",
    val gruplama: Gruplama = Gruplama.TEFSIRE_GORE,
    val kapak: KapakAyari = KapakAyari(),
    val ayetler: List<AyetRef> = emptyList(),
    val tefsirler: List<String> = emptyList(),
    val tefsirSirasi: List<String> = emptyList(),
    /** tefsir kimliği -> sure no -> yok sayma. JSON "ignores". */
    val yokSayilanlar: Map<String, Map<Int, SureYokSayma>> = emptyMap(),
    /** Elle yok sayılan yönlendirme kimlikleri. JSON "crossref_ignored". */
    val yokSayilanYonlendirmeler: List<String> = emptyList(),
    /** Kaynak başına yönlendirme arama kelimesi; boş metin taranmaz demek. JSON "crossref_keywords". */
    val yonlendirmeKelimeleri: Map<String, String> = emptyMap(),
    val arayuzDurumu: ArayuzDurumu = ArayuzDurumu(),
    val disaAktarma: DisaAktarmaAyarlari = DisaAktarmaAyarlari(),
) {
    // --- Ayetler ---

    /** Var olmayan ayetler eklenmez; sonuç sure ve ayete göre sıralıdır. */
    fun ayetEkle(yeni: Collection<AyetRef>): Defter {
        val kume = ayetler.toMutableSet()
        yeni.filter { it.gecerli }.forEach { kume += it }
        return copy(ayetler = kume.sorted())
    }

    fun ayetCikar(silinecek: Collection<AyetRef>): Defter {
        val s = silinecek.toSet()
        return copy(ayetler = ayetler.filterNot { it in s })
    }

    // --- Tefsirler ---

    fun tefsirEkle(kimlikler: Collection<String>): Defter {
        val liste = tefsirler.toMutableList()
        val sira = tefsirSirasi.toMutableList()
        for (k in kimlikler) {
            if (k.isNotBlank() && k !in liste) {
                liste += k
                sira += k
            }
        }
        return copy(tefsirler = liste, tefsirSirasi = sira)
    }

    /** Tefsir çıkarılınca sırası ve yok sayma kayıtları da silinir. */
    fun tefsirCikar(kimlikler: Collection<String>): Defter {
        val s = kimlikler.toSet()
        return copy(
            tefsirler = tefsirler.filterNot { it in s },
            tefsirSirasi = tefsirSirasi.filterNot { it in s },
            yokSayilanlar = yokSayilanlar - s,
        )
    }

    /** Defterde olmayan kimlikler atılır, sırada unutulanlar sona eklenir. */
    fun tefsirSirasiniAyarla(sira: List<String>): Defter {
        val yeni = sira.filter { it in tefsirler }.distinct().toMutableList()
        tefsirler.filterNot { it in yeni }.forEach { yeni += it }
        return copy(tefsirSirasi = yeni)
    }

    // --- Yok sayma ---

    fun yokSayildiMi(tefsir: String, sure: Int, ayet: Int): Boolean =
        when (val k = yokSayilanlar[tefsir]?.get(sure)) {
            null -> false
            SureYokSayma.TumSure -> true
            is SureYokSayma.Ayetler -> ayet in k.ayetler
        }

    fun yokSay(tefsir: String, sure: Int, ayetler: Collection<Int>): Defter {
        if (tefsir.isBlank() || Sureler.bul(sure) == null) return this
        val gecerli = ayetler.filter { Sureler.gecerliMi(sure, it) }
        if (gecerli.isEmpty()) return this
        val tefsirKaydi = yokSayilanlar[tefsir].orEmpty()
        val yeni = when (val eski = tefsirKaydi[sure]) {
            SureYokSayma.TumSure -> return this
            is SureYokSayma.Ayetler -> SureYokSayma.Ayetler((eski.ayetler + gecerli).toSortedSet())
            null -> SureYokSayma.Ayetler(gecerli.toSortedSet())
        }
        return copy(yokSayilanlar = yokSayilanlar + (tefsir to (tefsirKaydi + (sure to yeni))))
    }

    fun sureyiYokSay(tefsir: String, sure: Int): Defter {
        if (tefsir.isBlank() || Sureler.bul(sure) == null) return this
        val tefsirKaydi = yokSayilanlar[tefsir].orEmpty()
        return copy(yokSayilanlar = yokSayilanlar + (tefsir to (tefsirKaydi + (sure to SureYokSayma.TumSure))))
    }

    /**
     * Yok saymayı geri al. [ayetler] null ise surenin bütün kaydı silinir.
     * Tüm sure yok sayılmışken tek ayet geri alınırsa kalanlar açık
     * liste olarak tutulur (masaüstüyle aynı davranış).
     */
    fun yokSaymayiKaldir(tefsir: String, sure: Int, ayetler: Collection<Int>? = null): Defter {
        val tefsirKaydi = yokSayilanlar[tefsir] ?: return this
        val eski = tefsirKaydi[sure] ?: return this
        val yeniKayit: SureYokSayma? = if (ayetler == null) null else {
            val mevcut = when (eski) {
                SureYokSayma.TumSure -> Sureler.bul(sure)?.ayetAraligi?.toSet().orEmpty()
                is SureYokSayma.Ayetler -> eski.ayetler
            }
            val kalan = (mevcut - ayetler.toSet()).toSortedSet()
            if (kalan.isEmpty()) null else SureYokSayma.Ayetler(kalan)
        }
        val yeniTefsirKaydi = if (yeniKayit == null) tefsirKaydi - sure else tefsirKaydi + (sure to yeniKayit)
        val yeniHarita = if (yeniTefsirKaydi.isEmpty()) yokSayilanlar - tefsir
        else yokSayilanlar + (tefsir to yeniTefsirKaydi)
        return copy(yokSayilanlar = yeniHarita)
    }

    // --- Yönlendirmeler ---

    fun yonlendirmeYokSayildiMi(kimlik: String): Boolean = kimlik in yokSayilanYonlendirmeler

    fun yonlendirmeyiYokSay(kimlik: String, yokSay: Boolean = true): Defter {
        if (kimlik.isBlank()) return this
        val mevcut = kimlik in yokSayilanYonlendirmeler
        return when {
            yokSay && !mevcut -> copy(yokSayilanYonlendirmeler = yokSayilanYonlendirmeler + kimlik)
            !yokSay && mevcut -> copy(yokSayilanYonlendirmeler = yokSayilanYonlendirmeler - kimlik)
            else -> this
        }
    }

    /** null kelime kaydı siler; boş metin "bu kaynak taranmaz" demektir. */
    fun yonlendirmeKelimesiAyarla(kaynak: String, kelime: String?): Defter {
        if (kaynak.isBlank()) return this
        return if (kelime == null) copy(yonlendirmeKelimeleri = yonlendirmeKelimeleri - kaynak)
        else copy(yonlendirmeKelimeleri = yonlendirmeKelimeleri + (kaynak to kelime.trim()))
    }

    /** Defterde ayet olarak bulunmayan ve yok sayılmamış yönlendirme sayısı. */
    fun cozulmemisYonlendirmeSayisi(yonlendirmeler: Collection<Yonlendirme>): Int {
        val ayetKumesi = ayetler.toSet()
        return yonlendirmeler.count { it.hedef !in ayetKumesi && it.kimlik !in yokSayilanYonlendirmeler }
    }
}

/** Yönlendirme taramasının bulduğu tek atıf (ayrıntılı tarama Aşama 2'de). */
data class Yonlendirme(val kimlik: String, val hedef: AyetRef)

enum class Gruplama(val jsonDegeri: String) {
    TEFSIRE_GORE("tafsir_based"),
    AYETE_GORE("ayah_based");

    companion object {
        fun jsondan(deger: String?): Gruplama? = entries.firstOrNull { it.jsonDegeri == deger }
    }
}

enum class KapakTuru(val jsonDegeri: String) {
    OTOMATIK("auto"), OZEL("custom"), YOK("none");

    companion object {
        fun jsondan(deger: String?): KapakTuru? = entries.firstOrNull { it.jsonDegeri == deger }
    }
}

/** [ozelDosya] yol değil, defter klasöründeki dosya adıdır. */
data class KapakAyari(val tur: KapakTuru = KapakTuru.OTOMATIK, val ozelDosya: String? = null)

sealed interface SureYokSayma {
    /** JSON'da "*". */
    data object TumSure : SureYokSayma
    data class Ayetler(val ayetler: Set<Int>) : SureYokSayma
}

enum class PanelYonu(val jsonDegeri: String) {
    YATAY("horizontal"), DIKEY("vertical");

    companion object {
        fun jsondan(deger: String?): PanelYonu? = entries.firstOrNull { it.jsonDegeri == deger }
    }
}

data class OkumaSekmesi(val ayet: AyetRef, val tefsir: String, val etkin: Boolean = false)

data class Panel(
    val kimlik: String,
    val yon: PanelYonu = PanelYonu.YATAY,
    val sekmeler: List<OkumaSekmesi> = emptyList(),
    /** Panelin kendi yazı ölçeği (yalnız KMP masaüstü yazar; Python yok sayar). */
    val olcek: Float = 1f,
)

data class ArayuzDurumu(
    val paneller: List<Panel> = emptyList(),
    val acikDugumler: List<String> = emptyList(),
    /** Etkin panelin sırası (yalnız KMP masaüstü yazar; Python yok sayar). */
    val etkinPanel: Int = 0,
)

enum class DisaAktarmaBicimi(val jsonDegeri: String) {
    EPUB("epub"), PDF("pdf"), HTML("html");

    companion object {
        fun jsondan(deger: String?): DisaAktarmaBicimi? = entries.firstOrNull { it.jsonDegeri == deger }
    }
}

data class PdfAyarlari(val kapak: Boolean = true, val icindekiler: Boolean = true, val yaziBoyutu: Int = 12) {
    /** Yazı boyutunu Python sürümünün Proje Ayarları sınırına (8–24 punto) çekerek değiştirir. */
    fun yaziBoyutuyla(boyut: Int) = copy(yaziBoyutu = boyut.coerceIn(EN_KUCUK_YAZI, EN_BUYUK_YAZI))

    companion object {
        const val EN_KUCUK_YAZI = 8
        const val EN_BUYUK_YAZI = 24
    }
}
/** [icindekiler] dosyaya yazılmaz (Python .tdp'de yok); komut satırının --no-toc bayrağı içindir. */
data class EpubAyarlari(val kapak: Boolean = true, val icindekiler: Boolean = true)
data class HtmlAyarlari(val icindekiler: Boolean = true, val yaziTipiGom: Boolean = true)

data class DisaAktarmaAyarlari(
    val pdf: PdfAyarlari = PdfAyarlari(),
    val epub: EpubAyarlari = EpubAyarlari(),
    val html: HtmlAyarlari = HtmlAyarlari(),
    /** Son üretilen biçim (Python last_format); hiç üretilmediyse null, ayardaki varsayılan biçimler seçilir. */
    val sonBicim: DisaAktarmaBicimi? = null,
)
