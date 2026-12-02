package com.vktx71.tefsirdefteri.okuma

import com.vktx71.tefsirdefteri.cekirdek.AyetAyristirici
import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.cekirdek.OkumaSekmesi
import com.vktx71.tefsirdefteri.cekirdek.Sureler
import com.vktx71.tefsirdefteri.cekirdek.aramaIcinSadelestir

enum class AgacSatirTuru { SURE, AYET, TEFSIR }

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
    /** Kapalı düğümde altındaki yaprak sayısı. */
    val altSayisi: Int = 0,
)

/** Defterdeki ayet ve tefsirlerin ağaç görünümü; düz liste olarak üretilir ki tembel listeyle çizilsin. */
object DefterAgaci {

    fun sureAdi(no: Int): String = Sureler.bul(no)?.ad ?: no.toString()

    /** Okuma sırası: gruplamaya göre önce tefsir ya da önce ayet. */
    fun okumaSirasi(defter: Defter, gruplama: Gruplama = defter.gruplama): List<OkumaSekmesi> {
        val tefsirler = defter.tefsirSirasi.ifEmpty { defter.tefsirler }
        return when (gruplama) {
            Gruplama.TEFSIRE_GORE -> tefsirler.flatMap { t -> defter.ayetler.map { OkumaSekmesi(it, t) } }
            Gruplama.AYETE_GORE -> defter.ayetler.flatMap { a -> tefsirler.map { OkumaSekmesi(a, it) } }
        }
    }

    fun satirlar(
        defter: Defter,
        gruplama: Gruplama,
        acik: Set<String>,
        arama: String,
        tefsirAdi: (String) -> String,
    ): List<AgacSatiri> {
        val tefsirler = defter.tefsirSirasi.ifEmpty { defter.tefsirler }
        val uyan = eslesenFiltre(arama, tefsirAdi)
        val aramaVar = arama.isNotBlank()
        val sonuc = mutableListOf<AgacSatiri>()

        fun yaprak(a: AyetRef, t: String, derinlik: Int, baslik: String) = AgacSatiri(
            kimlik = "y/${a.sure}:${a.ayet}/$t", derinlik = derinlik, tur = if (gruplama == Gruplama.AYETE_GORE) AgacSatirTuru.TEFSIR else AgacSatirTuru.AYET,
            baslik = baslik, acilabilir = false, acik = false, sekme = OkumaSekmesi(a, t), yokSayildi = defter.yokSayildiMi(t, a.sure, a.ayet),
        )

        when (gruplama) {
            Gruplama.AYETE_GORE -> {
                for ((sure, ayetler) in defter.ayetler.groupBy { it.sure }) {
                    val sureUyanlar = ayetler.associateWith { a -> tefsirler.filter { uyan(a, it) } }.filterValues { it.isNotEmpty() }
                    if (sureUyanlar.isEmpty()) continue
                    val sk = "s/$sure"
                    val sAcik = aramaVar || sk in acik
                    sonuc += AgacSatiri(sk, 0, AgacSatirTuru.SURE, sureAdi(sure), true, sAcik, altSayisi = sureUyanlar.values.sumOf { it.size })
                    if (!sAcik) continue
                    for ((a, ts) in sureUyanlar) {
                        val ak = "a/$sure:${a.ayet}"
                        val aAcik = aramaVar || ak in acik
                        sonuc += AgacSatiri(ak, 1, AgacSatirTuru.AYET, "${sureAdi(sure)} ${a.ayet}", true, aAcik, altSayisi = ts.size)
                        if (aAcik) ts.forEach { t -> sonuc += yaprak(a, t, 2, tefsirAdi(t)) }
                    }
                }
            }
            Gruplama.TEFSIRE_GORE -> {
                for (t in tefsirler) {
                    val ayetler = defter.ayetler.filter { uyan(it, t) }
                    if (ayetler.isEmpty()) continue
                    val tk = "t/$t"
                    val tAcik = aramaVar || tk in acik
                    sonuc += AgacSatiri(tk, 0, AgacSatirTuru.TEFSIR, tefsirAdi(t), true, tAcik, altSayisi = ayetler.size)
                    if (!tAcik) continue
                    for ((sure, sa) in ayetler.groupBy { it.sure }) {
                        val sk = "t/$t/s/$sure"
                        val sAcik = aramaVar || sk in acik
                        sonuc += AgacSatiri(sk, 1, AgacSatirTuru.SURE, sureAdi(sure), true, sAcik, altSayisi = sa.size)
                        if (sAcik) sa.forEach { a -> sonuc += yaprak(a, t, 2, "${sureAdi(sure)} ${a.ayet}") }
                    }
                }
            }
        }
        return sonuc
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
