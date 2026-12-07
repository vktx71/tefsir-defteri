package com.vktx71.tefsirdefteri.kaynak

import com.fleeksoft.ksoup.nodes.Element
import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.Indirici
import com.vktx71.tefsirdefteri.cekirdek.IndiriciYaniti
import com.vktx71.tefsirdefteri.cekirdek.IndirmeOgesi
import com.vktx71.tefsirdefteri.cekirdek.IndirmeSebebi
import com.vktx71.tefsirdefteri.cekirdek.OnbellekAnahtari
import com.vktx71.tefsirdefteri.cekirdek.OnbellekYoneticisi
import com.vktx71.tefsirdefteri.cekirdek.Sureler
import com.vktx71.tefsirdefteri.html.Html
import io.ktor.http.Url
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import okio.FileSystem
import okio.Path

/**
 * Tefsir kaynaklarının indiricisi; masaüstü src/core/downloader.py
 * DownloadManager.download_ayah birebir. Kaynak tipine göre:
 * düz HTML (iframe ve içerik seçicisiyle), JSON API (quran.com, hiza
 * denetimi), Diyanet (sure haritası), sayfa tabanlı (tahavi.com,
 * sayfalama ve ayet bölme), bölümlü JSON (Tefsir Kütüphanesi), sure
 * tabanlı ve yerel kaynak.
 *
 * [IndirmeOgesi.tefsir] kaynağın kendi tefsir kimliğidir
 * (tefsirler.json "source_tefsir_id"). Önbelleğe yazma
 * [com.vktx71.tefsirdefteri.cekirdek.IndirmeYoneticisi] işidir; yalnız
 * sayfa tabanlı kaynakta surenin diğer ayet bölümleri burada yazılır.
 */
class TefsirIndirici(
    private val katalog: () -> KaynakKatalogu,
    private val onbellek: OnbellekYoneticisi,
    private val fs: FileSystem,
    private val istemci: GuvenliIstemci,
    private val enCokDeneme: Int = 3,
    private val zaman: TimeSource = TimeSource.Monotonic,
    private val rastgele: Random = Random.Default,
    private val kaynakToplamBaytSiniri: Long = KAYNAK_TOPLAM_BAYT_SINIRI,
    private val bolumOnbellekBaytSiniri: Long = BOLUM_ONBELLEK_BAYT_SINIRI,
) : Indirici {
    companion object {
        /** Diyanet sure haritası alınamazsa aynı sure bu süre yeniden istenmez. */
        val DIYANET_HARITA_HATA_SURESI: Duration = 120.seconds
        private const val SAYFA_SINIRI = 50
        private const val BOLUM_ONBELLEK_SINIRI = 32

        /**
         * Tek indirme işinde bir kaynaktan toplanan ham baytın üst sınırı
         * (sayfalı kaynakta bütün sayfaların toplamı). Tek yanıt ayrıca
         * [AgKorumasi.EN_COK_YANIT_BAYTI] ile sınırlıdır.
         */
        const val KAYNAK_TOPLAM_BAYT_SINIRI: Long = 24L * 1024 * 1024

        /**
         * Bölümlü JSON önbelleğinin ağırlık sınırı: tutulan yanıtların ham
         * bayt toplamı. Aşılınca en uzun süredir kullanılmayan atılır.
         */
        const val BOLUM_ONBELLEK_BAYT_SINIRI: Long = 16L * 1024 * 1024
        private val json = Json { ignoreUnknownKeys = true }
        private val DIYANET_BAG = Regex("""/tefsir/([^/]+)/(\d+)/(\d+)(?:-(\d+))?-ayet-tefsiri""")

        /**
         * Ayetin kaynaktaki okunur sayfası (masaüstü _get_source_url);
         * tarayıcıda açılır. Yalnız http ve https adresleri döner; yerel
         * kaynakta, adresi tanımsız ya da kurulamayan kaynakta null.
         */
        fun kaynakSayfasi(kaynak: KaynakTanimi, tefsir: String, sure: Int, ayet: Int): String? {
            val adres = runCatching {
                when (kaynak.tur) {
                    KaynakTuru.YEREL -> null
                    KaynakTuru.DIYANET -> "https://kuran.diyanet.gov.tr/tefsir/sure/$sure"
                    KaynakTuru.SAYFA -> kaynak.sureAdresIstisnalari[sure.toString()] ?: run {
                        val sablon = kaynak.adresSablonu?.takeIf { it.isNotBlank() } ?: return@run null
                        val slug = Sureler.bul(sure)?.let { sureSlug(it.masaustuAdi) }.orEmpty()
                        if (slug.isEmpty()) null else Sablon.doldur(sablon, mapOf("slug" to slug))
                    }
                    KaynakTuru.SURE -> kaynak.adresSablonu?.takeIf { it.isNotBlank() }
                        ?.let { Sablon.doldur(it, mapOf("sure_no" to sure)) }
                    KaynakTuru.BOLUMLU_JSON -> kaynak.sayfaAdresKalibi?.takeIf { it.isNotBlank() }
                        ?.let { Sablon.doldur(it, mapOf("tefsir_no" to (kaynak.kitapAdlari[tefsir] ?: tefsir))) }
                    KaynakTuru.HTML, KaynakTuru.JSON_API -> kaynak.adresKalibi?.takeIf { it.isNotBlank() }?.let {
                        val no: Any = tefsir.trim().toIntOrNull() ?: tefsir
                        Sablon.doldur(it, mapOf("tefsir_no" to no, "sure_no" to sure, "ayet_no" to ayet))
                    }
                }
            }.getOrNull() ?: return null
            val kucuk = adres.trim().lowercase()
            return adres.trim().takeIf { kucuk.startsWith("https://") || kucuk.startsWith("http://") }
        }

        /** tahavi.com adres biçimi: küçük harf, kesme işareti atılır, boşluk tire. */
        fun sureSlug(masaustuAdi: String): String =
            masaustuAdi.lowercase().replace("'", "").replace("’", "").replace(" ", "-")
                .filter { it in 'a'..'z' || it in '0'..'9' || it == '-' }

        /**
         * Sayfada ayet mealinden başka bir şey yok mu (meal_only_is_empty):
         * ilk </p>'den sonra görünür metin kalmıyorsa yalnız mealdir;
         * paragraf yoksa 400 karakterden kısa metin meal sayılır.
         */
        fun yalnizMealMi(html: String?): Boolean {
            if (html.isNullOrEmpty()) return true
            val i = html.lowercase().indexOf("</p>")
            if (i == -1) {
                val metin = Html.duzMetin(html).replace(' ', ' ').trim(' ', '·')
                return metin.length < 400
            }
            val kalan = html.substring(i + 4)
            return Html.duzMetin(kalan).replace(' ', ' ').trim(' ', '·').isEmpty()
        }

        /** Bölüm yalnız ayet meali mi (etiketsiz, kısa tek satır). */
        fun duzMealMi(icerik: String?): Boolean {
            val m = icerik?.trim().orEmpty()
            if (m.isEmpty()) return true
            if ('<' in m) return false
            return m.length < 400 && '\n' !in m
        }

        /** Altafsir SearchResults kabından yalnız tefsir metni; boşsa null. */
        fun altafsirTemizle(kap: Element): String? {
            kap.select("h2#AyahMenu, h2#AyahText, label, center").forEach { it.remove() }
            kap.select("table.TextArabic").filter { it.selectFirst("a[href]") != null }.forEach { it.remove() }
            val sonuc = kap.html().trim()
            return sonuc.ifEmpty { null }
        }

        /** Eski önbellekte temizlenmemiş altafsir içeriği. */
        fun eskiAltafsirTemizle(html: String): String? {
            val belge = Html.ayristir("<div>$html</div>")
            val kap = belge.body().selectFirst("div") ?: return null
            return altafsirTemizle(kap)
        }
    }

    private val kilit = Mutex()
    private val tespitEdilenKodlama = HashMap<String, String>()
    private val diyanetKilidi = Mutex()
    private val diyanetHatalari = HashMap<Int, Pair<IndirmeSebebi, TimeMark>>()
    private val bolumKilidi = Mutex()
    /** Ekleme sırası kullanım sırasıdır: okunan kayıt sona taşınır, baştaki atılır. */
    private val bolumOnbellegi = LinkedHashMap<String, Pair<JsonElement, Long>>()
    private var bolumOnbellegiBayti = 0L

    // --- Yardımcı sonuç tipleri ---

    private sealed interface Ham {
        /** [adres] yönlendirmeler izlendikten sonraki nihai adrestir. */
        class Tamam(val bayt: ByteArray, val adres: String) : Ham
        data object Yok : Ham
        class Hata(val sebep: IndirmeSebebi) : Ham
    }

    override suspend fun indir(oge: IndirmeOgesi): IndiriciYaniti {
        val kaynak = katalog().kaynak(oge.kaynak)
            ?: return IndiriciYaniti.Hata(IndirmeSebebi.Diger("Kaynak tanımlı değil: ${oge.kaynak}"))
        val sure = oge.ayet.sure
        val ayet = oge.ayet.ayet
        return when (kaynak.tur) {
            // Yerel kaynakta dosya depoda ya var ya yok; buraya düştüyse yok
            KaynakTuru.YEREL -> IndiriciYaniti.Yok
            KaynakTuru.SURE -> sureTabanli(kaynak, sure)
            KaynakTuru.DIYANET -> diyanet(kaynak, sure, ayet)
            KaynakTuru.BOLUMLU_JSON -> bolumluJson(kaynak, oge.tefsir, sure, ayet)
            KaynakTuru.SAYFA -> sayfaTabanli(kaynak, oge.tefsir, sure, ayet)
            KaynakTuru.HTML, KaynakTuru.JSON_API -> adresKalipli(kaynak, oge.tefsir, sure, ayet)
        }
    }

    // --- Ağ ---

    private fun ayniAdres(a: String, b: String): Boolean {
        fun n(s: String) = try { Url(s).toString() } catch (_: Exception) { s }.trimEnd('/')
        return n(a) == n(b)
    }

    /**
     * Ham indirme: 200 içerik, 404 yok, diğerleri geçici hata (artan
     * bekleme ile [deneme] kez). [yonlendirmeDenetle] açıksa başka
     * adrese yönlenen istek "yok" sayılır (tahavi.com olmayan sure).
     */
    private suspend fun hamIndir(
        adres: String,
        sslDogrula: Boolean = true,
        yonlendirmeDenetle: Boolean = false,
        deneme: Int = 1,
        izinliler: List<String>? = null,
    ): Ham {
        var sebep: IndirmeSebebi = IndirmeSebebi.Diger("Bilinmeyen hata")
        val izin = izinliler ?: AgKorumasi.izinliAdlar(adres)
        for (i in 0 until deneme) {
            try {
                val s = istemci.getir(adres, izin, sslDogrula)
                when (s.yanit.durum) {
                    200 -> return if (yonlendirmeDenetle && !ayniAdres(s.sonAdres, adres)) Ham.Yok else Ham.Tamam(s.yanit.govde, s.sonAdres)
                    404 -> return Ham.Yok
                    else -> sebep = IndirmeSebebi.SunucuHatasi(s.yanit.durum)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: AgEngeli) {
                // Güvenlik denetiminden geçmeyen adres yeniden denenmez
                return Ham.Hata(IndirmeSebebi.Diger("Güvenlik denetimi: ${e.message}"))
            } catch (_: AgZamanAsimi) {
                sebep = IndirmeSebebi.ZamanAsimi
            } catch (e: AgHatasi) {
                sebep = e.sebep()
            } catch (e: Exception) {
                sebep = IndirmeSebebi.Diger(e.message ?: e::class.simpleName.orEmpty())
            }
            if (i < deneme - 1) delay(3.seconds * (i + 1))
        }
        return Ham.Hata(sebep)
    }

    private suspend fun cozumle(bayt: ByteArray, kaynak: KaynakTanimi): String {
        kaynak.kodlama?.takeIf { it.isNotBlank() }?.let { return Kodlama.coz(bayt, it) }
        val onceki = kilit.withLock { tespitEdilenKodlama[kaynak.kimlik] }
        if (onceki != null) Kodlama.katiCoz(bayt, onceki)?.let { return it }
        val k = Kodlama.tani(bayt)
        kilit.withLock { tespitEdilenKodlama[kaynak.kimlik] = k }
        return Kodlama.coz(bayt, k)
    }

    /** CSS seçiciyle içerik kabının iç HTML'i; bulunamazsa null. */
    private fun seciciIleAyikla(html: String, secici: String, kaynak: KaynakTanimi): String? {
        val el = try {
            Html.ayristir(html).selectFirst(secici)
        } catch (_: Exception) {
            null
        } ?: return null
        if (kaynak.altafsirTemizligi) return altafsirTemizle(el)
        return el.html()
    }

    private fun bulunamadiIsaretiVar(kaynak: KaynakTanimi, icerik: String): Boolean =
        KaynakIsaretleri.isaretler(kaynak).any { it in icerik }

    // --- Adres kalıplı kaynaklar (HTML, JSON API) ---

    private fun adresKur(kaynak: KaynakTanimi, tefsir: String, sure: Int, ayet: Int): String {
        val no: Any = tefsir.trim().toIntOrNull() ?: tefsir
        return Sablon.doldur(kaynak.adresKalibi!!, mapOf("tefsir_no" to no, "sure_no" to sure, "ayet_no" to ayet))
    }

    private suspend fun adresKalipli(kaynak: KaynakTanimi, tefsir: String, sure: Int, ayet: Int): IndiriciYaniti {
        if (kaynak.adresKalibi.isNullOrBlank()) return IndiriciYaniti.Hata(IndirmeSebebi.Diger("Kaynak adresi tanımlı değil"))
        val adres = adresKur(kaynak, tefsir, sure, ayet)
        var sebep: IndirmeSebebi = IndirmeSebebi.IcerikAyiklanamadi
        for (deneme in 0 until enCokDeneme) {
            val ham = when (val h = hamIndir(adres, kaynak.sslDogrula)) {
                Ham.Yok -> return IndiriciYaniti.Yok
                is Ham.Hata -> {
                    sebep = h.sebep
                    if (deneme < enCokDeneme - 1) delay(1.seconds)
                    continue
                }
                is Ham.Tamam -> h
            }
            val bayt = ham.bayt

            var icerik: String?
            if (kaynak.tur == KaynakTuru.JSON_API) {
                icerik = jsonIcerik(bayt, kaynak)
                if (icerik != null) {
                    when (val h = jsonHizala(kaynak, tefsir, sure, ayet, bayt, icerik)) {
                        Hiza.Kayik -> return IndiriciYaniti.Hata(IndirmeSebebi.Diger(HIZASIZ_ILETI))
                        is Hiza.Tekrar -> {
                            sebep = h.sebep
                            if (deneme < enCokDeneme - 1) delay(1.seconds)
                            continue
                        }
                        is Hiza.Tamam -> icerik = h.icerik
                    }
                }
                if (icerik == OnbellekYoneticisi.BULUNAMADI_ISARETI) return IndiriciYaniti.Yok
            } else {
                icerik = cozumle(bayt, kaynak)
                // Tefsir Sitesi'nin çoğu sayfası metni çerçevesiz, doğrudan
                // basar; yanında tefsirle ilgisiz 1x1 bir çerçeve ("Bislam")
                // bulunabilir. Çerçeve yolu yalnız adı verilen çerçeve (SolTefsir)
                // sayfada varsa izlenir. Çerçevesiz sayfa yalnız başlığı istenen
                // ayeti ve sureyi gösteriyorsa ("255 / 002 - Bakara Sûresi")
                // tefsir sayılır; bakım ya da arıza sayfası saklanmaz.
                if (icerik.isNotEmpty() && kaynak.iframeGerekli) {
                    icerik = if (cerceveVarMi(icerik, kaynak.iframeAdi)) iframeIcerigi(icerik, kaynak, ham.adres)
                    else icerik.takeIf { cercevesizSayfaAyetinMi(it, sure, ayet) }
                } else if (icerik.isNotEmpty()) {
                    if (bulunamadiIsaretiVar(kaynak, icerik)) return IndiriciYaniti.Yok
                    val secici = kaynak.icerikSecici
                    if (!secici.isNullOrBlank()) {
                        icerik = seciciIleAyikla(icerik, secici, kaynak)
                        // Bazı siteler tefsiri olmayan ayette içerik kabını hiç basmaz
                        if (icerik == null && kaynak.seciciYoksaBulunamadi) return IndiriciYaniti.Yok
                    }
                    if (!icerik.isNullOrEmpty() && kaynak.yalnizMealBostur && yalnizMealMi(icerik)) return IndiriciYaniti.Yok
                }
            }
            if (icerik.isNullOrEmpty()) {
                sebep = IndirmeSebebi.IcerikAyiklanamadi
                if (deneme < enCokDeneme - 1) delay(1.seconds)
                continue
            }
            return IndiriciYaniti.Metin(icerik)
        }
        return IndiriciYaniti.Hata(sebep)
    }

    /** Çerçevesiz sayfanın başlığı "ayet / sure" numarasıyla istenen bölümü gösteriyor mu. */
    private fun cercevesizSayfaAyetinMi(html: String, sure: Int, ayet: Int): Boolean {
        val baslik = Html.ayristir(html).selectFirst("title")?.text().orEmpty()
        return Regex("(?<!\\d)0*$ayet\\s*/\\s*0*$sure(?!\\d)").containsMatchIn(baslik)
    }

    /**
     * Sayfa çerçeveli sarmalayıcı mı: çerçeve adı verilmişse yalnız o adlı
     * iframe, verilmemişse herhangi bir iframe aranır. İlgisiz küçük
     * çerçeveler (sayaç, reklam) sayfayı sarmalayıcı yapmaz.
     */
    private fun cerceveVarMi(html: String, ad: String?): Boolean {
        val cerceveler = Html.ayristir(html).select("iframe")
        return if (ad.isNullOrEmpty()) cerceveler.isNotEmpty() else cerceveler.any { it.attr("name") == ad }
    }

    /**
     * iframe içeriğini kaynağın kendi alan adından (ve katalogda
     * "iframe_allowed_hosts" ile verilen ek alan adlarından) çeker. Göreli adres,
     * sayfanın yönlendirmelerden sonraki nihai adresine ([sayfaAdresi])
     * göre çözülür (belgede <base href> varsa ona göre). Sayfada çerçeve
     * olduğu halde beklenen çerçeve yoksa ya da indirilemezse null
     * döner: sarmalayıcı ya da arıza sayfası tefsir olarak saklanmaz,
     * ayrıştırma hatası sayılır.
     */
    private suspend fun iframeIcerigi(html: String, kaynak: KaynakTanimi, sayfaAdresi: String): String? {
        val belge = Html.ayristir(html)
        val ad = kaynak.iframeAdi
        val iframe = belge.select("iframe").firstOrNull { ad.isNullOrEmpty() || it.attr("name") == ad }
        val src = iframe?.attr("src")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val kendi = AgKorumasi.izinliAdlar(kaynak.adresKalibi)
        if (kendi.isEmpty()) return null
        // Katalogda açıkça izin verilen ek alan adları (islamilimleri.com'un
        // SolTefsir çerçevesi tefsirsitesi.com sayfasını gösterir)
        val izinliler = (kendi + kaynak.iframeEkAdlari).distinct()
        val hedef = try {
            val taban = belge.selectFirst("base[href]")?.attr("href")?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { AgKorumasi.birlestir(sayfaAdresi, it) } ?: sayfaAdresi
            AgKorumasi.birlestir(taban, src)
        } catch (_: Exception) {
            return null
        }
        return when (val h = hamIndir(hedef, kaynak.sslDogrula, izinliler = izinliler)) {
            is Ham.Tamam -> cozumle(h.bayt, kaynak)
            // iframe vardı ama alınamadı: sarmalayıcı sayfa tefsir değildir
            else -> null
        }
    }

    // --- JSON API ---

    private fun jsonCoz(bayt: ByteArray): JsonElement? = try {
        json.parseToJsonElement(bayt.decodeToString(throwOnInvalidSequence = true))
    } catch (_: Exception) {
        null
    }

    private fun yoldaIlerle(kok: JsonElement, yol: String): JsonElement? {
        var o: JsonElement = kok
        for (p in yol.split('.')) {
            o = if (p.isNotEmpty() && p.all { it.isDigit() }) {
                (o as? JsonArray)?.getOrNull(p.toInt()) ?: return null
            } else {
                (o as? JsonObject)?.get(p) ?: return null
            }
        }
        return o
    }

    /** Python bool(obj) ve str(obj) karşılığı. */
    private fun pyMetin(e: JsonElement): String = when (e) {
        is JsonNull -> ""
        is JsonPrimitive -> when {
            e.isString -> e.content
            e.booleanOrNull != null -> if (e.booleanOrNull == true) "True" else ""
            e.intOrNull == 0 || e.doubleOrNull == 0.0 -> ""
            else -> e.content
        }
        is JsonArray -> if (e.isEmpty()) "" else e.toString()
        is JsonObject -> if (e.isEmpty()) "" else e.toString()
    }

    /** JSON yanıtından içerik; yol çözülemezse null, metin boşsa bulunamadı işaretçisi. */
    private fun jsonIcerik(bayt: ByteArray, kaynak: KaynakTanimi): String? {
        val veri = jsonCoz(bayt) ?: return null
        val yol = kaynak.jsonIcerikYolu?.takeIf { it.isNotEmpty() } ?: return null
        val o = yoldaIlerle(veri, yol) ?: return null
        val icerik = pyMetin(o)
        return if (icerik.isBlank()) OnbellekYoneticisi.BULUNAMADI_ISARETI else icerik
    }

    /**
     * Yanıttaki ayet anahtarları ("sure:ayet"). Yol yoksa, liste boşsa ya
     * da tek bir anahtar bile geçersizse (biçim bozuk ya da Kur'an'da
     * olmayan ayet) null: hiza doğrulanamaz.
     */
    private fun jsonAyetleri(bayt: ByteArray, yol: String): List<AyetRef>? {
        val veri = jsonCoz(bayt) ?: return null
        val o = try { yoldaIlerle(veri, yol) } catch (_: Exception) { null } ?: return null
        val anahtarlar: List<String> = when (o) {
            is JsonObject -> o.keys.toList()
            is JsonArray -> o.map { (it as? JsonPrimitive)?.content ?: it.toString() }
            else -> return null
        }
        if (anahtarlar.isEmpty() || anahtarlar.size > Sureler.TOPLAM_AYET) return null
        val sonuc = anahtarlar.map { k ->
            val p = k.split(':', limit = 2)
            if (p.size != 2) return null
            val s = p[0].trim().toIntOrNull() ?: return null
            val a = p[1].trim().toIntOrNull() ?: return null
            AyetRef(s, a).takeIf { Sureler.gecerliMi(s, a) } ?: return null
        }
        return sonuc.sorted()
    }

    private fun sonrakiAyet(r: AyetRef): AyetRef? {
        val sayi = Sureler.ayetSayisi(r.sure) ?: return null
        return when {
            r.ayet < sayi -> AyetRef(r.sure, r.ayet + 1)
            r.sure < Sureler.SURE_SAYISI -> AyetRef(r.sure + 1, 1)
            else -> null
        }
    }

    /** Grup bir ayet kaymış mı: ilk anahtar bir surenin son ayeti, kalanı sonraki surede. */
    private fun kayikGrupMu(ayetler: List<AyetRef>): Boolean {
        val ilk = ayetler.first()
        val kalan = ayetler.drop(1)
        if (kalan.isEmpty() || kalan.any { it.sure != ilk.sure + 1 }) return false
        return Sureler.ayetSayisi(ilk.sure) == ilk.ayet
    }

    private sealed interface Hiza {
        class Tamam(val icerik: String?) : Hiza
        data object Kayik : Hiza
        class Tekrar(val sebep: IndirmeSebebi) : Hiza
    }

    /**
     * quran.com ayet gruplu yanıtın hiza denetimi (_align_json_content).
     * Kaynak bir ayet listesi yolu tanımlıyorsa liste zorunludur: eksik,
     * boş ya da geçersiz liste içeriği doğrulanamaz kılar ve yeniden
     * denenecek ayrıştırma hatası olur. Yalnız "tefsir yok" işareti
     * listesiz kabul edilir; saklanacak metin yoktur.
     */
    private suspend fun jsonHizala(kaynak: KaynakTanimi, tefsir: String, sure: Int, ayet: Int, bayt: ByteArray, icerik: String?): Hiza {
        val yol = kaynak.jsonAyetYolu?.takeIf { it.isNotEmpty() } ?: return Hiza.Tamam(icerik)
        val ayetler = jsonAyetleri(bayt, yol)
            ?: return if (icerik == OnbellekYoneticisi.BULUNAMADI_ISARETI) Hiza.Tamam(icerik) else Hiza.Tekrar(IndirmeSebebi.IcerikAyiklanamadi)
        val istenen = AyetRef(sure, ayet)
        if (istenen !in ayetler) return Hiza.Kayik
        if (ayetler.first() == istenen || !kayikGrupMu(ayetler)) return Hiza.Tamam(icerik)
        val sonraki = sonrakiAyet(ayetler.last()) ?: return Hiza.Kayik
        val adres = adresKur(kaynak, tefsir, sonraki.sure, sonraki.ayet)
        val bayt2 = when (val h = hamIndir(adres, kaynak.sslDogrula)) {
            Ham.Yok -> return Hiza.Kayik
            is Ham.Hata -> return Hiza.Tekrar(h.sebep)
            is Ham.Tamam -> h.bayt
        }
        val ayetler2 = jsonAyetleri(bayt2, yol) ?: return Hiza.Tekrar(IndirmeSebebi.IcerikAyiklanamadi)
        if (ayetler2.first() != sonraki || !kayikGrupMu(ayetler2)) return Hiza.Kayik
        return Hiza.Tamam(jsonIcerik(bayt2, kaynak))
    }

    // --- Diyanet ---

    private data class DiyanetKaydi(val tefsir: String, val slug: String)

    private fun haritaYolu(kaynak: KaynakTanimi, sure: Int): Path =
        onbellek.kaynaklarKlasoru / kaynak.kimlik / "_ayah_maps" / "${sure.toString().padStart(3, '0')}.json"

    private sealed interface Harita {
        /** [gecersizIsaretVar]: sayfada surenin ayet sınırına uymayan bağlar vardı. */
        class Tamam(val harita: Map<Int, DiyanetKaydi>, val gecersizIsaretVar: Boolean = false) : Harita
        class Hata(val sebep: IndirmeSebebi) : Harita
    }

    /**
     * Sure sayfasındaki ayet bağlarından ayet -> tefsir sayfası haritası.
     * Aralıklar genişletilmeden önce surenin ayet sayısıyla doğrulanır;
     * sınır dışı, ters ya da taşan aralık atlanır ve ikinci değer true
     * döner (ayrıştırma hatası, "bulunamadı" değil).
     */
    private fun diyanetHaritasiniAyristir(html: String, sure: Int): Pair<Map<Int, DiyanetKaydi>, Boolean> {
        val sayi = Sureler.ayetSayisi(sure) ?: return emptyMap<Int, DiyanetKaydi>() to true
        val harita = LinkedHashMap<Int, DiyanetKaydi>()
        var gecersiz = false
        for (a in Html.ayristir(html).select("a[href]")) {
            val href = a.attr("href")
            if ("ayet-tefsiri" !in href) continue
            val m = DIYANET_BAG.find(href) ?: continue
            val bas = m.groupValues[3].toIntOrNull()
            val son = if (m.groupValues[4].isEmpty()) bas else m.groupValues[4].toIntOrNull()
            if (bas == null || son == null || bas < 1 || son < bas || son > sayi) {
                gecersiz = true
                continue
            }
            for (n in bas..son) harita[n] = DiyanetKaydi(m.groupValues[2], m.groupValues[1])
        }
        return harita to gecersiz
    }

    private suspend fun diyanetHaritasi(kaynak: KaynakTanimi, sure: Int): Harita = diyanetKilidi.withLock {
        diyanetHatalari[sure]?.let { (sebep, an) ->
            if (an.elapsedNow() < DIYANET_HARITA_HATA_SURESI) return@withLock Harita.Hata(sebep)
            diyanetHatalari.remove(sure)
        }
        val dosya = haritaYolu(kaynak, sure)
        if (fs.exists(dosya)) {
            // Bozuk önbellek haritası indirmeyi düşürmez; yeniden üretilir
            try {
                val o = json.parseToJsonElement(fs.read(dosya) { readUtf8() }).jsonObject
                val h = o.mapNotNull { (k, v) ->
                    val vo = v as? JsonObject ?: return@mapNotNull null
                    val t = (vo["tefsir_id"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
                    val s = (vo["slug"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
                    k.toIntOrNull()?.takeIf { Sureler.gecerliMi(sure, it) }?.let { it to DiyanetKaydi(t, s) }
                }.toMap()
                if (h.size == o.size) return@withLock Harita.Tamam(h)
            } catch (_: Exception) {
            }
        }
        val bayt = when (val h = hamIndir("https://kuran.diyanet.gov.tr/tefsir/sure/$sure")) {
            is Ham.Tamam -> h.bayt
            Ham.Yok -> {
                val sebep = IndirmeSebebi.Diger("Sure haritası alınamadı: sayfa bulunamadı")
                diyanetHatalari[sure] = sebep to zaman.markNow()
                return@withLock Harita.Hata(sebep)
            }
            is Ham.Hata -> {
                diyanetHatalari[sure] = h.sebep to zaman.markNow()
                return@withLock Harita.Hata(h.sebep)
            }
        }
        val (harita, gecersiz) = diyanetHaritasiniAyristir(bayt.decodeToString(), sure)
        if (harita.isEmpty()) {
            val sebep = if (gecersiz) IndirmeSebebi.IcerikAyiklanamadi
            else IndirmeSebebi.Diger("Sure haritası boş geldi (site erişimi engellemiş olabilir)")
            diyanetHatalari[sure] = sebep to zaman.markNow()
            return@withLock Harita.Hata(sebep)
        }
        // Geçersiz işaret taşıyan harita diske yazılmaz; bir sonraki istekte yeniden ayrıştırılır
        if (gecersiz) return@withLock Harita.Tamam(harita, gecersizIsaretVar = true)
        try {
            fs.createDirectories(dosya.parent!!)
            val metin = buildString {
                append('{')
                harita.entries.forEachIndexed { i, (k, v) ->
                    if (i > 0) append(", ")
                    append('"').append(k).append("\": {\"tefsir_id\": ").append(JsonPrimitive(v.tefsir))
                    append(", \"slug\": ").append(JsonPrimitive(v.slug)).append('}')
                }
                append('}')
            }
            fs.write(dosya) { writeUtf8(metin) }
        } catch (_: Exception) {
        }
        Harita.Tamam(harita)
    }

    private suspend fun diyanet(kaynak: KaynakTanimi, sure: Int, ayet: Int): IndiriciYaniti {
        val h = when (val h = diyanetHaritasi(kaynak, sure)) {
            is Harita.Hata -> return IndiriciYaniti.Hata(h.sebep)
            is Harita.Tamam -> h
        }
        // Haritada geçersiz işaret varken ayetin yokluğu kaynağın cevabı değil, ayrıştırma hatasıdır
        val kayit = h.harita[ayet]
            ?: return if (h.gecersizIsaretVar) IndiriciYaniti.Hata(IndirmeSebebi.IcerikAyiklanamadi) else IndiriciYaniti.Yok
        val adres = "https://kuran.diyanet.gov.tr/tefsir/${kayit.slug}/${kayit.tefsir}/$ayet-ayet-tefsiri"
        val bayt = when (val y = hamIndir(adres)) {
            Ham.Yok -> return IndiriciYaniti.Yok
            is Ham.Hata -> return IndiriciYaniti.Hata(y.sebep)
            is Ham.Tamam -> y.bayt
        }
        val icerik = bayt.decodeToString()
        val secici = kaynak.icerikSecici
        if (!secici.isNullOrBlank()) {
            // Seçici tutmayan sayfa (arıza ya da engel sayfası) tefsir diye saklanmaz
            val ayiklanan = seciciIleAyikla(icerik, secici, kaynak)?.takeIf { it.isNotBlank() }
                ?: return IndiriciYaniti.Hata(IndirmeSebebi.IcerikAyiklanamadi)
            return IndiriciYaniti.Metin(ayiklanan)
        }
        return IndiriciYaniti.Metin(icerik)
    }

    // --- Sayfa tabanlı ve sure tabanlı ---

    /** Tek sayfa: yönlendirme ya da 404 bulunamadı; seçici tutmazsa bulunamadı. */
    private suspend fun sayfaIcerigi(
        adres: String,
        kaynak: KaynakTanimi,
        deneme: Int = enCokDeneme,
        sayac: BaytSayaci? = null,
    ): IndiriciYaniti {
        val bayt = when (val h = hamIndir(adres, kaynak.sslDogrula, yonlendirmeDenetle = true, deneme = deneme)) {
            Ham.Yok -> return IndiriciYaniti.Yok
            is Ham.Hata -> return IndiriciYaniti.Hata(h.sebep)
            is Ham.Tamam -> h.bayt
        }
        if (sayac != null && !sayac.ekle(bayt.size)) return IndiriciYaniti.Hata(sayac.asimSebebi())
        val icerik = cozumle(bayt, kaynak)
        val secici = kaynak.icerikSecici
        if (!secici.isNullOrBlank()) {
            val a = seciciIleAyikla(icerik, secici, kaynak)
            return if (!a.isNullOrEmpty()) IndiriciYaniti.Metin(a) else IndiriciYaniti.Yok
        }
        return IndiriciYaniti.Metin(icerik)
    }

    private suspend fun sayfaTabanliSure(kaynak: KaynakTanimi, sure: Int): IndiriciYaniti {
        val tabanAdres = kaynak.sureAdresIstisnalari[sure.toString()] ?: run {
            val sablon = kaynak.adresSablonu?.takeIf { it.isNotEmpty() }
                ?: return IndiriciYaniti.Hata(IndirmeSebebi.Diger("Kaynak adresi tanımlı değil"))
            val slug = Sureler.bul(sure)?.let { sureSlug(it.masaustuAdi) }.orEmpty()
            if (slug.isEmpty()) return IndiriciYaniti.Hata(IndirmeSebebi.Diger("Sure adresi kurulamadı"))
            Sablon.doldur(sablon, mapOf("slug" to slug))
        }
        // Bütün sayfaların toplamı sınırlıdır; tek tek sınırlı yanıtlar 50 sayfada yüzlerce MB edebilir
        val sayac = BaytSayaci(kaynakToplamBaytSiniri)
        val ilk = sayfaIcerigi(tabanAdres, kaynak, sayac = sayac)
        if (ilk !is IndiriciYaniti.Metin || !kaynak.sayfali) return ilk

        val parcalar = mutableListOf(ilk.html)
        val taban = tabanAdres.trimEnd('/')
        var no = 2
        while (no <= SAYFA_SINIRI) {
            val (alt, ust) = kaynak.beklemeAraligi
            delay((alt + rastgele.nextDouble() * (ust - alt).coerceAtLeast(0.0)).seconds)
            when (val s = sayfaIcerigi("$taban/$no/", kaynak, sayac = sayac)) {
                // Sayfalama sonu
                IndiriciYaniti.Yok -> break
                // Ara sayfa inemedi: kısmi içerik başarı sayılmaz
                is IndiriciYaniti.Hata -> return s
                is IndiriciYaniti.Metin -> parcalar += s.html
            }
            no++
        }
        return IndiriciYaniti.Metin(parcalar.joinToString("\n"))
    }

    private suspend fun sayfaTabanli(kaynak: KaynakTanimi, tefsir: String, sure: Int, ayet: Int): IndiriciYaniti {
        val sonuc = sayfaTabanliSure(kaynak, sure)
        if (sonuc !is IndiriciYaniti.Metin) return sonuc
        // Sure ayet bölümlerine ayrılır, her ayet kendi bölümüyle önbelleğe yazılır
        val bolme = AyetBolucu.kaynakIcinBolme(kaynak, sonuc.html, Sureler.ayetSayisi(sure))
        val bolumler = bolme.bolumler
        // Surenin sınırına uymayan ayet işaretleri varken istenen ayet bulunamadıysa
        // bölme güvenilmez: sure sayfasının tamamı ayetin tefsiri diye saklanmaz
        if (bolme.gecersizIsaretVar && (bolumler == null || ayet !in bolumler)) {
            return IndiriciYaniti.Hata(IndirmeSebebi.IcerikAyiklanamadi)
        }
        if (bolumler == null) return sonuc
        for ((n, html) in bolumler) {
            if (n == ayet || !Sureler.gecerliMi(sure, n)) continue
            try {
                onbellek.kaydet(OnbellekAnahtari(kaynak.kimlik, tefsir, AyetRef(sure, n)), html)
            } catch (_: Exception) {
            }
        }
        return IndiriciYaniti.Metin(bolumler[ayet] ?: sonuc.html)
    }

    private suspend fun sureTabanli(kaynak: KaynakTanimi, sure: Int): IndiriciYaniti {
        val sablon = kaynak.adresSablonu?.takeIf { it.isNotEmpty() }
            ?: return IndiriciYaniti.Hata(IndirmeSebebi.Diger("Kaynak adresi tanımlı değil"))
        return sayfaIcerigi(Sablon.doldur(sablon, mapOf("sure_no" to sure)), kaynak)
    }

    // --- Bölümlü JSON (Tefsir Kütüphanesi) ---

    private sealed interface BolumVerisi {
        class Tamam(val veri: JsonElement) : BolumVerisi
        data object Yok : BolumVerisi
        class Hata(val sebep: IndirmeSebebi) : BolumVerisi
    }

    private suspend fun bolumJsonu(adres: String, kaynak: KaynakTanimi): BolumVerisi {
        bolumKilidi.withLock {
            // Okunan kayıt sona taşınır: atma sırası en uzun süredir kullanılmayandan başlar
            bolumOnbellegi.remove(adres)?.also { bolumOnbellegi[adres] = it }
        }?.let { return BolumVerisi.Tamam(it.first) }
        val bayt = when (val h = hamIndir(adres, kaynak.sslDogrula, deneme = enCokDeneme)) {
            Ham.Yok -> return BolumVerisi.Yok
            is Ham.Hata -> return BolumVerisi.Hata(h.sebep)
            is Ham.Tamam -> h.bayt
        }
        val veri = jsonCoz(bayt) ?: return BolumVerisi.Hata(IndirmeSebebi.IcerikAyiklanamadi)
        bolumOnbellegineKoy(adres, veri, bayt.size.toLong())
        return BolumVerisi.Tamam(veri)
    }

    /**
     * Ağırlıklı önbellek: ağırlık yanıtın ham bayt boyudur. Kayıt sayısı
     * ve bayt toplamı sınırı aşılırsa en eski kullanılan kayıtlar atılır;
     * tek başına sınırı aşan yanıt hiç saklanmaz.
     */
    private suspend fun bolumOnbellegineKoy(adres: String, veri: JsonElement, agirlik: Long) = bolumKilidi.withLock {
        bolumOnbellegi.remove(adres)?.let { bolumOnbellegiBayti -= it.second }
        if (agirlik > bolumOnbellekBaytSiniri) return@withLock
        while (bolumOnbellegi.isNotEmpty() &&
            (bolumOnbellegi.size >= BOLUM_ONBELLEK_SINIRI || bolumOnbellegiBayti + agirlik > bolumOnbellekBaytSiniri)
        ) {
            val eski = bolumOnbellegi.keys.first()
            bolumOnbellegi.remove(eski)?.let { bolumOnbellegiBayti -= it.second }
        }
        bolumOnbellegi[adres] = veri to agirlik
        bolumOnbellegiBayti += agirlik
    }

    /** Tek indirme işinde toplanan ham bayt sayacı. */
    private class BaytSayaci(private val sinir: Long) {
        private var toplam = 0L

        /** Ekler; sınır aşıldıysa false. */
        fun ekle(n: Int): Boolean {
            toplam += n
            return toplam <= sinir
        }

        fun asimSebebi(): IndirmeSebebi = IndirmeSebebi.Diger("Kaynak yanıtları toplam boyut sınırını aştı: $sinir bayt")
    }

    private suspend fun bolumluJson(kaynak: KaynakTanimi, tefsir: String, sure: Int, ayet: Int): IndiriciYaniti {
        val kalip = kaynak.adresKalibi ?: return IndiriciYaniti.Hata(IndirmeSebebi.Diger("Kaynak adresi tanımlı değil"))
        val slug = kaynak.kitapAdlari[tefsir] ?: tefsir
        val adres = Sablon.doldur(kalip, mapOf("tefsir_no" to slug, "sure_no" to sure, "ayet_no" to ayet))
        val veri = when (val v = bolumJsonu(adres, kaynak)) {
            BolumVerisi.Yok -> return IndiriciYaniti.Yok
            is BolumVerisi.Hata -> return IndiriciYaniti.Hata(v.sebep)
            is BolumVerisi.Tamam -> v.veri
        }
        val bolumler = (veri as? JsonObject)?.get("sections") as? JsonArray
            ?: return IndiriciYaniti.Hata(IndirmeSebebi.IcerikAyiklanamadi)
        val ayetSayisi = Sureler.ayetSayisi(sure) ?: return IndiriciYaniti.Hata(IndirmeSebebi.IcerikAyiklanamadi)
        var bulunan: Triple<Int, Int, JsonObject>? = null
        var gecersiz = false
        for (b in bolumler) {
            val o = b as? JsonObject ?: continue
            val bas = (o["ayah_start"] as? JsonPrimitive)?.let { it.intOrNull ?: it.content.toIntOrNull() } ?: continue
            val sonE = o["ayah_end"] as? JsonPrimitive
            val son = sonE?.let { it.intOrNull ?: it.contentOrNull?.toIntOrNull() }?.takeIf { it != 0 } ?: bas
            // Aralık surenin ayet sınırıyla doğrulanır; bozuk bölüm atlanır
            if (bas < 1 || son < bas || son > ayetSayisi) {
                gecersiz = true
                continue
            }
            if (ayet in bas..son) {
                bulunan = Triple(bas, son, o)
                break
            }
        }
        // Bozuk bölüm varken ayetin bulunamaması kaynağın cevabı değil, ayrıştırma hatasıdır
        val (bas, son, bolum) = bulunan
            ?: return if (gecersiz) IndiriciYaniti.Hata(IndirmeSebebi.IcerikAyiklanamadi) else IndiriciYaniti.Yok
        // Metin öbeğin son ayetine yazılır; öbeğin diğer ayetleri "yok"
        if (ayet != son) return IndiriciYaniti.Yok
        var icerik: String? = (bolum["content"] as? JsonPrimitive)?.contentOrNull
        val parca = bolum["part"] as? JsonPrimitive
        if (bolum["content"].let { it == null || it is JsonNull } && parca != null && parca !is JsonNull) {
            val parcaNo = parca.intOrNull ?: parca.content.toDoubleOrNull()?.toInt()
                ?: return IndiriciYaniti.Hata(IndirmeSebebi.IcerikAyiklanamadi)
            val parcaAdres = adres.replace(Regex("""\.json$"""), ".p$parcaNo.json")
            val p = when (val v = bolumJsonu(parcaAdres, kaynak)) {
                BolumVerisi.Yok -> return IndiriciYaniti.Hata(IndirmeSebebi.IcerikAyiklanamadi)
                is BolumVerisi.Hata -> return IndiriciYaniti.Hata(v.sebep)
                is BolumVerisi.Tamam -> v.veri
            }
            val anahtar = if (bas == son) "$bas" else "$bas-$son"
            icerik = ((p as? JsonObject)?.get(anahtar) as? JsonPrimitive)?.contentOrNull
                ?: return IndiriciYaniti.Hata(IndirmeSebebi.IcerikAyiklanamadi)
        }
        if (duzMealMi(icerik)) return IndiriciYaniti.Yok
        return IndiriciYaniti.Metin(icerik!!)
    }
}

/** Kaynağın "bu ayette tefsir yok" işaretleri; 005 için yerleşik cümle her zaman vardır. */
/** quran.com ayet gruplu yanıtta metin istenen ayetle hizalı değil (Python DL_REASON_MISALIGNED). */
const val HIZASIZ_ILETI = "Kaynaktaki metin ayetle hizalı değil"

object KaynakIsaretleri {
    const val ALTAFSIR_EKSIK_CUMLESI = "تفسير هذه الآية غير موجود"

    /**
     * Altafsir (005) için ayıklanmış tek ayet tefsiri bu boyutu aşıyorsa
     * büyük olasılıkla sitenin bütün sayfası (menü, CSS, betik) içerik
     * sanılmıştır (Python SUSPICIOUS_CONTENT_SIZE).
     */
    const val SUPHELI_ICERIK_BAYT = 40 * 1024

    /**
     * Kayıt gerçek tefsir metni değil mi: sitenin "tefsir yok" cümlesi
     * geçiyor ya da Altafsir'de şüpheli büyüklükte (Python is_invalid_content).
     */
    fun gecersizMi(kaynak: KaynakTanimi, icerik: String): Boolean {
        if (icerik.isEmpty() || icerik.trim() == OnbellekYoneticisi.BULUNAMADI_ISARETI) return false
        if (isaretler(kaynak).any { it in icerik }) return true
        return kaynak.kimlik == "005" && icerik.length * 3 > SUPHELI_ICERIK_BAYT && icerik.encodeToByteArray().size > SUPHELI_ICERIK_BAYT
    }

    fun isaretler(kaynak: KaynakTanimi): List<String> =
        if (kaynak.bulunamadiIsaretleri.isNotEmpty()) kaynak.bulunamadiIsaretleri
        else if (kaynak.kimlik == "005") listOf(ALTAFSIR_EKSIK_CUMLESI) else emptyList()
}

/** Ağ hatasını arayüzün göstereceği sebebe çevirir; gerçek ileti korunur. */
internal fun AgHatasi.sebep(): IndirmeSebebi {
    val ayrinti = message.orEmpty()
    return when (tur) {
        AgHatasiTuru.BAGLANTI_YOK -> IndirmeSebebi.BaglantiYok
        AgHatasiTuru.SUNUCUYA_ULASILAMADI -> IndirmeSebebi.SunucuyaUlasilamadi(ayrinti)
        AgHatasiTuru.GUVENLI_BAGLANTI -> IndirmeSebebi.GuvenliBaglantiHatasi(ayrinti)
        AgHatasiTuru.DIGER -> IndirmeSebebi.BaglantiHatasi(ayrinti)
    }
}
