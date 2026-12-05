package com.vktx71.tefsirdefteri.cekirdek

import com.vktx71.tefsirdefteri.kapak.KapakDosyasi
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/** JSON çözülemedi ya da kök nesne değil. */
class DefterBicimHatasi(mesaj: String, neden: Throwable? = null) : Exception(mesaj, neden)

/** Okunan defter ve daha yeni bir şemayla yazılmışsa salt okunur işareti. */
data class OkunanDefter(val defter: Defter, val saltOkunur: Boolean)

/**
 * Masaüstü ".tdp" biçimiyle birebir uyumlu okuma ve yazma.
 *
 * Okuma masaüstündeki validate_tdp (src/core/project.py) ile aynı
 * kuralları uygular: paylaşılan dosya güvenilmez sayılır; bilinmeyen
 * alanlar atılır, yanlış türler varsayılana döner, uzun metin ve
 * listeler kırpılır, geçersiz ayet ve tefsirler sessizce elenir.
 * Yazma masaüstüyle aynı anahtar sırasını ve 2 boşluklu girintiyi kullanır.
 */
object DefterJson {
    const val SEMA_SURUMU = "1.0"
    const val UZANTI = "tdp"
    const val YEDEK_EKI = ".bak"

    const val EN_BUYUK_DOSYA_BAYT: Long = 8L * 1024 * 1024
    const val EN_UZUN_METIN = 500
    const val EN_UZUN_ACIKLAMA = 2000
    const val EN_COK_YOK_SAYILAN_YONLENDIRME = 20000
    const val EN_COK_AYET = Sureler.TOPLAM_AYET
    const val EN_COK_TEFSIR = 200
    const val EN_COK_PANEL = 8
    const val EN_COK_SEKME = 100
    const val EN_COK_ACIK_DUGUM = 2000
    const val EN_KUCUK_PANEL_OLCEGI = 0.6f
    const val EN_BUYUK_PANEL_OLCEGI = 2.0f

    @OptIn(ExperimentalSerializationApi::class)
    private val yazici = Json {
        prettyPrint = true
        prettyPrintIndent = "  "
    }

    private val okuyucu = Json { isLenient = false }

    // ------------------------------------------------------------ okuma

    /** Ham metni çöz ve doğrula. Kök JSON nesnesi değilse [DefterBicimHatasi]. */
    fun coz(metin: String): OkunanDefter {
        val kok = try {
            okuyucu.parseToJsonElement(metin)
        } catch (e: Exception) {
            throw DefterBicimHatasi("Defter dosyası JSON olarak okunamadı", e)
        }
        if (kok !is JsonObject) throw DefterBicimHatasi("Defter dosyasının kökü nesne değil")
        return OkunanDefter(dogrula(kok), dahaYeniSemaMi(kok.metin("version")))
    }

    /** Daha yeni sürümün yazdığı defter salt okunur açılır; kaydetmek tanınmayan alanları silerdi. */
    fun dahaYeniSemaMi(surum: String?): Boolean = surumKarsilastir(surumParcalari(surum), surumParcalari(SEMA_SURUMU)) > 0

    fun dogrula(veri: JsonObject): Defter {
        val tefsirler = veri.dizi("tafsirs").take(EN_COK_TEFSIR)
            .mapNotNull { temizMetin(it.metinVeyaNull(), 64).ifEmpty { null } }
            .distinct()

        val sira = veri.dizi("tafsir_order").take(EN_COK_TEFSIR)
            .map { temizMetin(it.metinVeyaNull(), 64) }
            .filter { it in tefsirler }
            .distinct()
            .toMutableList()
        tefsirler.filterNot { it in sira }.forEach { sira += it }

        val kapakJson = veri["cover_settings"] as? JsonObject

        return Defter(
            surum = temizMetin(veri.metin("version"), 20).ifEmpty { SEMA_SURUMU },
            ad = temizMetin(veri.metin("name"), EN_UZUN_METIN),
            aciklama = temizAciklama(veri.metin("description")),
            olusturulma = temizMetin(veri.metin("created_at"), 40),
            guncellenme = temizMetin(veri.metin("updated_at"), 40),
            gruplama = Gruplama.jsondan(veri.metin("grouping_mode")) ?: Gruplama.TEFSIRE_GORE,
            kapak = if (kapakJson == null) KapakAyari() else KapakAyari(
                tur = KapakTuru.jsondan(kapakJson.metin("type")) ?: KapakTuru.OTOMATIK,
                // Yalnız uygulamanın ürettiği tek parçalı kapak adı; yol ya da yabancı ad düşer
                ozelDosya = KapakDosyasi.temizle(temizMetin(kapakJson.metin("custom_path"), 255)),
            ),
            ayetler = veri.dizi("ayahs").take(EN_COK_AYET).mapNotNull { e ->
                val o = e as? JsonObject ?: return@mapNotNull null
                val s = o.tamSayi("surah") ?: return@mapNotNull null
                val a = o.tamSayi("ayah") ?: return@mapNotNull null
                AyetRef(s, a).takeIf { it.gecerli }
            }.distinct(),
            tefsirler = tefsirler,
            tefsirSirasi = sira,
            yokSayilanlar = yokSaymalariOku(veri["ignores"]),
            yokSayilanYonlendirmeler = veri.dizi("crossref_ignored").take(EN_COK_YOK_SAYILAN_YONLENDIRME)
                .mapNotNull { temizMetin(it.metinVeyaNull(), 128).ifEmpty { null } }
                .distinct(),
            yonlendirmeKelimeleri = (veri["crossref_keywords"] as? JsonObject).orEmpty().entries
                .take(EN_COK_TEFSIR)
                .mapNotNull { (k, v) ->
                    val kaynak = temizMetin(k, 64)
                    val kelime = v.metinVeyaNull()
                    if (kaynak.isEmpty() || kelime == null) null else kaynak to temizMetin(kelime, 200)
                }.toMap(),
            arayuzDurumu = arayuzDurumuOku(veri["ui_state"]),
            disaAktarma = disaAktarmaOku(veri["export_settings"]),
        )
    }

    private fun yokSaymalariOku(e: JsonElement?): Map<String, Map<Int, SureYokSayma>> {
        val kok = e as? JsonObject ?: return emptyMap()
        val sonuc = LinkedHashMap<String, Map<Int, SureYokSayma>>()
        for ((hamTefsir, sureHaritasi) in kok.entries.take(EN_COK_TEFSIR)) {
            val tefsir = temizMetin(hamTefsir, 64)
            if (tefsir.isEmpty() || sureHaritasi !is JsonObject) continue
            val kayit = LinkedHashMap<Int, SureYokSayma>()
            for ((hamSure, deger) in sureHaritasi.entries.take(Sureler.SURE_SAYISI)) {
                val anahtar = temizMetin(hamSure, 8)
                if (anahtar.isEmpty() || !anahtar.all { it in '0'..'9' }) continue
                val sure = anahtar.toIntOrNull() ?: continue
                if (sure !in 1..Sureler.SURE_SAYISI) continue
                when {
                    deger is JsonPrimitive && deger.isString && deger.content == "*" ->
                        kayit[sure] = SureYokSayma.TumSure
                    deger is JsonArray -> {
                        // Eski defterler ayet numarasını metin olarak saklamış olabilir
                        val ayetler = deger.take(EN_COK_AYET)
                            .mapNotNull { ayetNumarasi(it) }
                            .filter { Sureler.gecerliMi(sure, it) }
                            .toSortedSet()
                        if (ayetler.isNotEmpty()) kayit[sure] = SureYokSayma.Ayetler(ayetler)
                    }
                }
            }
            if (kayit.isNotEmpty()) sonuc[tefsir] = kayit
        }
        return sonuc
    }

    private fun arayuzDurumuOku(e: JsonElement?): ArayuzDurumu {
        val kok = e as? JsonObject ?: return ArayuzDurumu()
        val paneller = mutableListOf<Panel>()
        for (hp in (kok["panels"] as? JsonArray).orEmpty().take(EN_COK_PANEL)) {
            if (hp !is JsonObject) continue
            val sekmeler = (hp["tabs"] as? JsonArray).orEmpty().take(EN_COK_SEKME).mapNotNull { ht ->
                val t = ht as? JsonObject ?: return@mapNotNull null
                val tefsir = temizMetin(t.metin("tafsir_id"), 64)
                val s = t.tamSayi("surah")
                val a = t.tamSayi("ayah")
                if (tefsir.isEmpty() || s == null || a == null || !Sureler.gecerliMi(s, a)) return@mapNotNull null
                OkumaSekmesi(AyetRef(s, a), tefsir, t.dogruMu("active"))
            }
            paneller += Panel(
                kimlik = temizMetin(hp.metin("id"), 32).ifEmpty { "panel-${paneller.size + 1}" },
                yon = PanelYonu.jsondan(hp.metin("orientation")) ?: PanelYonu.YATAY,
                sekmeler = sekmeler,
                olcek = (hp["font_scale"] as? JsonPrimitive)?.content?.toFloatOrNull()
                    ?.takeIf { it.isFinite() }?.coerceIn(EN_KUCUK_PANEL_OLCEGI, EN_BUYUK_PANEL_OLCEGI) ?: 1f,
            )
        }
        val dugumler = (kok["expanded_nodes"] as? JsonArray).orEmpty().take(EN_COK_ACIK_DUGUM)
            .mapNotNull { temizMetin(it.metinVeyaNull(), 128).ifEmpty { null } }
            // Önceki KMP biçimi Python biçimine çevrilir (Madde 40)
            .map(com.vktx71.tefsirdefteri.okuma.DefterAgaci::eskiAnahtariCevir)
            .distinct()
        val etkin = kok.tamSayi("active_panel")?.takeIf { it in paneller.indices } ?: 0
        return ArayuzDurumu(paneller, dugumler, etkin)
    }

    private fun disaAktarmaOku(e: JsonElement?): DisaAktarmaAyarlari {
        val kok = e as? JsonObject ?: return DisaAktarmaAyarlari()
        val v = DisaAktarmaAyarlari()
        val pdf = kok["pdf"] as? JsonObject
        val epub = kok["epub"] as? JsonObject
        val html = kok["html"] as? JsonObject
        return DisaAktarmaAyarlari(
            pdf = PdfAyarlari(
                kapak = pdf?.mantiksal("include_cover") ?: v.pdf.kapak,
                icindekiler = pdf?.mantiksal("include_toc") ?: v.pdf.icindekiler,
                yaziBoyutu = pdf?.tamSayi("font_size")?.takeIf { it in 6..72 } ?: v.pdf.yaziBoyutu,
            ),
            epub = EpubAyarlari(kapak = epub?.mantiksal("include_cover") ?: v.epub.kapak),
            html = HtmlAyarlari(
                icindekiler = html?.mantiksal("include_toc") ?: v.html.icindekiler,
                yaziTipiGom = html?.mantiksal("embed_font") ?: v.html.yaziTipiGom,
            ),
            sonBicim = DisaAktarmaBicimi.jsondan(kok.metin("last_format")) ?: v.sonBicim,
        )
    }

    // ------------------------------------------------------------ yazma

    fun jsonNesnesi(d: Defter): JsonObject = buildJsonObject {
        put("version", d.surum)
        put("name", d.ad)
        put("description", d.aciklama)
        put("created_at", d.olusturulma)
        put("updated_at", d.guncellenme)
        put("grouping_mode", d.gruplama.jsonDegeri)
        put("cover_settings", buildJsonObject {
            put("type", d.kapak.tur.jsonDegeri)
            put("custom_path", d.kapak.ozelDosya?.let { JsonPrimitive(it) } ?: JsonNull)
        })
        put("ayahs", buildJsonArray {
            d.ayetler.forEach { a -> add(buildJsonObject { put("surah", a.sure); put("ayah", a.ayet) }) }
        })
        put("tafsirs", JsonArray(d.tefsirler.map(::JsonPrimitive)))
        put("tafsir_order", JsonArray(d.tefsirSirasi.map(::JsonPrimitive)))
        put("ignores", buildJsonObject {
            for ((tefsir, sureler) in d.yokSayilanlar) {
                put(tefsir, buildJsonObject {
                    for ((sure, kayit) in sureler) {
                        put(sure.toString(), when (kayit) {
                            SureYokSayma.TumSure -> JsonPrimitive("*")
                            is SureYokSayma.Ayetler -> JsonArray(kayit.ayetler.sorted().map { JsonPrimitive(it) })
                        })
                    }
                })
            }
        })
        put("crossref_ignored", JsonArray(d.yokSayilanYonlendirmeler.map(::JsonPrimitive)))
        put("crossref_keywords", buildJsonObject { d.yonlendirmeKelimeleri.forEach { (k, v) -> put(k, v) } })
        put("ui_state", buildJsonObject {
            put("panels", buildJsonArray {
                d.arayuzDurumu.paneller.forEach { p ->
                    add(buildJsonObject {
                        put("id", p.kimlik)
                        put("orientation", p.yon.jsonDegeri)
                        // Python'un bilmediği alanlar yalnız varsayılandan farklıysa yazılır
                        if (p.olcek != 1f) put("font_scale", p.olcek)
                        put("tabs", buildJsonArray {
                            p.sekmeler.forEach { s ->
                                add(buildJsonObject {
                                    put("surah", s.ayet.sure)
                                    put("ayah", s.ayet.ayet)
                                    put("tafsir_id", s.tefsir)
                                    put("active", s.etkin)
                                })
                            }
                        })
                    })
                }
            })
            put("expanded_nodes", JsonArray(d.arayuzDurumu.acikDugumler.map(::JsonPrimitive)))
            if (d.arayuzDurumu.etkinPanel > 0) put("active_panel", d.arayuzDurumu.etkinPanel)
        })
        put("export_settings", buildJsonObject {
            val x = d.disaAktarma
            put("pdf", buildJsonObject {
                put("include_cover", x.pdf.kapak)
                put("include_toc", x.pdf.icindekiler)
                put("font_size", x.pdf.yaziBoyutu)
            })
            put("epub", buildJsonObject { put("include_cover", x.epub.kapak) })
            put("html", buildJsonObject {
                put("include_toc", x.html.icindekiler)
                put("embed_font", x.html.yaziTipiGom)
            })
            x.sonBicim?.let { put("last_format", it.jsonDegeri) }
        })
    }

    fun yaz(d: Defter): String = yazici.encodeToString(JsonObject.serializer(), jsonNesnesi(d))

    // ------------------------------------------------------------ temizlik

    /** Masaüstündeki _clean_text: denetim karakterleri atılır, satır sonu ve sekme boşluk olur. */
    fun temizMetin(deger: String?, sinir: Int): String {
        if (deger == null) return ""
        val sb = StringBuilder(deger.length)
        for (ch in deger) {
            when {
                ch == '\r' || ch == '\n' || ch == '\t' -> sb.append(' ')
                ch == ' ' || yazdirilabilir(ch) -> sb.append(ch)
            }
        }
        return guvenliKes(sb.toString().trim(), sinir)
    }

    /** Masaüstündeki clean_description: satır sonları korunur. */
    fun temizAciklama(deger: String?, sinir: Int = EN_UZUN_ACIKLAMA): String {
        if (deger == null) return ""
        val duz = deger.replace("\r\n", "\n").replace('\r', '\n')
        val sb = StringBuilder(duz.length)
        for (ch in duz) {
            when {
                ch == '\t' -> sb.append(' ')
                ch == ' ' || ch == '\n' || yazdirilabilir(ch) -> sb.append(ch)
            }
        }
        return guvenliKes(sb.toString().trim(), sinir)
    }

    private fun yazdirilabilir(ch: Char): Boolean = when (ch.category) {
        CharCategory.CONTROL, CharCategory.FORMAT, CharCategory.LINE_SEPARATOR,
        CharCategory.PARAGRAPH_SEPARATOR, CharCategory.SPACE_SEPARATOR,
        CharCategory.PRIVATE_USE, CharCategory.UNASSIGNED -> false
        else -> true
    }

    /** Kod noktası sayısına göre keser; vekil çiftini ortadan bölmez. */
    private fun guvenliKes(metin: String, sinir: Int): String {
        var sayac = 0
        var i = 0
        while (i < metin.length && sayac < sinir) {
            i += if (metin[i].isHighSurrogate() && i + 1 < metin.length && metin[i + 1].isLowSurrogate()) 2 else 1
            sayac++
        }
        return metin.substring(0, i)
    }

    private fun ayetNumarasi(e: JsonElement): Int? {
        val p = e as? JsonPrimitive ?: return null
        val sayi = if (p.isString) {
            p.content.trim().takeIf { t -> t.isNotEmpty() && t.all { it in '0'..'9' } }?.toIntOrNull()
        } else {
            tamSayiMi(p)
        }
        return sayi?.takeIf { it >= 1 }
    }

    private fun surumParcalari(metin: String?): List<Int> {
        val parcalar = mutableListOf<Int>()
        for (p in (metin ?: "").split('.')) {
            if (p.isEmpty() || !p.all { it in '0'..'9' }) break
            parcalar += p.toIntOrNull() ?: break
        }
        return parcalar
    }

    /** Python tuple karşılaştırmasıyla aynı: (1, 0) < (1, 0, 1). */
    private fun surumKarsilastir(a: List<Int>, b: List<Int>): Int {
        for (i in 0 until minOf(a.size, b.size)) {
            if (a[i] != b[i]) return a[i].compareTo(b[i])
        }
        return a.size.compareTo(b.size)
    }

    // ------------------------------------------------------------ JSON yardımcıları

    /** Mantıksal değer tamsayı sayılmaz (Python'daki bool ayrımı); 2.0 gibi ondalıklar da reddedilir. */
    private fun tamSayiMi(p: JsonPrimitive): Int? {
        if (p.isString || p.booleanOrNull != null) return null
        if (p.content.any { it == '.' || it == 'e' || it == 'E' }) return null
        val l = p.longOrNull ?: return null
        return if (l in Int.MIN_VALUE..Int.MAX_VALUE) l.toInt() else null
    }

    private fun JsonObject.metin(anahtar: String): String? = this[anahtar].metinVeyaNull()

    private fun JsonElement?.metinVeyaNull(): String? =
        (this as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.tamSayi(anahtar: String): Int? = (this[anahtar] as? JsonPrimitive)?.let(::tamSayiMi)

    private fun JsonObject.mantiksal(anahtar: String): Boolean? =
        (this[anahtar] as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull

    /** Python'daki bool(...) ile aynı: yalnız gerçek true ya da sıfır dışı sayı doğrudur. */
    private fun JsonObject.dogruMu(anahtar: String): Boolean {
        val p = this[anahtar] as? JsonPrimitive ?: return false
        p.booleanOrNull?.let { if (!p.isString) return it }
        if (p.isString) return p.content.isNotEmpty()
        return p.intOrNull?.let { it != 0 } ?: false
    }

    private fun JsonObject.dizi(anahtar: String): List<JsonElement> = (this[anahtar] as? JsonArray).orEmpty()
}
