package com.vktx71.tefsirdefteri.uygulama

import okio.Path
import okio.Path.Companion.toPath

/**
 * Açılacak ya da paylaşılacak dosyanın uygulamanın çıktı klasörlerinde
 * olduğunu doğrular. Yollar platformda kanonik hale getirilmiş olmalıdır
 * (sembolik bağlantı ve ".." çözülmüş); karşılaştırma yol parçalarıyla
 * yapılır, böylece "/a/Defterler-x" gibi önek benzerleri geçmez.
 */
object PaylasimDenetimi {
    /** Depolama köklerinden paylaşıma açık klasörler: her kökün defter klasörü. */
    fun izinliKokler(depolamaKokleri: Collection<Path>): List<Path> =
        depolamaKokleri.map { it / UygulamaKapsayici.DEFTER_KLASORU }

    /** [yol], [kok]ün kesin olarak altında mı (kökün kendisi sayılmaz). */
    fun altindaMi(yol: Path, kok: Path): Boolean {
        if (yol.root != kok.root) return false
        val y = yol.normalized().segments
        val k = kok.normalized().segments
        if (".." in y || ".." in k) return false
        return y.size > k.size && y.subList(0, k.size) == k
    }

    /** [yol] izinli köklerden hangisinin altındaysa o kök; hiçbiri değilse null. */
    fun izinliKok(yol: Path, kokler: Collection<Path>): Path? = kokler.firstOrNull { altindaMi(yol, it) }
}

/**
 * Ayarlar'da elle yazılan klasör yolu (Carbon O-5): baştaki "~" ev
 * klasörüne genişletilir, yol normalleştirilir. Göreli yol çalışma
 * klasörüne göre değişik yerlere çözüleceği için kabul edilmez (null).
 */
fun elleYazilanYol(metin: String, ev: String?): Path? {
    val t = metin.trim().trim('"')
    if (t.isEmpty()) return null
    val genis = when {
        ev != null && t == "~" -> ev
        ev != null && (t.startsWith("~/") || t.startsWith("~\\")) -> ev.trimEnd('/', '\\') + t.substring(1)
        else -> t
    }
    val yol = genis.toPath(normalize = true)
    return yol.takeIf { it.isAbsolute }
}
