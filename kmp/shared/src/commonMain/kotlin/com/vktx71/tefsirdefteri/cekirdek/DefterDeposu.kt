package com.vktx71.tefsirdefteri.cekirdek

import kotlin.time.Clock
import kotlin.uuid.Uuid
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okio.ByteString.Companion.encodeUtf8
import okio.FileSystem
import okio.IOException
import okio.Path
import kotlin.random.Random

/** Diskte açık bir defter: yolu, içeriği ve çakışma denetimi için disk özeti. */
data class DefterDosyasi(
    val yol: Path,
    val defter: Defter,
    val saltOkunur: Boolean = false,
    /** Açılışta ya da son kayıtta diskteki baytların SHA-256 özeti; yedekten açıldıysa null. */
    val diskOzeti: String? = null,
    /** Ana dosya bozuktu, son sağlam yedekten açıldı. */
    val yedektenAcildi: Boolean = false,
) {
    val klasor: Path get() = yol.parent ?: yol
    val disaAktarmaKlasoru: Path get() = klasor / DefterDeposu.DISA_AKTARMA_KLASORU
}

sealed class DefterHatasi(mesaj: String, neden: Throwable? = null) : Exception(mesaj, neden) {
    class Bulunamadi(val yol: Path) : DefterHatasi("Defter bulunamadı: $yol")
    class CokBuyuk(val bayt: Long) : DefterHatasi("Defter dosyası çok büyük: $bayt bayt")
    class Okunamadi(neden: Throwable) : DefterHatasi("Defter okunamadı", neden)
    class KlasorDolu(val yol: Path) : DefterHatasi("Defter klasörü zaten var ve boş değil: $yol")
    /** Dosya açıldıktan sonra başka bir yerden (masaüstü, eşitleme) değişti. */
    class Cakisma(val yol: Path) : DefterHatasi("Defter başka bir yerde değiştirilmiş: $yol")
    /** Daha yeni bir sürümün yazdığı defter kaydedilemez. */
    class SaltOkunur(val yol: Path) : DefterHatasi("Defter daha yeni bir sürümle yazılmış, salt okunur")
    class Yazilamadi(neden: Throwable) : DefterHatasi("Defter kaydedilemedi", neden)
}

/**
 * Defterlerin dosya sistemi katmanı; masaüstündeki Project sınıfının
 * dosya işlemlerinin karşılığı.
 *
 * Klasör düzeni masaüstüyle aynıdır:
 *   <kök>/<güvenli ad>/<güvenli ad>.tdp
 *   <kök>/<güvenli ad>/.tefsir-defteri-projesi  (sahiplik işaretçisi)
 *   <kök>/<güvenli ad>/exports/
 * Yazma atomiktir; bir önceki sağlam sürüm "<ad>.tdp.bak" olarak durur.
 */
class DefterDeposu(
    private val fs: FileSystem,
    val kok: Path,
    private val saat: () -> String = { Clock.System.now().toString() },
) {
    companion object {
        const val ISARETCI = ".tefsir-defteri-projesi"
        const val DISA_AKTARMA_KLASORU = "exports"
        private const val GECICI_EK = ".yaziliyor"
    }

    fun olustur(
        ad: String,
        aciklama: String = "",
        ayetler: List<AyetRef> = emptyList(),
        tefsirler: List<String> = emptyList(),
        gruplama: Gruplama = Gruplama.TEFSIRE_GORE,
        kapakTuru: KapakTuru = KapakTuru.OTOMATIK,
    ): DefterDosyasi {
        val klasorAdi = klasorAdiSec(ad)
        val klasor = kok / klasorAdi
        if (fs.exists(klasor) && (fs.metadataOrNull(klasor)?.isDirectory != true || fs.list(klasor).isNotEmpty())) {
            throw DefterHatasi.KlasorDolu(klasor)
        }
        val tdpAdi = "$klasorAdi.${DefterJson.UZANTI}"
        try {
            fs.createDirectories(klasor / DISA_AKTARMA_KLASORU)
            val isaret = buildJsonObject {
                put("tdp", tdpAdi)
                put("id", Uuid.random().toHexString())
                put("created_at", saat())
            }
            atomikYaz(klasor / ISARETCI, isaret.toString())
        } catch (e: IOException) {
            throw DefterHatasi.Yazilamadi(e)
        }
        val simdi = saat()
        val defter = Defter(
            ad = DefterJson.temizMetin(ad, DefterJson.EN_UZUN_METIN),
            aciklama = DefterJson.temizAciklama(aciklama),
            olusturulma = simdi,
            guncellenme = simdi,
            gruplama = gruplama,
            kapak = KapakAyari(kapakTuru),
        ).ayetEkle(ayetler).tefsirEkle(tefsirler)
        return kaydet(DefterDosyasi(klasor / tdpAdi, defter), defter)
    }

    /**
     * Dışarıdan gelen .tdp içeriğini (Android'de dosya yöneticisinden
     * açılan defter) yeni bir defter klasörüne alır. İçerik önce
     * çözümlenir; bozuksa [DefterHatasi.Okunamadi]. Klasör adı defterin
     * adından üretilir, doluysa "-2", "-3" eklenir. Baytlar olduğu gibi
     * yazılır (bilinmeyen alanlar korunur).
     */
    fun iceAktar(bayt: ByteArray): DefterDosyasi {
        if (bayt.size > DefterJson.EN_BUYUK_DOSYA_BAYT) throw DefterHatasi.CokBuyuk(bayt.size.toLong())
        val okunan = try {
            DefterJson.coz(bayt.decodeToString())
        } catch (e: DefterBicimHatasi) {
            throw DefterHatasi.Okunamadi(e)
        }
        val temel = klasorAdiSec(okunan.defter.ad)
        var klasorAdi = temel
        var n = 2
        while (fs.exists(kok / klasorAdi) && (fs.metadataOrNull(kok / klasorAdi)?.isDirectory != true || fs.list(kok / klasorAdi).isNotEmpty())) {
            klasorAdi = "$temel-$n"
            n++
        }
        val klasor = kok / klasorAdi
        val tdp = klasor / "$klasorAdi.${DefterJson.UZANTI}"
        try {
            fs.createDirectories(klasor / DISA_AKTARMA_KLASORU)
            atomikYaz(klasor / ISARETCI, buildJsonObject {
                put("tdp", tdp.name)
                put("id", Uuid.random().toHexString())
                put("created_at", saat())
            }.toString())
            atomikYaz(tdp, bayt.decodeToString())
        } catch (e: IOException) {
            throw DefterHatasi.Yazilamadi(e)
        }
        return ac(tdp)
    }

    /** Adı Latin harfe çevrilemeyen (Arapça) defterler "defter", "defter-2"... alır. */
    private fun klasorAdiSec(ad: String): String {
        val guvenli = DosyaAdi.guvenli(ad, "")
        if (guvenli.isNotEmpty()) return guvenli
        var n = 1
        while (true) {
            val aday = if (n == 1) "defter" else "defter-$n"
            val yol = kok / aday
            if (!fs.exists(yol) || (fs.metadataOrNull(yol)?.isDirectory == true && fs.list(yol).isEmpty())) return aday
            n++
        }
    }

    fun ac(tdp: Path): DefterDosyasi {
        val meta = fs.metadataOrNull(tdp) ?: throw DefterHatasi.Bulunamadi(tdp)
        val boyut = meta.size ?: 0
        if (boyut > DefterJson.EN_BUYUK_DOSYA_BAYT) throw DefterHatasi.CokBuyuk(boyut)

        val bayt = try {
            fs.read(tdp) { readByteString() }
        } catch (e: IOException) {
            throw DefterHatasi.Okunamadi(e)
        }
        val okunan = try {
            DefterJson.coz(bayt.utf8())
        } catch (e: DefterBicimHatasi) {
            // Yarım kalmış yazma ya da bozuk dosya: son sağlam yedekten aç
            val yedek = yedegiOku(tdp) ?: throw DefterHatasi.Okunamadi(e)
            return DefterDosyasi(tdp, yedek.defter, yedek.saltOkunur, diskOzeti = null, yedektenAcildi = true)
        }
        return DefterDosyasi(tdp, okunan.defter, okunan.saltOkunur, bayt.sha256().hex())
    }

    /**
     * Defteri kaydet ve güncel [DefterDosyasi] döndür.
     *
     * Dosya açıldıktan sonra başka bir yerden değiştirildiyse kayıt
     * yapılmaz ve [DefterHatasi.Cakisma] atılır; [zorla] bu denetimi atlar.
     */
    fun kaydet(dosya: DefterDosyasi, defter: Defter = dosya.defter, zorla: Boolean = false): DefterDosyasi {
        if (dosya.saltOkunur) throw DefterHatasi.SaltOkunur(dosya.yol)
        if (!zorla && cakismaVarMi(dosya)) throw DefterHatasi.Cakisma(dosya.yol)

        // Yalnız okuma durumu (açık sekmeler, düğümler) değiştiyse içerik
        // değişmiş sayılmaz; güncellenme zamanı "belgeler güncel mi"
        // karşılaştırmasında kullanıldığından korunur.
        val yalnizArayuz = dosya.defter.guncellenme.isNotBlank() &&
            defter.copy(arayuzDurumu = ArayuzDurumu(), guncellenme = "") == dosya.defter.copy(arayuzDurumu = ArayuzDurumu(), guncellenme = "")
        val yeni = defter.copy(guncellenme = if (yalnizArayuz) dosya.defter.guncellenme else saat())
        val metin = DefterJson.yaz(yeni)
        try {
            yedekAl(dosya.yol)
            atomikYaz(dosya.yol, metin)
        } catch (e: IOException) {
            throw DefterHatasi.Yazilamadi(e)
        }
        return dosya.copy(defter = yeni, diskOzeti = metin.encodeUtf8().sha256().hex(), yedektenAcildi = false)
    }

    /** Diskteki sağlam sürüm, açılıştaki ya da son kayıttaki sürümden farklı mı. */
    fun cakismaVarMi(dosya: DefterDosyasi): Boolean {
        val ozet = dosya.diskOzeti ?: return false
        // Diskteki dosya bozuk ya da yoksa korunacak sürüm yoktur
        val bayt = saglamBaytlar(dosya.yol) ?: return false
        return bayt.sha256().hex() != ozet
    }

    /** Kök altındaki defter dosyaları (işaretçisi olan klasörlerdeki .tdp). */
    fun listele(): List<Path> {
        if (!fs.exists(kok)) return emptyList()
        return fs.list(kok).filter { fs.metadataOrNull(it)?.isDirectory == true }.mapNotNull { klasor ->
            val tdpler = fs.list(klasor).filter { it.name.endsWith(".${DefterJson.UZANTI}") }
            val isaretli = isaretciTdp(klasor)
            tdpler.firstOrNull { it.name == isaretli } ?: tdpler.firstOrNull()
        }.sortedBy { it.name.lowercase() }
    }

    /** Silmenin sonucu: bütün klasör mü, yalnız defter dosyası mı gitti. */
    enum class SilmeSonucu { KLASOR, DOSYA }

    /**
     * Defter klasörü uygulamanın mı; öyleyse bütün klasör güvenle silinebilir.
     * Python'daki is_owned_project_dir karşılığı:
     * - Kökün doğrudan altındaki klasörde işaretçi var ve işaretçinin
     *   gösterdiği dosya bu defterse sahiplik kesindir.
     * - Aksi halde (dış klasör, eski ya da ilgisiz işaretçi) klasör adı
     *   defter adıyla aynı olmalı ve klasörde yalnız uygulamanın ürettiği
     *   girdiler bulunmalıdır; yabancı tek bir dosya bile klasör silmeyi
     *   engeller.
     * Kök klasör ve kökün üstü hiçbir zaman sahiplenilmez.
     */
    fun klasorSahipliMi(tdp: Path): Boolean {
        val klasor = tdp.parent ?: return false
        val ust = klasor.parent ?: return false
        if (klasor == kok || kok.toString().startsWith("$klasor/") || ust == klasor) return false
        if (fs.metadataOrNull(klasor / ISARETCI)?.symlinkTarget != null) return false
        val isaretli = isaretciTdp(klasor)
        if (ust == kok && isaretli == tdp.name) return true
        if (klasor.name != tdp.name.removeSuffix(".${DefterJson.UZANTI}")) return false
        val izinli = setOf(tdp.name, tdp.name + DefterJson.YEDEK_EKI, ISARETCI, DISA_AKTARMA_KLASORU,
            "auto_cover.png", "custom_cover.png", "custom_cover.jpg", "custom_cover.jpeg")
        val girdiler = try { fs.list(klasor) } catch (_: IOException) { return false }
        return girdiler.all { g ->
            g.name in izinli || g.name.endsWith(GECICI_EK) ||
                com.vktx71.tefsirdefteri.kapak.KapakDosyasi.adGecerliMi(g.name)
        }
    }

    private fun isaretciTdp(klasor: Path): String? =
        runCatching { fs.read(klasor / ISARETCI) { readUtf8() } }.getOrNull()
            ?.let { Regex("\"tdp\"\\s*:\\s*\"([^\"]+)\"").find(it)?.groupValues?.get(1) }

    /**
     * Defteri sil. Defter dosyası bozuk olsa da çalışır (içeriği okunmaz).
     * Klasör uygulamanınsa ([klasorSahipliMi]) bütün klasör, değilse
     * yalnız defter dosyası ve yedeği silinir; kullanıcının başka
     * dosyaları yanlışlıkla gitmez. Dosya yoksa null.
     */
    fun sil(tdp: Path): SilmeSonucu? {
        if (fs.metadataOrNull(tdp)?.isRegularFile != true) return null
        if (klasorSahipliMi(tdp)) {
            fs.deleteRecursively(tdp.parent!!)
            return SilmeSonucu.KLASOR
        }
        fs.delete(tdp)
        fs.delete(yedekYolu(tdp), mustExist = false)
        return SilmeSonucu.DOSYA
    }

    private fun yedekYolu(tdp: Path): Path = tdp.parent!! / (tdp.name + DefterJson.YEDEK_EKI)

    private fun yedegiOku(tdp: Path): OkunanDefter? {
        val bayt = saglamBaytlar(yedekYolu(tdp)) ?: return null
        return runCatching { DefterJson.coz(bayt.utf8()) }.getOrNull()
    }

    /** Boyut ve JSON denetiminden geçen ham içerik; geçmezse null. */
    private fun saglamBaytlar(yol: Path): okio.ByteString? {
        val meta = fs.metadataOrNull(yol) ?: return null
        if (!meta.isRegularFile || (meta.size ?: 0) > DefterJson.EN_BUYUK_DOSYA_BAYT) return null
        val bayt = try { fs.read(yol) { readByteString() } } catch (_: IOException) { return null }
        return try {
            DefterJson.coz(bayt.utf8())
            bayt
        } catch (_: DefterBicimHatasi) {
            null
        }
    }

    /** Bozuk ana dosya sağlam yedeğin üstüne yazılmaz. */
    private fun yedekAl(tdp: Path) {
        val bayt = saglamBaytlar(tdp) ?: return
        try {
            atomikYaz(yedekYolu(tdp), bayt.utf8())
        } catch (_: IOException) {
            // Yedek alınamazsa kaydetme engellenmez
        }
    }

    /**
     * Yazıcıya özgü geçici dosyaya yazar, sonra yerine taşır. Aynı defteri
     * yazan iki iş birbirinin geçici dosyasını değiştiremez; kayıtların
     * sırası yol başına kilitle (bkz. UygulamaKapsayici.defterKaydet) sağlanır.
     */
    private fun atomikYaz(hedef: Path, metin: String) {
        val gecici = hedef.parent!! / "${hedef.name}.${Random.nextLong().toULong().toString(16)}$GECICI_EK"
        try {
            fs.write(gecici) { writeUtf8(metin) }
            fs.atomicMove(gecici, hedef)
        } finally {
            runCatching { fs.delete(gecici, mustExist = false) }
        }
    }
}
