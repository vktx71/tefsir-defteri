package com.vktx71.tefsirdefteri.ui.giris

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vktx71.tefsirdefteri.guncelleme.Guncelleme
import com.vktx71.tefsirdefteri.guncelleme.GuncellemeBilgisi
import com.vktx71.tefsirdefteri.kaynak.HttpIstemcisi
import com.vktx71.tefsirdefteri.kaynak.KtorHttpIstemcisi
import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.guncelleme_basligi
import com.vktx71.tefsirdefteri.kaynaklar.guncelleme_denetleniyor
import com.vktx71.tefsirdefteri.kaynaklar.guncelleme_guncel
import com.vktx71.tefsirdefteri.kaynaklar.guncelleme_hata
import com.vktx71.tefsirdefteri.kaynaklar.guncelleme_indiriliyor
import com.vktx71.tefsirdefteri.kaynaklar.guncelleme_kur
import com.vktx71.tefsirdefteri.kaynaklar.guncelleme_kurucu_basladi
import com.vktx71.tefsirdefteri.kaynaklar.guncelleme_notlar_yok
import com.vktx71.tefsirdefteri.kaynaklar.guncelleme_sayfayi_ac
import com.vktx71.tefsirdefteri.kaynaklar.guncelleme_sonra
import com.vktx71.tefsirdefteri.kaynaklar.guncelleme_yeni_surum
import com.vktx71.tefsirdefteri.kaynaklar.kapat
import com.vktx71.tefsirdefteri.ui.tema.bosluk
import com.vktx71.tefsirdefteri.uygulama.UygulamaKapsayici
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Güncelleme denetiminin ve kurulumunun durumu. */
sealed interface GuncellemeDurumu {
    data object Bos : GuncellemeDurumu
    data object Denetleniyor : GuncellemeDurumu
    data object Guncel : GuncellemeDurumu
    data class Var(val bilgi: GuncellemeBilgisi) : GuncellemeDurumu
    data class Indiriliyor(val bilgi: GuncellemeBilgisi, val inen: Long, val toplam: Long) : GuncellemeDurumu
    /** Kurucu başladı; uygulama kapanmalı (masaüstü kökü kapatır). */
    data object KurucuBasladi : GuncellemeDurumu
    data class Hata(val mesaj: String, val bilgi: GuncellemeBilgisi? = null) : GuncellemeDurumu
}

/**
 * Uygulama içi güncelleyici modeli (Python `update_dialog.py` ve
 * `main_window` güncelleme akışı). Açılış denetimi sessizdir: yalnız yeni
 * sürüm varsa pencere açılır; elle denetim her sonucu gösterir.
 */
class GuncellemeModeli(
    private val k: UygulamaKapsayici,
    private val http: () -> HttpIstemcisi = { KtorHttpIstemcisi() },
    private val surum: () -> String = { k.platform.surum },
) {
    var durum by mutableStateOf<GuncellemeDurumu>(GuncellemeDurumu.Bos)
        private set
    /** Pencere görünür mü; açılış denetiminde yalnız yeni sürüm varsa açılır. */
    var pencereAcik by mutableStateOf(false)
    private var acilistaDenetlendi = false
    private var is_: Job? = null

    val denetlenebilir: Boolean get() = k.platform.guncellemeDenetlenebilir

    /** Ayar açıksa oturum başına bir kez sessiz denetim. */
    fun acilistaDenetle() {
        if (acilistaDenetlendi || !k.ayarlar.guncellemeleriDenetle || !denetlenebilir) return
        // Sürüm numarası olmayan geliştirme ve test çalıştırması açılışta denetlemez
        if (Guncelleme.ayristir(surum()).isEmpty()) return
        acilistaDenetlendi = true
        baslat(sessiz = true)
    }

    /** Yardım > Güncellemeleri Denetle: sonuç her durumda gösterilir. */
    fun elleDenetle() {
        pencereAcik = true
        if (!denetlenebilir) return
        baslat(sessiz = false)
    }

    private fun baslat(sessiz: Boolean) {
        if (is_?.isActive == true) return
        durum = GuncellemeDurumu.Denetleniyor
        is_ = k.kapsam.launch {
            durum = try {
                val b = Guncelleme.denetle(http(), surum(), k.platform::kurulumAdlari)
                if (b == null) GuncellemeDurumu.Guncel else GuncellemeDurumu.Var(b)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                GuncellemeDurumu.Hata(e.message ?: e::class.simpleName.orEmpty())
            }
            // Sessiz denetimde güncel ya da hata pencere açmaz (Python gibi)
            if (!sessiz || durum is GuncellemeDurumu.Var) pencereAcik = true
        }
    }

    /** Kurulum dosyasını indirip doğrular ve kurucuyu başlatır. */
    fun kur() {
        val b = (durum as? GuncellemeDurumu.Var)?.bilgi ?: (durum as? GuncellemeDurumu.Hata)?.bilgi ?: return
        val dosya = b.kurulum ?: return
        if (is_?.isActive == true) return
        durum = GuncellemeDurumu.Indiriliyor(b, 0, dosya.boyut)
        is_ = k.kapsam.launch {
            durum = try {
                k.platform.guncellemeyiKur(dosya) { inen, toplam -> durum = GuncellemeDurumu.Indiriliyor(b, inen, toplam) }
                GuncellemeDurumu.KurucuBasladi
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                GuncellemeDurumu.Hata(e.message ?: e::class.simpleName.orEmpty(), b)
            }
        }
    }

    fun kapat() {
        if (durum is GuncellemeDurumu.Indiriliyor) is_?.cancel()
        pencereAcik = false
        if (durum !is GuncellemeDurumu.Denetleniyor && durum !is GuncellemeDurumu.KurucuBasladi) durum = GuncellemeDurumu.Bos
    }

    /** Bu kurulum dosyayı kendisi kurabilir mi. */
    fun kurulabilir(b: GuncellemeBilgisi): Boolean = b.kurulum != null && k.platform.kurulumAdlari(b.surum).isNotEmpty()
}

/** Güncelleme penceresi; kök ekranlar (Android ve masaüstü) çağırır. */
@Composable
fun GuncellemePenceresi(m: GuncellemeModeli) {
    if (!m.pencereAcik) return
    val baslik = stringResource(Res.string.guncelleme_basligi)
    val tarayici = LocalUriHandler.current
    val d = m.durum
    val bilgi = when (d) {
        is GuncellemeDurumu.Var -> d.bilgi
        is GuncellemeDurumu.Indiriliyor -> d.bilgi
        is GuncellemeDurumu.Hata -> d.bilgi
        else -> null
    }
    AlertDialog(
        onDismissRequest = m::kapat,
        title = { Text(bilgi?.let { stringResource(Res.string.guncelleme_yeni_surum, it.surum) } ?: baslik) },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(MaterialTheme.bosluk.s)) {
                val durumMetni = when (d) {
                    GuncellemeDurumu.Bos, GuncellemeDurumu.Denetleniyor -> stringResource(Res.string.guncelleme_denetleniyor)
                    GuncellemeDurumu.Guncel -> stringResource(Res.string.guncelleme_guncel)
                    is GuncellemeDurumu.Indiriliyor -> stringResource(Res.string.guncelleme_indiriliyor)
                    GuncellemeDurumu.KurucuBasladi -> stringResource(Res.string.guncelleme_kurucu_basladi)
                    is GuncellemeDurumu.Hata -> stringResource(Res.string.guncelleme_hata, d.mesaj)
                    is GuncellemeDurumu.Var -> null
                }
                if (durumMetni != null) {
                    Text(
                        durumMetni,
                        color = if (d is GuncellemeDurumu.Hata) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                if (d is GuncellemeDurumu.Denetleniyor) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (d is GuncellemeDurumu.Indiriliyor) {
                    if (d.toplam > 0) LinearProgressIndicator(progress = { (d.inen.toFloat() / d.toplam).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    else LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                if (bilgi != null) {
                    Text(
                        bilgi.notlar.ifBlank { stringResource(Res.string.guncelleme_notlar_yok) },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                    )
                }
            }
        },
        confirmButton = {
            when {
                bilgi != null && d !is GuncellemeDurumu.Indiriliyor && m.kurulabilir(bilgi) ->
                    Button(onClick = m::kur) { Text(stringResource(Res.string.guncelleme_kur)) }
                bilgi != null && d !is GuncellemeDurumu.Indiriliyor ->
                    Button(onClick = { runCatching { tarayici.openUri(bilgi.sayfaAdresi) }; m.kapat() }) { Text(stringResource(Res.string.guncelleme_sayfayi_ac)) }
                else -> TextButton(onClick = m::kapat) { Text(stringResource(Res.string.kapat)) }
            }
        },
        dismissButton = if (bilgi != null) {
            { TextButton(onClick = m::kapat) { Text(stringResource(Res.string.guncelleme_sonra)) } }
        } else null,
        modifier = Modifier.semantics { paneTitle = baslik },
    )
}
