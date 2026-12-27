package com.vktx71.tefsirdefteri.ui.defter

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.vktx71.tefsirdefteri.cekirdek.DisaAktarmaBicimi
import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.cekirdek.ListelenmeyenOge
import com.vktx71.tefsirdefteri.cekirdek.listelenmeyenleriGeriAl
import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.DefterDosyasi
import com.vktx71.tefsirdefteri.cekirdek.DefterHatasi
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.cekirdek.IndirmeOzeti
import com.vktx71.tefsirdefteri.cekirdek.OkumaDurumu
import com.vktx71.tefsirdefteri.cekirdek.OkumaSekmesi
import com.vktx71.tefsirdefteri.cekirdek.OnbellekYoneticisi
import com.vktx71.tefsirdefteri.cekirdek.OnbellekAnahtari
import com.vktx71.tefsirdefteri.ui.bilesen.BolumIndirmeDurumu
import com.vktx71.tefsirdefteri.okuma.AgacEylemi
import com.vktx71.tefsirdefteri.okuma.DefterAgaci
import com.vktx71.tefsirdefteri.kaynak.TefsirIndirici
import com.vktx71.tefsirdefteri.cekirdek.UretilenBelgeler
import com.vktx71.tefsirdefteri.ui.bilesen.EkranDurumu
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeDurumu
import com.vktx71.tefsirdefteri.ui.bilesen.IndirmeIsi
import com.vktx71.tefsirdefteri.ui.defteriDisaAktar
import com.vktx71.tefsirdefteri.uygulama.DisaAktarmaIstegi
import com.vktx71.tefsirdefteri.ui.hataMetni
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import com.vktx71.tefsirdefteri.yonlendirme.BulunanYonlendirme
import com.vktx71.tefsirdefteri.yonlendirme.YonlendirmeTaramasi
import com.vktx71.tefsirdefteri.yonlendirme.KaynakKelimesi
import com.vktx71.tefsirdefteri.yonlendirme.TamYonlendirmeSonucu
import com.vktx71.tefsirdefteri.yonlendirme.tamYonlendirmeleriYokSay
import com.vktx71.tefsirdefteri.yonlendirme.yokSayilmayanYonlendirmeler
import com.vktx71.tefsirdefteri.yonlendirme.cozulmemisYonlendirmeSayisi
import com.vktx71.tefsirdefteri.yonlendirme.yonlendirmeAyetiniDegistir
import com.vktx71.tefsirdefteri.yonlendirme.yonlendirmeYokSaymayiDegistir
import com.vktx71.tefsirdefteri.yonlendirme.kaynakAyetGizlemeyiDegistir
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okio.Path

/** Okuma panelinde gösterilen tek tefsir içeriği. */
sealed interface IcerikDurumu {
    data object Yukleniyor : IcerikDurumu
    /** Önbellekte yok; indirilmesi gerekir. */
    data object Indirilmemis : IcerikDurumu
    /** Kaynak bu ayet için tefsir vermiyor. */
    data object KaynaktaYok : IcerikDurumu
    data class Metin(val html: String, val dil: String) : IcerikDurumu
    data class Hata(val mesaj: String) : IcerikDurumu
}

/**
 * Arka plan yönlendirme taramasının durumu (masaüstündeki durum çubuğu
 * düğmesinin idle/scanning/waiting halleri). Sonuçlar ayrı tutulur ki
 * yeniden tarama sürerken sayaç eski sonucu göstermeye devam etsin.
 */
sealed interface YonlendirmeDurumu {
    data object Bosta : YonlendirmeDurumu
    /** İndirme sürüyor; bitince tarama kendiliğinden başlayacak. */
    data object IndirmeBekleniyor : YonlendirmeDurumu
    data class Suruyor(val taranan: Int, val toplam: Int) : YonlendirmeDurumu
    data class Hata(val mesaj: String) : YonlendirmeDurumu
}

/**
 * Defter çalışma ekranının durumu: açık defter, okuma sekmeleri,
 * ağaç ve yönlendirme taraması. Her değişiklik diske hemen yazılır.
 */
class DefterModeli(private val k: UygulamaKapsayici, val yol: Path) {
    var durum by mutableStateOf<EkranDurumu<DefterDosyasi>>(EkranDurumu.Yukleniyor)
        private set

    /** Kayıt sırasında çıkan son hata; ekranda Snackbar ile gösterilir. */
    var kayitHatasi by mutableStateOf<String?>(null)

    /**
     * Son kayıt denemesinin hatası; başarılı kayıt temizler. Ekran bildirimi
     * [kayitHatasi]'nı sıfırlasa da kalır; kapanışta sorulur (Madde 27).
     */
    var sonKayitHatasi: String? = null
        private set

    /** Daha yeni sürümün yazdığı defter: değişiklik kaydedilmez. */
    val saltOkunur: Boolean get() = onayli?.saltOkunur == true

    /**
     * Başka yerde değişen defter yüzünden kaydedilemeyen son kullanıcı
     * değişikliği. Defter yeniden okunduktan sonra [cakisaniYenidenUygula]
     * ile güncel hale uygulanabilir; ekran Snackbar eylemiyle sunar.
     */
    var bekleyenDegisiklik by mutableStateOf<((Defter) -> Defter)?>(null)
        private set

    /** Kayıtlar sırayla: her dönüşüm diskte onaylanmış son sürüm üzerine uygulanır. */
    private val kayitKilidi = Mutex()

    /** Diskte onaylanmış son sürüm; ekrandaki iyimser görüntü bundan türer. */
    private var onayli: DefterDosyasi? = null

    // --- Okuma sekmeleri ---
    var sekmeler by mutableStateOf<List<OkumaSekmesi>>(emptyList())
        private set
    var etkinSekme by mutableStateOf(0)
        private set
    /** Geniş ekranda yan yana karşılaştırmada sağ panelin sekmesi; null ise bölünmemiş. */
    var ikinciSekme by mutableStateOf<Int?>(null)
        private set

    // --- Ağaç ---
    /**
     * Ağacın gruplaması defterin kendi gruplamasıdır (Python'daki gibi):
     * ağaçtan değiştirmek [gruplamaDegistir] ile `.tdp`'ye yazılır, dışa
     * aktarma ve önceki/sonraki bölüm sırası da aynı seçimi izler.
     */
    val agacGruplamasi: Gruplama get() = defter?.gruplama ?: Gruplama.AYETE_GORE
    var agacArama by mutableStateOf("")
    var acikDugumler by mutableStateOf<Set<String>>(emptySet())

    val indirme = IndirmeIsi(k)
    var yonlendirme by mutableStateOf<YonlendirmeDurumu>(YonlendirmeDurumu.Bosta)
        private set
    /** Son taramanın bütün sonuçları (yok sayılanlar dahil); null ise henüz taranmadı. */
    var yonlendirmeSonuclari by mutableStateOf<List<BulunanYonlendirme>?>(null)
        private set
    /** Pencerede yok sayılanlar da listelensin (masaüstü "Yok sayılanları göster"). */
    var yokSayilanlariGoster by mutableStateOf(false)
    /** Elle başlatılan taramada genişletilmiş tarama; arka plan taraması hep dar tarar. */
    var genisTarama by mutableStateOf(false)
    private var taramaSuruyor = false
    /**
     * Her taramada artar; eski (iptal edilmiş ya da kapsamı değişmiş)
     * taramanın geç gelen ilerleme bildirimi güncel durumu ezemez.
     */
    internal var taramaKusagi = 0
        private set
    /** Taranan kapsam (ayetler, tefsirler, katalog); değişince süren tarama baştan başlar. */
    private var taranaKapsam: Any? = null
    private var taramaIsi: kotlinx.coroutines.Job? = null
    private var taramaBekliyor = false
    private var bekleyenGenis = false

    val defter: Defter? get() = (durum as? EkranDurumu.Dolu)?.veri?.defter

    /** Defterin son içerik değişikliği (epoch ms); okuma durumu kaydı bunu değiştirmez. */
    val degismeZamani: Long? get() = defter?.guncellenme?.let(UretilenBelgeler::zamanCoz)
    val klasor: Path? get() = yol.parent

    suspend fun yukle() = kayitKilidi.withLock { yukleIc() }

    private suspend fun yukleIc() {
        durum = EkranDurumu.Yukleniyor
        onayli = null
        durum = try {
            val d = k.defterAc(yol)
            onayli = d
            // Daha yeni sürümün yazdığı defter açılışta hemen bildirilir; düzenleme anını beklemez (Madde 27)
            if (d.saltOkunur) kayitHatasi = hataMetni(com.vktx71.tefsirdefteri.cekirdek.DefterHatasi.SaltOkunur(yol))
            // Karşılama listesi son açılmaya göre sıralanır (Madde 20)
            k.defterAcildi(yol)
            // Son okuma durumu (sekmeler, etkin sekme, bölme, açık düğümler) geri gelir
            val o = OkumaDurumu.coz(d.defter.arayuzDurumu, d.defter)
            sekmeler = o.sekmeler
            etkinSekme = o.etkin
            ikinciSekme = o.ikinci
            val dugumler = d.defter.arayuzDurumu.acikDugumler
            if (dugumler.isNotEmpty()) acikDugumler = dugumler.toSet()
            // Saklı durum yoksa ilk ayet ilk sure açık gelsin
            else acikDugumler = DefterAgaci.ilkAcikDugumler(d.defter)
            EkranDurumu.Dolu(d)
        } catch (e: Exception) {
            EkranDurumu.Hata(hataMetni(e))
        }
    }

    /**
     * Defteri değiştirip kaydeder. Kayıtlar sıralıdır ve dönüşüm her zaman
     * diskte onaylanmış son sürüme uygulanır; aynı anda gelen iki işlem
     * birbirinin değişikliğini silemez. Defter başka yerde değişmişse
     * yeniden okunur ve kullanıcının değişikliği [bekleyenDegisiklik]
     * olarak saklanır; hata olursa ekran onaylı sürüme döner.
     */
    suspend fun degistir(donustur: (Defter) -> Defter) = kayitKilidi.withLock { degistirIc(donustur) }

    private suspend fun degistirIc(donustur: (Defter) -> Defter) {
        val dosya = onayli ?: return
        val yeni = donustur(dosya.defter)
        if (yeni == dosya.defter) return
        durum = EkranDurumu.Dolu(dosya.copy(defter = yeni))
        try {
            val kayitli = k.defterKaydet(dosya, yeni)
            onayli = kayitli
            durum = EkranDurumu.Dolu(kayitli)
            sonKayitHatasi = null
            k.defterlerDegisti()
        } catch (e: DefterHatasi.Cakisma) {
            kayitHatasi = hataMetni(e)
            sonKayitHatasi = kayitHatasi
            bekleyenDegisiklik = donustur
            yukleIc()
        } catch (e: kotlinx.coroutines.CancellationException) {
            durum = EkranDurumu.Dolu(dosya)
            throw e
        } catch (e: Exception) {
            kayitHatasi = hataMetni(e)
            sonKayitHatasi = kayitHatasi
            durum = EkranDurumu.Dolu(dosya)
        }
    }

    /** Çakışma yüzünden kaydedilemeyen değişikliği yeniden okunan güncel deftere uygular. */
    suspend fun cakisaniYenidenUygula() {
        val d = bekleyenDegisiklik ?: return
        bekleyenDegisiklik = null
        degistir(d)
    }

    fun cakisaniBirak() {
        bekleyenDegisiklik = null
    }

    // --- Okuma ---

    fun sekmeAc(s: OkumaSekmesi, sagPanele: Boolean = false) {
        val i = sekmeler.indexOfFirst { it.ayet == s.ayet && it.tefsir == s.tefsir }
        val hedef = if (i >= 0) i else { sekmeler = sekmeler + s; sekmeler.lastIndex }
        if (sagPanele && ikinciSekme != null) ikinciSekme = hedef else etkinSekme = hedef
    }

    /**
     * Masaüstünün çok panelli düzeninde etkin panelin sekmelerini yansıtır;
     * ağaç vurgusu ve bölüm durumu bunlara bakar. Okuma durumu masaüstünde
     * [arayuzDurumunuKaydet] ile saklanır.
     */
    fun etkinPaneliYansit(panelSekmeleri: List<OkumaSekmesi>, etkin: Int) {
        if (sekmeler != panelSekmeleri) sekmeler = panelSekmeleri
        if (etkinSekme != etkin) etkinSekme = etkin
        if (ikinciSekme != null) ikinciSekme = null
    }

    fun sekmeSec(i: Int, sagPanel: Boolean = false) {
        if (i !in sekmeler.indices) return
        if (sagPanel) ikinciSekme = i else etkinSekme = i
    }

    fun sekmeKapat(i: Int) {
        if (i !in sekmeler.indices) return
        sekmeler = sekmeler.filterIndexed { j, _ -> j != i }
        fun kaydir(x: Int) = when {
            x > i -> x - 1
            x == i -> (i - 1).coerceAtLeast(0)
            else -> x
        }
        etkinSekme = kaydir(etkinSekme).coerceIn(0, (sekmeler.size - 1).coerceAtLeast(0))
        ikinciSekme = ikinciSekme?.let { kaydir(it) }?.takeIf { sekmeler.size > 1 }?.coerceIn(0, sekmeler.lastIndex)
    }

    /** Yan yana karşılaştırmayı açar ya da kapatır; açınca sağ panele bir sonraki sekme gelir. */
    fun bolmeyiDegistir() {
        ikinciSekme = if (ikinciSekme != null) null
        else if (sekmeler.size >= 2) (etkinSekme + 1) % sekmeler.size
        else null
    }

    /** Okuma sırasında önceki ya da sonraki tefsir bölümüne geçer; o bölüm yeni sekmede değil, aynı sekmede açılır. */
    fun komsuyaGec(yon: Int, sagPanel: Boolean = false) {
        val d = defter ?: return
        val idx = if (sagPanel) ikinciSekme ?: return else etkinSekme
        val su = sekmeler.getOrNull(idx) ?: return
        val sira = DefterAgaci.okumaSirasi(d)
        val j = sira.indexOfFirst { it.ayet == su.ayet && it.tefsir == su.tefsir }
        // Yok sayılan bölümler okuma sırasında atlanır (Madde 41)
        val yeni = DefterAgaci.komsuIndeksi(sira, j, yon, yokSayilanMi(d))?.let(sira::get) ?: return
        val mevcut = sekmeler.indexOfFirst { it.ayet == yeni.ayet && it.tefsir == yeni.tefsir }
        if (mevcut >= 0) {
            sekmeSec(mevcut, sagPanel)
        } else {
            sekmeler = sekmeler.mapIndexed { i, s -> if (i == idx) yeni else s }
        }
    }

    fun komsuVarMi(yon: Int, sagPanel: Boolean = false): Boolean {
        val d = defter ?: return false
        val idx = if (sagPanel) ikinciSekme ?: return false else etkinSekme
        val su = sekmeler.getOrNull(idx) ?: return false
        val sira = DefterAgaci.okumaSirasi(d)
        val j = sira.indexOfFirst { it.ayet == su.ayet && it.tefsir == su.tefsir }
        return DefterAgaci.komsuIndeksi(sira, j, yon, yokSayilanMi(d)) != null
    }

    /** Yok sayılanlar gösterilmiyorsa okuma sırasında atlanacak bölümler. */
    fun yokSayilanMi(d: com.vktx71.tefsirdefteri.cekirdek.Defter): (OkumaSekmesi) -> Boolean =
        if (agacYokSayilanlariGoster) { _ -> false } else { s -> d.yokSayildiMi(s.tefsir, s.ayet.sure, s.ayet.ayet) }

    /** Yok sayılan bölümler ağaçta gösterilsin mi; varsayılan gizli (Python ağacı gibi). */
    var agacYokSayilanlariGoster by mutableStateOf(false)

    /**
     * Ağaçta normal tıklama (Madde 41): bölüm açıksa ona geçilir, sekme
     * yoksa açılır; değilse etkin (ya da sağ) sekmenin içeriği değişir.
     */
    fun etkinSekmedeAc(s: OkumaSekmesi, sagPanele: Boolean = false) {
        val i = sekmeler.indexOfFirst { it.ayet == s.ayet && it.tefsir == s.tefsir }
        val idx = if (sagPanele && ikinciSekme != null) ikinciSekme!! else etkinSekme
        if (i >= 0 || sekmeler.isEmpty() || idx !in sekmeler.indices) { sekmeAc(s, sagPanele); return }
        // Öbür panelde açık olan sekmenin içeriği değiştirilmez; yeni sekme açılır
        val obur = if (sagPanele) etkinSekme else ikinciSekme
        if (obur == idx) { sekmeAc(s, sagPanele); return }
        sekmeler = sekmeler.mapIndexed { j, x -> if (j == idx) s else x }
    }

    /** Android geniş ekran: bölümü sağ panelde açar; karşılaştırma kapalıysa açar. */
    fun sagPaneldeAc(s: OkumaSekmesi) {
        val i = sekmeler.indexOfFirst { it.ayet == s.ayet && it.tefsir == s.tefsir }
        val hedef = if (i >= 0) i else { sekmeler = sekmeler + s; sekmeler.lastIndex }
        if (hedef == etkinSekme && sekmeler.size > 1) return
        ikinciSekme = hedef
    }

    /** Ağaçtan açılan bölüm önbellekte yoksa kendiliğinden indirilir (Madde 41). */
    suspend fun eksikseIndir(s: OkumaSekmesi) {
        val d = bolumDurumu(s)
        if (d == BolumIndirmeDurumu.INDIRILMEDI || d == BolumIndirmeDurumu.HATA) {
            bolumuIndir(s)
            eksikleriDenetle()
        }
    }

    suspend fun icerikOku(s: OkumaSekmesi): IcerikDurumu = withContext(Dispatchers.IO) {
        try {
            val t = k.kaynaklar.katalog.tefsir(s.tefsir) ?: return@withContext IcerikDurumu.Hata(s.tefsir)
            when (val html = k.kaynaklar.icerikOkuyucu().oku(t.kaynak, t.kaynakTefsirKimligi, s.ayet)) {
                null -> IcerikDurumu.Indirilmemis
                OnbellekYoneticisi.BULUNAMADI_ISARETI -> IcerikDurumu.KaynaktaYok
                else -> if (html.isBlank()) IcerikDurumu.KaynaktaYok else IcerikDurumu.Metin(html, t.dil)
            }
        } catch (e: Exception) {
            IcerikDurumu.Hata(hataMetni(e))
        }
    }

    /** Tek bölümü indirir (okuma ekranındaki "İndir" düğmesi). */
    suspend fun bolumuIndir(s: OkumaSekmesi) {
        indirme.indir(k.kaynaklar.indirmeListesi(listOf(s.ayet), listOf(s.tefsir)))
    }

    suspend fun yokSaymayiDegistir(s: OkumaSekmesi) = degistir { d ->
        if (d.yokSayildiMi(s.tefsir, s.ayet.sure, s.ayet.ayet)) d.yokSaymayiKaldir(s.tefsir, s.ayet.sure, listOf(s.ayet.ayet))
        else d.yokSay(s.tefsir, s.ayet.sure, listOf(s.ayet.ayet))
    }

    // --- Ağaç bağlam menüsü (masaüstü tree_view.py sağ tık menüsü) ---

    /** Arka plandaki indirmeyi durdurur; o ana kadar inenler korunur. */
    fun indirmeyiIptalEt() = indirme.iptalEt()

    /**
     * Bölümleri önbellekte olsalar da kaynaktan yeniden indirir. Eski
     * içerik yenisi başarıyla gelene kadar silinmez; ardından eksikler
     * yeniden sayılır ve açık okuma sekmeleri tazelenir.
     */
    suspend fun yenidenIndir(ayetler: List<AyetRef>, tefsirler: List<String>): IndirmeOzeti? {
        // Tek satırda bilerek istenen yeniden indirme yok sayılmış olsa da iner;
        // birden çok bölümü kapsayan istekte (sure, tefsir, tümü) yok sayılanlar atlanır.
        val d = defter
        val liste = if (d == null || ayetler.size * tefsirler.size <= 1) k.kaynaklar.indirmeListesi(ayetler, tefsirler)
        else k.kaynaklar.indirmeListesi(d, ayetler, tefsirler)
        val ozet = try {
            yenidenIndiriliyor = true
            indirme.yenidenIndir(liste)
        } finally {
            yenidenIndiriliyor = false
        }
        eksikleriDenetle()
        icerikSurumu++
        return ozet
    }

    /** Süren indirme ağaçtan istenen yeniden indirme mi (çubuk metni için). */
    var yenidenIndiriliyor by mutableStateOf(false)
        private set

    /** "Projedeki tüm ayet tefsirlerini yeniden indir" onay sorusu açık mı (masaüstü Araçlar menüsü). */
    var tumunuYenidenIndirSorusu by mutableStateOf(false)

    /**
     * Defterdeki bütün ayet ve tefsirleri kaynaktan yeniden indirir
     * (Python _redownload_all_project). Eski metin yenisi gelene kadar
     * korunur; inmeyenler eskisiyle kalır (Python stash/restore).
     */
    suspend fun tumunuYenidenIndir(): IndirmeOzeti? {
        val d = defter ?: return null
        if (d.ayetler.isEmpty() || d.tefsirler.isEmpty()) return null
        return yenidenIndir(d.ayetler, d.tefsirler)
    }

    /** Okuma panelleri bu değer değişince içeriği yeniden okur (yeniden indirmeden sonra). */
    var icerikSurumu by mutableStateOf(0)
        private set

    /** Bölümün kaynaktaki okunur sayfası; yerel ya da adresi tanımsız kaynakta null. */
    fun kaynakAdresi(s: OkumaSekmesi): String? {
        val t = k.kaynaklar.katalog.tefsir(s.tefsir) ?: return null
        val kaynak = k.kaynaklar.katalog.kaynak(t.kaynak) ?: return null
        return TefsirIndirici.kaynakSayfasi(kaynak, t.kaynakTefsirKimligi, s.ayet.sure, s.ayet.ayet)
    }

    /** Yok sayma eylemi: tek ayet ya da [AgacEylemi.YokSay.ayetler] null ise bütün sure. */
    suspend fun yokSay(e: AgacEylemi.YokSay) = degistir { d ->
        when {
            e.geriAl -> d.yokSaymayiKaldir(e.tefsir, e.sure, e.ayetler)
            e.ayetler == null -> d.sureyiYokSay(e.tefsir, e.sure)
            else -> d.yokSay(e.tefsir, e.sure, e.ayetler)
        }
    }

    /** Ayeti bu tefsir dışındaki bütün tefsirlerde yok sayar ya da hepsinde geri alır. */
    suspend fun digerTefsirlerdeYokSay(e: AgacEylemi.DigerTefsirlerdeYokSay) = degistir { d ->
        val a = e.sekme.ayet
        d.tefsirler.filter { it != e.sekme.tefsir }.fold(d) { acc, t ->
            if (e.geriAl) acc.yokSaymayiKaldir(t, a.sure, listOf(a.ayet)) else acc.yokSay(t, a.sure, listOf(a.ayet))
        }
    }

    /** Ayetleri (ya da bir surenin bütün ayetlerini) defterden çıkarır; ilgili sekmeler kapanır. */
    suspend fun ayetleriCikar(ayetler: List<AyetRef>) {
        val kume = ayetler.toSet()
        degistir { it.ayetCikar(kume) }
        sekmeler.withIndex().filter { it.value.ayet in kume }.map { it.index }.sortedDescending().forEach(::sekmeKapat)
        kapsamDaraldi()
    }

    /**
     * Ayet, sure ya da tefsir çıkarılınca artık deftere ait olmayan
     * atıflar listeden hemen düşer; ekran [kapsamSurumu] değişince
     * taramayı (geniş tarama seçimine uyarak) yeniler.
     */
    private fun kapsamDaraldi() {
        val d = defter ?: return
        val ayetler = d.ayetler.toHashSet()
        val tefsirler = d.tefsirler.toHashSet()
        yonlendirmeSonuclari = yonlendirmeSonuclari?.filter { it.tefsir in tefsirler && AyetRef(it.sure, it.ayet) in ayetler }
        kapsamSurumu++
    }

    /** Defterin kapsamı (ayet ya da tefsir) her daraldığında artar; ekranlar bununla yeniden tarama ister. */
    var kapsamSurumu by mutableIntStateOf(0)
        private set

    // --- Defter sekmesi ---

    suspend fun bilgiyiKaydet(ad: String, aciklama: String) = degistir { it.copy(ad = ad.trim(), aciklama = aciklama.trim()) }

    // --- Ad ve açıklama taslağı (Madde 13: Dosya > Kaydet, Ctrl+S) ---

    /**
     * Defter sekmesinde yazılan ama henüz kaydedilmemiş ad ve açıklama.
     * Modelde tutulur ki sekme ya da görünüm değişince kaybolmasın;
     * Ctrl+S, defter kapanışı ve uygulama çıkışı bunları da yazar.
     */
    var taslakAd by mutableStateOf<String?>(null)
    var taslakAciklama by mutableStateOf<String?>(null)

    /** Kaydedilmemiş ad ya da açıklama değişikliği var mı. */
    val bilgiTaslagiVar: Boolean
        get() {
            val d = defter ?: return false
            return taslakAd?.trim()?.let { it != d.ad } == true || taslakAciklama?.trim()?.let { it != d.aciklama } == true
        }

    /**
     * Taslağı deftere yazar. Ad boşsa yazılmaz (false). Değişiklik yoksa
     * taslak temizlenir ve true döner.
     */
    suspend fun bilgiTaslaginiKaydet(): Boolean {
        val d = defter ?: return false
        val ad = (taslakAd ?: d.ad).trim()
        if (ad.isBlank()) return false
        if (bilgiTaslagiVar) bilgiyiKaydet(ad, (taslakAciklama ?: d.aciklama))
        if (kayitHatasi == null) {
            taslakAd = null
            taslakAciklama = null
        }
        return true
    }

    // --- Ekleme pencereleri (Madde 15: Düzenle menüsü ve ağaç çubuğu) ---

    /** Ayet ekle/çıkar penceresi açık mı; okuma ekranından da açılır. */
    var ayetEklemeAcik by mutableStateOf(false)

    /** Tefsir ekle/çıkar penceresi açık mı. */
    var tefsirEklemeAcik by mutableStateOf(false)

    // --- Otomatik arka plan indirmesi (Madde 26) ---

    /** Onay bekleyen büyük indirme (Python AUTO_DOWNLOAD_CONFIRM_LIMIT). */
    data class BuyukIndirme(val ayetSayisi: Int, val tefsirSayisi: Int, val ogeler: List<com.vktx71.tefsirdefteri.cekirdek.IndirmeOgesi>)

    var buyukIndirmeOnayi by mutableStateOf<BuyukIndirme?>(null)
        private set

    /**
     * Eksikleri kendiliğinden indirir: defter açılınca, ayet ya da tefsir
     * eklenince ve sihirbaz bitince. Ayet × tefsir [BUYUK_INDIRME_SINIRI]
     * öğeyi aşarsa önce onay sorulur. İndirme sürüyorsa yeni öğeler
     * kuyruğa alınır ve süren indirme biter bitmez kendiliğinden iner.
     */
    suspend fun otomatikIndir(ayetler: List<AyetRef>? = null, tefsirler: List<String>? = null): IndirmeOzeti? {
        val d = defter ?: return null
        val liste = k.kaynaklar.indirmeListesi(d, ayetler ?: d.ayetler, tefsirler ?: d.tefsirler)
        if (liste.isEmpty()) return null
        if (liste.size > BUYUK_INDIRME_SINIRI) {
            buyukIndirmeOnayi = BuyukIndirme((ayetler ?: d.ayetler).size, (tefsirler ?: d.tefsirler).size, liste)
            return null
        }
        // Hepsi önbellekteyse indirme şeridi boşuna açılmaz
        val eksikVar = withContext(Dispatchers.IO) { liste.any { !k.kaynaklar.onbellek.varMi(it.anahtar) } }
        if (!eksikVar) return null
        return kuyrugaAlIndir(liste)
    }

    fun buyukIndirmedenVazgec() {
        buyukIndirmeOnayi = null
    }

    suspend fun buyukIndirmeyiOnayla(): IndirmeOzeti? {
        val b = buyukIndirmeOnayi ?: return null
        buyukIndirmeOnayi = null
        return kuyrugaAlIndir(b.ogeler)
    }

    private suspend fun kuyrugaAlIndir(liste: List<com.vktx71.tefsirdefteri.cekirdek.IndirmeOgesi>): IndirmeOzeti? {
        indirmeSorunuKapatildi = false
        val ozet = indirme.indir(liste)
        eksikleriDenetle()
        return ozet
    }

    companion object {
        /** Bu sayıyı aşan otomatik indirmede başlamadan önce onay sorulur. */
        const val BUYUK_INDIRME_SINIRI = 2000
    }

    suspend fun ayetEkle(yeni: List<AyetRef>) = degistir { it.ayetEkle(yeni) }

    /**
     * Listelenmeyenler ekranında seçilenlerin yok saymasını geri alır;
     * yeniden listelenen bölümlerin eksikleri arka planda iner.
     */
    suspend fun listelenmeyenleriGeriAl(ogeler: Collection<ListelenmeyenOge>) {
        if (ogeler.isEmpty()) return
        degistir { it.listelenmeyenleriGeriAl(ogeler) }
        val d = defter ?: return
        val ayetler = d.ayetler.filter { a -> ogeler.any { it.sure == a.sure && (it.ayet == null || it.ayet == a.ayet) } }
        val tefsirler = ogeler.flatMap { it.tefsirler }.distinct().filter { it in d.tefsirler }
        if (ayetler.isNotEmpty() && tefsirler.isNotEmpty()) otomatikIndir(ayetler, tefsirler)
    }
    suspend fun ayetCikar(a: AyetRef) {
        degistir { it.ayetCikar(listOf(a)) }
        sekmeler.withIndex().filter { it.value.ayet == a }.map { it.index }.sortedDescending().forEach(::sekmeKapat)
        kapsamDaraldi()
    }

    suspend fun tefsirEkle(yeni: List<String>) = degistir { it.tefsirEkle(yeni) }
    suspend fun tefsirCikar(t: String) {
        degistir { it.tefsirCikar(listOf(t)) }
        sekmeler.withIndex().filter { it.value.tefsir == t }.map { it.index }.sortedDescending().forEach(::sekmeKapat)
        kapsamDaraldi()
    }

    /**
     * Okuma durumunu defterin `ui_state` alanına yazar (masaüstü uyumlu).
     * Değişmediyse diske dokunmaz; ekran bunu gecikmeli çağırır.
     */
    suspend fun okumaDurumunuKaydet() {
        val d = defter ?: return
        val yeni = OkumaDurumu(sekmeler, etkinSekme, ikinciSekme).arayuzDurumuna(d.arayuzDurumu, acikDugumler.toList(), d)
        if (yeni == d.arayuzDurumu) return
        degistir { it.copy(arayuzDurumu = yeni) }
    }

    /**
     * Masaüstü çok panelli okuma düzenini saklar (Python ile aynı biçim).
     * Değişmediyse diske dokunmaz.
     */
    suspend fun arayuzDurumunuKaydet(yeni: com.vktx71.tefsirdefteri.cekirdek.ArayuzDurumu) {
        val d = defter ?: return
        if (yeni == d.arayuzDurumu) return
        degistir { it.copy(arayuzDurumu = yeni) }
    }

    suspend fun gruplamaDegistir(g: Gruplama) = degistir { it.copy(gruplama = g) }

    /** Defterdeki bütün ayet ve tefsirlerin önbellekte olup olmadığını sayar. */
    suspend fun indirmeSayilari(): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val d = defter ?: return@withContext 0 to 0
        val liste = k.kaynaklar.indirmeListesi(d)
        val eksik = liste.filter { !k.kaynaklar.onbellek.varMi(it.anahtar) }.map { it.anahtar }.toSet()
        eksikAnahtarlar = eksik
        // Kaynakta bulunamadı işaretli bölümler ağaçta "mevcut değil" görünür (Madde 37)
        bulunamayanAnahtarlar = liste.filter { it.anahtar !in eksik && k.kaynaklar.onbellek.bulunamadiIsaretliMi(it.anahtar) }
            .map { it.anahtar }.toSet()
        (liste.size - eksik.size) to liste.size
    }

    /** Son denetimde önbellekte olmayan bölümler; ağaçtaki "indirilmedi" durumu için. */
    var eksikAnahtarlar by mutableStateOf<Set<OnbellekAnahtari>>(emptySet())
        private set

    /** Son denetimde kaynakta bulunamadı işaretli bölümler. */
    var bulunamayanAnahtarlar by mutableStateOf<Set<OnbellekAnahtari>>(emptySet())
        private set

    /** Bölümün önbellek anahtarı; tefsir katalogda yoksa null. */
    fun anahtar(s: OkumaSekmesi): OnbellekAnahtari? =
        k.kaynaklar.indirmeListesi(listOf(s.ayet), listOf(s.tefsir)).firstOrNull()?.anahtar

    /**
     * Ağaçta ve okuma panelinde gösterilen canlı durum: arka plandaki
     * indirmede sırada, iniyor ya da hata aldıysa o; değilse son
     * denetime göre hazır ya da indirilmemiş.
     */
    fun bolumDurumu(s: OkumaSekmesi): BolumIndirmeDurumu {
        val a = anahtar(s) ?: return BolumIndirmeDurumu.HAZIR
        indirme.ogeDurumu(a)?.takeIf { it != BolumIndirmeDurumu.HAZIR || a !in bulunamayanAnahtarlar }?.let { return it }
        if (a in bulunamayanAnahtarlar) return BolumIndirmeDurumu.BULUNAMADI
        return if (a in eksikAnahtarlar) BolumIndirmeDurumu.INDIRILMEDI else BolumIndirmeDurumu.HAZIR
    }

    /**
     * Son denetimde (hazır, toplam) bölüm sayısı; null ise henüz
     * denetlenmedi. Defter açılınca, ayet ya da tefsir değişince ve
     * indirme bitince yenilenir.
     */
    var eksikSayilari by mutableStateOf<Pair<Int, Int>?>(null)
        private set

    /** Eksikler indirildikten sonra dışa aktarma kendiliğinden başlayacak. */
    var disaAktarmaBekliyor by mutableStateOf(false)
        private set

    /** Kullanıcı üstteki eksik uyarısını bu oturum için kapattı. */
    var eksikUyarisiKapatildi by mutableStateOf(false)

    /** Sekme başına okuma kaydırma konumu; sekme ya da görünüm değişince kaldığı yer korunur. */
    val kaydirmaHafizasi = com.vktx71.tefsirdefteri.okuma.KaydirmaHafizasi()

    /** Oturumun ilk arka plan indirmesinde bir kez true döner; ipucu gösterilir. */
    fun ilkIndirmeIpucunuAl(): Boolean {
        if (k.ilkIndirmeIpucuGosterildi) return false
        k.ilkIndirmeIpucuGosterildi = true
        return true
    }

    /** İndirme ayrıntı penceresi (canlı kütük) açık; okumayı kesmez. */
    var indirmeDetayiAcik by mutableStateOf(false)

    /** Kullanıcı son indirmenin sorun özetini kapattı; yeni indirmede sıfırlanır. */
    var indirmeSorunuKapatildi by mutableStateOf(false)

    /**
     * Son indirme bitti ve kaynakta bulunamayan ya da hatalı öğe kaldı.
     * Bütün eksikler "kaynakta yok" çıksa da üst şerit sessizce kapanmaz,
     * sorun özetini ve ayrıntı düğmesini gösterir.
     */
    val indirmeSorunuGosterilecek: Boolean
        get() = !indirmeSorunuKapatildi && indirme.durum is IndirmeDurumu.Bitti && indirme.kutuk.sorunVar

    /**
     * Son indirme sorunsuz bitti: şerit sessizce kaybolmaz, "N bölüm hazır"
     * tamamlanma bildirimini kullanıcı kapatana dek gösterir.
     */
    val indirmeBasariGosterilecek: Boolean
        get() = !indirmeSorunuKapatildi && indirme.durum is IndirmeDurumu.Bitti && !indirme.kutuk.sorunVar && indirme.kutuk.toplam > 0

    /** Üstteki indirme şeridi görünür mü (Dışa Aktar sekmesi dışında). */
    val indirmeSeridiGorunur: Boolean
        get() = indirme.suruyor || indirmeSorunuGosterilecek || indirmeBasariGosterilecek ||
            (eksikBolumSayisi > 0 && !eksikUyarisiKapatildi)

    /**
     * Canlı eksik sayısı: son denetimdeki eksiklerden arka plandaki
     * indirmede hatasız bitenler düşülür; indirme sürerken de güncel kalır.
     */
    val eksikBolumSayisi: Int get() {
        val toplam = eksikSayilari?.second ?: return 0
        val bitenler = indirme.bitenler
        val kalan = if (bitenler.isEmpty()) eksikAnahtarlar.size else eksikAnahtarlar.count { it !in bitenler }
        return kalan.coerceIn(0, toplam)
    }

    suspend fun eksikleriDenetle() {
        eksikSayilari = try {
            indirmeSayilari()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun eksikleriIndir(): IndirmeOzeti? {
        val d = defter ?: return null
        indirmeSorunuKapatildi = false
        val ozet = indirme.indir(k.kaynaklar.indirmeListesi(d))
        eksikleriDenetle()
        return ozet
    }

    /**
     * "Önce indir" sonrası indirilemeyen bölüm kaldıysa kullanıcıya sorulur:
     * yeniden dene, eksiklerle üret ya da vazgeç. Değer hata alan bölüm sayısıdır.
     */
    var eksikliDisaAktarmaSorusu by mutableStateOf<Int?>(null)
        private set
    private var bekleyenIstek: DisaAktarmaIstegi? = null

    /**
     * Dışa aktarma; [onceIndir] açıksa eksik bölümler önce indirilir.
     * İndirme iptal edilir ya da genel hata alırsa üretim başlamaz; bazı
     * bölümler indirilemediyse kitap sessizce eksik üretilmez, önce
     * kullanıcıya sorulur. İndirme sırasında defter değişmiş olabileceğinden
     * güncel hali kullanılır. Önbellekte olmayan bölüm kaldıysa kitap
     * üretilir ama sonuç kartında bu açıkça yazar.
     */
    /**
     * Menüden istenen biçim (Araçlar > EPUB / PDF / HTML); dışa aktarma
     * görünümü açılınca yalnız bu biçim seçili gelir, sonra temizlenir.
     */
    var istenenBicim by mutableStateOf<DisaAktarmaBicimi?>(null)

    /**
     * Arka plan indirmesi sürerken istenen dışa aktarma (Python
     * queue_export); indirme bitince kendiliğinden üretilir.
     */
    var kuyruktakiDisaAktarma by mutableStateOf<DisaAktarmaIstegi?>(null)

    /** Dışa aktarmada ilk seçilecek biçimler: menü isteği > defterin son biçimi > ayar. */
    fun baslangicBicimleri(varsayilan: Set<DisaAktarmaBicimi>): Set<DisaAktarmaBicimi> =
        disaAktarmaBaslangicBicimleri(istenenBicim, defter?.disaAktarma?.sonBicim, varsayilan)

    suspend fun disaAktar(istek: DisaAktarmaIstegi, onceIndir: Boolean) {
        // Son üretilen biçim defterde hatırlanır (Python last_format); salt okunur defter değişmez
        val ilk = DisaAktarmaBicimi.entries.firstOrNull { it in istek.bicimler }
        if (ilk != null && onayli?.saltOkunur == false && defter?.disaAktarma?.sonBicim != ilk) {
            degistir { it.copy(disaAktarma = it.disaAktarma.copy(sonBicim = ilk)) }
        }
        if (onceIndir) {
            disaAktarmaBekliyor = true
            val ozet = try {
                eksikleriIndir()
            } finally {
                disaAktarmaBekliyor = false
            }
            if (ozet == null || ozet.iptalEdildi) return
            if (ozet.hataAlan > 0) {
                bekleyenIstek = istek
                eksikliDisaAktarmaSorusu = ozet.hataAlan
                return
            }
        }
        uret(istek)
    }

    /** Sorudaki "Yeniden dene": hata alanlar yeniden indirilir, sonra aynı akış. */
    suspend fun eksikliDisaAktarmayiYenidenDene() {
        val istek = bekleyenIstek ?: return
        eksikliDisaAktarmaSorusu = null
        disaAktarmaBekliyor = true
        val ozet = try {
            indirme.yenidenDene().also { eksikleriDenetle() }
        } finally {
            disaAktarmaBekliyor = false
        }
        if (ozet == null || ozet.iptalEdildi) return
        if (ozet.hataAlan > 0) {
            eksikliDisaAktarmaSorusu = ozet.hataAlan
            return
        }
        bekleyenIstek = null
        uret(istek)
    }

    /** Sorudaki "Eksiklerle üret". */
    suspend fun eksiklerleDisaAktar() {
        val istek = bekleyenIstek ?: return
        bekleyenIstek = null
        eksikliDisaAktarmaSorusu = null
        uret(istek)
    }

    fun eksikliDisaAktarmadanVazgec() {
        bekleyenIstek = null
        eksikliDisaAktarmaSorusu = null
    }

    /** Eksik bölüm kaldıysa kitap üretilir, sonuç kartı eksik sayısını açıkça yazar (bkz. uretVeOzetle). */
    private fun uret(istek: DisaAktarmaIstegi) {
        val d = defter ?: return
        k.defteriDisaAktar(yol, d, istek.copy(gruplama = d.gruplama, kapak = d.kapak))
    }

    suspend fun yenidenDene() {
        indirmeSorunuKapatildi = false
        indirme.yenidenDene()
    }

    // --- Yönlendirme (masaüstü main_window._request_crossref_scan ve crossref_dialog) ---

    /**
     * Taramayı ister. İndirme sürüyorsa indirme bitene, başka tarama
     * sürüyorsa o bitene kadar ertelenir; ertelenen istek tek taramada
     * birleşir. Defter açılınca, ayet ya da tefsir eklenince ve her
     * indirme bitince çağrılır. [genis] yalnız elle taramada kullanılır.
     */
    suspend fun yonlendirmeTaramasiIste(genis: Boolean = false) {
        if (defter == null) return
        // Arka plan tetikleri (indirme bitti, kapsam değişti) kullanıcının geniş tarama seçimine uyar;
        // aksi halde elle yapılan geniş taramanın sonuçları dar taramayla ezilirdi
        if (genis || genisTarama) bekleyenGenis = true
        if (indirme.suruyor) {
            taramaBekliyor = true
            if (!taramaSuruyor) yonlendirme = YonlendirmeDurumu.IndirmeBekleniyor
            return
        }
        if (taramaSuruyor) {
            taramaBekliyor = true
            return
        }
        taramaSuruyor = true
        try {
            do {
                taramaBekliyor = false
                val g = bekleyenGenis
                bekleyenGenis = false
                taramaYap(g)
            } while (taramaBekliyor && !indirme.suruyor)
            if (taramaBekliyor) yonlendirme = YonlendirmeDurumu.IndirmeBekleniyor
        } finally {
            taramaSuruyor = false
            // Geç kalan ilerleme bildirimleri artık durumu değiştiremez
            taramaKusagi++
            taramaIsi = null
            if (yonlendirme is YonlendirmeDurumu.Suruyor) yonlendirme = YonlendirmeDurumu.Bosta
        }
        if (yonlendirme == YonlendirmeDurumu.Bosta) bekleyenTamYonlendirmeleriUygula()
    }

    /** Elle tarama (Defter sekmesindeki düğme); genişletilmiş tarama seçimine uyar. */
    suspend fun yonlendirmeTara() = yonlendirmeTaramasiIste(genis = genisTarama)

    /** Taramanın kapsamı: ayet, tefsir ya da kaynak kataloğu değişince farklı olur. */
    private fun taramaKapsami(d: com.vktx71.tefsirdefteri.cekirdek.Defter): Any =
        Triple(d.ayetler, d.tefsirSirasi.ifEmpty { d.tefsirler }, k.katalogSurumu)

    /** Yalnız güncel kuşağın ilerlemesi gösterilir; eski taramanın bildirimi yok sayılır. */
    internal fun taramaIlerlemesi(kusak: Int, taranan: Int, toplam: Int) {
        if (kusak == taramaKusagi && taramaSuruyor) yonlendirme = YonlendirmeDurumu.Suruyor(taranan, toplam)
    }

    private suspend fun taramaYap(genis: Boolean) {
        val d = defter ?: return
        val kusak = ++taramaKusagi
        taranaKapsam = taramaKapsami(d)
        yonlendirme = YonlendirmeDurumu.Suruyor(0, d.ayetler.size)
        val sonuc: YonlendirmeDurumu? = kotlinx.coroutines.supervisorScope {
            val is_ = async(Dispatchers.Default) {
                val tarayici = YonlendirmeTaramasi(k.kaynaklar.icerikOkuyucu(), k.kaynaklar.katalog, k.ayarlar.yonlendirmeKelimeleri)
                // Tarama engelleyici bir döngüdür; iptal her ilerleme adımında denetlenir
                tarayici.tara(d, ilerleme = { t, n -> ensureActive(); taramaIlerlemesi(kusak, t, n) }, genisTarama = genis)
            }
            taramaIsi = is_
            try {
                yonlendirmeSonuclari = is_.await()
                YonlendirmeDurumu.Bosta
            } catch (e: kotlinx.coroutines.CancellationException) {
                // Yalnız bu tarama iptal edildiyse (kapsam değişti) yeniden taranır; istek iptalse yukarı iletilir
                currentCoroutineContext().ensureActive()
                taramaBekliyor = true
                null
            } catch (e: Exception) {
                YonlendirmeDurumu.Hata(hataMetni(e))
            } finally {
                taramaIsi = null
            }
        }
        if (sonuc != null && kusak == taramaKusagi) yonlendirme = sonuc
    }

    /**
     * Defter kapsamı ya da kaynak kataloğu değişti: eski kapsamla süren
     * tarama durdurulur, ilerleme sıfırlanır ve tarama yeni kapsamla
     * baştan istenir. Eski ilerleme (ör. "16 ayetten 8") ekranda kalmaz.
     */
    suspend fun taramaKapsamiDegisti() {
        val d = defter ?: return
        if (taramaSuruyor && taranaKapsam != taramaKapsami(d)) {
            taramaIsi?.cancel()
        }
        yonlendirmeTaramasiIste()
    }

    /** Listelenecek atıflar: yok sayılanlar yalnız istenirse gösterilir. */
    fun gorunenYonlendirmeler(): List<BulunanYonlendirme> {
        val d = defter ?: return emptyList()
        val hepsi = yonlendirmeSonuclari ?: return emptyList()
        return if (yokSayilanlariGoster) hepsi else d.yokSayilmayanYonlendirmeler(hepsi)
    }

    /** Defterde ayet olarak bulunmayan ve yok sayılmamış atıf sayısı (durum sayacı). */
    val cozulmemisYonlendirme: Int
        get() {
            val d = defter ?: return 0
            return d.cozulmemisYonlendirmeSayisi(yonlendirmeSonuclari ?: return 0)
        }

    /**
     * "Ayeti ekle / Ayeti kaldır": hedef ayet defterdeyse kaldırılır (tüm
     * tefsirlerdeki yok sayma kaydıyla), değilse eklenir ve atfı veren
     * tefsir dışındaki tefsirlerde yok sayılır. Yeniden tarama yapılmaz.
     */
    suspend fun yonlendirmeAyetiniDegistir(r: BulunanYonlendirme) {
        val kaldiriliyor = defter?.let { r.hedef in it.ayetler } ?: return
        degistir { it.yonlendirmeAyetiniDegistir(r) }
        if (kaldiriliyor) {
            sekmeler.withIndex().filter { it.value.ayet == r.hedef }.map { it.index }.sortedDescending().forEach(::sekmeKapat)
        } else {
            // Eklenen ayet atfı veren tefsirde okunur; eksikse kendiliğinden iner
            otomatikIndir(listOf(r.hedef), listOf(r.tefsir))
        }
    }

    /** "Yok say / Yok saymayı geri al". */
    suspend fun yonlendirmeyiYokSay(r: BulunanYonlendirme) = degistir { it.yonlendirmeYokSaymayiDegistir(r) }

    /** "Bu ayeti bu tefsirde gizle / Gizlemeyi geri al" (kaynak ayet, atfı veren tefsirde). */
    suspend fun kaynakAyetGizlemeyiDegistir(r: BulunanYonlendirme) = degistir { it.kaynakAyetGizlemeyiDegistir(r) }

    /** Son taramada içeriği yalnız yönlendirmeden ibaret, henüz yok sayılmamış ayet sayısı. */
    val tamYonlendirmeSayisi: Int
        get() {
            val d = defter ?: return 0
            return (yonlendirmeSonuclari ?: return 0)
                .filter { it.tamYonlendirme && !it.supheli && !d.yokSayildiMi(it.tefsir, it.sure, it.ayet) }
                .distinctBy { Triple(it.tefsir, it.sure, it.ayet) }.size
        }

    /**
     * Yalnız yönlendirmeden ibaret ayetleri atfı veren tefsirde tek
     * seferde yok sayar ([tamYonlendirmeleriYokSay]). Tarama yapılmadıysa
     * önce tarar. Sonucu (yok sayılan ve atlanan sayısı) döndürür.
     */
    suspend fun tamYonlendirmeleriYokSay(): TamYonlendirmeSonucu? {
        if (yonlendirmeSonuclari == null) yonlendirmeTaramasiIste(genis = genisTarama)
        val sonuclar = yonlendirmeSonuclari ?: return null
        var sonuc: TamYonlendirmeSonucu? = null
        // Hedef ayet defterde değilse önce eklenir: iki aşamalı elle işlem gerekmez
        degistir { d -> d.tamYonlendirmeleriYokSay(sonuclar, hedefleriEkle = true).also { sonuc = it }.defter }
        sonuc?.let { s ->
            // Eklenen hedefler yalnız atfı veren tefsirde okunur; eksikse arka planda iner
            for ((tefsirler, ayetler) in s.eklenenHedefler.groupBy { s.verenTefsirler[it].orEmpty().sorted() }) {
                if (tefsirler.isNotEmpty()) otomatikIndir(ayetler, tefsirler)
            }
        }
        return sonuc
    }

    /**
     * Sihirbazda "yalnız yönlendirme olan ayetleri yok say" seçildiyse ilk
     * tam taramadan sonra bir kez kendiliğinden uygulanır.
     */
    private suspend fun bekleyenTamYonlendirmeleriUygula() {
        if (indirme.suruyor || eksikBolumSayisi > 0 || !k.tamYonlendirmeBekliyorMu(yol)) return
        if (yonlendirmeSonuclari == null) return
        k.tamYonlendirmeBeklemesiniKaldir(yol)
        if (tamYonlendirmeSayisi > 0) tamYonlendirmeleriYokSay()
    }

    /** Tefsiri okuma ve çıktı sırasında bir yukarı (-1) ya da aşağı (+1) taşır. */
    suspend fun tefsirSirasiniTasi(t: String, yon: Int) = degistir { d ->
        val sira = d.tefsirSirasi.ifEmpty { d.tefsirler }.toMutableList()
        val i = sira.indexOf(t)
        val j = i + yon
        if (i < 0 || j !in sira.indices) return@degistir d
        sira.add(j, sira.removeAt(i))
        d.tefsirSirasiniAyarla(sira)
    }

    /**
     * Kaynağın bu defterdeki yönlendirme arama kelimelerini ayarlar
     * (virgülle ayrılmış). null varsayılana döner; boş metin o kaynağın
     * taranmamasıdır. Değişince yeniden taranır.
     */
    suspend fun yonlendirmeKelimesiAyarla(kaynak: String, kelime: String?) {
        val once = defter?.yonlendirmeKelimeleri
        degistir { it.yonlendirmeKelimesiAyarla(kaynak, kelime) }
        if (defter?.yonlendirmeKelimeleri != once) yonlendirmeTaramasiIste(genis = genisTarama)
    }

    /** Defterin tefsirlerinin kaynaklarındaki geçerli ve varsayılan arama kelimeleri. */
    fun kaynakKelimeleri(): Map<String, KaynakKelimesi> {
        val d = defter ?: return emptyMap()
        return YonlendirmeTaramasi(k.kaynaklar.icerikOkuyucu(), k.kaynaklar.katalog, k.ayarlar.yonlendirmeKelimeleri)
            .kaynakKelimeleri(d.tefsirSirasi.ifEmpty { d.tefsirler }, d.yonlendirmeKelimeleri)
    }
}

/** Dışa aktarmada ilk seçilecek biçimler: menü isteği > defterin son biçimi > ayardaki varsayılan. */
internal fun disaAktarmaBaslangicBicimleri(
    istenen: DisaAktarmaBicimi?,
    son: DisaAktarmaBicimi?,
    varsayilan: Set<DisaAktarmaBicimi>,
): Set<DisaAktarmaBicimi> = when {
    istenen != null -> setOf(istenen)
    son != null -> setOf(son)
    else -> varsayilan
}
