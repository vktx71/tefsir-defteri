package com.vktx71.tefsirdefteri.masaustu

import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.swing.Swing
import kotlinx.coroutines.withContext

/**
 * Sistem dosya seçicisi. Dosya için AWT seçicisi (Windows'ta yerli
 * pencere), klasör için Swing seçicisi kullanılır; ikisi de kalıcı
 * (modal) açılır ve olay döngüsünü kilitlemez.
 */
class DosyaSecici(private val pencere: () -> Frame?) {
    suspend fun sec(baslik: String, uzantilar: List<String>, klasorMu: Boolean): File? = withContext(Dispatchers.Swing) {
        if (klasorMu) {
            val s = JFileChooser().apply {
                dialogTitle = baslik
                fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                isAcceptAllFileFilterUsed = false
            }
            if (s.showOpenDialog(pencere()) == JFileChooser.APPROVE_OPTION) s.selectedFile else null
        } else if (uzantilar.isNotEmpty() && System.getProperty("os.name").orEmpty().lowercase().startsWith("windows")) {
            val d = FileDialog(pencere(), baslik, FileDialog.LOAD).apply {
                file = uzantilar.joinToString(";") { "*.$it" }
                setFilenameFilter { _, ad -> uzantilar.any { ad.lowercase().endsWith(".$it") } }
                isVisible = true
            }
            d.file?.let { File(d.directory, it) }
        } else {
            // Linux'ta AWT seçicisi süzgeci göstermez; Swing seçicisi uzantı süzgeciyle açılır
            val s = JFileChooser().apply {
                dialogTitle = baslik
                if (uzantilar.isNotEmpty()) {
                    fileFilter = FileNameExtensionFilter(uzantilar.joinToString(", ") { it.uppercase() }, *uzantilar.toTypedArray())
                }
            }
            if (s.showOpenDialog(pencere()) == JFileChooser.APPROVE_OPTION) s.selectedFile else null
        }
    }
}
