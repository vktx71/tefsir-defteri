package com.vktx71.tefsirdefteri.yonlendirme

import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.Defter

/*
 * Yönlendirmeden ayet ekleme ve kaldırma. Kural: yönlendirmeden eklenen
 * ayet yalnız atfı veren tefsirde görünür; defterin diğer tefsirlerinde
 * o ayet yok sayılır (masaüstü crossref_dialog ve cli "crossref --apply").
 */

private fun Defter.sira(): List<String> = tefsirSirasi.ifEmpty { tefsirler }

/** Hedef ayet defterde ve bu atfı veren tefsirde listeleniyor mu. */
fun Defter.yonlendirmeGorunurMu(r: BulunanYonlendirme): Boolean =
    r.hedef in ayetler && !yokSayildiMi(r.tefsir, r.sure, r.hedefAyet)

/** Atfın hedef ayeti defterde mi (tefsirden bağımsız). */
fun Defter.yonlendirmeHedefiVarMi(r: BulunanYonlendirme): Boolean = r.hedef in ayetler

/**
 * Tek atfın ayetini ekler (masaüstündeki "Ayeti ekle" düğmesi): ayet
 * defterde yoksa eklenir ve atfı veren tefsir dışındaki tüm tefsirlerde
 * yok sayılır.
 */
fun Defter.yonlendirmeAyetiniEkle(r: BulunanYonlendirme): Defter {
    if (r.hedef in ayetler) return this
    var d = ayetEkle(listOf(r.hedef))
    for (t in sira()) if (t != r.tefsir) d = d.yokSay(t, r.sure, listOf(r.hedefAyet))
    return d
}

/** Atfın ayetini kaldırır; tüm tefsirlerdeki o ayetin yok sayma kaydı da silinir. */
fun Defter.yonlendirmeAyetiniKaldir(r: BulunanYonlendirme): Defter {
    var d = ayetCikar(listOf(r.hedef))
    for (t in sira()) d = d.yokSaymayiKaldir(t, r.sure, listOf(r.hedefAyet))
    return d
}

/** Ekle/kaldır düğmesi: hedef ayet defterdeyse kaldırır, değilse ekler. */
fun Defter.yonlendirmeAyetiniDegistir(r: BulunanYonlendirme): Defter =
    if (r.hedef in ayetler) yonlendirmeAyetiniKaldir(r) else yonlendirmeAyetiniEkle(r)

/** Toplu uygulamanın sonucu. */
data class YonlendirmeUygulamaSonucu(
    val defter: Defter,
    /** Eklenen ya da atıf veren tefsirde görünür kılınan hedef ayetler. */
    val eklenenAyetler: List<AyetRef>,
    /** Seçim verilmediği için atlanan şüpheli atıflar. */
    val atlananSupheliler: List<BulunanYonlendirme>,
    /** Zaten görünür olduğu için dokunulmayan seçili atıflar. */
    val zatenGorunenler: List<BulunanYonlendirme>,
    /** Eklenen her hedef ayet için atıf veren tefsirler; indirme yalnız bunlar için yapılır. */
    val verenTefsirler: Map<AyetRef, Set<String>> = emptyMap(),
)

/**
 * Atıfları toplu uygular (masaüstü cli "crossref --apply").
 *
 * [secilenler] null ise yok sayılmamış, hedefi defterde olmayan ve
 * şüphesiz atıflar eklenir; şüpheliler atlanır ve listede kalır. Seçim
 * verildiyse yalnız seçilenler (şüpheli de olsa) eklenir; o tefsirde
 * zaten görünenlere dokunulmaz.
 *
 * Aynı ayete birden çok tefsir atıf verebilir: ayet yalnız atıf veren
 * tefsirlerde listelenir. Atıf veren tefsirdeki önceki yok sayma
 * kaldırılır; yeni eklenen ayet atıf vermeyen tefsirlerde yok sayılır.
 */
fun Defter.yonlendirmeleriUygula(
    atiflar: List<BulunanYonlendirme>,
    secilenler: List<BulunanYonlendirme>? = null,
    yokSayilanlariDahilEt: Boolean = false,
): YonlendirmeUygulamaSonucu {
    val eklenecek: List<BulunanYonlendirme>
    val atlanan: List<BulunanYonlendirme>
    val zaten: List<BulunanYonlendirme>
    if (secilenler != null) {
        zaten = secilenler.filter { yonlendirmeGorunurMu(it) }
        eklenecek = secilenler.filterNot { yonlendirmeGorunurMu(it) }
        atlanan = emptyList()
    } else {
        val gorunen = if (yokSayilanlariDahilEt) atiflar else atiflar.filterNot { yonlendirmeYokSayildiMi(it.kimlik) }
        val eksik = gorunen.filterNot { it.hedef in ayetler }
        eklenecek = eksik.filterNot { it.supheli }
        atlanan = eksik.filter { it.supheli }
        zaten = emptyList()
    }

    val gruplar = linkedMapOf<AyetRef, MutableSet<String>>()
    for (r in eklenecek) gruplar.getOrPut(r.hedef) { mutableSetOf() } += r.tefsir

    val mevcut = ayetler.toSet()
    var d = this
    for ((hedef, verenler) in gruplar) {
        val yeni = hedef !in mevcut
        d = d.ayetEkle(listOf(hedef))
        for (t in sira()) {
            d = when {
                t in verenler -> d.yokSaymayiKaldir(t, hedef.sure, listOf(hedef.ayet))
                yeni -> d.yokSay(t, hedef.sure, listOf(hedef.ayet))
                else -> d
            }
        }
    }
    return YonlendirmeUygulamaSonucu(d, gruplar.keys.toList(), atlanan, zaten, gruplar)
}

/** Atfı yok say ya da geri al (arayüzdeki "Yok say" düğmesi). */
fun Defter.yonlendirmeYokSaymayiDegistir(r: BulunanYonlendirme): Defter =
    yonlendirmeyiYokSay(r.kimlik, !yonlendirmeYokSayildiMi(r.kimlik))

/** Yok sayılmış atıfları gizler (arayüz ve CLI'daki varsayılan görünüm). */
fun Defter.yokSayilmayanYonlendirmeler(atiflar: List<BulunanYonlendirme>): List<BulunanYonlendirme> =
    atiflar.filterNot { yonlendirmeYokSayildiMi(it.kimlik) }

/** Defterde ayet olarak bulunmayan ve yok sayılmamış atıf sayısı. */
fun Defter.cozulmemisYonlendirmeSayisi(atiflar: List<BulunanYonlendirme>): Int =
    cozulmemisYonlendirmeSayisi(atiflar.map { it.yonlendirme() })
