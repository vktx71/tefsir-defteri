package com.vktx71.tefsirdefteri.uygulama

import okio.FileSystem
import okio.Path
import okio.buffer

/**
 * Yakalanmayan istisnaların yazıldığı günlük (Python main.py
 * `_log_uncaught`): `hata-gunlugu.txt`, 512 KB'ı aşınca baştan başlar.
 * Her kayıt "--- <zaman>" satırıyla açılır. Yazılamazsa null döner.
 */
class HataGunlugu(private val fs: FileSystem, val yol: Path) {
    companion object {
        const val DOSYA_ADI = "hata-gunlugu.txt"
        const val SINIR = 512L * 1024
    }

    fun yaz(zaman: String, metin: String): Path? = try {
        yol.parent?.let { fs.createDirectories(it) }
        if ((fs.metadataOrNull(yol)?.size ?: 0L) > SINIR) fs.delete(yol, mustExist = false)
        fs.appendingSink(yol).buffer().use { s ->
            s.writeUtf8("--- $zaman\n")
            s.writeUtf8(if (metin.endsWith("\n")) metin else "$metin\n")
        }
        yol
    } catch (_: Exception) {
        null
    }
}
