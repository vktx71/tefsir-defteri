package com.vktx71.tefsirdefteri.disaaktarma

internal actual fun hamSikistir(veri: ByteArray): ByteArray = jvmHamSikistir(veri)

internal fun jvmHamSikistir(veri: ByteArray): ByteArray {
    val d = java.util.zip.Deflater(java.util.zip.Deflater.BEST_COMPRESSION, true)
    try {
        d.setInput(veri)
        d.finish()
        val cikti = java.io.ByteArrayOutputStream(veri.size / 2 + 64)
        val tampon = ByteArray(64 * 1024)
        while (!d.finished()) {
            val n = d.deflate(tampon)
            cikti.write(tampon, 0, n)
        }
        return cikti.toByteArray()
    } finally {
        d.end()
    }
}
