package com.vktx71.tefsirdefteri.kaynak

import com.vktx71.tefsirdefteri.cekirdek.OnbellekAnahtari
import com.vktx71.tefsirdefteri.cekirdek.YerelDepo
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath

/** Yerel kaynak eklenirken ya da okunurken kullanıcıya söylenecek hata. */
class YerelKaynakHatasi(mesaj: String) : Exception(mesaj)

/** Kayıtlı yerel depoların çözümlenmiş hali. */
data class YerelKaynakYuklemesi(
    val kaynaklar: Map<String, KaynakTanimi>,
    val tefsirler: Map<String, TefsirTanimi>,
    val uyarilar: List<String>,
)

/**
 * Yerel kaynaklar: kullanıcının kendi diskindeki tefsir depoları;
 * masaüstü src/core/local_sources.py birebir. Depo düzeni:
 *
 *   <depo>/tefsir-kunye.json
 *   <depo>/<tefsir_dizin>/<sure 3 hane>/<ayet 3 hane>.htm
 *
 * Kayıtlı depolar [ayarKlasoru] içindeki yerel-kaynaklar.json
 * dosyasında ({"100": {"base_path": "..."}}) tutulur; kimlikler 100'den
 * başlar, silinen kimlik bir daha verilmez. Depoya hiçbir şey yazılmaz.
 */
class YerelKaynaklar(private val fs: FileSystem, private val ayarKlasoru: Path) {
    companion object {
        const val KUNYE_DOSYASI = "tefsir-kunye.json"
        const val KAYIT_DOSYASI = "yerel-kaynaklar.json"
        const val EMEKLI_KIMLIK_DOSYASI = "yerel-kaynak-kullanilmis-kimlikler.json"
        const val ILK_YEREL_KIMLIK = 100
        const val VARSAYILAN_DOSYA_KALIBI = "{tefsir_dizin}/{sure_no:03d}/{ayet_no:03d}.htm"

        private val json = Json { prettyPrint = true; prettyPrintIndent = "  " }
    }

    private val kayitYolu: Path get() = ayarKlasoru / KAYIT_DOSYASI
    private val emekliYolu: Path get() = ayarKlasoru / EMEKLI_KIMLIK_DOSYASI

    private fun jsonOku(yol: Path): JsonElement? = try {
        if (!fs.exists(yol)) null else Json.parseToJsonElement(fs.read(yol) { readUtf8() })
    } catch (_: Exception) {
        null
    }

    private fun jsonYaz(yol: Path, veri: JsonElement) {
        fs.createDirectories(yol.parent!!)
        val gecici = yol.parent!! / (yol.name + ".yaziliyor")
        fs.write(gecici) { writeUtf8(json.encodeToString(JsonElement.serializer(), veri)) }
        fs.atomicMove(gecici, yol)
    }

    /** Kayıtlı depolar: kimlik -> klasör. */
    fun kayitlar(): Map<String, Path> {
        val veri = jsonOku(kayitYolu) as? JsonObject ?: return emptyMap()
        return veri.mapNotNull { (k, v) ->
            val yol = ((v as? JsonObject)?.get("base_path") as? JsonPrimitive)?.contentOrNull
            if (yol.isNullOrBlank()) null else k to yol.toPath()
        }.toMap()
    }

    private fun kayitlariYaz(kayit: Map<String, Path>) = jsonYaz(kayitYolu, buildJsonObject {
        for ((k, v) in kayit) put(k, buildJsonObject { put("base_path", v.toString()) })
    })

    private fun emekliKimlikler(): Set<String> =
        (jsonOku(emekliYolu) as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content?.takeIf { s -> s.all(Char::isDigit) && s.isNotEmpty() } }?.toSet()
            .orEmpty()

    private fun emekliyeAyir(kimlik: String) {
        val hepsi = (emekliKimlikler() + kimlik).sorted()
        jsonYaz(emekliYolu, buildJsonArray { hepsi.forEach { add(JsonPrimitive(it)) } })
    }

    private fun goreliGuvenliMi(yol: String): Boolean {
        if (yol.startsWith("/") || yol.startsWith("\\")) return false
        val parcalar = yol.split('/', '\\')
        return ".." !in parcalar
    }

    /** Depo kökündeki künyeyi okur ve doğrular. */
    fun kunyeOku(depo: Path): JsonObject {
        if (fs.metadataOrNull(depo)?.isDirectory != true) throw YerelKaynakHatasi("Depo dizini bulunamadı: $depo")
        val kunyeYolu = depo / KUNYE_DOSYASI
        if (fs.metadataOrNull(kunyeYolu)?.isRegularFile != true) throw YerelKaynakHatasi("Depo kökünde $KUNYE_DOSYASI yok: $depo")
        val veri = try {
            Json.parseToJsonElement(fs.read(kunyeYolu) { readUtf8() })
        } catch (e: Exception) {
            throw YerelKaynakHatasi("$KUNYE_DOSYASI okunamadı: ${e.message}")
        }
        if (veri !is JsonObject) throw YerelKaynakHatasi("$KUNYE_DOSYASI bir nesne olmalı")
        val tefsirler = veri["tefsirler"] as? JsonArray
        if (tefsirler.isNullOrEmpty()) throw YerelKaynakHatasi("$KUNYE_DOSYASI içinde 'tefsirler' listesi boş")
        for ((i, t) in tefsirler.withIndex()) {
            val o = t as? JsonObject
            val dizin = o?.metin("dizin")
            if (o == null || dizin.isNullOrEmpty() || o.metin("ad").isNullOrEmpty()) {
                throw YerelKaynakHatasi("$KUNYE_DOSYASI tefsir ${i + 1}: 'dizin' ve 'ad' zorunlu")
            }
            if (!goreliGuvenliMi(dizin) || ':' in dizin) {
                throw YerelKaynakHatasi("$KUNYE_DOSYASI tefsir ${i + 1}: dizin depo içinde olmalı")
            }
        }
        veri.metin("kodlama")?.let {
            if (!Kodlama.destekleniyor(it)) throw YerelKaynakHatasi("$KUNYE_DOSYASI: bilinmeyen kodlama '$it'")
        }
        veri.metin("dosya_kalibi")?.let { kalip ->
            val ornek = try {
                Sablon.doldur(kalip, mapOf("tefsir_dizin" to "t", "sure_no" to 1, "ayet_no" to 1))
            } catch (_: Exception) {
                throw YerelKaynakHatasi("$KUNYE_DOSYASI: geçersiz dosya_kalibi '$kalip'")
            }
            if (!goreliGuvenliMi(ornek)) throw YerelKaynakHatasi("$KUNYE_DOSYASI: dosya_kalibi depo içinde olmalı")
        }
        return veri
    }

    /** Künyeden kaynak ve tefsir tanımları. Tefsir kimlikleri "<kaynak>-<sıra 3 hane>". */
    fun tanimlariKur(kimlik: String, depo: Path, kunye: JsonObject): Pair<KaynakTanimi, Map<String, TefsirTanimi>> {
        val dil = kunye.metin("dil")?.ifEmpty { null } ?: "tr"
        val ham = buildJsonObject {
            put("id", kimlik)
            put("name", kunye.metin("kaynak_adi")?.ifEmpty { null } ?: "Yerel Kitaplık (${depo.name})")
            put("source_type", KaynakTuru.YEREL.jsonDegeri)
            put("base_path", depo.toString())
            put("path_pattern", kunye.metin("dosya_kalibi")?.ifEmpty { null } ?: VARSAYILAN_DOSYA_KALIBI)
            put("language", dil)
            put("encoding", kunye.metin("kodlama")?.ifEmpty { null } ?: "utf-8")
            put("request_delay", buildJsonArray { add(JsonPrimitive(0)); add(JsonPrimitive(0)) })
            put("enabled", true)
            put("cross_ref_keyword", if (kunye.containsKey("capraz_atif")) kunye.metin("capraz_atif") ?: "" else "bkz:")
        }
        val kaynak = KaynakKatalogu.kaynakCoz(kimlik, ham)
        val tefsirler = LinkedHashMap<String, TefsirTanimi>()
        (kunye["tefsirler"] as? JsonArray).orEmpty().forEachIndexed { i, e ->
            val t = e as? JsonObject ?: return@forEachIndexed
            val tid = "$kimlik-${(i + 1).toString().padStart(3, '0')}"
            tefsirler[tid] = TefsirTanimi(
                kimlik = tid,
                kaynak = kimlik,
                kaynakTefsirKimligi = t.metin("dizin").orEmpty(),
                ad = t.metin("ad").orEmpty(),
                yazar = t.metin("yazar").orEmpty(),
                itikad = t.metin("itikad").orEmpty(),
                amel = t.metin("amel").orEmpty(),
                dil = t.metin("dil")?.ifEmpty { null } ?: dil,
                tam = (t["tam"] as? JsonPrimitive)?.booleanOrNull ?: true,
            )
        }
        return kaynak to tefsirler
    }

    private fun sonrakiKimlik(kayit: Map<String, Path>, kaynaklar: Collection<String>): String {
        val kullanilan = (kayit.keys + kaynaklar + emekliKimlikler()).mapNotNull { it.toIntOrNull() }.toSet()
        var aday = ILK_YEREL_KIMLIK
        while (aday in kullanilan) aday++
        return aday.toString().padStart(3, '0')
    }

    private fun kanonik(yol: Path): Path = try {
        fs.canonicalize(yol)
    } catch (_: IOException) {
        yol.normalized()
    }

    /** Depoyu kayda ekler; aynı klasör ikinci kez eklenmez, var olan kimlik döner. */
    fun ekle(depo: Path, mevcutKaynaklar: Collection<String> = emptyList()): Pair<String, JsonObject> {
        val yol = kanonik(depo)
        val kunye = kunyeOku(yol)
        val kayit = kayitlar()
        kayit.entries.firstOrNull { kanonik(it.value) == yol }?.let { return it.key to kunye }
        val kimlik = sonrakiKimlik(kayit, mevcutKaynaklar)
        kayitlariYaz(kayit + (kimlik to yol))
        return kimlik to kunye
    }

    /** Depoyu kayıttan çıkarır; dosyalara dokunulmaz, kimlik emekliye ayrılır. */
    fun sil(kimlik: String): Boolean {
        val kayit = kayitlar()
        if (kimlik !in kayit) return false
        kayitlariYaz(kayit - kimlik)
        emekliyeAyir(kimlik)
        return true
    }

    /** Kayıtlı tüm depoları tanımlara çevirir; erişilemeyen depo devre dışı listelenir. */
    fun yukle(): YerelKaynakYuklemesi {
        val kaynaklar = LinkedHashMap<String, KaynakTanimi>()
        val tefsirler = LinkedHashMap<String, TefsirTanimi>()
        val uyarilar = mutableListOf<String>()
        for ((kimlik, depo) in kayitlar().toSortedMap()) {
            try {
                val (k, t) = tanimlariKur(kimlik, depo, kunyeOku(depo))
                kaynaklar[kimlik] = k
                tefsirler += t
            } catch (e: YerelKaynakHatasi) {
                uyarilar += "Yerel kaynak $kimlik: ${e.message}"
                kaynaklar[kimlik] = KaynakTanimi(
                    kimlik = kimlik,
                    ad = "Yerel Kitaplık (${depo.name}) - erişilemiyor",
                    dil = "tr",
                    tur = KaynakTuru.YEREL,
                    kodlama = "utf-8",
                    beklemeAraligi = 0.0 to 0.0,
                    etkin = false,
                    yonlendirmeKelimesi = "bkz:",
                    yerelKlasor = depo.toString(),
                    yerelDosyaKalibi = VARSAYILAN_DOSYA_KALIBI,
                    hata = e.message,
                )
            }
        }
        return YerelKaynakYuklemesi(kaynaklar, tefsirler, uyarilar)
    }

    /** Paketle gelen katalogu yerel depolarla birleştirir (masaüstü load_all_configs). */
    fun katalogaEkle(katalog: KaynakKatalogu): Pair<KaynakKatalogu, List<String>> {
        val y = yukle()
        return katalog.birlestir(y.kaynaklar, y.tefsirler) to y.uyarilar
    }

    private fun JsonObject.metin(a: String): String? = (this[a] as? JsonPrimitive)?.contentOrNull
}

/**
 * Katalogdaki yerel kaynakları önbellek yöneticisine tanıtır; dosya yolu
 * kalıptan çözülür ve depo dışına çıkan yol reddedilir.
 */
class KatalogYerelDepo(private val kaynaklar: () -> Map<String, KaynakTanimi>) : YerelDepo {
    override fun yerelMi(kaynak: String): Boolean = kaynaklar()[kaynak]?.let { it.yerelMi && !it.yerelKlasor.isNullOrBlank() } == true

    override fun dosya(a: OnbellekAnahtari): Path? {
        val k = kaynaklar()[a.kaynak] ?: return null
        val kok = k.yerelKlasor?.toPath()?.normalized() ?: return null
        val goreli = try {
            Sablon.doldur(k.yerelDosyaKalibi ?: YerelKaynaklar.VARSAYILAN_DOSYA_KALIBI,
                mapOf("tefsir_dizin" to a.tefsir, "sure_no" to a.ayet.sure, "ayet_no" to a.ayet.ayet))
        } catch (_: Exception) {
            return null
        }
        val yol = kok.resolve(goreli, normalize = true)
        // Kalıp ya da künye depo dışına çıkamaz
        val ks = kok.segments
        if (yol.root != kok.root || yol.segments.size <= ks.size || yol.segments.subList(0, ks.size) != ks) return null
        return yol
    }

    override fun coz(kaynak: String, bayt: ByteArray): String =
        Kodlama.coz(bayt, kaynaklar()[kaynak]?.kodlama ?: Kodlama.UTF8)
}
