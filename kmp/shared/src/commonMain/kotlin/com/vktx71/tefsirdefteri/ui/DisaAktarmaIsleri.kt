package com.vktx71.tefsirdefteri.ui

import com.vktx71.tefsirdefteri.cekirdek.Defter
import com.vktx71.tefsirdefteri.cekirdek.DefterDeposu
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.bildirim_basligi
import com.vktx71.tefsirdefteri.kaynaklar.bildirim_metni
import com.vktx71.tefsirdefteri.kaynaklar.bilinmeyen_hata
import com.vktx71.tefsirdefteri.uygulama.DisaAktarmaIstegi
import com.vktx71.tefsirdefteri.uygulama.DisaAktarmaHatasi
import com.vktx71.tefsirdefteri.kaynaklar.uretim_uyari_eksik_bolum
import com.vktx71.tefsirdefteri.kaynaklar.uretim_uyari_kaynakta_yok
import com.vktx71.tefsirdefteri.kaynaklar.uretim_uyari_dosya_hatasi
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import com.vktx71.tefsirdefteri.uygulama.UretimSonucu
import okio.Path
import org.jetbrains.compose.resources.getString

/** Bir defterin arka plan üretiminin anahtarı. */
fun defterUretimAnahtari(tdp: Path): String = "defter:$tdp"

const val HIZLI_BELGE_ANAHTARI = "hizli-belge"

/** Hata iletisini kullanıcıya gösterilecek metne çevirir. */
fun hataMetni(e: Throwable): String = e.message?.takeIf { it.isNotBlank() }?.let(YerelMetinler::cevir) ?: e::class.simpleName ?: "?"

/**
 * Defteri arka planda dışa aktarır; çıktı defter klasöründeki exports
 * klasörüne yazılır (masaüstüyle aynı yer). Yazma depolama kilidi
 * altındadır; defter bu arada taşındıysa güncel klasöre yazılır.
 * [uyarilar] kitapla birlikte kullanıcıya gösterilir (eksik bölümler gibi).
 */
fun UygulamaKapsayici.defteriDisaAktar(tdp: Path, defter: Defter, istek: DisaAktarmaIstegi) {
    if (tdp.parent == null) return
    uretimBaslat(
        anahtar = defterUretimAnahtari(tdp),
        bildirim = { d -> getString(Res.string.bildirim_basligi, defter.ad) to getString(Res.string.bildirim_metni, d.size) },
        hataMetni = ::hataMetni,
    ) { ilerleme ->
        depolamada {
            val klasor = guncelYol(tdp).parent!!
            uretVeOzetle(defter, klasor / DefterDeposu.DISA_AKTARMA_KLASORU, klasor, istek, ilerleme)
        }
    }
}

/**
 * Dışa aktarır ve sonucu kullanıcıya gösterilecek biçime çevirir. Belge
 * arayüz dilinde üretilir. Bazı dosyalar yazılamadıysa yazılanlar korunur
 * ve her hata ayrı uyarı olur; hiçbiri yazılamadıysa hata atılır. Eksik,
 * okunamayan ve kaynakta olmayan bölümler sayılarıyla uyarıya girer.
 */
suspend fun UygulamaKapsayici.uretVeOzetle(
    defter: Defter,
    cikis: Path,
    defterKlasoru: Path?,
    istek: DisaAktarmaIstegi,
    ilerleme: (Float) -> Unit,
): UretimSonucu {
    val sonuc = disaAktarici().uretAyrintili(defter, cikis, defterKlasoru, istek.copy(belgeDili = ayarlar.dil.etiket), ilerleme)
    if (sonuc.yazilanlar.isEmpty() && sonuc.hatalilar.isNotEmpty()) throw DisaAktarmaHatasi(sonuc)
    val o = sonuc.icerik
    val uyarilar = buildList {
        if (o.eksik + o.hatali > 0) add(getString(Res.string.uretim_uyari_eksik_bolum, o.eksik + o.hatali, o.toplam))
        if (o.kaynaktaYok > 0) add(getString(Res.string.uretim_uyari_kaynakta_yok, o.kaynaktaYok))
        for (h in sonuc.hatalilar) add(getString(Res.string.uretim_uyari_dosya_hatasi, h.yol.name, h.hata?.let(::hataMetni) ?: "?"))
    }
    return UretimSonucu(sonuc.yazilanlar, uyarilar)
}

/** Hata metni yoksa yerelleştirilmiş genel metin. */
suspend fun genelHataMetni(e: Throwable?): String =
    e?.message?.takeIf { it.isNotBlank() } ?: getString(Res.string.bilinmeyen_hata)
