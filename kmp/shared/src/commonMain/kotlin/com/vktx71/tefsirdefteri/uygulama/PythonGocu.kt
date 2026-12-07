package com.vktx71.tefsirdefteri.uygulama

import com.vktx71.tefsirdefteri.disaaktarma.PdfTema
import com.vktx71.tefsirdefteri.kaynak.YerelKaynaklar
import com.vktx71.tefsirdefteri.ui.tema.TemaSecimi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

/**
 * Python sürümünden ilk açılışta ayar göçü (masaüstü ve komut satırı).
 * Python ayarları `settings.json`, son projeleri `recent_projects.json`,
 * yerel kaynakları `yerel-kaynaklar.json` içinde tutar
 * (`~/.config/tefsir-defteri`, Windows'ta `%APPDATA%\tefsir-defteri`).
 *
 * Göç yalnız KMP ayar dosyası hiç yokken bir kez çalışır; Python
 * dosyalarına dokunulmaz. Alınanlar: tema, güncelleme denetimi, PDF
 * teması, önbellek klasörü, proje klasörü (içinde defter varsa), sabit
 * tefsirler, yönlendirme kelimeleri, pencere konumu, son projeler (dış
 * defter olarak, açılma zamanlarıyla), sahiplik kaydı ve yerel kaynak
 * kayıtları (kopyalanamazsa sonraki açılışta yeniden denenir). Python yalnız Türkçe olduğu
 * için "language" ancak "en" ya da "ar" ise alınır; yoksa dil sistemden
 * algılanır.
 */
class PythonGocu(private val fs: FileSystem) {
    companion object {
        const val AYAR_DOSYASI = "settings.json"
        const val SON_PROJELER = "recent_projects.json"
        /** Python'un sahiplik kaydı; KMP aynı adı ve biçimi kullanır (DefterDeposu.SAHIPLIK_DOSYASI). */
        const val SAHIPLIK = "owned_projects.json"
        /**
         * Yerel kaynak kayıtları kopyalanamadıysa KMP ayar klasörüne bırakılan
         * işaret: ayarlar göç etmiş olsa da sonraki açılışta kopya yeniden denenir.
         */
        const val BEKLEYEN_YEREL = "python-gocu-yerel-bekliyor"

        /**
         * Python "last_opened" değeri (datetime.isoformat): ofsetli UTC
         * ("2026-12-06T21:55:00.123456+00:00") ya da eski kayıtlarda ofsetsiz.
         * Ofsetsiz değer UTC sayılır. Ayrıştırılamazsa null.
         */
        internal fun acilmaZamani(deger: String?): Long? {
            val d = deger?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val ofsetli = Regex("(Z|[+-]\\d{2}:?\\d{2})$").containsMatchIn(d)
            return runCatching { kotlin.time.Instant.parse(if (ofsetli) d else d + "Z").toEpochMilliseconds() }.getOrNull()
        }
        private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    }

    /** Göçün özeti; arayüz ve testler için. */
    data class Sonuc(
        val ayarlar: UygulamaAyarlari,
        val sonProjeSayisi: Int,
        val yerelKaynakKaydiAlindi: Boolean,
    )

    private fun oku(yol: Path): JsonObject? = runCatching {
        if (fs.metadataOrNull(yol)?.isRegularFile != true) null
        else json.parseToJsonElement(fs.read(yol) { readUtf8() }) as? JsonObject
    }.getOrNull()

    private fun JsonObject.metin(a: String): String? = (this[a] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull

    /** Klasörde (en çok iki düzey altta) .tdp var mı. */
    private fun defterVarMi(klasor: Path): Boolean = runCatching {
        if (fs.metadataOrNull(klasor)?.isDirectory != true) return@runCatching false
        fs.list(klasor).any { c ->
            (c.name.endsWith(".tdp") && fs.metadataOrNull(c)?.isRegularFile == true) ||
                (fs.metadataOrNull(c)?.isDirectory == true && runCatching { fs.list(c).any { it.name.endsWith(".tdp") } }.getOrDefault(false))
        }
    }.getOrDefault(false)

    /**
     * [pythonAyar] klasöründen göç eder ve sonucu [kmpAyar] klasörüne
     * yazar. KMP ayarları zaten varsa ya da Python ayarı yoksa null döner.
     * [varsayilanOnbellek] KMP'nin varsayılan önbelleğidir; Python'unki
     * onunla aynıysa "seçilmiş klasör" olarak yazılmaz. [sistemDili]
     * Python'da dil yoksa kullanılan dil.
     */
    fun gocEt(
        pythonAyar: Path,
        kmpAyar: Path,
        varsayilanOnbellek: Path? = null,
        sistemDili: UygulamaDili = UygulamaDili.TURKCE,
        /** Python'un varsayılan proje klasörü (Belgeler/Tefsir Defteri Projeleri); ayarda yoksa denetlenir. */
        pythonVarsayilanProjeKlasoru: Path? = null,
    ): Sonuc? {
        val kmpDosyasi = kmpAyar / "ayarlar.json"
        if (fs.exists(kmpDosyasi)) {
            // Ayarlar önceden göç etti ama yerel kaynak kayıtları alınamadıysa yeniden denenir
            if (fs.exists(kmpAyar / BEKLEYEN_YEREL)) yerelKayitlariAl(pythonAyar, kmpAyar)
            return null
        }
        val py = oku(pythonAyar / AYAR_DOSYASI)
        val son = oku(pythonAyar / SON_PROJELER)
        val pyYerel = pythonAyar / YerelKaynaklar.KAYIT_DOSYASI
        if (py == null && son == null && !fs.exists(pyYerel)) return null

        var a = UygulamaAyarlari(dil = sistemDili)
        if (py != null) {
            when (py.metin("theme")) {
                "dark" -> a = a.copy(tema = TemaSecimi.KOYU)
                "light" -> a = a.copy(tema = TemaSecimi.ACIK)
                "system" -> a = a.copy(tema = TemaSecimi.SISTEM)
            }
            // Python'da açıkça seçilmiş dil sistem dilinden önce gelir ("tr_TR" gibi yerel adlar da)
            when (py.metin("language")?.trim()?.lowercase()?.substringBefore('_')?.substringBefore('-')) {
                "tr" -> a = a.copy(dil = UygulamaDili.TURKCE)
                "en" -> a = a.copy(dil = UygulamaDili.INGILIZCE)
                "ar" -> a = a.copy(dil = UygulamaDili.ARAPCA)
            }
            (py["check_updates"] as? JsonPrimitive)?.booleanOrNull?.let { a = a.copy(guncellemeleriDenetle = it) }
            PdfTema.entries.firstOrNull { it.ayarDegeri == py.metin("pdf_theme") }?.let { a = a.copy(pdfTema = it) }
            py.metin("cache_dir")?.takeIf { it.isNotBlank() }?.toPath()?.let { c ->
                if (c != varsayilanOnbellek && fs.metadataOrNull(c)?.isDirectory == true) a = a.copy(onbellekKlasoru = c.toString())
            }
            (py.metin("default_project_dir")?.takeIf { it.isNotBlank() }?.toPath() ?: pythonVarsayilanProjeKlasoru)?.let { d ->
                if (defterVarMi(d)) a = a.copy(defterKlasoru = d.toString())
            }
            (py["pinned_tafsirs"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank) }
                ?.let { a = a.copy(sabitTefsirler = it) }
            (py["crossref_keywords"] as? JsonObject)?.let { o ->
                a = a.copy(yonlendirmeKelimeleri = o.mapNotNull { (k, v) -> (v as? JsonPrimitive)?.contentOrNull?.let { k to it } }.toMap())
            }
            (py["window_geometry"] as? JsonObject)?.let { g ->
                fun s(ad: String) = (g[ad] as? JsonPrimitive)?.intOrNull
                val w = s("width"); val h = s("height")
                if (w != null && h != null && w > 0 && h > 0) {
                    a = a.copy(pencere = PencereKaydi(s("x") ?: 0, s("y") ?: 0, w, h, (g["maximized"] as? JsonPrimitive)?.booleanOrNull == true))
                }
            }
        }
        // Son projeler: hâlâ var olan .tdp dosyaları dış defter olur (defter klasöründekiler zaten listelenir)
        if (py == null && pythonVarsayilanProjeKlasoru != null && defterVarMi(pythonVarsayilanProjeKlasoru)) {
            a = a.copy(defterKlasoru = pythonVarsayilanProjeKlasoru.toString())
        }
        val kok = a.defterKlasoru?.trimEnd('/', '\\')
        val varOlanlar = (son?.get("projects") as? JsonArray).orEmpty().mapNotNull { p ->
            val o = p as? JsonObject ?: return@mapNotNull null
            o.metin("path")?.takeIf { it.endsWith(".tdp") && fs.metadataOrNull(it.toPath())?.isRegularFile == true }?.let { it to o }
        }
        val dislar = varOlanlar.map { it.first }.filter { kok == null || !(it.startsWith("$kok/") || it.startsWith("$kok\\")) }
        // Dosya > Son Defterler açılma zamanlarına bakar (Carbon O-4)
        val acilmalar = varOlanlar.mapNotNull { (yol, o) -> acilmaZamani(o.metin("last_opened"))?.let { yol to it } }.toMap()
        a = a.copy(disDefterler = dislar, sonAcilmalar = acilmalar).duzelt()

        // Sahiplik kaydı: Python'un açtığı defter klasörleri KMP'de de bütün olarak silinebilsin
        val pySahiplik = pythonAyar / SAHIPLIK
        if (fs.exists(pySahiplik) && !fs.exists(kmpAyar / SAHIPLIK)) {
            runCatching { fs.createDirectories(kmpAyar); fs.copy(pySahiplik, kmpAyar / SAHIPLIK) }
        }

        // Yerel kaynak kayıtları aynı biçimdedir ("base_path"); dosya olduğu gibi alınır.
        // Kopya alınamazsa (Astra: kısmi göç) işaret bırakılır ve sonraki açılışta yeniden denenir.
        val yerelBekliyor = fs.exists(pyYerel) && !fs.exists(kmpAyar / YerelKaynaklar.KAYIT_DOSYASI)
        if (yerelBekliyor) runCatching { fs.createDirectories(kmpAyar); fs.write(kmpAyar / BEKLEYEN_YEREL) { writeUtf8("1") } }
        val yerelAlindi = yerelBekliyor && yerelKayitlariAl(pythonAyar, kmpAyar)
        if (!AyarDeposu(fs, kmpDosyasi).yaz(a)) return null
        return Sonuc(a, dislar.size, yerelAlindi)
    }

    /**
     * Python yerel kaynak kayıtlarını KMP ayar klasörüne kopyalar; başarılıysa
     * bekleyen işareti kaldırır. KMP'de kayıt dosyası zaten varsa üzerine
     * yazılmaz (kullanıcı KMP'de kaynak eklemiş olabilir), işaret kaldırılır.
     */
    private fun yerelKayitlariAl(pythonAyar: Path, kmpAyar: Path): Boolean {
        val pyYerel = pythonAyar / YerelKaynaklar.KAYIT_DOSYASI
        val kmpYerel = kmpAyar / YerelKaynaklar.KAYIT_DOSYASI
        val tamam = when {
            fs.exists(kmpYerel) -> false.also { runCatching { fs.delete(kmpAyar / BEKLEYEN_YEREL, mustExist = false) } }
            !fs.exists(pyYerel) -> false
            else -> runCatching {
                fs.createDirectories(kmpAyar)
                fs.copy(pyYerel, kmpYerel)
                val emekli = pythonAyar / YerelKaynaklar.EMEKLI_KIMLIK_DOSYASI
                if (fs.exists(emekli) && !fs.exists(kmpAyar / YerelKaynaklar.EMEKLI_KIMLIK_DOSYASI)) {
                    fs.copy(emekli, kmpAyar / YerelKaynaklar.EMEKLI_KIMLIK_DOSYASI)
                }
                true
            }.getOrDefault(false)
        }
        if (tamam) runCatching { fs.delete(kmpAyar / BEKLEYEN_YEREL, mustExist = false) }
        return tamam
    }
}
