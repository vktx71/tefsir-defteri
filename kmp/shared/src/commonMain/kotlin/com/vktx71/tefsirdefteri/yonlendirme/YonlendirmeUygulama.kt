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

/** "Yalnız yönlendirmeden ibaret ayetleri yok say" işleminin sonucu. */
data class TamYonlendirmeSonucu(
    val defter: Defter,
    /** Atıf veren tefsirde yok sayılan (tefsir, ayet) atıfları; ayet başına bir kayıt. */
    val yokSayilanlar: List<BulunanYonlendirme>,
    /**
     * Yalnız yönlendirme olduğu halde yok sayılmayanlar: hedef ayet bu
     * tefsirde görünmüyor (önce yönlendirme uygulanmalı), hedefin içeriği
     * kaynakta yok ya da hedefin kendisi de yalnız yönlendirme (zincir;
     * içerik kaybolurdu).
     */
    val atlananlar: List<BulunanYonlendirme>,
    /**
     * Hedefi defterde olmadığı için eklenen ayetler (yalnız atfı veren
     * tefsirde listelenir); içerikleri indirilmelidir.
     */
    val eklenenHedefler: List<AyetRef> = emptyList(),
    /** Eklenen her hedef için atfı veren tefsirler. */
    val verenTefsirler: Map<AyetRef, Set<String>> = emptyMap(),
)

/**
 * İçeriği yalnız başka bir ayete yönlendirmeden ibaret olan ayetleri
 * ([BulunanYonlendirme.tamYonlendirme]) atfı veren tefsirde tek seferde
 * yok sayar. Örnek: 1-6. ayetler birlikte tefsir edilmiş, ilk beşi
 * yalnız "6. ayete bakınız" diyorsa bu beş bölüm çıktıya boş sayfa
 * olarak girmez.
 *
 * Yalnız hedef ayeti o tefsirde görünenler yok sayılır; böylece hiçbir
 * içerik kaybolmaz. [hedefleriEkle] açıksa görünmeyen hedef önce
 * eklenir (yalnız atfı veren tefsirde listelenir), yok sayma tek adımda
 * yapılır; eklenen hedefler sonuçta döner, içerikleri indirilmelidir. Yok sayılmış atıflar ([Defter.yokSayilanYonlendirmeler])
 * ve zaten yok sayılmış ayetler atlanır.
 */
fun Defter.tamYonlendirmeleriYokSay(atiflar: List<BulunanYonlendirme>, hedefleriEkle: Boolean = false): TamYonlendirmeSonucu {
    if (hedefleriEkle) {
        // Hedef önkoşulu tek adımda: defterde olmayan hedef ayet önce eklenir
        // (yalnız atfı veren tefsirde listelenir), sonra kaynak ayet yok sayılır
        val eksikHedefli = tamYonlendirmeAdaylari(atiflar).filterNot { yonlendirmeGorunurMu(it) || it.hedefKaynaktaYok }
        if (eksikHedefli.isNotEmpty()) {
            val uygulama = yonlendirmeleriUygula(atiflar, secilenler = eksikHedefli)
            val ic = uygulama.defter.tamYonlendirmeleriYokSay(atiflar, hedefleriEkle = false)
            return ic.copy(eklenenHedefler = uygulama.eklenenAyetler, verenTefsirler = uygulama.verenTefsirler)
        }
    }
    val adaylar = tamYonlendirmeAdaylari(atiflar)
    val tamlar = adaylar.map { Triple(it.tefsir, it.sure, it.ayet) }.toSet()
    val yapilacak = mutableListOf<BulunanYonlendirme>()
    val atlanan = mutableListOf<BulunanYonlendirme>()
    for (r in adaylar) {
        val zincir = Triple(r.tefsir, r.sure, r.hedefAyet) in tamlar
        if (yonlendirmeGorunurMu(r) && !zincir && !r.hedefKaynaktaYok) yapilacak += r else atlanan += r
    }
    var d = this
    for (r in yapilacak) d = d.yokSay(r.tefsir, r.sure, listOf(r.ayet))
    return TamYonlendirmeSonucu(d, yapilacak, atlanan)
}

/** Yok sayılmaya aday tam yönlendirmeler: şüphesiz, atfı ve ayeti yok sayılmamış. */
private fun Defter.tamYonlendirmeAdaylari(atiflar: List<BulunanYonlendirme>): List<BulunanYonlendirme> = atiflar
    .filter { it.tamYonlendirme && !it.supheli && !yonlendirmeYokSayildiMi(it.kimlik) }
    .filter { it.kaynakAyet in ayetler && !yokSayildiMi(it.tefsir, it.sure, it.ayet) }
    .distinctBy { Triple(it.tefsir, it.sure, it.ayet) }

/** Atfı veren ayet, atfı veren tefsirde gizli (yok sayılmış) mı? */
fun Defter.kaynakAyetGizliMi(r: BulunanYonlendirme): Boolean = yokSayildiMi(r.tefsir, r.sure, r.ayet)

/**
 * "Bu ayeti bu tefsirde gizle / Gizlemeyi geri al": kaynak ayeti yalnız
 * atfı veren tefsirde yok sayar ya da geri alır. Hedef ayetin defterde
 * olup olmadığına bakmaz.
 */
fun Defter.kaynakAyetGizlemeyiDegistir(r: BulunanYonlendirme): Defter =
    if (kaynakAyetGizliMi(r)) yokSaymayiKaldir(r.tefsir, r.sure, listOf(r.ayet))
    else yokSay(r.tefsir, r.sure, listOf(r.ayet))
