package com.vktx71.tefsirdefteri.ui

import com.vktx71.tefsirdefteri.kaynaklar.*
import com.vktx71.tefsirdefteri.uygulama.UygulamaDili
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/**
 * Arayüz dışından (çekirdek, taşıma, yerel kaynak) gelen ve Compose
 * dışında, eşzamanlı gerekli olan metinlerin arayüz dilindeki karşılığı.
 * Çekirdek hata iletileri Türkçe üretilir (komut satırı Türkçedir);
 * İngilizce ve Arapça arayüzde gösterilirken buradaki kalıplarla
 * string kaynaklarındaki çeviriye dönüştürülür. Kalıplar dil sağlayıcı
 * dil değişince [yukle] ile önceden okunur.
 */
object YerelMetinler {
    private class Kalip(val desen: Regex, val kaynak: StringResource)

    private val kaliplar = listOf(
        Kalip(Regex("^Depo dizini bulunamadı: (.+)\$"), Res.string.hc_depo_dizini_yok),
        Kalip(Regex("^Depo kökünde (\\S+) yok: (.+)\$"), Res.string.hc_kunye_yok),
        Kalip(Regex("^tefsir-kunye\\.json okunamadı: (.*)\$"), Res.string.hc_kunye_okunamadi),
        Kalip(Regex("^tefsir-kunye\\.json bir nesne olmalı\$"), Res.string.hc_kunye_nesne),
        Kalip(Regex("^tefsir-kunye\\.json içinde 'tefsirler' listesi boş\$"), Res.string.hc_kunye_liste_bos),
        Kalip(Regex("^tefsir-kunye\\.json tefsir (\\d+): 'dizin' ve 'ad' zorunlu\$"), Res.string.hc_kunye_dizin_ad),
        Kalip(Regex("^tefsir-kunye\\.json tefsir (\\d+): dizin depo içinde olmalı\$"), Res.string.hc_kunye_dizin_disari),
        Kalip(Regex("^tefsir-kunye\\.json: bilinmeyen kodlama '(.*)'\$"), Res.string.hc_kunye_kodlama),
        Kalip(Regex("^tefsir-kunye\\.json: geçersiz dosya_kalibi '(.*)'\$"), Res.string.hc_kunye_kalip),
        Kalip(Regex("^tefsir-kunye\\.json: dosya_kalibi depo içinde olmalı\$"), Res.string.hc_kunye_kalip_disari),
        Kalip(Regex("^Defter dosyası JSON olarak okunamadı\$"), Res.string.hc_defter_json),
        Kalip(Regex("^Defter dosyasının kökü nesne değil\$"), Res.string.hc_defter_kok),
        Kalip(Regex("^Klasör seçimi kaydedilemedi\$"), Res.string.hc_klasor_kaydedilemedi),
        Kalip(Regex("^Önceki taşımanın eski kopyası temizlenemedi \\((\\d+) dosya\\)\$"), Res.string.hc_onceki_temizlik),
        Kalip(Regex("^Yeni klasör eskisinin içinde ya da onu içeren bir klasör olamaz: (.+)\$"), Res.string.hc_klasor_ic_ice),
        Kalip(Regex("^Seçilen yol bir klasör değil: (.+)\$"), Res.string.hc_klasor_degil),
        Kalip(Regex("^Seçilen yerde birden çok tefsir-kunye\\.json var\$"), Res.string.hc_coklu_kunye),
        Kalip(Regex("^Seçilen yerde tefsir-kunye\\.json bulunamadı\$"), Res.string.hc_kunye_bulunamadi),
        Kalip(Regex("^ZIP içinde mutlak yol: (.+)\$"), Res.string.hc_zip_mutlak),
        Kalip(Regex("^ZIP içinde geçersiz yol: (.+)\$"), Res.string.hc_zip_gecersiz),
        Kalip(Regex("^ZIP içinde sürücülü yol: (.+)\$"), Res.string.hc_zip_surucu),
        Kalip(Regex("^Geçersiz hedef: (.+)\$"), Res.string.hc_gecersiz_hedef),
        Kalip(Regex("^Hedef klasör zaten var: (.+)\$"), Res.string.hc_hedef_var),
        Kalip(Regex("^tefsir-kunye\\.json içindeki '(.*)' klasörü depoda yok\$"), Res.string.hc_dizin_depoda_yok),
        Kalip(Regex("^Boş yol\$"), Res.string.hc_bos_yol),
        Kalip(Regex("^Klasör derinliği (\\d+) sınırını aşıyor: (.+)\$"), Res.string.hc_derinlik),
        Kalip(Regex("^Geçersiz dosya adı: (.+)\$"), Res.string.hc_dosya_adi),
        Kalip(Regex("^Girdi sayısı (\\d+) sınırını aşıyor\$"), Res.string.hc_girdi_sayisi),
        Kalip(Regex("^Dosya ile klasör çakışıyor: (.+)\$"), Res.string.hc_dosya_klasor),
        Kalip(Regex("^Aynı adlı iki dosya: (.+)\$"), Res.string.hc_ayni_dosya),
        Kalip(Regex("^Dosya (\\d+) MB sınırını aşıyor: (.+)\$"), Res.string.hc_dosya_mb),
        Kalip(Regex("^Depo (\\d+) MB sınırını aşıyor\$"), Res.string.hc_depo_mb),
        Kalip(Regex("^Önceki taşıma tamamlanmadı; önce onun temizliği bitmeli\$"), Res.string.hc_onceki_tasima),
        Kalip(Regex("^Depolama seçimi kaydedilemedi\$"), Res.string.hc_depolama_kaydedilemedi),
        Kalip(Regex("^Depolama seçimi kaydedilemedi; taşıma geri alındı\$"), Res.string.hc_depolama_geri_alindi),
        Kalip(Regex("^Hedefte aynı adlı dosya var: (.+)\$"), Res.string.hc_hedefte_ayni),
        Kalip(Regex("^Kopyalanamadı: (.*)\$"), Res.string.hc_kopyalanamadi),
        Kalip(Regex("^Hedef klasöre yazılamıyor: (.+)\$"), Res.string.hc_hedef_yazilamiyor),
        Kalip(Regex("^Yazma izni yok: (.+)\$"), Res.string.hc_yazma_izni_yok),
        Kalip(Regex("^Diskte yeterli yer yok\$"), Res.string.hc_disk_dolu),
        Kalip(Regex("^Dosya bulunamadı: (.+)\$"), Res.string.hc_dosya_bulunamadi),
        Kalip(Regex("^Klasör oluşturulamadı: (.+)\$"), Res.string.hc_klasor_olusturulamadi),
        Kalip(Regex("^Dosya işlemi başarısız oldu\$"), Res.string.hc_dosya_islemi),
        Kalip(Regex("^Kopya doğrulanamadı: (.+)\$"), Res.string.hc_kopya_dogrulanamadi),
        Kalip(Regex("^Taşıma sırasında dosya değişti: (.+)\$"), Res.string.hc_dosya_degisti),
        Kalip(Regex("^Defter bulunamadı: (.+)\$"), Res.string.hc_defter_bulunamadi),
        Kalip(Regex("^Defter dosyası çok büyük: (\\d+) bayt\$"), Res.string.hc_defter_buyuk),
        Kalip(Regex("^Defter okunamadı\$"), Res.string.hc_defter_okunamadi),
        Kalip(Regex("^Defter klasörü zaten var ve boş değil: (.+)\$"), Res.string.hc_defter_klasor_dolu),
        Kalip(Regex("^Defter başka bir yerde değiştirilmiş: (.+)\$"), Res.string.hc_defter_cakisma),
        Kalip(Regex("^Defter daha yeni bir sürümle yazılmış, salt okunur\$"), Res.string.hc_defter_salt_okunur),
        Kalip(Regex("^Defter kaydedilemedi\$"), Res.string.hc_defter_kaydedilemedi),
        Kalip(Regex("^Kaynaklar henüz hazır değil\$"), Res.string.hc_kaynaklar_hazir_degil),
        Kalip(Regex("^(.+) başka bir programda açık\\. Kapatıp yeniden deneyin\\.\$"), Res.string.hc_cikti_kilitli),
        Kalip(Regex("^Dışa aktarma dizini proje klasörünün dışını gösteriyor: (.+)\$"), Res.string.hc_disa_aktarma_disari),
    )

    /** Yüklü dil ve kalıpların o dildeki metni; Türkçede boştur (ileti olduğu gibi kalır). */
    private var sablonlar: Map<StringResource, String> = emptyMap()
    private var basliklar: Map<StringResource, String> = emptyMap()

    /** Dil değişince kalıp ve başlık metinlerini o dilde okur. */
    suspend fun yukle(dil: UygulamaDili) {
        basliklar = listOf(Res.string.ds_gorsel, Res.string.ds_kaynak_klasoru, Res.string.ds_kaynak_zip)
            .associateWith { runCatching { getString(it) }.getOrDefault("") }
        sablonlar = if (dil == UygulamaDili.TURKCE) emptyMap()
        else kaliplar.associate { it.kaynak to runCatching { getString(it.kaynak) }.getOrDefault("") }
    }

    /** Test ve önyükleme için: şablonları doğrudan verir. */
    internal fun sablonlariAyarla(s: Map<StringResource, String>) {
        sablonlar = s
    }

    /** Masaüstü dosya seçici başlığı; yüklenmemişse Türkçe yedek. */
    fun baslik(kaynak: StringResource, yedek: String): String = basliklar[kaynak]?.takeIf { it.isNotBlank() } ?: yedek

    val gorselSecBasligi: String get() = baslik(Res.string.ds_gorsel, "Görsel seçin")
    val kaynakKlasoruBasligi: String get() = baslik(Res.string.ds_kaynak_klasoru, "Kaynak klasörü seçin")
    val kaynakZipBasligi: String get() = baslik(Res.string.ds_kaynak_zip, "Kaynak ZIP dosyası seçin")

    /**
     * Çekirdekten gelen Türkçe iletiyi arayüz diline çevirir. Bilinen bir
     * kalıba uymuyorsa ya da arayüz Türkçeyse olduğu gibi döner. İç içe
     * ileti ("Kopyalanamadı: ...") parçası da çevrilir.
     */
    fun cevir(mesaj: String): String {
        if (sablonlar.isEmpty()) return mesaj
        for (k in kaliplar) {
            val m = k.desen.matchEntire(mesaj) ?: continue
            val sablon = sablonlar[k.kaynak]?.takeIf { it.isNotBlank() } ?: return mesaj
            val gruplar = m.groupValues.drop(1).map { if (it != mesaj) cevir(it) else it }
            return bicimle(sablon, gruplar)
        }
        return mesaj
    }

    /** %1$s, %2$s yer tutucularını doldurur. */
    internal fun bicimle(sablon: String, degerler: List<String>): String {
        var s = sablon
        degerler.forEachIndexed { i, d -> s = s.replace("%${i + 1}\$s", d).replace("%${i + 1}\$d", d) }
        return s
    }
}
