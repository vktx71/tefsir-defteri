package com.vktx71.tefsirdefteri.masaustu

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.ptr.IntByReference

/**
 * Windows paket kimliği (Python `windows_package.is_msix_package`):
 * işlem MSIX/AppX kimliğiyle çalışıyorsa güncellemeleri mağaza yönetir.
 * Dosya yolu ya da ortam değişkeni tahminine dayanmaz.
 */
internal object WindowsPaketi {
    private interface Kernel32 : Library {
        fun GetCurrentPackageFullName(uzunluk: IntByReference, ad: CharArray?): Int
    }

    /** Kimlik varsa boş tampon için ERROR_INSUFFICIENT_BUFFER (122) döner; yoksa APPMODEL_ERROR_NO_PACKAGE (15700). */
    fun msixMi(): Boolean {
        if (!System.getProperty("os.name").orEmpty().startsWith("Windows")) return false
        return runCatching {
            val k = Native.load("kernel32", Kernel32::class.java)
            k.GetCurrentPackageFullName(IntByReference(0), null) in setOf(0, 122)
        }.getOrDefault(false)
    }
}
