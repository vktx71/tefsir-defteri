package com.vktx71.tefsirdefteri.uygulama

import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.DefterDeposu
import com.vktx71.tefsirdefteri.cekirdek.DisaAktarmaBicimi
import com.vktx71.tefsirdefteri.cekirdek.DosyaAdi
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.cekirdek.KapakAyari
import com.vktx71.tefsirdefteri.cekirdek.KapakTuru
import com.vktx71.tefsirdefteri.disaaktarma.DisaAktarmaKaynaklari
import com.vktx71.tefsirdefteri.disaaktarma.DisaAktarmaMetinleri
import com.vktx71.tefsirdefteri.disaaktarma.EpubSecenekleri
import com.vktx71.tefsirdefteri.disaaktarma.EpubUretici
import com.vktx71.tefsirdefteri.disaaktarma.HtmlSecenekleri
import com.vktx71.tefsirdefteri.disaaktarma.HtmlUretici
import com.vktx71.tefsirdefteri.disaaktarma.IcerikDuzenleyici
import com.vktx71.tefsirdefteri.disaaktarma.IcerikOzeti
import com.vktx71.tefsirdefteri.disaaktarma.KapakGorseli
import com.vktx71.tefsirdefteri.disaaktarma.PdfSecenekleri
import com.vktx71.tefsirdefteri.disaaktarma.PdfTema
import com.vktx71.tefsirdefteri.kapak.KapakDosyasi
import com.vktx71.tefsirdefteri.kapak.KapakKaynagi
import com.vktx71.tefsirdefteri.kapak.OtomatikKapak
import com.vktx71.tefsirdefteri.kaynak.TefsirKaynaklari
import com.vktx71.tefsirdefteri.yonlendirme.YonlendirmeTaramasi
import com.vktx71.tefsirdefteri.yonlendirme.tamYonlendirmeleriYokSay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path

data class DisaAktarmaIstegi(
    val bicimler: Set<DisaAktarmaBicimi>,
    val gruplama: Gruplama,
    val pdfTema: PdfTema,
    val kapak: KapakAyari,
    /**
     * Belgenin dili ("tr", "en", "ar"): kök lang/dir, içindekiler, bölüm
     * etiketleri ve yer tutucu metinler bu dilde yazılır. Genellikle
     * arayüz dilinin kodu verilir.
     */
    val belgeDili: String = "tr",
    /**
     * false ise indirilmemiş ya da okunamamış bölüm varken hiç dosya
     * yazılmaz, [EksikIcerikHatasi] fırlatılır. true ise kitap yine
     * üretilir; eksikler [DisaAktarmaSonucu.icerik] içinde bildirilir.
     */
    val eksikIcerigeIzin: Boolean = true,
    /**
     * Gruplu ayetlerde ardışık özdeş tefsir metni tek bölümde birleştirilir
     * (Python merge_repeats). false ise her ayet ayrı bölüm olur.
     */
    val tekrarlariBirlestir: Boolean = true,
    /** Çıktı dosyalarının uzantısız adı; null ise defter adından ([ciktiAdi]). */
    val dosyaAdi: String? = null,
    /**
     * İçeriği yalnız başka bir ayete yönlendirmeden ibaret bölümler
     * ("6. ayete bakınız") çıktıya alınmaz. Yalnız hedefi aynı tefsirde
     * çıktıda olanlar atlanır; defter dosyası değişmez.
     */
    val tamYonlendirmeleriAtla: Boolean = false,
    /** Uygulama genelindeki kaynak başına yönlendirme kelimeleri (tarama için). */
    val yonlendirmeKelimeleri: Map<String, String> = emptyMap(),
)

/** Tek bir çıktı dosyasının sonucu; [hata] null ise dosya yazıldı. */
data class DosyaSonucu(
    val bicim: DisaAktarmaBicimi,
    val yol: Path,
    val hata: Throwable? = null,
    /** PDF'te dosyanın teması (açık ya da koyu); öteki biçimlerde null. Ad sonekinden çıkarılmaz. */
    val tema: PdfTema? = null,
) {
    val basarili: Boolean get() = hata == null
}

/**
 * Bir dışa aktarmanın bütün sonucu: her dosyanın ayrı durumu ve
 * bölümlerin içerik özeti. Bir biçim hata verse de öteki biçimlerin
 * yazılan dosyaları burada kalır.
 */
data class DisaAktarmaSonucu(
    val dosyalar: List<DosyaSonucu>,
    val icerik: IcerikOzeti,
) {
    /** Başarıyla yazılan dosyalar. */
    val yazilanlar: List<Path> get() = dosyalar.filter { it.basarili }.map { it.yol }

    /** Yazılamayan dosyalar ve hataları. */
    val hatalilar: List<DosyaSonucu> get() = dosyalar.filter { !it.basarili }

    /** Bütün dosyalar yazıldı ve hiçbir bölüm eksik değil. */
    val tamamen: Boolean get() = hatalilar.isEmpty() && icerik.tam
}

/** Bir ya da daha çok dosya yazılamadı; yazılanlar [sonuc] içindedir. */
class DisaAktarmaHatasi(val sonuc: DisaAktarmaSonucu) : Exception(
    buildString {
        append(sonuc.hatalilar.joinToString("; ") { "${it.yol.name}: ${it.hata?.message ?: it.hata?.let { h -> h::class.simpleName }}" })
        if (sonuc.yazilanlar.isNotEmpty()) append(" (yazılan: ${sonuc.yazilanlar.joinToString(", ") { it.name }})")
    },
    sonuc.hatalilar.firstOrNull()?.hata,
)

/** Eksik içeriğe izin verilmeyen üretimde indirilmemiş ya da okunamamış bölüm var. */
class EksikIcerikHatasi(val ozet: IcerikOzeti) :
    Exception("${ozet.eksik} bölüm indirilmemiş, ${ozet.hatali} bölüm okunamadı")

/** Defterin exports klasörü sembolik bağ ya da defter klasörünün dışını gösteriyor. */
class DisaAktarmaKlasoruHatasi(val klasor: Path) :
    Exception("Dışa aktarma dizini proje klasörünün dışını gösteriyor: $klasor")

/**
 * Python project_exports_dir: exports sembolik bağsa ya da çözülmüş yolu
 * defter klasörünün dışındaysa yazılmaz; dışarıdan alınan bir defter
 * klasörü kullanıcının başka dosyalarını değiştiremez.
 */
fun disaAktarmaKlasorunuDenetle(fs: FileSystem, defterKlasoru: Path) {
    val exports = defterKlasoru / DefterDeposu.DISA_AKTARMA_KLASORU
    val m = fs.metadataOrNull(exports) ?: return
    if (m.symlinkTarget != null) throw DisaAktarmaKlasoruHatasi(exports)
    val kok = runCatching { fs.canonicalize(defterKlasoru) }.getOrNull() ?: return
    val gercek = runCatching { fs.canonicalize(exports) }.getOrNull() ?: return
    if (gercek.parent != kok) throw DisaAktarmaKlasoruHatasi(exports)
}

/**
 * Çıktı dosyasının adı (uzantısız). Ad Latin harflere çevrilemiyorsa
 * (Arapça adlı defter) defter klasörünün adı, o da olmazsa "defter"
 * kullanılır (Python safe_output_path fallback).
 */
fun ciktiAdi(defter: Defter, defterKlasoru: Path?): String {
    val yedek = defterKlasoru?.name?.let { DosyaAdi.guvenli(it, "defter") } ?: "defter"
    return DosyaAdi.guvenli(defter.ad, yedek)
}

/** [istek] ile yazılacak dosyaların yolları (PDF'te temaya göre bir ya da iki). */
fun disaAktarmaHedefleri(defter: Defter, cikisKlasoru: Path, defterKlasoru: Path?, istek: DisaAktarmaIstegi): List<Path> {
    val ad = istek.dosyaAdi ?: ciktiAdi(defter, defterKlasoru)
    return DisaAktarmaBicimi.entries.filter { it in istek.bicimler }.flatMap { b ->
        when (b) {
            DisaAktarmaBicimi.EPUB -> listOf(cikisKlasoru / "$ad.epub")
            DisaAktarmaBicimi.HTML -> listOf(cikisKlasoru / "$ad.html")
            DisaAktarmaBicimi.PDF -> PdfTema.ciktilar(cikisKlasoru / "$ad.pdf", istek.pdfTema).map { it.first }
        }
    }
}

/**
 * [klasor] içinde hiçbir çıktısı var olan bir dosyanın üzerine yazmayan
 * dosya adı: "ad", "ad-1", "ad-2"… (Python unique_output_path).
 */
fun cakismayanDosyaAdi(fs: FileSystem, defter: Defter, klasor: Path, istek: DisaAktarmaIstegi): String {
    val taban = ciktiAdi(defter, null)
    for (n in 0..999) {
        val aday = if (n == 0) taban else "$taban-$n"
        if (disaAktarmaHedefleri(defter, klasor, null, istek.copy(dosyaAdi = aday)).none { fs.exists(it) }) return aday
    }
    return "$taban-${kotlin.random.Random.nextLong().toULong().toString(16).take(8)}"
}

/**
 * Defteri seçilen biçimlerde dosyaya yazar. İçerik yalnız önbellekten
 * okunur; indirme bu sınıfın işi değildir.
 */
class DisaAktarici(
    private val fs: FileSystem,
    private val kaynaklar: TefsirKaynaklari,
    private val platform: PlatformHizmetleri?,
) {
    /**
     * [uretAyrintili] ile üretir; bir dosya bile yazılamazsa
     * [DisaAktarmaHatasi] fırlatır (yazılanlar hatanın içindedir).
     */
    suspend fun uret(
        defter: Defter,
        cikisKlasoru: Path,
        defterKlasoru: Path?,
        istek: DisaAktarmaIstegi,
        ilerleme: (Float) -> Unit = {},
    ): List<Path> {
        val sonuc = uretAyrintili(defter, cikisKlasoru, defterKlasoru, istek, ilerleme)
        if (sonuc.hatalilar.isNotEmpty()) throw DisaAktarmaHatasi(sonuc)
        return sonuc.yazilanlar
    }

    /**
     * Her biçimi (ve PDF'te her temayı) ayrı dener; her dosyanın sonucunu
     * ve bölümlerin içerik özetini döndürür. İptal edilirse
     * CancellationException yayılır; yarım dosya yayımlanmaz.
     *
     * @param defterKlasoru özel kapak dosyasının aranacağı klasör; hızlı belgede null.
     * @param ilerleme 0 ile 1 arası genel ilerleme.
     */
    suspend fun uretAyrintili(
        defter: Defter,
        cikisKlasoru: Path,
        defterKlasoru: Path?,
        istek: DisaAktarmaIstegi,
        ilerleme: (Float) -> Unit = {},
    ): DisaAktarmaSonucu = withContext(Dispatchers.Default) {
        require(istek.bicimler.isNotEmpty()) { "En az bir biçim seçilmeli" }
        val baglam = coroutineContext
        val iptalDenetimi: () -> Unit = { baglam.ensureActive() }
        var d = defter.copy(gruplama = istek.gruplama)
        if (istek.tamYonlendirmeleriAtla) {
            // Önbellekteki içerik taranır; yalnız yönlendirme olan bölümler bu çıktı için yok sayılır
            val atiflar = YonlendirmeTaramasi(kaynaklar.icerikOkuyucu(), kaynaklar.katalog, istek.yonlendirmeKelimeleri).tara(d)
            d = d.tamYonlendirmeleriYokSay(atiflar).defter
            iptalDenetimi()
        }
        val ogeler = IcerikDuzenleyici.duzenle(
            d, kaynaklar.katalog, kaynaklar.icerikOkuyucu(), istek.tekrarlariBirlestir,
            sureAdi = belgeSureAdi(istek.belgeDili),
        )
        val ozet = IcerikOzeti.hesapla(ogeler)
        if (!istek.eksikIcerigeIzin && !ozet.tam) throw EksikIcerikHatasi(ozet)
        val metinler = DisaAktarmaMetinleri.dilIcin(istek.belgeDili)
        val yaziTipleri = DisaAktarmaKaynaklari.yaziTipleri()
        val kapak = kapakHazirla(defter, istek.kapak, defterKlasoru)
        iptalDenetimi()
        if (defterKlasoru != null && cikisKlasoru == defterKlasoru / DefterDeposu.DISA_AKTARMA_KLASORU) {
            disaAktarmaKlasorunuDenetle(fs, defterKlasoru)
        }
        fs.createDirectories(cikisKlasoru)
        val ad = istek.dosyaAdi ?: ciktiAdi(defter, defterKlasoru)
        val sirali = DisaAktarmaBicimi.entries.filter { it in istek.bicimler }
        val sonuclar = mutableListOf<DosyaSonucu>()

        // Bir dosyanın hatası ötekileri durdurmaz; iptal ise hemen yayılır
        suspend fun dene(bicim: DisaAktarmaBicimi, yol: Path, tema: PdfTema? = null, is_: suspend () -> List<Path>) {
            iptalDenetimi()
            try {
                is_().forEach { sonuclar += DosyaSonucu(bicim, it, tema = tema) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                iptalDenetimi()
                sonuclar += DosyaSonucu(bicim, yol, e, tema)
            }
        }

        for ((i, bicim) in sirali.withIndex()) {
            val pay = 1f / sirali.size
            val taban = i * pay
            ilerleme(taban)
            when (bicim) {
                DisaAktarmaBicimi.EPUB -> {
                    val hedef = cikisKlasoru / "$ad.epub"
                    dene(bicim, hedef) {
                        EpubUretici(metinler).dosyayaYaz(
                            fs, hedef, defter.ad, defter.aciklama, ogeler, kapak, yaziTipleri,
                            EpubSecenekleri(
                                kapakDahil = defter.disaAktarma.epub.kapak && kapak != null,
                                icindekilerDahil = defter.disaAktarma.epub.icindekiler,
                                dil = istek.belgeDili,
                            ),
                            iptalDenetimi,
                        ) { yuzde, _ -> ilerleme(taban + pay * yuzde / 100f) }
                        listOf(hedef)
                    }
                }
                DisaAktarmaBicimi.HTML -> {
                    val hedef = cikisKlasoru / "$ad.html"
                    dene(bicim, hedef) {
                        HtmlUretici(metinler).dosyayaYaz(
                            fs, hedef, defter.ad, defter.aciklama, ogeler, yaziTipleri,
                            HtmlSecenekleri(
                                defter.disaAktarma.html.icindekiler, defter.disaAktarma.html.yaziTipiGom, istek.belgeDili,
                                kapak = kapak,
                            ),
                            iptalDenetimi,
                        )
                        listOf(hedef)
                    }
                }
                DisaAktarmaBicimi.PDF -> {
                    val taslak = cikisKlasoru / "$ad.pdf"
                    val p = defter.disaAktarma.pdf
                    val temalar = PdfTema.ciktilar(taslak, istek.pdfTema)
                    val basici = platform?.pdfBasici
                    // "İkisi birden" iki ayrı dosyadır; her birinin sonucu ayrı tutulur
                    for ((ti, cikti) in temalar.withIndex()) {
                        val (yol, tekTema) = cikti
                        val altPay = pay / temalar.size
                        val altTaban = taban + ti * altPay
                        dene(bicim, yol, tekTema) {
                            if (basici == null) error("PDF bu platformda üretilemiyor")
                            basici.bas(
                                taslak, defter.ad, defter.aciklama, ogeler, tekTema, kapak, yaziTipleri,
                                PdfSecenekleri(p.kapak, p.icindekiler, p.yaziBoyutu, istek.belgeDili),
                            ) { yuzde, _ -> ilerleme(altTaban + altPay * yuzde / 100f) }
                        }
                    }
                }
            }
        }
        ilerleme(1f)
        DisaAktarmaSonucu(sonuclar, ozet)
    }

    private suspend fun kapakHazirla(defter: Defter, ayar: KapakAyari, klasor: Path?): KapakGorseli? {
        val uretici = platform?.kapakUretici ?: return null
        // Kapak üretilemezse kitap kapaksız çıkar; iptal ise yutulmaz
        return try {
            when (ayar.tur) {
                KapakTuru.YOK -> null
                KapakTuru.OZEL -> {
                    // Ad, konum ve boyut denetlenir; raster doğrulamasını geçmeyen bayt çıktıya girmez
                    val bayt = klasor?.let { KapakDosyasi.oku(fs, it, ayar.ozelDosya) }
                    bayt?.let { uretici.hazirla(KapakKaynagi.Bayt(it)) } ?: otomatik(defter, klasor)
                }
                KapakTuru.OTOMATIK -> otomatik(defter, klasor)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Otomatik kapak: defter klasöründe font.ttf varsa onunla çizilir ve
     * klasöre auto_cover.png olarak da yazılır (Python uyumu).
     */
    private suspend fun otomatik(defter: Defter, klasor: Path?): KapakGorseli? {
        val uretici = platform?.kapakUretici ?: return null
        val png = OtomatikKapak.png(uretici, fs, defter.ad, defter.aciklama, klasor)
        if (klasor != null) OtomatikKapak.kaydet(fs, klasor, png)
        return uretici.hazirla(KapakKaynagi.Bayt(png))
    }
}

/**
 * Belge dilinde sure adı (Carbon O-1): Arapça ve İngilizce kitabın başlık,
 * içindekiler ve PDF yer imlerinde sure adı Türkçe kalmasın.
 */
internal fun belgeSureAdi(belgeDili: String): (com.vktx71.tefsirdefteri.cekirdek.Sure) -> String = when (belgeDili) {
    "ar" -> { s -> s.arapcaAd }
    "en" -> { s -> s.ingilizceAd }
    else -> { s -> s.ad }
}
