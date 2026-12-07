package com.vktx71.tefsirdefteri.cli

/**
 * Komut satırı seçeneği. Python sürümündeki argparse tanımlarının
 * karşılığıdır; adlar (ör. "--ayahs") aynen korunur.
 *
 * @param degerAlir false ise bayraktır ("--json").
 * @param secimler verilirse değer bunlardan biri olmalı.
 * @param tekrarlanabilir true ise aynı seçenek birden çok kez verilebilir.
 */
data class Secenek(
    val ad: String,
    val aciklama: String,
    val degerAlir: Boolean = true,
    val zorunlu: Boolean = false,
    val secimler: List<String>? = null,
    val tekrarlanabilir: Boolean = false,
    val varsayilan: String? = null,
    val metavar: String? = null,
) {
    init {
        require(ad.startsWith("--")) { "Seçenek adı -- ile başlamalı: $ad" }
    }
}

/** Sırayla verilen (adsız) argüman. */
data class Konum(val ad: String, val aciklama: String)

/** Komut ya da alt komut tanımı. */
data class KomutTanimi(
    val ad: String,
    val aciklama: String,
    val secenekler: List<Secenek> = emptyList(),
    val konumlar: List<Konum> = emptyList(),
    val altKomutlar: List<KomutTanimi> = emptyList(),
    val esAdlar: List<String> = emptyList(),
    /** Alt komut verilmezse çalışan alt komut ("pin" yalnız başına "pin list"; Python). */
    val varsayilanAlt: String? = null,
) {
    fun altKomut(ad: String): KomutTanimi? = altKomutlar.firstOrNull { it.ad == ad || ad in it.esAdlar }
    fun secenek(ad: String): Secenek? = secenekler.firstOrNull { it.ad == ad }
}

/** Kullanım hatası: eksik ya da bilinmeyen argüman. Çıkış kodu 2'dir (argparse gibi). */
class KullanimHatasi(mesaj: String, val komutYolu: List<KomutTanimi>) : Exception(mesaj)

/** Ayrıştırılmış argümanlar. */
class Argumanlar(
    /** Kök hariç komut adları, ör. ["project", "add-ayahs"]. */
    val yol: List<String>,
    private val tanim: KomutTanimi,
    private val degerler: Map<String, List<String>>,
    private val bayraklar: Set<String>,
    private val konumlar: Map<String, String>,
) {
    val komut: String get() = yol.joinToString(" ")

    /** Seçeneğin son değeri; verilmediyse varsayılanı. */
    fun deger(ad: String): String? = degerler[ad]?.lastOrNull() ?: tanim.secenek(ad)?.varsayilan

    /** Tekrarlanabilir seçeneğin bütün değerleri. */
    fun degerler(ad: String): List<String> = degerler[ad].orEmpty()

    /** Seçenek açıkça verildi mi. */
    fun verildiMi(ad: String): Boolean = ad in degerler || ad in bayraklar

    fun bayrak(ad: String): Boolean = ad in bayraklar

    fun konum(ad: String): String = konumlar.getValue(ad)

    /** Zorunlu seçeneğin değeri; ayrıştırıcı zaten denetler. */
    fun gerekli(ad: String): String = deger(ad) ?: error("Zorunlu seçenek yok: $ad")
}

sealed interface Ayristirilan {
    /** "--help" istendi ya da komut verilmedi; [yol] yardımı gösterilecek komut zinciridir. */
    data class Yardim(val yol: List<KomutTanimi>) : Ayristirilan

    /** "--version" istendi. */
    data object Surum : Ayristirilan

    data class Calistir(val argumanlar: Argumanlar) : Ayristirilan
}

/**
 * Elle yazılmış küçük argparse karşılığı. "--ad deger" ve "--ad=deger"
 * kabul edilir; "-h"/"--help" her düzeyde yardımı gösterir; "--"
 * sonrası her şey konumsal sayılır.
 */
object Ayristirici {
    const val PROGRAM = "tefsir-defteri"

    fun ayristir(kok: KomutTanimi, argv: List<String>): Ayristirilan {
        val zincir = mutableListOf(kok)
        var guncel = kok
        val degerler = linkedMapOf<String, MutableList<String>>()
        val bayraklar = linkedSetOf<String>()
        val konumlar = linkedMapOf<String, String>()
        var i = 0
        var secenekBitti = false

        fun hata(mesaj: String): Nothing = throw KullanimHatasi(mesaj, zincir.toList())

        while (i < argv.size) {
            val arg = argv[i++]
            if (!secenekBitti && (arg == "-h" || arg == "--help")) return Ayristirilan.Yardim(zincir.toList())
            if (!secenekBitti && guncel === kok && arg == "--version") return Ayristirilan.Surum
            // Python'daki üst seviye "--cli" bayrağı kabul edilir; komut satırı zaten CLI kipindedir
            if (!secenekBitti && guncel === kok && arg == "--cli") continue
            if (!secenekBitti && arg == "--") {
                secenekBitti = true
                continue
            }
            // Alt komut seçimi: seçenekler alt komuta aittir
            if (guncel.altKomutlar.isNotEmpty()) {
                if (arg.startsWith("-") && !secenekBitti) {
                    // Varsayılan alt komutu olan komutta seçenek o alt komuta aittir ("pin --json" = "pin list --json")
                    val varsayilan = guncel.varsayilanAlt?.let { guncel.altKomut(it) }
                        ?: hata("Önce komut verilmeli, seçenek değil: $arg")
                    zincir += varsayilan
                    guncel = varsayilan
                    i--
                    continue
                }
                val alt = guncel.altKomut(arg)
                    ?: hata("Bilinmeyen komut: '$arg' (seçenekler: ${guncel.altKomutlar.joinToString(", ") { it.ad }})")
                zincir += alt
                guncel = alt
                continue
            }
            if (!secenekBitti && arg.startsWith("--")) {
                val esittir = arg.indexOf('=')
                val ad = if (esittir > 0) arg.substring(0, esittir) else arg
                val s = guncel.secenek(ad) ?: hata("Tanınmayan seçenek: $ad")
                if (!s.degerAlir) {
                    if (esittir > 0) hata("$ad değer almaz")
                    bayraklar += ad
                    continue
                }
                val deger = when {
                    esittir > 0 -> arg.substring(esittir + 1)
                    i < argv.size -> argv[i++]
                    else -> hata("$ad bir değer ister")
                }
                if (s.secimler != null && deger !in s.secimler) {
                    hata("$ad için geçersiz değer: '$deger' (seçenekler: ${s.secimler.joinToString(", ")})")
                }
                val liste = degerler.getOrPut(ad) { mutableListOf() }
                if (!s.tekrarlanabilir) liste.clear()
                liste += deger
                continue
            }
            if (!secenekBitti && arg.startsWith("-") && arg.length > 1 && !arg[1].isDigit()) {
                hata("Tanınmayan seçenek: $arg")
            }
            val k = guncel.konumlar.getOrNull(konumlar.size) ?: hata("Fazla argüman: $arg")
            konumlar[k.ad] = arg
        }

        guncel.varsayilanAlt?.let { guncel.altKomut(it) }?.takeIf { guncel.altKomutlar.isNotEmpty() }?.let { alt ->
            zincir += alt
            guncel = alt
        }
        if (guncel.altKomutlar.isNotEmpty()) {
            if (guncel === kok) return Ayristirilan.Yardim(zincir.toList())
            hata("Alt komut belirtin: ${guncel.altKomutlar.joinToString(", ") { it.ad }}")
        }
        val eksik = guncel.secenekler.filter { it.zorunlu && it.ad !in degerler }.map { it.ad } +
            guncel.konumlar.filter { it.ad !in konumlar }.map { it.ad }
        if (eksik.isNotEmpty()) hata("Şu argümanlar gerekli: ${eksik.joinToString(", ")}")

        return Ayristirilan.Calistir(
            Argumanlar(zincir.drop(1).map { it.ad }, guncel, degerler, bayraklar, konumlar),
        )
    }

    fun kullanim(zincir: List<KomutTanimi>): String {
        val t = zincir.last()
        val parcalar = mutableListOf(PROGRAM)
        parcalar += zincir.drop(1).map { it.ad }
        if (t.altKomutlar.isNotEmpty()) parcalar += "<komut>"
        for (s in t.secenekler.filter { it.zorunlu }) parcalar += "${s.ad} ${s.metavarYazisi()}"
        if (t.secenekler.any { !it.zorunlu }) parcalar += "[seçenekler]"
        parcalar += t.konumlar.map { it.ad.uppercase() }
        return "Kullanım: " + parcalar.joinToString(" ")
    }

    /** argparse yardımına benzer metin. */
    fun yardimMetni(zincir: List<KomutTanimi>): String = buildString {
        val t = zincir.last()
        appendLine(kullanim(zincir))
        appendLine()
        appendLine(t.aciklama)
        if (t.altKomutlar.isNotEmpty()) {
            appendLine()
            appendLine("Komutlar:")
            val genislik = t.altKomutlar.maxOf { it.ad.length }
            for (a in t.altKomutlar) appendLine("  ${a.ad.padEnd(genislik)}  ${a.aciklama}")
        }
        if (t.konumlar.isNotEmpty()) {
            appendLine()
            appendLine("Argümanlar:")
            val genislik = t.konumlar.maxOf { it.ad.length }
            for (k in t.konumlar) appendLine("  ${k.ad.uppercase().padEnd(genislik)}  ${k.aciklama}")
        }
        appendLine()
        appendLine("Seçenekler:")
        val satirlar = t.secenekler.map { s ->
            val sol = if (s.degerAlir) "${s.ad} ${s.metavarYazisi()}" else s.ad
            val ek = buildList {
                if (s.zorunlu) add("zorunlu")
                if (s.varsayilan != null) add("varsayılan: ${s.varsayilan}")
                if (s.tekrarlanabilir) add("tekrarlanabilir")
            }
            sol to (s.aciklama + if (ek.isEmpty()) "" else " (${ek.joinToString(", ")})")
        } + listOfNotNull(
            "-h, --help" to "Bu yardımı göster",
            if (zincir.size == 1) "--version" to "Sürümü göster" else null,
        )
        val genislik = satirlar.maxOf { it.first.length }
        for ((sol, sag) in satirlar) appendLine("  ${sol.padEnd(genislik)}  $sag")
        if (zincir.size == 1) {
            appendLine()
            appendLine("Bir komutun yardımı: $PROGRAM <komut> --help. Kılavuz: $PROGRAM manual")
        }
    }.trimEnd()

    private fun Secenek.metavarYazisi(): String =
        metavar ?: secimler?.joinToString(",", "{", "}") ?: ad.removePrefix("--").uppercase().replace('-', '_')
}
