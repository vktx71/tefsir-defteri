package com.vktx71.tefsirdefteri.uygulama

import com.vktx71.tefsirdefteri.cekirdek.DisaAktarmaBicimi
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.disaaktarma.PdfTema
import com.vktx71.tefsirdefteri.ui.tema.TemaSecimi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.IOException
import okio.Path
import kotlin.random.Random

/** Okuma ekranında Arapça dışı metnin yazı tipi; Arapça her zaman Amiri ile gösterilir (SISTEM hariç). */
enum class OkumaYaziTipi { VARSAYILAN, TIRNAKLI, SISTEM }

/** Defterlerin tutulduğu yer. */
enum class DepolamaYeri { TELEFON, HAFIZA_KARTI }

/** Arayüz dili: Türkçe, İngilizce ve Arapça (sağdan sola). */
enum class UygulamaDili(val etiket: String) { TURKCE("tr"), INGILIZCE("en"), ARAPCA("ar") }

/**
 * Masaüstü penceresinin son serbest (büyütülmemiş) konumu ve boyutu, dp
 * (AWT mantıksal piksel) olarak; [buyutulmus] son açılışta pencere büyütülmüş
 * müydü. Geri yüklenirken o anki ekran sınırlarına uydurulur.
 */
@Serializable
data class PencereKaydi(
    val x: Int,
    val y: Int,
    val genislik: Int,
    val yukseklik: Int,
    val buyutulmus: Boolean = false,
)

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
    /**
     * Arayüz dili sistemden mi gelir ("Sistem dili" seçeneği). Doğruysa
     * [dil] her açılışta sistem dillerinden yeniden bulunur; elle dil
     * seçilince yanlış olur.
     */
    val dilSistemden: Boolean = false,
    /** Kullanıcının sabitlediği tefsir kimlikleri; seçicide listenin en üstünde, sabitleme sırasıyla. */
    val sabitTefsirler: List<String> = emptyList(),
    /** Masaüstü pencere durumu; mobilde kullanılmaz. */
    val pencere: PencereKaydi? = null,
    /**
     * Masaüstü: kullanıcının seçtiği defter klasörü (defterler doğrudan
     * altında durur; Python'un "Tefsir Defteri Projeleri" klasörü de
     * seçilebilir). null ise platformun varsayılanı.
     */
    val defterKlasoru: String? = null,
    /** Masaüstü: kullanıcının seçtiği önbellek klasörü (Python ile aynı düzen); null ise varsayılan. */
    val onbellekKlasoru: String? = null,
    /** Defter klasörü dışından açılmış defter dosyaları (.tdp), son açılan önde. */
    val disDefterler: List<String> = emptyList(),
    /** Açılışta yeni sürüm denetlenir (Python `check_updates`). */
    val guncellemeleriDenetle: Boolean = true,
    /**
     * Uygulama genelinde kaynak başına yönlendirme arama kelimeleri (Python
     * `crossref_keywords`). Yalnız katalog varsayılanından farklı olanlar
     * tutulur; boş metin "taranmaz" demektir. Öncelik: defter > bu > katalog.
     */
    val yonlendirmeKelimeleri: Map<String, String> = emptyMap(),
    /** Android: indirilen tefsir önbelleğinin durduğu yer (null: telefon). Depolama taşımasıyla değişir. */
    val onbellekYeri: DepolamaYeri? = null,
    /** Android: yerel kaynak kopyalarının durduğu yer (null: telefon). Depolama taşımasıyla değişir. */
    val yerelKaynakYeri: DepolamaYeri? = null,
    /** Defterin (.tdp yolu) son açılma zamanı, epoch ms (Python recent_projects `last_opened`). */
    val sonAcilmalar: Map<String, Long> = emptyMap(),
    /** Karşılama listesinden kaldırılmış (dosyası silinmemiş) defterler; yeniden açılınca listeye döner. */
    val gizlenenDefterler: List<String> = emptyList(),
) {
    companion object {
        const val EN_KUCUK_OLCEK = 0.8f
        const val EN_BUYUK_OLCEK = 2.4f
        const val OLCEK_ADIMI = 0.1f
        const val EN_COK_DIS_DEFTER = 30
        const val EN_COK_SON_ACILMA = 200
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
        pencere = pencere?.takeIf { it.genislik > 0 && it.yukseklik > 0 },
        defterKlasoru = defterKlasoru?.takeIf { it.isNotBlank() },
        onbellekKlasoru = onbellekKlasoru?.takeIf { it.isNotBlank() },
        disDefterler = disDefterler.filter { it.isNotBlank() }.distinct().take(EN_COK_DIS_DEFTER),
        yonlendirmeKelimeleri = yonlendirmeKelimeleri.filterKeys { it.isNotBlank() }.mapValues { it.value.trim() },
        sonAcilmalar = sonAcilmalar.filterKeys { it.isNotBlank() }.entries.sortedByDescending { it.value }
            .take(EN_COK_SON_ACILMA).associate { it.key to it.value },
        gizlenenDefterler = gizlenenDefterler.filter { it.isNotBlank() }.distinct(),
    )

    /** Defter açıldı: son açılma zamanı yazılır, listeden gizlenmişse geri gelir. */
    fun defterAcildi(yol: String, ms: Long): UygulamaAyarlari = copy(
        sonAcilmalar = (mapOf(yol to ms) + (sonAcilmalar - yol)).entries.take(EN_COK_SON_ACILMA).associate { it.key to it.value },
        gizlenenDefterler = gizlenenDefterler - yol,
    )

    /**
     * Kaynağın uygulama geneli arama kelimesini ayarlar. Katalog
     * varsayılanına eşit ya da null değer kaydı siler ki katalog
     * güncellenince o izlensin (Python settings_dialog davranışı).
     */
    fun yonlendirmeKelimesiAyarla(kaynak: String, kelime: String?, katalogVarsayilani: String): UygulamaAyarlari {
        val temiz = kelime?.trim()
        return copy(
            yonlendirmeKelimeleri = if (temiz == null || temiz == katalogVarsayilani.trim()) yonlendirmeKelimeleri - kaynak
            else yonlendirmeKelimeleri + (kaynak to temiz),
        )
    }

    /** Tefsir sabitlenmişse kaldırır, değilse sona ekler. */
    fun sabitlemeDegistir(kimlik: String): UygulamaAyarlari =
        copy(sabitTefsirler = if (kimlik in sabitTefsirler) sabitTefsirler - kimlik else sabitTefsirler + kimlik)
}

/**
 * Ayarları tek JSON dosyasında tutar. Yazma atomiktir: içerik yazıcıya
 * özgü geçici dosyaya yazılır, geri okunup çözümlenerek doğrulanır ve
 * ancak ondan sonra asıl dosyanın yerine taşınır. Eşzamanlı yazımların
 * sırası çağıranın işidir ([UygulamaKapsayici] tek yazıcıyla sıralar).
 */
class AyarDeposu(private val fs: FileSystem, private val yol: Path) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; encodeDefaults = true; prettyPrint = true }

    fun oku(): UygulamaAyarlari = try {
        if (!fs.exists(yol)) UygulamaAyarlari()
        else json.decodeFromString(UygulamaAyarlari.serializer(), fs.read(yol) { readUtf8() }).duzelt()
    } catch (_: Exception) {
        UygulamaAyarlari()
    }

    /** Kaydedemezse false döner; ayar bellekte geçerli kalır. */
    fun yaz(ayarlar: UygulamaAyarlari): Boolean {
        val klasor = yol.parent ?: return false
        val gecici = klasor / "${yol.name}.${Random.nextLong().toULong().toString(16)}.yaziliyor"
        return try {
            // Başka bir iş (kaynak kataloğu) klasörü aynı anda oluşturabilir; var olması yeterli
            try {
                fs.createDirectories(klasor)
            } catch (e: IOException) {
                if (fs.metadataOrNull(klasor)?.isDirectory != true) throw e
            }
            val metin = json.encodeToString(UygulamaAyarlari.serializer(), ayarlar)
            fs.write(gecici) { writeUtf8(metin) }
            // Geri okunan içerik aynı ayarlara çözülmüyorsa asıl dosyaya dokunulmaz
            val okunan = json.decodeFromString(UygulamaAyarlari.serializer(), fs.read(gecici) { readUtf8() })
            if (okunan != ayarlar) return false
            fs.atomicMove(gecici, yol)
            true
        } catch (_: IOException) {
            false
        } catch (_: SerializationException) {
            false
        } finally {
            runCatching { fs.delete(gecici, mustExist = false) }
        }
    }
}
