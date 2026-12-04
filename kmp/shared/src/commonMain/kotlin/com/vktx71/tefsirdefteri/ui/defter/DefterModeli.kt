package com.vktx71.tefsirdefteri.ui.defter

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vktx71.tefsirdefteri.cekirdek.AyetRef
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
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
            // Son okuma durumu (sekmeler, etkin sekme, bölme, açık düğümler) geri gelir
            val o = OkumaDurumu.coz(d.defter.arayuzDurumu, d.defter)
            sekmeler = o.sekmeler
            etkinSekme = o.etkin
            ikinciSekme = o.ikinci
            val dugumler = d.defter.arayuzDurumu.acikDugumler
            if (dugumler.isNotEmpty()) acikDugumler = dugumler.toSet()
            // Saklı durum yoksa ilk ayet ilk sure açık gelsin
            else d.defter.ayetler.firstOrNull()?.let { a -> acikDugumler = setOf("s/${a.sure}", "a/${a.sure}:${a.ayet}") }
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
            k.defterlerDegisti()
        } catch (e: DefterHatasi.Cakisma) {
            kayitHatasi = hataMetni(e)
            bekleyenDegisiklik = donustur
            yukleIc()
        } catch (e: kotlinx.coroutines.CancellationException) {
            durum = EkranDurumu.Dolu(dosya)
            throw e
        } catch (e: Exception) {
            kayitHatasi = hataMetni(e)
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
        val yeni = sira.getOrNull(j + yon) ?: return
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
        return j >= 0 && (j + yon) in sira.indices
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
        val ozet = try {
            yenidenIndiriliyor = true
            indirme.yenidenIndir(k.kaynaklar.indirmeListesi(ayetler, tefsirler))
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
    }

    // --- Defter sekmesi ---

    suspend fun bilgiyiKaydet(ad: String, aciklama: String) = degistir { it.copy(ad = ad.trim(), aciklama = aciklama.trim()) }

    suspend fun ayetEkle(yeni: List<AyetRef>) = degistir { it.ayetEkle(yeni) }
    suspend fun ayetCikar(a: AyetRef) {
        degistir { it.ayetCikar(listOf(a)) }
        sekmeler.withIndex().filter { it.value.ayet == a }.map { it.index }.sortedDescending().forEach(::sekmeKapat)
    }

    suspend fun tefsirEkle(yeni: List<String>) = degistir { it.tefsirEkle(yeni) }
    suspend fun tefsirCikar(t: String) {
        degistir { it.tefsirCikar(listOf(t)) }
        sekmeler.withIndex().filter { it.value.tefsir == t }.map { it.index }.sortedDescending().forEach(::sekmeKapat)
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
        val liste = k.kaynaklar.indirmeListesi(d.ayetler, d.tefsirler)
        val eksik = liste.filter { !k.kaynaklar.onbellek.varMi(it.anahtar) }.map { it.anahtar }.toSet()
        eksikAnahtarlar = eksik
        (liste.size - eksik.size) to liste.size
    }

    /** Son denetimde önbellekte olmayan bölümler; ağaçtaki "indirilmedi" durumu için. */
    var eksikAnahtarlar by mutableStateOf<Set<OnbellekAnahtari>>(emptySet())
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
        indirme.ogeDurumu(a)?.let { return it }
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

    /** Üstteki indirme şeridi görünür mü (Dışa Aktar sekmesi dışında). */
    val indirmeSeridiGorunur: Boolean
        get() = indirme.suruyor || indirmeSorunuGosterilecek || (eksikBolumSayisi > 0 && !eksikUyarisiKapatildi)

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
        val ozet = indirme.indir(k.kaynaklar.indirmeListesi(d.ayetler, d.tefsirler))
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
    suspend fun disaAktar(istek: DisaAktarmaIstegi, onceIndir: Boolean) {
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
        if (genis) bekleyenGenis = true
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
            if (yonlendirme is YonlendirmeDurumu.Suruyor) yonlendirme = YonlendirmeDurumu.Bosta
        }
    }

    /** Elle tarama (Defter sekmesindeki düğme); genişletilmiş tarama seçimine uyar. */
    suspend fun yonlendirmeTara() = yonlendirmeTaramasiIste(genis = genisTarama)

    private suspend fun taramaYap(genis: Boolean) {
        val d = defter ?: return
        yonlendirme = YonlendirmeDurumu.Suruyor(0, 0)
        yonlendirme = withContext(Dispatchers.Default) {
            try {
                val tarayici = YonlendirmeTaramasi(k.kaynaklar.icerikOkuyucu(), k.kaynaklar.katalog)
                val sonuc = tarayici.tara(d, ilerleme = { t, n -> yonlendirme = YonlendirmeDurumu.Suruyor(t, n) }, genisTarama = genis)
                yonlendirmeSonuclari = sonuc
                YonlendirmeDurumu.Bosta
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                YonlendirmeDurumu.Hata(hataMetni(e))
            }
        }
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
        }
    }

    /** "Yok say / Yok saymayı geri al". */
    suspend fun yonlendirmeyiYokSay(r: BulunanYonlendirme) = degistir { it.yonlendirmeYokSaymayiDegistir(r) }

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
        degistir { d -> d.tamYonlendirmeleriYokSay(sonuclar).also { sonuc = it }.defter }
        return sonuc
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
        return YonlendirmeTaramasi(k.kaynaklar.icerikOkuyucu(), k.kaynaklar.katalog)
            .kaynakKelimeleri(d.tefsirSirasi.ifEmpty { d.tefsirler }, d.yonlendirmeKelimeleri)
    }
}
