package com.vktx71.tefsirdefteri.okuma

import com.vktx71.tefsirdefteri.cekirdek.ArayuzDurumu
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.DefterJson
import com.vktx71.tefsirdefteri.cekirdek.OkumaSekmesi
import com.vktx71.tefsirdefteri.cekirdek.Panel
import com.vktx71.tefsirdefteri.cekirdek.PanelYonu

/**
 * Bir okuma paneli: kendi sekmeleri, etkin sekmesi ve yazı ölçeği.
 * Masaüstündeki her panel ötekilerden bağımsızdır (Python ReaderPanel).
 */
data class OkumaPaneliDurumu(
    val kimlik: String,
    val sekmeler: List<OkumaSekmesi> = emptyList(),
    val etkin: Int = 0,
    /** Panelin kendi yazı ölçeği; uygulama ölçeğiyle çarpılır. */
    val olcek: Float = 1f,
) {
    val etkinSekme: OkumaSekmesi? get() = sekmeler.getOrNull(etkin)

    fun indeks(s: OkumaSekmesi): Int = sekmeler.indexOfFirst { it.ayet == s.ayet && it.tefsir == s.tefsir }
}

/**
 * Masaüstü okuma alanı: birden çok bağımsız panel, her panelde birden
 * çok sekme. Değişmez; her işlem yeni düzen döndürür. Saklama biçimi
 * defterin [ArayuzDurumu] alanıdır (Python sürümüyle aynı JSON).
 */
data class PanelDuzeni(
    val paneller: List<OkumaPaneliDurumu> = listOf(OkumaPaneliDurumu("panel-1")),
    val etkinPanel: Int = 0,
    val yon: PanelYonu = PanelYonu.YATAY,
) {
    init {
        require(paneller.isNotEmpty()) { "En az bir panel olmalı" }
    }

    companion object {
        const val EN_COK_PANEL = 4
        const val EN_KUCUK_OLCEK = DefterJson.EN_KUCUK_PANEL_OLCEGI
        const val EN_BUYUK_OLCEK = DefterJson.EN_BUYUK_PANEL_OLCEGI
        const val OLCEK_ADIMI = 0.1f

        /**
         * Panelde gösterilen yazı yüzdesi: Ayarlar'daki okuma yazı boyutu ile
         * panelin kendi çarpanının çarpımı. Yeni panelin çarpanı 1 olduğundan
         * yeni panel Ayarlar'daki yüzdeyi gösterir; iki yerde farklı sayı çıkmaz.
         */
        fun gorunenYuzde(uygulamaOlcegi: Float, panelOlcegi: Float): Int =
            kotlin.math.round(uygulamaOlcegi * panelOlcegi * 100).toInt()

        private fun ayni(a: OkumaSekmesi, b: OkumaSekmesi) = a.ayet == b.ayet && a.tefsir == b.tefsir

        /**
         * Saklı durumdan düzen. Defterde artık olmayan ayet ya da tefsirin
         * sekmeleri atılır; her panelde aynı bölüm bir kez bulunur. Hiç
         * panel yoksa tek boş panel kurulur.
         */
        fun coz(a: ArayuzDurumu, defter: Defter? = null): PanelDuzeni {
            fun gecerli(s: OkumaSekmesi) = defter == null || (s.ayet in defter.ayetler && s.tefsir in defter.tefsirler)
            val paneller = a.paneller.take(EN_COK_PANEL).mapIndexed { i, p ->
                val liste = mutableListOf<OkumaSekmesi>()
                for (s in p.sekmeler) if (gecerli(s) && liste.none { ayni(it, s) }) liste += s
                val etkin = liste.indexOfFirst { it.etkin }.coerceAtLeast(0)
                val olcek = p.olcek.takeIf { it.isFinite() }?.coerceIn(EN_KUCUK_OLCEK, EN_BUYUK_OLCEK) ?: 1f
                OkumaPaneliDurumu(p.kimlik.ifBlank { "panel-${i + 1}" }, liste.map { it.copy(etkin = false) }, etkin, olcek)
            }
            if (paneller.isEmpty()) return PanelDuzeni()
            return PanelDuzeni(benzersizKimlikler(paneller), a.etkinPanel.coerceIn(0, paneller.lastIndex), a.paneller.first().yon)
        }

        private fun benzersizKimlikler(p: List<OkumaPaneliDurumu>): List<OkumaPaneliDurumu> {
            val gorulen = mutableSetOf<String>()
            return p.map { pd ->
                var k = pd.kimlik
                var n = 1
                while (!gorulen.add(k)) k = "${pd.kimlik}-${++n}"
                pd.copy(kimlik = k)
            }
        }
    }

    val aktif: OkumaPaneliDurumu get() = paneller[etkinPanel.coerceIn(0, paneller.lastIndex)]

    private fun panelDegistir(i: Int, d: (OkumaPaneliDurumu) -> OkumaPaneliDurumu): PanelDuzeni =
        if (i !in paneller.indices) this else copy(paneller = paneller.mapIndexed { j, p -> if (j == i) d(p) else p })

    private fun yeniKimlik(): String {
        var n = paneller.size + 1
        while (paneller.any { it.kimlik == "panel-$n" }) n++
        return "panel-$n"
    }

    // --- Paneller ---

    val panelEklenebilir: Boolean get() = paneller.size < EN_COK_PANEL

    /** Etkin panelin sağına boş panel ekler ve onu etkin yapar. */
    fun panelEkle(): PanelDuzeni {
        if (!panelEklenebilir) return this
        val yer = etkinPanel + 1
        val yeni = paneller.toMutableList().apply { add(yer, OkumaPaneliDurumu(yeniKimlik())) }
        return copy(paneller = yeni, etkinPanel = yer)
    }

    /** Paneli kapatır; tek panel kalmışsa kapatılmaz, sekmeleri boşaltılır. */
    fun panelKapat(i: Int = etkinPanel): PanelDuzeni {
        if (i !in paneller.indices) return this
        if (paneller.size == 1) return panelDegistir(0) { it.copy(sekmeler = emptyList(), etkin = 0) }
        val kalan = paneller.filterIndexed { j, _ -> j != i }
        val etkin = when {
            etkinPanel > i -> etkinPanel - 1
            etkinPanel == i -> (i - 1).coerceAtLeast(0)
            else -> etkinPanel
        }.coerceIn(0, kalan.lastIndex)
        return copy(paneller = kalan, etkinPanel = etkin)
    }

    /**
     * Panel sayısını doğrudan [n] yapar (Görünüm > Panel sayısı): fazlası
     * sondan kapanır, eksikler sona boş panel olarak eklenir. Etkin panel
     * kalan paneller içinde tutulur.
     */
    fun panelSayisiAyarla(n: Int): PanelDuzeni {
        val hedef = n.coerceIn(1, EN_COK_PANEL)
        var d = this
        while (d.paneller.size > hedef) d = d.panelKapat(d.paneller.lastIndex)
        while (d.paneller.size < hedef) {
            d = d.copy(paneller = d.paneller + OkumaPaneliDurumu(d.yeniKimlik()))
        }
        return d.copy(etkinPanel = d.etkinPanel.coerceIn(0, d.paneller.lastIndex))
    }

    fun panelSec(i: Int): PanelDuzeni = if (i in paneller.indices) copy(etkinPanel = i) else this

    /** Paneller arasında döngüsel geçiş (F6 / Shift+F6). */
    fun sonrakiPanel(yon: Int = 1): PanelDuzeni =
        copy(etkinPanel = (etkinPanel + yon).mod(paneller.size))

    fun yonDegistir(y: PanelYonu): PanelDuzeni = copy(yon = y)

    // --- Sekmeler ---

    /**
     * Bölümü etkin panelde açar: o panelde zaten açıksa seçilir, değilse
     * yeni sekme olarak sona eklenir. Başka paneller etkilenmez.
     */
    fun sekmeAc(s: OkumaSekmesi, panel: Int = etkinPanel): PanelDuzeni {
        val p = panel.coerceIn(0, paneller.lastIndex)
        return panelDegistir(p) { pd ->
            val i = pd.indeks(s)
            if (i >= 0) pd.copy(etkin = i)
            else if (pd.sekmeler.size >= DefterJson.EN_COK_SEKME) {
                // Sınırda en eski sekme düşer
                val liste = pd.sekmeler.drop(1) + s.copy(etkin = false)
                pd.copy(sekmeler = liste, etkin = liste.lastIndex)
            } else pd.copy(sekmeler = pd.sekmeler + s.copy(etkin = false), etkin = pd.sekmeler.size)
        }.copy(etkinPanel = p)
    }

    /**
     * Bölümü yeni bir panelde açar (ağaç ve sekme menüsündeki "Yeni panelde
     * aç"). Panel sınırına gelindiyse etkin panelin yanındaki panelde açılır.
     */
    fun yeniPaneldeAc(s: OkumaSekmesi): PanelDuzeni = when {
        panelEklenebilir -> panelEkle().sekmeAc(s)
        paneller.size > 1 -> sekmeAc(s, (etkinPanel + 1).mod(paneller.size))
        else -> sekmeAc(s)
    }

    /** Paneldeki verilen sekme dışındakileri kapatır (sekme menüsü). */
    fun digerSekmeleriKapat(panel: Int, i: Int): PanelDuzeni {
        val s = paneller.getOrNull(panel)?.sekmeler?.getOrNull(i) ?: return this
        return panelDegistir(panel) { it.copy(sekmeler = listOf(s), etkin = 0) }.copy(etkinPanel = panel)
    }

    fun sekmeSec(panel: Int, i: Int): PanelDuzeni {
        val pd = paneller.getOrNull(panel) ?: return this
        if (i !in pd.sekmeler.indices) return this
        return panelDegistir(panel) { it.copy(etkin = i) }.copy(etkinPanel = panel)
    }

    fun sekmeKapat(panel: Int, i: Int): PanelDuzeni = panelDegistir(panel) { pd ->
        if (i !in pd.sekmeler.indices) return@panelDegistir pd
        val liste = pd.sekmeler.filterIndexed { j, _ -> j != i }
        val etkin = when {
            pd.etkin > i -> pd.etkin - 1
            pd.etkin == i -> (i - 1).coerceAtLeast(0)
            else -> pd.etkin
        }
        pd.copy(sekmeler = liste, etkin = if (liste.isEmpty()) 0 else etkin.coerceIn(0, liste.lastIndex))
    }

    /** Ctrl+W: etkin paneldeki etkin sekmeyi kapatır. */
    fun etkinSekmeyiKapat(): PanelDuzeni = sekmeKapat(etkinPanel, aktif.etkin)

    /** Ctrl+Tab / Ctrl+Shift+Tab: etkin panelde döngüsel sekme geçişi. */
    fun sonrakiSekme(yon: Int = 1): PanelDuzeni {
        val pd = aktif
        if (pd.sekmeler.size < 2) return this
        return panelDegistir(etkinPanel) { it.copy(etkin = (it.etkin + yon).mod(it.sekmeler.size)) }
    }

    /**
     * Önceki ya da sonraki bölüme geçer: komşu o panelde açıksa seçilir,
     * değilse etkin sekmenin yerine açılır (yeni sekme açılmaz).
     */
    fun komsuyaGec(panel: Int, sira: List<OkumaSekmesi>, yon: Int, atla: (OkumaSekmesi) -> Boolean = { false }): PanelDuzeni {
        val pd = paneller.getOrNull(panel) ?: return this
        val su = pd.etkinSekme ?: return this
        val j = sira.indexOfFirst { ayni(it, su) }
        if (j < 0) return this
        val yeni = DefterAgaci.komsuIndeksi(sira, j, yon, atla)?.let(sira::get) ?: return this
        val mevcut = pd.indeks(yeni)
        return if (mevcut >= 0) sekmeSec(panel, mevcut)
        else panelDegistir(panel) { it.copy(sekmeler = it.sekmeler.mapIndexed { i, s -> if (i == it.etkin) yeni.copy(etkin = false) else s }) }
            .copy(etkinPanel = panel)
    }

    fun komsuVarMi(panel: Int, sira: List<OkumaSekmesi>, yon: Int, atla: (OkumaSekmesi) -> Boolean = { false }): Boolean {
        val su = paneller.getOrNull(panel)?.etkinSekme ?: return false
        val j = sira.indexOfFirst { ayni(it, su) }
        return DefterAgaci.komsuIndeksi(sira, j, yon, atla) != null
    }

    /**
     * Ağaçta normal tıklama (Madde 41): bölüm panelde zaten açıksa ona
     * geçilir; panel boşsa sekme açılır; değilse etkin sekmenin içeriği
     * değişir. Yeni sekme ayrı eylemdir ([sekmeAc]).
     */
    fun etkinSekmedeAc(s: OkumaSekmesi, panel: Int = etkinPanel): PanelDuzeni {
        val p = panel.coerceIn(0, paneller.lastIndex)
        val pd = paneller[p]
        if (pd.indeks(s) >= 0 || pd.sekmeler.isEmpty()) return sekmeAc(s, p)
        return panelDegistir(p) { it.copy(sekmeler = it.sekmeler.mapIndexed { i, x -> if (i == it.etkin) s.copy(etkin = false) else x }) }
            .copy(etkinPanel = p)
    }

    /** Sekmeyi panel içinde bir sola ya da sağa taşır (sekme sırası, Madde 42). */
    fun sekmeyiKaydir(panel: Int, i: Int, yon: Int): PanelDuzeni {
        val pd = paneller.getOrNull(panel) ?: return this
        val j = i + yon
        if (i !in pd.sekmeler.indices || j !in pd.sekmeler.indices) return this
        val liste = pd.sekmeler.toMutableList().apply { add(j, removeAt(i)) }
        val etkin = when (pd.etkin) { i -> j; j -> i; else -> pd.etkin }
        return panelDegistir(panel) { it.copy(sekmeler = liste, etkin = etkin) }.copy(etkinPanel = panel)
    }

    /** Sekmeyi başka panele taşır; hedefte aynı bölüm varsa yalnız ona geçilir (Madde 42). */
    fun sekmeyiPaneleTasi(panel: Int, i: Int, hedef: Int): PanelDuzeni {
        val s = paneller.getOrNull(panel)?.sekmeler?.getOrNull(i) ?: return this
        if (hedef !in paneller.indices || hedef == panel) return this
        return sekmeKapat(panel, i).sekmeAc(s, hedef)
    }

    /** Panelin yazı ölçeğini adım adım değiştirir. */
    fun olcekDegistir(panel: Int, yon: Int): PanelDuzeni = panelDegistir(panel) { pd ->
        val yeni = kotlin.math.round((pd.olcek + yon * OLCEK_ADIMI) * 10) / 10
        pd.copy(olcek = yeni.coerceIn(EN_KUCUK_OLCEK, EN_BUYUK_OLCEK))
    }

    /** Defter değişince artık olmayan ayet ya da tefsirin sekmelerini atar. */
    fun deftereUyarla(defter: Defter): PanelDuzeni {
        fun gecerli(s: OkumaSekmesi) = s.ayet in defter.ayetler && s.tefsir in defter.tefsirler
        if (paneller.all { p -> p.sekmeler.all(::gecerli) }) return this
        return copy(paneller = paneller.map { pd ->
            val etkinS = pd.etkinSekme
            val liste = pd.sekmeler.filter(::gecerli)
            val yeniEtkin = etkinS?.let { e -> liste.indexOfFirst { ayni(it, e) } }?.takeIf { it >= 0 }
                ?: pd.etkin.coerceAtMost(liste.lastIndex).coerceAtLeast(0)
            pd.copy(sekmeler = liste, etkin = yeniEtkin)
        })
    }

    /** Saklanacak arayüz durumu; açık ağaç düğümleri ayrıca verilir. */
    fun arayuzDurumuna(acikDugumler: List<String>): ArayuzDurumu = ArayuzDurumu(
        paneller = paneller.map { pd ->
            Panel(pd.kimlik, yon, pd.sekmeler.take(DefterJson.EN_COK_SEKME).mapIndexed { i, s -> s.copy(etkin = i == pd.etkin) }, pd.olcek)
        },
        acikDugumler = acikDugumler.distinct().take(DefterJson.EN_COK_ACIK_DUGUM),
        etkinPanel = etkinPanel.coerceIn(0, paneller.lastIndex),
    )
}
