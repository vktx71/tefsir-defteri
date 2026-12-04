package com.vktx71.tefsirdefteri.kaynak

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

internal actual object PlatformKodlama {
    private fun bul(ad: String): Charset? = try {
        if (Charset.isSupported(ad)) Charset.forName(ad) else null
    } catch (_: IllegalArgumentException) {
        null
    }

    actual fun destekleniyor(ad: String): Boolean = bul(ad) != null

    actual fun coz(bayt: ByteArray, ad: String, kati: Boolean): String? {
        val cs = bul(ad) ?: return null
        val eylem = if (kati) CodingErrorAction.REPORT else CodingErrorAction.REPLACE
        return try {
            cs.newDecoder().onMalformedInput(eylem).onUnmappableCharacter(eylem).decode(ByteBuffer.wrap(bayt)).toString()
        } catch (_: CharacterCodingException) {
            null
        }
    }
}
