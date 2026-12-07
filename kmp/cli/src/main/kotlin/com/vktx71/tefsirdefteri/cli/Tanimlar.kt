package com.vktx71.tefsirdefteri.cli

/**
 * Komut ağacı. Adlar ve bayraklar Python sürümünün (src/cli.py)
 * argparse tanımlarıyla aynıdır; kullanıcı alışkanlığı bozulmasın.
 */
object Tanimlar {
    private val JSON = Secenek("--json", "JSON çıktı", degerAlir = false)
    private val PROJE = Secenek("--project", "TDP dosya yolu, defter klasörü ya da defter adı", zorunlu = true)
    private val INDIRME_YOK = Secenek("--no-download", "İndirme yapma", degerAlir = false)
    private val GRUPLAMA = listOf("tefsir", "ayet")

    private val new = KomutTanimi(
        "new", "Yeni proje oluştur",
        listOf(
            Secenek("--name", "Proje adı", zorunlu = true),
            Secenek("--ayahs", "Ayet belirtimi. Örnek: \"1\" veya \"2:255;112:1-4\"", varsayilan = "*"),
            Secenek("--surah", "(Eski biçim) Tek sure numarası; --ayahs o sure içinde yorumlanır"),
            Secenek("--tafsirs", "Tefsir kimlik listesi (virgüllü). Boşsa sabit liste kullanılır"),
            Secenek("--description", "Proje açıklaması", varsayilan = ""),
            Secenek("--path", "Defterlerin kök klasörü (varsayılan: uygulamanın Defterler klasörü)"),
            Secenek("--grouping", "Gruplama modu (varsayılan: ayarlardaki varsayılan gruplama)", secimler = GRUPLAMA),
            Secenek("--cover", "Kapak: \"auto\", \"yok\" veya resim dosyası yolu", varsayilan = "auto"),
            Secenek("--no-download", "Oluşturduktan sonra indirme yapma", degerAlir = false),
        ),
    )

    private val recent = KomutTanimi("recent", "Projeleri listele", listOf(JSON), esAdlar = listOf("list", "liste"))
    private val sources = KomutTanimi("sources", "Kaynak listesini göster", listOf(JSON))
    private val tafsirs = KomutTanimi(
        "tafsirs", "Tefsir listesini göster",
        listOf(
            Secenek("--source", "Yalnızca bu kaynağın tefsirleri"),
            Secenek("--pinned", "Yalnızca sabit tefsirler", degerAlir = false),
            Secenek("--language", "Yalnızca bu dildeki tefsirler (tr, ar, en, ur ...)"),
            JSON,
        ),
    )
    private val surahs = KomutTanimi("surahs", "Sure listesini göster", listOf(JSON))

    private val kaynak = KomutTanimi(
        "kaynak", "Yerel kaynak ekle, sil, listele",
        altKomutlar = listOf(
            KomutTanimi("listele", "Yerel kaynakları göster", listOf(JSON)),
            KomutTanimi(
                "ekle", "Yerel depo ekle (klasör yerinde bağlanır, taşınmamalı; ZIP uygulamanın klasörüne açılır)",
                listOf(Secenek("--yerel", "Kökünde tefsir-kunye.json bulunan depo dizini ya da ZIP dosyası", zorunlu = true)),
            ),
            KomutTanimi("sil", "Yerel kaynağı kayıttan çıkar", konumlar = listOf(Konum("id", "Kaynak kimliği (örn. 100)"))),
        ),
    )

    private val pin = KomutTanimi(
        "pin", "Sabit tefsir listesi işlemleri (yalnız \"pin\": listeler)",
        varsayilanAlt = "list",
        altKomutlar = listOf(
            KomutTanimi("list", "Sabit tefsirleri göster", listOf(JSON)),
            KomutTanimi("add", "Tefsir sabitle", konumlar = listOf(Konum("ids", "Tefsir kimlik listesi (virgüllü)"))),
            KomutTanimi("remove", "Sabitten çıkar", konumlar = listOf(Konum("ids", "Tefsir kimlik listesi (virgüllü)"))),
        ),
    )

    private val project = KomutTanimi(
        "project", "Proje işlemleri",
        altKomutlar = listOf(
            KomutTanimi("info", "Proje bilgilerini göster", listOf(PROJE, JSON)),
            KomutTanimi(
                "set", "Proje ayarlarını değiştir",
                listOf(
                    PROJE,
                    Secenek("--name", "Yeni proje adı"),
                    Secenek("--description", "Yeni açıklama"),
                    Secenek("--grouping", "Gruplama modu", secimler = GRUPLAMA),
                    Secenek("--cover", "\"auto\", \"yok\" veya resim dosyası yolu"),
                ),
            ),
            KomutTanimi(
                "add-ayahs", "Ayet ekle",
                listOf(PROJE, Secenek("--ayahs", "Ayet belirtimi", zorunlu = true), INDIRME_YOK),
            ),
            KomutTanimi("remove-ayahs", "Ayet çıkar", listOf(PROJE, Secenek("--ayahs", "Ayet belirtimi", zorunlu = true))),
            KomutTanimi(
                "add-tafsirs", "Tefsir ekle",
                listOf(PROJE, Secenek("--tafsirs", "Tefsir kimlik listesi (boşsa sabit liste)"), INDIRME_YOK),
            ),
            KomutTanimi("remove-tafsirs", "Tefsir çıkar", listOf(PROJE, Secenek("--tafsirs", "Tefsir kimlik listesi", zorunlu = true))),
            KomutTanimi(
                "order", "Tefsir sıralaması",
                listOf(PROJE, Secenek("--tafsirs", "Tüm proje tefsirleri, istenen sırada", zorunlu = true)),
            ),
            KomutTanimi(
                "ignore", "Ayetleri bir tefsir için listeleme dışı bırak",
                listOf(PROJE, Secenek("--tafsir", "Tefsir kimliği", zorunlu = true), Secenek("--ayahs", "Ayet belirtimi", zorunlu = true)),
            ),
            KomutTanimi(
                "unignore", "Listeleme dışı kaydını geri al",
                listOf(PROJE, Secenek("--tafsir", "Tefsir kimliği", zorunlu = true), Secenek("--ayahs", "Ayet belirtimi", zorunlu = true)),
            ),
            KomutTanimi("download", "Projenin eksik içeriklerini indir", listOf(PROJE)),
            KomutTanimi(
                "delete", "Projeyi ve dizinini kalıcı olarak sil",
                listOf(PROJE, Secenek("--yes", "Onay sormadan sil", degerAlir = false)),
            ),
        ),
    )

    private val crossref = KomutTanimi(
        "crossref", "Çapraz referansları (yönlendirmeleri) tara, uygula, yok say",
        listOf(
            PROJE,
            Secenek("--apply", "Eksik referans ayetlerini projeye ekle", degerAlir = false),
            Secenek(
                "--only",
                "Yalnızca seçilen atıfları ekle: sıra numarası, aralık (3-7) ya da kimlik; örnek: --apply --only 3,7,12",
                metavar = "LISTE",
            ),
            INDIRME_YOK,
            JSON,
            Secenek("--include-ignored", "Yok sayılmış referansları da listele", degerAlir = false),
            Secenek("--ignore", "Referansı yok say (taramadaki kimlik)", tekrarlanabilir = true, metavar = "REF_ID"),
            Secenek("--unignore", "Referansın yok sayılmasını geri al", tekrarlanabilir = true, metavar = "REF_ID"),
            Secenek(
                "--ignore-redirect-only",
                "İçeriği yalnız başka bir ayete yönlendirmeden ibaret ayetleri (\"6. ayete bakınız\" gibi) atfı veren tefsirde toplu yok say",
                degerAlir = false,
            ),
            Secenek(
                "--keyword",
                "Bu defterde kaynağın arama kelimeleri: KAYNAK=kelime1,kelime2 (boş bırakılırsa kaynak taranmaz)",
                tekrarlanabilir = true, metavar = "KAYNAK=KELIME",
            ),
            Secenek("--reset-keyword", "Kaynağın arama kelimesini varsayılana döndür", tekrarlanabilir = true, metavar = "KAYNAK"),
        ),
    )

    private val cover = KomutTanimi(
        "cover", "Proje kapağını değiştir",
        listOf(PROJE, Secenek("--image", "Özel kapak resmi yolu (boşsa otomatik kapağa döner)")),
    )

    private val export = KomutTanimi(
        "export", "Projeyi dışa aktar",
        listOf(
            PROJE,
            Secenek("--format", "Çıktı biçimi", zorunlu = true, secimler = listOf("epub", "pdf", "html")),
            Secenek("--output", "Çıktı dosya yolu (varsayılan: defter klasöründeki exports)"),
            Secenek("--no-toc", "İçindekiler ekleme (EPUB, PDF ve HTML)", degerAlir = false),
            Secenek("--no-cover", "Kapak ekleme", degerAlir = false),
            Secenek("--no-embed-font", "HTML'ye Amiri yazı tipini gömme", degerAlir = false),
            Secenek("--font-size", "PDF gövde yazı boyutu (8-24 punto). Verilmezse projedeki değer"),
            Secenek(
                "--pdf-theme", "PDF teması: light, dark ya da both (iki dosya, koyu olanın adı -koyu ekli). Verilmezse uygulama ayarı",
                secimler = listOf("light", "dark", "both"),
            ),
            Secenek("--pdf-tema", "--pdf-theme ile aynı, Python sürümündeki adlarla", secimler = listOf("acik", "koyu", "ikisi")),
            Secenek(
                "--birlestirme", "Ardışık ayetlerde birebir aynı tefsir metnini tek bölümde birleştirme; her ayet için ayrı bölüm üret",
                degerAlir = false,
            ),
            Secenek("--no-merge", "--birlestirme ile aynı", degerAlir = false),
        ),
    )

    private val cache = KomutTanimi(
        "cache", "Önbellek işlemleri",
        listOf(
            Secenek("--tafsirs", "İndirilecek tefsirler (virgüllü; boşsa sabit liste)"),
            Secenek("--surahs", "İndirilecek sureler: \"1,2,5-7\""),
            Secenek("--all", "Bütün sureleri indir; --tafsirs verilmezse katalogdaki bütün tefsirler", degerAlir = false),
            Secenek("--info", "Önbellek bilgisini göster", degerAlir = false),
            Secenek("--clear", "Önbelleği temizle", degerAlir = false),
            Secenek(
                "--hiza-denetle",
                "Önbellekteki quran.com (006) kayıtlarının ayet hizasını denetle: kayık metni düzelt, hizasızı sil (--tafsirs ile daraltılabilir)",
                degerAlir = false,
            ),
            Secenek(
                "--temizle-hatali",
                "Altafsir (005) önbelleğindeki hatalı kayıtları (\"tefsir yok\" sayfası, 40 KB üstü tam sayfa) kalıcı olarak \"tefsir yok\" işaretine çevir",
                degerAlir = false,
            ),
        ),
    )

    private val manual = KomutTanimi("manual", "Komut kılavuzunu göster")

    val KOK = KomutTanimi(
        Ayristirici.PROGRAM,
        "Tefsir Defteri komut satırı: defter oluşturma, tefsir indirme, yönlendirme tarama ve EPUB/HTML/PDF dışa aktarma.",
        altKomutlar = listOf(new, recent, sources, tafsirs, surahs, kaynak, pin, project, crossref, cover, export, cache, manual),
    )
}
