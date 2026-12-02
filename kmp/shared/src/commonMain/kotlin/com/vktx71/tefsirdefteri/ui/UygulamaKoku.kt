package com.vktx71.tefsirdefteri.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.kaynaklar_hazirlaniyor
import com.vktx71.tefsirdefteri.kaynaklar.sekme_ayarlar
import com.vktx71.tefsirdefteri.kaynaklar.sekme_defterler
import com.vktx71.tefsirdefteri.kaynaklar.sekme_hizli_belge
import com.vktx71.tefsirdefteri.ui.bilesen.HataGorunumu
import com.vktx71.tefsirdefteri.ui.bilesen.YukleniyorGorunumu
import com.vktx71.tefsirdefteri.ui.defter.DefterRotasi
import com.vktx71.tefsirdefteri.ui.giris.AyarlarSekmesi
import com.vktx71.tefsirdefteri.ui.giris.DefterlerSekmesiRotasi
import com.vktx71.tefsirdefteri.ui.giris.HizliBelgeSekmesi
import com.vktx71.tefsirdefteri.ui.sihirbaz.SihirbazRotasi
import com.vktx71.tefsirdefteri.ui.tema.LocalPencere
import com.vktx71.tefsirdefteri.ui.tema.PencereSinifi
import com.vktx71.tefsirdefteri.ui.tema.UygulamaTemasi
import com.vktx71.tefsirdefteri.uygulama.HazirlikDurumu
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import okio.Path
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Uygulama içi gezinme hedefleri; yığın olarak tutulur. */
sealed interface Rota {
    data object Giris : Rota
    data object Sihirbaz : Rota
    data class DefterAc(val yol: Path) : Rota
}

enum class GirisSekmesi(val ad: StringResource, val ikon: ImageVector) {
    DEFTERLER(Res.string.sekme_defterler, Icons.AutoMirrored.Outlined.LibraryBooks),
    HIZLI_BELGE(Res.string.sekme_hizli_belge, Icons.Outlined.Bolt),
    AYARLAR(Res.string.sekme_ayarlar, Icons.Outlined.Settings),
}

/**
 * Uygulamanın kökü: temayı ayarlardan kurar, pencere genişlik sınıfını
 * hesaplar ve gezinme yığınını yönetir. Etkinlik yalnız bunu çağırır.
 */
@Composable
fun UygulamaKoku(k: UygulamaKapsayici) {
    val a = k.ayarlar
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val pencere = PencereSinifi.genisliktenBul(maxWidth)
        UygulamaTemasi(
            secim = a.tema,
            dinamikRenk = a.dinamikRenk,
            yuksekKontrast = a.yuksekKontrast,
            genisEkran = pencere != PencereSinifi.DAR,
        ) {
            CompositionLocalProvider(LocalPencere provides pencere) {
                Surface(Modifier.fillMaxSize()) {
                    when (val h = k.hazirlik) {
                        HazirlikDurumu.Yukleniyor -> YukleniyorGorunumu(stringResource(Res.string.kaynaklar_hazirlaniyor))
                        is HazirlikDurumu.Hata -> HataGorunumu(h.mesaj, k::hazirla)
                        HazirlikDurumu.Hazir -> Gezinme(k)
                    }
                }
            }
        }
    }
}

@Composable
private fun Gezinme(k: UygulamaKapsayici) {
    var yigin by remember { mutableStateOf<List<Rota>>(listOf(Rota.Giris)) }
    fun git(r: Rota) { yigin = yigin + r }
    fun geri() { if (yigin.size > 1) yigin = yigin.dropLast(1) }

    when (val r = yigin.last()) {
        Rota.Giris -> GirisEkrani(k, onDefterAc = { git(Rota.DefterAc(it)) }, onYeniDefter = { git(Rota.Sihirbaz) })
        Rota.Sihirbaz -> SihirbazRotasi(
            k,
            onKapat = ::geri,
            // Sihirbaz yığından çıkar; geri tuşu deftere değil listeye döner
            onDefterAc = { yol -> yigin = yigin.dropLast(1) + Rota.DefterAc(yol) },
        )
        is Rota.DefterAc -> DefterRotasi(k, r.yol, onGeri = ::geri)
    }
}

/**
 * Giriş: dar pencerede alt gezinme çubuğu, orta ve geniş pencerede
 * soldaki gezinme rayı. Etiketler her zaman görünür.
 */
@Composable
fun GirisEkrani(k: UygulamaKapsayici, onDefterAc: (Path) -> Unit, onYeniDefter: () -> Unit) {
    var sekme by rememberSaveable { mutableStateOf(GirisSekmesi.DEFTERLER) }
    val dar = LocalPencere.current == PencereSinifi.DAR
    GeriTusu(etkin = sekme != GirisSekmesi.DEFTERLER) { sekme = GirisSekmesi.DEFTERLER }
    val icerik: @Composable () -> Unit = {
        when (sekme) {
            GirisSekmesi.DEFTERLER -> DefterlerSekmesiRotasi(k, onDefterAc, onYeniDefter)
            GirisSekmesi.HIZLI_BELGE -> HizliBelgeSekmesi(k)
            GirisSekmesi.AYARLAR -> AyarlarSekmesi(k)
        }
    }
    if (dar) {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    for (s in GirisSekmesi.entries) {
                        NavigationBarItem(
                            selected = sekme == s,
                            onClick = { sekme = s },
                            icon = { Icon(s.ikon, contentDescription = null) },
                            label = { Text(stringResource(s.ad)) },
                        )
                    }
                }
            },
        ) { ic -> Box(Modifier.padding(ic).fillMaxSize()) { icerik() } }
    } else {
        Row(Modifier.fillMaxSize()) {
            NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                for (s in GirisSekmesi.entries) {
                    NavigationRailItem(
                        selected = sekme == s,
                        onClick = { sekme = s },
                        icon = { Icon(s.ikon, contentDescription = null) },
                        label = { Text(stringResource(s.ad)) },
                        alwaysShowLabel = true,
                    )
                }
            }
            VerticalDivider()
            Box(Modifier.weight(1f)) { icerik() }
        }
    }
}
