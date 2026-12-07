package com.vktx71.tefsirdefteri.ui.giris

import com.vktx71.tefsirdefteri.kaynaklar.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.runtime.produceState
import com.vktx71.tefsirdefteri.cekirdek.DisaAktarmaBicimi
import com.vktx71.tefsirdefteri.kaynaklar.bicimle_cikti_al
import com.vktx71.tefsirdefteri.kaynaklar.son_acilma
import com.vktx71.tefsirdefteri.kaynaklar.gizlenenleri_goster
import com.vktx71.tefsirdefteri.ui.bilesen.bicimAdi
import com.vktx71.tefsirdefteri.ui.bilesen.sagTiklama
import com.vktx71.tefsirdefteri.ui.yerelTarihSaat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap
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
    /** Son açılma zamanı (epoch ms); hiç açılmadıysa null. */
    val sonAcilma: Long? = null,
    /** Kapak küçük resmi için: türü ve özel kapak dosya adı. */
    val kapak: com.vktx71.tefsirdefteri.cekirdek.KapakAyari = com.vktx71.tefsirdefteri.cekirdek.KapakAyari(),
)

/**
 * Karşılama sıralaması (Python recent_projects): son açılan önde; hiç
 * açılmamışlar ardından içerik güncellenme gününe göre.
 */
val defterSiralamasi: Comparator<DefterOzeti> =
    compareByDescending<DefterOzeti> { it.sonAcilma ?: Long.MIN_VALUE }.thenByDescending { it.guncellenme }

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
                val gizli = k.ayarlar.gizlenenDefterler.toSet()
                val sonAcilma = k.ayarlar.sonAcilmalar
                val kok = depo.listele().filter { it.toString() !in gizli }
                // Dışarıdan açılmış ve hâlâ yerinde duran defterler de listelenir
                val dis = k.ayarlar.disDefterler.map { it.toPath() }
                    .filter { it !in kok && k.fs.metadataOrNull(it)?.isRegularFile == true }
                (kok.map { it to false } + dis.map { it to true }).map { (yol, disMi) ->
                    try {
                        val d = depo.ac(yol).defter
                        DefterOzeti(
                            yol, d.ad, d.aciklama, AyetOzeti.ozetle(d.ayetler), d.ayetler.size, d.tefsirler.size, d.guncellenme.take(10),
                            dis = disMi, sonAcilma = sonAcilma[yol.toString()], kapak = d.kapak,
                        )
                    } catch (_: DefterHatasi) {
                        DefterOzeti(yol, yol.name.removeSuffix(".tdp"), "", "", 0, 0, "", okunamadi = true, dis = disMi, sonAcilma = sonAcilma[yol.toString()])
                    }
                }.sortedWith(defterSiralamasi)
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

    /** Gizlenen (listeden kaldırılmış) defter sayısı. */
    val gizlenenSayisi: Int get() = k.ayarlar.gizlenenDefterler.size

    suspend fun hizliDisaAktar(o: DefterOzeti, bicim: com.vktx71.tefsirdefteri.cekirdek.DisaAktarmaBicimi? = null) {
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
            // Biçim seçildiyse yalnız o biçim (Python "EPUB/PDF/HTML Çıktı Al"), yoksa varsayılanlar
            DisaAktarmaIstegi(bicim?.let { setOf(it) } ?: a.varsayilanBicimler, dosya.defter.gruplama, a.pdfTema, dosya.defter.kapak),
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
    /** Hiç defter olmadığı (boş durum ekranı) bilgisi; masaüstü araç çubuğundaki tekrar düğmeyi gizler. */
    onBosDurum: (Boolean) -> Unit = {},
) {
    val model = remember(k) { DefterlerModeli(k) }
    val kapsam = rememberCoroutineScope()
    LaunchedEffect(k.defterlerSurumu, k.etkinDepolama) { model.yukle() }
    val bos = defterYok(model.durum)
    LaunchedEffect(bos) { onBosDurum(bos) }
    DefterlerSekmesi(
        durum = model.durum,
        uretimDurumu = { k.uretimler[defterUretimAnahtari(it)] },
        onAc = onDefterAc,
        onYeni = onYeniDefter,
        onSil = { o -> kapsam.launch { model.sil(o) } },
        onHizliDisaAktar = { o, bicim -> kapsam.launch { model.hizliDisaAktar(o, bicim) } },
        onYenidenDene = { kapsam.launch { model.yukle() } },
        onDosyaAc = { k.platform.dosyayiAc(it) },
        onPaylas = { k.platform.paylas(it) },
        onUretimKapat = { k.uretimiUnut(defterUretimAnahtari(it)) },
        onUretimIptal = { k.uretimiIptalEt(defterUretimAnahtari(it)) },
        onDisaridanAc = onDisaridanAc,
        onListedenKaldir = { o -> k.listedenKaldir(o.yol) },
        gizlenenSayisi = k.ayarlar.gizlenenDefterler.size,
        onGizlenenleriGoster = k::gizlenenleriGoster,
        kapakYukle = { o -> kapakKucukResmi(k, o) },
    )
}

/** Otomatik kapak şablonu bir kez çözülür; bütün kartlar paylaşır. */
private var sablonOnbellegi: ImageBitmap? = null

/**
 * Kartın kapak küçük resmi (Python welcome_widget 80x120): özel kapak
 * defter klasöründen doğrulanarak okunur; otomatik kapakta şablon
 * gösterilir (başlık üstüne çizilir); kapaksız defterde yoktur.
 */
private suspend fun kapakKucukResmi(k: UygulamaKapsayici, o: DefterOzeti): ImageBitmap? = withContext(Dispatchers.IO) {
    when (o.kapak.tur) {
        com.vktx71.tefsirdefteri.cekirdek.KapakTuru.OZEL -> runCatching {
            val klasor = o.yol.parent ?: return@runCatching null
            val bayt = com.vktx71.tefsirdefteri.kapak.KapakDosyasi.oku(k.fs, klasor, o.kapak.ozelDosya) ?: return@runCatching null
            val uretici = k.platform.kapakUretici
            val gosterilecek = if (uretici != null) uretici.hazirla(com.vktx71.tefsirdefteri.kapak.KapakKaynagi.Bayt(bayt))?.bayt else bayt
            gosterilecek?.decodeToImageBitmap()
        }.getOrNull()
        com.vktx71.tefsirdefteri.cekirdek.KapakTuru.OTOMATIK -> sablonOnbellegi ?: runCatching {
            com.vktx71.tefsirdefteri.disaaktarma.DisaAktarmaKaynaklari.kapakSablonu()?.decodeToImageBitmap()
        }.getOrNull()?.also { sablonOnbellegi = it }
        else -> null
    }
}

/** Liste yüklendi ve hiç defter yok: boş durum ekranı tek "Yeni defter" düğmesiyle görünür. */
internal fun defterYok(durum: EkranDurumu<List<DefterOzeti>>): Boolean =
    durum is EkranDurumu.Dolu && durum.veri.isEmpty()

@Composable
fun DefterlerSekmesi(
    durum: EkranDurumu<List<DefterOzeti>>,
    uretimDurumu: (Path) -> UretimDurumu?,
    onAc: (Path) -> Unit,
    onYeni: () -> Unit,
    onSil: (DefterOzeti) -> Unit,
    onHizliDisaAktar: (DefterOzeti, DisaAktarmaBicimi?) -> Unit,
    onYenidenDene: () -> Unit,
    onDosyaAc: (Path) -> Unit,
    onPaylas: (List<Path>) -> Unit,
    onUretimKapat: (Path) -> Unit,
    onUretimIptal: (Path) -> Unit,
    onDisaridanAc: (() -> Unit)? = null,
    onListedenKaldir: (DefterOzeti) -> Unit = {},
    gizlenenSayisi: Int = 0,
    onGizlenenleriGoster: () -> Unit = {},
    kapakYukle: (suspend (DefterOzeti) -> ImageBitmap?)? = null,
) {
    var silinecek by remember { mutableStateOf<DefterOzeti?>(null) }
    val baslik = stringResource(Res.string.sekme_defterler)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(baslik, modifier = Modifier.semantics { heading() }) },
                actions = {
                    if (gizlenenSayisi > 0) {
                        TextButton(onClick = onGizlenenleriGoster) { Text(stringResource(Res.string.gizlenenleri_goster, gizlenenSayisi)) }
                    }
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
            // Hiç defter yokken boş durumdaki tek ana düğme yeter; yüzen düğme gizlenir
            if (!defterYok(durum)) {
                ExtendedFloatingActionButton(
                    onClick = onYeni,
                    icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    text = { Text(stringResource(Res.string.yeni_defter)) },
                )
            }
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
                                onHizliDisaAktar = { b -> onHizliDisaAktar(o, b) },
                                onDosyaAc = onDosyaAc,
                                onPaylas = onPaylas,
                                onUretimKapat = { onUretimKapat(o.yol) },
                                onUretimIptal = { onUretimIptal(o.yol) },
                                onListedenKaldir = { onListedenKaldir(o) },
                                kapakYukle = kapakYukle,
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
    onHizliDisaAktar: (DisaAktarmaBicimi?) -> Unit,
    onDosyaAc: (Path) -> Unit,
    onPaylas: (List<Path>) -> Unit,
    onUretimKapat: () -> Unit,
    onUretimIptal: () -> Unit,
    onListedenKaldir: () -> Unit = {},
    kapakYukle: (suspend (DefterOzeti) -> ImageBitmap?)? = null,
) {
    var menu by remember { mutableStateOf(false) }
    val disaAktarilabilir = !o.okunamadi && uretim !is UretimDurumu.Suruyor
    val bicimEtiketleri = DisaAktarmaBicimi.entries.associateWith { stringResource(Res.string.bicimle_cikti_al, bicimAdi(it)) }
    val kapak by produceState<ImageBitmap?>(null, o.yol, o.kapak) { value = kapakYukle?.invoke(o) }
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
                            if (disaAktarilabilir) {
                                add(CustomAccessibilityAction(disaAktarEtiketi) { onHizliDisaAktar(null); true })
                                for ((b, e) in bicimEtiketleri) add(CustomAccessibilityAction(e) { onHizliDisaAktar(b); true })
                            }
                            add(CustomAccessibilityAction(kaldirEtiketi) { onListedenKaldir(); true })
                            add(CustomAccessibilityAction(silEtiketi) { onSil(); true })
                        }
                    }
                    // Masaüstü: sağ tık ve Menu (Shift+F10) tuşu kartın menüsünü açar
                    .sagTiklama { menu = true }
                    .onKeyEvent { e ->
                        if (e.type == KeyEventType.KeyDown && (e.key == Key.Menu || (e.key == Key.F10 && e.isShiftPressed))) {
                            menu = true
                            true
                        } else false
                    }
                    .padding(MaterialTheme.bosluk.l),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.xs),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.m)) {
                    if (o.kapak.tur != com.vktx71.tefsirdefteri.cekirdek.KapakTuru.YOK) KapakKucukResmi(o, kapak)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.xs)) {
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
                o.sonAcilma?.let { ms ->
                    Text(stringResource(Res.string.son_acilma, yerelTarihSaat(ms)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                    }
                }
            }
            Box {
                IpucluDugme(Icons.Outlined.MoreVert, stringResource(Res.string.defter_secenekleri, o.ad), { menu = true })
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(disaAktarEtiketi) },
                        leadingIcon = { Icon(Icons.Outlined.FileUpload, contentDescription = null) },
                        enabled = disaAktarilabilir,
                        onClick = { menu = false; onHizliDisaAktar(null) },
                    )
                    // Tek seferlik belirli biçim (Python EPUB/PDF/HTML Çıktı Al)
                    for ((b, e) in bicimEtiketleri) {
                        DropdownMenuItem(
                            text = { Text(e) },
                            leadingIcon = { androidx.compose.foundation.layout.Spacer(Modifier.size(24.dp)) },
                            enabled = disaAktarilabilir,
                            onClick = { menu = false; onHizliDisaAktar(b) },
                        )
                    }
                    androidx.compose.material3.HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(kaldirEtiketi) },
                        leadingIcon = { Icon(Icons.Outlined.RemoveCircleOutline, contentDescription = null) },
                        onClick = { menu = false; onListedenKaldir() },
                    )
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

/** 2:3 oranlı kapak küçük resmi; otomatik kapakta defter adı şablonun üstüne yazılır. */
@Composable
private fun KapakKucukResmi(o: DefterOzeti, resim: ImageBitmap?) {
    Box(
        Modifier.size(width = 56.dp, height = 84.dp).clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (resim != null) {
            Image(resim, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (o.kapak.tur == com.vktx71.tefsirdefteri.cekirdek.KapakTuru.OTOMATIK && resim != null) {
            // Şablonun orta alanı açık krem renktedir: tema ne olursa olsun koyu mürekkep rengi
            // kullanılır; yazı tezhip çerçevesinin içinde kalsın diye iç boşluk bırakılır
            Text(
                o.ad, maxLines = 3, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = androidx.compose.ui.unit.TextUnit(9f, androidx.compose.ui.unit.TextUnitType.Sp),
                    lineHeight = androidx.compose.ui.unit.TextUnit(11f, androidx.compose.ui.unit.TextUnitType.Sp),
                ),
                color = KAPAK_MUREKKEBI,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
            )
        }
    }
}

/** Otomatik kapak şablonunun krem orta alanında okunaklı koyu mürekkep rengi. */
private val KAPAK_MUREKKEBI = androidx.compose.ui.graphics.Color(0xFF3A2A12)
