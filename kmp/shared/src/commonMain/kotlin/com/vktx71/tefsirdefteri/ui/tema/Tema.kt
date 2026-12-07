package com.vktx71.tefsirdefteri.ui.tema

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

/** Ayarlar'daki tema seçimi. Varsayılan Koyu. */
enum class TemaSecimi { KOYU, ACIK, SISTEM }

/** Seçimin bu an koyu tema anlamına gelip gelmediği. */
@Composable
fun TemaSecimi.koyuMu(): Boolean = when (this) {
    TemaSecimi.KOYU -> true
    TemaSecimi.ACIK -> false
    TemaSecimi.SISTEM -> isSystemInDarkTheme()
}

/**
 * Platformun dinamik renk şeması (Android 12 ve üstü). Desteklenmiyorsa
 * ya da kapalıysa null döner ve marka şeması kullanılır.
 */
@Composable
expect fun platformRenkSemasi(koyu: Boolean, dinamik: Boolean): ColorScheme?

/** Platform dinamik rengi destekliyor mu; Ayarlar'da anahtarı göstermek için. */
expect val dinamikRenkDestekleniyor: Boolean

/** Dokunmatik (Android) platform mu; yardım metinleri sağ tık yerine dokunmayı anlatır. */
expect val dokunmatikPlatform: Boolean

fun markaSemasi(koyu: Boolean, yuksekKontrast: Boolean): ColorScheme = when {
    koyu && yuksekKontrast -> KaranlikYuksekKontrastSema
    koyu -> KaranlikSema
    yuksekKontrast -> AcikYuksekKontrastSema
    else -> AcikSema
}

/**
 * Uygulamanın tek tema girişi.
 *
 * Koyu/açık seçimi uygulama içinde verilir, sistemin gece moduna bağlı
 * değildir; bu yüzden gece modu olmayan Android 8 ve 9'da da Koyu ve
 * Açık geçişi sorunsuz çalışır. Yüksek kontrast istenirse dinamik renk
 * devre dışı kalır, çünkü dinamik renk kontrastı garanti etmez.
 */
@Composable
fun UygulamaTemasi(
    secim: TemaSecimi = TemaSecimi.KOYU,
    dinamikRenk: Boolean = true,
    yuksekKontrast: Boolean = false,
    genisEkran: Boolean = false,
    icerik: @Composable () -> Unit,
) {
    val koyu = secim.koyuMu()
    val sema = platformRenkSemasi(koyu, dinamikRenk && !yuksekKontrast)
        ?: markaSemasi(koyu, yuksekKontrast)
    CompositionLocalProvider(LocalBosluk provides if (genisEkran) Bosluk.Genis else Bosluk.Telefon) {
        MaterialTheme(
            colorScheme = sema,
            typography = UygulamaYazisi,
            shapes = UygulamaSekilleri,
            content = icerik,
        )
    }
}
