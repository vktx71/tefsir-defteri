package com.vktx71.tefsirdefteri.cli

import com.vktx71.tefsirdefteri.cekirdek.AyetAyristirici
import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.SayiEki
import com.vktx71.tefsirdefteri.cekirdek.AyristirmaHatasi
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.DefterDeposu
import com.vktx71.tefsirdefteri.cekirdek.DefterDosyasi
import com.vktx71.tefsirdefteri.cekirdek.DefterJson
import com.vktx71.tefsirdefteri.cekirdek.DisaAktarmaBicimi
import com.vktx71.tefsirdefteri.cekirdek.PdfAyarlari
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.cekirdek.IndirmeOgesi
import com.vktx71.tefsirdefteri.cekirdek.IndirmeOzeti
import com.vktx71.tefsirdefteri.cekirdek.IndirmeSebebi
import com.vktx71.tefsirdefteri.cekirdek.KapakAyari
import com.vktx71.tefsirdefteri.cekirdek.KapakTuru
import com.vktx71.tefsirdefteri.cekirdek.OgeSonucu
import com.vktx71.tefsirdefteri.cekirdek.SureYokSayma
import com.vktx71.tefsirdefteri.cekirdek.Sureler
import com.vktx71.tefsirdefteri.disaaktarma.PdfTema
import com.vktx71.tefsirdefteri.kapak.KapakDosyasi
import com.vktx71.tefsirdefteri.kapak.OtomatikKapak
import com.vktx71.tefsirdefteri.kaynak.HIZASIZ_ILETI
import com.vktx71.tefsirdefteri.kaynak.TefsirTanimi
import com.vktx71.tefsirdefteri.uygulama.UygulamaAyarlari
import com.vktx71.tefsirdefteri.uygulama.DisaAktarici
import com.vktx71.tefsirdefteri.uygulama.DisaAktarmaIstegi
import com.vktx71.tefsirdefteri.uygulama.KaynakSecimTuru
import com.vktx71.tefsirdefteri.yonlendirme.BulunanYonlendirme
import com.vktx71.tefsirdefteri.yonlendirme.SupheSebebi
import com.vktx71.tefsirdefteri.yonlendirme.YonlendirmeTaramasi
import com.vktx71.tefsirdefteri.yonlendirme.tamYonlendirmeleriYokSay
import com.vktx71.tefsirdefteri.yonlendirme.yokSayilmayanYonlendirmeler
import com.vktx71.tefsirdefteri.yonlendirme.yonlendirmeleriUygula
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import com.vktx71.tefsirdefteri.uygulama.PaylasimDenetimi
import okio.Path
import okio.Path.Companion.toOkioPath
import okio.Path.Companion.toPath

/** İndirme hatası kaldığında dönen çıkış kodu (Python EXIT_DOWNLOAD_ERRORS). */
const val INDIRME_HATASI_KODU = 2

/**
 * Komutların gövdeleri. Her komut [cikti] ile yazar; dönen değer
 * çıkış kodudur. Kullanıcı hatası [CliHatasi] olarak fırlatılır.
 */
class Komutlar(
    private val ortam: CliOrtami,
    private val cikti: Cikti,
    /** Onay sorusunun yanıtı; etkileşimsiz girdide null. */
    private val girdi: () -> String? = { readlnOrNull() },
) {
    private val fs get() = ortam.fs

    init {
        if (ortam.uyariYazici == null) ortam.uyariYazici = { cikti.hata(it) }
    }
    private val json = Json { prettyPrint = true }

    fun calistir(a: Argumanlar): Int = when (a.yol.first()) {
        "new" -> yeni(a)
        "recent" -> sonProjeler(a)
        "sources" -> kaynaklar(a)
        "tafsirs" -> tefsirler(a)
        "surahs" -> sureler(a)
        "kaynak" -> yerelKaynak(a)
        "pin" -> sabitler(a)
        "project" -> proje(a)
        "crossref" -> yonlendirme(a)
        "cover" -> kapak(a)
        "export" -> disaAktar(a)
        "cache" -> onbellek(a)
        "manual" -> kilavuz()
        else -> throw CliHatasi("Bilinmeyen komut: ${a.komut}")
    }

    // --- Yardımcılar ---

    /**
     * JSON çıktısı istenen komutta bilgi iletileri standart hataya gider;
     * standart çıktıda yalnız ayrıştırılabilir JSON kalır.
     */
    private var jsonKipi = false

    private fun yaz(s: String = "") = if (jsonKipi) cikti.hata(s) else cikti.yaz(s)
    private fun jsonYaz(e: JsonElement) = cikti.yaz(json.encodeToString(JsonElement.serializer(), e))

    /**
     * İndirme özetinde hata kaldıysa kullanıcıya bildirir ve
     * [INDIRME_HATASI_KODU] döner; yoksa 0. İndirme yapan bütün komutlar
     * (new, add-ayahs, add-tafsirs, download, crossref --apply, cache)
     * çıkış kodunu buradan alır.
     */
    private fun indirmeCikisKodu(ozet: IndirmeOzeti?): Int {
        if (ozet == null || ozet.hataAlanlar.isEmpty()) return 0
        cikti.hata("HATA: ${ozet.hataAlanlar.size} öge indirilemedi.")
        return INDIRME_HATASI_KODU
    }

    private val Defter.sira: List<String> get() = tefsirSirasi.ifEmpty { tefsirler }

    private fun dosyaYolu(metin: String): Path {
        val acik = if (metin == "~" || metin.startsWith("~/")) System.getProperty("user.home") + metin.drop(1) else metin
        return File(acik).absoluteFile.toOkioPath()
    }

    /** Ayet belirtimini çözer; hatada kullanıcıya anlaşılır ileti. */
    fun ayetleriCoz(belirtim: String): List<AyetRef> =
        when (val s = AyetAyristirici.ayristir(belirtim)) {
            is com.vktx71.tefsirdefteri.cekirdek.AyristirmaSonucu.Basarili -> s.ayetler
            is com.vktx71.tefsirdefteri.cekirdek.AyristirmaSonucu.Hatali -> throw CliHatasi(
                when (val h = s.hata) {
                    AyristirmaHatasi.Bos -> "Ayet belirtimi boş"
                    is AyristirmaHatasi.SureBulunamadi -> "Sure bulunamadı: ${h.girdi}"
                    is AyristirmaHatasi.BelirsizSure ->
                        "Sure adı belirsiz: ${h.girdi} (adaylar: ${h.adaylar.joinToString(", ") { "${it.no} ${it.ad}" }})"
                    is AyristirmaHatasi.GecersizBicim -> "Geçersiz ayet belirtimi: ${h.parca}"
                    is AyristirmaHatasi.GecersizAyet ->
                        "${h.sure.ad} suresinde ${h.bas}-${h.son} ayetleri yok (sure ${h.sure.ayetSayisi} ayet)"
                },
            )
        }

    /** Tefsir kimlik listesini çözer; boşsa sabit liste (Python resolve_tafsir_ids). */
    private fun tefsirKimlikleri(arg: String?): List<String> {
        val kimlikler = if (!arg.isNullOrBlank()) {
            arg.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        } else {
            ortam.ayarlar().sabitTefsirler.ifEmpty {
                throw CliHatasi(
                    "Tefsir belirtilmedi ve sabit tefsir listesi boş. --tafsirs verin veya önce 'pin add' ile tefsir sabitleyin.",
                )
            }
        }
        val katalog = ortam.kaynaklar.katalog
        val bilinmeyen = kimlikler.filter { katalog.tefsir(it) == null }
        if (bilinmeyen.isNotEmpty()) {
            throw CliHatasi("Bilinmeyen tefsir kimlikleri: ${bilinmeyen.joinToString(", ")}. Geçerli liste için: tefsir-defteri tafsirs")
        }
        return kimlikler
    }

    /**
     * --project değerini çözer: .tdp yolu, içinde tek .tdp bulunan
     * klasör ya da varsayılan kökteki bir defterin adı/klasör adı.
     */
    fun defterBul(arg: String): Path {
        val yol = dosyaYolu(arg)
        val meta = fs.metadataOrNull(yol)
        if (meta?.isDirectory == true) {
            val tdpler = fs.list(yol).filter { it.name.endsWith(".${DefterJson.UZANTI}") }
            return tdpler.singleOrNull() ?: throw CliHatasi("Dizinde tek bir .tdp dosyası bulunamadı: $yol")
        }
        if (meta != null) return yol
        val aranan = arg.trim().lowercase()
        // Kök dışında arayüzden açılmış defterler de adıyla bulunur (Python son projeler)
        val disDefterler = ortam.ayarlar().disDefterler.map { it.toPath() }.filter { fs.metadataOrNull(it)?.isRegularFile == true }
        val bulunan = (ortam.depo().listele() + disDefterler).distinct().firstOrNull { tdp ->
            tdp.name.removeSuffix(".${DefterJson.UZANTI}").lowercase() == aranan ||
                tdp.parent?.name?.lowercase() == aranan ||
                runCatching { ortam.depo().ac(tdp).defter.ad.trim().lowercase() == aranan }.getOrDefault(false)
        }
        return bulunan ?: throw CliHatasi("Proje dosyası bulunamadı: $arg")
    }

    /** Defteri son açılanlara (ve kök dışındaysa dış defterlere) yazar; ayar yazılamazsa uyarır. */
    private fun defterKaydet(tdp: Path, disDefter: Boolean) {
        runCatching {
            val a = ortam.ayarlar()
            val s = tdp.toString()
            var yeni = a.defterAcildi(s, kotlin.time.Clock.System.now().toEpochMilliseconds())
            if (disDefter) yeni = yeni.copy(disDefterler = (listOf(s) + (a.disDefterler - s)).take(UygulamaAyarlari.EN_COK_DIS_DEFTER))
            ortam.ayarlariKaydet(yeni)
        }.onFailure { cikti.hata("Uyarı: son projeler kaydedilemedi: ${it.message}") }
    }

    private fun depoIcin(tdp: Path): DefterDeposu = ortam.depo(tdp.parent?.parent ?: tdp)

    private fun defterAc(arg: String): Pair<DefterDeposu, DefterDosyasi> {
        val tdp = defterBul(arg)
        val depo = depoIcin(tdp)
        val dosya = depo.ac(tdp)
        if (dosya.yedektenAcildi) cikti.hata("Uyarı: Defter dosyası bozuktu, son sağlam yedekten açıldı.")
        return depo to dosya
    }

    private fun gruplama(deger: String): Gruplama = if (deger == "ayet") Gruplama.AYETE_GORE else Gruplama.TEFSIRE_GORE
    private fun gruplamaAdi(g: Gruplama): String = if (g == Gruplama.AYETE_GORE) "ayet" else "tefsir"

    private fun etiket(oge: IndirmeOgesi): String =
        "${oge.tefsirAdi ?: oge.tefsir} - ${Sureler.bul(oge.ayet.sure)?.ad ?: oge.ayet.sure} ${oge.ayet.ayet}"

    /**
     * Eksik içerikleri indirir (Python download_items). Her ögenin
     * sonucu ve sonda bulunamayan ile hata alanların dökümü yazılır.
     */
    fun indir(ayetler: List<AyetRef>, tefsirler: List<String>, sessiz: Boolean = false, defter: Defter? = null): IndirmeOzeti? {
        val k = ortam.kaynaklar
        // Proje indirmelerinde yok sayılan bölümler kitaba girmediği için inmez
        val liste = if (defter != null) k.indirmeListesi(defter, ayetler, tefsirler) else k.indirmeListesi(ayetler, tefsirler)
        if (liste.isEmpty()) {
            if (!sessiz) yaz("İndirilecek öge yok.")
            return null
        }
        val toplam = liste.distinctBy { Triple(it.kaynak, it.tefsir, it.ayet) }.size
        yaz("$toplam ayet tefsiri kontrol ediliyor / indiriliyor...")
        var n = 0
        val ozet = runBlocking(Dispatchers.IO) {
            k.indirmeYoneticisi.indir(liste, ogeBitti = { oge, sonuc ->
                n++
                val (isaret, sebep) = when (sonuc) {
                    OgeSonucu.Indirildi -> "indi" to null
                    OgeSonucu.Onbellekte -> "önb " to null
                    is OgeSonucu.Bulunamadi -> "yok " to sonuc.sebep
                    is OgeSonucu.Hata -> "HATA" to sonuc.sebep
                }
                yaz("  [$n/$toplam] $isaret : ${etiket(oge)}" + (sebep?.let { " - ${sebepMetni(it)}" } ?: ""))
            })
        }
        yaz(
            "Tamamlandı: ${ozet.onbellekte} önbellekten, ${ozet.indirilen} indirildi, " +
                "${ozet.bulunamayanlar.size} kaynakta yok, ${ozet.hataAlanlar.size} hata",
        )
        fun dokum(baslik: String, liste: List<com.vktx71.tefsirdefteri.cekirdek.BasarisizOge>, aciklama: String) {
            if (liste.isEmpty()) return
            yaz()
            yaz("$baslik (${liste.size}):")
            yaz("  $aciklama")
            for (b in liste) yaz("  - ${etiket(b.oge)}")
        }
        dokum("Kaynakta bulunamayanlar", ozet.bulunamayanlar, "Bu ayetlerin tefsiri kaynakta yok; yeniden denemek sonucu değiştirmez.")
        dokum("İndirilemeyenler", ozet.hataAlanlar, "Bu ayetler indirilemedi; komutu yeniden çalıştırmayı deneyin.")
        return ozet
    }

    private fun mezhepEtiketi(t: TefsirTanimi): String {
        val itikad = t.itikad.trim()
        val amel = t.amel.trim()
        if (t.ehliSunnetDisi) {
            return listOfNotNull("itikadda $itikad - Ehl-i Sünnet dışı", amel.takeIf { it.isNotEmpty() }?.let { "amelde $it" })
                .joinToString(", ")
        }
        return listOf(itikad, amel).filter { it.isNotEmpty() }.joinToString(", ")
    }

    // --- new ---

    private fun yeni(a: Argumanlar): Int {
        val ayetArg = a.gerekli("--ayahs")
        val belirtim = a.deger("--surah")?.let { s ->
            val no = s.toIntOrNull() ?: throw CliHatasi("--surah bir sayı olmalı: $s")
            if (ayetArg == "*") "$no:*" else "$no:$ayetArg"
        } ?: run {
            if (ayetArg == "*") throw CliHatasi("Ayet belirtin. Örnek: --ayahs \"1\" (Fâtiha tamamı) veya --ayahs \"2:255;112\"")
            ayetArg
        }
        val ayetler = ayetleriCoz(belirtim)
        val tefsirler = tefsirKimlikleri(a.deger("--tafsirs"))
        val kapakArg = a.gerekli("--cover")
        val kapakTuru = when (kapakArg) {
            "auto" -> KapakTuru.OTOMATIK
            "yok" -> KapakTuru.YOK
            else -> KapakTuru.OTOMATIK // özel resim oluşturduktan sonra işlenir
        }
        val kokYolu = a.deger("--path")?.let { dosyaYolu(it) } ?: ortam.defterKoku
        // Flatpak'te /tmp altına yazılan defter süreç bitince kaybolur (Madde 71)
        flatpakGeciciYolUyarisi(java.io.File(kokYolu.toString()))?.let { throw CliHatasi(it) }
        val depo = ortam.depo(kokYolu)
        var dosya = depo.olustur(
            ad = a.gerekli("--name"),
            aciklama = a.deger("--description").orEmpty(),
            ayetler = ayetler,
            tefsirler = tefsirler,
            // Verilmezse ayardaki varsayılan gruplama (Python yeni proje varsayılanı; Madde 70)
            gruplama = a.deger("--grouping")?.let(::gruplama) ?: ortam.ayarlar().varsayilanGruplama,
            kapakTuru = kapakTuru,
        )
        yaz("Proje oluşturuldu: ${dosya.yol}")
        // Python add_recent_project: özel yolda oluşturulan defter de recent ve --project <ad> ile bulunur
        defterKaydet(dosya.yol, disDefter = a.deger("--path") != null)
        yaz("  Ayet sayısı: ${dosya.defter.ayetler.size}, tefsir sayısı: ${dosya.defter.tefsirler.size}")
        yaz("  Gruplama: ${gruplamaAdi(dosya.defter.gruplama)} bazlı")
        if (kapakArg != "auto" && kapakArg != "yok") dosya = ozelKapak(depo, dosya, kapakArg)
        if (kapakArg == "auto") otomatikKapakYaz(dosya)
        if (a.bayrak("--no-download")) return 0
        return indirmeCikisKodu(indir(dosya.defter.ayetler, dosya.defter.sira, sessiz = true, defter = dosya.defter))
    }

    // --- recent ---

    private fun sonProjeler(a: Argumanlar): Int {
        val depo = ortam.depo()
        val ayarlar = ortam.ayarlar()
        // Kök altındakiler ve özel yolda açılmış/oluşturulmuş dış defterler; son açılma sırasıyla (Python recent)
        val dislar = ayarlar.disDefterler.map { it.toPath() }.filter { fs.metadataOrNull(it)?.isRegularFile == true }
        val acilma = ayarlar.sonAcilmalar
        val tumu = (depo.listele() + dislar).distinct()
        val sirali = tumu.withIndex().sortedWith(compareBy({ -(acilma[it.value.toString()] ?: Long.MIN_VALUE / 2) }, { it.index })).map { it.value }
        val defterler = sirali.map { tdp -> tdp to runCatching { depoIcin(tdp).ac(tdp).defter }.getOrNull() }
        if (a.bayrak("--json")) {
            jsonYaz(buildJsonArray {
                for ((tdp, d) in defterler) add(buildJsonObject {
                    put("name", d?.ad ?: tdp.name)
                    put("path", tdp.toString())
                    put("last_opened", acilma[tdp.toString()]?.let { kotlin.time.Instant.fromEpochMilliseconds(it).toString() })
                    put("updated", d?.guncellenme)
                    put("ayah_count", d?.ayetler?.size)
                    put("tafsir_count", d?.tefsirler?.size)
                })
            })
            return 0
        }
        if (defterler.isEmpty()) {
            yaz("Son proje kaydı yok.")
            return 0
        }
        for ((tdp, d) in defterler) {
            if (d == null) yaz("(okunamadı)  $tdp")
            else yaz("${d.ad}  $tdp  ${yerelTarih(d.guncellenme)}")
        }
        return 0
    }

    // --- sources / tafsirs / surahs ---

    private fun kaynaklar(a: Argumanlar): Int {
        val katalog = ortam.kaynaklar.katalog
        val sirali = katalog.kaynaklar.values.sortedBy { it.kimlik }
        if (a.bayrak("--json")) {
            // Python sources --json: katalogdaki bütün alanlar (url_pattern, cross_ref_keyword, request_delay...)
            val kayitlar = ortam.kaynaklar.yerelKaynaklar.kayitlar()
            jsonYaz(buildJsonObject {
                for (k in sirali) putJsonObject(k.kimlik) {
                    for ((alan, deger) in k.ham) put(alan, deger)
                    put("id", k.kimlik)
                    put("name", k.ad)
                    put("language", k.dil)
                    put("source_type", (k.ham["source_type"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: k.tur.jsonDegeri)
                    put("type", k.tur.jsonDegeri)
                    put("cross_ref_keyword", k.yonlendirmeKelimesi)
                    put("request_delay", buildJsonArray { add(JsonPrimitive(k.beklemeAraligi.first)); add(JsonPrimitive(k.beklemeAraligi.second)) })
                    put("enabled", k.etkin)
                    put("local", k.yerelMi)
                    kayitlar[k.kimlik]?.let { put("base_path", it.toString()) }
                    k.hata?.let { put("error", it) }
                }
            })
            return 0
        }
        yaz("Kaynaklar:")
        for (k in sirali) yaz("  ${k.kimlik}  ${k.ad}  [${k.dil}] (${if (k.etkin) "aktif" else "devre dışı"})")
        return 0
    }

    private fun tefsirler(a: Argumanlar): Int {
        val katalog = ortam.kaynaklar.katalog
        val sabitler = ortam.ayarlar().sabitTefsirler.toSet()
        val kaynak = a.deger("--source")
        val dil = a.deger("--language")
        val sonuc = katalog.tefsirler.values.sortedBy { it.kimlik }.filter { t ->
            (kaynak == null || t.kaynak == kaynak) &&
                (!a.bayrak("--pinned") || t.kimlik in sabitler) &&
                katalog.kaynak(t.kaynak)?.etkin != false &&
                (dil == null || t.dil == dil)
        }
        if (a.bayrak("--json")) {
            jsonYaz(buildJsonObject {
                for (t in sonuc) putJsonObject(t.kimlik) {
                    put("id", t.kimlik)
                    put("source_id", t.kaynak)
                    put("source_tefsir_id", t.kaynakTefsirKimligi)
                    put("name", t.ad)
                    put("author", t.yazar)
                    put("itikad", t.itikad)
                    put("amel", t.amel)
                    put("language", t.dil)
                    put("complete", t.tam)
                    if (t.not.isNotBlank()) put("note", t.not)
                    put("pinned", t.kimlik in sabitler)
                }
            })
            return 0
        }
        yaz("Tefsirler:")
        for (t in sonuc) {
            val kaynakAdi = katalog.kaynak(t.kaynak)?.ad ?: "?"
            val mezhep = mezhepEtiketi(t).takeIf { it.isNotEmpty() }?.let { " ($it)" }.orEmpty()
            val sabit = if (t.kimlik in sabitler) " [sabit]" else ""
            yaz("  ${t.kimlik}  ${t.ad}$mezhep - ${t.yazar.ifBlank { "?" }} ($kaynakAdi) [${t.dil.ifBlank { "?" }}]$sabit")
        }
        return 0
    }

    private fun sureler(a: Argumanlar): Int {
        val liste = (1..114).mapNotNull { Sureler.bul(it) }
        if (a.bayrak("--json")) {
            jsonYaz(buildJsonArray {
                for (s in liste) add(buildJsonObject {
                    put("no", s.no)
                    put("name", s.masaustuAdi)
                    put("display_name", s.ad)
                    put("ayah_count", s.ayetSayisi)
                    put("revelation", s.nuzul.jsonDegeri)
                })
            })
            return 0
        }
        yaz("Sureler:")
        for (s in liste) yaz("  ${s.no.toString().padStart(3)}  ${s.ad}  (${s.ayetSayisi} ayet, ${s.nuzul.jsonDegeri})")
        return 0
    }

    // --- kaynak ---

    private fun yerelKaynak(a: Argumanlar): Int {
        val k = ortam.kaynaklar
        when (a.yol[1]) {
            "listele" -> {
                val liste = k.yerelKaynaklariListele()
                if (a.bayrak("--json")) {
                    // Python kaynak listele --json: kimlik anahtarlı sözlük
                    val kayitlar = k.yerelKaynaklar.kayitlar()
                    jsonYaz(buildJsonObject {
                        for (t in liste) putJsonObject(t.kimlik) {
                            put("id", t.kimlik)
                            put("name", t.ad)
                            put("language", t.dil)
                            put("base_path", (kayitlar[t.kimlik]?.toString() ?: t.yerelKlasor).orEmpty())
                            put("enabled", t.etkin && t.hata == null)
                            put("error", t.hata.orEmpty())
                            put("tefsirs", buildJsonArray {
                                for (tid in k.katalog.tefsirler.values.filter { it.kaynak == t.kimlik }.map { it.kimlik }.sorted()) add(JsonPrimitive(tid))
                            })
                        }
                    })
                    return 0
                }
                if (liste.isEmpty()) {
                    yaz("Yerel kaynak yok.")
                } else {
                    yaz("Yerel kaynaklar:")
                    for (t in liste) {
                        yaz("  ${t.kimlik}  ${t.ad}  [${t.dil}]  ${t.yerelKlasor.orEmpty()}" + (t.hata?.let { "  (HATA: $it)" } ?: ""))
                    }
                }
            }
            "ekle" -> {
                val f = File(dosyaYolu(a.gerekli("--yerel")).toString())
                val tur = when {
                    f.isDirectory -> KaynakSecimTuru.KLASOR
                    f.isFile && f.name.lowercase().endsWith(".zip") -> KaynakSecimTuru.ZIP
                    f.exists() -> throw CliHatasi("Depo bir klasör ya da ZIP dosyası olmalı: $f")
                    else -> throw CliHatasi("Depo bulunamadı: $f")
                }
                // Klasör yerinde bağlanır (kopyalanmaz); ZIP sabit adlı klasöre açılır, yeniden eklenince güncellenir
                val hedef = ortam.platform.yerelKaynakKlasoru / "depo"
                val kok = runBlocking { ortam.platform.kaynakDeposunuAktar(f, tur, hedef) }
                val oncekiler = k.yerelKaynaklar.kayitlar()
                val kimlik = try {
                    k.yerelKaynakEkle(kok)
                } catch (e: Throwable) {
                    // Yalnız bu komutun yeni açtığı ZIP klasörü silinir; kullanıcının klasörüne dokunulmaz
                    if (tur == KaynakSecimTuru.ZIP && oncekiler.values.none { it == kok }) runCatching { fs.deleteRecursively(kok) }
                    throw e
                }
                yaz("Yerel kaynak eklendi: $kimlik ${k.katalog.kaynak(kimlik)?.ad.orEmpty()}".trimEnd())
                val tefsirSayisi = k.katalog.tefsirler.values.count { it.kaynak == kimlik }
                yaz("  Tefsir sayısı: $tefsirSayisi, konum: $kok" + if (tur == KaynakSecimTuru.KLASOR) " (yerinde bağlandı)" else "")
            }
            "sil" -> {
                val kimlik = a.konum("id")
                val yol = k.yerelKaynaklar.kayitlar()[kimlik]
                if (!k.yerelKaynakSil(kimlik)) throw CliHatasi("Yerel kaynak bulunamadı: $kimlik")
                yaz("Yerel kaynak kayıttan çıkarıldı: $kimlik")
                // Arayüzdeki gibi: yalnız uygulamanın kendi kopyası silinir, kullanıcının başka yerdeki deposuna dokunulmaz
                val kopyaKoku = ortam.platform.yerelKaynakKlasoru
                if (yol != null && PaylasimDenetimi.altindaMi(yol.normalized(), kopyaKoku.normalized())) {
                    runCatching { fs.deleteRecursively(yol) }
                        .onSuccess { yaz("Kopya silindi: $yol") }
                        .onFailure { cikti.hata("Uyarı: kopya silinemedi: $yol (${it.message})") }
                }
            }
        }
        return 0
    }

    // --- pin ---

    private fun sabitler(a: Argumanlar): Int {
        val ayarlar = ortam.ayarlar()
        when (a.yol[1]) {
            "list" -> {
                val katalog = ortam.kaynaklar.katalog
                if (a.bayrak("--json")) {
                    jsonYaz(JsonArray(ayarlar.sabitTefsirler.map { JsonPrimitive(it) }))
                    return 0
                }
                if (ayarlar.sabitTefsirler.isEmpty()) {
                    yaz("Sabit tefsir yok.")
                    return 0
                }
                yaz("Sabit tefsirler:")
                for (t in ayarlar.sabitTefsirler) yaz("  $t  ${katalog.tefsir(t)?.ad ?: "(bilinmeyen)"}")
            }
            "add" -> {
                val ids = tefsirKimlikleri(a.konum("ids").ifBlank { throw CliHatasi("Tefsir kimliği verin") })
                ortam.ayarlariKaydet(ayarlar.copy(sabitTefsirler = (ayarlar.sabitTefsirler + ids).distinct()))
                yaz("Sabitlendi: ${ids.joinToString(", ")}")
            }
            "remove" -> {
                // Bilinmeyen ya da sabit olmayan kimlik sessizce başarılı sayılmaz (Python pin remove)
                val ids = tefsirKimlikleri(a.konum("ids").ifBlank { throw CliHatasi("Tefsir kimliği verin") })
                val sabitDegil = ids.filter { it !in ayarlar.sabitTefsirler }
                if (sabitDegil.isNotEmpty()) throw CliHatasi("Zaten sabit değil: ${sabitDegil.joinToString(", ")}")
                ortam.ayarlariKaydet(ayarlar.copy(sabitTefsirler = ayarlar.sabitTefsirler - ids.toSet()))
                yaz("Sabitten çıkarıldı: ${ids.joinToString(", ")}")
            }
        }
        return 0
    }

    // --- project ---

    private fun proje(a: Argumanlar): Int {
        // Silme defteri açmadan yapılır: bozuk defter de silinebilmeli
        if (a.yol[1] == "delete") {
            val tdp = defterBul(a.gerekli("--project"))
            // Sahiplik gerçek defter köküne göre denetlenir; kök dışındaki klasör içerik denetiminden geçmeli
            return projeyiSil(ortam.depo(), tdp, a.bayrak("--yes"))
        }
        val (depo, dosya) = defterAc(a.gerekli("--project"))
        val d = dosya.defter
        fun kaydet(yeni: Defter): DefterDosyasi = depo.kaydet(dosya, yeni)

        when (a.yol[1]) {
            "info" -> projeBilgisi(dosya, a.bayrak("--json"))
            "set" -> {
                var yeni = d
                var degisti = false
                a.deger("--name")?.let {
                    yeni = yeni.copy(ad = DefterJson.temizMetin(it, DefterJson.EN_UZUN_METIN))
                    degisti = true
                    yaz("Ad güncellendi: ${yeni.ad}")
                }
                a.deger("--description")?.let {
                    yeni = yeni.copy(aciklama = DefterJson.temizAciklama(it))
                    degisti = true
                    yaz("Açıklama güncellendi.")
                }
                a.deger("--grouping")?.let {
                    yeni = yeni.copy(gruplama = gruplama(it))
                    degisti = true
                    yaz("Gruplama modu: $it bazlı")
                }
                val kapakArg = a.deger("--cover")
                if (!degisti && kapakArg == null) {
                    throw CliHatasi("Değiştirilecek bir ayar verilmedi. --name, --description, --grouping veya --cover kullanın.")
                }
                var son = if (degisti) kaydet(yeni) else dosya
                if (kapakArg != null) son = kapakAyarla(depo, son, kapakArg)
                yaz("Proje kaydedildi.")
            }
            "add-ayahs" -> {
                val ayetler = ayetleriCoz(a.gerekli("--ayahs"))
                kaydet(d.ayetEkle(ayetler))
                yaz("${ayetler.size} ayet eklendi.")
                if (!a.bayrak("--no-download")) return indirmeCikisKodu(indir(ayetler, d.sira, sessiz = true, defter = d))
            }
            "remove-ayahs" -> {
                val ayetler = ayetleriCoz(a.gerekli("--ayahs"))
                var yeni = d.ayetCikar(ayetler)
                // İlgili listeleme dışı kayıtları da temizle
                for (t in yeni.sira) for ((sure, liste) in ayetler.groupBy { it.sure }) {
                    yeni = yeni.yokSaymayiKaldir(t, sure, liste.map { it.ayet })
                }
                kaydet(yeni)
                yaz("${ayetler.size} ayet çıkarıldı.")
            }
            "add-tafsirs" -> {
                val ids = tefsirKimlikleri(a.deger("--tafsirs"))
                val yeni = kaydet(d.tefsirEkle(ids)).defter
                yaz("Eklendi: ${ids.joinToString(", ")}")
                if (!a.bayrak("--no-download")) return indirmeCikisKodu(indir(yeni.ayetler, ids, sessiz = true, defter = yeni))
            }
            "remove-tafsirs" -> {
                // Katalogda olmayan kimlik hata verir; defterde olmayan kimlik de bildirilir (Python resolve_tafsir_ids)
                val ids = tefsirKimlikleri(a.gerekli("--tafsirs"))
                val defterdeYok = ids.filter { it !in d.tefsirler }
                if (defterdeYok.isNotEmpty()) throw CliHatasi("Projede olmayan tefsir kimlikleri: ${defterdeYok.joinToString(", ")}")
                kaydet(d.tefsirCikar(ids))
                yaz("Çıkarıldı: ${ids.joinToString(", ")}")
            }
            "order" -> {
                val ids = a.gerekli("--tafsirs").split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val mevcut = d.tefsirler.toSet()
                if (ids.toSet() != mevcut || ids.size != ids.toSet().size) {
                    throw CliHatasi("Sıralama listesi projedeki tefsirlerin tamamını içermeli. Projedekiler: ${mevcut.sorted().joinToString(", ")}")
                }
                kaydet(d.tefsirSirasiniAyarla(ids))
                yaz("Tefsir sıralaması güncellendi.")
            }
            "ignore", "unignore" -> {
                val tefsir = a.gerekli("--tafsir")
                if (tefsir !in d.tefsirler) throw CliHatasi("Tefsir projede yok: $tefsir")
                val ayetler = ayetleriCoz(a.gerekli("--ayahs"))
                var yeni = d
                for ((sure, liste) in ayetler.groupBy { it.sure }) {
                    val nolar = liste.map { it.ayet }
                    yeni = if (a.yol[1] == "ignore") yeni.yokSay(tefsir, sure, nolar) else yeni.yokSaymayiKaldir(tefsir, sure, nolar)
                }
                kaydet(yeni)
                val eylem = if (a.yol[1] == "ignore") "listeleme dışı bırakıldı" else "tekrar listelenecek"
                yaz("${ayetler.size} ayet $tefsir için $eylem.")
            }
            "download" -> return indirmeCikisKodu(indir(d.ayetler, d.sira, defter = d))
        }
        return 0
    }

    private fun projeBilgisi(dosya: DefterDosyasi, jsonMu: Boolean) {
        val d = dosya.defter
        val katalog = ortam.kaynaklar.katalog
        if (jsonMu) {
            jsonYaz(buildJsonObject {
                put("path", dosya.yol.toString())
                put("name", d.ad)
                put("description", d.aciklama)
                put("grouping_mode", d.gruplama.jsonDegeri)
                putJsonObject("cover_settings") {
                    put("type", d.kapak.tur.jsonDegeri)
                    put("custom_path", d.kapak.ozelDosya)
                }
                put("ayah_count", d.ayetler.size)
                putJsonArray("ayahs") {
                    for (r in d.ayetler) add(buildJsonObject { put("surah", r.sure); put("ayah", r.ayet) })
                }
                putJsonArray("tafsirs") { d.sira.forEach { add(JsonPrimitive(it)) } }
                putJsonObject("ignores") {
                    for ((t, sureler) in d.yokSayilanlar) putJsonObject(t) {
                        for ((sure, k) in sureler) when (k) {
                            SureYokSayma.TumSure -> put(sure.toString(), "*")
                            is SureYokSayma.Ayetler -> putJsonArray(sure.toString()) { k.ayetler.sorted().forEach { add(JsonPrimitive(it)) } }
                        }
                    }
                }
                putJsonArray("crossref_ignored") { d.yokSayilanYonlendirmeler.forEach { add(JsonPrimitive(it)) } }
            })
            return
        }
        yaz("Proje: ${d.ad}")
        yaz("  Dosya: ${dosya.yol}")
        yaz("  Açıklama: ${d.aciklama.ifBlank { "(yok)" }}")
        yaz("  Gruplama: ${gruplamaAdi(d.gruplama)} bazlı")
        yaz("  Kapak: ${d.kapak.tur.jsonDegeri}")
        yaz("  Ayet sayısı: ${d.ayetler.size}")
        yaz("  Tefsirler:")
        for (t in d.sira) yaz("    $t  ${katalog.tefsir(t)?.ad ?: "(bilinmeyen)"}")
        if (d.yokSayilanlar.isNotEmpty()) {
            yaz("  Listeleme dışı kayıtlar:")
            for ((t, sureler) in d.yokSayilanlar) for ((sure, k) in sureler) {
                val deger = when (k) {
                    SureYokSayma.TumSure -> "tüm sure"
                    is SureYokSayma.Ayetler -> k.ayetler.sorted().joinToString(", ")
                }
                yaz("    $t - Sure $sure: $deger")
            }
        }
        if (dosya.saltOkunur) yaz("  (Daha yeni bir sürümle yazılmış; salt okunur)")
    }

    private fun projeyiSil(depo: DefterDeposu, tdp: Path, onayli: Boolean): Int {
        val ad = runCatching { depo.ac(tdp).defter.ad }.getOrNull()?.ifBlank { null } ?: tdp.name
        val klasor = tdp.parent ?: tdp
        val sahipli = depo.klasorSahipliMi(tdp)
        val bildiri = if (sahipli) {
            "'$ad' projesi ve dizini silinecek: $klasor"
        } else {
            "Proje dizini uygulamaya ait görünmüyor (başka dosyalar içeriyor olabilir). Yalnızca proje dosyası silinecek: $tdp"
        }
        if (!onayli) {
            yaz(bildiri)
            yaz("Onaylıyor musunuz? [e/H]: ")
            val yanit = girdi()?.trim()?.lowercase().orEmpty()
            if (yanit != "e" && yanit != "evet") {
                yaz("İptal edildi.")
                return 0
            }
        }
        val silinen = when (depo.sil(tdp)) {
            DefterDeposu.SilmeSonucu.KLASOR -> klasor
            DefterDeposu.SilmeSonucu.DOSYA -> tdp
            null -> throw CliHatasi("Proje dosyası bulunamadı: $tdp")
        }
        yaz("Proje silindi: $ad ($silinen)")
        return 0
    }

    // --- cover ---

    private fun kapakAyarla(depo: DefterDeposu, dosya: DefterDosyasi, arg: String): DefterDosyasi = when (arg) {
        "auto" -> depo.kaydet(dosya, dosya.defter.copy(kapak = KapakAyari(KapakTuru.OTOMATIK))).also {
            yaz("Kapak: otomatik")
            otomatikKapakYaz(it)
        }
        "yok" -> depo.kaydet(dosya, dosya.defter.copy(kapak = KapakAyari(KapakTuru.YOK))).also { yaz("Kapak: yok") }
        else -> ozelKapak(depo, dosya, arg)
    }

    /** Otomatik kapağı defter klasörüne auto_cover.png olarak yazar (Python cover/new --cover auto). */
    private fun otomatikKapakYaz(dosya: DefterDosyasi) {
        val uretici = ortam.platform.kapakUretici ?: return
        val png = runCatching { runBlocking { OtomatikKapak.png(uretici, fs, dosya.defter.ad, dosya.defter.aciklama, dosya.klasor) } }.getOrNull()
        if (png != null && OtomatikKapak.kaydet(fs, dosya.klasor, png)) yaz("Otomatik kapak oluşturuldu: ${dosya.klasor / OtomatikKapak.DOSYA}")
        else cikti.hata("Uyarı: otomatik kapak dosyası yazılamadı.")
    }

    /** Resmi doğrulayıp defter klasörüne benzersiz adla kopyalar ve deftere işler. */
    private fun ozelKapak(depo: DefterDeposu, dosya: DefterDosyasi, resim: String): DefterDosyasi {
        val yol = dosyaYolu(resim)
        if (fs.metadataOrNull(yol)?.isRegularFile != true) throw CliHatasi("Kapak resmi bulunamadı: $resim")
        val bayt = KapakDosyasi.sinirliOku(fs, yol)
        val gorsel = KapakDosyasi.dogrula(ortam.platform.kapakUretici, bayt)
            ?: throw CliHatasi("Kapak resmi okunamadı (PNG ya da JPEG olmalı): $resim")
        var son = dosya
        var kayitHatasi: Throwable? = null
        val ad = runBlocking {
            KapakDosyasi.degistir(fs, dosya.klasor, gorsel, dosya.defter.kapak.ozelDosya) { ad ->
                try {
                    son = depo.kaydet(son, son.defter.copy(kapak = KapakAyari(KapakTuru.OZEL, ad)))
                    true
                } catch (e: Exception) {
                    kayitHatasi = e
                    false
                }
            }
        }
        kayitHatasi?.let { throw it }
        if (ad == null) throw CliHatasi("Kapak kaydedilemedi")
        yaz("Kapak: özel ($ad)")
        return son
    }

    private fun kapak(a: Argumanlar): Int {
        val (depo, dosya) = defterAc(a.gerekli("--project"))
        kapakAyarla(depo, dosya, a.deger("--image") ?: "auto")
        return 0
    }

    // --- crossref ---

    private fun supheMetni(s: SupheSebebi): String = when (s) {
        SupheSebebi.DIPNOT -> "Köşeli çift parantez içindeki dipnotta geçiyor"
        SupheSebebi.KITAP_ADI -> "Sayıdan önce tırnak içinde kitap adı var"
        SupheSebebi.CILT_SAYFA -> "Sayıdan sonra cilt bölü sayfa ayracı var"
    }

    private fun atifJson(r: BulunanYonlendirme, yokSayildi: Boolean) = buildJsonObject {
        put("no", r.sira)
        put("id", r.kimlik)
        put("ref_id", r.kimlik)
        put("ignored", yokSayildi)
        put("tafsir_id", r.tefsir)
        put("tafsir_name", r.tefsirAdi)
        put("surah", r.sure)
        put("ayah", r.ayet)
        put("ref_ayah", r.hedefAyet)
        put("in_project", r.defterdeMi)
        put("suspicious", r.supheli)
        put("suspicion_reason", r.supheSebebi?.kod.orEmpty())
        put("suspicion_note", r.supheSebebi?.let(::supheMetni).orEmpty())
        put("snippet", r.parca)
        put("context", r.baglam)
        put("redirect_only", r.tamYonlendirme)
        put("target_not_in_source", r.hedefKaynaktaYok)
    }

    /** --only değeri: sıra numarası, aralık (3-7) ya da kimlik (Python parse_only_spec). */
    fun secimiCoz(belirtim: String, atiflar: List<BulunanYonlendirme>): List<BulunanYonlendirme> {
        val siradan = atiflar.associateBy { it.sira }
        val kimlikten = atiflar.associateBy { it.kimlik }
        val secilen = linkedMapOf<String, BulunanYonlendirme>()
        for (ham in belirtim.split(",")) {
            val p = ham.trim()
            if (p.isEmpty()) continue
            kimlikten[p]?.let { secilen.putIfAbsent(it.kimlik, it); continue }
            val aralik = Regex("""^(\d+)-(\d+)$""").find(p)
            when {
                aralik != null -> {
                    val (bas, son) = aralik.destructured
                    val bulunan = (bas.toInt()..son.toInt()).mapNotNull { siradan[it] }
                    if (bulunan.isEmpty()) throw CliHatasi("--only: $p aralığında atıf yok.")
                    bulunan.forEach { secilen.putIfAbsent(it.kimlik, it) }
                }
                p.all { it.isDigit() } -> {
                    val r = siradan[p.toInt()] ?: throw CliHatasi("--only: $p numaralı atıf yok.")
                    secilen.putIfAbsent(r.kimlik, r)
                }
                else -> throw CliHatasi("--only: tanınmayan değer: $p")
            }
        }
        return secilen.values.toList()
    }

    private fun yonlendirme(a: Argumanlar): Int {
        val (depo, acilan) = defterAc(a.gerekli("--project"))
        var dosya = acilan
        val jsonMu = a.bayrak("--json")
        jsonKipi = jsonMu
        val yokSay = a.degerler("--ignore")
        val geriAl = a.degerler("--unignore")

        // Yok sayma ve geri alma tarama gerektirmez
        if (yokSay.isNotEmpty() || geriAl.isNotEmpty()) {
            var d = dosya.defter
            yokSay.forEach { d = d.yonlendirmeyiYokSay(it, true) }
            geriAl.forEach { d = d.yonlendirmeyiYokSay(it, false) }
            depo.kaydet(dosya, d)
            val sonuc = yokSay.map { it to true } + geriAl.map { it to false }
            if (jsonMu) {
                jsonYaz(buildJsonArray {
                    for ((id, y) in sonuc) add(buildJsonObject { put("ref_id", id); put("ignored", y) })
                })
            } else {
                for ((id, y) in sonuc) yaz((if (y) "Yok sayıldı: " else "Yok sayma geri alındı: ") + id)
            }
            return 0
        }

        // Kaynak başına arama kelimesi (defterin crossref_keywords ayarı): KAYNAK=kelime1,kelime2
        val kelimeler = a.degerler("--keyword")
        val sifirlanan = a.degerler("--reset-keyword")
        if (kelimeler.isNotEmpty() || sifirlanan.isNotEmpty()) {
            var yeni = dosya.defter
            for (kv in kelimeler) {
                val esit = kv.indexOf('=')
                if (esit <= 0) throw CliHatasi("--keyword KAYNAK=kelime biçiminde olmalı: $kv")
                val kaynak = kv.substring(0, esit).trim()
                if (ortam.kaynaklar.katalog.kaynak(kaynak) == null) throw CliHatasi("Bilinmeyen kaynak: $kaynak")
                yeni = yeni.yonlendirmeKelimesiAyarla(kaynak, kv.substring(esit + 1))
                if (!jsonMu) yaz("Arama kelimesi ($kaynak): ${yeni.yonlendirmeKelimeleri[kaynak].orEmpty().ifEmpty { "(boş: taranmaz)" }}")
            }
            for (kaynak in sifirlanan) {
                yeni = yeni.yonlendirmeKelimesiAyarla(kaynak.trim(), null)
                if (!jsonMu) yaz("Arama kelimesi varsayılana döndü: ${kaynak.trim()}")
            }
            dosya = depo.kaydet(dosya, yeni)
        }

        val d = dosya.defter
        val k = ortam.kaynaklar
        if (!jsonMu) yaz("Çapraz referanslar taranıyor...")
        val atiflar = YonlendirmeTaramasi(k.icerikOkuyucu(), k.katalog, ortam.ayarlar().yonlendirmeKelimeleri).tara(d)

        // İçeriği yalnız yönlendirmeden ibaret ayetleri atfı veren tefsirde yok say
        if (a.bayrak("--ignore-redirect-only")) {
            val sonuc = d.tamYonlendirmeleriYokSay(atiflar)
            if (sonuc.yokSayilanlar.isNotEmpty()) depo.kaydet(dosya, sonuc.defter)
            if (jsonMu) {
                jsonYaz(buildJsonObject {
                    put("ignored", JsonArray(sonuc.yokSayilanlar.map { atifJson(it, false) }))
                    put("skipped", JsonArray(sonuc.atlananlar.map { atifJson(it, false) }))
                })
            } else {
                for (r in sonuc.yokSayilanlar) yaz("Yok sayıldı: ${r.tefsirAdi}: Sure ${r.sure} Ayet ${r.ayet} (yalnız Ayet ${SayiEki.yonelme(r.hedefAyet)} yönlendiriyor)")
                for (r in sonuc.atlananlar) {
                    yaz("Atlandı: ${r.tefsirAdi}: Sure ${r.sure} Ayet ${r.ayet} → Ayet ${r.hedefAyet} (${if (r.hedefKaynaktaYok) "hedef ayetin tefsiri kaynakta yok" else "hedef ayet bu tefsirde yok ya da o da yalnız yönlendirme"})")
                }
                yaz("${sonuc.yokSayilanlar.size} ayet yok sayıldı, ${sonuc.atlananlar.size} ayet atlandı.")
            }
            return 0
        }
        val dahil = a.bayrak("--include-ignored")
        val gorunen = if (dahil) atiflar else d.yokSayilmayanYonlendirmeler(atiflar)
        val gizlenen = atiflar.size - gorunen.size
        val eksik = gorunen.filter { !it.defterdeMi }

        if (jsonMu) {
            jsonYaz(JsonArray(gorunen.map { atifJson(it, d.yonlendirmeYokSayildiMi(it.kimlik)) }))
        } else {
            if (gizlenen > 0) yaz("$gizlenen yok sayılmış referans gizlendi; görmek için --include-ignored kullanın.")
            if (gorunen.isEmpty()) {
                yaz("Çapraz referans bulunamadı.")
                return 0
            }
            yaz("${gorunen.size} referans bulundu (${eksik.size} tanesi projede yok, ${gorunen.count { it.supheli }} tanesi şüpheli):")
            for (r in gorunen) {
                var durum = if (r.defterdeMi) "projede" else "EKSİK"
                if (r.supheli) durum += ", şüpheli"
                if (d.yonlendirmeYokSayildiMi(r.kimlik)) durum += ", yok sayılmış"
                yaz("  [${r.sira}] ${r.tefsirAdi}: Sure ${r.sure} Ayet ${r.ayet} → Ayet ${r.hedefAyet} [$durum]")
                yaz("      kimlik: ${r.kimlik}")
                r.supheSebebi?.let { yaz("      şüphe sebebi: ${supheMetni(it)}") }
                if (r.tamYonlendirme && !r.supheli) yaz("      ayetin içeriği yalnız bu yönlendirme (--ignore-redirect-only ile toplu yok sayılır)")
                if (r.parca.isNotEmpty()) yaz("      \"${r.parca}\"")
            }
        }

        if (!a.bayrak("--apply")) {
            if (eksik.isNotEmpty() && !jsonMu) {
                yaz(
                    "Eksik ayetleri eklemek için --apply kullanın. Tek tek seçmek için --apply --only 3,7,12 " +
                        "(numaralar ya da kimlikler). Bağlamın tamamını görmek için --json kullanın.",
                )
            }
            return 0
        }

        val secilen = a.deger("--only")?.let { secimiCoz(it, gorunen) }
        val sonuc = d.yonlendirmeleriUygula(gorunen, secilen, yokSayilanlariDahilEt = dahil)
        for (r in sonuc.zatenGorunenler) yaz("Zaten projede: [${r.sira}] Sure ${r.sure} Ayet ${r.hedefAyet}")
        if (sonuc.atlananSupheliler.isNotEmpty()) {
            yaz(
                "${sonuc.atlananSupheliler.size} şüpheli atıf atlandı; eklemek için --only ile numarasını verin: " +
                    sonuc.atlananSupheliler.joinToString(", ") { it.sira.toString() },
            )
        }
        if (sonuc.eklenenAyetler.isEmpty()) {
            yaz("Eklenecek eksik referans yok.")
            return 0
        }
        depo.kaydet(dosya, sonuc.defter)
        yaz("${sonuc.eklenenAyetler.size} referans ayeti eklendi (yalnızca referans veren tefsirlerde listelenir).")
        if (a.bayrak("--no-download")) return 0
        // Eklenen ayet yalnız atıf veren tefsirlerde listelenir; ötekiler için indirmek boşa iş olur.
        var kod = 0
        val tefsireGore = sonuc.eklenenAyetler.groupBy { sonuc.verenTefsirler[it].orEmpty() }
        for ((verenler, ayetler) in tefsireGore) {
            val tefsirler = sonuc.defter.sira.filter { it in verenler }
            if (tefsirler.isEmpty()) continue
            kod = maxOf(kod, indirmeCikisKodu(indir(ayetler, tefsirler, sessiz = true, defter = sonuc.defter)))
        }
        return kod
    }

    // --- export ---

    private fun disaAktar(a: Argumanlar): Int {
        val (_, dosya) = defterAc(a.gerekli("--project"))
        val bicim = DisaAktarmaBicimi.jsondan(a.gerekli("--format")) ?: throw CliHatasi("Bilinmeyen biçim")
        val ayarlar = ortam.ayarlar()
        var d = dosya.defter
        var da = d.disaAktarma
        if (a.bayrak("--no-toc")) {
            da = da.copy(pdf = da.pdf.copy(icindekiler = false), html = da.html.copy(icindekiler = false), epub = da.epub.copy(icindekiler = false))
        }
        if (a.bayrak("--no-embed-font")) {
            if (bicim != DisaAktarmaBicimi.HTML) cikti.hata("Uyarı: --no-embed-font yalnız HTML çıktısında geçerlidir.")
            da = da.copy(html = da.html.copy(yaziTipiGom = false))
        }
        a.deger("--font-size")?.let { ham ->
            val boyut = ham.toIntOrNull()?.takeIf { it in PdfAyarlari.EN_KUCUK_YAZI..PdfAyarlari.EN_BUYUK_YAZI }
                ?: throw CliHatasi("--font-size ${PdfAyarlari.EN_KUCUK_YAZI} ile ${PdfAyarlari.EN_BUYUK_YAZI} arasında bir tam sayı olmalı: $ham")
            if (bicim != DisaAktarmaBicimi.PDF) cikti.hata("Uyarı: --font-size yalnız PDF çıktısında geçerlidir.")
            da = da.copy(pdf = da.pdf.copy(yaziBoyutu = boyut))
        }
        val kapaksiz = a.bayrak("--no-cover")
        if (kapaksiz) da = da.copy(pdf = da.pdf.copy(kapak = false), epub = da.epub.copy(kapak = false))
        d = d.copy(disaAktarma = da)

        val temaArg = a.deger("--pdf-theme") ?: a.deger("--pdf-tema")?.let { mapOf("acik" to "light", "koyu" to "dark", "ikisi" to "both")[it] }
        if (temaArg != null && bicim != DisaAktarmaBicimi.PDF) cikti.hata("Uyarı: --pdf-theme yalnız PDF çıktısında geçerlidir.")
        val tema = temaArg?.let { PdfTema.ayardan(it) } ?: ayarlar.pdfTema

        val istek = DisaAktarmaIstegi(
            bicimler = setOf(bicim),
            gruplama = d.gruplama,
            pdfTema = tema,
            kapak = if (kapaksiz) KapakAyari(KapakTuru.YOK) else d.kapak,
            belgeDili = ayarlar.dil.etiket,
            eksikIcerigeIzin = true,
            tekrarlariBirlestir = !(a.bayrak("--birlestirme") || a.bayrak("--no-merge")),
        )
        val cikisArg = a.deger("--output")?.let(::dosyaYolu)
        if (cikisArg != null) cikisHedefleriniDenetle(dosya, bicim, cikisHedefleri(cikisArg, bicim, tema))
        // --output verilirse önce yanındaki geçici klasöre üretilir, sonra istenen ada taşınır
        val cikisKlasoru = cikisArg?.let { (it.parent ?: it) / ".tefsir-defteri-${System.nanoTime()}" } ?: dosya.disaAktarmaKlasoru
        val aktarici = DisaAktarici(fs, ortam.kaynaklar, ortam.platform)
        try {
            val sonuc = runBlocking { aktarici.uretAyrintili(d, cikisKlasoru, dosya.klasor, istek) }
            val oz = sonuc.icerik
            if (oz.eksik > 0) cikti.hata("Uyarı: ${oz.eksik} bölüm indirilmemiş; önce 'project download' çalıştırın.")
            if (oz.hatali > 0) cikti.hata("Uyarı: ${oz.hatali} bölüm okunamadı.")
            val yazilanlar = if (cikisArg == null) {
                sonuc.yazilanlar
            } else {
                fs.createDirectories(cikisArg.parent ?: cikisArg)
                val hedefler = cikisHedefleri(cikisArg, bicim, tema)
                sonuc.dosyalar.filter { it.basarili }.map { ds ->
                    val uretilen = ds.yol
                    // "İkisi" seçildiğinde koyu PDF verilen adın "-koyu" ekli kardeşine gider;
                    // tek tema seçildiğinde kullanıcının verdiği ad olduğu gibi kullanılır.
                    // Eşleme dosya adına değil üretimin bildirdiği temaya göredir: adı
                    // zaten "-koyu" ile biten defterde açık PDF koyunun üstüne yazılmaz.
                    val hedef = if (hedefler.size > 1 && ds.tema == PdfTema.KOYU) hedefler[1] else hedefler[0]
                    if (fs.exists(hedef)) fs.delete(hedef)
                    fs.atomicMove(uretilen, hedef)
                    hedef
                }
            }
            for (y in yazilanlar) yaz("Dışa aktarıldı: $y")
            if (sonuc.hatalilar.isNotEmpty()) {
                throw CliHatasi(
                    "Dışa aktarma başarısız: " +
                        sonuc.hatalilar.joinToString("; ") { "${it.yol.name}: ${it.hata?.message ?: it.hata?.let { h -> h::class.simpleName }}" },
                )
            }
        } finally {
            if (cikisArg != null) runCatching { fs.deleteRecursively(cikisKlasoru) }
        }
        return 0
    }

    /** --output ile istenen hedef dosyalar: "ikisi" temasında ikinci öge koyu PDF'tir. */
    private fun cikisHedefleri(cikis: Path, bicim: DisaAktarmaBicimi, tema: PdfTema): List<Path> =
        if (bicim == DisaAktarmaBicimi.PDF && tema == PdfTema.IKISI) listOf(cikis, PdfTema.koyuYol(cikis)) else listOf(cikis)

    /**
     * Dışa aktarma hedefi yalnız yeni bir yol ya da var olan sıradan bir
     * dosya olabilir. Klasörün, defterin kendi dosyasının ve defter
     * klasöründeki başka türden dosyaların (yedek, kapak, ayar) üzerine
     * asla yazılmaz; defter klasöründe yalnız aynı biçimde önceki bir
     * çıktının yerine yazılabilir.
     */
    private fun cikisHedefleriniDenetle(dosya: DefterDosyasi, bicim: DisaAktarmaBicimi, hedefler: List<Path>) {
        fun gercek(p: Path): File = runCatching { p.toFile().canonicalFile }.getOrElse { p.toFile().absoluteFile }
        val defterKlasoru = gercek(dosya.klasor)
        val defterDosyasi = gercek(dosya.yol)
        val disaAktarma = gercek(dosya.disaAktarmaKlasoru)
        for (hedef in hedefler) {
            val g = gercek(hedef)
            if (g == defterDosyasi) {
                throw CliHatasi("Çıktı yolu defterin kendi dosyası olamaz: $hedef")
            }
            val meta = fs.metadataOrNull(hedef) ?: continue
            if (meta.isDirectory) {
                throw CliHatasi("Çıktı yolu bir klasör; dosya adı verin (örnek: $hedef/kitap.epub)")
            }
            if (!meta.isRegularFile) throw CliHatasi("Çıktı yolu sıradan bir dosya değil: $hedef")
            val oncekiCikti = g.extension.equals(bicim.jsonDegeri, ignoreCase = true)
            if (g.startsWith(defterKlasoru) && !g.startsWith(disaAktarma) && !oncekiCikti) {
                throw CliHatasi("Defter klasöründeki var olan bir dosyanın üzerine yazılamaz: $hedef")
            }
        }
    }

    // --- cache ---

    private fun sureListesi(metin: String): List<Int> {
        val sonuc = mutableListOf<Int>()
        for (ham in metin.split(",")) {
            val p = ham.trim()
            if (p.isEmpty()) continue
            val (bas, son) = if ("-" in p) {
                val (x, y) = p.split("-", limit = 2)
                (x.trim().toIntOrNull() ?: throw CliHatasi("Geçersiz sure listesi: $p")) to
                    (y.trim().toIntOrNull() ?: throw CliHatasi("Geçersiz sure listesi: $p"))
            } else {
                val n = p.toIntOrNull() ?: throw CliHatasi("Geçersiz sure listesi: $p")
                n to n
            }
            if (bas > son) throw CliHatasi("Geçersiz sure aralığı: $p")
            for (no in bas..son) {
                if (Sureler.bul(no) == null) throw CliHatasi("Sure numarası 1 ile 114 arasında olmalı: $no")
                sonuc += no
            }
        }
        if (sonuc.isEmpty()) throw CliHatasi("Sure listesi boş.")
        return sonuc.distinct()
    }

    private fun onbellek(a: Argumanlar): Int {
        val k = ortam.kaynaklar
        var islem = false
        if (a.bayrak("--info")) {
            islem = true
            val boyut = k.onbellek.boyut()
            yaz("Önbellek: ${k.onbellek.kok}")
            yaz("  Dosya sayısı: ${k.onbellek.dosyaSayisi()}")
            yaz("  Boyut: ${"%.1f".format(boyut / (1024.0 * 1024.0))} MB")
            // Python gibi bilgi verildikten sonra başka işlem yapılmaz (Madde 70)
            return 0
        }
        if (a.bayrak("--clear")) {
            islem = true
            val kalan = k.onbellek.temizle()
            if (kalan > 0) throw CliHatasi("Önbellekteki $kalan dosya silinemedi.")
            yaz("Önbellek temizlendi.")
            return 0
        }
        if (a.bayrak("--hiza-denetle")) return hizaDenetle(a)
        if (a.bayrak("--temizle-hatali")) {
            val n = k.araclar.hataliKayitlariTemizle("005")
            yaz("Hatalı kayıt düzeltildi: $n")
            return 0
        }
        val sureArg = a.deger("--surahs")
        if (a.bayrak("--all") || sureArg != null) {
            islem = true
            val sureler = if (a.bayrak("--all")) (1..114).toList() else sureListesi(sureArg!!)
            // Python cache --all: --tafsirs verilmediyse katalogdaki bütün tefsirler (sabit listeye bakılmaz)
            val tefsirler = if (a.bayrak("--all") && a.deger("--tafsirs").isNullOrBlank()) {
                k.katalog.tefsirler.keys.sorted()
            } else {
                tefsirKimlikleri(a.deger("--tafsirs"))
            }
            val ayetler = sureler.flatMap { Sureler.bul(it)!!.ayetler() }
            val kod = indirmeCikisKodu(indir(ayetler, tefsirler))
            if (kod != 0) return kod
        } else if (a.verildiMi("--tafsirs")) {
            throw CliHatasi("İndirmek için --surahs ya da --all da verin.")
        }
        if (!islem) throw CliHatasi("Bir işlem seçin: --info, --clear, --surahs, --all, --hiza-denetle ya da --temizle-hatali.")
        return 0
    }

    /** cache --hiza-denetle (Python audit_alignment): yalnız quran.com (006) kayıtları. */
    private fun hizaDenetle(a: Argumanlar): Int {
        val k = ortam.kaynaklar
        val kaynak = "006"
        val tefsirNolari = a.deger("--tafsirs")?.takeIf { it.isNotBlank() }?.let { arg ->
            tefsirKimlikleri(arg).mapNotNull { k.katalog.tefsir(it) }.filter { it.kaynak == kaynak }.map { it.kaynakTefsirKimligi }.toSet()
                .ifEmpty { throw CliHatasi("--hiza-denetle yalnız quran.com (006) tefsirleri içindir.") }
        }
        val s = runBlocking {
            k.araclar.hizaDenetle(
                kaynak, k.indirici,
                hizasizMi = { it is IndirmeSebebi.Diger && it.ayrinti == HIZASIZ_ILETI },
                tefsirler = tefsirNolari,
                ilerleme = { sira, toplam, r -> yaz("  [$sira/$toplam] ${r.tefsir} ${r.sure}:${r.ayet}") },
                bekle = { kotlinx.coroutines.delay(k.bekleme(kaynak)) },
            )
        }
        yaz("Denetlenen: ${s.denetlenen}, değişmeyen: ${s.degismeyen}, düzeltilen: ${s.duzeltilen}, hizasız diye silinen: ${s.silinen}, hata: ${s.hata}")
        for (r in s.silinenler) yaz("  hizasız: ${r.tefsir} ${r.sure}:${r.ayet}")
        return if (s.hata > 0) INDIRME_HATASI_KODU else 0
    }

    // --- manual ---

    private fun kilavuz(): Int {
        val metin = Komutlar::class.java.getResourceAsStream("/kilavuz.md")?.use { it.readBytes().decodeToString() }
            ?: throw CliHatasi("Kılavuz dosyası bulunamadı")
        yaz(metin.trimEnd())
        return 0
    }
}

/** İndirme sebebinin Türkçe açıklaması (arayüzdeki sebepMetni'nin Compose'suz karşılığı). */
fun sebepMetni(s: IndirmeSebebi): String = when (s) {
    IndirmeSebebi.KaynaktaYok -> "kaynakta yok"
    IndirmeSebebi.BaglantiYok -> "internet bağlantısı yok"
    is IndirmeSebebi.SunucuyaUlasilamadi -> "sunucuya ulaşılamadı (${s.ayrinti})"
    is IndirmeSebebi.GuvenliBaglantiHatasi -> "güvenli bağlantı hatası (${s.ayrinti})"
    is IndirmeSebebi.BaglantiHatasi -> "bağlantı hatası (${s.ayrinti})"
    IndirmeSebebi.ZamanAsimi -> "zaman aşımı"
    is IndirmeSebebi.SunucuHatasi -> "sunucu hatası (HTTP ${s.durumKodu})"
    IndirmeSebebi.IcerikAyiklanamadi -> "içerik ayıklanamadı"
    is IndirmeSebebi.Diger -> s.ayrinti
}

/**
 * Defterdeki UTC zaman damgasının ("2026-12-06T21:55:00Z") kullanıcının
 * saat dilimindeki tarihi (Opus Ç6: gece yarısından sonra oluşturulan
 * defter bir önceki günle listeleniyordu). Ayrıştırılamazsa ilk 10 karakter.
 */
internal fun yerelTarih(iso: String, bolge: java.time.ZoneId = java.time.ZoneId.systemDefault()): String = try {
    java.time.OffsetDateTime.parse(iso).atZoneSameInstant(bolge).toLocalDate().toString()
} catch (_: Exception) {
    try {
        java.time.Instant.parse(iso).atZone(bolge).toLocalDate().toString()
    } catch (_: Exception) {
        iso.take(10)
    }
}
