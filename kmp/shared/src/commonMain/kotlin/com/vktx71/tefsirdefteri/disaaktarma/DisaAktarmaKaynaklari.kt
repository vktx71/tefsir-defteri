package com.vktx71.tefsirdefteri.disaaktarma

import com.vktx71.tefsirdefteri.kaynaklar.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi

/**
 * Paketle gelen dışa aktarma kaynakları: Amiri yazı tipi (SIL OFL) ve
 * otomatik kapak şablonu. Üreticiler baytları parametre olarak alır;
 * bu yardımcı yalnız uygulama içinden okumak içindir.
 */
object DisaAktarmaKaynaklari {
    const val YAZI_TIPI_KLASORU = "files/yazitipleri"
    const val KAPAK_SABLONU = "files/kapak-sablonu.jpg"

    @OptIn(ExperimentalResourceApi::class)
    suspend fun yaziTipleri(): List<YaziTipi> = YaziTipi.KESITLER.map { (ad, agirlik) ->
        YaziTipi(ad, agirlik, Res.readBytes("$YAZI_TIPI_KLASORU/$ad"))
    }

    /** Kapak çizimi için normal kesit. */
    @OptIn(ExperimentalResourceApi::class)
    suspend fun kapakYaziTipi(): ByteArray = Res.readBytes("$YAZI_TIPI_KLASORU/${YaziTipi.KESITLER.first().first}")

    @OptIn(ExperimentalResourceApi::class)
    suspend fun kapakSablonu(): ByteArray? = runCatching { Res.readBytes(KAPAK_SABLONU) }.getOrNull()
}
