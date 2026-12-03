package com.vktx71.tefsirdefteri.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import com.vktx71.tefsirdefteri.cekirdek.AyetRef
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici

/**
 * Ekran modellerinin yaşam döngüsü. Model kapsayıcıda tutulur: etkinlik
 * yeniden kurulsa da (dil, yazı ölçeği), sekme değişse de aynı nesne
 * kullanılır. Süreç sonlanırsa model, sistemin sakladığı küçük taslaktan
 * ([TaslakModeli.taslak]) yeniden kurulur.
 */
interface TaslakModeli {
    /** Yalnız kimlik ve kısa metinler: ayetler "sure:ayet", tefsirler kimlikleriyle. */
    fun taslak(): List<String>
    fun geriYukle(taslak: List<String>)
}

@Composable
fun <T : TaslakModeli> rememberTaslakModeli(k: UygulamaKapsayici, anahtar: String, yeni: () -> T): T =
    rememberSaveable(
        k, anahtar,
        saver = Saver<T, List<String>>(
            save = { it.taslak() },
            restore = { kayit ->
                // Aynı süreçte model zaten kapsayıcıdadır ve günceldir; yalnız yeni kurulursa taslaktan yüklenir
                var yeniKuruldu = false
                val m = k.ekranModeli(anahtar) { yeniKuruldu = true; yeni() }
                if (yeniKuruldu) m.geriYukle(kayit)
                m
            },
        ),
    ) { k.ekranModeli(anahtar, yeni) }

/** Ayet listesini "2:255,112:1" biçimine çevirir. */
fun ayetlerMetni(l: List<AyetRef>): String = l.joinToString(",") { "${it.sure}:${it.ayet}" }

fun ayetlerCoz(s: String): List<AyetRef> = s.split(',').mapNotNull { p ->
    val (sure, ayet) = p.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
    AyetRef(sure.toIntOrNull() ?: return@mapNotNull null, ayet.toIntOrNull() ?: return@mapNotNull null).takeIf { it.gecerli }
}

fun listeMetni(l: Collection<String>): String = l.joinToString("\u001F")

fun listeCoz(s: String): List<String> = if (s.isEmpty()) emptyList() else s.split('\u001F')
