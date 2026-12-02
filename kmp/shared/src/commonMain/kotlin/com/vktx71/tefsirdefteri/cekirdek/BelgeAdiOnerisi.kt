package com.vktx71.tefsirdefteri.cekirdek

/**
 * Seçilen ayetlerden anlamlı belge adı önerir: "Kevser", "Bakara 255",
 * "Kevser 1-3", "Fâtiha, Bakara 1-5". Üçten çok sure seçildiyse ilk ve
 * son sure arası gösterilir ("Fâtiha - Nâs"). Ayet yoksa boş döner.
 */
object BelgeAdiOnerisi {
    private const val EN_COK_SURE = 3

    fun oner(ayetler: Collection<AyetRef>): String {
        val sureler = ayetler.filter { it.gecerli }.groupBy { it.sure }
        if (sureler.isEmpty()) return ""
        val nolar = sureler.keys.sorted()
        if (nolar.size > EN_COK_SURE) return "${sureAdi(nolar.first())} - ${sureAdi(nolar.last())}"
        return nolar.joinToString(", ") { no -> sureParcasi(no, sureler.getValue(no).map { it.ayet }) }
    }

    private fun sureAdi(no: Int): String = Sureler.bul(no)?.ad ?: no.toString()

    private fun sureParcasi(no: Int, ayetler: List<Int>): String {
        val sirali = ayetler.toSortedSet().toList()
        val sure = Sureler.bul(no)
        if (sure != null && sirali.size == sure.ayetSayisi) return sure.ad
        return "${sureAdi(no)} ${araliklar(sirali)}"
    }

    /** [1,2,3,5,7,8] -> "1-3, 5, 7-8" */
    private fun araliklar(sirali: List<Int>): String {
        val parcalar = mutableListOf<String>()
        var bas = sirali.first()
        var onceki = bas
        for (a in sirali.drop(1) + Int.MIN_VALUE) {
            if (a == onceki + 1) { onceki = a; continue }
            parcalar += if (bas == onceki) "$bas" else "$bas-$onceki"
            bas = a; onceki = a
        }
        return parcalar.joinToString(", ")
    }
}
