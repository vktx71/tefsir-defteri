package com.vktx71.tefsirdefteri.uygulama

import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.DisaAktarmaBicimi
import com.vktx71.tefsirdefteri.cekirdek.DosyaAdi
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.cekirdek.KapakAyari
import com.vktx71.tefsirdefteri.cekirdek.KapakTuru
import com.vktx71.tefsirdefteri.disaaktarma.DisaAktarmaKaynaklari
import com.vktx71.tefsirdefteri.disaaktarma.EpubSecenekleri
import com.vktx71.tefsirdefteri.disaaktarma.EpubUretici
import com.vktx71.tefsirdefteri.disaaktarma.HtmlSecenekleri
import com.vktx71.tefsirdefteri.disaaktarma.HtmlUretici
import com.vktx71.tefsirdefteri.disaaktarma.IcerikDuzenleyici
import com.vktx71.tefsirdefteri.disaaktarma.KapakGorseli
import com.vktx71.tefsirdefteri.disaaktarma.PdfSecenekleri
import com.vktx71.tefsirdefteri.disaaktarma.PdfTema
import com.vktx71.tefsirdefteri.kapak.KapakKaynagi
import com.vktx71.tefsirdefteri.kaynak.TefsirKaynaklari
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path

data class DisaAktarmaIstegi(
    val bicimler: Set<DisaAktarmaBicimi>,
    val gruplama: Gruplama,
    val pdfTema: PdfTema,
    val kapak: KapakAyari,
)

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
     * @param defterKlasoru özel kapak dosyasının aranacağı klasör; hızlı belgede null.
     * @param ilerleme 0 ile 1 arası genel ilerleme.
     */
    suspend fun uret(
        defter: Defter,
        cikisKlasoru: Path,
        defterKlasoru: Path?,
        istek: DisaAktarmaIstegi,
        ilerleme: (Float) -> Unit = {},
    ): List<Path> = withContext(Dispatchers.Default) {
        require(istek.bicimler.isNotEmpty()) { "En az bir biçim seçilmeli" }
        val d = defter.copy(gruplama = istek.gruplama)
        val ogeler = IcerikDuzenleyici.duzenle(d, kaynaklar.katalog, kaynaklar.icerikOkuyucu())
        val yaziTipleri = DisaAktarmaKaynaklari.yaziTipleri()
        val kapak = kapakHazirla(defter, istek.kapak, defterKlasoru)
        fs.createDirectories(cikisKlasoru)
        val ad = DosyaAdi.guvenli(defter.ad)
        val sirali = DisaAktarmaBicimi.entries.filter { it in istek.bicimler }
        val yazilan = mutableListOf<Path>()
        for ((i, bicim) in sirali.withIndex()) {
            val pay = 1f / sirali.size
            val taban = i * pay
            ilerleme(taban)
            when (bicim) {
                DisaAktarmaBicimi.EPUB -> {
                    val hedef = cikisKlasoru / "$ad.epub"
                    EpubUretici().dosyayaYaz(
                        fs, hedef, defter.ad, defter.aciklama, ogeler, kapak, yaziTipleri,
                        EpubSecenekleri(kapakDahil = defter.disaAktarma.epub.kapak && kapak != null),
                    ) { yuzde, _ -> ilerleme(taban + pay * yuzde / 100f) }
                    yazilan += hedef
                }
                DisaAktarmaBicimi.HTML -> {
                    val hedef = cikisKlasoru / "$ad.html"
                    HtmlUretici().dosyayaYaz(
                        fs, hedef, defter.ad, defter.aciklama, ogeler, yaziTipleri,
                        HtmlSecenekleri(defter.disaAktarma.html.icindekiler, defter.disaAktarma.html.yaziTipiGom),
                    )
                    yazilan += hedef
                }
                DisaAktarmaBicimi.PDF -> {
                    val basici = platform?.pdfBasici ?: error("PDF bu platformda üretilemiyor")
                    val p = defter.disaAktarma.pdf
                    yazilan += basici.bas(
                        cikisKlasoru / "$ad.pdf", defter.ad, defter.aciklama, ogeler, istek.pdfTema,
                        kapak, yaziTipleri, PdfSecenekleri(p.kapak, p.icindekiler, p.yaziBoyutu),
                    ) { yuzde, _ -> ilerleme(taban + pay * yuzde / 100f) }
                }
            }
        }
        ilerleme(1f)
        yazilan
    }

    private suspend fun kapakHazirla(defter: Defter, ayar: KapakAyari, klasor: Path?): KapakGorseli? {
        val uretici = platform?.kapakUretici ?: return null
        return runCatching {
            when (ayar.tur) {
                KapakTuru.YOK -> null
                KapakTuru.OZEL -> {
                    val dosya = ayar.ozelDosya?.let { klasor?.div(it) }
                    if (dosya != null && fs.exists(dosya)) uretici.hazirla(KapakKaynagi.Dosya(dosya))
                    else otomatik(defter)
                }
                KapakTuru.OTOMATIK -> otomatik(defter)
            }
        }.getOrNull()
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
