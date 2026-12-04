package com.vktx71.tefsirdefteri.cekirdek

/** Surenin indiği yer. Masaüstü sureler.json içindeki "mekki" ve "medeni" değerleri. */
enum class Nuzul(val jsonDegeri: String) { MEKKI("mekki"), MEDENI("medeni") }

/**
 * Tek sure bilgisi.
 *
 * [ad] arayüzde gösterilen Türkçe yazımdır; [masaustuAdi] masaüstü
 * uygulamasının config/sureler.json dosyasındaki ASCII yazımdır ve
 * aramada da kullanılır.
 */
data class Sure(
    val no: Int,
    val ad: String,
    val masaustuAdi: String,
    val ayetSayisi: Int,
    val nuzul: Nuzul,
    val takmaAdlar: List<String> = emptyList(),
) {
    val ayetAraligi: IntRange get() = 1..ayetSayisi

    /** İngilizce arayüzde gösterilen yaygın Latin yazımı. */
    val ingilizceAd: String get() = Sureler.INGILIZCE_ADLAR[no - 1]

    /** Arapça arayüzde gösterilen Arapça adı. */
    val arapcaAd: String get() = Sureler.ARAPCA_ADLAR[no - 1]

    /** Arayüz dilindeki adı ([Sureler.gorunumDili]); Türkçede [ad]. */
    val gorunenAd: String get() = when (Sureler.gorunumDili) {
        "en" -> ingilizceAd
        "ar" -> arapcaAd
        else -> ad
    }

    fun ayetler(): List<AyetRef> = ayetAraligi.map { AyetRef(no, it) }
}

/** 114 sure ve ayet sayıları; masaüstü config/sureler.json ile birebir aynıdır. */
object Sureler {
    const val SURE_SAYISI: Int = 114
    const val TOPLAM_AYET: Int = 6236

    /**
     * Arayüz dili etiketi ("tr", "en", "ar"); sure adları bu dilde
     * gösterilir. Arayüz dili değişince dil sağlayıcı günceller.
     */
    var gorunumDili: String = "tr"

    internal val INGILIZCE_ADLAR: List<String> = listOf(
        "Al-Fatihah",
        "Al-Baqarah",
        "Al Imran",
        "An-Nisa",
        "Al-Ma'idah",
        "Al-An'am",
        "Al-A'raf",
        "Al-Anfal",
        "At-Tawbah",
        "Yunus",
        "Hud",
        "Yusuf",
        "Ar-Ra'd",
        "Ibrahim",
        "Al-Hijr",
        "An-Nahl",
        "Al-Isra",
        "Al-Kahf",
        "Maryam",
        "Ta-Ha",
        "Al-Anbiya",
        "Al-Hajj",
        "Al-Mu'minun",
        "An-Nur",
        "Al-Furqan",
        "Ash-Shu'ara",
        "An-Naml",
        "Al-Qasas",
        "Al-Ankabut",
        "Ar-Rum",
        "Luqman",
        "As-Sajdah",
        "Al-Ahzab",
        "Saba",
        "Fatir",
        "Ya-Sin",
        "As-Saffat",
        "Sad",
        "Az-Zumar",
        "Ghafir",
        "Fussilat",
        "Ash-Shura",
        "Az-Zukhruf",
        "Ad-Dukhan",
        "Al-Jathiyah",
        "Al-Ahqaf",
        "Muhammad",
        "Al-Fath",
        "Al-Hujurat",
        "Qaf",
        "Adh-Dhariyat",
        "At-Tur",
        "An-Najm",
        "Al-Qamar",
        "Ar-Rahman",
        "Al-Waqi'ah",
        "Al-Hadid",
        "Al-Mujadilah",
        "Al-Hashr",
        "Al-Mumtahanah",
        "As-Saff",
        "Al-Jumu'ah",
        "Al-Munafiqun",
        "At-Taghabun",
        "At-Talaq",
        "At-Tahrim",
        "Al-Mulk",
        "Al-Qalam",
        "Al-Haqqah",
        "Al-Ma'arij",
        "Nuh",
        "Al-Jinn",
        "Al-Muzzammil",
        "Al-Muddaththir",
        "Al-Qiyamah",
        "Al-Insan",
        "Al-Mursalat",
        "An-Naba",
        "An-Nazi'at",
        "Abasa",
        "At-Takwir",
        "Al-Infitar",
        "Al-Mutaffifin",
        "Al-Inshiqaq",
        "Al-Buruj",
        "At-Tariq",
        "Al-A'la",
        "Al-Ghashiyah",
        "Al-Fajr",
        "Al-Balad",
        "Ash-Shams",
        "Al-Layl",
        "Ad-Duha",
        "Ash-Sharh",
        "At-Tin",
        "Al-Alaq",
        "Al-Qadr",
        "Al-Bayyinah",
        "Az-Zalzalah",
        "Al-Adiyat",
        "Al-Qari'ah",
        "At-Takathur",
        "Al-Asr",
        "Al-Humazah",
        "Al-Fil",
        "Quraysh",
        "Al-Ma'un",
        "Al-Kawthar",
        "Al-Kafirun",
        "An-Nasr",
        "Al-Masad",
        "Al-Ikhlas",
        "Al-Falaq",
        "An-Nas",
    )

    internal val ARAPCA_ADLAR: List<String> = listOf(
        "الفاتحة",
        "البقرة",
        "آل عمران",
        "النساء",
        "المائدة",
        "الأنعام",
        "الأعراف",
        "الأنفال",
        "التوبة",
        "يونس",
        "هود",
        "يوسف",
        "الرعد",
        "إبراهيم",
        "الحجر",
        "النحل",
        "الإسراء",
        "الكهف",
        "مريم",
        "طه",
        "الأنبياء",
        "الحج",
        "المؤمنون",
        "النور",
        "الفرقان",
        "الشعراء",
        "النمل",
        "القصص",
        "العنكبوت",
        "الروم",
        "لقمان",
        "السجدة",
        "الأحزاب",
        "سبأ",
        "فاطر",
        "يس",
        "الصافات",
        "ص",
        "الزمر",
        "غافر",
        "فصلت",
        "الشورى",
        "الزخرف",
        "الدخان",
        "الجاثية",
        "الأحقاف",
        "محمد",
        "الفتح",
        "الحجرات",
        "ق",
        "الذاريات",
        "الطور",
        "النجم",
        "القمر",
        "الرحمن",
        "الواقعة",
        "الحديد",
        "المجادلة",
        "الحشر",
        "الممتحنة",
        "الصف",
        "الجمعة",
        "المنافقون",
        "التغابن",
        "الطلاق",
        "التحريم",
        "الملك",
        "القلم",
        "الحاقة",
        "المعارج",
        "نوح",
        "الجن",
        "المزمل",
        "المدثر",
        "القيامة",
        "الإنسان",
        "المرسلات",
        "النبأ",
        "النازعات",
        "عبس",
        "التكوير",
        "الانفطار",
        "المطففين",
        "الانشقاق",
        "البروج",
        "الطارق",
        "الأعلى",
        "الغاشية",
        "الفجر",
        "البلد",
        "الشمس",
        "الليل",
        "الضحى",
        "الشرح",
        "التين",
        "العلق",
        "القدر",
        "البينة",
        "الزلزلة",
        "العاديات",
        "القارعة",
        "التكاثر",
        "العصر",
        "الهمزة",
        "الفيل",
        "قريش",
        "الماعون",
        "الكوثر",
        "الكافرون",
        "النصر",
        "المسد",
        "الإخلاص",
        "الفلق",
        "الناس",
    )

    val hepsi: List<Sure> = listOf(
    Sure(1, "Fâtiha", "Fatiha", 7, Nuzul.MEKKI),
    Sure(2, "Bakara", "Bakara", 286, Nuzul.MEDENI),
    Sure(3, "Âl-i İmrân", "Al-i Imran", 200, Nuzul.MEDENI),
    Sure(4, "Nisâ", "Nisa", 176, Nuzul.MEDENI),
    Sure(5, "Mâide", "Maide", 120, Nuzul.MEDENI),
    Sure(6, "En'âm", "En'am", 165, Nuzul.MEKKI),
    Sure(7, "A'râf", "A'raf", 206, Nuzul.MEKKI),
    Sure(8, "Enfâl", "Enfal", 75, Nuzul.MEDENI),
    Sure(9, "Tevbe", "Tevbe", 129, Nuzul.MEDENI, takmaAdlar = listOf("Tövbe", "Berâe")),
    Sure(10, "Yûnus", "Yunus", 109, Nuzul.MEKKI),
    Sure(11, "Hûd", "Hud", 123, Nuzul.MEKKI),
    Sure(12, "Yûsuf", "Yusuf", 111, Nuzul.MEKKI),
    Sure(13, "Ra'd", "Ra'd", 43, Nuzul.MEDENI),
    Sure(14, "İbrâhîm", "Ibrahim", 52, Nuzul.MEKKI),
    Sure(15, "Hicr", "Hicr", 99, Nuzul.MEKKI),
    Sure(16, "Nahl", "Nahl", 128, Nuzul.MEKKI),
    Sure(17, "İsrâ", "Isra", 111, Nuzul.MEKKI, takmaAdlar = listOf("Benî İsrâil")),
    Sure(18, "Kehf", "Kehf", 110, Nuzul.MEKKI),
    Sure(19, "Meryem", "Meryem", 98, Nuzul.MEKKI),
    Sure(20, "Tâhâ", "Taha", 135, Nuzul.MEKKI, takmaAdlar = listOf("Taha")),
    Sure(21, "Enbiyâ", "Enbiya", 112, Nuzul.MEKKI),
    Sure(22, "Hac", "Hac", 78, Nuzul.MEDENI),
    Sure(23, "Mü'minûn", "Mu'minun", 118, Nuzul.MEKKI, takmaAdlar = listOf("Müminun")),
    Sure(24, "Nûr", "Nur", 64, Nuzul.MEDENI),
    Sure(25, "Furkân", "Furkan", 77, Nuzul.MEKKI),
    Sure(26, "Şuarâ", "Suara", 227, Nuzul.MEKKI),
    Sure(27, "Neml", "Neml", 93, Nuzul.MEKKI),
    Sure(28, "Kasas", "Kasas", 88, Nuzul.MEKKI),
    Sure(29, "Ankebût", "Ankebut", 69, Nuzul.MEKKI),
    Sure(30, "Rûm", "Rum", 60, Nuzul.MEKKI),
    Sure(31, "Lokmân", "Lokman", 34, Nuzul.MEKKI),
    Sure(32, "Secde", "Secde", 30, Nuzul.MEKKI),
    Sure(33, "Ahzâb", "Ahzab", 73, Nuzul.MEDENI),
    Sure(34, "Sebe'", "Sebe", 54, Nuzul.MEKKI),
    Sure(35, "Fâtır", "Fatir", 45, Nuzul.MEKKI),
    Sure(36, "Yâsîn", "Yasin", 83, Nuzul.MEKKI, takmaAdlar = listOf("Yasin")),
    Sure(37, "Sâffât", "Saffat", 182, Nuzul.MEKKI),
    Sure(38, "Sâd", "Sad", 88, Nuzul.MEKKI),
    Sure(39, "Zümer", "Zumer", 75, Nuzul.MEKKI),
    Sure(40, "Mü'min", "Mu'min", 85, Nuzul.MEKKI, takmaAdlar = listOf("Gâfir")),
    Sure(41, "Fussilet", "Fussilet", 54, Nuzul.MEKKI, takmaAdlar = listOf("Hâmîm Secde")),
    Sure(42, "Şûrâ", "Sura", 53, Nuzul.MEKKI),
    Sure(43, "Zuhruf", "Zuhruf", 89, Nuzul.MEKKI),
    Sure(44, "Duhân", "Duhan", 59, Nuzul.MEKKI),
    Sure(45, "Câsiye", "Casiye", 37, Nuzul.MEKKI),
    Sure(46, "Ahkâf", "Ahkaf", 35, Nuzul.MEKKI),
    Sure(47, "Muhammed", "Muhammed", 38, Nuzul.MEDENI),
    Sure(48, "Fetih", "Fetih", 29, Nuzul.MEDENI),
    Sure(49, "Hucurât", "Hucurat", 18, Nuzul.MEDENI),
    Sure(50, "Kâf", "Kaf", 45, Nuzul.MEKKI),
    Sure(51, "Zâriyât", "Zariyat", 60, Nuzul.MEKKI),
    Sure(52, "Tûr", "Tur", 49, Nuzul.MEKKI),
    Sure(53, "Necm", "Necm", 62, Nuzul.MEKKI),
    Sure(54, "Kamer", "Kamer", 55, Nuzul.MEKKI),
    Sure(55, "Rahmân", "Rahman", 78, Nuzul.MEDENI),
    Sure(56, "Vâkıa", "Vakia", 96, Nuzul.MEKKI),
    Sure(57, "Hadîd", "Hadid", 29, Nuzul.MEDENI),
    Sure(58, "Mücâdele", "Mucadele", 22, Nuzul.MEDENI),
    Sure(59, "Haşr", "Hasr", 24, Nuzul.MEDENI),
    Sure(60, "Mümtehine", "Mumtehine", 13, Nuzul.MEDENI),
    Sure(61, "Saf", "Saf", 14, Nuzul.MEDENI),
    Sure(62, "Cuma", "Cuma", 11, Nuzul.MEDENI),
    Sure(63, "Münâfikûn", "Munafikun", 11, Nuzul.MEDENI),
    Sure(64, "Tegâbün", "Tegabun", 18, Nuzul.MEDENI),
    Sure(65, "Talâk", "Talak", 12, Nuzul.MEDENI),
    Sure(66, "Tahrîm", "Tahrim", 12, Nuzul.MEDENI),
    Sure(67, "Mülk", "Mulk", 30, Nuzul.MEKKI),
    Sure(68, "Kalem", "Kalem", 52, Nuzul.MEKKI),
    Sure(69, "Hâkka", "Hakka", 52, Nuzul.MEKKI),
    Sure(70, "Meâric", "Mearic", 44, Nuzul.MEKKI),
    Sure(71, "Nûh", "Nuh", 28, Nuzul.MEKKI),
    Sure(72, "Cin", "Cin", 28, Nuzul.MEKKI),
    Sure(73, "Müzzemmil", "Muzzemmil", 20, Nuzul.MEKKI),
    Sure(74, "Müddessir", "Muddessir", 56, Nuzul.MEKKI),
    Sure(75, "Kıyâme", "Kiyame", 40, Nuzul.MEKKI),
    Sure(76, "İnsân", "Insan", 31, Nuzul.MEDENI, takmaAdlar = listOf("Dehr")),
    Sure(77, "Mürselât", "Murselat", 50, Nuzul.MEKKI),
    Sure(78, "Nebe'", "Nebe", 40, Nuzul.MEKKI),
    Sure(79, "Nâziât", "Naziat", 46, Nuzul.MEKKI),
    Sure(80, "Abese", "Abese", 42, Nuzul.MEKKI),
    Sure(81, "Tekvîr", "Tekvir", 29, Nuzul.MEKKI),
    Sure(82, "İnfitâr", "Infitar", 19, Nuzul.MEKKI),
    Sure(83, "Mutaffifîn", "Mutaffifin", 36, Nuzul.MEKKI),
    Sure(84, "İnşikâk", "Insikak", 25, Nuzul.MEKKI),
    Sure(85, "Bürûc", "Buruc", 22, Nuzul.MEKKI),
    Sure(86, "Târık", "Tarik", 17, Nuzul.MEKKI),
    Sure(87, "A'lâ", "A'la", 19, Nuzul.MEKKI),
    Sure(88, "Gâşiye", "Gasiye", 26, Nuzul.MEKKI),
    Sure(89, "Fecr", "Fecr", 30, Nuzul.MEKKI),
    Sure(90, "Beled", "Beled", 20, Nuzul.MEKKI),
    Sure(91, "Şems", "Sems", 15, Nuzul.MEKKI),
    Sure(92, "Leyl", "Leyl", 21, Nuzul.MEKKI),
    Sure(93, "Duhâ", "Duha", 11, Nuzul.MEKKI),
    Sure(94, "İnşirâh", "Insirah", 8, Nuzul.MEKKI, takmaAdlar = listOf("Şerh")),
    Sure(95, "Tîn", "Tin", 8, Nuzul.MEKKI),
    Sure(96, "Alak", "Alak", 19, Nuzul.MEKKI),
    Sure(97, "Kadr", "Kadir", 5, Nuzul.MEKKI, takmaAdlar = listOf("Kadir")),
    Sure(98, "Beyyine", "Beyyine", 8, Nuzul.MEDENI),
    Sure(99, "Zilzâl", "Zilzal", 8, Nuzul.MEDENI),
    Sure(100, "Âdiyât", "Adiyat", 11, Nuzul.MEKKI),
    Sure(101, "Kâria", "Karia", 11, Nuzul.MEKKI),
    Sure(102, "Tekâsür", "Tekasur", 8, Nuzul.MEKKI),
    Sure(103, "Asr", "Asr", 3, Nuzul.MEKKI),
    Sure(104, "Hümeze", "Humeze", 9, Nuzul.MEKKI),
    Sure(105, "Fîl", "Fil", 5, Nuzul.MEKKI),
    Sure(106, "Kureyş", "Kureys", 4, Nuzul.MEKKI),
    Sure(107, "Mâûn", "Maun", 7, Nuzul.MEKKI),
    Sure(108, "Kevser", "Kevser", 3, Nuzul.MEKKI),
    Sure(109, "Kâfirûn", "Kafirun", 6, Nuzul.MEKKI),
    Sure(110, "Nasr", "Nasr", 3, Nuzul.MEDENI),
    Sure(111, "Tebbet", "Tebbet", 5, Nuzul.MEKKI, takmaAdlar = listOf("Leheb", "Mesed")),
    Sure(112, "İhlâs", "Ihlas", 4, Nuzul.MEKKI),
    Sure(113, "Felak", "Felak", 5, Nuzul.MEKKI),
    Sure(114, "Nâs", "Nas", 6, Nuzul.MEKKI),
    )

    /** Sure numarasıyla bul; 1-114 dışında null. */
    fun bul(no: Int): Sure? = hepsi.getOrNull(no - 1)

    fun ayetSayisi(sure: Int): Int? = bul(sure)?.ayetSayisi

    /** Sure ve ayet çifti gerçekten var mı. */
    fun gecerliMi(sure: Int, ayet: Int): Boolean {
        val s = bul(sure) ?: return false
        return ayet in s.ayetAraligi
    }

    fun gecerliMi(ref: AyetRef): Boolean = gecerliMi(ref.sure, ref.ayet)

    private val aramaAnahtarlari: List<Pair<String, Sure>> by lazy {
        hepsi.flatMap { sure ->
            (listOf(sure.ad, sure.masaustuAdi, sure.ingilizceAd) + sure.takmaAdlar)
                .map { aramaIcinSadelestir(it) to sure }
                .distinctBy { it.first }
        }
    }

    /** İngilizce adın "Al-", "An-", "Ash-" takısı olmadan biçimi ("Baqarah"); yalnız tam eşleşmede kullanılır. */
    private val takisizAnahtarlar: List<Pair<String, Sure>> by lazy {
        hepsi.map { aramaIcinSadelestir(it.ingilizceAd.replace(Regex("^A[a-z]{1,2}-"), "")) to it }
    }

    /**
     * Sure adından arama. Önce tam eşleşme, sonra baş eşleşmesi denenir.
     * Büyük küçük harf, şapka, Türkçe harf ve kesme işareti önemsizdir:
     * "Âl-i İmrân", "al-i imran", "aliimran" aynı sureyi bulur.
     * Birden fazla sure eşleşirse hepsi döner (örnek "fat").
     */
    fun adlaAra(metin: String): List<Sure> {
        // Arapça ad: hareke ve boşluk dışı tam ya da baş eşleşmesi
        val arapca = metin.trim().filter { it.isLetter() && it.code in 0x0600..0x06FF }
        if (arapca.isNotEmpty()) {
            fun sade(a: String) = a.filter { it.isLetter() && it.code in 0x0600..0x06FF }.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
            val a = sade(arapca)
            val adaylar = hepsi.map { sade(it.arapcaAd) to it }
            return adaylar.filter { it.first == a || it.first == "ال$a" }.map { it.second }.ifEmpty {
                adaylar.filter { it.first.startsWith(a) || it.first.startsWith("ال$a") }.map { it.second }
            }
        }
        val anahtar = aramaIcinSadelestir(metin)
        if (anahtar.isEmpty()) return emptyList()
        val tam = (aramaAnahtarlari + takisizAnahtarlar).filter { it.first == anahtar }.map { it.second }.distinct()
        if (tam.isNotEmpty()) return tam
        return aramaAnahtarlari.filter { it.first.startsWith(anahtar) }.map { it.second }.distinct()
    }
}

/**
 * Aramada kullanılan sade biçim: Türkçe küçük harf, şapka ve Türkçe harfler
 * ASCII karşılığına, harf ve rakam dışındaki her şey atılır.
 */
fun aramaIcinSadelestir(metin: String): String {
    val sb = StringBuilder(metin.length)
    for (ch in metin) {
        val donusum = when (ch) {
            'İ', 'I', 'ı', 'î', 'Î', 'ï' -> 'i'
            'Ş', 'ş' -> 's'
            'Ç', 'ç' -> 'c'
            'Ğ', 'ğ' -> 'g'
            'Ö', 'ö', 'ô' -> 'o'
            'Ü', 'ü', 'û', 'Û' -> 'u'
            'Â', 'â', 'á', 'à', 'ä' -> 'a'
            'é', 'è', 'ê', 'É' -> 'e'
            else -> ch.lowercaseChar()
        }
        if (donusum in 'a'..'z' || donusum in '0'..'9') sb.append(donusum)
    }
    return sb.toString()
}
