package com.vktx71.tefsirdefteri.kaynak

import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.DosyaAdi
import com.vktx71.tefsirdefteri.cekirdek.IcerikOkuyucu
import com.vktx71.tefsirdefteri.cekirdek.IndirmeOgesi
import com.vktx71.tefsirdefteri.cekirdek.IndirmeYoneticisi
import com.vktx71.tefsirdefteri.cekirdek.OnbellekAnahtari
import com.vktx71.tefsirdefteri.cekirdek.OnbellekIcerigi
import com.vktx71.tefsirdefteri.cekirdek.OnbellekYoneticisi
import com.vktx71.tefsirdefteri.cekirdek.OnbellekAraclari
import com.vktx71.tefsirdefteri.cekirdek.Sureler
import com.vktx71.tefsirdefteri.kaynaklar.Res
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import okio.FileSystem
import okio.Path

/** Paketle gelen katalog (masaüstü config/kaynaklar.json ve tefsirler.json'un kopyası). */
suspend fun paketliKatalog(): KaynakKatalogu = KaynakKatalogu.coz(
    Res.readBytes("files/katalog/kaynaklar.json").decodeToString(),
    Res.readBytes("files/katalog/tefsirler.json").decodeToString(),
)

/**
 * Kaynak katmanının tek giriş noktası: paketli katalog ile yerel
 * depoları birleştirir, önbelleği (yerel depo ve "tefsir yok"
 * işaretleriyle) kurar, indiricileri İndirme yöneticisine bağlar.
 * Masaüstündeki load_all_configs + DownloadManager kurulumu.
 */
class TefsirKaynaklari(
    private val fs: FileSystem,
    onbellekKoku: Path,
    ayarKlasoru: Path,
    private val paketli: KaynakKatalogu,
    httpIstemcisi: HttpIstemcisi = KtorHttpIstemcisi(),
    dnsCozucu: suspend (String) -> List<ByteArray>? = ::adresleriCoz,
    private val rastgele: Random = Random.Default,
) {
    val yerelKaynaklar = YerelKaynaklar(fs, ayarKlasoru)

    var katalog: KaynakKatalogu = paketli
        private set
    var uyarilar: List<String> = emptyList()
        private set

    val onbellek = OnbellekYoneticisi(
        fs = fs,
        kok = onbellekKoku,
        gecersizIcerik = { kaynak, icerik -> katalog.kaynak(kaynak)?.let { k -> KaynakIsaretleri.gecersizMi(k, icerik) } == true },
        yerelDepo = KatalogYerelDepo(fs) { katalog.kaynaklar },
    )

    /** Önbellek bakım araçları (hatalı kayıt temizliği, quran.com hiza denetimi). */
    val araclar = OnbellekAraclari(fs, onbellek) { kaynak, icerik -> katalog.kaynak(kaynak)?.let { k -> KaynakIsaretleri.gecersizMi(k, icerik) } == true }

    val indirici = TefsirIndirici({ katalog }, onbellek, fs, GuvenliIstemci(httpIstemcisi, dnsCozucu))

    val indirmeYoneticisi = IndirmeYoneticisi(
        onbellek = onbellek,
        indiriciBul = { k -> if (katalog.kaynak(k) != null) indirici else null },
        bekleme = ::bekleme,
    )

    init {
        yenile()
    }

    /** Yerel depoları yeniden okur (masaüstü load_all_configs). */
    fun yenile() {
        val (k, u) = yerelKaynaklar.katalogaEkle(paketli)
        katalog = k
        uyarilar = u
    }

    /** Kaynağa özgü istek arası bekleme; aralıktan rastgele (random.uniform). */
    fun bekleme(kaynak: String): Duration {
        val (alt, ust) = katalog.kaynak(kaynak)?.beklemeAraligi ?: (2.25 to 5.25)
        if (ust <= alt) return alt.coerceAtLeast(0.0).seconds
        return (alt + rastgele.nextDouble() * (ust - alt)).seconds
    }

    // --- Yerel kaynaklar ---

    /** Depoyu ekler ve kataloğu yeniler; dönen kimlik kaynağındır. Hata [YerelKaynakHatasi]. */
    fun yerelKaynakEkle(depo: Path): String {
        val (kimlik, _) = yerelKaynaklar.ekle(depo, katalog.kaynaklar.keys)
        yenile()
        return kimlik
    }

    fun yerelKaynakSil(kimlik: String): Boolean {
        val silindi = yerelKaynaklar.sil(kimlik)
        if (silindi) yenile()
        return silindi
    }

    fun yerelKaynaklariListele(): List<KaynakTanimi> = katalog.kaynaklar.values.filter { it.yerelMi }.sortedBy { it.kimlik }

    // --- İndirme ---

    /** Defterin ayet ve tefsirlerinden indirme listesi (prepare_download_list). */
    fun indirmeListesi(
        ayetler: List<AyetRef>,
        tefsirKimlikleri: List<String>,
        atla: (tefsir: String, ayet: AyetRef) -> Boolean = { _, _ -> false },
    ): List<IndirmeOgesi> =
        tefsirKimlikleri.flatMap { tid ->
            val t = katalog.tefsir(tid) ?: return@flatMap emptyList()
            if (!DosyaAdi.kimlikGuvenliMi(t.kaynak) || !DosyaAdi.kimlikGuvenliMi(t.kaynakTefsirKimligi)) return@flatMap emptyList()
            ayetler.filter { it.gecerli && !atla(tid, it) }.map { IndirmeOgesi(t.kaynak, t.kaynakTefsirKimligi, it, t.ad) }
        }

    /**
     * Defterin kitaba girecek bölümleri: yok sayılan (tefsir, ayet) çiftleri
     * listeye girmez; kitap çıktısı da onları atlar (IcerikDuzenleyici).
     * Eksik sayımı, eksik indirme ve kendiliğinden indirme bunu kullanır.
     */
    fun indirmeListesi(
        defter: Defter,
        ayetler: List<AyetRef> = defter.ayetler,
        tefsirKimlikleri: List<String> = defter.tefsirler,
    ): List<IndirmeOgesi> =
        indirmeListesi(ayetler, tefsirKimlikleri) { tid, a -> defter.yokSayildiMi(tid, a.sure, a.ayet) }

    // --- Okuma ---

    /**
     * Önbellekten okuyan [IcerikOkuyucu]; masaüstü get_cached_content ve
     * download_ayah'ın önbellek dalı: eski önbellekte temizlenmemiş
     * altafsir içeriği temizlenir, bölünmemiş sure sayfası ayetlere
     * bölünür, sitenin "tefsir yok" cümlesini taşıyan dosya işaretçiye
     * çevrilir.
     */
    fun icerikOkuyucu(): IcerikOkuyucu = IcerikOkuyucu { kaynak, tefsir, ayet ->
        if (!DosyaAdi.kimlikGuvenliMi(kaynak) || !DosyaAdi.kimlikGuvenliMi(tefsir) || !ayet.gecerli) return@IcerikOkuyucu null
        val anahtar = OnbellekAnahtari(kaynak, tefsir, ayet)
        val tanim = katalog.kaynak(kaynak)
        when (val i = onbellek.oku(anahtar)) {
            OnbellekIcerigi.Yok -> null
            OnbellekIcerigi.Bulunamadi -> {
                // Kesin "tefsir yok" cümlesi taşıyan eski dosya işaretçiyle değiştirilir
                if (tanim != null && !onbellek.bulunamadiIsaretliMi(anahtar)) {
                    runCatching { onbellek.bulunamadiOlarakIsaretle(anahtar) }
                }
                OnbellekYoneticisi.BULUNAMADI_ISARETI
            }
            is OnbellekIcerigi.Metin -> {
                var html = i.html
                if (tanim != null && tanim.altafsirTemizligi && "AyahMenu" in html) {
                    TefsirIndirici.eskiAltafsirTemizle(html)?.let { temiz ->
                        runCatching { onbellek.kaydet(anahtar, temiz) }
                        html = temiz
                    }
                }
                if (tanim != null) {
                    val bolumler = AyetBolucu.kaynakIcinBol(tanim, html, Sureler.ayetSayisi(ayet.sure))
                    if (bolumler != null && ayet.ayet in bolumler) {
                        for ((n, b) in bolumler) {
                            val r = AyetRef(ayet.sure, n)
                            if (r.gecerli) runCatching { onbellek.kaydet(OnbellekAnahtari(kaynak, tefsir, r), b) }
                        }
                        html = bolumler.getValue(ayet.ayet)
                    }
                }
                html
            }
        }
    }
}
