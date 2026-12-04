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
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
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
    // Alt komut ya da --cli verildiyse pencere açılmaz, komut satırı çalışır (Python main.py gibi)
    com.vktx71.tefsirdefteri.cli.CliGirisi.cliArgumanlari(args.toList())?.let { argv ->
        kotlin.system.exitProcess(com.vktx71.tefsirdefteri.cli.CliGirisi.calistir(argv))
    }
    val acilacak = ilkDefter(args)
    // Arayüz, ayar dosyası okunmadan önce bile doğru yerelle açılsın
    System.setProperty("file.encoding", "UTF-8")
    val platform = MasaustuPlatformHizmetleri(uygulamaSurumu()).apply { msixPaketi = WindowsPaketi.msixMi() }
    val k = UygulamaKapsayici(FileSystem.SYSTEM, platform)
    Locale.setDefault(Locale.forLanguageTag(k.ayarlar.dil.etiket))
    // Dosya yöneticisinden açılan dış defter listeye girer; çıktıları da açılabilir
    acilacak?.let(k::disDefterEkle)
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
            PencereTemasi(k)
            // Menü çubuğu Compose içinde çizilir; tema ve dil değişimini kendiliğinden izler
            MasaustuKoku(k, yonlendirici, acilacak, ustCubuk = { MenuCubugu(yonlendirici) })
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

/** Koyu temada Windows başlık çubuğu da koyulaşır. */
@Composable
private fun FrameWindowScope.PencereTemasi(k: UygulamaKapsayici) {
    val koyu = k.ayarlar.tema.koyuMu()
    DisposableEffect(window, koyu) {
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
