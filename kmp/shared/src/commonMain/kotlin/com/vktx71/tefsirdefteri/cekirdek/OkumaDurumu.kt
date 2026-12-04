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

    /**
     * Bu durumu [onceki] arayüz durumuna yazar; açık ağaç düğümleri
     * [acikDugumler] ile değişir.
     *
     * Masaüstü üç dört panel, panel başına çok sekme, panel ölçeği ve etkin
     * panel saklayabilir; bu modelin temsil edemediği bilgi kaybolmasın diye:
     * okuma durumu [onceki]'nin çözümüyle aynıysa (kullanıcı sekmelere
     * dokunmadıysa) paneller olduğu gibi korunur. Değiştiyse ilk iki panel
     * bu durumdan yazılır; üçüncü ve sonraki paneller ile ikinci panelin
     * öteki sekmeleri, burada hâlâ açık olan sekmelerle sınırlı olarak
     * korunur. Ölçek ve etkin panel her durumda korunur.
     */
    fun arayuzDurumuna(onceki: ArayuzDurumu, acikDugumler: List<String>, defter: Defter? = null): ArayuzDurumu {
        val dugumler = acikDugumler.distinct().take(DefterJson.EN_COK_ACIK_DUGUM)
        if (onceki.paneller.isNotEmpty() && this == coz(onceki, defter)) {
            return onceki.copy(acikDugumler = dugumler)
        }
        val ilk = onceki.paneller.getOrNull(0)
        val ikinciPanel = onceki.paneller.getOrNull(1)
        fun acikMi(s: OkumaSekmesi) = sekmeler.any { ayni(it, s) }
        val paneller = if (sekmeler.isEmpty()) emptyList() else buildList {
            add(Panel(ilk?.kimlik ?: "panel-1", ilk?.yon ?: PanelYonu.YATAY,
                sekmeler.take(DefterJson.EN_COK_SEKME).mapIndexed { i, s -> s.copy(etkin = i == etkin) }, ilk?.olcek ?: 1f))
            val sag = ikinci?.let { sekmeler.getOrNull(it) }
            val eskiSag = ikinciPanel?.sekmeler.orEmpty().filter(::acikMi).map { it.copy(etkin = false) }
            val sagSekmeler = when {
                sag == null -> emptyList()
                eskiSag.any { ayni(it, sag) } -> eskiSag.map { it.copy(etkin = ayni(it, sag)) }
                else -> eskiSag + sag.copy(etkin = true)
            }.take(DefterJson.EN_COK_SEKME)
            if (sagSekmeler.isNotEmpty()) {
                val etkinli = if (sagSekmeler.any { it.etkin }) sagSekmeler else sagSekmeler.mapIndexed { i, s -> s.copy(etkin = i == 0) }
                add(Panel(ikinciPanel?.kimlik ?: "panel-2", ikinciPanel?.yon ?: PanelYonu.YATAY, etkinli, ikinciPanel?.olcek ?: 1f))
            }
            for (p in onceki.paneller.drop(2)) {
                val kalan = p.sekmeler.filter(::acikMi)
                if (kalan.isEmpty()) continue
                add(p.copy(sekmeler = if (kalan.any { it.etkin }) kalan else kalan.mapIndexed { i, s -> s.copy(etkin = i == 0) }))
            }
        }
        return ArayuzDurumu(paneller, dugumler, onceki.etkinPanel.coerceIn(0, (paneller.size - 1).coerceAtLeast(0)))
    }
}
