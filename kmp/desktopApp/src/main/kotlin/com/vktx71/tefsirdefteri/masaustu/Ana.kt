package com.vktx71.tefsirdefteri.masaustu

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import com.vktx71.tefsirdefteri.kaynaklar.ms_metinde_ara
import com.vktx71.tefsirdefteri.ui.tema.koyuMu
import com.vktx71.tefsirdefteri.ui.tema.markaSemasi
import com.vktx71.tefsirdefteri.uygulama.PencereKaydi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.ms_agaci_goster_gizle
import com.vktx71.tefsirdefteri.kaynaklar.ms_agacta_ara_kisayol
import com.vktx71.tefsirdefteri.kaynaklar.ms_alt_alta
import com.vktx71.tefsirdefteri.kaynaklar.ms_cikis
import com.vktx71.tefsirdefteri.kaynaklar.ms_defter_bilgisi
import com.vktx71.tefsirdefteri.kaynaklar.ms_defteri_kapat
import com.vktx71.tefsirdefteri.kaynaklar.ms_etkin_sekmeyi_kapat
import com.vktx71.tefsirdefteri.kaynaklar.ms_hakkinda
import com.vktx71.tefsirdefteri.kaynaklar.ms_kisayollar
import com.vktx71.tefsirdefteri.kaynaklar.ms_menu_araclar
import com.vktx71.tefsirdefteri.kaynaklar.ms_menu_dosya
import com.vktx71.tefsirdefteri.kaynaklar.ms_menu_gorunum
import com.vktx71.tefsirdefteri.kaynaklar.ms_menu_yardim
import com.vktx71.tefsirdefteri.kaynaklar.ms_onceki_panel
import com.vktx71.tefsirdefteri.kaynaklar.ms_onceki_sekme
import com.vktx71.tefsirdefteri.kaynaklar.ms_panel_ekle
import com.vktx71.tefsirdefteri.kaynaklar.ms_panel_kapat
import com.vktx71.tefsirdefteri.kaynaklar.ms_sonraki_panel
import com.vktx71.tefsirdefteri.kaynaklar.ms_sonraki_sekme
import com.vktx71.tefsirdefteri.kaynaklar.ms_tam_ekran
import com.vktx71.tefsirdefteri.kaynaklar.ms_yan_yana
import com.vktx71.tefsirdefteri.kaynaklar.onceki_bolum
import com.vktx71.tefsirdefteri.kaynaklar.sekme_ayarlar
import com.vktx71.tefsirdefteri.kaynaklar.sekme_disa_aktar
import com.vktx71.tefsirdefteri.kaynaklar.sonraki_bolum
import com.vktx71.tefsirdefteri.kaynaklar.yazi_buyut
import com.vktx71.tefsirdefteri.kaynaklar.yazi_kucult
import com.vktx71.tefsirdefteri.kaynaklar.yeni_defter
import com.vktx71.tefsirdefteri.uygulama.MasaustuPlatformHizmetleri
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import java.awt.SystemTray
import java.awt.Toolkit
import java.awt.TrayIcon
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.util.Locale
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Çıkışta bekleyen kayıtlar için en uzun bekleme. */
private val KAPANIS_KAYDI_SURESI = 5.seconds

/** Paketle gelen sürüm dosyası; geliştirmede bulunamazsa "geliştirme". */
internal fun uygulamaSurumu(): String =
    Thread.currentThread().contextClassLoader?.getResourceAsStream("tefsir-defteri-surum.txt")
        ?.use { it.readBytes().decodeToString().trim() }?.takeIf { it.isNotEmpty() } ?: "geliştirme"

/**
 * Komut satırında verilen defter: .tdp dosyası ya da onu taşıyan klasör
 * (dosya yöneticisinden "birlikte aç"). Bulunamazsa null.
 */
internal fun ilkDefter(args: Array<String>): okio.Path? {
    val f = args.firstOrNull { !it.startsWith("-") }?.let { java.io.File(it).absoluteFile } ?: return null
    val tdp = when {
        f.isFile && f.name.endsWith(".tdp") -> f
        f.isDirectory -> f.listFiles { x -> x.isFile && x.name.endsWith(".tdp") }?.minByOrNull { it.name }
        else -> null
    } ?: return null
    return tdp.toOkioPath()
}

fun main(args: Array<String>) {
    val acilacak = ilkDefter(args)
    // Arayüz, ayar dosyası okunmadan önce bile doğru yerelle açılsın
    System.setProperty("file.encoding", "UTF-8")
    val platform = MasaustuPlatformHizmetleri(uygulamaSurumu())
    val k = UygulamaKapsayici(FileSystem.SYSTEM, platform)
    Locale.setDefault(Locale.forLanguageTag(k.ayarlar.dil.etiket))
    k.hazirla()
    // Kayıtlı boyut ve konum o anki ekranlara uydurulur; kayıt yoksa ekranın %90'ını aşmadan ortalanır
    val ilkYerlesim = PencereYerlesimi.hesapla(PencereYerlesimi.ekranAlanlari(), k.ayarlar.pencere)
    application {
        val pencereDurumu = rememberWindowState(
            placement = if (ilkYerlesim.buyutulmus) WindowPlacement.Maximized else WindowPlacement.Floating,
            position = WindowPosition(ilkYerlesim.x.dp, ilkYerlesim.y.dp),
            size = DpSize(ilkYerlesim.genislik.dp, ilkYerlesim.yukseklik.dp),
        )
        val pencereKaydi = remember { PencereKaydedici(ilkYerlesim.copy(buyutulmus = false)) }
        // Boyut, konum ya da büyütme değişince kısa bir duraksamadan sonra ayarlara yazılır
        LaunchedEffect(pencereDurumu) {
            snapshotFlow { Triple(pencereDurumu.placement, pencereDurumu.position, pencereDurumu.size) }.collectLatest {
                delay(PENCERE_KAYDI_GECIKMESI)
                pencereKaydi.guncel(pencereDurumu)?.let { yeni ->
                    if (yeni != k.ayarlar.pencere) k.ayarlariDegistir(k.ayarlar.copy(pencere = yeni))
                }
            }
        }
        val yonlendirici = remember { KomutYonlendirici() }
        var oncekiYerlesim by remember { mutableStateOf(WindowPlacement.Floating) }
        val kapanisKapsami = rememberCoroutineScope()
        var kapaniyor by remember { mutableStateOf(false) }
        // Çıkışta okuma düzeni gecikmeyi beklemeden yazılır; disk takılırsa çıkış en çok birkaç saniye bekler
        yonlendirici.cikisYap = {
            if (!kapaniyor) {
                kapaniyor = true
                kapanisKapsami.launch {
                    withTimeoutOrNull(KAPANIS_KAYDI_SURESI) {
                        runCatching { yonlendirici.kapanisKaydi() }
                        // Son pencere durumu çıkmadan diske yazılır (gecikmeli kayıt beklenmez)
                        pencereKaydi.guncel(pencereDurumu)?.let { yeni ->
                            if (yeni != k.ayarlar.pencere) runCatching { k.ayarlariKaydet(k.ayarlar.copy(pencere = yeni)) }
                        }
                    }
                    exitApplication()
                }
            }
        }
        yonlendirici.kok = { komut ->
            when (komut) {
                Komut.TAM_EKRAN -> {
                    if (pencereDurumu.placement == WindowPlacement.Fullscreen) {
                        pencereDurumu.placement = oncekiYerlesim
                    } else {
                        oncekiYerlesim = pencereDurumu.placement
                        pencereDurumu.placement = WindowPlacement.Fullscreen
                    }
                    true
                }
                else -> false
            }
        }
        Window(
            onCloseRequest = yonlendirici::cikisIste,
            state = pencereDurumu,
            title = yonlendirici.baslik,
            icon = painterResource("tefsir-defteri.png"),
            onPreviewKeyEvent = { e ->
                if (e.type != KeyEventType.KeyDown) return@Window false
                val komut = Kisayollar.coz(e.key, e.isCtrlPressed || e.isMetaPressed, e.isShiftPressed, e.isAltPressed)
                    ?: return@Window false
                yonlendirici.calistir(komut)
            },
        ) {
            PencereBaglantilari(platform)
            // Dil değişince menü de yeniden kurulur
            key(k.ayarlar.dil) {
                Menuler(yonlendirici)
                // Menü dil değişince yeniden kurulduğu için renkler de onunla uygulanır
                PencereTemasi(k)
                MasaustuKoku(k, yonlendirici, acilacak)
            }
        }
    }
}

/** Pencere durumunun ayarlara yazılmasında beklenen duraksama (ms). */
private const val PENCERE_KAYDI_GECIKMESI = 600L

/**
 * Pencerenin kaydedilecek durumu. Büyütülmüşken ekranı kaplayan boyut değil,
 * son serbest boyut ve konum saklanır; böylece büyütme kaldırılınca pencere
 * eski yerine döner. Tam ekranda kayıt değişmez.
 */
internal class PencereKaydedici(private var sonSerbest: PencereKaydi) {
    fun guncel(d: WindowState): PencereKaydi? = when (d.placement) {
        WindowPlacement.Floating -> {
            val p = d.position
            if (p is WindowPosition.Absolute && d.size.isSpecified) {
                sonSerbest = PencereKaydi(
                    p.x.value.toInt(), p.y.value.toInt(),
                    d.size.width.value.toInt(), d.size.height.value.toInt(),
                )
            }
            sonSerbest
        }
        WindowPlacement.Maximized -> sonSerbest.copy(buyutulmus = true)
        WindowPlacement.Fullscreen -> null
    }
}

/** Koyu temada Windows başlık çubuğu ve Swing menü çubuğu da koyulaşır. */
@Composable
private fun FrameWindowScope.PencereTemasi(k: UygulamaKapsayici) {
    val koyu = k.ayarlar.tema.koyuMu()
    val renkler = markaSemasi(koyu, k.ayarlar.yuksekKontrast)
    DisposableEffect(window, koyu, renkler) {
        MenuRenkleri.uygula(window, renkler)
        WindowsBasligi.uygula(window, koyu)
        // Pencere henüz ekranda değilse yerel tutamağı yoktur; açılınca yeniden denenir
        val dinleyici = object : WindowAdapter() {
            override fun windowOpened(e: WindowEvent?) { WindowsBasligi.uygula(window, koyu) }
        }
        window.addWindowListener(dinleyici)
        onDispose { window.removeWindowListener(dinleyici) }
    }
}

/** Dosya seçici, odak durumu ve arka plan bildirimi pencereye bağlanır. */
@Composable
private fun FrameWindowScope.PencereBaglantilari(platform: MasaustuPlatformHizmetleri) {
    DisposableEffect(window) {
        // Küçük ekranda en küçük boyut çalışma alanını aşmasın
        val alan = PencereYerlesimi.ekranAlanlari().firstOrNull()
        window.minimumSize = java.awt.Dimension(
            minOf(PencereYerlesimi.EN_KUCUK_GENISLIK, alan?.genislik ?: PencereYerlesimi.EN_KUCUK_GENISLIK),
            minOf(PencereYerlesimi.EN_KUCUK_YUKSEKLIK, alan?.yukseklik ?: PencereYerlesimi.EN_KUCUK_YUKSEKLIK),
        )
        val secici = DosyaSecici { window }
        platform.dosyaSecici = { baslik, uzantilar, klasor -> secici.sec(baslik, uzantilar, klasor) }
        val dinleyici = object : WindowAdapter() {
            override fun windowGainedFocus(e: WindowEvent?) { platform.odakta = true }
            override fun windowLostFocus(e: WindowEvent?) { platform.odakta = false }
        }
        window.addWindowFocusListener(dinleyici)
        platform.bildirimGosterici = { baslik, metin, _ -> sistemBildirimi(baslik, metin) }
        onDispose {
            window.removeWindowFocusListener(dinleyici)
            platform.dosyaSecici = null
            platform.bildirimGosterici = null
        }
    }
}

/** Pencere arka plandayken üretim bitince sistem bildirimi; tepsi yoksa sessiz geçer. */
private fun sistemBildirimi(baslik: String, metin: String) {
    runCatching {
        if (!SystemTray.isSupported()) return
        val tepsi = SystemTray.getSystemTray()
        val gorsel = Toolkit.getDefaultToolkit().getImage(
            Thread.currentThread().contextClassLoader.getResource("tefsir-defteri.png"),
        )
        val simge = TrayIcon(gorsel, "Tefsir Defteri").apply { isImageAutoSize = true }
        tepsi.add(simge)
        simge.displayMessage(baslik, metin, TrayIcon.MessageType.INFO)
        // Bildirim gösterildikten sonra tepsi simgesi kaldırılır
        Thread {
            Thread.sleep(10_000)
            runCatching { tepsi.remove(simge) }
        }.apply { isDaemon = true }.start()
    }
}

/** Python sürümündeki menü çubuğu: Dosya, Görünüm, Araçlar, Yardım. */
@Composable
private fun FrameWindowScope.Menuler(y: KomutYonlendirici) {
    @Composable
    fun ad(r: StringResource, komut: Komut): String =
        stringResource(r) + (Kisayollar.etiket(komut)?.let { "   ($it)" } ?: "")
    MenuBar {
        Menu(stringResource(Res.string.ms_menu_dosya)) {
            Item(ad(Res.string.yeni_defter, Komut.YENI_DEFTER), onClick = { y.calistir(Komut.YENI_DEFTER) })
            Item(stringResource(Res.string.ms_defteri_kapat), enabled = y.defterAcik, onClick = { y.calistir(Komut.DEFTERI_KAPAT) })
            Separator()
            Item(ad(Res.string.sekme_ayarlar, Komut.AYARLAR), onClick = { y.calistir(Komut.AYARLAR) })
            Separator()
            Item(ad(Res.string.ms_cikis, Komut.CIKIS), onClick = { y.calistir(Komut.CIKIS) })
        }
        Menu(stringResource(Res.string.ms_menu_gorunum)) {
            val d = y.defterAcik
            Item(ad(Res.string.ms_panel_ekle, Komut.PANEL_EKLE), enabled = d, onClick = { y.calistir(Komut.PANEL_EKLE) })
            Item(ad(Res.string.ms_panel_kapat, Komut.PANELI_KAPAT), enabled = d, onClick = { y.calistir(Komut.PANELI_KAPAT) })
            Item(ad(Res.string.ms_etkin_sekmeyi_kapat, Komut.SEKMEYI_KAPAT), enabled = d, onClick = { y.calistir(Komut.SEKMEYI_KAPAT) })
            Separator()
            Item(ad(Res.string.ms_sonraki_panel, Komut.SONRAKI_BOLGE), enabled = d, onClick = { y.calistir(Komut.SONRAKI_BOLGE) })
            Item(ad(Res.string.ms_onceki_panel, Komut.ONCEKI_BOLGE), enabled = d, onClick = { y.calistir(Komut.ONCEKI_BOLGE) })
            Item(ad(Res.string.ms_sonraki_sekme, Komut.SONRAKI_SEKME), enabled = d, onClick = { y.calistir(Komut.SONRAKI_SEKME) })
            Item(ad(Res.string.ms_onceki_sekme, Komut.ONCEKI_SEKME), enabled = d, onClick = { y.calistir(Komut.ONCEKI_SEKME) })
            Item(ad(Res.string.onceki_bolum, Komut.ONCEKI_BOLUM), enabled = d, onClick = { y.calistir(Komut.ONCEKI_BOLUM) })
            Item(ad(Res.string.sonraki_bolum, Komut.SONRAKI_BOLUM), enabled = d, onClick = { y.calistir(Komut.SONRAKI_BOLUM) })
            Separator()
            Item(ad(Res.string.ms_metinde_ara, Komut.METINDE_ARA), enabled = d, onClick = { y.calistir(Komut.METINDE_ARA) })
            Item(ad(Res.string.ms_agacta_ara_kisayol, Komut.ARA), enabled = d, onClick = { y.calistir(Komut.ARA) })
            Item(ad(Res.string.ms_agaci_goster_gizle, Komut.AGACI_AC_KAPA), enabled = d, onClick = { y.calistir(Komut.AGACI_AC_KAPA) })
            // Seçili yerleşim menüde işaretli görünür
            RadioButtonItem(stringResource(Res.string.ms_yan_yana), selected = d && y.yanYanaMi, enabled = d, onClick = { y.yanYana(true) })
            RadioButtonItem(stringResource(Res.string.ms_alt_alta), selected = d && !y.yanYanaMi, enabled = d, onClick = { y.yanYana(false) })
            Item(ad(Res.string.yazi_buyut, Komut.YAZI_BUYUT), enabled = d, onClick = { y.calistir(Komut.YAZI_BUYUT) })
            Item(ad(Res.string.yazi_kucult, Komut.YAZI_KUCULT), enabled = d, onClick = { y.calistir(Komut.YAZI_KUCULT) })
            Separator()
            Item(ad(Res.string.ms_tam_ekran, Komut.TAM_EKRAN), onClick = { y.calistir(Komut.TAM_EKRAN) })
        }
        Menu(stringResource(Res.string.ms_menu_araclar)) {
            val d = y.defterAcik
            Item(ad(Res.string.sekme_disa_aktar, Komut.DISA_AKTAR), enabled = d, onClick = { y.calistir(Komut.DISA_AKTAR) })
            Item(ad(Res.string.ms_defter_bilgisi, Komut.DEFTER_BILGISI), enabled = d, onClick = { y.calistir(Komut.DEFTER_BILGISI) })
            Item(ad(Res.string.sekme_ayarlar, Komut.AYARLAR), onClick = { y.calistir(Komut.AYARLAR) })
        }
        Menu(stringResource(Res.string.ms_menu_yardim)) {
            Item(ad(Res.string.ms_kisayollar, Komut.KISAYOLLAR), onClick = { y.calistir(Komut.KISAYOLLAR) })
            Item(stringResource(Res.string.ms_hakkinda), onClick = { y.hakkindaAcik = true })
        }
    }
}
