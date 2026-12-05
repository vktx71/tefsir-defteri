package com.vktx71.tefsirdefteri.kaynakdosyalari

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Compose kaynakları Android gibi \' ve \" kaçışlarını çözmez; ters eğik
 * çizgi ekrana basılır ("Don\'t move"). Dizelerde düz tırnak kullanılır.
 */
class DizeKaynaklariTest {
    @Test fun composeDizelerindeTirnakKacisiYok() {
        val kok = File("src/commonMain/composeResources")
        assertTrue(kok.isDirectory, "kaynak klasörü bulunamadı: ${kok.absolutePath}")
        val hatali = kok.walkTopDown().filter { it.isFile && it.extension == "xml" }.flatMap { f ->
            f.readLines().withIndex().filter { (_, s) -> "\\'" in s || "\\\"" in s }.map { (i, _) -> "${f.path}:${i + 1}" }
        }.toList()
        assertTrue(hatali.isEmpty(), "Kaçışlı tırnak: $hatali")
    }
}
