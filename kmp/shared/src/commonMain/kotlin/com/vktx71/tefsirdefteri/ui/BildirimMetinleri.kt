package com.vktx71.tefsirdefteri.ui

import com.vktx71.tefsirdefteri.kaynaklar.Res
import com.vktx71.tefsirdefteri.kaynaklar.defter_ice_aktarilamadi
import com.vktx71.tefsirdefteri.kaynaklar.defter_ice_aktarildi
import com.vktx71.tefsirdefteri.kaynaklar.onceki_cokme
import okio.Path
import org.jetbrains.compose.resources.getString

/**
 * Compose dışından (Android etkinliği) gösterilen bildirim metinleri;
 * uygulama modülü kaynak sınıfına doğrudan erişmez.
 */
object BildirimMetinleri {
    /** Önceki çalışma çöktü; günlüğün yolu (Madde 11). */
    suspend fun oncekiCokme(gunluk: String): String = getString(Res.string.onceki_cokme, gunluk)

    /** Dosya ilişkilendirmesiyle gelen .tdp'nin içe aktarma sonucu (Madde 12). */
    suspend fun iceAktarma(sonuc: Result<Path>): String = sonuc.fold(
        { getString(Res.string.defter_ice_aktarildi, it.name) },
        { getString(Res.string.defter_ice_aktarilamadi, hataMetni(it)) },
    )
}
