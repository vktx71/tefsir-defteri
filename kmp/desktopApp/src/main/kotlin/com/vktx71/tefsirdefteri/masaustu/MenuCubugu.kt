package com.vktx71.tefsirdefteri.masaustu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.ms_agaci_goster_gizle
import com.vktx71.tefsirdefteri.kaynaklar.ms_agacta_ara_kisayol
import com.vktx71.tefsirdefteri.kaynaklar.ms_alt_alta
import com.vktx71.tefsirdefteri.kaynaklar.ms_cikis
import com.vktx71.tefsirdefteri.kaynaklar.ms_defter_bilgisi
import com.vktx71.tefsirdefteri.kaynaklar.ms_defter_ac
import com.vktx71.tefsirdefteri.kaynaklar.ms_defteri_kapat
import com.vktx71.tefsirdefteri.kaynaklar.ms_etkin_sekmeyi_kapat
import com.vktx71.tefsirdefteri.kaynaklar.ms_hakkinda
import com.vktx71.tefsirdefteri.kaynaklar.ms_guncellemeleri_denetle
import com.vktx71.tefsirdefteri.kaynaklar.ms_kisayollar
import com.vktx71.tefsirdefteri.kaynaklar.ms_menu_araclar
import com.vktx71.tefsirdefteri.kaynaklar.ms_menu_dosya
import com.vktx71.tefsirdefteri.kaynaklar.ms_menu_gorunum
import com.vktx71.tefsirdefteri.kaynaklar.ms_menu_yardim
import com.vktx71.tefsirdefteri.kaynaklar.ms_metinde_ara
import com.vktx71.tefsirdefteri.kaynaklar.ms_onceki_panel
import com.vktx71.tefsirdefteri.kaynaklar.ms_onceki_sekme
import com.vktx71.tefsirdefteri.kaynaklar.ms_panel_ekle
import com.vktx71.tefsirdefteri.kaynaklar.ms_panel_kapat
import com.vktx71.tefsirdefteri.kaynaklar.ms_sonraki_panel
import com.vktx71.tefsirdefteri.kaynaklar.ms_sonraki_sekme
import com.vktx71.tefsirdefteri.kaynaklar.ms_tam_ekran
import com.vktx71.tefsirdefteri.kaynaklar.ms_yan_yana
import com.vktx71.tefsirdefteri.kaynaklar.onceki_bolum
import com.vktx71.tefsirdefteri.kaynaklar.secili as seciliMetni
import com.vktx71.tefsirdefteri.kaynaklar.sekme_ayarlar
import com.vktx71.tefsirdefteri.kaynaklar.sekme_disa_aktar
import com.vktx71.tefsirdefteri.kaynaklar.sonraki_bolum
import com.vktx71.tefsirdefteri.kaynaklar.yazi_buyut
import com.vktx71.tefsirdefteri.kaynaklar.yazi_kucult
import com.vktx71.tefsirdefteri.kaynaklar.yeni_defter
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Pencerenin üst menü çubuğu: Dosya, Görünüm, Araçlar, Yardım. Yerel Swing
 * menüsü yerine Compose içinde çizilir; böylece yüzey ve yazı renklerini
 * temadan alır, koyu ve açık temada Windows ile Linux'ta aynı görünür.
 * Her öğe kısayolunu sağda gösterir; ekran okuyucu kısayolu da duyurur.
 */
@Composable
internal fun MenuCubugu(y: KomutYonlendirici) {
    val d = y.defterAcik
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            ) {
                UstMenu(Res.string.ms_menu_dosya) { kapat ->
                    MenuOgesi(Res.string.yeni_defter, Komut.YENI_DEFTER, y, kapat)
                    MenuOgesi(Res.string.ms_defter_ac, Komut.DEFTER_AC, y, kapat)
                    MenuOgesi(Res.string.ms_defteri_kapat, Komut.DEFTERI_KAPAT, y, kapat, etkin = d, kisayolGoster = false)
                    HorizontalDivider()
                    MenuOgesi(Res.string.sekme_ayarlar, Komut.AYARLAR, y, kapat)
                    HorizontalDivider()
                    MenuOgesi(Res.string.ms_cikis, Komut.CIKIS, y, kapat)
                }
                UstMenu(Res.string.ms_menu_gorunum) { kapat ->
                    MenuOgesi(Res.string.ms_panel_ekle, Komut.PANEL_EKLE, y, kapat, etkin = d)
                    MenuOgesi(Res.string.ms_panel_kapat, Komut.PANELI_KAPAT, y, kapat, etkin = d)
                    MenuOgesi(Res.string.ms_etkin_sekmeyi_kapat, Komut.SEKMEYI_KAPAT, y, kapat, etkin = d)
                    HorizontalDivider()
                    MenuOgesi(Res.string.ms_sonraki_panel, Komut.SONRAKI_BOLGE, y, kapat, etkin = d)
                    MenuOgesi(Res.string.ms_onceki_panel, Komut.ONCEKI_BOLGE, y, kapat, etkin = d)
                    MenuOgesi(Res.string.ms_sonraki_sekme, Komut.SONRAKI_SEKME, y, kapat, etkin = d)
                    MenuOgesi(Res.string.ms_onceki_sekme, Komut.ONCEKI_SEKME, y, kapat, etkin = d)
                    MenuOgesi(Res.string.onceki_bolum, Komut.ONCEKI_BOLUM, y, kapat, etkin = d)
                    MenuOgesi(Res.string.sonraki_bolum, Komut.SONRAKI_BOLUM, y, kapat, etkin = d)
                    HorizontalDivider()
                    MenuOgesi(Res.string.ms_metinde_ara, Komut.METINDE_ARA, y, kapat, etkin = d)
                    MenuOgesi(Res.string.ms_agacta_ara_kisayol, Komut.ARA, y, kapat, etkin = d)
                    MenuOgesi(Res.string.ms_agaci_goster_gizle, Komut.AGACI_AC_KAPA, y, kapat, etkin = d)
                    HorizontalDivider()
                    // Seçili yerleşim onay işaretiyle gösterilir ve duyurulur
                    SecimOgesi(Res.string.ms_yan_yana, secili = d && y.yanYanaMi, etkin = d) { y.yanYana(true); kapat() }
                    SecimOgesi(Res.string.ms_alt_alta, secili = d && !y.yanYanaMi, etkin = d) { y.yanYana(false); kapat() }
                    MenuOgesi(Res.string.yazi_buyut, Komut.YAZI_BUYUT, y, kapat, etkin = d)
                    MenuOgesi(Res.string.yazi_kucult, Komut.YAZI_KUCULT, y, kapat, etkin = d)
                    HorizontalDivider()
                    MenuOgesi(Res.string.ms_tam_ekran, Komut.TAM_EKRAN, y, kapat)
                }
                UstMenu(Res.string.ms_menu_araclar) { kapat ->
                    MenuOgesi(Res.string.sekme_disa_aktar, Komut.DISA_AKTAR, y, kapat, etkin = d)
                    MenuOgesi(Res.string.ms_defter_bilgisi, Komut.DEFTER_BILGISI, y, kapat, etkin = d)
                    MenuOgesi(Res.string.sekme_ayarlar, Komut.AYARLAR, y, kapat)
                }
                UstMenu(Res.string.ms_menu_yardim) { kapat ->
                    MenuOgesi(Res.string.ms_kisayollar, Komut.KISAYOLLAR, y, kapat)
                    if (y.guncellemeDenetle != null) {
                        val guncelle = stringResource(Res.string.ms_guncellemeleri_denetle)
                        DropdownMenuItem(text = { Text(guncelle) }, onClick = { kapat(); y.guncellemeDenetle?.invoke() })
                    }
                    val hakkinda = stringResource(Res.string.ms_hakkinda)
                    DropdownMenuItem(
                        text = { Text(hakkinda) },
                        onClick = { kapat(); y.hakkindaAcik = true },
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/** Çubuktaki tek başlık ve açılır listesi. */
@Composable
private fun UstMenu(baslik: StringResource, icerik: @Composable (kapat: () -> Unit) -> Unit) {
    var acik by remember { mutableStateOf(false) }
    val ad = stringResource(baslik)
    Box {
        TextButton(
            onClick = { acik = !acik },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.heightIn(min = 32.dp).semantics {
                role = Role.DropdownList
                contentDescription = ad
            },
        ) {
            Text(ad, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
        DropdownMenu(expanded = acik, onDismissRequest = { acik = false }) {
            icerik { acik = false }
        }
    }
}

/** Komut çalıştıran menü öğesi; kısayol etiketi sağda soluk renkle gösterilir. */
@Composable
private fun MenuOgesi(
    ad: StringResource,
    komut: Komut,
    y: KomutYonlendirici,
    kapat: () -> Unit,
    etkin: Boolean = true,
    kisayolGoster: Boolean = true,
) {
    val metin = stringResource(ad)
    val kisayol = if (kisayolGoster) Kisayollar.etiket(komut) else null
    DropdownMenuItem(
        text = { Text(metin) },
        trailingIcon = kisayol?.let {
            {
                Row {
                    Spacer(Modifier.width(24.dp))
                    Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        enabled = etkin,
        onClick = { kapat(); y.calistir(komut) },
        modifier = Modifier.semantics { contentDescription = if (kisayol != null) "$metin, $kisayol" else metin },
    )
}

/** Yerleşim gibi tekli seçim öğesi; seçili olan onay işaretli. */
@Composable
private fun SecimOgesi(ad: StringResource, secili: Boolean, etkin: Boolean, onClick: () -> Unit) {
    val metin = stringResource(ad)
    val durum = stringResource(Res.string.seciliMetni)
    DropdownMenuItem(
        text = { Text(metin) },
        leadingIcon = {
            if (secili) Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            else Spacer(Modifier.size(18.dp))
        },
        enabled = etkin,
        onClick = onClick,
        modifier = Modifier.semantics {
            role = Role.RadioButton
            selected = secili
            if (secili) stateDescription = durum
        },
    )
}
