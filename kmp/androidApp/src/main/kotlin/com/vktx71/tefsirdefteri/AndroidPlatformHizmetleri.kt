package com.vktx71.tefsirdefteri

import android.Manifest
import android.app.Activity
import android.app.Application
import android.app.LocaleManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.LocaleList
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.vktx71.tefsirdefteri.disaaktarma.AndroidPdfUretici
import com.vktx71.tefsirdefteri.kapak.AndroidGorselIsleyici
import com.vktx71.tefsirdefteri.kapak.AndroidKapakCizici
import com.vktx71.tefsirdefteri.kapak.KapakUretici
import com.vktx71.tefsirdefteri.kaynak.YerelKaynaklar
import com.vktx71.tefsirdefteri.uygulama.DepolamaYeri
import com.vktx71.tefsirdefteri.uygulama.KaynakSecimTuru
import com.vktx71.tefsirdefteri.uygulama.PdfBasici
import com.vktx71.tefsirdefteri.uygulama.PlatformHizmetleri
import com.vktx71.tefsirdefteri.uygulama.UygulamaDili
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import okio.Path.Companion.toPath

/**
 * Android gerçeklemesi. Seçiciler (galeri, klasör, ZIP) ve bildirim izni
 * etkinliğin kayıtlı başlatıcılarıyla yürür ([EtkinlikKoprusu]); diğer
 * işler uygulama bağlamıyla yapılır.
 */
class AndroidPlatformHizmetleri(private val uygulama: Application) : PlatformHizmetleri {
    companion object {
        private const val KANAL = "disa-aktarma"
        private const val EN_BUYUK_GORSEL = 25L * 1024 * 1024
        private var bildirimNo = 1000
    }

    /** Ekranda bir etkinlik varken dolu; seçiciler bunun üzerinden açılır. */
    var kopru: EtkinlikKoprusu? = null

    private var baslamisEtkinlik = 0

    init {
        uygulama.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(a: Activity) { baslamisEtkinlik++ }
            override fun onActivityStopped(a: Activity) { baslamisEtkinlik = (baslamisEtkinlik - 1).coerceAtLeast(0) }
            override fun onActivityCreated(a: Activity, b: Bundle?) = Unit
            override fun onActivityResumed(a: Activity) = Unit
            override fun onActivityPaused(a: Activity) = Unit
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) = Unit
            override fun onActivityDestroyed(a: Activity) = Unit
        })
    }

    override val surum: String = BuildConfig.VERSION_NAME
    override val ayarKlasoru: Path = File(uygulama.filesDir, "ayarlar").toOkioPath()
    override val onbellekKlasoru: Path = File(uygulama.noBackupFilesDir, "onbellek").toOkioPath()
    override val yerelKaynakKlasoru: Path = File(uygulama.filesDir, "yerel-kaynaklar").toOkioPath()
    override val onPlanda: Boolean get() = baslamisEtkinlik > 0

    /**
     * Telefon hafızası birincil dış uygulama klasörüdür (yoksa iç klasör);
     * hafıza kartı çıkarılabilir ve takılı ikincil klasördür. İkisi de
     * uygulamaya özeldir, izin istemez.
     */
    override fun depolamaKokleri(): Map<DepolamaYeri, Path> {
        val dislar = uygulama.getExternalFilesDirs(null).toList()
        val telefon = dislar.firstOrNull()?.takeIf { Environment.getExternalStorageState(it) == Environment.MEDIA_MOUNTED }
            ?: uygulama.filesDir
        val kart = dislar.drop(1).firstOrNull { f ->
            f != null && runCatching {
                Environment.isExternalStorageRemovable(f) && Environment.getExternalStorageState(f) == Environment.MEDIA_MOUNTED
            }.getOrDefault(false)
        }
        return buildMap {
            put(DepolamaYeri.TELEFON, telefon.toOkioPath())
            if (kart != null) put(DepolamaYeri.HAFIZA_KARTI, kart.toOkioPath())
        }
    }

    override val pdfBasici: PdfBasici = PdfBasici { hedef, ad, aciklama, ogeler, tema, kapak, yaziTipleri, secenekler, ilerleme ->
        AndroidPdfUretici(uygulama, etkinlik = { kopru?.etkinlik }).uret(File(hedef.toString()), ad, aciklama, ogeler, tema, kapak, yaziTipleri, secenekler, ilerleme)
            .map { it.toOkioPath() }
    }

    override val kapakUretici: KapakUretici =
        KapakUretici(AndroidKapakCizici(File(uygulama.cacheDir, "kapak")), AndroidGorselIsleyici(), FileSystem.SYSTEM)

    // --- Dosya açma ve paylaşma ---

    private fun uri(yol: Path): Uri = FileProvider.getUriForFile(uygulama, "${uygulama.packageName}.dosyalar", File(yol.toString()))

    private fun mime(yol: Path): String = when (yol.name.substringAfterLast('.').lowercase()) {
        "epub" -> "application/epub+zip"
        "pdf" -> "application/pdf"
        "html", "htm" -> "text/html"
        else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(yol.name.substringAfterLast('.')) ?: "application/octet-stream"
    }

    private fun acmaNiyeti(yol: Path): Intent {
        val u = uri(yol)
        val niyet = Intent(Intent.ACTION_VIEW).setDataAndType(u, mime(yol)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        niyet.clipData = ClipData.newRawUri(yol.name, u)
        return Intent.createChooser(niyet, uygulama.getString(R.string.birlikte_ac)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    private fun paylasmaNiyeti(yollar: List<Path>): Intent {
        val urler = yollar.map(::uri)
        val niyet = if (urler.size == 1) {
            Intent(Intent.ACTION_SEND).setType(mime(yollar.first())).putExtra(Intent.EXTRA_STREAM, urler.first())
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).setType("*/*").putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(urler))
        }
        niyet.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        niyet.clipData = ClipData.newRawUri(yollar.first().name, urler.first()).apply { urler.drop(1).forEach { addItem(ClipData.Item(it)) } }
        return Intent.createChooser(niyet, uygulama.getString(R.string.paylas_secici)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    private fun baslat(niyet: Intent): Boolean = try {
        val etkinlik = kopru?.etkinlik
        if (etkinlik != null) etkinlik.startActivity(niyet) else uygulama.startActivity(niyet.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }

    override fun dosyayiAc(yol: Path): Boolean = baslat(acmaNiyeti(yol))

    override fun paylas(yollar: List<Path>): Boolean = yollar.isNotEmpty() && baslat(paylasmaNiyeti(yollar))

    // --- Bildirim ---

    override fun uretimBildirimi(baslik: String, metin: String, yollar: List<Path>) {
        if (yollar.isEmpty()) return
        if (Build.VERSION.SDK_INT >= 33 &&
            uygulama.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val yonetici = uygulama.getSystemService(NotificationManager::class.java)
        yonetici.createNotificationChannel(
            NotificationChannel(KANAL, uygulama.getString(R.string.bildirim_kanali), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val no = bildirimNo++
        val bayrak = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val ac = PendingIntent.getActivity(uygulama, no * 2, acmaNiyeti(yollar.first()), bayrak)
        val paylas = PendingIntent.getActivity(uygulama, no * 2 + 1, paylasmaNiyeti(yollar), bayrak)
        val uygulamayiAc = PendingIntent.getActivity(
            uygulama, no * 2 + 100000,
            Intent(uygulama, AnaEtkinlik::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), bayrak,
        )
        val bildirim = Notification.Builder(uygulama, KANAL)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle(baslik)
            .setContentText(metin)
            .setContentIntent(uygulamayiAc)
            .setAutoCancel(true)
            .addAction(Notification.Action.Builder(null, uygulama.getString(R.string.bildirim_ac), ac).build())
            .addAction(Notification.Action.Builder(null, uygulama.getString(R.string.bildirim_paylas), paylas).build())
            .build()
        yonetici.notify(no, bildirim)
    }

    override suspend fun bildirimIzniIste() {
        if (Build.VERSION.SDK_INT < 33) return
        if (uygulama.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        kopru?.izinIste(Manifest.permission.POST_NOTIFICATIONS)
    }

    // --- Seçiciler ---

    override suspend fun gorselSec(): ByteArray? {
        val u = kopru?.gorselSec() ?: return null
        return withContext(Dispatchers.IO) {
            uygulama.contentResolver.openInputStream(u)?.use { girdi ->
                val bayt = girdi.readNBytesSinirli(EN_BUYUK_GORSEL)
                bayt
            }
        }
    }

    override suspend fun kaynakDeposuSec(tur: KaynakSecimTuru, hedefKlasor: Path): Path? {
        val k = kopru ?: return null
        val hedef = File(hedefKlasor.toString())
        return when (tur) {
            KaynakSecimTuru.KLASOR -> {
                val agac = k.klasorSec() ?: return null
                withContext(Dispatchers.IO) {
                    hedef.mkdirs()
                    agaciKopyala(agac, DocumentsContract.getTreeDocumentId(agac), hedef)
                    depoKokunuBul(hedef)
                }
            }
            KaynakSecimTuru.ZIP -> {
                val zip = k.zipSec() ?: return null
                withContext(Dispatchers.IO) {
                    hedef.mkdirs()
                    zipAc(zip, hedef)
                    depoKokunuBul(hedef)
                }
            }
        }
    }

    /** Dosya adı yol ayıracı ya da üst klasör içeremez. */
    private fun guvenliAd(ad: String?): String? = ad?.takeIf { it.isNotBlank() && it != "." && it != ".." && '/' !in it && '\\' !in it && '\u0000' !in it }

    private fun agaciKopyala(agac: Uri, belge: String, hedef: File) {
        val cocuklar = DocumentsContract.buildChildDocumentsUriUsingTree(agac, belge)
        val sutunlar = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        uygulama.contentResolver.query(cocuklar, sutunlar, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val kimlik = c.getString(0)
                val ad = guvenliAd(c.getString(1)) ?: continue
                val dosya = File(hedef, ad)
                if (c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR) {
                    dosya.mkdirs()
                    agaciKopyala(agac, kimlik, dosya)
                } else {
                    uygulama.contentResolver.openInputStream(DocumentsContract.buildDocumentUriUsingTree(agac, kimlik))?.use { g ->
                        dosya.outputStream().use { g.copyTo(it) }
                    }
                }
            }
        } ?: throw IOException("Klasör okunamadı")
    }

    private fun zipAc(zip: Uri, hedef: File) {
        val kok = hedef.canonicalFile
        val akis = uygulama.contentResolver.openInputStream(zip) ?: throw IOException("ZIP dosyası açılamadı")
        ZipInputStream(akis.buffered()).use { z ->
            while (true) {
                val girdi = z.nextEntry ?: break
                val dosya = File(kok, girdi.name).canonicalFile
                // Zip kayması: kök dışına yazan girdi reddedilir
                if (!dosya.path.startsWith(kok.path + File.separator)) throw IOException("ZIP içinde geçersiz yol: ${girdi.name}")
                if (girdi.isDirectory) dosya.mkdirs() else {
                    dosya.parentFile?.mkdirs()
                    dosya.outputStream().use { z.copyTo(it) }
                }
            }
        }
    }

    /** Künye dosyasını taşıyan klasör: kopyanın kökü ya da iki kata kadar altı. */
    private fun depoKokunuBul(hedef: File): Path {
        val bulunan = hedef.walkTopDown().maxDepth(3).firstOrNull { it.isFile && it.name == YerelKaynaklar.KUNYE_DOSYASI }
            ?: throw IOException("Seçilen yerde ${YerelKaynaklar.KUNYE_DOSYASI} bulunamadı")
        return bulunan.parentFile!!.path.toPath()
    }

    // --- Dil ---

    override fun diliUygula(dil: UygulamaDili) {
        if (Build.VERSION.SDK_INT >= 33) {
            uygulama.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(dil.etiket)
        } else {
            Locale.setDefault(Locale.forLanguageTag(dil.etiket))
            kopru?.etkinlik?.recreate()
        }
    }

    /** API 33 öncesinde etkinliğin bağlamına seçili dili uygular. */
    fun dilliBaglam(taban: Context, dil: UygulamaDili): Context {
        if (Build.VERSION.SDK_INT >= 33) return taban
        val yerel = Locale.forLanguageTag(dil.etiket)
        Locale.setDefault(yerel)
        val ayar = android.content.res.Configuration(taban.resources.configuration)
        ayar.setLocale(yerel)
        return taban.createConfigurationContext(ayar)
    }
}

/** Sınırlı okuma: çok büyük görsel belleği doldurmasın. */
private fun java.io.InputStream.readNBytesSinirli(sinir: Long): ByteArray {
    val cikti = java.io.ByteArrayOutputStream()
    val tampon = ByteArray(64 * 1024)
    var toplam = 0L
    while (true) {
        val n = read(tampon)
        if (n < 0) break
        toplam += n
        if (toplam > sinir) throw IOException("Görsel çok büyük")
        cikti.write(tampon, 0, n)
    }
    return cikti.toByteArray()
}
