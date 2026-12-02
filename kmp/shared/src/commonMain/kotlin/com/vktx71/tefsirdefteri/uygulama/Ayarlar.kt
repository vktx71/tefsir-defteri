package com.vktx71.tefsirdefteri.uygulama

import com.vktx71.tefsirdefteri.cekirdek.DisaAktarmaBicimi
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.disaaktarma.PdfTema
import com.vktx71.tefsirdefteri.ui.tema.TemaSecimi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.IOException
import okio.Path

/** Okuma ekranında Arapça dışı metnin yazı tipi; Arapça her zaman Amiri ile gösterilir (SISTEM hariç). */
enum class OkumaYaziTipi { VARSAYILAN, TIRNAKLI, SISTEM }

/** Defterlerin tutulduğu yer. */
enum class DepolamaYeri { TELEFON, HAFIZA_KARTI }

/** Arayüz dili: Türkçe, İngilizce ve Arapça (sağdan sola). */
enum class UygulamaDili(val etiket: String) { TURKCE("tr"), INGILIZCE("en"), ARAPCA("ar") }

/**
 * Kalıcı uygulama ayarları. Bilinmeyen ya da bozuk değer okunursa
 * varsayılana düşülür; dosya hiç okunamazsa ayarların tamamı varsayılandır.
 */
@Serializable
data class UygulamaAyarlari(
    val tema: TemaSecimi = TemaSecimi.KOYU,
    val dinamikRenk: Boolean = true,
    val yuksekKontrast: Boolean = false,
    /** Okuma metninin gövde yazısına göre ölçeği. */
    val okumaOlcegi: Float = 1.15f,
    val okumaYaziTipi: OkumaYaziTipi = OkumaYaziTipi.VARSAYILAN,
    /** null: henüz seçilmedi, cihaza göre otomatik (hafıza kartı varsa o). */
    val depolamaYeri: DepolamaYeri? = null,
    val varsayilanBicimler: Set<DisaAktarmaBicimi> = setOf(DisaAktarmaBicimi.EPUB),
    val varsayilanGruplama: Gruplama = Gruplama.TEFSIRE_GORE,
    val pdfTema: PdfTema = PdfTema.ACIK,
    val dil: UygulamaDili = UygulamaDili.TURKCE,
    /** Kullanıcının sabitlediği tefsir kimlikleri; seçicide listenin en üstünde, sabitleme sırasıyla. */
    val sabitTefsirler: List<String> = emptyList(),
) {
    companion object {
        const val EN_KUCUK_OLCEK = 0.8f
        const val EN_BUYUK_OLCEK = 2.4f
        const val OLCEK_ADIMI = 0.1f
    }

    /** Ölçeği sınırlar içinde bir adım değiştirir; ondalık kayması yuvarlanarak giderilir. */
    fun olcekDegistir(yon: Int): UygulamaAyarlari {
        val yeni = ((okumaOlcegi + yon * OLCEK_ADIMI) * 10).let { kotlin.math.round(it) / 10 }
        return copy(okumaOlcegi = yeni.coerceIn(EN_KUCUK_OLCEK, EN_BUYUK_OLCEK))
    }

    /** Yüklenen değerlerin geçerli aralığa çekilmesi. */
    fun duzelt(): UygulamaAyarlari = copy(
        okumaOlcegi = okumaOlcegi.takeIf { !it.isNaN() }?.coerceIn(EN_KUCUK_OLCEK, EN_BUYUK_OLCEK) ?: 1.15f,
        varsayilanBicimler = varsayilanBicimler.ifEmpty { setOf(DisaAktarmaBicimi.EPUB) },
        sabitTefsirler = sabitTefsirler.filter { it.isNotBlank() }.distinct(),
    )

    /** Tefsir sabitlenmişse kaldırır, değilse sona ekler. */
    fun sabitlemeDegistir(kimlik: String): UygulamaAyarlari =
        copy(sabitTefsirler = if (kimlik in sabitTefsirler) sabitTefsirler - kimlik else sabitTefsirler + kimlik)
}

/** Ayarları tek JSON dosyasında tutar; yazma atomiktir. */
class AyarDeposu(private val fs: FileSystem, private val yol: Path) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; encodeDefaults = true; prettyPrint = true }

    fun oku(): UygulamaAyarlari = try {
        if (!fs.exists(yol)) UygulamaAyarlari()
        else json.decodeFromString(UygulamaAyarlari.serializer(), fs.read(yol) { readUtf8() }).duzelt()
    } catch (_: Exception) {
        UygulamaAyarlari()
    }

    /** Kaydedemezse false döner; ayar bellekte geçerli kalır. */
    fun yaz(ayarlar: UygulamaAyarlari): Boolean = try {
        yol.parent?.let { fs.createDirectories(it) }
        val gecici = (yol.parent ?: yol) / "${yol.name}.yaziliyor"
        fs.write(gecici) { writeUtf8(json.encodeToString(UygulamaAyarlari.serializer(), ayarlar)) }
        fs.atomicMove(gecici, yol)
        true
    } catch (_: IOException) {
        false
    }
}
