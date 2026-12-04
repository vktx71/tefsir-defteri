package com.vktx71.tefsirdefteri.uygulama

/**
 * Platformun dil ayarından uygulama diline eşleme. Android 13 ve
 * üstünde uygulamaya özel Android dili tek doğruluk kaynağıdır; ayar
 * dosyasındaki dil ona uydurulur.
 */
object DilEslesmesi {
    /** Öncelik sırasıyla BCP-47 etiketlerinden ilk desteklenen dil. */
    fun ilkDesteklenen(etiketler: List<String>): UygulamaDili? = etiketler.firstNotNullOfOrNull { e ->
        val dil = e.trim().substringBefore('-').substringBefore('_').lowercase()
        UygulamaDili.entries.firstOrNull { it.etiket == dil }
    }

    /**
     * Android'in kaynak seçimiyle aynı sonuç: uygulamaya özel dil
     * seçiliyse o; seçili değilse (sistem varsayılanı) sistem dillerinden
     * ilk desteklenen. Desteklenmeyen dilde varsayılan kaynaklar
     * Türkçe olduğundan Türkçe döner.
     */
    fun androidDili(uygulamaEtiketleri: List<String>, sistemEtiketleri: List<String>): UygulamaDili =
        if (uygulamaEtiketleri.isNotEmpty()) ilkDesteklenen(uygulamaEtiketleri) ?: UygulamaDili.TURKCE
        else ilkDesteklenen(sistemEtiketleri) ?: UygulamaDili.TURKCE

    /**
     * İlk açılışta (ayar dosyası yokken) arayüz dili: sistem dillerinden
     * ilk desteklenen; hiçbiri desteklenmiyorsa Türkçe (Android'in
     * varsayılan kaynakları da Türkçedir). Masaüstünde ve Android 8–12'de
     * kullanılır; Android 13+ dili kendisi eşitler.
     */
    fun ilkAcilisDili(sistemEtiketleri: List<String>): UygulamaDili =
        ilkDesteklenen(sistemEtiketleri) ?: UygulamaDili.TURKCE
}
