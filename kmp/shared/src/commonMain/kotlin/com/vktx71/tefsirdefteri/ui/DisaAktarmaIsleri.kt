package com.vktx71.tefsirdefteri.ui

import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.DefterDeposu
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.bildirim_basligi
import com.vktx71.tefsirdefteri.kaynaklar.bildirim_metni
import com.vktx71.tefsirdefteri.kaynaklar.bilinmeyen_hata
import com.vktx71.tefsirdefteri.uygulama.DisaAktarmaIstegi
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import okio.Path
import org.jetbrains.compose.resources.getString

/** Bir defterin arka plan üretiminin anahtarı. */
fun defterUretimAnahtari(tdp: Path): String = "defter:$tdp"

const val HIZLI_BELGE_ANAHTARI = "hizli-belge"

/** Hata iletisini kullanıcıya gösterilecek metne çevirir. */
fun hataMetni(e: Throwable): String = e.message?.takeIf { it.isNotBlank() } ?: e::class.simpleName ?: "?"

/**
 * Defteri arka planda dışa aktarır; çıktı defter klasöründeki exports
 * klasörüne yazılır (masaüstüyle aynı yer).
 */
fun UygulamaKapsayici.defteriDisaAktar(tdp: Path, defter: Defter, istek: DisaAktarmaIstegi) {
    val klasor = tdp.parent ?: return
    uretimBaslat(
        anahtar = defterUretimAnahtari(tdp),
        bildirim = { d -> getString(Res.string.bildirim_basligi, defter.ad) to getString(Res.string.bildirim_metni, d.size) },
        hataMetni = ::hataMetni,
    ) { ilerleme ->
        disaAktarici().uret(defter, klasor / DefterDeposu.DISA_AKTARMA_KLASORU, klasor, istek, ilerleme)
    }
}

/** Hata metni yoksa yerelleştirilmiş genel metin. */
suspend fun genelHataMetni(e: Throwable?): String =
    e?.message?.takeIf { it.isNotBlank() } ?: getString(Res.string.bilinmeyen_hata)
