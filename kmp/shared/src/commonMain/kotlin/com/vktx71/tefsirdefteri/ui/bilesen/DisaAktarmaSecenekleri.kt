package com.vktx71.tefsirdefteri.ui.bilesen

import com.vktx71.tefsirdefteri.kaynaklar.bicim_en_az_bir
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vktx71.tefsirdefteri.cekirdek.DisaAktarmaBicimi
import com.vktx71.tefsirdefteri.cekirdek.Gruplama
import com.vktx71.tefsirdefteri.disaaktarma.PdfTema
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.bicim_basligi
import com.vktx71.tefsirdefteri.kaynaklar.bicim_epub
import com.vktx71.tefsirdefteri.kaynaklar.bicim_html
import com.vktx71.tefsirdefteri.kaynaklar.bicim_pdf
import com.vktx71.tefsirdefteri.kaynaklar.gruplama_ayete_gore
import com.vktx71.tefsirdefteri.kaynaklar.gruplama_ayete_gore_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.gruplama_basligi
import com.vktx71.tefsirdefteri.kaynaklar.gruplama_tefsire_gore
import com.vktx71.tefsirdefteri.kaynaklar.gruplama_tefsire_gore_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.pdf_tema_acik
import com.vktx71.tefsirdefteri.kaynaklar.pdf_tema_basligi
import com.vktx71.tefsirdefteri.kaynaklar.pdf_tema_ikisi
import com.vktx71.tefsirdefteri.kaynaklar.pdf_tema_koyu
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.vktx71.tefsirdefteri.cekirdek.DisaAktarmaAyarlari
import com.vktx71.tefsirdefteri.cekirdek.PdfAyarlari
import com.vktx71.tefsirdefteri.kaynaklar.bicim_ayarlari_basligi
import com.vktx71.tefsirdefteri.kaynaklar.disa_aktarma_icindekiler_ekle
import com.vktx71.tefsirdefteri.kaynaklar.disa_aktarma_kapak_ekle
import com.vktx71.tefsirdefteri.kaynaklar.disa_aktarma_yazi_tipi_gom
import com.vktx71.tefsirdefteri.kaynaklar.disa_aktarma_yazi_tipi_gom_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.pdf_yazi_boyutu
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

@Composable
fun bicimAdi(b: DisaAktarmaBicimi): String = stringResource(
    when (b) {
        DisaAktarmaBicimi.EPUB -> Res.string.bicim_epub
        DisaAktarmaBicimi.PDF -> Res.string.bicim_pdf
        DisaAktarmaBicimi.HTML -> Res.string.bicim_html
    },
)

/**
 * Biçim (çoklu seçim), gruplama ve PDF teması seçimi. Ayarlar'daki
 * varsayılanlar, hızlı belge ve defterin Dışa Aktar sekmesi kullanır.
 * Kaydırılan bir sütunun içine konur.
 */
@Composable
fun DisaAktarmaSecenekleri(
    bicimler: Set<DisaAktarmaBicimi>,
    bicimlerDegisti: (Set<DisaAktarmaBicimi>) -> Unit,
    gruplama: Gruplama,
    gruplamaDegisti: (Gruplama) -> Unit,
    pdfTema: PdfTema,
    pdfTemaDegisti: (PdfTema) -> Unit,
    /** true ise PDF teması PDF seçili olmasa da görünür (Ayarlar: CLI ve tek seferlik PDF de bu varsayılanı kullanır). */
    pdfTemaHepGorunur: Boolean = false,
) {
    Column {
        BolumBasligi(stringResource(Res.string.bicim_basligi))
        for (b in DisaAktarmaBicimi.entries) {
            IsaretSatiri(
                baslik = bicimAdi(b),
                secili = b in bicimler,
                // Son biçim kaldırılamaz: en az bir çıktı seçili kalır; neden olduğu satırda yazar
                aciklama = if (bicimler.size == 1 && b in bicimler) stringResource(Res.string.bicim_en_az_bir) else null,
                degisti = { s -> if (s) bicimlerDegisti(bicimler + b) else if (bicimler.size > 1) bicimlerDegisti(bicimler - b) },
            )
        }
        BolumBasligi(stringResource(Res.string.gruplama_basligi))
        Column(Modifier.selectableGroup()) {
            SecimSatiri(
                stringResource(Res.string.gruplama_tefsire_gore), gruplama == Gruplama.TEFSIRE_GORE, { gruplamaDegisti(Gruplama.TEFSIRE_GORE) },
                aciklama = stringResource(Res.string.gruplama_tefsire_gore_aciklama),
            )
            SecimSatiri(
                stringResource(Res.string.gruplama_ayete_gore), gruplama == Gruplama.AYETE_GORE, { gruplamaDegisti(Gruplama.AYETE_GORE) },
                aciklama = stringResource(Res.string.gruplama_ayete_gore_aciklama),
            )
        }
        if (pdfTemaHepGorunur || DisaAktarmaBicimi.PDF in bicimler) {
            BolumBasligi(stringResource(Res.string.pdf_tema_basligi))
            Column(Modifier.selectableGroup()) {
                SecimSatiri(stringResource(Res.string.pdf_tema_acik), pdfTema == PdfTema.ACIK, { pdfTemaDegisti(PdfTema.ACIK) })
                SecimSatiri(stringResource(Res.string.pdf_tema_koyu), pdfTema == PdfTema.KOYU, { pdfTemaDegisti(PdfTema.KOYU) })
                SecimSatiri(stringResource(Res.string.pdf_tema_ikisi), pdfTema == PdfTema.IKISI, { pdfTemaDegisti(PdfTema.IKISI) })
            }
        }
    }
}

/**
 * Defterin biçim bazlı dışa aktarma ayarları (`.tdp` `export_settings`):
 * PDF kapak, içindekiler ve yazı boyutu; EPUB kapak; HTML içindekiler ve
 * yazı tipi gömme. Yalnız seçili biçimlerin ayarları görünür. Python
 * sürümündeki Proje Ayarları penceresinin PDF, EPUB ve HTML sekmeleri.
 */
@Composable
fun BicimAyarlari(
    bicimler: Set<DisaAktarmaBicimi>,
    ayarlar: DisaAktarmaAyarlari,
    degisti: (DisaAktarmaAyarlari) -> Unit,
) {
    Column {
        if (DisaAktarmaBicimi.PDF in bicimler) {
            BolumBasligi(stringResource(Res.string.bicim_ayarlari_basligi, bicimAdi(DisaAktarmaBicimi.PDF)))
            IsaretSatiri(stringResource(Res.string.disa_aktarma_kapak_ekle), ayarlar.pdf.kapak, { degisti(ayarlar.copy(pdf = ayarlar.pdf.copy(kapak = it))) })
            IsaretSatiri(stringResource(Res.string.disa_aktarma_icindekiler_ekle), ayarlar.pdf.icindekiler, { degisti(ayarlar.copy(pdf = ayarlar.pdf.copy(icindekiler = it))) })
            YaziBoyutuSecici(ayarlar.pdf.yaziBoyutu) { degisti(ayarlar.copy(pdf = ayarlar.pdf.yaziBoyutuyla(it))) }
        }
        if (DisaAktarmaBicimi.EPUB in bicimler) {
            BolumBasligi(stringResource(Res.string.bicim_ayarlari_basligi, bicimAdi(DisaAktarmaBicimi.EPUB)))
            IsaretSatiri(stringResource(Res.string.disa_aktarma_kapak_ekle), ayarlar.epub.kapak, { degisti(ayarlar.copy(epub = ayarlar.epub.copy(kapak = it))) })
        }
        if (DisaAktarmaBicimi.HTML in bicimler) {
            BolumBasligi(stringResource(Res.string.bicim_ayarlari_basligi, bicimAdi(DisaAktarmaBicimi.HTML)))
            IsaretSatiri(stringResource(Res.string.disa_aktarma_icindekiler_ekle), ayarlar.html.icindekiler, { degisti(ayarlar.copy(html = ayarlar.html.copy(icindekiler = it))) })
            IsaretSatiri(
                stringResource(Res.string.disa_aktarma_yazi_tipi_gom), ayarlar.html.yaziTipiGom,
                { degisti(ayarlar.copy(html = ayarlar.html.copy(yaziTipiGom = it))) },
                aciklama = stringResource(Res.string.disa_aktarma_yazi_tipi_gom_aciklama),
            )
        }
    }
}

/** PDF gövde yazı boyutu kaydırıcısı; değer bırakılınca kaydedilir (her adımda defter yazılmaz). */
@Composable
private fun YaziBoyutuSecici(boyut: Int, degisti: (Int) -> Unit) {
    var yerel by remember(boyut) { mutableFloatStateOf(boyut.toFloat()) }
    val metin = stringResource(Res.string.pdf_yazi_boyutu, yerel.roundToInt())
    Column(Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.bosluk.ekranKenari)) {
        Text(metin, style = MaterialTheme.typography.bodyLarge)
        Slider(
            value = yerel,
            onValueChange = { yerel = it },
            onValueChangeFinished = { if (yerel.roundToInt() != boyut) degisti(yerel.roundToInt()) },
            valueRange = PdfAyarlari.EN_KUCUK_YAZI.toFloat()..PdfAyarlari.EN_BUYUK_YAZI.toFloat(),
            steps = PdfAyarlari.EN_BUYUK_YAZI - PdfAyarlari.EN_KUCUK_YAZI - 1,
            modifier = Modifier.semantics { contentDescription = metin; stateDescription = yerel.roundToInt().toString() },
        )
    }
}
