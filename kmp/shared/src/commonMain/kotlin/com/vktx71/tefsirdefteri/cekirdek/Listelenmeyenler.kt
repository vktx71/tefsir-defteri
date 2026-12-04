package com.vktx71.tefsirdefteri.cekirdek

/**
 * Listelenmeyenler (Python ayah_manager_dialog "Listelenmeyenler"):
 * yok sayılmış ayetler ve tam sure yok saymaları, hangi tefsirlerde yok
 * sayıldıklarıyla birlikte tek listede.
 *
 * @property ayet null ise surenin tamamı yok sayılmıştır.
 */
data class ListelenmeyenOge(val sure: Int, val ayet: Int?, val tefsirler: List<String>) {
    val anahtar: String get() = "$sure:${ayet ?: "*"}"
}

/** Yok sayılanlar sure ve ayet sırasıyla; tam sure kaydı surenin ayetlerinden önce gelir. */
fun Defter.listelenmeyenler(): List<ListelenmeyenOge> {
    val gruplar = linkedMapOf<Pair<Int, Int?>, MutableList<String>>()
    val sira = tefsirSirasi.ifEmpty { tefsirler } + yokSayilanlar.keys.filterNot { it in tefsirSirasi || it in tefsirler }
    for (t in sira) {
        val kayit = yokSayilanlar[t] ?: continue
        for ((sure, ys) in kayit) {
            when (ys) {
                SureYokSayma.TumSure -> gruplar.getOrPut(sure to null) { mutableListOf() } += t
                is SureYokSayma.Ayetler -> for (a in ys.ayetler) gruplar.getOrPut(sure to a) { mutableListOf() } += t
            }
        }
    }
    return gruplar.entries
        .sortedWith(compareBy({ it.key.first }, { it.key.second ?: 0 }))
        .map { (k, t) -> ListelenmeyenOge(k.first, k.second, t.distinct()) }
}

/**
 * Seçilen öğelerin yok saymasını bütün tefsirlerinde geri alır. Tam sure
 * kaydı surenin bütün kaydıyla birlikte silinir.
 */
fun Defter.listelenmeyenleriGeriAl(ogeler: Collection<ListelenmeyenOge>): Defter =
    ogeler.fold(this) { d, o ->
        o.tefsirler.fold(d) { acc, t ->
            if (o.ayet == null) acc.yokSaymayiKaldir(t, o.sure) else acc.yokSaymayiKaldir(t, o.sure, listOf(o.ayet))
        }
    }
