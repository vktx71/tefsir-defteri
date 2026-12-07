package com.vktx71.tefsirdefteri.masaustu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.tumunu_yeniden_indir_menu
import com.vktx71.tefsirdefteri.kaynaklar.ms_agaci_goster_gizle
import com.vktx71.tefsirdefteri.kaynaklar.ms_agacta_ara_kisayol
import com.vktx71.tefsirdefteri.kaynaklar.ms_alt_alta
import com.vktx71.tefsirdefteri.kaynaklar.ms_cikis
import com.vktx71.tefsirdefteri.kaynaklar.ms_defter_bilgisi
import com.vktx71.tefsirdefteri.kaynaklar.ms_defter_ac
import com.vktx71.tefsirdefteri.kaynaklar.ms_defteri_kapat
import com.vktx71.tefsirdefteri.kaynaklar.ms_etkin_sekmeyi_kapat
import com.vktx71.tefsirdefteri.kaynaklar.ms_hakkinda
import com.vktx71.tefsirdefteri.kaynaklar.ms_guncellemeleri_denetle
import com.vktx71.tefsirdefteri.kaynaklar.ms_kisayollar
import com.vktx71.tefsirdefteri.kaynaklar.ms_menu_araclar
import com.vktx71.tefsirdefteri.kaynaklar.ms_menu_dosya
import com.vktx71.tefsirdefteri.kaynaklar.ms_menu_gorunum
import com.vktx71.tefsirdefteri.kaynaklar.ms_menu_yardim
import com.vktx71.tefsirdefteri.kaynaklar.ms_metinde_ara
import com.vktx71.tefsirdefteri.kaynaklar.ms_onceki_panel
import com.vktx71.tefsirdefteri.kaynaklar.ms_onceki_sekme
import com.vktx71.tefsirdefteri.kaynaklar.ms_panel_ekle
import com.vktx71.tefsirdefteri.kaynaklar.ms_panel_kapat
import com.vktx71.tefsirdefteri.kaynaklar.ms_sonraki_panel
import com.vktx71.tefsirdefteri.kaynaklar.ms_sonraki_sekme
import com.vktx71.tefsirdefteri.kaynaklar.ms_tam_ekran
import com.vktx71.tefsirdefteri.kaynaklar.ms_yan_yana
import com.vktx71.tefsirdefteri.kaynaklar.onceki_bolum
import com.vktx71.tefsirdefteri.kaynaklar.secili as seciliMetni
import com.vktx71.tefsirdefteri.kaynaklar.sekme_ayarlar
import com.vktx71.tefsirdefteri.kaynaklar.sekme_disa_aktar
import com.vktx71.tefsirdefteri.kaynaklar.sonraki_bolum
import com.vktx71.tefsirdefteri.kaynaklar.yazi_buyut
import com.vktx71.tefsirdefteri.kaynaklar.yazi_kucult
import com.vktx71.tefsirdefteri.kaynaklar.yeni_defter
import com.vktx71.tefsirdefteri.kaynaklar.ms_menu_duzenle
import com.vktx71.tefsirdefteri.kaynaklar.ms_menu_dosya_harf
import com.vktx71.tefsirdefteri.kaynaklar.ms_menu_duzenle_harf
import com.vktx71.tefsirdefteri.kaynaklar.ms_menu_gorunum_harf
import com.vktx71.tefsirdefteri.kaynaklar.ms_menu_araclar_harf
import com.vktx71.tefsirdefteri.kaynaklar.ms_menu_yardim_harf
import com.vktx71.tefsirdefteri.kaynaklar.ms_kaydet
import com.vktx71.tefsirdefteri.kaynaklar.ms_ayet_ekle_menu
import com.vktx71.tefsirdefteri.kaynaklar.ms_tefsir_ekle_menu
import com.vktx71.tefsirdefteri.kaynaklar.ms_tam_ekrandan_cik
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.ManageSearch
import androidx.compose.material.icons.outlined.Save
import androidx.compose.ui.semantics.heading
import com.vktx71.tefsirdefteri.kaynaklar.ms_menu_git
import com.vktx71.tefsirdefteri.kaynaklar.ms_menu_git_harf
import com.vktx71.tefsirdefteri.kaynaklar.ms_son_defterler
import com.vktx71.tefsirdefteri.kaynaklar.ms_son_defter_yok
import com.vktx71.tefsirdefteri.kaynaklar.ms_panel_sayisi_baslik
import com.vktx71.tefsirdefteri.kaynaklar.ms_panel_sayisi_n
import com.vktx71.tefsirdefteri.kaynaklar.ms_tema_baslik
import com.vktx71.tefsirdefteri.kaynaklar.ms_epub_olustur
import com.vktx71.tefsirdefteri.kaynaklar.ms_pdf_olustur
import com.vktx71.tefsirdefteri.kaynaklar.ms_html_olustur
import com.vktx71.tefsirdefteri.kaynaklar.ms_yonlendirme_taramasi
import com.vktx71.tefsirdefteri.kaynaklar.ms_arac_cubugu
import com.vktx71.tefsirdefteri.kaynaklar.tema_acik
import com.vktx71.tefsirdefteri.kaynaklar.tema_koyu
import com.vktx71.tefsirdefteri.kaynaklar.tema_sistem
import com.vktx71.tefsirdefteri.ui.bilesen.IpucluDugme
import com.vktx71.tefsirdefteri.ui.tema.TemaSecimi
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import okio.Path.Companion.toPath
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Pencerenin üst menü çubuğu: Dosya, Görünüm, Araçlar, Yardım. Yerel Swing
 * menüsü yerine Compose içinde çizilir; böylece yüzey ve yazı renklerini
 * temadan alır, koyu ve açık temada Windows ile Linux'ta aynı görünür.
 * Her öğe kısayolunu sağda gösterir; ekran okuyucu kısayolu da duyurur.
 */
@Composable
internal fun MenuCubugu(y: KomutYonlendirici, k: UygulamaKapsayici? = null) {
    val d = y.defterAcik
    // Erişim harfleri dile göre (Python &Dosya, &Düzenle, &Görünüm, A&raçlar, &Yardım)
    val harfler = listOf(
        Res.string.ms_menu_dosya_harf, Res.string.ms_menu_duzenle_harf, Res.string.ms_menu_gorunum_harf,
        Res.string.ms_menu_git_harf, Res.string.ms_menu_araclar_harf, Res.string.ms_menu_yardim_harf,
    ).map { stringResource(it).firstOrNull()?.uppercaseChar() ?: ' ' }
    SideEffect { y.menuHarfleri = harfler }
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            ) {
                UstMenu(0, Res.string.ms_menu_dosya, harfler[0], y) { kapat ->
                    MenuOgesi(Res.string.yeni_defter, Komut.YENI_DEFTER, y, kapat)
                    MenuOgesi(Res.string.ms_defter_ac, Komut.DEFTER_AC, y, kapat)
                    // Son açılan defterlere doğrudan geçiş (Python Dosya > Son Projeler; Madde 14)
                    if (k != null) SonDefterlerBolumu(k, y, kapat)
                    MenuOgesi(Res.string.ms_kaydet, Komut.KAYDET, y, kapat, etkin = d)
                    MenuOgesi(Res.string.ms_defteri_kapat, Komut.DEFTERI_KAPAT, y, kapat, etkin = d, kisayolGoster = false)
                    HorizontalDivider()
                    MenuOgesi(Res.string.sekme_ayarlar, Komut.AYARLAR, y, kapat)
                    HorizontalDivider()
                    MenuOgesi(Res.string.ms_cikis, Komut.CIKIS, y, kapat)
                }
                UstMenu(1, Res.string.ms_menu_duzenle, harfler[1], y) { kapat ->
                    MenuOgesi(Res.string.ms_ayet_ekle_menu, Komut.AYET_EKLE, y, kapat, etkin = d)
                    MenuOgesi(Res.string.ms_tefsir_ekle_menu, Komut.TEFSIR_EKLE, y, kapat, etkin = d)
                    HorizontalDivider()
                    MenuOgesi(Res.string.ms_defter_bilgisi, Komut.DEFTER_BILGISI, y, kapat, etkin = d)
                }
                // Görünüm kısa tutulur: 1280x720 ekranda açılır liste başlığın üstüne taşmaz; gezinme Git menüsündedir
                UstMenu(2, Res.string.ms_menu_gorunum, harfler[2], y) { kapat ->
                    MenuOgesi(Res.string.ms_panel_ekle, Komut.PANEL_EKLE, y, kapat, etkin = d)
                    MenuOgesi(Res.string.ms_panel_kapat, Komut.PANELI_KAPAT, y, kapat, etkin = d)
                    MenuOgesi(Res.string.ms_etkin_sekmeyi_kapat, Komut.SEKMEYI_KAPAT, y, kapat, etkin = d)
                    // Panel sayısı tek adımda (Python Görünüm > Panel Sayısı; Madde 18)
                    MenuBasligi(Res.string.ms_panel_sayisi_baslik)
                    for (n in 1..PANEL_SECENEKLERI) {
                        SecimOgesi(stringResource(Res.string.ms_panel_sayisi_n, n), secili = d && y.panelSayisi == n, etkin = d) {
                            y.panelSayisiIslevi?.invoke(n); kapat()
                        }
                    }
                    HorizontalDivider()
                    // Seçili yerleşim onay işaretiyle gösterilir ve duyurulur
                    SecimOgesi(stringResource(Res.string.ms_yan_yana), secili = d && y.yanYanaMi, etkin = d) { y.yanYana(true); kapat() }
                    SecimOgesi(stringResource(Res.string.ms_alt_alta), secili = d && !y.yanYanaMi, etkin = d) { y.yanYana(false); kapat() }
                    if (k != null) {
                        // Okumadan ayrılmadan tema seçimi (Python Görünüm > Tema; Madde 18)
                        MenuBasligi(Res.string.ms_tema_baslik)
                        for ((tema, ad) in listOf(
                            TemaSecimi.ACIK to Res.string.tema_acik,
                            TemaSecimi.KOYU to Res.string.tema_koyu,
                            TemaSecimi.SISTEM to Res.string.tema_sistem,
                        )) {
                            SecimOgesi(stringResource(ad), secili = k.ayarlar.tema == tema, etkin = true) {
                                k.ayarlariDegistir(k.ayarlar.copy(tema = tema)); kapat()
                            }
                        }
                    }
                    HorizontalDivider()
                    MenuOgesi(Res.string.yazi_buyut, Komut.YAZI_BUYUT, y, kapat, etkin = d)
                    MenuOgesi(Res.string.yazi_kucult, Komut.YAZI_KUCULT, y, kapat, etkin = d)
                    MenuOgesi(Res.string.ms_agaci_goster_gizle, Komut.AGACI_AC_KAPA, y, kapat, etkin = d)
                    MenuOgesi(if (y.tamEkrandaMi) Res.string.ms_tam_ekrandan_cik else Res.string.ms_tam_ekran, Komut.TAM_EKRAN, y, kapat)
                }
                UstMenu(3, Res.string.ms_menu_git, harfler[3], y) { kapat ->
                    MenuOgesi(Res.string.ms_sonraki_panel, Komut.SONRAKI_BOLGE, y, kapat, etkin = d)
                    MenuOgesi(Res.string.ms_onceki_panel, Komut.ONCEKI_BOLGE, y, kapat, etkin = d)
                    MenuOgesi(Res.string.ms_sonraki_sekme, Komut.SONRAKI_SEKME, y, kapat, etkin = d)
                    MenuOgesi(Res.string.ms_onceki_sekme, Komut.ONCEKI_SEKME, y, kapat, etkin = d)
                    MenuOgesi(Res.string.onceki_bolum, Komut.ONCEKI_BOLUM, y, kapat, etkin = d)
                    MenuOgesi(Res.string.sonraki_bolum, Komut.SONRAKI_BOLUM, y, kapat, etkin = d)
                    HorizontalDivider()
                    MenuOgesi(Res.string.ms_metinde_ara, Komut.METINDE_ARA, y, kapat, etkin = d)
                    MenuOgesi(Res.string.ms_agacta_ara_kisayol, Komut.ARA, y, kapat, etkin = d)
                }
                UstMenu(4, Res.string.ms_menu_araclar, harfler[4], y) { kapat ->
                    MenuOgesi(Res.string.sekme_disa_aktar, Komut.DISA_AKTAR, y, kapat, etkin = d)
                    // Biçime özel dışa aktarma ve yönlendirme taraması (Python Araçlar menüsü; Madde 19)
                    MenuOgesi(Res.string.ms_epub_olustur, Komut.EPUB_OLUSTUR, y, kapat, etkin = d)
                    MenuOgesi(Res.string.ms_pdf_olustur, Komut.PDF_OLUSTUR, y, kapat, etkin = d)
                    MenuOgesi(Res.string.ms_html_olustur, Komut.HTML_OLUSTUR, y, kapat, etkin = d)
                    HorizontalDivider()
                    MenuOgesi(Res.string.ms_yonlendirme_taramasi, Komut.YONLENDIRME_TARAMASI, y, kapat, etkin = d)
                    MenuOgesi(Res.string.ms_defter_bilgisi, Komut.DEFTER_BILGISI, y, kapat, etkin = d)
                    MenuOgesi(Res.string.tumunu_yeniden_indir_menu, Komut.TUMUNU_YENIDEN_INDIR, y, kapat, etkin = d, kisayolGoster = false)
                    HorizontalDivider()
                    MenuOgesi(Res.string.sekme_ayarlar, Komut.AYARLAR, y, kapat)
                }
                UstMenu(5, Res.string.ms_menu_yardim, harfler[5], y) { kapat ->
                    MenuOgesi(Res.string.ms_kisayollar, Komut.KISAYOLLAR, y, kapat)
                    if (y.guncellemeDenetle != null) {
                        val guncelle = stringResource(Res.string.ms_guncellemeleri_denetle)
                        KompaktOge(guncelle, onClick = { kapat(); y.guncellemeDenetle?.invoke() })
                    }
                    val hakkinda = stringResource(Res.string.ms_hakkinda)
                    KompaktOge(hakkinda, onClick = { kapat(); y.hakkindaAcik = true })
                }
                Spacer(Modifier.weight(1f))
                AnaAracCubugu(y)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/** Görünüm menüsündeki panel sayısı seçenekleri (Python 1 / 2 / 3; KMP en çok dört panel açar). */
private const val PANEL_SECENEKLERI = com.vktx71.tefsirdefteri.okuma.PanelDuzeni.EN_COK_PANEL

/** Menü satırı yüksekliği: Material'ın 48 dp'lik satırı uzun menüyü küçük ekrana sığdırmaz. */
private val KOMPAKT_SATIR = Modifier.height(32.dp)

/**
 * Sıkı menü öğesi: tek satırlık metinde satır 32 dp'dir; metin dar menüde
 * ya da büyük yazıda iki satıra kırılırsa satır içeriğe göre büyür, alt
 * satır kırpılmaz (Opus O5: "Okuma panelini kapat", "Ağacı göster ya da
 * gizle").
 */
@Composable
internal fun KompaktOge(
    metin: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    var cokSatir by remember(metin) { mutableStateOf(false) }
    DropdownMenuItem(
        text = { Text(metin, onTextLayout = { if (it.lineCount > 1 || it.hasVisualOverflow) cokSatir = true }) },
        onClick = onClick,
        enabled = enabled,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        modifier = (if (cokSatir) Modifier.heightIn(min = 32.dp) else KOMPAKT_SATIR).then(modifier),
    )
}

/**
 * Menü çubuğunun sağındaki ana araç çubuğu (Python Ana Araç Çubuğu; Madde 19):
 * yeni defter, defter aç, kaydet, dışa aktar ve yönlendirme taraması.
 */
@Composable
private fun AnaAracCubugu(y: KomutYonlendirici) {
    val d = y.defterAcik
    val baslik = stringResource(Res.string.ms_arac_cubugu)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics { contentDescription = baslik },
    ) {
        val boy = Modifier.size(36.dp)
        // Hiç defter yokken karşılamadaki tek ana düğme yeter (Ctrl+N ve Dosya menüsü yine çalışır)
        if (!y.defterlerBos) IpucluDugme(Icons.Outlined.Add, stringResource(Res.string.yeni_defter), { y.calistir(Komut.YENI_DEFTER) }, boy)
        IpucluDugme(Icons.Outlined.FolderOpen, stringResource(Res.string.ms_defter_ac), { y.calistir(Komut.DEFTER_AC) }, boy)
        IpucluDugme(Icons.Outlined.Save, stringResource(Res.string.ms_kaydet), { y.calistir(Komut.KAYDET) }, boy, etkin = d)
        IpucluDugme(Icons.Outlined.FileUpload, stringResource(Res.string.sekme_disa_aktar), { y.calistir(Komut.DISA_AKTAR) }, boy, etkin = d)
        IpucluDugme(Icons.Outlined.ManageSearch, stringResource(Res.string.ms_yonlendirme_taramasi), { y.calistir(Komut.YONLENDIRME_TARAMASI) }, boy, etkin = d)
    }
}

/** Menü içindeki küçük bölüm başlığı (seçilemez; ekran okuyucuya başlık olarak duyurulur). */
@Composable
private fun MenuBasligi(ad: StringResource) {
    Text(
        stringResource(ad),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 2.dp).semantics { heading() },
    )
}

/** Dosya menüsündeki son defterler bölümü; açık defter de listededir (tıklanınca yeniden seçilir). */
@Composable
private fun SonDefterlerBolumu(k: UygulamaKapsayici, y: KomutYonlendirici, kapat: () -> Unit) {
    val liste = remember(k.ayarlar.sonAcilmalar, k.ayarlar.disDefterler) {
        SonDefterler.liste(k.ayarlar.sonAcilmalar) { yol -> java.io.File(yol).isFile }
    }
    HorizontalDivider()
    MenuBasligi(Res.string.ms_son_defterler)
    if (liste.isEmpty()) {
        DropdownMenuItem(text = { Text(stringResource(Res.string.ms_son_defter_yok)) }, onClick = {}, enabled = false, modifier = KOMPAKT_SATIR)
    }
    for (yol in liste) {
        val ad = SonDefterler.gorunenAd(yol)
        DropdownMenuItem(
            text = { Text(ad, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
            onClick = { kapat(); y.defterAcIslevi?.invoke(yol.toPath()) },
            enabled = y.defterAcIslevi != null,
            modifier = KOMPAKT_SATIR.widthIn(max = 360.dp).semantics { contentDescription = "$ad, $yol" },
        )
    }
    HorizontalDivider()
}

/** Dosya > Son Defterler listesi; saf işlevdir, birim testle sınanır. */
internal object SonDefterler {
    const val EN_COK = 6

    /** Son açılma zamanına göre en yeniden eskiye, yalnız hâlâ var olan .tdp dosyaları. */
    fun liste(sonAcilmalar: Map<String, Long>, sinir: Int = EN_COK, varMi: (String) -> Boolean): List<String> =
        sonAcilmalar.entries.asSequence()
            .filter { it.key.endsWith(".tdp", ignoreCase = true) }
            .sortedByDescending { it.value }
            .map { it.key }
            .filter(varMi)
            .take(sinir)
            .toList()

    /** Menüde görünen ad: uzantısız dosya adı. */
    fun gorunenAd(yol: String): String = yol.substringAfterLast('/').substringAfterLast('\\').removeSuffix(".tdp").removeSuffix(".TDP")
}

/** Başlıkta erişim harfinin (ilk geçtiği yer) altı çizilir; Arapça gibi harfi içermeyen başlık düz kalır. */
internal fun erisimHarfliBaslik(ad: String, harf: Char): AnnotatedString {
    val i = ad.indexOfFirst { it.uppercaseChar() == harf || (harf == 'I' && it == 'ı') }
    return buildAnnotatedString {
        append(ad)
        if (i >= 0) addStyle(SpanStyle(textDecoration = TextDecoration.Underline), i, i + 1)
    }
}

/**
 * Çubuktaki tek başlık ve açılır listesi. Açıklık yönlendiricide durur:
 * Alt+harf açar, açıkken Sol/Sağ ok yan menüye geçer (sağdan sola dilde
 * yönler yer değiştirir), açılınca odak ilk öğeye gelir.
 */
@Composable
private fun UstMenu(sira: Int, baslik: StringResource, harf: Char, y: KomutYonlendirici, icerik: @Composable (kapat: () -> Unit) -> Unit) {
    val acik = y.acikMenu == sira
    val ad = stringResource(baslik)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val ilkOdak = remember { FocusRequester() }
    Box {
        TextButton(
            onClick = { y.acikMenu = if (acik) null else sira },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.heightIn(min = 32.dp).semantics {
                role = Role.DropdownList
                contentDescription = "$ad, Alt+$harf"
            },
        ) {
            Text(erisimHarfliBaslik(ad, harf), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
        DropdownMenu(
            expanded = acik,
            onDismissRequest = { if (y.acikMenu == sira) y.acikMenu = null },
            modifier = Modifier.onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.DirectionLeft -> { y.yanMenu(if (rtl) 1 else -1); true }
                    Key.DirectionRight -> { y.yanMenu(if (rtl) -1 else 1); true }
                    else -> false
                }
            },
        ) {
            Column(Modifier.focusRequester(ilkOdak)) {
                icerik { if (y.acikMenu == sira) y.acikMenu = null }
            }
            LaunchedEffect(Unit) {
                // Popup kurulduktan sonra odak ilk öğeye; ekran okuyucu menüyü ve öğeyi duyurur
                delay(60)
                runCatching { ilkOdak.requestFocus() }
            }
        }
    }
}

/** Komut çalıştıran menü öğesi; kısayol etiketi sağda soluk renkle gösterilir. */
@Composable
private fun MenuOgesi(
    ad: StringResource,
    komut: Komut,
    y: KomutYonlendirici,
    kapat: () -> Unit,
    etkin: Boolean = true,
    kisayolGoster: Boolean = true,
) {
    val metin = stringResource(ad)
    val kisayol = if (kisayolGoster) Kisayollar.etiket(komut) else null
    KompaktOge(
        metin,
        trailingIcon = kisayol?.let {
            {
                Row {
                    Spacer(Modifier.width(24.dp))
                    Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        enabled = etkin,
        onClick = { kapat(); y.calistir(komut) },
        modifier = Modifier.semantics { contentDescription = if (kisayol != null) "$metin, $kisayol" else metin },
    )
}

/** Yerleşim gibi tekli seçim öğesi; seçili olan onay işaretli. */
@Composable
private fun SecimOgesi(metin: String, secili: Boolean, etkin: Boolean, onClick: () -> Unit) {
    val durum = stringResource(Res.string.seciliMetni)
    KompaktOge(
        metin,
        leadingIcon = {
            if (secili) Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            else Spacer(Modifier.size(18.dp))
        },
        enabled = etkin,
        onClick = onClick,
        modifier = Modifier.semantics {
            role = Role.RadioButton
            selected = secili
            if (secili) stateDescription = durum
        },
    )
}
