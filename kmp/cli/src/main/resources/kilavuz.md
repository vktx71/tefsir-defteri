# Tefsir Defteri komut satırı kılavuzu

Komut satırı, masaüstü ve Android uygulamasıyla aynı çekirdeği kullanır.
Defterler, önbellek ve ayarlar masaüstü uygulamasıyla aynı klasörlerdedir;
komut satırında oluşturulan defter arayüzde de görünür.

Klasörler:
- Linux: ayarlar `~/.config/tefsir-defteri-kmp`, önbellek
  `~/.cache/tefsir-defteri-kmp`, defterler
  `~/.local/share/tefsir-defteri-kmp/Defterler` (XDG değişkenlerine uyar).
- Windows: `%APPDATA%\TefsirDefteriKMP` ve `%LOCALAPPDATA%\TefsirDefteriKMP`.
- `TEFSIR_DEFTERI_KOK` ortam değişkeni verilirse hepsi o klasörün altına
  kurulur (`ayarlar`, `onbellek`, `veri`). Taşınabilir kullanım ve testler
  içindir.

Hatalar standart hataya `HATA:` önekiyle yazılır. Çıkış kodları: 0 başarılı,
1 hata, 2 kullanım hatası ya da indirilemeyen öge kaldı.

## Ayet belirtimi

`--ayahs` değeri:
- `1` ya da `Fatiha`: surenin tamamı
- `2:255`, `Bakara 255`, `2/255`: tek ayet
- `2:1-5`, `2:1-5,255`: aralık ve liste
- `1; 2:255; 112`: noktalı virgülle birden çok bölüm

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
`--grouping tefsir|ayet`, `--cover auto|yok|<resim yolu>`, `--no-download`.

### recent (list, liste)
Defter klasöründeki defterleri listeler. `--json` destekler.

### sources, tafsirs, surahs
Kaynak, tefsir ve sure listeleri. `tafsirs` için `--source`, `--pinned`,
`--language` süzgeçleri vardır. Hepsi `--json` destekler.

### kaynak listele | ekle --yerel <klasör|zip> | sil <kimlik>
Yerel kaynak depoları. `ekle`, depoyu uygulamanın klasörüne kopyalar
(masaüstü arayüzündeki gibi); asıl klasör değiştirilmez.

### pin list | add <kimlikler> | remove <kimlikler>
Sabit tefsir listesi. `new` ve `add-tafsirs` komutlarında `--tafsirs`
verilmezse bu liste kullanılır.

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

`download` indirilemeyen öge kalırsa 2 koduyla çıkar.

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
görünmüyorsa ya da hedef de yalnız yönlendirmeyse ayete dokunulmaz.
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
(Python sürümüyle aynı); bu çok uzun sürer.

### manual
Bu kılavuzu gösterir.
