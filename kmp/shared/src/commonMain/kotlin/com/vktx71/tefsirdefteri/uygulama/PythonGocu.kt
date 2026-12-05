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
 * defter olarak) ve yerel kaynak kayıtları. Python yalnız Türkçe olduğu
 * için "language" ancak "en" ya da "ar" ise alınır; yoksa dil sistemden
 * algılanır.
 */
class PythonGocu(private val fs: FileSystem) {
    companion object {
        const val AYAR_DOSYASI = "settings.json"
        const val SON_PROJELER = "recent_projects.json"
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
    ): Sonuc? {
        val kmpDosyasi = kmpAyar / "ayarlar.json"
        if (fs.exists(kmpDosyasi)) return null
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
            py.metin("default_project_dir")?.takeIf { it.isNotBlank() }?.toPath()?.let { d ->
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
        val kok = a.defterKlasoru?.trimEnd('/', '\\')
        val dislar = (son?.get("projects") as? JsonArray).orEmpty().mapNotNull { p ->
            (p as? JsonObject)?.metin("path")?.takeIf { it.endsWith(".tdp") && fs.metadataOrNull(it.toPath())?.isRegularFile == true }
        }.filter { kok == null || !(it.startsWith("$kok/") || it.startsWith("$kok\\")) }
        a = a.copy(disDefterler = dislar).duzelt()

        // Yerel kaynak kayıtları aynı biçimdedir ("base_path"); dosya olduğu gibi alınır
        var yerelAlindi = false
        val kmpYerel = kmpAyar / YerelKaynaklar.KAYIT_DOSYASI
        if (fs.exists(pyYerel) && !fs.exists(kmpYerel)) {
            yerelAlindi = runCatching {
                fs.createDirectories(kmpAyar)
                fs.copy(pyYerel, kmpYerel)
                val emekli = pythonAyar / YerelKaynaklar.EMEKLI_KIMLIK_DOSYASI
                if (fs.exists(emekli) && !fs.exists(kmpAyar / YerelKaynaklar.EMEKLI_KIMLIK_DOSYASI)) {
                    fs.copy(emekli, kmpAyar / YerelKaynaklar.EMEKLI_KIMLIK_DOSYASI)
                }
                true
            }.getOrDefault(false)
        }
        if (!AyarDeposu(fs, kmpDosyasi).yaz(a)) return null
        return Sonuc(a, dislar.size, yerelAlindi)
    }
}
