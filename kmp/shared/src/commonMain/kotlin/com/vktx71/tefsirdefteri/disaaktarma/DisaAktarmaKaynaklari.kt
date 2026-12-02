package com.vktx71.tefsirdefteri.disaaktarma

import com.vktx71.tefsirdefteri.kaynaklar.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi

/**
 * Paketle gelen dışa aktarma kaynakları: Amiri yazı tipi (SIL OFL) ve
 * otomatik kapak şablonu. Üreticiler baytları parametre olarak alır;
 * bu yardımcı yalnız uygulama içinden okumak içindir.
 */
object DisaAktarmaKaynaklari {
    /** Yazı tipleri Compose yazı tipi kaynağıdır (okuma ekranı da kullanır); dışa aktarmadaki dosya adı ayrıdır. */
    const val YAZI_TIPI_KLASORU = "font"
    private val KAYNAK_ADLARI = mapOf("Amiri-Regular.ttf" to "amiri_regular.ttf", "Amiri-Bold.ttf" to "amiri_bold.ttf")
    private fun kaynakYolu(ad: String) = "$YAZI_TIPI_KLASORU/${KAYNAK_ADLARI[ad] ?: ad}"
    const val KAPAK_SABLONU = "files/kapak-sablonu.jpg"

    @OptIn(ExperimentalResourceApi::class)
    suspend fun yaziTipleri(): List<YaziTipi> = YaziTipi.KESITLER.map { (ad, agirlik) ->
        YaziTipi(ad, agirlik, Res.readBytes(kaynakYolu(ad)))
    }

    /** Kapak çizimi için normal kesit. */
    @OptIn(ExperimentalResourceApi::class)
    suspend fun kapakYaziTipi(): ByteArray = Res.readBytes(kaynakYolu(YaziTipi.KESITLER.first().first))

    @OptIn(ExperimentalResourceApi::class)
    suspend fun kapakSablonu(): ByteArray? = runCatching { Res.readBytes(KAPAK_SABLONU) }.getOrNull()
}
