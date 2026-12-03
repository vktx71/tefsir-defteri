package com.vktx71.tefsirdefteri.uygulama

import com.vktx71.tefsirdefteri.kapak.KapakUretici
import okio.Path
import okio.Path.Companion.toPath

/** Testler için dosya sistemi dışında hiçbir şey yapmayan platform. */
class SahtePlatform(
    var kokler: Map<DepolamaYeri, Path> = mapOf(DepolamaYeri.TELEFON to "/telefon".toPath(), DepolamaYeri.HAFIZA_KARTI to "/kart".toPath()),
) : PlatformHizmetleri {
    override val surum = "test"
    override val ayarKlasoru = "/uygulama/ayar".toPath()
    override val onbellekKlasoru = "/uygulama/onbellek".toPath()
    override val yerelKaynakKlasoru = "/uygulama/yerel".toPath()
    override fun depolamaKokleri() = kokler
    override val pdfBasici: PdfBasici? = null
    override val kapakUretici: KapakUretici? = null
    override val onPlanda = true
    var uygulananDil: UygulamaDili? = null
    override fun dosyayiAc(yol: Path) = DosyaIslemSonucu.TAMAM
    override fun paylas(yollar: List<Path>) = DosyaIslemSonucu.TAMAM
    override fun uretimBildirimi(baslik: String, metin: String, yollar: List<Path>) {}
    override suspend fun bildirimIzniIste() {}
    override suspend fun gorselSec(): ByteArray? = null
    override suspend fun kaynakDeposuSec(tur: KaynakSecimTuru, hedefKlasor: Path): Path? = null
    override fun diliUygula(dil: UygulamaDili) { uygulananDil = dil }
}
