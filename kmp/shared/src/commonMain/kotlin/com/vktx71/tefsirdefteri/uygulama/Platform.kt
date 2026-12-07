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

    /** Kullanıcının ev klasörü (elle yazılan yolda "~" genişletmesi); bilinmiyorsa null. */
    val evKlasoru: String? get() = null

    /** Uygulamanın kendi ayar dosyaları. */
    val ayarKlasoru: Path

    /** İndirilen tefsirlerin önbelleği. */
    val onbellekKlasoru: Path

    /** İçe aktarılan yerel kaynak depolarının kopyalandığı klasör. */
    val yerelKaynakKlasoru: Path

    /** Şu an kullanılabilen depolama kökleri; hafıza kartı takılı değilse listede yoktur. */
    fun depolamaKokleri(): Map<DepolamaYeri, Path>

    /**
     * Sistemin dil tercihleri (BCP-47, öncelik sırasıyla). Ayar dosyası
     * yokken (ilk açılış) arayüz dili bunlardan ilk desteklenen olur.
     */
    fun sistemDilEtiketleri(): List<String> = emptyList()

    /**
     * Kullanıcı depolama yeri (hafıza kartı ya da telefon hafızası)
     * seçebilir mi. Yalnız Android'de anlamlıdır; masaüstünde tek kök vardır.
     */
    val depolamaYeriSecilebilir: Boolean get() = true

    /**
     * Defter ve önbellek klasörü Ayarlar'dan serbestçe seçilebilir mi
     * (masaüstü). Android'de depolama yeri seçimi kullanılır.
     */
    val klasorSecilebilir: Boolean get() = false

    /**
     * Görsel seçici bir dosya penceresi mi (masaüstü). Yanlışsa galeri
     * seçicisidir (Android); düğme metni buna göre değişir.
     */
    val gorselDosyadanSecilir: Boolean get() = false

    /**
     * Depolama köklerine ek olarak dosya açma ve paylaşmaya izinli
     * klasörler: seçilmiş defter klasörü ve dışarıdan açılmış defterlerin
     * klasörleri. Kapsayıcı her değişiklikte günceller.
     */
    fun ekIzinliKokleriAyarla(kokler: List<Path>) {}

    /** Klasör seçtirir; desteklenmiyorsa ya da vazgeçilirse null. */
    suspend fun klasorSec(baslik: String): Path? = null

    /** Defter dosyası (.tdp) seçtirir; desteklenmiyorsa ya da vazgeçilirse null. */
    suspend fun defterDosyasiSec(baslik: String): Path? = null

    val pdfBasici: PdfBasici?
    val kapakUretici: KapakUretici?

    /** Uygulama ekranda mı; değilse dışa aktarma bitince bildirim gösterilir. */
    val onPlanda: Boolean

    /**
     * Dosyayı uygun uygulamayla açtırır. Yalnız uygulamanın çıktı
     * klasörlerindeki dosyalar açılır. Başarısızlığı platform kullanıcıya
     * ve ekran okuyucuya kendisi duyurur; dönen değer ekranın ek tepkisi
     * (ör. listeyi yenileme) içindir.
     */
    fun dosyayiAc(yol: Path): DosyaIslemSonucu

    /** Dosyaları paylaştırır; kurallar [dosyayiAc] ile aynıdır. */
    fun paylas(yollar: List<Path>): DosyaIslemSonucu

    /** Üretim bitince Aç ve Paylaş düğmeli bildirim. */
    fun uretimBildirimi(baslik: String, metin: String, yollar: List<Path>)

    /**
     * Android 13 ve üstünde bildirim izni. İsteği başlatır ve kullanıcının
     * yanıtını beklemeden döner; aynı anda gelen istekler tek izin
     * penceresinde birleşir. Gerekmiyorsa hemen döner.
     */
    suspend fun bildirimIzniIste()

    /**
     * Galeriden görsel seçtirir; vazgeçilirse ya da başka bir seçici
     * açıksa null. Görsel [com.vktx71.tefsirdefteri.kapak.KapakDosyasi.EN_BUYUK_BAYT]
     * sınırını aşarsa [com.vktx71.tefsirdefteri.kapak.KapakBoyutHatasi] atar.
     */
    suspend fun gorselSec(): ByteArray?

    /**
     * Kullanıcıya depo seçtirir, sınırlı ve iptal edilebilir biçimde
     * geçici alana kopyalar, künyeyi doğruladıktan sonra [hedefKlasor]
     * olarak yayımlar ve onu döndürür; vazgeçilirse null. Hata ya da
     * iptalde [hedefKlasor] oluşmaz, geçici alan silinir
     * ([com.vktx71.tefsirdefteri.kaynak.DepoIceAktarici]).
     */
    suspend fun kaynakDeposuSec(tur: KaynakSecimTuru, hedefKlasor: Path): Path?

    fun diliUygula(dil: UygulamaDili)

    /**
     * "Sistem dili" seçildi: [dil] sistem dillerinden bulunan dildir.
     * Android 13+ uygulamaya özel dili temizler ki sistem dili izlensin;
     * öteki platformlarda [diliUygula] ile aynıdır.
     */
    fun sistemDiliniUygula(dil: UygulamaDili) = diliUygula(dil)

    /** Uygulama içi güncelleme denetimi yapılır mı (mağaza ve MSIX paketinde güncellemeyi mağaza yönetir). */
    val guncellemeDenetlenebilir: Boolean get() = true

    /**
     * Bu kurulumun kendini güncelleyebileceği kurulum dosyası adları
     * (öncelik sırasıyla); boşsa güncelleme penceresi yalnız sürüm sayfasını açar.
     */
    fun kurulumAdlari(surum: String): List<String> = emptyList()

    /**
     * Kurulum dosyasını indirir, SHA-256 özetiyle doğrular ve kurucuyu
     * başlatır. Başlarsa uygulama kapanmalıdır. [ilerleme] (inen, toplam).
     * Özet yoksa ya da tutmazsa hata atar, kurucu çalışmaz.
     */
    suspend fun guncellemeyiKur(dosya: com.vktx71.tefsirdefteri.guncelleme.KurulumDosyasi, ilerleme: (Long, Long) -> Unit) {
        throw UnsupportedOperationException("Bu platformda uygulama içi kurulum yok")
    }
}

/** Dosya açma ya da paylaşmanın sonucu. */
enum class DosyaIslemSonucu {
    TAMAM,

    /** Dosya yok ya da artık okunamıyor (silinmiş, hafıza kartı çıkarılmış). */
    DOSYA_YOK,

    /** Dosya uygulamanın paylaşabileceği bir klasörde değil. */
    IZIN_YOK,

    /** Bu dosyayı açabilecek ya da paylaşabilecek uygulama yok. */
    UYGULAMA_YOK,

    HATA,
    ;

    val basarili: Boolean get() = this == TAMAM
}
