package com.vktx71.tefsirdefteri.cekirdek

/**
 * Bir tefsirin tek ayet metnini okur; yönlendirme taraması ve dışa
 * aktarma bunu kullanır. Dönüş: HTML metni, kaynakta yoksa
 * [OnbellekYoneticisi.BULUNAMADI_ISARETI], hiç indirilmemişse null.
 * Masaüstündeki CacheManager.get_cached_content karşılığı.
 */
fun interface IcerikOkuyucu {
    fun oku(kaynak: String, kaynakTefsirKimligi: String, ayet: AyetRef): String?
}

/** Önbellekten (ve yerel kaynak deposundan) okuyan [IcerikOkuyucu]. */
fun OnbellekYoneticisi.icerikOkuyucu(): IcerikOkuyucu = IcerikOkuyucu { kaynak, tefsir, ayet ->
    if (!DosyaAdi.kimlikGuvenliMi(kaynak) || !DosyaAdi.kimlikGuvenliMi(tefsir) || !ayet.gecerli) return@IcerikOkuyucu null
    when (val i = oku(OnbellekAnahtari(kaynak, tefsir, ayet))) {
        OnbellekIcerigi.Yok -> null
        OnbellekIcerigi.Bulunamadi -> OnbellekYoneticisi.BULUNAMADI_ISARETI
        is OnbellekIcerigi.Metin -> i.html
    }
}
