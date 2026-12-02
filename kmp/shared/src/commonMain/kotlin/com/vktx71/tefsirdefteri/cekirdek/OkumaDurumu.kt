package com.vktx71.tefsirdefteri.cekirdek

/**
 * Okuma ekranının defterle saklanan son hali: açık sekmeler ve sırası,
 * etkin sekme ve yan yana karşılaştırmanın sağ paneli. Masaüstünün
 * `ui_state.panels` şemasına yazılır: ilk panel bütün sekmeleri taşır
 * (etkin olan `active`), bölme açıksa ikinci panel yalnız sağdaki
 * sekmeyi taşır. Böylece masaüstü de aynı dosyayı açabilir.
 */
data class OkumaDurumu(
    val sekmeler: List<OkumaSekmesi> = emptyList(),
    val etkin: Int = 0,
    val ikinci: Int? = null,
) {
    companion object {
        private fun ayni(a: OkumaSekmesi, b: OkumaSekmesi) = a.ayet == b.ayet && a.tefsir == b.tefsir

        /**
         * Saklı durumdan okuma durumu. Defterde artık bulunmayan ayet ya da
         * tefsire ait sekmeler atılır; [defter] null ise süzme yapılmaz.
         */
        fun coz(a: ArayuzDurumu, defter: Defter? = null): OkumaDurumu {
            fun gecerli(s: OkumaSekmesi) = defter == null || (s.ayet in defter.ayetler && s.tefsir in defter.tefsirler)
            val liste = mutableListOf<OkumaSekmesi>()
            for (p in a.paneller) for (s in p.sekmeler) {
                if (gecerli(s) && liste.none { ayni(it, s) }) liste += s.copy(etkin = false)
            }
            fun etkinIndeks(p: Panel?): Int? = p?.sekmeler?.filter(::gecerli)
                ?.let { ss -> ss.firstOrNull { it.etkin } ?: ss.firstOrNull() }
                ?.let { e -> liste.indexOfFirst { ayni(it, e) } }?.takeIf { it >= 0 }
            val etkin = etkinIndeks(a.paneller.firstOrNull()) ?: 0
            val ikinci = etkinIndeks(a.paneller.getOrNull(1))?.takeIf { liste.size >= 2 }
            return OkumaDurumu(liste, if (liste.isEmpty()) 0 else etkin.coerceIn(0, liste.lastIndex), ikinci)
        }
    }

    /** Bu durumu [onceki] arayüz durumuna yazar; açık ağaç düğümleri [acikDugumler] ile değişir. */
    fun arayuzDurumuna(onceki: ArayuzDurumu, acikDugumler: List<String>): ArayuzDurumu {
        val ilk = onceki.paneller.getOrNull(0)
        val ikinciPanel = onceki.paneller.getOrNull(1)
        val paneller = if (sekmeler.isEmpty()) emptyList() else buildList {
            add(Panel(ilk?.kimlik ?: "panel-1", ilk?.yon ?: PanelYonu.YATAY,
                sekmeler.take(DefterJson.EN_COK_SEKME).mapIndexed { i, s -> s.copy(etkin = i == etkin) }))
            ikinci?.let { sekmeler.getOrNull(it) }?.let { s ->
                add(Panel(ikinciPanel?.kimlik ?: "panel-2", ikinciPanel?.yon ?: PanelYonu.YATAY, listOf(s.copy(etkin = true))))
            }
        }
        return ArayuzDurumu(paneller, acikDugumler.distinct().take(DefterJson.EN_COK_ACIK_DUGUM))
    }
}
