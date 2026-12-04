package com.vktx71.tefsirdefteri.uygulama

import com.vktx71.tefsirdefteri.cekirdek.Defter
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
import com.vktx71.tefsirdefteri.kaynak.TefsirKaynaklari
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
        val d = defter.copy(gruplama = istek.gruplama)
        val ogeler = IcerikDuzenleyici.duzenle(d, kaynaklar.katalog, kaynaklar.icerikOkuyucu())
        val ozet = IcerikOzeti.hesapla(ogeler)
        if (!istek.eksikIcerigeIzin && !ozet.tam) throw EksikIcerikHatasi(ozet)
        val metinler = DisaAktarmaMetinleri.dilIcin(istek.belgeDili)
        val yaziTipleri = DisaAktarmaKaynaklari.yaziTipleri()
        val kapak = kapakHazirla(defter, istek.kapak, defterKlasoru)
        iptalDenetimi()
        fs.createDirectories(cikisKlasoru)
        val ad = DosyaAdi.guvenli(defter.ad)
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
                    bayt?.let { uretici.hazirla(KapakKaynagi.Bayt(it)) } ?: otomatik(defter)
                }
                KapakTuru.OTOMATIK -> otomatik(defter)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun otomatik(defter: Defter): KapakGorseli? {
        val uretici = platform?.kapakUretici ?: return null
        return uretici.hazirla(
            KapakKaynagi.Otomatik(defter.ad, defter.aciklama),
            DisaAktarmaKaynaklari.kapakSablonu(),
            DisaAktarmaKaynaklari.kapakYaziTipi(),
        )
    }
}
