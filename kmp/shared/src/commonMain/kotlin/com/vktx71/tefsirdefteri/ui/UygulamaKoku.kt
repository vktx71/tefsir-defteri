package com.vktx71.tefsirdefteri.ui

import androidx.compose.runtime.saveable.listSaver
import okio.Path.Companion.toPath
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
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
import com.vktx71.tefsirdefteri.ui.tema.LocalYatayPencere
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
    data class DefterAc(val yol: Path, val eksikleriIndir: Boolean = false) : Rota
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
        val yatay = maxWidth > maxHeight
        UygulamaTemasi(
            secim = a.tema,
            dinamikRenk = a.dinamikRenk,
            yuksekKontrast = a.yuksekKontrast,
            genisEkran = pencere != PencereSinifi.DAR,
        ) {
            DilSaglayici(a.dil) {
                CompositionLocalProvider(LocalPencere provides pencere, LocalYatayPencere provides yatay) {
                    Surface(Modifier.fillMaxSize()) {
                        when (val h = k.hazirlik) {
                            HazirlikDurumu.Yukleniyor -> YukleniyorGorunumu(stringResource(Res.string.kaynaklar_hazirlaniyor))
                            is HazirlikDurumu.Hata -> HataGorunumu(h.mesaj, k::hazirla)
                            HazirlikDurumu.Hazir -> {
                                Gezinme(k)
                                com.vktx71.tefsirdefteri.ui.bilesen.YerelKaynakUyarisi(k)
                            }
                        }
                        // Açılışta sessiz güncelleme denetimi; yeni sürüm varsa pencere açılır
                        androidx.compose.runtime.LaunchedEffect(Unit) { k.guncelleme.acilistaDenetle() }
                        com.vktx71.tefsirdefteri.ui.giris.GuncellemePenceresi(k.guncelleme)
                    }
                }
            }
        }
    }
}

/**
 * Gezinme yığını sistemin saklanan durumuna yazılır; etkinlik ya da süreç
 * yeniden kurulunca açık defter ve sihirbaz yerinde kalır. Geri gelen
 * defter rotası eksikleri yeniden indirmeye başlatmaz.
 */
private val RotaKaydedici = listSaver<List<Rota>, String>(
    save = { yigin ->
        yigin.map {
            when (it) {
                Rota.Giris -> "g"
                Rota.Sihirbaz -> "s"
                is Rota.DefterAc -> "d:${it.yol}"
            }
        }
    },
    restore = { kayit ->
        kayit.mapNotNull {
            when {
                it == "g" -> Rota.Giris
                it == "s" -> Rota.Sihirbaz
                it.startsWith("d:") -> Rota.DefterAc(it.removePrefix("d:").toPath())
                else -> null
            }
        }.ifEmpty { listOf(Rota.Giris) }
    },
)

@Composable
private fun Gezinme(k: UygulamaKapsayici) {
    var yigin by rememberSaveable(stateSaver = RotaKaydedici) { mutableStateOf<List<Rota>>(listOf(Rota.Giris)) }
    fun git(r: Rota) { yigin = yigin + r }
    fun geri() { if (yigin.size > 1) yigin = yigin.dropLast(1) }
    // Dosya yöneticisinden açılan (içe aktarılan) defter doğrudan açılır
    val disaridan = k.acilacakDefter
    LaunchedEffect(disaridan) {
        k.acilacakDefteriAl()?.let { git(Rota.DefterAc(it)) }
    }

    when (val r = yigin.last()) {
        Rota.Giris -> GirisEkrani(k, onDefterAc = { git(Rota.DefterAc(it)) }, onYeniDefter = { git(Rota.Sihirbaz) })
        Rota.Sihirbaz -> SihirbazRotasi(
            k,
            onKapat = ::geri,
            // Sihirbaz yığından çıkar; geri tuşu deftere değil listeye döner
            onDefterAc = { yol, indir -> yigin = yigin.dropLast(1) + Rota.DefterAc(yol, indir) },
        )
        is Rota.DefterAc -> DefterRotasi(k, r.yol, onGeri = ::geri, eksikleriIndir = r.eksikleriIndir)
    }
}

/**
 * Giriş: her pencere genişliğinde ekranın altında gezinme çubuğu
 * (telefon, tablet ve geniş ekran aynı). Etiketler her zaman görünür.
 */
@Composable
fun GirisEkrani(k: UygulamaKapsayici, onDefterAc: (Path) -> Unit, onYeniDefter: () -> Unit) {
    var sekme by rememberSaveable { mutableStateOf(GirisSekmesi.DEFTERLER) }
    GeriTusu(etkin = sekme != GirisSekmesi.DEFTERLER) { sekme = GirisSekmesi.DEFTERLER }
    Scaffold(
        bottomBar = {
            NavigationBar {
                for (s in GirisSekmesi.entries) {
                    NavigationBarItem(
                        selected = sekme == s,
                        onClick = { sekme = s },
                        icon = { Icon(s.ikon, contentDescription = null) },
                        label = { Text(stringResource(s.ad), textAlign = androidx.compose.ui.text.style.TextAlign.Center) },
                        alwaysShowLabel = true,
                    )
                }
            }
        },
    ) { ic ->
        Box(Modifier.padding(ic).fillMaxSize()) {
            when (sekme) {
                GirisSekmesi.DEFTERLER -> DefterlerSekmesiRotasi(k, onDefterAc, onYeniDefter)
                GirisSekmesi.HIZLI_BELGE -> HizliBelgeSekmesi(k)
                GirisSekmesi.AYARLAR -> AyarlarSekmesi(k)
            }
        }
    }
}
