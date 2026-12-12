package com.vktx71.tefsirdefteri.masaustu

import androidx.compose.ui.graphics.toArgb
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
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.baslangic_defter_baslik
import com.vktx71.tefsirdefteri.kaynaklar.baslangic_defter_yok
import com.vktx71.tefsirdefteri.kaynaklar.baslangic_defter_belirsiz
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
import androidx.compose.ui.input.key.Key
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

/** Başlangıç argümanındaki defterin çözümü. */
internal sealed interface BaslangicDefteri {
    data class Bulundu(val yol: okio.Path) : BaslangicDefteri
    /** Verilen yol yok ya da .tdp değil. */
    data class Bulunamadi(val arguman: String) : BaslangicDefteri
    /** Klasörde birden çok .tdp var; kullanıcıya sorulur (adlarına göre sıralı). */
    data class Belirsiz(val klasor: String, val adaylar: List<okio.Path>) : BaslangicDefteri
}

/**
 * Komut satırında verilen defter: .tdp dosyası ya da onu taşıyan klasör
 * (dosya yöneticisinden "birlikte aç"). Argüman yoksa null.
 */
internal fun baslangicDefteri(args: Array<String>): BaslangicDefteri? {
    val arg = args.firstOrNull { !it.startsWith("-") } ?: return null
    val f = java.io.File(arg).absoluteFile
    return when {
        f.isFile && f.name.endsWith(".tdp", ignoreCase = true) -> BaslangicDefteri.Bulundu(f.toOkioPath())
        f.isDirectory -> {
            val tdpler = f.listFiles { x -> x.isFile && x.name.endsWith(".tdp", ignoreCase = true) }.orEmpty().sortedBy { it.name }
            when (tdpler.size) {
                0 -> BaslangicDefteri.Bulunamadi(arg)
                1 -> BaslangicDefteri.Bulundu(tdpler[0].toOkioPath())
                else -> BaslangicDefteri.Belirsiz(arg, tdpler.map { it.toOkioPath() })
            }
        }
        else -> BaslangicDefteri.Bulunamadi(arg)
    }
}

/**
 * Başlangıç defterini kullanıcıya sorarak kesinleştirir: bulunamazsa
 * uyarı verilir (Python "Proje dosyası bulunamadı"), birden çok .tdp
 * varsa hangisinin açılacağı sorulur. Açılacak yol ya da null.
 */
private fun baslangicDefteriniSor(b: BaslangicDefteri?): okio.Path? = when (b) {
    null -> null
    is BaslangicDefteri.Bulundu -> b.yol
    is BaslangicDefteri.Bulunamadi -> {
        val (baslik, metin) = kotlinx.coroutines.runBlocking {
            org.jetbrains.compose.resources.getString(Res.string.baslangic_defter_baslik) to
                org.jetbrains.compose.resources.getString(Res.string.baslangic_defter_yok, b.arguman)
        }
        runCatching { javax.swing.JOptionPane.showMessageDialog(null, metin, baslik, javax.swing.JOptionPane.WARNING_MESSAGE) }
        System.err.println(metin)
        null
    }
    is BaslangicDefteri.Belirsiz -> {
        val (baslik, metin) = kotlinx.coroutines.runBlocking {
            org.jetbrains.compose.resources.getString(Res.string.baslangic_defter_baslik) to
                org.jetbrains.compose.resources.getString(Res.string.baslangic_defter_belirsiz, b.klasor)
        }
        val adlar = b.adaylar.map { it.name }.toTypedArray()
        val secim = runCatching {
            javax.swing.JOptionPane.showInputDialog(null, metin, baslik, javax.swing.JOptionPane.QUESTION_MESSAGE, null, adlar, adlar.first())
        }.getOrNull()
        b.adaylar.firstOrNull { it.name == secim }
    }
}

fun main(args: Array<String>) {
    // Alt komut ya da --cli verildiyse pencere açılmaz, komut satırı çalışır (Python main.py gibi)
    com.vktx71.tefsirdefteri.cli.CliGirisi.cliArgumanlari(args.toList())?.let { argv ->
        kotlin.system.exitProcess(com.vktx71.tefsirdefteri.cli.CliGirisi.calistir(argv))
    }
    val baslangic = baslangicDefteri(args)
    // Arayüz, ayar dosyası okunmadan önce bile doğru yerelle açılsın
    System.setProperty("file.encoding", "UTF-8")
    val platform = MasaustuPlatformHizmetleri(uygulamaSurumu()).apply { msixPaketi = WindowsPaketi.msixMi() }
    // Yakalanmayan istisnalar veri klasöründeki hata-gunlugu.txt dosyasına yazılır (Madde 11)
    HataYakalayici.kur(com.vktx71.tefsirdefteri.uygulama.HataGunlugu(FileSystem.SYSTEM, platform.klasorler.veri / com.vktx71.tefsirdefteri.uygulama.HataGunlugu.DOSYA_ADI))
    // İlk açılışta Python sürümünün ayarları, son projeleri ve yerel kaynakları alınır (Madde 8)
    platform.pythondanGocEt()
    val k = UygulamaKapsayici(FileSystem.SYSTEM, platform)
    Locale.setDefault(Locale.forLanguageTag(k.ayarlar.dil.etiket))
    // Bulunamayan ya da belirsiz (birden çok .tdp) başlangıç argümanı kullanıcıya bildirilir
    val acilacak = baslangicDefteriniSor(baslangic)
    // Dosya yöneticisinden açılan dış defter listeye girer; çıktıları da açılabilir
    acilacak?.let(k::disDefterEkle)
    // Kaynaklar kapsayıcının kurucusunda hazırlanır; ikinci hazirla() çağrısı yarış yaratırdı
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
        // Tam ekrandan önceki yerleşim, konum ve boyut (F11 ve Esc aynı makineyi kullanır)
        val tamEkranDurumu = remember { TamEkranDurumu() }
        // Çıkışta AWT tarafında geri konacak durum; LaunchedEffect biçemi geri verdikten sonra uygular
        var donulecek by remember { mutableStateOf<OncekiPencere?>(null) }
        var awtPencere by remember { mutableStateOf<androidx.compose.ui.awt.ComposeWindow?>(null) }
        val kapanisKapsami = rememberCoroutineScope()
        var kapaniyor by remember { mutableStateOf(false) }
        // Çıkışta okuma düzeni gecikmeyi beklemeden yazılır; disk takılırsa çıkış en çok birkaç saniye bekler
        yonlendirici.zorlaCik = { exitApplication() }
        yonlendirici.cikisYap = {
            if (!kapaniyor) {
                kapaniyor = true
                kapanisKapsami.launch {
                    // Son kayıt hatası sessizce yutulmaz: kullanıcıya sorulur (Madde 27)
                    val hatalar = withTimeoutOrNull(KAPANIS_KAYDI_SURESI) {
                        val defterHatalari = runCatching { yonlendirici.kapanisKaydi() }
                            .getOrElse { listOf(it.message ?: it.toString()) }
                        // Son pencere durumu çıkmadan diske yazılır (gecikmeli kayıt beklenmez); pencere kaydı soru gerektirmez
                        pencereKaydi.guncel(pencereDurumu)?.let { yeni ->
                            if (yeni != k.ayarlar.pencere) runCatching { k.ayarlariKaydet(k.ayarlar.copy(pencere = yeni)) }
                        }
                        defterHatalari
                    }.orEmpty()
                    if (hatalar.isEmpty()) exitApplication()
                    else {
                        kapaniyor = false
                        yonlendirici.kapanisHatalari = hatalar
                    }
                }
            }
        }
        fun tamEkranaGec(ac: Boolean) {
            if (ac) {
                val simdiki = OncekiPencere(pencereDurumu.placement, pencereDurumu.position, pencereDurumu.size)
                if (tamEkranDurumu.gir(simdiki)) {
                    // Win32 biçemi tam ekran uygulanmadan önce saklanır
                    awtPencere?.let(WindowsTamEkran::bicemiKaydet)
                    pencereDurumu.placement = WindowPlacement.Fullscreen
                }
            } else {
                val onceki = tamEkranDurumu.cik()
                if (onceki != null) {
                    donulecek = onceki
                    if (onceki.yerlesim == WindowPlacement.Floating) {
                        pencereDurumu.size = onceki.boyut
                        pencereDurumu.position = onceki.konum
                    }
                    pencereDurumu.placement = onceki.yerlesim
                }
            }
            yonlendirici.tamEkran = ac
        }
        yonlendirici.kok = { komut ->
            when (komut) {
                // Defter açıkken F11 tam ekran okuma modudur (Python): menü, ağaç ve çubuklar gizlenir
                Komut.TAM_EKRAN -> {
                    if (yonlendirici.defterAcik) {
                        yonlendirici.okumaModu = !yonlendirici.okumaModu
                        yonlendirici.acikMenu = null
                        tamEkranaGec(yonlendirici.okumaModu)
                    } else {
                        tamEkranaGec(pencereDurumu.placement != WindowPlacement.Fullscreen)
                    }
                    true
                }
                // Esc tam ekran okuma modundan ya da (defter kapalıyken) tam ekrandan çıkar
                Komut.GERI -> if (yonlendirici.okumaModu || yonlendirici.tamEkran) {
                    yonlendirici.okumaModu = false
                    tamEkranaGec(false)
                    true
                } else false
                else -> false
            }
        }
        // Defter kapanınca okuma modu da biter
        LaunchedEffect(yonlendirici.defterAcik) {
            if (!yonlendirici.defterAcik && yonlendirici.okumaModu) {
                yonlendirici.okumaModu = false
                tamEkranaGec(false)
            }
        }
        // Yalnız Alt (başka tuşa basılmadan bırakılırsa) menü çubuğunu açar
        var yalnizAlt by remember { mutableStateOf(false) }
        // Pencere çizimindeki hata kurtarılamaz: günlüğe yazılır, kullanıcıya bildirilir, uygulama kapanır
        @OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.window.LocalWindowExceptionHandlerFactory provides androidx.compose.ui.window.WindowExceptionHandlerFactory {
                androidx.compose.ui.window.WindowExceptionHandler { e ->
                    HataYakalayici.isle(e, kapanacak = true)
                    kotlin.system.exitProcess(1)
                }
            },
        ) {
        Window(
            onCloseRequest = yonlendirici::cikisIste,
            state = pencereDurumu,
            title = yonlendirici.baslik,
            icon = painterResource("tefsir-defteri.png"),
            onPreviewKeyEvent = { e ->
                val altTusu = e.key == Key.AltLeft || e.key == Key.AltRight
                if (e.type == KeyEventType.KeyUp) {
                    if (altTusu && yalnizAlt) {
                        yalnizAlt = false
                        yonlendirici.menuAcKapa()
                        return@Window true
                    }
                    return@Window false
                }
                if (e.type != KeyEventType.KeyDown) return@Window false
                yalnizAlt = altTusu && !e.isCtrlPressed && !e.isShiftPressed
                if (altTusu) return@Window false
                val ctrl = e.isCtrlPressed || e.isMetaPressed
                // Alt+harf: menü erişim tuşu (Alt+Sol/Sağ bölüm gezintisi olarak kalır)
                if (e.isAltPressed && !ctrl && !e.isShiftPressed) {
                    Kisayollar.harf(e.key)?.let { c -> if (yonlendirici.menuHarfi(c)) return@Window true }
                }
                val komut = Kisayollar.coz(e.key, ctrl, e.isShiftPressed, e.isAltPressed)
                    ?: return@Window false
                yonlendirici.calistir(komut)
            },
        ) {
            PencereBaglantilari(platform)
            awtPencere = window
            // Windows'ta F11 tam ekranı başlık çubuğu olmadan bütün ekranı kaplar
            LaunchedEffect(pencereDurumu.placement) {
                val tam = pencereDurumu.placement == WindowPlacement.Fullscreen
                yonlendirici.tamEkran = tam
                // AWT tam ekran geçişini bitirsin; çerçeve ondan sonra kaldırılır
                if (tam) delay(120)
                WindowsTamEkran.uygula(window, tam)
                // Sıra: tam ekran penceresi bırakılır, biçem geri verilir (yukarıda), sonra eski sınırlar/büyütme
                // Tam ekran dışarıdan bittiyse makine de kapanır; sonraki F11 girişi engellenmez
                if (!tam) tamEkranDurumu.cik()?.let { if (donulecek == null) donulecek = it }
                if (!tam) donulecek?.let { PencereYenileme.tamEkrandanDon(window, it); donulecek = null }
                // Biçem değişince çerçeve yeniden boyanır; kenarda eski zemin kalmasın.
                // Çıkışta AWT kenar payları (başlık çubuğu) ancak bir sonraki olay turunda
                // güncellenir; yerleşim iki kez (hemen ve kısa bir beklemeyle) yeniden kurulur
                PencereYenileme.yenile(window)
                if (!tam) {
                    delay(150)
                    PencereYenileme.yenile(window, boyutuDurt = true)
                }
            }
            // Dil değişince menü de yeniden kurulur
            PencereTemasi(k)
            // Menü çubuğu Compose içinde çizilir; tema ve dil değişimini kendiliğinden izler
            MasaustuKoku(k, yonlendirici, acilacak, ustCubuk = { if (!yonlendirici.okumaModu) MenuCubugu(yonlendirici, k) })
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

/** Koyu temada Windows başlık çubuğu da koyulaşır. */
@Composable
private fun FrameWindowScope.PencereTemasi(k: UygulamaKapsayici) {
    val koyu = k.ayarlar.tema.koyuMu()
    val zemin = com.vktx71.tefsirdefteri.ui.tema.markaSemasi(koyu, k.ayarlar.yuksekKontrast).background
    // AWT zemini varsayılan açık gridir; Windows'ta DPI yuvarlamasıyla tam ekranda altta ve sağda
    // 1-2 piksellik şerit olarak görünür. Pencere ve içerik zemini tema zeminine eşitlenir.
    DisposableEffect(window, zemin) {
        PencereZemini.uygula(window, zemin.toArgb())
        onDispose { }
    }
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
