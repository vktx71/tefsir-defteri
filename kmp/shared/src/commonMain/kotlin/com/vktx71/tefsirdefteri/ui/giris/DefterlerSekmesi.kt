package com.vktx71.tefsirdefteri.ui.giris

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.vktx71.tefsirdefteri.cekirdek.DefterHatasi
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.defter_ac_etiketi
import com.vktx71.tefsirdefteri.kaynaklar.defter_okunamadi
import com.vktx71.tefsirdefteri.kaynaklar.defter_ozeti
import com.vktx71.tefsirdefteri.kaynaklar.defter_secenekleri
import com.vktx71.tefsirdefteri.kaynaklar.defter_sil_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.defter_sil_baslik
import com.vktx71.tefsirdefteri.kaynaklar.defterler_bos_aciklama
import com.vktx71.tefsirdefteri.kaynaklar.defterler_bos_baslik
import com.vktx71.tefsirdefteri.kaynaklar.guncellenme
import com.vktx71.tefsirdefteri.kaynaklar.hizli_disa_aktar
import com.vktx71.tefsirdefteri.kaynaklar.sekme_defterler
import com.vktx71.tefsirdefteri.kaynaklar.sil
import com.vktx71.tefsirdefteri.kaynaklar.dis_defter_ac
import com.vktx71.tefsirdefteri.kaynaklar.dis_defter_konumu
import com.vktx71.tefsirdefteri.kaynaklar.listeden_kaldir
import com.vktx71.tefsirdefteri.kaynaklar.vazgec
import com.vktx71.tefsirdefteri.kaynaklar.yeni_defter
import com.vktx71.tefsirdefteri.okuma.AyetOzeti
import com.vktx71.tefsirdefteri.ui.bilesen.BosGorunum
import com.vktx71.tefsirdefteri.ui.bilesen.EkranDurumu
import com.vktx71.tefsirdefteri.ui.bilesen.HataGorunumu
import com.vktx71.tefsirdefteri.ui.bilesen.IpucluDugme
import com.vktx71.tefsirdefteri.ui.bilesen.UretimDurumKarti
import com.vktx71.tefsirdefteri.ui.bilesen.YukleniyorGorunumu
import com.vktx71.tefsirdefteri.ui.defteriDisaAktar
import com.vktx71.tefsirdefteri.ui.defterUretimAnahtari
import com.vktx71.tefsirdefteri.ui.hataMetni
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import com.vktx71.tefsirdefteri.uygulama.DisaAktarmaIstegi
import com.vktx71.tefsirdefteri.uygulama.UretimDurumu
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import kotlinx.coroutines.launch
import okio.Path
import okio.Path.Companion.toPath
import org.jetbrains.compose.resources.stringResource

data class DefterOzeti(
    val yol: Path,
    val ad: String,
    val aciklama: String,
    val ayetOzeti: String,
    val ayetSayisi: Int,
    val tefsirSayisi: Int,
    val guncellenme: String,
    val okunamadi: Boolean = false,
    /** Defter klasörü dışından açılmış (Python'dan kalan ya da başka yerdeki) defter. */
    val dis: Boolean = false,
)

/** Defter listesinin durumu; liste kapsayıcıdaki sayaç değişince yeniden okunur. */
class DefterlerModeli(private val k: UygulamaKapsayici) {
    var durum by mutableStateOf<EkranDurumu<List<DefterOzeti>>>(EkranDurumu.Yukleniyor)
        private set

    suspend fun yukle() {
        durum = EkranDurumu.Yukleniyor
        durum = try {
            // Taşıma sürüyorsa bitince yeni kökten listelenir
            val liste = k.depolamada {
                val depo = k.depo
                val kok = depo.listele()
                // Dışarıdan açılmış ve hâlâ yerinde duran defterler de listelenir
                val dis = k.ayarlar.disDefterler.map { it.toPath() }
                    .filter { it !in kok && k.fs.metadataOrNull(it)?.isRegularFile == true }
                (kok.map { it to false } + dis.map { it to true }).map { (yol, disMi) ->
                    try {
                        val d = depo.ac(yol).defter
                        DefterOzeti(yol, d.ad, d.aciklama, AyetOzeti.ozetle(d.ayetler), d.ayetler.size, d.tefsirler.size, d.guncellenme.take(10), dis = disMi)
                    } catch (_: DefterHatasi) {
                        DefterOzeti(yol, yol.name.removeSuffix(".tdp"), "", "", 0, 0, "", okunamadi = true, dis = disMi)
                    }
                }.sortedByDescending { it.guncellenme }
            }
            EkranDurumu.Dolu(liste)
        } catch (e: Exception) {
            EkranDurumu.Hata(hataMetni(e))
        }
    }

    suspend fun sil(o: DefterOzeti): Boolean = try {
        k.defterSil(o.yol)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }.also { if (it) k.defterlerDegisti() }

    suspend fun hizliDisaAktar(o: DefterOzeti) {
        val dosya = try {
            k.defterAc(o.yol)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            return
        }
        val a = k.ayarlar
        k.defteriDisaAktar(
            o.yol,
            dosya.defter,
            DisaAktarmaIstegi(a.varsayilanBicimler, dosya.defter.gruplama, a.pdfTema, dosya.defter.kapak),
        )
    }
}

@Composable
fun DefterlerSekmesiRotasi(
    k: UygulamaKapsayici,
    onDefterAc: (Path) -> Unit,
    onYeniDefter: () -> Unit,
    /** Masaüstü: dosya seçiciyle klasör dışındaki bir defteri açar; null ise düğme gösterilmez. */
    onDisaridanAc: (() -> Unit)? = null,
) {
    val model = remember(k) { DefterlerModeli(k) }
    val kapsam = rememberCoroutineScope()
    LaunchedEffect(k.defterlerSurumu, k.etkinDepolama) { model.yukle() }
    DefterlerSekmesi(
        durum = model.durum,
        uretimDurumu = { k.uretimler[defterUretimAnahtari(it)] },
        onAc = onDefterAc,
        onYeni = onYeniDefter,
        onSil = { o -> kapsam.launch { model.sil(o) } },
        onHizliDisaAktar = { o -> kapsam.launch { model.hizliDisaAktar(o) } },
        onYenidenDene = { kapsam.launch { model.yukle() } },
        onDosyaAc = { k.platform.dosyayiAc(it) },
        onPaylas = { k.platform.paylas(it) },
        onUretimKapat = { k.uretimiUnut(defterUretimAnahtari(it)) },
        onUretimIptal = { k.uretimiIptalEt(defterUretimAnahtari(it)) },
        onDisaridanAc = onDisaridanAc,
        onListedenKaldir = { o -> k.disDefterKaldir(o.yol) },
    )
}

@Composable
fun DefterlerSekmesi(
    durum: EkranDurumu<List<DefterOzeti>>,
    uretimDurumu: (Path) -> UretimDurumu?,
    onAc: (Path) -> Unit,
    onYeni: () -> Unit,
    onSil: (DefterOzeti) -> Unit,
    onHizliDisaAktar: (DefterOzeti) -> Unit,
    onYenidenDene: () -> Unit,
    onDosyaAc: (Path) -> Unit,
    onPaylas: (List<Path>) -> Unit,
    onUretimKapat: (Path) -> Unit,
    onUretimIptal: (Path) -> Unit,
    onDisaridanAc: (() -> Unit)? = null,
    onListedenKaldir: (DefterOzeti) -> Unit = {},
) {
    var silinecek by remember { mutableStateOf<DefterOzeti?>(null) }
    val baslik = stringResource(Res.string.sekme_defterler)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(baslik, modifier = Modifier.semantics { heading() }) },
                actions = {
                    if (onDisaridanAc != null) {
                        TextButton(onClick = onDisaridanAc) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                            Text(stringResource(Res.string.dis_defter_ac), Modifier.padding(start = MaterialTheme.bosluk.s))
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onYeni,
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text(stringResource(Res.string.yeni_defter)) },
            )
        },
    ) { ic ->
        Box(Modifier.padding(ic).fillMaxSize()) {
            when (durum) {
                EkranDurumu.Yukleniyor -> YukleniyorGorunumu()
                is EkranDurumu.Hata -> HataGorunumu(durum.mesaj, onYenidenDene)
                is EkranDurumu.Dolu -> if (durum.veri.isEmpty()) {
                    BosGorunum(
                        ikon = Icons.AutoMirrored.Outlined.MenuBook,
                        baslik = stringResource(Res.string.defterler_bos_baslik),
                        aciklama = stringResource(Res.string.defterler_bos_aciklama),
                        eylemEtiketi = stringResource(Res.string.yeni_defter),
                        eylem = onYeni,
                        // Büyük yazıda uzayan açıklama sağ alttaki yüzen düğmenin altında kalmasın
                        altBosluk = androidx.compose.ui.unit.Dp(96f),
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(MaterialTheme.bosluk.kartEnKucuk),
                        contentPadding = PaddingValues(
                            start = MaterialTheme.bosluk.ekranKenari,
                            end = MaterialTheme.bosluk.ekranKenari,
                            top = MaterialTheme.bosluk.s,
                            // Yüzen düğme son kartın üstünü örtmesin
                            bottom = MaterialTheme.bosluk.xxxl + MaterialTheme.bosluk.xxxl,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.m),
                        verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.m),
                    ) {
                        items(durum.veri, key = { it.yol.toString() }) { o ->
                            DefterKarti(
                                o = o,
                                uretim = uretimDurumu(o.yol),
                                onAc = { onAc(o.yol) },
                                onSil = { silinecek = o },
                                onHizliDisaAktar = { onHizliDisaAktar(o) },
                                onDosyaAc = onDosyaAc,
                                onPaylas = onPaylas,
                                onUretimKapat = { onUretimKapat(o.yol) },
                                onUretimIptal = { onUretimIptal(o.yol) },
                                onListedenKaldir = { onListedenKaldir(o) },
                            )
                        }
                    }
                }
            }
        }
    }
    silinecek?.let { o ->
        AlertDialog(
            onDismissRequest = { silinecek = null },
            title = { Text(stringResource(Res.string.defter_sil_baslik)) },
            text = { Text(stringResource(Res.string.defter_sil_aciklama, o.ad), Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = {
                TextButton(onClick = { onSil(o); silinecek = null }) { Text(stringResource(Res.string.sil)) }
            },
            dismissButton = { TextButton(onClick = { silinecek = null }) { Text(stringResource(Res.string.vazgec)) } },
            modifier = Modifier.semantics { paneTitle = o.ad },
        )
    }
}

@Composable
private fun DefterKarti(
    o: DefterOzeti,
    uretim: UretimDurumu?,
    onAc: () -> Unit,
    onSil: () -> Unit,
    onHizliDisaAktar: () -> Unit,
    onDosyaAc: (Path) -> Unit,
    onPaylas: (List<Path>) -> Unit,
    onUretimKapat: () -> Unit,
    onUretimIptal: () -> Unit,
    onListedenKaldir: () -> Unit = {},
) {
    var menu by remember { mutableStateOf(false) }
    val kaldirEtiketi = stringResource(Res.string.listeden_kaldir)
    val acEtiketi = stringResource(Res.string.defter_ac_etiketi)
    val disaAktarEtiketi = stringResource(Res.string.hizli_disa_aktar)
    val silEtiketi = stringResource(Res.string.sil)
    ElevatedCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Top) {
            Column(
                Modifier
                    .weight(1f)
                    .clickable(enabled = !o.okunamadi, onClickLabel = acEtiketi, onClick = onAc)
                    .semantics(mergeDescendants = true) {
                        // Menüdeki gibi: okunamayan ya da üretimi süren defterde dışa aktarma sunulmaz
                        customActions = buildList {
                            if (!o.okunamadi && uretim !is UretimDurumu.Suruyor) {
                                add(CustomAccessibilityAction(disaAktarEtiketi) { onHizliDisaAktar(); true })
                            }
                            if (o.dis) add(CustomAccessibilityAction(kaldirEtiketi) { onListedenKaldir(); true })
                            add(CustomAccessibilityAction(silEtiketi) { onSil(); true })
                        }
                    }
                    .padding(MaterialTheme.bosluk.l),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.xs),
            ) {
                Text(o.ad, style = MaterialTheme.typography.titleMedium)
                if (o.dis) {
                    Text(
                        stringResource(Res.string.dis_defter_konumu, o.yol.parent?.toString().orEmpty()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (o.okunamadi) {
                    Text(stringResource(Res.string.defter_okunamadi), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                } else {
                    if (o.aciklama.isNotBlank()) {
                        Text(o.aciklama, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (o.ayetOzeti.isNotBlank()) Text(o.ayetOzeti, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        stringResource(Res.string.defter_ozeti, o.ayetSayisi, o.tefsirSayisi),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (o.guncellenme.isNotBlank()) {
                        Text(stringResource(Res.string.guncellenme, o.guncellenme), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Box {
                IpucluDugme(Icons.Outlined.MoreVert, stringResource(Res.string.defter_secenekleri, o.ad), { menu = true })
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(disaAktarEtiketi) },
                        leadingIcon = { Icon(Icons.Outlined.FileUpload, contentDescription = null) },
                        enabled = !o.okunamadi && uretim !is UretimDurumu.Suruyor,
                        onClick = { menu = false; onHizliDisaAktar() },
                    )
                    if (o.dis) {
                        DropdownMenuItem(
                            text = { Text(kaldirEtiketi) },
                            leadingIcon = { Icon(Icons.Outlined.RemoveCircleOutline, contentDescription = null) },
                            onClick = { menu = false; onListedenKaldir() },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(silEtiketi) },
                        leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                        onClick = { menu = false; onSil() },
                    )
                }
            }
        }
        if (uretim != null) {
            UretimDurumKarti(
                uretim, onDosyaAc, onPaylas, onUretimKapat, onUretimIptal,
                Modifier.padding(start = MaterialTheme.bosluk.m, end = MaterialTheme.bosluk.m, bottom = MaterialTheme.bosluk.m),
            )
        }
    }
}
