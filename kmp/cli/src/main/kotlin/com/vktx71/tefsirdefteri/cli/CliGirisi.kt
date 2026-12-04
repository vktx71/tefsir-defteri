package com.vktx71.tefsirdefteri.cli

import java.io.File

/**
 * Masaüstü uygulamasının girişinden komut satırına geçiş (Python
 * `src/main.py`: `--cli` ya da bir alt komut verilince CLI çalışır).
 * Kurulu masaüstü paketi böylece `tefsir-defteri export ...` gibi
 * komutları pencere açmadan yürütür.
 */
object CliGirisi {
    private val YARDIM_SURUM = setOf("--help", "-h", "--version")
    private val ALT_KOMUTLAR: Set<String> by lazy {
        Tanimlar.KOK.altKomutlar.flatMap { listOf(it.ad) + it.esAdlar }.toSet()
    }

    /**
     * Argümanlar komut satırı içinse CLI'a gidecek argüman listesi, değilse
     * null (pencere açılır). Var olan dosya ya da klasör adı (defter) alt
     * komut sayılmaz.
     */
    fun cliArgumanlari(args: List<String>): List<String>? {
        val ilk = args.firstOrNull() ?: return null
        if (ilk == "--cli") return args.drop(1)
        if (ilk in YARDIM_SURUM) return args
        if (ilk in ALT_KOMUTLAR && !File(ilk).exists()) return args
        return null
    }

    /** CLI'ı çalıştırır, çıkış kodunu döndürür. */
    fun calistir(argv: List<String>): Int {
        // Kapak çizimi AWT ile yapılır; komut satırında pencere açılmaz
        System.setProperty("java.awt.headless", "true")
        return CliUygulamasi(SistemCiktisi()).calistir(argv)
    }
}
