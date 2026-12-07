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
import android.os.Handler
import android.os.Looper
import android.os.LocaleList
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import com.vktx71.tefsirdefteri.disaaktarma.AndroidPdfUretici
import com.vktx71.tefsirdefteri.kapak.AndroidGorselIsleyici
import com.vktx71.tefsirdefteri.kapak.AndroidKapakCizici
import com.vktx71.tefsirdefteri.kapak.KapakBoyutHatasi
import com.vktx71.tefsirdefteri.kapak.KapakDosyasi
import com.vktx71.tefsirdefteri.kapak.KapakUretici
import com.vktx71.tefsirdefteri.kaynak.DepoIceAktarici
import com.vktx71.tefsirdefteri.uygulama.DepolamaYeri
import com.vktx71.tefsirdefteri.uygulama.DilEslesmesi
import com.vktx71.tefsirdefteri.uygulama.DosyaIslemSonucu
import com.vktx71.tefsirdefteri.uygulama.KaynakSecimTuru
import com.vktx71.tefsirdefteri.uygulama.PaylasimDenetimi
import com.vktx71.tefsirdefteri.uygulama.PdfBasici
import com.vktx71.tefsirdefteri.uygulama.PlatformHizmetleri
import com.vktx71.tefsirdefteri.uygulama.UygulamaDili
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import okio.source

/**
 * Android gerçeklemesi. Seçiciler (galeri, klasör, ZIP) ve bildirim izni
 * etkinliğin kayıtlı başlatıcılarıyla açılır ([EtkinlikKoprusu]); sonuçları
 * uygulama ölçeğindeki [sonuclar] bekler. Diğer işler uygulama bağlamıyla
 * yapılır.
 */
class AndroidPlatformHizmetleri(private val uygulama: Application) : PlatformHizmetleri {
    companion object {
        private const val KANAL = "disa-aktarma"
        private const val PAYLASIM_KLASORU = "paylasim"
        private const val PAYLASIM_OMRU_MS = 3L * 24 * 60 * 60 * 1000
        private const val DIL_TERCIHLERI = "android-dil"
        private const val DIL_GOCU = "goc-yapildi"
        private var bildirimNo = 1000
    }

    /** Ekranda bir etkinlik varken dolu; seçiciler bunun üzerinden açılır. */
    var kopru: EtkinlikKoprusu? = null

    /** Seçici ve izin sonuçlarının sahibi; etkinlik yeniden kurulsa da yaşar. */
    val sonuclar = EtkinlikSonuclari()

    private val kapsam = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val anaIs = Handler(Looper.getMainLooper())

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

    /** Sistem dilleri (uygulama dilinden bağımsız, öncelik sırasıyla). */
    override fun sistemDilEtiketleri(): List<String> =
        android.content.res.Resources.getSystem().configuration.locales.etiketler()

    override val pdfBasici: PdfBasici = PdfBasici { hedef, ad, aciklama, ogeler, tema, kapak, yaziTipleri, secenekler, ilerleme ->
        AndroidPdfUretici(uygulama, etkinlik = { kopru?.etkinlik }).uret(File(hedef.toString()), ad, aciklama, ogeler, tema, kapak, yaziTipleri, secenekler, ilerleme)
            .map { it.toOkioPath() }
    }

    override val kapakUretici: KapakUretici =
        KapakUretici(AndroidKapakCizici(File(uygulama.cacheDir, "kapak")), AndroidGorselIsleyici(), FileSystem.SYSTEM)

    // --- Dosya açma ve paylaşma ---

    private class DosyaHatasi(val sonuc: DosyaIslemSonucu) : Exception(sonuc.name)

    /** Paylaşıma hazır dosya: sağlayıcının doğrudan gördüğü klasörde değilse önce kopyalanır. */
    private class PaylasimHedefi(val dosya: File, val kopyaGerekir: Boolean, val ad: String, val mime: String)

    private val yetki get() = "${uygulama.packageName}.dosyalar"

    private fun kanonik(f: File): File? = runCatching { f.canonicalFile }.getOrNull()

    /** dosya_yollari.xml'in doğrudan açtığı çıktı klasörleri. */
    private fun dogrudanKokler(): List<Path> =
        PaylasimDenetimi.izinliKokler(listOfNotNull(uygulama.getExternalFilesDir(null), uygulama.filesDir).mapNotNull { kanonik(it)?.toOkioPath() })

    private fun mime(ad: String): String = when (ad.substringAfterLast('.').lowercase()) {
        "epub" -> "application/epub+zip"
        "pdf" -> "application/pdf"
        "html", "htm" -> "text/html"
        else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ad.substringAfterLast('.').lowercase()) ?: "application/octet-stream"
    }

    /**
     * Kanonik yol, depolama köklerinin çıktı klasörü altında normal ve
     * okunabilir bir dosya olmalı; değilse [DosyaHatasi].
     */
    private fun paylasimHedefi(yol: Path): PaylasimHedefi {
        val dosya = kanonik(File(yol.toString())) ?: throw DosyaHatasi(DosyaIslemSonucu.DOSYA_YOK)
        if (!dosya.isFile || !dosya.canRead()) throw DosyaHatasi(DosyaIslemSonucu.DOSYA_YOK)
        val kp = dosya.toOkioPath()
        val izinli = PaylasimDenetimi.izinliKokler(depolamaKokleri().values.mapNotNull { kanonik(File(it.toString()))?.toOkioPath() })
        PaylasimDenetimi.izinliKok(kp, izinli) ?: throw DosyaHatasi(DosyaIslemSonucu.IZIN_YOK)
        val dogrudan = PaylasimDenetimi.izinliKok(kp, dogrudanKokler()) != null
        return PaylasimHedefi(dosya, kopyaGerekir = !dogrudan, ad = dosya.name, mime = mime(dosya.name))
    }

    /**
     * Hafıza kartındaki çıktı, sağlayıcıya açık dar paylaşım klasörüne
     * kopyalanır. Eski kopyalar birkaç gün sonra silinir (bildirimdeki
     * düğmeler o süre çalışsın).
     */
    private fun paylasimKopyasi(kaynak: File): File {
        val kok = File(uygulama.cacheDir, PAYLASIM_KLASORU)
        val simdi = System.currentTimeMillis()
        kok.listFiles()?.forEach { if (simdi - it.lastModified() > PAYLASIM_OMRU_MS) it.deleteRecursively() }
        val klasor = File(kok, UUID.randomUUID().toString())
        if (!klasor.mkdirs()) throw IOException("Paylaşım klasörü oluşturulamadı")
        val hedef = File(klasor, kaynak.name)
        try {
            kaynak.inputStream().use { g -> hedef.outputStream().use { g.copyTo(it) } }
        } catch (e: IOException) {
            klasor.deleteRecursively()
            throw DosyaHatasi(DosyaIslemSonucu.DOSYA_YOK)
        }
        return hedef
    }

    /** Engelleyici: kopya gerekiyorsa çağıran iş parçacığında kopyalar. */
    private fun uri(h: PaylasimHedefi): Uri = try {
        FileProvider.getUriForFile(uygulama, yetki, if (h.kopyaGerekir) paylasimKopyasi(h.dosya) else h.dosya)
    } catch (_: IllegalArgumentException) {
        throw DosyaHatasi(DosyaIslemSonucu.IZIN_YOK)
    }

    private fun acmaNiyeti(h: PaylasimHedefi, u: Uri): Intent {
        val niyet = Intent(Intent.ACTION_VIEW).setDataAndType(u, h.mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        niyet.clipData = ClipData.newRawUri(h.ad, u)
        return Intent.createChooser(niyet, metinBaglami().getString(R.string.birlikte_ac)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    private fun paylasmaNiyeti(hedefler: List<PaylasimHedefi>, urler: List<Uri>): Intent {
        val niyet = if (urler.size == 1) {
            Intent(Intent.ACTION_SEND).setType(hedefler.first().mime).putExtra(Intent.EXTRA_STREAM, urler.first())
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).setType("*/*").putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(urler))
        }
        niyet.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        niyet.clipData = ClipData.newRawUri(hedefler.first().ad, urler.first()).apply { urler.drop(1).forEach { addItem(ClipData.Item(it)) } }
        return Intent.createChooser(niyet, metinBaglami().getString(R.string.paylas_secici)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    /** Uri oluşturma ve başlatma aynı hata sınırında; her hata duyurulur. */
    private fun baslat(niyet: () -> Intent): DosyaIslemSonucu = try {
        val n = niyet()
        val etkinlik = kopru?.etkinlik
        if (etkinlik != null) etkinlik.startActivity(n) else uygulama.startActivity(n.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        DosyaIslemSonucu.TAMAM
    } catch (e: DosyaHatasi) {
        duyur(e.sonuc)
    } catch (_: ActivityNotFoundException) {
        duyur(DosyaIslemSonucu.UYGULAMA_YOK)
    } catch (_: SecurityException) {
        duyur(DosyaIslemSonucu.IZIN_YOK)
    } catch (_: Exception) {
        duyur(DosyaIslemSonucu.HATA)
    }

    /**
     * Hedefleri doğrular. Hepsi sağlayıcıya doğrudan açıksa hemen başlatır;
     * hafıza kartından kopya gerekiyorsa kopyalama arka planda yapılır,
     * sonuç (başarısızlık dahil) o zaman duyurulur ve [DosyaIslemSonucu.TAMAM]
     * döner.
     */
    private fun isle(yollar: List<Path>, niyet: (List<PaylasimHedefi>, List<Uri>) -> Intent): DosyaIslemSonucu {
        if (yollar.isEmpty()) return duyur(DosyaIslemSonucu.DOSYA_YOK)
        val hedefler = try {
            yollar.map(::paylasimHedefi)
        } catch (e: DosyaHatasi) {
            return duyur(e.sonuc)
        } catch (_: Exception) {
            return duyur(DosyaIslemSonucu.HATA)
        }
        if (hedefler.none { it.kopyaGerekir }) return baslat { niyet(hedefler, hedefler.map(::uri)) }
        kapsam.launch {
            val urler = try {
                withContext(Dispatchers.IO) { hedefler.map(::uri) }
            } catch (e: DosyaHatasi) {
                duyur(e.sonuc); return@launch
            } catch (_: Exception) {
                duyur(DosyaIslemSonucu.HATA); return@launch
            }
            baslat { niyet(hedefler, urler) }
        }
        return DosyaIslemSonucu.TAMAM
    }

    override fun dosyayiAc(yol: Path): DosyaIslemSonucu = isle(listOf(yol)) { h, u -> acmaNiyeti(h.single(), u.single()) }

    override fun paylas(yollar: List<Path>): DosyaIslemSonucu = isle(yollar, ::paylasmaNiyeti)

    /** Etkinliğin bağlamı (API 33 öncesinde seçili dil onda); yoksa uygulama. */
    private fun metinBaglami(): Context = kopru?.etkinlik ?: uygulama

    /**
     * Hatayı kısa bildirimle duyurur; TalkBack Toast metnini okur.
     * Hangi ekrandan çağrılırsa çağrılsın (bildirim dahil) aynı yol.
     */
    private fun duyur(sonuc: DosyaIslemSonucu): DosyaIslemSonucu {
        val metin = when (sonuc) {
            DosyaIslemSonucu.TAMAM -> return sonuc
            DosyaIslemSonucu.DOSYA_YOK -> R.string.dosya_yok
            DosyaIslemSonucu.IZIN_YOK -> R.string.dosya_izin_yok
            DosyaIslemSonucu.UYGULAMA_YOK -> R.string.dosya_uygulama_yok
            DosyaIslemSonucu.HATA -> R.string.dosya_hatasi
        }
        anaIs.post { Toast.makeText(metinBaglami(), metinBaglami().getString(metin), Toast.LENGTH_LONG).show() }
        return sonuc
    }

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
        val uygulamayiAc = PendingIntent.getActivity(
            uygulama, no * 2 + 100000,
            Intent(uygulama, AnaEtkinlik::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), bayrak,
        )
        val kurucu = Notification.Builder(uygulama, KANAL)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle(baslik)
            .setContentText(metin)
            .setContentIntent(uygulamayiAc)
            .setAutoCancel(true)
        // Arka plan iş parçacığında çağrılır; karttaki dosya burada kopyalanabilir.
        // Doğrulanamayan dosya için Aç ve Paylaş düğmeleri eklenmez.
        runCatching {
            val hedefler = yollar.map(::paylasimHedefi)
            val urler = hedefler.map(::uri)
            val ac = PendingIntent.getActivity(uygulama, no * 2, acmaNiyeti(hedefler.first(), urler.first()), bayrak)
            val paylas = PendingIntent.getActivity(uygulama, no * 2 + 1, paylasmaNiyeti(hedefler, urler), bayrak)
            kurucu.addAction(Notification.Action.Builder(null, uygulama.getString(R.string.bildirim_ac), ac).build())
            kurucu.addAction(Notification.Action.Builder(null, uygulama.getString(R.string.bildirim_paylas), paylas).build())
        }
        yonetici.notify(no, kurucu.build())
    }

    override suspend fun bildirimIzniIste() {
        if (Build.VERSION.SDK_INT < 33) return
        if (uygulama.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        // Yanıt beklenmez: üretim izin penceresini beklemeden sürer; eşzamanlı istekler birleşir
        withContext(Dispatchers.Main.immediate) {
            val k = kopru ?: return@withContext
            sonuclar.izin.katil { k.izinBaslat(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }

    // --- Seçiciler ---

    /**
     * Seçiciyi açar ve sonucunu bekler. Başka bir seçici açıksa ya da
     * ekranda etkinlik yoksa null. Sonuç uygulama ölçeğinde beklendiği
     * için etkinlik arada yeniden kurulsa da kaybolmaz.
     */
    private suspend fun seciciAc(tur: String): Uri? = withContext(Dispatchers.Main.immediate) {
        val k = kopru ?: return@withContext null
        val istek = sonuclar.seciciler.ac(tur) ?: return@withContext null
        try {
            k.seciciBaslat(tur)
        } catch (e: ActivityNotFoundException) {
            sonuclar.seciciler.kapat(istek.kimlik)
            throw IOException("Seçici açılamadı", e)
        }
        istek.bekle()
    }

    override suspend fun gorselSec(): ByteArray? {
        val u = seciciAc(EtkinlikSonuclari.GORSEL) ?: return null
        return withContext(Dispatchers.IO) {
            val akis = uygulama.contentResolver.openInputStream(u) ?: throw IOException("Görsel açılamadı")
            akis.use { it.sinirliOku(KapakDosyasi.EN_BUYUK_BAYT) }
        }
    }

    override suspend fun kaynakDeposuSec(tur: KaynakSecimTuru, hedefKlasor: Path): Path? {
        val secici = when (tur) {
            KaynakSecimTuru.KLASOR -> EtkinlikSonuclari.KLASOR
            KaynakSecimTuru.ZIP -> EtkinlikSonuclari.ZIP
        }
        val u = seciciAc(secici) ?: return null
        return withContext(Dispatchers.IO) {
            val is_: Job = coroutineContext.job
            DepoIceAktarici(FileSystem.SYSTEM, hedefKlasor, denetle = { is_.ensureActive() }).aktar { oturum ->
                when (tur) {
                    KaynakSecimTuru.KLASOR -> agaciKopyala(oturum, u, DocumentsContract.getTreeDocumentId(u), emptyList())
                    KaynakSecimTuru.ZIP -> zipAc(oturum, u)
                }
            }
        }
    }

    /** Belge ağacını sınırlı oturuma kopyalar; derinlik sınırı özyinelemeyi de keser. */
    private fun agaciKopyala(o: DepoIceAktarici.Oturum, agac: Uri, belge: String, ust: List<String>) {
        val cocuklar = DocumentsContract.buildChildDocumentsUriUsingTree(agac, belge)
        val sutunlar = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        uygulama.contentResolver.query(cocuklar, sutunlar, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val kimlik = c.getString(0) ?: continue
                val ad = c.getString(1) ?: continue
                val yol = ust + ad
                if (c.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR) {
                    o.klasor(yol)
                    agaciKopyala(o, agac, kimlik, yol)
                } else {
                    val akis = uygulama.contentResolver.openInputStream(DocumentsContract.buildDocumentUriUsingTree(agac, kimlik))
                        ?: throw IOException("Dosya okunamadı: ${yol.joinToString("/")}")
                    akis.use { o.dosya(yol, it.source()) }
                }
            }
        } ?: throw IOException("Klasör okunamadı")
    }

    private fun zipAc(o: DepoIceAktarici.Oturum, zip: Uri) {
        val akis = uygulama.contentResolver.openInputStream(zip) ?: throw IOException("ZIP dosyası açılamadı")
        ZipInputStream(akis.buffered()).use { z ->
            // Kaynak kapatılmaz: ZIP akışı girdiden girdiye sürer
            val kaynak = z.source()
            while (true) {
                val girdi = z.nextEntry ?: break
                val parcalar = DepoIceAktarici.parcalara(girdi.name)
                if (parcalar.isEmpty()) continue
                if (girdi.isDirectory) o.klasor(parcalar) else o.dosya(parcalar, kaynak)
            }
        }
    }

    // --- Dil ---

    private fun LocaleList.etiketler(): List<String> = (0 until size()).map { get(it).toLanguageTag() }

    /** API 33+: Android'in uygulamaya özel dil ayarından uygulama dili. */
    private fun androidDili(): UygulamaDili? {
        if (Build.VERSION.SDK_INT < 33) return null
        val lm = uygulama.getSystemService(LocaleManager::class.java) ?: return null
        return DilEslesmesi.androidDili(lm.applicationLocales.etiketler(), lm.systemLocales.etiketler())
    }

    override fun diliUygula(dil: UygulamaDili) {
        if (Build.VERSION.SDK_INT >= 33) {
            // Elle seçilen dil sabitlenir; uygulamaya özel dil zaten buysa dokunulmaz
            val lm = uygulama.getSystemService(LocaleManager::class.java)
            if (!lm.applicationLocales.isEmpty && androidDili() == dil) return
            lm.applicationLocales = LocaleList.forLanguageTags(dil.etiket)
        } else {
            Locale.setDefault(Locale.forLanguageTag(dil.etiket))
            kopru?.etkinlik?.recreate()
        }
    }

    override fun sistemDiliniUygula(dil: UygulamaDili) {
        if (Build.VERSION.SDK_INT >= 33) {
            // Uygulamaya özel dil temizlenir: Android sistem dilini izler
            val lm = uygulama.getSystemService(LocaleManager::class.java)
            if (!lm.applicationLocales.isEmpty) lm.applicationLocales = LocaleList.getEmptyLocaleList()
        } else {
            diliUygula(dil)
        }
    }

    /**
     * API 33 ve üstünde Android'in uygulama dili tek doğruluk kaynağıdır:
     * ayar dosyasındaki dil ona uydurulur. Önceki sürümlerde uygulama
     * içinden seçilmiş dil bir kez Android'e taşınır; ilk kurulumda
     * sistem dili izlenir. API 33 öncesinde saklanan seçim geçerlidir.
     */
    fun diliEsitle(k: UygulamaKapsayici) {
        if (Build.VERSION.SDK_INT < 33) return
        val lm = uygulama.getSystemService(LocaleManager::class.java) ?: return
        val tercih = uygulama.getSharedPreferences(DIL_TERCIHLERI, Context.MODE_PRIVATE)
        if (!tercih.getBoolean(DIL_GOCU, false)) {
            tercih.edit().putBoolean(DIL_GOCU, true).apply()
            val ayarVar = File(ayarKlasoru.toString(), "ayarlar.json").isFile
            if (ayarVar && lm.applicationLocales.isEmpty && androidDili() != k.ayarlar.dil) {
                // Etkinlik yeni dille yeniden kurulur; eşitleme orada tamamlanır
                lm.applicationLocales = LocaleList.forLanguageTags(k.ayarlar.dil.etiket)
                return
            }
        }
        val dil = androidDili() ?: return
        // Uygulamaya özel dil boşsa Android sistem dilini izliyordur: "Sistem dili" seçili görünür
        val sistemden = lm.applicationLocales.isEmpty
        k.platformDiliniEsitle(dil, sistemden)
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
private fun java.io.InputStream.sinirliOku(sinir: Long): ByteArray {
    val cikti = java.io.ByteArrayOutputStream()
    val tampon = ByteArray(64 * 1024)
    var toplam = 0L
    while (true) {
        val n = read(tampon)
        if (n < 0) break
        toplam += n
        if (toplam > sinir) throw KapakBoyutHatasi(sinir)
        cikti.write(tampon, 0, n)
    }
    return cikti.toByteArray()
}
