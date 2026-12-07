package com.vktx71.tefsirdefteri.okuma

import com.vktx71.tefsirdefteri.cekirdek.AyetAyristirici
import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.cekirdek.OkumaSekmesi
import com.vktx71.tefsirdefteri.cekirdek.Sureler
import com.vktx71.tefsirdefteri.cekirdek.aramaIcinSadelestir

enum class AgacSatirTuru { SURE, AYET, TEFSIR }

/** Ağaçtan bölüm açılırken nereye açılacağı (Madde 41). */
enum class AcmaYeri {
    /** Normal tıklama: etkin sekmenin içeriği değişir (Python davranışı). */
    ETKIN_SEKME,
    /** Bağlam menüsünden: yeni sekme. */
    YENI_SEKME,
    /** Masaüstünde yeni panel, Android'de sağ panel. */
    YENI_PANEL,
}

/**
 * Ağacın düzleştirilmiş tek satırı. Yaprak satırda [sekme] doludur ve
 * dokununca o ayetin o tefsiri okunur.
 */
data class AgacSatiri(
    val kimlik: String,
    val derinlik: Int,
    val tur: AgacSatirTuru,
    val baslik: String,
    val acilabilir: Boolean,
    val acik: Boolean,
    val sekme: OkumaSekmesi? = null,
    val yokSayildi: Boolean = false,
    /**
     * Kapalı düğümde altındaki sayı: [altTefsirSayisi] doğruysa tefsir
     * sayısı (ayete göre gruplamada ayet satırı), değilse benzersiz ayet sayısı.
     */
    val altSayisi: Int = 0,
    val altTefsirSayisi: Boolean = false,
    /** Düğümün suresi; tefsir düğümünde 0. */
    val sure: Int = 0,
    /** Ayete göre gruplamada ayet düğümünün ayeti. */
    val ayet: AyetRef? = null,
    /** Tefsire göre gruplamada tefsir ve sure düğümlerinin tefsiri. */
    val tefsir: String? = null,
)

/**
 * Ağaç öğesinin bağlam menüsündeki tek eylem (masaüstü tree_view.py
 * sağ tık menüsü). Arayüz etiketini eylemin türünden ve alanlarından kurar.
 */
sealed interface AgacEylemi {
    data class YeniSekmedeAc(val sekme: OkumaSekmesi) : AgacEylemi
    /** Masaüstü: bölümü yeni bir okuma panelinde açar. */
    data class YeniPaneldeAc(val sekme: OkumaSekmesi) : AgacEylemi
    /** Verilen ayetlerin verilen tefsirlerdeki bölümlerini kaynaktan yeniden indirir. */
    data class YenidenIndir(val ayetler: List<AyetRef>, val tefsirler: List<String>) : AgacEylemi
    data class KaynagiAc(val sekme: OkumaSekmesi) : AgacEylemi
    /** [ayetler] null ise surenin tamamı; [geriAl] açıksa yok sayma kaldırılır. */
    data class YokSay(val tefsir: String, val sure: Int, val ayetler: List<Int>?, val geriAl: Boolean) : AgacEylemi
    /** Ayeti bu tefsir dışındaki bütün tefsirlerde yok sayar ya da geri alır. */
    data class DigerTefsirlerdeYokSay(val sekme: OkumaSekmesi, val geriAl: Boolean) : AgacEylemi
    /** Onay ister. [sure] doluysa surenin defterdeki bütün ayetleri çıkarılır. */
    data class AyetleriCikar(val ayetler: List<AyetRef>, val sure: Int? = null) : AgacEylemi
    /** Onay ister. */
    data class TefsiriCikar(val tefsir: String) : AgacEylemi
}

/** Defterdeki ayet ve tefsirlerin ağaç görünümü; düz liste olarak üretilir ki tembel listeyle çizilsin. */
object DefterAgaci {

    fun sureAdi(no: Int): String = Sureler.bul(no)?.gorunenAd ?: no.toString()

    /** Okuma sırası: gruplamaya göre önce tefsir ya da önce ayet. */
    fun okumaSirasi(defter: Defter, gruplama: Gruplama = defter.gruplama): List<OkumaSekmesi> {
        val tefsirler = defter.tefsirSirasi.ifEmpty { defter.tefsirler }
        return when (gruplama) {
            Gruplama.TEFSIRE_GORE -> tefsirler.flatMap { t -> defter.ayetler.map { OkumaSekmesi(it, t) } }
            Gruplama.AYETE_GORE -> defter.ayetler.flatMap { a -> tefsirler.map { OkumaSekmesi(a, it) } }
        }
    }

    /**
     * Okuma sırasında [j]'den [yon] yönündeki ilk komşunun sırası; [atla]
     * doğru dönenler (yok sayılan bölümler) geçilir (Madde 41). Yoksa null.
     */
    fun komsuIndeksi(sira: List<OkumaSekmesi>, j: Int, yon: Int, atla: (OkumaSekmesi) -> Boolean = { false }): Int? {
        if (j < 0 || yon == 0) return null
        var i = j + yon
        while (i in sira.indices) {
            if (!atla(sira[i])) return i
            i += yon
        }
        return null
    }

    // Açık dal anahtarları Python tree_view.py ile aynıdır (Madde 40); iki uygulama birbirinin açık dallarını korur
    fun sureAnahtari(sure: Int) = "surah|$sure"
    fun ayetAnahtari(sure: Int, ayet: Int) = "ayah|$sure|$ayet"
    fun tefsirAnahtari(tefsir: String) = "tafsir|$tefsir"
    fun tefsirSureAnahtari(tefsir: String, sure: Int) = "surah|$tefsir|$sure"

    private val ESKI_TEFSIR_SURE = Regex("^t/(.+)/s/(\\d+)$")
    private val ESKI_AYET = Regex("^a/(\\d+):(\\d+)$")
    private val ESKI_SURE = Regex("^s/(\\d+)$")

    /** Önceki KMP sürümünün ("s/2", "a/2:255", "t/x", "t/x/s/2") anahtarını Python biçimine çevirir. */
    fun eskiAnahtariCevir(k: String): String {
        ESKI_TEFSIR_SURE.matchEntire(k)?.let { return tefsirSureAnahtari(it.groupValues[1], it.groupValues[2].toInt()) }
        ESKI_AYET.matchEntire(k)?.let { return ayetAnahtari(it.groupValues[1].toInt(), it.groupValues[2].toInt()) }
        ESKI_SURE.matchEntire(k)?.let { return sureAnahtari(it.groupValues[1].toInt()) }
        if (k.startsWith("t/")) return tefsirAnahtari(k.removePrefix("t/"))
        return k
    }

    /** Saklı açık dal yokken ilk dal açık gelir; her iki gruplamada da (Madde 40). */
    fun ilkAcikDugumler(defter: Defter): Set<String> {
        val a = defter.ayetler.firstOrNull() ?: return emptySet()
        val t = defter.tefsirSirasi.ifEmpty { defter.tefsirler }.firstOrNull()
        return buildSet {
            add(sureAnahtari(a.sure))
            add(ayetAnahtari(a.sure, a.ayet))
            if (t != null) {
                add(tefsirAnahtari(t))
                add(tefsirSureAnahtari(t, a.sure))
            }
        }
    }

    fun satirlar(
        defter: Defter,
        gruplama: Gruplama,
        acik: Set<String>,
        arama: String,
        /** Yanlışsa yok sayılan bölümler ağaçta görünmez (Madde 41). */
        yokSayilanlariGoster: Boolean = true,
        tefsirAdi: (String) -> String,
    ): List<AgacSatiri> {
        val tefsirler = defter.tefsirSirasi.ifEmpty { defter.tefsirler }
        val aramaUyan = eslesenFiltre(arama, tefsirAdi)
        val uyan: (AyetRef, String) -> Boolean = { a, t ->
            aramaUyan(a, t) && (yokSayilanlariGoster || !defter.yokSayildiMi(t, a.sure, a.ayet))
        }
        val aramaVar = arama.isNotBlank()
        val sonuc = mutableListOf<AgacSatiri>()

        fun yaprak(a: AyetRef, t: String, derinlik: Int, baslik: String) = AgacSatiri(
            kimlik = "y/${a.sure}:${a.ayet}/$t", derinlik = derinlik, tur = if (gruplama == Gruplama.AYETE_GORE) AgacSatirTuru.TEFSIR else AgacSatirTuru.AYET,
            baslik = baslik, acilabilir = false, acik = false, sekme = OkumaSekmesi(a, t), yokSayildi = defter.yokSayildiMi(t, a.sure, a.ayet),
            sure = a.sure, ayet = a, tefsir = t,
        )

        when (gruplama) {
            Gruplama.AYETE_GORE -> {
                for ((sure, ayetler) in defter.ayetler.groupBy { it.sure }) {
                    val sureUyanlar = ayetler.associateWith { a -> tefsirler.filter { uyan(a, it) } }.filterValues { it.isNotEmpty() }
                    if (sureUyanlar.isEmpty()) continue
                    val sk = sureAnahtari(sure)
                    val sAcik = aramaVar || sk in acik
                    sonuc += AgacSatiri(sk, 0, AgacSatirTuru.SURE, sureAdi(sure), true, sAcik, altSayisi = sureUyanlar.size, sure = sure)
                    if (!sAcik) continue
                    for ((a, ts) in sureUyanlar) {
                        val ak = ayetAnahtari(sure, a.ayet)
                        val aAcik = aramaVar || ak in acik
                        sonuc += AgacSatiri(ak, 1, AgacSatirTuru.AYET, "${sureAdi(sure)} ${a.ayet}", true, aAcik, altSayisi = ts.size, altTefsirSayisi = true, sure = sure, ayet = a)
                        if (aAcik) ts.forEach { t -> sonuc += yaprak(a, t, 2, tefsirAdi(t)) }
                    }
                }
            }
            Gruplama.TEFSIRE_GORE -> {
                for (t in tefsirler) {
                    val ayetler = defter.ayetler.filter { uyan(it, t) }
                    if (ayetler.isEmpty()) continue
                    val tk = tefsirAnahtari(t)
                    val tAcik = aramaVar || tk in acik
                    sonuc += AgacSatiri(tk, 0, AgacSatirTuru.TEFSIR, tefsirAdi(t), true, tAcik, altSayisi = ayetler.size, tefsir = t)
                    if (!tAcik) continue
                    for ((sure, sa) in ayetler.groupBy { it.sure }) {
                        val sk = tefsirSureAnahtari(t, sure)
                        val sAcik = aramaVar || sk in acik
                        sonuc += AgacSatiri(sk, 1, AgacSatirTuru.SURE, sureAdi(sure), true, sAcik, altSayisi = sa.size, sure = sure, tefsir = t)
                        if (sAcik) sa.forEach { a -> sonuc += yaprak(a, t, 2, "${sureAdi(sure)} ${a.ayet}") }
                    }
                }
            }
        }
        return sonuc
    }

    /**
     * Satırın bağlam menüsü, menüdeki sırasıyla. Defteri boşaltacak çıkarma
     * (son sure, son ayet, son tefsir) önerilmez; tek tefsirli defterde
     * "diğer tefsirlerde yok say" çıkmaz. [kaynakVar] bölümün tarayıcıda
     * açılacak kaynak sayfası olup olmadığını söyler.
     */
    fun eylemler(
        defter: Defter,
        gruplama: Gruplama,
        satir: AgacSatiri,
        kaynakVar: (OkumaSekmesi) -> Boolean = { false },
    ): List<AgacEylemi> {
        val tefsirler = defter.tefsirSirasi.ifEmpty { defter.tefsirler }
        val sureler = defter.ayetler.map { it.sure }.toSet()
        fun sureAyetleri(sure: Int) = defter.ayetler.filter { it.sure == sure }
        val sonuc = mutableListOf<AgacEylemi>()
        val sekme = satir.sekme
        if (sekme != null) {
            val a = sekme.ayet
            val t = sekme.tefsir
            val digerleri = tefsirler.filter { it != t }
            sonuc += AgacEylemi.YeniSekmedeAc(sekme)
            sonuc += AgacEylemi.YenidenIndir(listOf(a), listOf(t))
            if (kaynakVar(sekme)) sonuc += AgacEylemi.KaynagiAc(sekme)
            sonuc += AgacEylemi.YokSay(t, a.sure, listOf(a.ayet), geriAl = defter.yokSayildiMi(t, a.sure, a.ayet))
            if (digerleri.isNotEmpty()) {
                sonuc += AgacEylemi.DigerTefsirlerdeYokSay(sekme, geriAl = digerleri.all { defter.yokSayildiMi(it, a.sure, a.ayet) })
            }
            if (gruplama == Gruplama.AYETE_GORE) {
                sonuc += AgacEylemi.YokSay(t, a.sure, null, geriAl = sureYokSayildi(defter, t, a.sure))
                if (tefsirler.size > 1) sonuc += AgacEylemi.TefsiriCikar(t)
            } else if (defter.ayetler.size > 1) {
                sonuc += AgacEylemi.AyetleriCikar(listOf(a))
            }
            return sonuc
        }
        when (satir.tur) {
            AgacSatirTuru.TEFSIR -> {
                val t = satir.tefsir ?: return sonuc
                sonuc += AgacEylemi.YenidenIndir(defter.ayetler, listOf(t))
                if (tefsirler.size > 1) sonuc += AgacEylemi.TefsiriCikar(t)
            }
            AgacSatirTuru.SURE -> {
                val ayetler = sureAyetleri(satir.sure)
                val t = satir.tefsir
                sonuc += AgacEylemi.YenidenIndir(ayetler, if (t != null) listOf(t) else tefsirler)
                if (t != null) sonuc += AgacEylemi.YokSay(t, satir.sure, null, geriAl = sureYokSayildi(defter, t, satir.sure))
                if (sureler.size > 1) sonuc += AgacEylemi.AyetleriCikar(ayetler, sure = satir.sure)
            }
            AgacSatirTuru.AYET -> {
                val a = satir.ayet ?: return sonuc
                sonuc += AgacEylemi.YenidenIndir(listOf(a), tefsirler)
                for (t in tefsirler) sonuc += AgacEylemi.YokSay(t, a.sure, listOf(a.ayet), geriAl = defter.yokSayildiMi(t, a.sure, a.ayet))
                if (defter.ayetler.size > 1) sonuc += AgacEylemi.AyetleriCikar(listOf(a))
            }
        }
        return sonuc
    }

    /** Surenin defterdeki bütün ayetleri bu tefsirde yok sayılmış mı. */
    private fun sureYokSayildi(defter: Defter, tefsir: String, sure: Int): Boolean {
        val ayetler = defter.ayetler.filter { it.sure == sure }
        return ayetler.isNotEmpty() && ayetler.all { defter.yokSayildiMi(tefsir, sure, it.ayet) }
    }

    /**
     * Arama süzgeci: tefsir adı, sure adı ya da ayet gösterimi ("2:255",
     * "Bakara 255") eşleşirse yaprak görünür. Boş aramada her şey görünür.
     */
    private fun eslesenFiltre(arama: String, tefsirAdi: (String) -> String): (AyetRef, String) -> Boolean {
        val m = arama.trim()
        if (m.isEmpty()) return { _, _ -> true }
        val sade = aramaIcinSadelestir(m)
        val ayetler = AyetAyristirici.ayristirVeyaNull(m)?.toSet()
        val sureler = Sureler.adlaAra(m).map { it.no }.toSet()
        return { a, t ->
            (ayetler != null && a in ayetler) ||
                a.sure in sureler ||
                (sade.isNotEmpty() && aramaIcinSadelestir(tefsirAdi(t)).contains(sade))
        }
    }
}

/** Ayet listesinin kısa, okunur özeti: "Bakara 1-5, 255; Âl-i İmrân 7". */
object AyetOzeti {
    fun araliklar(ayetler: Collection<Int>): List<IntRange> {
        val s = ayetler.toSet().sorted()
        val sonuc = mutableListOf<IntRange>()
        var bas = -1
        var son = -1
        for (a in s) {
            if (bas == -1) { bas = a; son = a; continue }
            if (a == son + 1) son = a else { sonuc += bas..son; bas = a; son = a }
        }
        if (bas != -1) sonuc += bas..son
        return sonuc
    }

    fun sureOzeti(sure: Int, ayetler: Collection<Int>): String {
        val ad = DefterAgaci.sureAdi(sure)
        val tam = Sureler.ayetSayisi(sure)
        if (tam != null && ayetler.toSet().size == tam) return ad
        return "$ad " + araliklar(ayetler).joinToString(", ") { if (it.first == it.last) "${it.first}" else "${it.first}-${it.last}" }
    }

    fun ozetle(ayetler: Collection<AyetRef>): String =
        ayetler.groupBy { it.sure }.entries.sortedBy { it.key }.joinToString("; ") { (s, l) -> sureOzeti(s, l.map { it.ayet }) }
}
