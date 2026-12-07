# Yayın Öncesi Son Denetim Raporu (Linux, Masaüstü, Komut Satırı ve Ortak Çekirdek) — Carbon

Tarih: 7 Aralık 2026
Dal ve kayıt: `gelistirme` (`4c77a6c8437ea748faef4d6bc9ce97edc4f82ff4`)
Kapsam: `kmp/desktopApp/`, `kmp/cli/`, `kmp/shared/`, `kmp/packaging/flatpak/` ve `.github/workflows/`
Kural doğrulaması: Kaynak kodda hiçbir değişiklik yapılmadı (`git diff` boş). Eş zamanlı çalışan süreçlerle çakışmamak için tüm derleme, birim testi ve gerçek çalıştırma sınamaları `/tmp/denetim-carbon` altında yalıtılmış kopyada yürütüldü ve denetim sonunda tüm geçici dosyalar ile Gradle arka plan süreci temizlendi.

---

## 1. Gerçek Çalıştırma ve Test Özeti

### Birim ve Arayüz Testleri (Gradle 9.9.3, OpenJDK 21.0.12.1)
- `:shared:masaustuTest`: 84 test kümesi, 521 test çalıştı, 0 başarısız, 0 hata, 0 atlanan.
- `:desktopApp:jvmTest`: 6 test kümesi, 30 test çalıştı (Skiko masaüstü arayüz testleri dahil), 0 başarısız, 0 hata, 0 atlanan.
- `:cli:test`: 5 test kümesi, 49 test çalıştı, 0 başarısız, 0 hata, 0 atlanan.
- `:cli:installDist` ve `:desktopApp:createDistributable`: Başarıyla üretildi (`lib/runtime/bin/java` ikilisinin korunduğu ve `tefsir-defteri-cli` çalıştırma izninin verildiği doğrulandı).

### Kotlin Komut Satırı (`:cli:installDist`) Gerçek Çalıştırma Doğrulamaları
- Sürüm, yardım, kırık boru ve üst seviye bayraklar: `--version` (`tefsir-defteri 0.17.1`), `--help`, `manual | head -n 3` (çıkış kodu `0`) ve `--cli surahs` doğrulandı.
- Kaynak, tefsir ve sabitleme: `sources`, `tafsirs --language tr/ar`, `pin`, `pin add`, `pin remove` (sabit olmayan kimlikte çıkış kodu `1` ile reddetme) doğrulandı.
- Gerçek ağ indirmesi ve defter yönetimi: `new` ile gerçek ağdan İhlâs suresi (`001-001` Tefsir Sitesi, `006-001` Quran.com Arapça, `008-001` Tefsir Kütüphanesi öbek sonu ayeti) indirildi; `003-001` Diyanet kaynağının bu ortamdan HTTP 403/boş sure haritası döndürmesi durumunda önbelleği "kaynakta yok" diye kirletmeden çıkış kodu `2` (`INDIRME_HATASI_KODU`) ile güvenli biçimde uyardığı görüldü. `recent --json`, `project info --json`, `project set`, `project order`, `project ignore/unignore`, `cover` (`auto`, özel PNG, `yok`) ve yabancı dosya içeren klasörde `project delete --yes` koruması (yalnız `.tdp` silinip kullanıcı dosyasının korunması) doğrulandı.
- Yönlendirme taraması ve otomatik yok sayma: `crossref`, `crossref --json`, `--keyword`, `--reset-keyword`, `--ignore`, `--unignore`, `--include-ignored`, `--apply --only 1` ve `--ignore-redirect-only` gerçek önbellek verisiyle sınandı. İlk atıftan önce tam açıklama cümlesi bulunan ayetin korunması (`redirect_only: false`), hedefi `<!-- TEFSIR_NOT_FOUND -->` olan yönlendirmenin `target_not_in_source: true` ile atlanması, kitap/cilt-sayfa künyesinin `cilt_sayfa` şüphesiyle işaretlenip otomatik eklenmemesi doğrulandı.
- Dışa aktarma doğrulamaları:
  - EPUB: Varsayılan ve `--no-toc --no-cover` çıktıları `epubcheck` (EPUB 3.3 kuralları) ile denetlendi; her ikisi de `0 fatal / 0 error / 0 warning` ile geçti.
  - HTML: Gömülü Amiri yazı tipi (`data:font/ttf;base64,...`), `--no-embed-font`, `--no-toc`, Arapça bölümlerde `lang="ar" dir="rtl"` ve Türkçe içi Arapça ibarelerde çeviriyazı doğrulandı.
  - PDF (Açık, Koyu, İkisi): PDFBox ile gerçek sayfa boyaması ve yer imi ağacı (`/Outlines`) incelendi. Açık temada sayfa zemini `#FFFFFF`, koyu temada `#1E1E24`, gömülü `Amiri-Regular` ve `Amiri-Bold` alt kümeleri (`Identity-H`), Türkçe birleşik (NFC) yer imleri (`İhlâs Denetim`, `İçindekiler`, `İhlâs - Ayet 1 - ...`) doğrulandı.
- Önbellek ve yerel kaynak araçları: `cache --info`, `cache --temizle-hatali` (`005` hatalı sayfasının `<!-- TEFSIR_NOT_FOUND -->` işaretine çevrilmesi), `cache --hiza-denetle`, `cache --clear`, `kaynak ekle` (hem klasör yerinde bağlama hem ZIP açma), silinmiş yerel kaynakta `stderr` üzerine `UYARI:` basılması ve `kaynak sil` (ZIP kopyasını silip kullanıcı klasörüne dokunmama) doğrulandı.

### Masaüstü Uygulaması (`desktopApp`) Xvfb Gerçek Çalıştırma Doğrulaması
- Paketlenmiş `desktopApp` dağıtımı Xvfb sanal ekranında (`-Dskiko.renderApi=SOFTWARE`) sahte ev dizini ve Python ayar dosyalarıyla gerçek süreç olarak çalıştırıldı; sıfır standart hata çıktısı ve sıfır çökme günlüğü (`hata-gunlugu.txt` oluşmadı) ile açılıp kapandığı doğrulandı.

---

## 2. Tespit Edilen Bulgular (Öncelik Sırasıyla)

### KRİTİK BULGULAR

#### K-1. Yayın iş akışları ve Flatpak kimliği hâlâ Python sürümüne bağlı; etiket basıldığında KMP yerine Python yayınlanır
- Konumlar:
  - `.github/workflows/flatpak-yayin.yml:73,98-101,125,172,210`
  - `.github/workflows/windows-yayin.yml:53,97,104,110`
  - `.github/workflows/android-kmp.yml:82`
  - `kmp/packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.yml:1,13,53-54`
  - `kmp/packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.metainfo.xml:3,47`
- Ayrıntı:
  1. `v*` etiketi gönderildiğinde tetiklenen `flatpak-yayin.yml` ve `windows-yayin.yml` iş akışları sürümü hâlâ `src/__init__.py` dosyasından okuyor, `pytest -q` koşuyor ve PyInstaller / `packaging/flatpak/io.github.vktx71.TefsirDefteri.yml` üzerinden eski Python sürümünü derleyip yayınlıyor.
  2. GitHub Actions üzerinde `:desktopApp:jvmTest`, `:cli:test` ve masaüstü paket derlemesini (`:desktopApp:createReleaseDistributable`) çalıştıran hiçbir iş akışı yok (`android-kmp.yml:82` yalnız `:shared` ve Android testlerini koşuyor).
  3. KMP Flatpak dosyaları hâlâ taslak durumunda: uygulama kimliği `io.github.vktx71.TefsirDefteri.Kmp` (mevcut kullanıcıların güncellemeyi alacağı `io.github.vktx71.TefsirDefteri` kimliğinden farklı), `metainfo.xml:47` içindeki sürüm `0.1.0` (`kmp/gradle.properties:9` ise `0.17.1`), `metainfo.xml` içinde mağaza/AppStream doğrulamasının beklediği `<screenshots>` bölümü yok ve manifest GPL-3.0 ile Amiri OFL lisans dosyalarını `/app/share/licenses/` altına kurmuyor.
- Öneri: `gelistirme` dalı `main` dalına aktarılmadan önce Windows ve Flatpak yayın iş akışları KMP derlemesine geçirilmeli, `:desktopApp:jvmTest` ile `:cli:test` CI doğrulamasına eklenmeli, nihai Flatpak uygulama kimliği netleştirilmeli ve `metainfo.xml` sürüm/ekran görüntüsü/lisans bilgileri tamamlanmalıdır.

---

### ÖNEMLİ BULGULAR

#### Ö-1. Önbellek klasörü taşımasında kesinti kurtarma günlüğü (`yarimKalanKlasorTasimalariniTamamla`) yolu bozuyor veya yeni kopyayı geri siliyor
- Konumlar:
  - `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/UygulamaKapsayici.kt:569,584,666-670`
  - `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/DefterTasiyici.kt:116,175-187,247-259`
- Ayrıntı: `klasoruDegistir(KlasorTuru.ONBELLEK, ..., tasi = true)` çağrısında `DefterTasiyici.tasi` işlevine hedef olarak `alt(hedef)` yani `<hedef>/sources` verildiği için `klasor-tasima-onbellek.json` günlüğüne `gunluk.hedef = "<hedef>/sources"` yazılır; buna karşılık `ayarlar.json` dosyasına `onbellekKlasoru = "<hedef>"` kaydedilir (`UygulamaKapsayici.kt:584`). Uygulama taşıma sırasında kapanır ya da eski önbellekte silinemeyen tek bir dosya kalırsa, sonraki açılışta `yarimKalanKlasorTasimalariniTamamla()` içindeki `ayarYeniMi = { g -> klasorYolu(tur).toString() == g.hedef }` denetimi `"<hedef>" == "<hedef>/sources"` karşılaştırması yaptığı için **her zaman `false`** döner (`satır 667`):
  - Günlük `AYAR_KAYDEDILDI` aşamasındaysa `ayariUygula` çalışıp `ayarlar.onbellekKlasoru` değerini `"<hedef>/sources"` ile ezer (`satır 668`); uygulama artık `<hedef>/sources/sources` altında arama yaptığı için taşınmış tüm önbellek görünmez olur.
  - Günlük `YERLESTIRILIYOR` aşamasındayken `ayarlar.json` yeni yere yazıldıktan hemen sonra süreç kapanmışsa, `ayarYeni` yanlışlıkla `false` döndüğü için `geriAl(gunluk)` çalışır ve aktif önbelleğin yeni yerine yerleştirilmiş dosyaları siler.
- Öneri: `yarimKalanKlasorTasimalariniTamamla` içinde `ONBELLEK` türü için karşılaştırma `alt(klasorYolu(tur)).toString() == g.hedef` ile yapılmalı, `ayariUygula` ise `g.hedef.toPath().parent` (yani `sources` üst klasörü) değerini kaydetmelidir.

#### Ö-2. Çoklu okuma panelinde sayfa içi dipnot/çapa bağlantıları (`#dipnot`) yanlış paneli kaydırıyor
- Konum: `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/OkumaSekmesi.kt:413-415,419-429,548`
- Ayrıntı: `private var listeDurumuRef: LazyListState? = null` dosya düzeyinde tekil (global) değişebilir alan olarak tanımlanmış. Masaüstünde aynı anda 2–4 okuma paneli açıkken her panel `OkumaMetni` bileşenini çizdiğinde en son yeniden çizilen panel `listeDurumuRef` değişkenini kendi `LazyListState` nesnesiyle ezer. Kullanıcı 1. paneldeki bir dipnot bağlantısına (`#fn1` vb.) tıkladığında `baglantiyaGit` 1. paneli değil, en son çizilmiş başka bir panelin listesini kaydırır.
- Öneri: `listeDurumuRef` üst düzey değişkeni tamamen kaldırılmalı; `val listeDurumu = remember(konumAnahtari, hafiza) { ... }` tanımı `baglantiyaGit` tanımının üstüne taşınarak her panelin doğrudan kendi yerel `listeDurumu` nesnesini yakalaması sağlanmalıdır.

#### Ö-3. Ayarlar ekranında yerel kaynak silme/geri alma dizin sınırı kontrolü olmadan `startsWith` kullanıyor (veri silme riski)
- Konum: `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/giris/AyarlarSekmesi.kt:173-174,196-198`
- Ayrıntı: Komut satırında (`kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:488`) yerel kaynak silinirken `PaylasimDenetimi.altindaMi(yol.normalized(), kopyaKoku.normalized())` kullanıldığı halde, arayüzdeki `AyarlarModeli.kaynakSil` (`satır 196`) ve `kaynakEkle` hata temizliği (`satır 174`) ham `startsWith(k.yerelKaynakKoku.toString())` kullanıyor. Kullanıcı `~/.local/share/tefsir-defteri-kmp/yerel-kaynaklar-arsivim` gibi aynı önekle başlayan bir klasörü yerinde bağlayıp daha sonra kayıttan çıkarırsa, uygulamanın dokunmaması gereken kullanıcı klasörü `deleteRecursively` ile silinir.
- Öneri: `AyarlarSekmesi.kt:174` ve `196` satırlarında da `PaylasimDenetimi.altindaMi(yol.normalized(), k.yerelKaynakKoku.normalized())` kullanılmalıdır.

#### Ö-4. Masaüstü dağıtımında (`desktopApp`) çift sürümlü geçişli JAR dosyaları ve belirsiz sınıf yolu (`*`) sırası
- Konumlar:
  - `kmp/desktopApp/build.gradle.kts:20-28,68-84`
  - `kmp/desktopApp/paket-kaynaklari/common/tefsir-defteri-cli:8`
  - `kmp/desktopApp/paket-kaynaklari/common/tefsir-defteri-cli.bat:9`
  - Karşılaştırma: `kmp/cli/build.gradle.kts:46-55`
- Ayrıntı: Gerçek `:desktopApp:createDistributable` çıktısındaki `lib/app/` klasöründe hem JetBrains hem Google KMP gruplarından gelen aynı paket adlı ikişer farklı sürüm JAR yan yana bulunuyor:
  - `lifecycle-runtime-compose-desktop-2.9.6.jar` ve `2.11.0.jar`
  - `navigationevent-compose-desktop-1.1.0.jar` ve `1.1.1.jar`
  - `savedstate-compose-desktop-1.3.6.jar` ve `1.5.0.jar`
  - `runtime-desktop-1.13.0` (iki ayrı kopya) ve `runtime-saveable-desktop-1.13.0` (iki ayrı kopya)
  `tefsir-defteri-cli` başlatıcıları `-cp "$UYG/*"` kullandığından JVM JAR dosyalarını işletim sisteminin dizin okuma (`readdir`) sırasıyla yükler; farklı dosya sistemlerinde eski sürüm JAR'ın önce yüklenmesi çalışma anında `NoSuchMethodError` riski doğurur.
- Öneri: `cli/build.gradle.kts:46-55` içindeki dışlama mantığı genişletilerek `desktopApp` bağımlılık çözümlemesinde de yönlendirme/eski kopya JAR'lar ayıklanmalı veya sürüm hizalaması zorlanmalıdır.

---

### ORTA ÖNCELİKLİ BULGULAR

#### O-1. Arapça ve İngilizce belge dilinde dışa aktarılan EPUB, HTML ve PDF başlıkları ile yer imlerinde sure adları Türkçe kalıyor
- Konumlar:
  - `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/DisaAktarici.kt:214`
  - `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/IcerikDuzenleyici.kt:184,205`
  - `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/cekirdek/Sureler.kt:29-34`
- Ayrıntı: Gerçek CLI çalıştırmasıyla (`"dil": "ARAPCA"` ayarıyla EPUB üretimi) doğrulandığı üzere, `DisaAktarici.uretAyrintili` içindeki `IcerikDuzenleyici.duzenle(...)` çağrısı `sureAdi` parametresini vermediği için varsayılan `{ it.ad }` (her zaman Türkçe) kullanılıyor. Sonuçta sağdan sola Arapça belgede (`lang="ar" dir="rtl"`) içindekiler, bölüm başlıkları ve PDF yer imleri `"Bakara - الآية 1 - ..."` (İngilizcede `"Bakara - Verse 1 - ..."`) şeklinde karma dilde üretiliyor.
- Öneri: `DisaAktarici.kt:214` satırında `istek.belgeDili` değerine göre `"ar" -> it.arapcaAd`, `"en" -> it.ingilizceAd`, aksi halde `it.ad` seçilerek `IcerikDuzenleyici.duzenle` işlevine geçirilmelidir.

#### O-2. Okuma paneli sağ tık menüsünde "Tümünü seç" sonrası sağ tık seçimi siliyor ve içerik yokken menü işlevsiz açılıyor
- Konum: `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/OkumaPaneliGorunumu.kt:207-214,281-304`
- Ayrıntı:
  1. `pointerInput` (`satır 207-213`) `PointerEventPass.Initial` aşamasında düğme ayrımı yapmadan her `PointerEventType.Press` olayında `tumuSecili = false` atıyor. Kullanıcı `Ctrl+A` veya sağ tık menüsünden `"Tümünü seç"` yaptıktan sonra kopyalamak için sağ tıkladığı anda mavi seçim vurgusu daha menü açılmadan siliniyor; ayrıca `tumuSecili` yerli `SelectionContainer` seçimi olmadığı için menüde `"Kopyala"` öğesi hiç çıkmıyor.
  2. `ContextMenuDataProvider` / `ContextMenuArea` sarmalayıcısı `PanelIcerigi` durumundan bağımsız kurulduğu için (`satır 282-289`), bölüm indirilmemiş (`Indirilmemis`), kaynakta yok (`KaynaktaYok`) veya hatalı iken de sağ tıkta `"Tümünü seç"` ve `"Tümünü kopyala"` etkin görünüp hiçbir iş yapmıyor.
- Öneri: `pointerInput` içinde sağ tık basışı (`e.buttons.isSecondaryPressed`) `tumuSecili` durumunu sıfırlamamalı; `tumuSecili` açıkken bağlam menüsünde `"Kopyala"` da sunulmalı ve bağlam menüsü yalnız içerik `IcerikDurumu.Metin` olduğunda etkinleştirilmelidir.

#### O-3. Tablo hücreleri içindeki çok kelimeli Arapça ibareler `Ctrl+F` aramasında bulunamıyor
- Konumlar:
  - `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/OkumaSekmesi.kt:551-560`
  - `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/okuma/OkumaBicimleyici.kt:284-287,489-490`
- Ayrıntı: `OkumaBicimleyici` Türkçe/İngilizce tefsirlerde tablo hücrelerinin (`<td>`, `<th>`) içindeki Arapça kelimelerin ardına da ` ($c)` çeviriyazı parçaları (`ceviriYazi = true`) ekliyor (`satır 489-490`). Ancak `ceviriAraliklari(b: OkumaBlogu)` işlevi `if (b.tablo != null ...) return emptyList()` (`OkumaSekmesi.kt:552`) ile tabloları tamamen atladığı için, tablo hücresinde `"بسم الله"` gibi çok kelimeli Arapça arama yapıldığında aradaki `" (bismi)"` çeviriyazısı eşleşmeyi bozuyor.
- Öneri: `ceviriAraliklari` işlevi `b.tablo != null` olduğunda `tabloHucreKonumlari(b.tablo)` başlangıç konumlarını kullanarak hücre parçalarındaki `ceviriYazi` aralıklarını da döndürmelidir.

#### O-4. Python göçü (`PythonGocu`) `recent_projects.json` içindeki açılma zamanlarını (`sonAcilmalar`) ve `owned_projects.json` dosyasını taşımıyor; Flatpak'te farklı kimlik yüzünden hiç çalışmıyor
- Konumlar:
  - `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/PythonGocu.kt:116-137`
  - `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MenuCubugu.kt:284-291`
  - `kmp/packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.yml:13`
- Ayrıntı:
  1. Gerçek çalıştırmayla doğrulandığı üzere, Python'un `recent_projects.json` dosyasında projeler ve `last_opened` ISO zaman damgaları bulunsa bile `PythonGocu` yalnız `disDefterler` listesini dolduruyor, `ayarlar.sonAcilmalar` haritasını `{}` (boş) bırakıyor. `Dosya > Son Defterler` menüsü yalnız `sonAcilmalar` haritasına baktığı için (`MenuCubugu.kt:285`), Python'dan geçen kullanıcının `Dosya > Son Defterler` menüsü boş (`"Son defter yok"`) açılıyor.
  2. Python'un `~/.config/tefsir-defteri/owned_projects.json` sahiplik kaydı KMP ayar klasörüne kopyalanmıyor (`yerel-kaynaklar.json` kopyalanıyor, `owned_projects.json` unutulmuş).
  3. Yalnız Python CLI kullanıp `settings.json` içine hiç `default_project_dir` yazmamış kullanıcılarda `~/Belgeler/Tefsir Defteri Projeleri` klasörü otomatik kontrol edilmiyor.
  4. Flatpak paketinde uygulama kimliği `.Kmp` kaldığı sürece kum havuzu `~/.var/app/io.github.vktx71.TefsirDefteri.Kmp/config` kullandığından eski Python Flatpak ayarları (`~/.var/app/io.github.vktx71.TefsirDefteri/config/tefsir-defteri`) görünmüyor ve göç hiç tetiklenmiyor.
- Öneri: `PythonGocu` içinde `last_opened` zamanları `Instant.parse` ile `sonAcilmalar` haritasına çevrilmeli, `owned_projects.json` kopyalanmalı ve `default_project_dir` yoksa `Belgeler/Tefsir Defteri Projeleri` varlığı da denetlenmelidir.

#### O-5. Ayarlar'da elle klasör yolu girişi `~` genişletmesi ve göreli yol doğrulaması yapmıyor; Defter klasörü taşıması `sonAcilmalar` ve açık eski kök izinlerini güncellemiyor
- Konumlar:
  - `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/giris/AyarlarSekmesi.kt:503-505`
  - `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/UygulamaKapsayici.kt:527-534,613-623,635-645`
- Ayrıntı:
  1. `KlasorSatiri` içindeki elle yol girişi (`AyarlarSekmesi.kt:504`) yazılan metni doğrudan `it.toPath()` ile iletiyor. Kullanıcı `~/Defterlerim` veya göreli `defterler` yazarsa `~` ev dizinine genişletilmiyor (çalışma dizininde `./~/Defterlerim` oluşturuluyor), göreli yol farklı çalışma dizinlerinde farklı yerlere çözülüyor ve `PaylasimDenetimi` (`segments.size >= 2`) nedeniyle dışa aktarılan dosyalar açılamıyor.
  2. Defter klasörü `tasi = true` ile taşındığında `ayarlar.sonAcilmalar` ve `ayarlar.gizlenenDefterler` içindeki eski `.tdp` yolları yeni köke çevrilmediği için taşınan tüm defterler `Dosya > Son Defterler` menüsünden düşüyor.
  3. Özel bir defter klasöründen (`/ozel1`) başka bir özel klasöre (`/ozel2`) `tasi = false` ("Yalnız klasörü değiştir") ile geçildiğinde, `/ozel1` altında açık duran defter oturumunun dışa aktardığı dosyaları açmak `izinleriGuncelle()` (`/ozel1` artık izinli köklerde olmadığından) `DosyaIslemSonucu.IZIN_YOK` ile başarısız oluyor.
  4. `klasorCakismasiniDenetle` (`UygulamaKapsayici.kt:613-619`) sembolik bağları çözmeden (`canonicalize` yerine yalnız sözlüksel `normalized()`) denetim yapıyor.
- Öneri: Elle girilen yol platform tarafında `~` genişletilip mutlak/kanonik yola çevrilmeli (veya mutlak olmayan yol reddedilmeli); `klasorDegisti` içinde `sonAcilmalar` ve `gizlenenDefterler` yolları güncellenmeli, `klasorCakismasiniDenetle` varsa kanonik yolları da karşılaştırmalıdır.

#### O-6. Flatpak başlatıcısı göreli CLI yollarını bozuyor; `jpackage` ikilisi ve `JAVA_TOOL_OPTIONS` standart hatayı (`stderr`) kirletiyor
- Konumlar:
  - `kmp/packaging/flatpak/tefsir-defteri-kmp.sh:11,25`
  - `kmp/packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.yml:37`
- Ayrıntı:
  1. `tefsir-defteri-kmp.sh:11` argüman sayısına bakmadan `cd "${HOME:-/}"` çalıştırdığı için `flatpak run ... export --project ihlas --format epub --output ./kitap.epub` gibi göreli dosya yolları kullanıcının bulunduğu dizin yerine ev dizinine göre çözülür.
  2. Gerçek çalıştırmada doğrulandığı üzere, `jpackage` tarafından üretilen `/app/lib/tefsir-defteri/bin/tefsir-defteri` ikilisi `rpm` ve `dpkg` bulunmayan sistemlerde (Arch Linux ve `org.freedesktop.Platform` Flatpak çalışma zamanı) her çalışmada `stderr` akışına `pure virtual method called` ve `terminate called without an active exception` satırlarını basmaktadır.
  3. Manifestteki `--env=JAVA_TOOL_OPTIONS=-Djava.util.prefs.userRoot=/var/config/java-prefs` ayarı da her JVM açılışında `stderr` üzerine `Picked up JAVA_TOOL_OPTIONS: ...` yazmaktadır (`java -version` ile doğrulandı).
- Öneri: `tefsir-defteri-kmp.sh` yalnız argümansız (arayüz) açılışta `cd "$HOME"` yapmalı; alt komut verildiğinde `jpackage` ikilisi yerine temiz çalışan `/app/lib/tefsir-defteri/lib/app/resources/tefsir-defteri-cli` betiğini çağırmalı; `java.util.prefs.userRoot` ise `JAVA_TOOL_OPTIONS` yerine `jvmArgs` / başlatıcı parametresi olarak verilmelidir.

---

### KÜÇÜK BULGULAR

#### Kü-1. Karşılama/Ayarlar/Sihirbaz ekranlarında F11 tam ekran durumu menü etiketi ve Esc tuşuyla eşlenmiyor
- Konumlar:
  - `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/Ana.kt:202-217`
  - `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MenuCubugu.kt:196`
- Ayrıntı: Defter açık değilken (`y.defterAcik == false`) `F11` tuşu pencereyi tam ekrana alıyor fakat `y.okumaModu` `false` kaldığı için `Görünüm` menüsünde etiket `"Tam ekrandan çık"` yerine `"Tam ekran"` olarak kalıyor ve `Esc` tuşu tam ekrandan çıkarmıyor (`PencereZemini` renk eşitlemesi ise her ekranda doğru çalışıyor).

#### Kü-2. Arapça (RTL) arayüzde sol/sağ ok tuşları ağaçta ters yönde çalışıyor
- Konum: `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterEkrani.kt:600-601,820`
- Ayrıntı: `MenuCubugu.kt:359-360`, `Bolucu.kt:61` ve `OkumaPaneliGorunumu.kt:458` sağdan sola düzende (`LayoutDirection.Rtl`) Sol/Sağ yönlerini çevirdiği ve ağaçtaki dal oku (`Icons.AutoMirrored.Outlined.ArrowRight`, `satır 820`) sola döndüğü halde, `AgacPaneli` klavye dinleyicisi `DirectionRight` tuşunu her zaman dal açmaya, `DirectionLeft` tuşunu dal kapatmaya bağlıyor.

#### Kü-3. GLX olmayan Linux ortamlarında Skiko yazılımsal çizime (`SOFTWARE`) kendiliğinden düşmüyor
- Konum: `kmp/desktopApp/build.gradle.kts:61`, `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/Ana.kt:124`
- Ayrıntı: Xvfb, uzak masaüstü (VNC/RDP) veya 3B hızlandırmasız sanal makinelerde OpenGL bağlamı kurulamadığında uygulama `org.jetbrains.skiko.RenderException: Cannot create Linux GL context` ile hata penceresi gösterip kapanıyor; `-Dskiko.renderApi=SOFTWARE` verildiğinde ise sorunsuz çalışıyor. Ortam değişkeni veya başlangıç geri dönüşü desteklenebilir.

#### Kü-4. `tefsir-defteri pin --json` kullanımı hata veriyor (`pin list --json` çalışıyor)
- Konumlar:
  - `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Ayristirici.kt:115-116,152-155`
  - `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Tanimlar.kt:52-55`
- Ayrıntı: `pin` alt komutu tek başına verildiğinde varsayılan `pin list` çalışırken, `pin --json` verildiğinde ayrıştırıcı varsayılan alt komuta düşmeden önce `"Önce komut verilmeli, seçenek değil: --json"` (çıkış kodu `2`) hatası üretiyor.

#### Kü-5. Kullanılmayan `eksikleriIndir` parametresi ve derleme/Gradle 10 uyarıları
- Konumlar:
  - `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MasaustuDefterEkrani.kt:110`
  - `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterEkrani.kt:217`
  - `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:722`
  - `kmp/desktopApp/build.gradle.kts:17,24,30,36,37,45` ve `kmp/shared/build.gradle.kts:50`
- Ayrıntı: Otomatik arka plan indirmesi her defter açılışında çalıştığı için `MasaustuDefterRotasi` ve `DefterRotasi` içindeki `eksikleriIndir: Boolean` parametresi artık hiç okunmuyor; `Komutlar.kt:722` satırında gereksiz `?:` uyarısı var; Gradle betiklerindeki `by getting`, `by tasks.registering` ve `compose.desktop.currentOs` çağrıları Gradle 10 uyumsuzluğu uyarısı üretiyor.

---

## 3. Güvenlik ve Kararlılık Değerlendirmesi (Doğrulanan Korumalar)

- Ağ ve SSRF koruması (`Ag.kt:68-188`, `Ag.masaustu.kt:39-85`): Yalnız `http`/`https` ve `80`/`443` portları, özel/yerel IPv4 ve IPv6 (IPv4-mapped ve 6to4 dahil) engeli, OkHttp `GuvenliDns` + `BaglantiHedefiDenetimi` soket IP doğrulaması, `Proxy.NO_PROXY`, HTTPS→HTTP yönlendirme engeli ve `10 MB` yanıt sınırı eksiksiz çalışıyor. Windows güncelleyicisi (`GuncellemeIndirici.kt:36-96`) yalnız sabit GitHub alan adlarına HTTPS üzerinden izin veriyor ve SHA-256 doğrulaması olmadan kurucuyu başlatmıyor.
- Dosya sistemi ve arşiv güvenliği (`DepoIceAktarici.kt:67-143`, `KapakDosyasi.kt:56-68`, `DefterDeposu.kt:242-274`, `Komutlar.kt:1035-1055`): ZIP yol geçişi (`..`, mutlak yol, sürücü harfi), sembolik bağ takibi, boyut/girdi sayısı sınırları, özel kapak kanonik ebeveyn kontrolü, CLI `--output` hedef koruması ve yabancı dosya bulunan defter klasörünün silinmemesi tam olarak doğrulanmıştır.
- HTML ve PDF içerik arındırması (`HtmlIsleyici.kt:153-214`, `MasaustuPdfUretici.kt:99-101`): Etkin içerik etiketleri kaldırılıyor, CSS içinde `url(...)`, `image-set(...)`, `expression`, `@import` veya ters eğik çizgi geçen satır içi stiller tümüyle düşürülüyor ve PDF üreticisi `data:` dışındaki tüm URI isteklerini reddediyor.
