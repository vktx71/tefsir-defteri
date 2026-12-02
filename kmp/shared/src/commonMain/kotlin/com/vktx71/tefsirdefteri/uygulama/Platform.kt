package com.vktx71.tefsirdefteri.uygulama

import com.vktx71.tefsirdefteri.disaaktarma.DisaAktarmaIlerlemesi
import com.vktx71.tefsirdefteri.disaaktarma.DisaAktarmaOgesi
import com.vktx71.tefsirdefteri.disaaktarma.KapakGorseli
import com.vktx71.tefsirdefteri.disaaktarma.PdfSecenekleri
import com.vktx71.tefsirdefteri.disaaktarma.PdfTema
import com.vktx71.tefsirdefteri.disaaktarma.YaziTipi
import com.vktx71.tefsirdefteri.kapak.KapakUretici
import okio.Path

/** Platformda PDF basımı (Android'de WebView). */
fun interface PdfBasici {
    suspend fun bas(
        hedef: Path,
        ad: String,
        aciklama: String,
        ogeler: List<DisaAktarmaOgesi>,
        tema: PdfTema,
        kapak: KapakGorseli?,
        yaziTipleri: List<YaziTipi>,
        secenekler: PdfSecenekleri,
        ilerleme: DisaAktarmaIlerlemesi,
    ): List<Path>
}

/** Yerelden eklenecek kaynak deposunun seçileceği biçim. */
enum class KaynakSecimTuru { KLASOR, ZIP }

/**
 * Ortak arayüzün platformdan istediği her şey. Android uygulaması bunu
 * etkinlik ve bağlamla gerçekler; ortak kod platform sınıfı görmez.
 */
interface PlatformHizmetleri {
    val surum: String

    /** Uygulamanın kendi ayar dosyaları. */
    val ayarKlasoru: Path

    /** İndirilen tefsirlerin önbelleği. */
    val onbellekKlasoru: Path

    /** İçe aktarılan yerel kaynak depolarının kopyalandığı klasör. */
    val yerelKaynakKlasoru: Path

    /** Şu an kullanılabilen depolama kökleri; hafıza kartı takılı değilse listede yoktur. */
    fun depolamaKokleri(): Map<DepolamaYeri, Path>

    val pdfBasici: PdfBasici?
    val kapakUretici: KapakUretici?

    /** Uygulama ekranda mı; değilse dışa aktarma bitince bildirim gösterilir. */
    val onPlanda: Boolean

    fun dosyayiAc(yol: Path): Boolean
    fun paylas(yollar: List<Path>): Boolean

    /** Üretim bitince Aç ve Paylaş düğmeli bildirim. */
    fun uretimBildirimi(baslik: String, metin: String, yollar: List<Path>)

    /** Android 13 ve üstünde bildirim izni; gerekmiyorsa hemen döner. */
    suspend fun bildirimIzniIste()

    /** Galeriden görsel seçtirir; vazgeçilirse null. */
    suspend fun gorselSec(): ByteArray?

    /**
     * Kullanıcıya depo seçtirir, [hedefKlasor] altına kopyalar ve kopyanın
     * kökünü döndürür; vazgeçilirse null.
     */
    suspend fun kaynakDeposuSec(tur: KaynakSecimTuru, hedefKlasor: Path): Path?

    fun diliUygula(dil: UygulamaDili)
}
