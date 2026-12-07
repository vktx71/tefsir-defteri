# Tefsir Defteri komut satırı kılavuzu

Komut satırı, masaüstü ve Android uygulamasıyla aynı çekirdeği kullanır.
Defterler, önbellek ve ayarlar masaüstü uygulamasıyla aynı klasörlerdedir;
komut satırında oluşturulan defter arayüzde de görünür.

Klasörler:
- Önbellek varsayılan olarak `Belgeler/Tefsir Defteri Kaynaklar`, defterler
  `Belgeler/Tefsir Defteri/Defterler` altındadır. Belgeler klasörü Linux'ta
  `XDG_DOCUMENTS_DIR` ya da `~/.config/user-dirs.dirs`, Windows'ta kayıt
  defterindeki Belgeler (OneDrive'a yönlenmiş olabilir) ile bulunur. Oraya
  yazılamazsa ya da önceki sürümün eski yerinde içerik varsa eski gizli
  klasörler kullanılır: Linux'ta `~/.cache/tefsir-defteri-kmp` ve
  `~/.local/share/tefsir-defteri-kmp`, Windows'ta `%LOCALAPPDATA%\TefsirDefteriKMP`.
- Ayarlar Linux'ta `~/.config/tefsir-defteri-kmp`, Windows'ta
  `%APPDATA%\TefsirDefteriKMP` altındadır.

Ortam değişkenleri:
- `TEFSIR_DEFTERI_KOK`: verilirse ayar, önbellek ve veri klasörlerinin
  hepsi bu klasörün altına kurulur (`ayarlar`, `onbellek`, `veri`).
  Taşınabilir kullanım ve testler içindir; Python ayarlarından göç yapılmaz.
- `TEFSIR_DEFTERI_VERI`: yalnız defter kökünü değiştirir (Flatpak gibi
  kum havuzlarında ev dizinindeki bir klasörü göstermek için).
- `XDG_CONFIG_HOME`, `XDG_CACHE_HOME`, `XDG_DATA_HOME`,
  `XDG_DOCUMENTS_DIR`: Linux'ta klasör seçimine uyulur.

Python sürümü kuruluysa ilk çalıştırmada onun ayarları (tema, dil, sabit
tefsirler, önbellek klasörü, son projeler, yerel kaynaklar) bir kez alınır.

Hatalar standart hataya `HATA:` önekiyle, erişilemeyen yerel kaynaklar
kataloğu yükleyen her komutta `UYARI:` önekiyle yazılır.

## Ayet belirtimi

`--ayahs` değeri:
- `1` ya da `Fatiha`: surenin tamamı
- `2:255`, `Bakara 255`, `2/255`: tek ayet
- `2:1-5`, `2:1-5,255`: aralık ve liste
- `1; 2:255; 112`: noktalı virgülle birden çok bölüm
- `*`, `tümü`, `hepsi`: 114 surenin tamamı (`new` için `--ayahs` varsayılanı
  olan `*` tek başına kabul edilmez; bir sure verin)

Masaüstü arayüzündeki hızlı ayet girişinde başa `--` konursa (`--2:4-8`)
o ayetler seçimden çıkarılır; `?` sözdizimi yardımını açar.

## Kabukta tırnaklama

Ayet belirtimini, tefsir listesini ve boşluk içeren adları çift tırnakla
verin. Noktalı virgül Linux kabuğunda komut ayırıcıdır; PowerShell
tırnaksız virgüllü listeyi diziye çevirir.

    tefsir-defteri new --name "Âyete'l-Kürsî" --ayahs "2:255;112" --tafsirs "001-001,001-006"

Windows kurulumunda komut PATH'e eklenmez; kurulum klasöründeki
`app\resources\tefsir-defteri-cli.bat` dosyasını tam yoluyla çağırın.
Satır sonundaki `\` Linux kabuğuna özgüdür; cmd'de `^`, PowerShell'de
ters tırnak kullanılır.

    set TD="%LOCALAPPDATA%\Programs\Tefsir Defteri\app\resources\tefsir-defteri-cli.bat"
    %TD% tafsirs --language tr

    $td = "$env:LOCALAPPDATA\Programs\Tefsir Defteri\app\resources\tefsir-defteri-cli.bat"
    & $td new --name "Ayetel Kursi" --ayahs "2:255" --tafsirs "001-001,001-006"

Betik önce paketle gelen Java'yı, sonra `JAVA_HOME`, en son PATH'teki
`java` komutunu kullanır.

## --project değeri

`--project` alan her komut şunlardan birini kabul eder: `.tdp` dosya yolu,
içinde tek `.tdp` bulunan defter klasörü ya da varsayılan defter
klasöründeki bir defterin adı.

## Komutlar

### new
Yeni defter oluşturur ve (`--no-download` verilmezse) eksik tefsirleri indirir.

    tefsir-defteri new --name "Fatiha" --ayahs 1 --tafsirs 001-001,001-002

Seçenekler: `--name` (zorunlu), `--ayahs`, `--surah` (eski biçim),
`--tafsirs` (boşsa sabit liste), `--description`, `--path` (defter kökü),
`--grouping tefsir|ayet` (verilmezse Ayarlar'daki varsayılan gruplama),
`--cover auto|yok|<resim yolu>`, `--no-download`. Flatpak içinde `/tmp`
ve `/var/tmp` altına defter oluşturulmaz (süreç bitince silinirler).

### recent (list, liste)
Defter klasöründeki defterleri listeler. `--json` destekler.

### sources, tafsirs, surahs
Kaynak, tefsir ve sure listeleri. `tafsirs` için `--source`, `--pinned`,
`--language` süzgeçleri vardır. Hepsi `--json` destekler.

### kaynak listele | ekle --yerel <klasör|zip> | sil <kimlik>
Yerel kaynak depoları. `ekle` bir klasör verilirse onu **yerinde bağlar**:
kopya alınmaz, klasörün yolu kaydedilir; klasör silinir ya da taşınırsa
kaynağa erişilemez. ZIP verilirse arşiv uygulamanın klasörüne açılır ve
asıl ZIP'e gerek kalmaz. `sil` yalnız uygulamanın açtığı kopyayı siler,
yerinde bağlanan kullanıcı klasörüne dokunmaz.

Depo, ayet ayet HTML dosyası tutar ve kökünde `tefsir-kunye.json` künyesi
bulunur:

    tefsir-deposu/tefsir-kunye.json
    tefsir-deposu/safvetut-tefasir/002/255.htm

Künye şeması:

    {
      "kaynak_adi": "Yerel Kitaplık",
      "kodlama": "utf-8",
      "capraz_atif": "bkz:",
      "tefsirler": [
        {"dizin": "safvetut-tefasir", "ad": "Safvetü't-tefâsîr",
         "yazar": "Muhammed Ali es-Sâbûnî", "itikad": "Eş'ari",
         "amel": "Şafii", "dil": "tr", "tam": true,
         "dosya_kalibi": "{tefsir_dizin}/{sure_no:03d}/{ayet_no:03d}.htm"}
      ]
    }

- `kaynak_adi`: kaynağın görünen adı. `kodlama`: dosyaların karakter
  kodlaması (varsayılan `utf-8`). `capraz_atif`: yönlendirme taramasının
  arama kelimeleri (virgülle ayrılır).
- Her tefsirde `dizin` ve `ad` zorunludur; `yazar`, `itikad`, `amel`,
  `dil` (`tr`, `ar`, `en`, `ur` ...) ve `tam` (bütün Kur'an'ı kapsıyor mu)
  isteğe bağlıdır. `dosya_kalibi` verilmezse yukarıdaki düzen geçerlidir.

Kaynak kimlikleri 100'den başlar; tefsirler `100-001` biçiminde listelenir
ve öteki komutlarda aynen kullanılır. Dosyası olmayan ayet hata değil
"kaynakta yok" sayılır. Depo taşınmış ya da silinmişse uygulama çökmez,
kaynağı devre dışı bırakıp `UYARI:` yazar. `sil` yalnız kaydı siler.

### pin list | add <kimlikler> | remove <kimlikler>
Sabit tefsir listesi. `new` ve `add-tafsirs` komutlarında `--tafsirs`
verilmezse bu liste kullanılır. Yalnız `pin` yazmak `pin list` demektir.
`remove` bilinmeyen ya da sabit olmayan kimlikte 1 ile durur.

### project
    tefsir-defteri project info --project Fatiha [--json]
    tefsir-defteri project set --project Fatiha --name "Yeni ad" --grouping ayet
    tefsir-defteri project add-ayahs --project Fatiha --ayahs "2:1-5" [--no-download]
    tefsir-defteri project remove-ayahs --project Fatiha --ayahs "2:3"
    tefsir-defteri project add-tafsirs --project Fatiha --tafsirs 001-003
    tefsir-defteri project remove-tafsirs --project Fatiha --tafsirs 001-003
    tefsir-defteri project order --project Fatiha --tafsirs 001-002,001-001
    tefsir-defteri project ignore --project Fatiha --tafsir 001-001 --ayahs "1:2-3"
    tefsir-defteri project unignore --project Fatiha --tafsir 001-001 --ayahs "1:2"
    tefsir-defteri project download --project Fatiha
    tefsir-defteri project delete --project Fatiha [--yes]

`download` indirilemeyen öge kalırsa 2 koduyla çıkar. `remove-tafsirs`
katalogda ya da defterde olmayan kimlikte 1 ile durur.

### crossref
Tefsir metinlerindeki "bkz. ... ayet" gibi yönlendirmeleri tarar.

    tefsir-defteri crossref --project Fatiha                 # listele
    tefsir-defteri crossref --project Fatiha --apply         # şüphesiz eksikleri ekle
    tefsir-defteri crossref --project Fatiha --apply --only 3,7-9
    tefsir-defteri crossref --project Fatiha --ignore "001-001/1:2->5#1"
    tefsir-defteri crossref --project Fatiha --unignore "001-001/1:2->5#1"
    tefsir-defteri crossref --project Fatiha --ignore-redirect-only
    tefsir-defteri crossref --project Fatiha --keyword "001=bkz:,için bak:"
    tefsir-defteri crossref --project Fatiha --reset-keyword 001

Eklenen ayet yalnız atıf veren tefsirlerde listelenir. Şüpheli atıflar
(dipnot, kitap adı, cilt/sayfa) `--apply` ile eklenmez; `--only` ile tek tek
eklenebilir. Yok sayılanlar `--include-ignored` verilmezse gizlenir.
`--json` tam bağlamı verir.

`--ignore-redirect-only`, içeriği yalnız başka bir ayete yönlendirmeden
ibaret olan ayetleri (birlikte tefsir edilen ayetlerde "6. ayete bakınız"
gibi) atfı veren tefsirde tek seferde yok sayar. Hedef ayet o tefsirde
görünmüyorsa, hedefin tefsiri kaynakta yoksa ya da hedef de yalnız
yönlendirmeyse ayete dokunulmaz. Gönderme öncesinde açıklama cümlesi olan
ayet ("... metni. Ayrıca bkz: 5.") yalnız yönlendirme sayılmaz.
`--keyword KAYNAK=kelimeler` kaynağın arama kelimelerini bu defter için
ayarlar (virgülle ayrılır; boş bırakılırsa kaynak taranmaz),
`--reset-keyword KAYNAK` varsayılana döndürür.

### cover
    tefsir-defteri cover --project Fatiha --image kapak.png
    tefsir-defteri cover --project Fatiha          # otomatik kapağa dön

### export
    tefsir-defteri export --project Fatiha --format epub
    tefsir-defteri export --project Fatiha --format html --no-embed-font
    tefsir-defteri export --project Fatiha --format pdf --pdf-theme both --output ~/Fatiha.pdf

Çıktı varsayılan olarak defter klasöründeki `exports` klasörüne yazılır.
`--pdf-theme light|dark|both` (Python adlarıyla `--pdf-tema acik|koyu|ikisi`)
verilmezse uygulama ayarı geçerlidir; `both` iki dosya üretir, koyu olanın
adına `-koyu` eklenir; tek koyu temada `--output` ile verilen ad olduğu gibi
kullanılır. `--output` bir klasör, defterin kendi dosyası ya da defter
klasöründeki başka türden bir dosya olamaz; bu durumda komut 1 ile durur. `--no-toc`, `--no-cover`, `--no-embed-font` yalnız bu
çıktı için geçerlidir, deftere kaydedilmez. PDF harici araç gerektirmez.
İndirilmemiş bölüm varsa kitap yine üretilir ve uyarı yazılır.

### cache
    tefsir-defteri cache --info
    tefsir-defteri cache --clear
    tefsir-defteri cache --tafsirs 001-001 --surahs 1,112-114
    tefsir-defteri cache --all --tafsirs 001-001
    tefsir-defteri cache --all                  # bütün katalog, bütün sureler

`--all` ile `--tafsirs` verilmezse katalogdaki bütün tefsirler indirilir
(Python sürümüyle aynı); bu çok uzun sürer. `--info` ve `--clear` kendi
işlerini yapıp çıkar; yanlarına verilen indirme seçenekleri çalışmaz.

İndirme yapan her komut her ögenin sonucunu ayrı satırda yazar:

      [12/240] indi : Fahreddin Razi - Bakara 5
      [13/240] yok  : Fahreddin Razi - Bakara 6 - Kaynakta bu ayetin tefsiri yok
      [14/240] HATA : Fahreddin Razi - Bakara 7 - Sunucu 503 yanıtı verdi

`yok` kaynağın o ayet için tefsiri olmadığını söyler, yeniden denemek
değiştirmez. `HATA` ağ ya da sunucu kaynaklıdır, yeniden denenebilir.

### manual
Bu kılavuzu gösterir. `manual | head` gibi borulanınca okuyan taraf
kapanırsa komut sessizce 0 ile çıkar.

## JSON çıktıları

`--json` verilen komutlar yalnız JSON yazar (uyarılar standart hataya
gider). Alanlar:

- `tafsirs`: tefsir kimliğine göre nesne; her değer `id`, `name`, `author`, `language`,
  `source_id`, `source_tefsir_id`, `itikad`, `amel`, `note`, `complete`,
  `pinned`.
- `sources`: kaynak kimliğine göre nesne; her değer `id`, `name`,
  `type`, `source_type`, `language`, `local`, `enabled`, `error`,
  `base_path`, `cross_ref_keyword`, `request_delay` (en az ve en çok
  bekleme, saniye); ağ kaynaklarında `url_pattern` da vardır.
- `surahs`: dizi; her öge `no`, `name`, `display_name`, `ayah_count`,
  `revelation`.
- `recent`: dizi; her öge `name`, `path`, `ayah_count`, `tafsir_count`,
  `updated`, `last_opened`.
- `kaynak listele`: kaynak kimliğine göre nesne; her değer `id`, `name`, `language`, `base_path`,
  `enabled`, `error`, `tefsirs` (tefsir kimlikleri).
- `pin list`: tefsir kimliklerinin dizisi.
- `project info`: nesne; `path`, `name`, `description`,
  `grouping_mode` (`tafsir_based` ya da `ayah_based`), `cover_settings` (`type`,
  `custom_path`), `ayah_count`, `ayahs` (`surah`, `ayah` nesneleri),
  `tafsirs` (okuma sırasıyla), `ignores` (tefsir -> sure -> ayet dizisi ya
  da tam sure için `"*"`), `crossref_ignored` (yok sayılan atıf
  kimlikleri).
- `crossref`: atıf dizisi; her öge `no` (1 tabanlı sıra), `id` ve `ref_id`
  (kararlı kimlik, örnek `001-001/4:28->2#1`), `ignored`, `tafsir_id`,
  `tafsir_name`, `surah`, `ayah` (atfın bulunduğu ayet), `ref_ayah`
  (yönlendirilen ayet), `in_project`, `suspicious`, `suspicion_reason`
  (`dipnot`, `kitap_adi`, `cilt_sayfa` ya da boş), `suspicion_note`,
  `snippet`, `context` (iki yandan 300 karakter), `redirect_only` (içerik
  yalnız bu yönlendirmeden ibaret), `target_not_in_source` (hedefin
  tefsiri kaynakta yok).
- `crossref --ignore-redirect-only --json`: nesne; `ignored` ve `skipped`
  atıf dizileri (alanlar yukarıdaki gibi).

## Örnek: ajan iş akışı

Bir yapay zeka ajanının "Bakara 255'in Râzî ve Kurtubî tefsirlerinden bir
e-kitap yap" isteğini işlemesi:

    # 1. Tefsir kimliklerini öğren
    tefsir-defteri tafsirs --language tr --json
    # 2. Defteri oluştur (eksik tefsirler hemen iner)
    tefsir-defteri new --name "Ayetel Kursi" --ayahs "2:255" --tafsirs "001-006,001-007"
    # 3. Yönlendirmeleri denetle; şüphesiz eksik hedefleri ekle
    tefsir-defteri crossref --project "Ayetel Kursi" --json
    tefsir-defteri crossref --project "Ayetel Kursi" --apply
    # 4. Yalnız yönlendirmeden ibaret ayetleri çıktıdan çıkar
    tefsir-defteri crossref --project "Ayetel Kursi" --ignore-redirect-only
    # 5. E-kitabı üret
    tefsir-defteri export --project "Ayetel Kursi" --format epub

Çıktı defter klasöründeki `exports/Ayetel Kursi.epub` dosyasıdır.

## Çıkış kodları

- `0`: başarılı (borulanan çıktıyı okuyan taraf kapandıysa da).
- `1`: hata; ileti standart hataya `HATA:` önekiyle yazılır.
- `2`: kullanım hatası ya da indirme komutlarında ağ veya sunucu hatası
  yüzünden indirilemeyen öge kaldı. Kaynakta tefsiri olmayan ayet (`yok`)
  hata sayılmaz.
- `130`: Ctrl+C ile kesildi.
