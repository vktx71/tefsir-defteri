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
        if (DisaAktarmaBicimi.PDF in bicimler) {
            BolumBasligi(stringResource(Res.string.pdf_tema_basligi))
            Column(Modifier.selectableGroup()) {
                SecimSatiri(stringResource(Res.string.pdf_tema_acik), pdfTema == PdfTema.ACIK, { pdfTemaDegisti(PdfTema.ACIK) })
                SecimSatiri(stringResource(Res.string.pdf_tema_koyu), pdfTema == PdfTema.KOYU, { pdfTemaDegisti(PdfTema.KOYU) })
                SecimSatiri(stringResource(Res.string.pdf_tema_ikisi), pdfTema == PdfTema.IKISI, { pdfTemaDegisti(PdfTema.IKISI) })
            }
        }
    }
}
