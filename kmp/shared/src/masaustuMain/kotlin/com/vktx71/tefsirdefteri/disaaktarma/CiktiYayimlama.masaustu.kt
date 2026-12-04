package com.vktx71.tefsirdefteri.disaaktarma

import java.nio.file.AccessDeniedException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.FileSystemException
import java.nio.file.Files
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import okio.Path

internal actual fun platformTasi(gecici: Path, hedef: Path): TasimaSonucu {
    val g = Paths.get(gecici.toString())
    val h = Paths.get(hedef.toString())
    return try {
        try {
            Files.move(g, h, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            // Atomik değiştirme yok: aynı klasörde düz değiştirme (Python os.replace)
            Files.move(g, h, StandardCopyOption.REPLACE_EXISTING)
        }
        TasimaSonucu.TAMAM
    } catch (e: AccessDeniedException) {
        TasimaSonucu.KILITLI
    } catch (e: FileSystemException) {
        // Windows: "The process cannot access the file because it is being used by another process"
        if (e.reason?.contains("another process", ignoreCase = true) == true) TasimaSonucu.KILITLI else throw e
    }
}

internal actual fun platformBekle(ms: Long) = Thread.sleep(ms)

internal actual val sistemDosyaSistemi: okio.FileSystem get() = okio.FileSystem.SYSTEM
