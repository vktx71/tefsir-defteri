package com.vktx71.tefsirdefteri.cekirdek

import kotlinx.coroutines.CancellationException
import okio.FileSystem
import okio.IOException
import okio.Path

/** Önbellekteki tek kayıt: kaynak tefsir numarası, sure ve ayet. */
data class OnbellekKaydi(val tefsir: String, val sure: Int, val ayet: Int)

/** Hiza denetiminin özeti (Python audit_alignment istatistikleri). */
data class HizaDenetimSonucu(
    val denetlenen: Int = 0,
    val degismeyen: Int = 0,
    val duzeltilen: Int = 0,
    val silinen: Int = 0,
    val hata: Int = 0,
    val silinenler: List<OnbellekKaydi> = emptyList(),
    val duzeltilenler: List<OnbellekKaydi> = emptyList(),
    val iptalEdildi: Boolean = false,
)

/**
 * Önbellek bakım araçları (Python cache purge_invalid ve downloader
 * audit_alignment): komut satırının `cache --temizle-hatali` ve
 * `cache --hiza-denetle` seçenekleri bunları kullanır.
 */
class OnbellekAraclari(
    private val fs: FileSystem,
    private val onbellek: OnbellekYoneticisi,
    /** Kayıt gerçek metin değil mi (KaynakIsaretleri.gecersizMi). */
    private val gecersizIcerik: (kaynak: String, icerik: String) -> Boolean,
) {
    private fun tefsirlerKlasoru(kaynak: String): Path = onbellek.kaynaklarKlasoru / kaynak / "tefsirs"

    /**
     * Kaynağın önbellekte metni olan (işaretçi olmayan) kayıtları; sure
     * ve ayet sırasıyla. [tefsirler] verilirse yalnız o kaynak tefsir
     * numaraları.
     */
    fun metinliKayitlar(kaynak: String, tefsirler: Set<String>? = null): List<OnbellekKaydi> {
        val kok = tefsirlerKlasoru(kaynak)
        if (fs.metadataOrNull(kok)?.isDirectory != true) return emptyList()
        val sonuc = mutableListOf<OnbellekKaydi>()
        for (sureK in fs.list(kok).sortedBy { it.name }) {
            val sure = sureK.name.toIntOrNull() ?: continue
            if (fs.metadataOrNull(sureK)?.isDirectory != true) continue
            for (tefsirK in fs.list(sureK).sortedBy { it.name }) {
                if (fs.metadataOrNull(tefsirK)?.isDirectory != true) continue
                if (tefsirler != null && tefsirK.name !in tefsirler) continue
                val ayetler = fs.list(tefsirK).mapNotNull { p ->
                    val ad = p.name
                    if (!ad.endsWith(".html") && !ad.endsWith(".htm")) null else ad.substringBefore('.').toIntOrNull()
                }.toSortedSet()
                for (ayet in ayetler) {
                    val a = OnbellekAnahtari(kaynak, tefsirK.name, AyetRef(sure, ayet))
                    if (onbellek.oku(a) is OnbellekIcerigi.Metin) sonuc += OnbellekKaydi(tefsirK.name, sure, ayet)
                }
            }
        }
        return sonuc
    }

    /**
     * Hatalı kayıtları (sitenin "tefsir yok" sayfası ya da Altafsir'de
     * 40 KB üstü tam sayfa) kalıcı olarak "tefsir yok" işaretçisine
     * çevirir. Çevrilen dosya sayısını döndürür.
     */
    fun hataliKayitlariTemizle(kaynak: String = "005"): Int {
        if (onbellek.yerelKaynakMi(kaynak)) return 0
        val kok = tefsirlerKlasoru(kaynak)
        if (fs.metadataOrNull(kok)?.isDirectory != true) return 0
        var duzeltilen = 0
        for (yol in fs.listRecursively(kok)) {
            val ad = yol.name
            if (!ad.endsWith(".html") && !ad.endsWith(".htm")) continue
            val m = fs.metadataOrNull(yol) ?: continue
            if (!m.isRegularFile || m.symlinkTarget != null) continue
            val icerik = try {
                fs.read(yol) { readUtf8() }
            } catch (_: IOException) {
                continue
            }
            if (gecersizIcerik(kaynak, icerik)) {
                runCatching {
                    fs.write(yol) { writeUtf8(OnbellekYoneticisi.BULUNAMADI_ISARETI) }
                    duzeltilen++
                }
            }
        }
        return duzeltilen
    }

    /**
     * Önbellekteki ayet gruplu JSON kayıtlarının (quran.com, 006) hizasını
     * denetler. Her kayıt kaynaktan yeniden sorgulanır:
     * - yeni metin farklıysa yazılır (düzeltildi),
     * - kaynak hizasızsa eski metin silinir (silindi),
     * - "tefsir yok" yanıtında işaretçi yazılır (düzeltildi),
     * - ağ hatasında eski metin olduğu gibi kalır (hata).
     * [hizasizMi] indiricinin hata sebebinin hizasızlık olup olmadığını söyler.
     */
    suspend fun hizaDenetle(
        kaynak: String,
        indirici: Indirici,
        hizasizMi: (IndirmeSebebi) -> Boolean,
        tefsirler: Set<String>? = null,
        ilerleme: (sira: Int, toplam: Int, kayit: OnbellekKaydi) -> Unit = { _, _, _ -> },
        iptalIstendi: () -> Boolean = { false },
        bekle: suspend () -> Unit = {},
    ): HizaDenetimSonucu {
        val kayitlar = metinliKayitlar(kaynak, tefsirler)
        var s = HizaDenetimSonucu()
        for ((i, k) in kayitlar.withIndex()) {
            if (iptalIstendi()) return s.copy(iptalEdildi = true)
            ilerleme(i + 1, kayitlar.size, k)
            val a = OnbellekAnahtari(kaynak, k.tefsir, AyetRef(k.sure, k.ayet))
            val eski = (onbellek.oku(a) as? OnbellekIcerigi.Metin)?.html
            val yanit = try {
                indirici.indir(IndirmeOgesi(kaynak, k.tefsir, AyetRef(k.sure, k.ayet)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                IndiriciYaniti.Hata(IndirmeSebebi.Diger(e.message.orEmpty()))
            }
            s = s.copy(denetlenen = s.denetlenen + 1)
            s = when (yanit) {
                is IndiriciYaniti.Metin -> if (yanit.html.isBlank()) {
                    s.copy(hata = s.hata + 1)
                } else if (yanit.html == eski) {
                    s.copy(degismeyen = s.degismeyen + 1)
                } else {
                    onbellek.kaydet(a, yanit.html)
                    s.copy(duzeltilen = s.duzeltilen + 1, duzeltilenler = s.duzeltilenler + k)
                }
                IndiriciYaniti.Yok -> {
                    onbellek.bulunamadiOlarakIsaretle(a)
                    s.copy(duzeltilen = s.duzeltilen + 1, duzeltilenler = s.duzeltilenler + k)
                }
                is IndiriciYaniti.Hata -> if (hizasizMi(yanit.sebep)) {
                    onbellek.sil(a)
                    s.copy(silinen = s.silinen + 1, silinenler = s.silinenler + k)
                } else {
                    s.copy(hata = s.hata + 1)
                }
            }
            if (i < kayitlar.lastIndex) bekle()
        }
        return s
    }
}
