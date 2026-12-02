package com.vktx71.tefsirdefteri.kaynak

/** Platform istisnasının kaba sınıfı; platform kodu belirler. */
enum class HamAgIstisnasi {
    AD_COZULEMEDI,
    BAGLANTI_KURULAMADI,
    BAGLANTI_REDDEDILDI,
    SSL,
    SIFRESIZ_ENGELLI,
    DIGER,
}

/**
 * Ham istisnayı [AgHatasi]'na çevirir. "İnternet bağlantısı yok" yalnız
 * cihaz gerçekten çevrimdışıysa ([internetVar] false) seçilir; bağlantı
 * durumu bilinmiyorsa ([internetVar] null) ad çözülememesi de çevrimdışı
 * sayılır, çünkü masaüstünde en olası sebep budur.
 */
object AgHataCevirici {
    fun cevir(e: Throwable, ham: HamAgIstisnasi, internetVar: Boolean?): AgHatasi {
        val ayrinti = (e.message ?: "").trim()
        if (internetVar == false) return AgHatasi("İnternet bağlantısı yok", e, AgHatasiTuru.BAGLANTI_YOK)
        return when (ham) {
            HamAgIstisnasi.AD_COZULEMEDI ->
                if (internetVar == null) AgHatasi(ayrinti.ifEmpty { "Sunucu adı çözülemedi" }, e, AgHatasiTuru.BAGLANTI_YOK)
                else AgHatasi(ayrinti.ifEmpty { "Sunucu adı çözülemedi" }, e, AgHatasiTuru.SUNUCUYA_ULASILAMADI)
            HamAgIstisnasi.BAGLANTI_KURULAMADI ->
                AgHatasi(ayrinti.ifEmpty { "Sunucuya bağlanılamadı" }, e, AgHatasiTuru.SUNUCUYA_ULASILAMADI)
            HamAgIstisnasi.BAGLANTI_REDDEDILDI ->
                AgHatasi("Sunucu bağlantıyı reddetti" + ek(ayrinti), e, AgHatasiTuru.SUNUCUYA_ULASILAMADI)
            HamAgIstisnasi.SSL ->
                AgHatasi(ayrinti.ifEmpty { "SSL el sıkışması başarısız" }, e, AgHatasiTuru.GUVENLI_BAGLANTI)
            HamAgIstisnasi.SIFRESIZ_ENGELLI ->
                AgHatasi("Şifresiz (http) bağlantıya izin verilmedi" + ek(ayrinti), e, AgHatasiTuru.DIGER)
            HamAgIstisnasi.DIGER ->
                AgHatasi(ayrinti.ifEmpty { "Bağlantı hatası" }, e, AgHatasiTuru.DIGER)
        }
    }

    private fun ek(s: String) = if (s.isEmpty()) "" else ": $s"
}
