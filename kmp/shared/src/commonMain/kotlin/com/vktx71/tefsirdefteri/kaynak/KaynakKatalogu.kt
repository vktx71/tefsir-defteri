package com.vktx71.tefsirdefteri.kaynak

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

/** Kaynağın indirme biçimi; masaüstü kaynaklar.json "source_type". */
enum class KaynakTuru(val jsonDegeri: String) {
    HTML("html"),
    JSON_API("json_api"),
    DIYANET("diyanet"),
    SAYFA("page_based"),
    SURE("sure_based"),
    BOLUMLU_JSON("section_json"),
    YEREL("local");

    companion object {
        fun jsondan(deger: String?): KaynakTuru = entries.firstOrNull { it.jsonDegeri == deger } ?: HTML
    }
}

/**
 * Tek kaynak (site) tanımı; masaüstü config/kaynaklar.json kaydının
 * birebir karşılığı. Alan adları Türkçedir, [ham] JSON'un kendisidir.
 */
data class KaynakTanimi(
    val kimlik: String,
    val ad: String,
    val dil: String,
    val tur: KaynakTuru = KaynakTuru.HTML,
    val adresKalibi: String? = null,
    val adresSablonu: String? = null,
    val sayfaAdresKalibi: String? = null,
    val sureAdresIstisnalari: Map<String, String> = emptyMap(),
    val kitapAdlari: Map<String, String> = emptyMap(),
    val kodlama: String? = null,
    val icerikSecici: String? = null,
    val iframeGerekli: Boolean = false,
    val iframeAdi: String? = null,
    /** iframe içeriğinin çekilebileceği ek alan adları ("iframe_allowed_hosts"). */
    val iframeEkAdlari: List<String> = emptyList(),
    val jsonIcerikYolu: String? = null,
    val jsonAyetYolu: String? = null,
    val sayfali: Boolean = false,
    val ayeteBol: Boolean = false,
    val ayetBaslikDeseni: String? = null,
    val bulunamadiIsaretleri: List<String> = emptyList(),
    val icerikTemizleyici: String? = null,
    val seciciYoksaBulunamadi: Boolean = false,
    val yalnizMealBostur: Boolean = false,
    val sslDogrula: Boolean = true,
    val beklemeAraligi: Pair<Double, Double> = 2.25 to 5.25,
    val etkin: Boolean = true,
    val yonlendirmeKelimesi: String = "",
    // Yerel kaynak alanları
    val yerelKlasor: String? = null,
    val yerelDosyaKalibi: String? = null,
    val hata: String? = null,
    val ham: JsonObject = JsonObject(emptyMap()),
) {
    val yerelMi: Boolean get() = tur == KaynakTuru.YEREL

    /** Altafsir sayfa düzeni (005 ve 010) aynı temizliği ister. */
    val altafsirTemizligi: Boolean get() = icerikTemizleyici == "altafsir" || kimlik == "005"
}

/** Tek tefsir (eser); masaüstü config/tefsirler.json kaydı. */
data class TefsirTanimi(
    val kimlik: String,
    val kaynak: String,
    val kaynakTefsirKimligi: String,
    val ad: String,
    val yazar: String = "",
    val itikad: String = "",
    val amel: String = "",
    val dil: String = "",
    val tam: Boolean = true,
    /** Katalogdaki açıklama notu (Python "note"); yoksa boş. */
    val not: String = "",
) {
    /** Mezhep bilgisi var mı; bilinmeyen ya da tartışmalı olanlarda iki alan da boştur. */
    val mezhepVar: Boolean get() = itikad.isNotBlank() || amel.isNotBlank()

    /** İtikadı Ehl-i Sünnet çizgisinde değilse etikette açıkça belirtilir (masaüstü mezhep_label). */
    val ehliSunnetDisi: Boolean get() = itikad.isNotBlank() && itikad.trim() !in EHLI_SUNNET_ITIKAD

    companion object {
        /** Masaüstü text_utils.EHLI_SUNNET_ITIKAD ile aynı. */
        val EHLI_SUNNET_ITIKAD = setOf("Maturidi", "Eş'ari", "Eseri", "Ehl-i Sünnet")
    }
}

/**
 * Kaynak ve tefsir kataloğu. Paketle gelen tanımlar masaüstüyle aynı
 * JSON dosyalarından okunur (kimlikler, dil etiketleri birebir aynı);
 * yerel kaynaklar [birlestir] ile eklenir.
 */
data class KaynakKatalogu(
    val kaynaklar: Map<String, KaynakTanimi>,
    val tefsirler: Map<String, TefsirTanimi>,
) {
    fun kaynak(kimlik: String): KaynakTanimi? = kaynaklar[kimlik]
    fun tefsir(kimlik: String): TefsirTanimi? = tefsirler[kimlik]

    /** Tefsirin bağlı olduğu kaynak. */
    fun tefsirKaynagi(tefsirKimligi: String): KaynakTanimi? = tefsirler[tefsirKimligi]?.let { kaynaklar[it.kaynak] }

    /** Katalogdaki diller, sıralı. */
    fun diller(): List<String> = tefsirler.values.map { it.dil }.filter { it.isNotBlank() }.distinct().sorted()

    /** Dile göre tefsirler; boş dil tümü demektir. Devre dışı kaynakların eserleri listelenmez. */
    fun tefsirleriListele(dil: String? = null): List<TefsirTanimi> =
        tefsirler.values.filter { t ->
            (dil.isNullOrBlank() || t.dil == dil) && kaynaklar[t.kaynak]?.etkin == true
        }

    fun birlestir(ekKaynaklar: Map<String, KaynakTanimi>, ekTefsirler: Map<String, TefsirTanimi>): KaynakKatalogu =
        KaynakKatalogu(kaynaklar + ekKaynaklar, tefsirler + ekTefsirler)

    /** Kaynağın tüm eserleriyle birlikte çıkarılması (yerel kaynak silme). */
    fun kaynagiCikar(kimlik: String): KaynakKatalogu =
        KaynakKatalogu(kaynaklar - kimlik, tefsirler.filterValues { it.kaynak != kimlik })

    companion object {
        private val json = Json { ignoreUnknownKeys = true; isLenient = false }

        /** kaynaklar.json ve tefsirler.json metinlerinden katalog. */
        fun coz(kaynaklarJson: String, tefsirlerJson: String): KaynakKatalogu {
            val k = json.parseToJsonElement(kaynaklarJson).jsonObject
            val t = json.parseToJsonElement(tefsirlerJson).jsonObject
            val kaynaklar = k.mapNotNull { (id, e) -> (e as? JsonObject)?.let { id to kaynakCoz(id, it) } }.toMap()
            val tefsirler = t.mapNotNull { (id, e) -> (e as? JsonObject)?.let { id to tefsirCoz(id, it) } }.toMap()
            return KaynakKatalogu(kaynaklar, tefsirler)
        }

        fun kaynakCoz(id: String, o: JsonObject): KaynakTanimi {
            val bekleme = (o["request_delay"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.doubleOrNull }
            return KaynakTanimi(
                kimlik = o.metin("id") ?: id,
                ad = o.metin("name") ?: id,
                dil = o.metin("language") ?: "",
                tur = KaynakTuru.jsondan(o.metin("source_type")),
                adresKalibi = o.metin("url_pattern"),
                adresSablonu = o.metin("url_template"),
                sayfaAdresKalibi = o.metin("page_url_pattern"),
                sureAdresIstisnalari = o.sozluk("surah_url_overrides"),
                kitapAdlari = o.sozluk("book_slugs"),
                kodlama = o.metin("encoding"),
                icerikSecici = o.metin("content_selector"),
                iframeGerekli = o.mantik("requires_iframe_extraction") ?: false,
                iframeAdi = o.metin("iframe_name"),
                iframeEkAdlari = (o["iframe_allowed_hosts"] as? JsonArray)
                    ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase()?.takeIf { a -> a.isNotEmpty() } }.orEmpty(),
                jsonIcerikYolu = o.metin("json_content_path"),
                jsonAyetYolu = o.metin("json_verses_path"),
                sayfali = o.mantik("paginated") ?: false,
                ayeteBol = o.mantik("split_by_ayah") ?: false,
                ayetBaslikDeseni = o.metin("ayah_heading_pattern"),
                bulunamadiIsaretleri = (o["not_found_markers"] as? JsonArray)
                    ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty(),
                icerikTemizleyici = o.metin("content_cleaner"),
                seciciYoksaBulunamadi = o.mantik("missing_selector_is_not_found") ?: false,
                yalnizMealBostur = o.mantik("meal_only_is_empty") ?: false,
                sslDogrula = o.mantik("verify_ssl") ?: true,
                beklemeAraligi = if (bekleme != null && bekleme.size >= 2) bekleme[0] to bekleme[1] else 2.25 to 5.25,
                etkin = o.mantik("enabled") ?: true,
                yonlendirmeKelimesi = o.metin("cross_ref_keyword") ?: "",
                yerelKlasor = o.metin("base_path"),
                yerelDosyaKalibi = o.metin("path_pattern"),
                hata = o.metin("error"),
                ham = o,
            )
        }

        fun tefsirCoz(id: String, o: JsonObject): TefsirTanimi = TefsirTanimi(
            kimlik = o.metin("id") ?: id,
            kaynak = o.metin("source_id") ?: id.substringBefore('-'),
            kaynakTefsirKimligi = o.metin("source_tefsir_id") ?: id.substringAfter('-'),
            ad = o.metin("name") ?: id,
            yazar = o.metin("author") ?: "",
            itikad = o.metin("itikad") ?: "",
            amel = o.metin("amel") ?: "",
            dil = o.metin("language") ?: "",
            tam = o.mantik("complete") ?: true,
            not = o.metin("note") ?: "",
        )

        private fun JsonObject.metin(a: String): String? = (this[a] as? JsonPrimitive)?.takeIf { it.isString || it.intOrNull != null }?.content
        private fun JsonObject.mantik(a: String): Boolean? = (this[a] as? JsonPrimitive)?.booleanOrNull
        private fun JsonObject.sozluk(a: String): Map<String, String> =
            (this[a] as? JsonObject)?.mapNotNull { (k, v: JsonElement) -> (v as? JsonPrimitive)?.contentOrNull?.let { k to it } }?.toMap().orEmpty()
    }
}
