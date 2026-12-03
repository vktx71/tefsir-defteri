# Tefsir Defteri KMP — Linux Masaüstü ve Kotlin CLI Bağımsız Test Raporu

Tarih: 2026-12-03
Test Ortamı: Linux (Arch tabanlı container), OpenJDK 21.0.12.1, Gradle 9.9.3
Kapsam: `:desktopApp:jvmTest`, `:cli:test`, `:shared:masaustuTest`, `:cli:installDist` canlı çalıştırma, `kmp/desktopApp/` arayüz ve erişilebilirlik incelemesi, `kmp/packaging/flatpak/` doğrulaması. Kaynak kodda hiçbir değişiklik yapılmadı.

---

## 1. Test Özeti

### 1.1 Birim Testleri
- `:desktopApp:test` görevi proje KMP `jvm()` hedefi kullandığı için mevcut değil; doğru görev `:desktopApp:jvmTest`.
- `./gradlew :desktopApp:jvmTest :cli:test :shared:masaustuTest :cli:installDist` komutu başarıyla geçti (`BUILD SUCCESSFUL`):
  - `:desktopApp:jvmTest`: 2 test sınıfı, **9 test**, 0 başarısız, 0 hata, 0 atlanan.
  - `:cli:test`: 2 test sınıfı, **24 test**, 0 başarısız, 0 hata, 0 atlanan.
  - `:shared:masaustuTest`: 62 test sınıfı, **399 test**, 0 başarısız, 0 hata, 0 atlanan.
  - Toplam: **66 sınıf, 432 test — tamamı geçti.**

### 1.2 Kotlin CLI Gerçek Çalıştırma Testleri
Geçici dizinlerde (`TEFSIR_DEFTERI_KOK=/tmp/tefsir-cli-neon-*`) `:cli:installDist` çıktısı (`kmp/cli/build/install/tefsir-defteri/bin/tefsir-defteri`) ile çalıştırıldı ve test sonrası geçici dizinler temizlendi:
- `--version` (`tefsir-defteri 0.1.0`, çıkış 0), `--help` (çıkış 0), `manual` (çıkış 0), bilinmeyen komut (çıkış 2) beklendiği gibi çalıştı.
- `sources`, `tafsirs --language ar/tr`, `surahs`, `new`, `recent`, `project info`, `cache --info` sorunsuz çalıştı.
- Canlı indirme: `006-001` (Taberi Tefsiri — Quran.com API, Arapça) başarıyla indirildi ve önbelleğe yazıldı; `001` (Tefsir Sitesi) `içerik ayıklanamadı`, `003` (Diyanet) `Sure haritası boş geldi` hatası döndürdü, `project download` beklendiği gibi `2` koduyla çıktı.
- Dışa aktarma:
  - **EPUB**: Gerçek Arapça içerikli `canli.epub` (1.1 MB) ve eksik içerikli `test.epub` (1.1 MB) üretildi; her ikisi de `epubcheck` (EPUB 3.3 kuralları) ile **0 fatal, 0 hata, 0 uyarı** aldı.
  - **HTML**: `canli.html` (1.2 MB) üretildi; gömülü Amiri yazı tipi, `dir="rtl"` ve `lang="ar"` (83 öğe) doğrulandı.
  - **Açık / Koyu PDF**: `acik.pdf` (649 KB), `ikisi.pdf` + `ikisi-koyu.pdf`, gerçek Arapça içerikli `canli.pdf` (718 KB) + `canli-koyu.pdf` (720 KB) üretildi (`%PDF-1.6`, `pdfinfo` PDF 1.7, `pdftotext` ile Arapça harf birleştirmesi ve RTL sıralaması doğrulandı).
  - İki gerçek CLI hatası saptandı (aşağıda Önemli #3 ve #4).

---

## 2. Bulgular (Öncelik Sırasına Göre)

### Kritik

#### K1. Yüksek kontrast (Koyu ve Açık) temalarda etkin panel sekme çubuğu ve etkin ağaç satırı okunamaz kontrastta (1.55:1 – 2.33:1)
- **Konum**:
  - `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/OkumaPaneliGorunumu.kt:169-174`, `210-229`
  - `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterEkrani.kt:595-597`, `629`
  - `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/tema/Renk.kt:94-170`
- **Sorun ve Kanıt**:
  - `PanelBasligi`, odaklanılmış paneli `Surface(color = primaryContainer)` ve etkin paneli `Surface(color = secondaryContainer)` ile çizer. İçindeki `SekmeCubugu` ise `PrimaryScrollableTabRow` bileşeninde yalnızca `containerColor = Color.Transparent` verir; `contentColor` ve sekme göstergesi rengini `LocalContentColor.current` (`onPrimaryContainer` / `onSecondaryContainer`) yerine Material 3 varsayılanlarına (`onSurface` / `primary`) bırakır (`kmp/desktopApp/build/ekran-goruntuleri/coklu-panel.png` görüntüsünde de sekme etiketlerinin `primary` rengiyle çizildiği doğrulandı).
  - Benzer şekilde `AgacSatirGorunumu` etkin satırda `containerColor = secondaryContainer` kullanırken `ListItemDefaults.colors` içinde `headlineColor` belirtmez ve 629. satırda metin rengini açıkça `MaterialTheme.colorScheme.onSurface` olarak sabitler.
  - WCAG 2.1 kontrast oranları (minimum AA eşiği 4.5:1):
    - `KaranlikYuksekKontrastSema`: `primary (#B8FFDE)` / `primaryContainer (#7DD3AF)` = **1.56:1**; `onSurface (#FFFFFF)` / `primaryContainer (#7DD3AF)` = **1.78:1**; `onSurface (#FFFFFF)` / `secondaryContainer (#B2C8BC)` = **1.77:1**. (Oysa `onPrimaryContainer #000E08` kullanıldığında **11.07:1** olur.)
    - `AcikYuksekKontrastSema`: `primary (#003324)` / `primaryContainer (#00543C)` = **1.56:1**; `onSurface (#000000)` / `primaryContainer (#00543C)` = **2.33:1**; `onSurface (#000000)` / `secondaryContainer (#3A4D44)` = **2.32:1**. (Oysa `onPrimaryContainer #FFFFFF` kullanıldığında **9.00:1** olur.)
  - Normal `KaranlikSema` (5.46:1 – 14.42:1) ve `AcikSema` (4.99:1 – 16.30:1) ile `KontrastKoruma.okumaIcin` (koyu zeminde siyah `#A6A6A6` 7.60:1, lacivert `#7979FF` 5.31:1) WCAG AA'yı geçiyor; ancak görme engelli kullanıcılar için açılan Yüksek Kontrast modları sekme ve aktif ağaç satırlarını okunamaz hale getiriyor.

---

### Önemli

#### O1. `Esc` (`Komut.GERI`) öncelik sırası hatası: Kısayollar, Hakkında veya onay penceresi açıkken arkadaki görünümü değiştiriyor
- **Konum**:
  - `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/Ana.kt:119-124`
  - `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/KomutYonlendirici.kt:34-43`
  - `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MasaustuDefterEkrani.kt:246`
  - `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MasaustuKoku.kt:126`
- **Sorun ve Kanıt**:
  - `Window.onPreviewKeyEvent`, `Esc` tuşunu alt bileşenlerden önce `yonlendirici.calistir(Komut.GERI)` işlevine iletir.
  - `calistir` önce `ekran` ve `gezinme` işleyicilerini çağırır; `kisayollarAcik || hakkindaAcik` kontrolü en sondadır.
  - Kullanıcı Dışa Aktar, Defter Bilgisi veya Ayarlar ekranındayken `F1` (Kısayollar) ya da Hakkında penceresini açıp `Esc`'e bastığında iletişim kutusu kapanmaz; arkadaki ekran Okuma'ya veya önceki rotaya döner. Aynı şekilde Dışa Aktar ekranında `eksikliDisaAktarmaSorusu` iletişim kutusu açıkken `Esc` iletişim kutusunu kapatmak yerine `gorunum = DefterGorunumu.OKUMA` yaparak olayı tüketir.

#### O2. CLI `export --format pdf --pdf-theme dark --output <yol>` verilen dosya adını bozup `-koyu` eki ekliyor
- **Konum**: `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:839-845`
- **Sorun ve Kanıt**:
  - Gerçek çalıştırma komutu:
    `tefsir-defteri export --project "Test Defteri" --format pdf --pdf-theme dark --output /tmp/.../out/koyu.pdf`
  - Üretilen çıktı:
    `Dışa aktarıldı: /tmp/.../out/koyu-koyu.pdf`
  - `Komutlar.kt:841`, `uretilen.name.endsWith(koyuAd)` koşulunu tek dosya (`dark`) modunda da uyguladığı için kullanıcının `--output` ile verdiği kesin dosya yolunu yok sayıp `-koyu.pdf` ekliyor. Bu ek yalnızca `both` (`ikisi`) temasında ikinci dosya için kullanılmalıdır.

#### O3. CLI `crossref --apply --json` çıktısı geçerli JSON değil
- **Konum**: `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:748-794`
- **Sorun ve Kanıt**:
  - Gerçek çalıştırma komutu:
    `tefsir-defteri crossref --project "Yonlendirme Test" --apply --no-download --json`
  - Standart çıktı:
    ```
    []
    Eklenecek eksik referans yok.
    ```
  - `json.loads` doğrulaması `JSONDecodeError: Extra data: line 2 column 1 (char 3)` ile başarısız oldu. `--apply` dalındaki `yaz(...)` ve `indir(...)` çağrıları `--json` bayrağını kontrol etmeden stdout'a düz metin basıyor.

#### O4. Okuma dışındaki görünümlerde (`DISA_AKTAR`, `DEFTER`) okuma kısayolları gizli panelleri değiştiriyor
- **Konum**: `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MasaustuDefterEkrani.kt:214-237`
- **Sorun ve Kanıt**:
  - Kullanıcı `DISA_AKTAR` veya `DEFTER` sekmesindeyken `Ctrl+W`, `Ctrl+Tab`, `Ctrl+Shift+Tab`, `Alt+Sol/Sağ`, `Ctrl++/-` ve `Ctrl+Shift+W` kısayolları `gorunum == DefterGorunumu.OKUMA` denetimi olmadan `duzen` durumunu değiştiriyor; görünmeyen panellerdeki sekmeler kullanıcı fark etmeden kapanabiliyor veya kayabiliyor.

---

### Orta

#### M1. Sekme çubuğunda sağ tık menüsü yok; ağaç sağ tık menüsünde "Yeni panelde aç" yok; dar panellerde sekme taşması belirsiz
- **Konum**:
  - `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/OkumaPaneliGorunumu.kt:202-232`
  - `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MasaustuDefterEkrani.kt:336-340`
  - `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterEkrani.kt:403, 608, 640`
- **Sorun ve Kanıt**:
  - `Modifier.sagTiklama` tüm projede yalnızca ağaç satırlarında (`DefterEkrani.kt:608, 640`) kullanılıyor. Okuma panelindeki sekmelerde sağ tık menüsü (ör. "Sekmeyi kapat", "Diğerlerini kapat", "Diğer panelde aç") veya orta tıkla kapatma bulunmuyor.
  - Ağaçta `bolunmus = false` sabitlendiği ve `AgacEylemi.YeniSekmedeAc` sol tıkla aynı `onYaprak(e.sekme, false)` çağrısını yaptığı için ağaçtan doğrudan yeni/başka bir panelde açma eylemi yok.
  - `kmp/desktopApp/build/ekran-goruntuleri/coklu-panel.png` görüntüsünde Panel 1 iki sekme taşımasına rağmen dar genişlikte ikinci sekme görünmüyor ve taşmayı belirten kaydırma oku yok; ayrıca sekme kapatma `X` düğmesi panel kapatma `X` düğmesiyle doğrudan yan yana durduğundan yanlışlıkla tüm paneli kapatma riski oluşturuyor.

#### M2. Panel düzeni 800 ms gecikmeyle kaydediliyor (erken kapatmada kayıp riski); `etkinPanel` ve panel yazı ölçeği (`olcek`) saklanmıyor
- **Konum**:
  - `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MasaustuDefterEkrani.kt:152-155`
  - `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/okuma/PanelDuzeni.kt:53-63, 208-213`
- **Sorun ve Kanıt**:
  - `LaunchedEffect(duzen, model.acikDugumler)` içinde `delay(800)` bulunduğu için değişiklikten hemen sonra defter veya pencere kapatılırsa coroutine iptal olur ve son panel/sekme durumu diske yazılmaz.
  - `PanelDuzeni.arayuzDurumuna` yalnızca panel listesi, yön ve sekmeleri kaydeder; etkin panel numarası ve her panelin bağımsız `olcek` değeri kaydedilmediğinden defter yeniden açıldığında odak `Panel 1`'e, panel yazı boyutu `%100`'e sıfırlanır.

#### M3. CLI indirme hatalarında çıkış kodu tutarsızlığı ve `crossref --apply` gereksiz tefsir indirmesi
- **Konum**:
  - `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:247, 488, 504, 793` (karşılaştırma: `534-538`, `906-910`)
  - `kmp/cli/src/main/resources/kilavuz.md:17`
- **Sorun ve Kanıt**:
  - `kilavuz.md:17` indirilemeyen öge kaldığında çıkış kodunun `2` olduğunu belirtir. `project download` ve `cache` hata durumunda `2` dönerken, gerçek çalıştırmada `tefsir-defteri new --name "Hata Test" --ayahs "1:1" --tafsirs "001-001"` komutu `[1/1] HATA` üretmesine karşın `0` koduyla çıktı (`add-ayahs`, `add-tafsirs`, `crossref --apply` da aynı durumda `indir(...)` sonucunu denetlemiyor).
  - `crossref --apply` (`Komutlar.kt:793`) eklenen yönlendirme ayetlerini yalnızca atıf veren tefsirlerde listelenmek üzere işaretlediği halde `indir(sonuc.eklenenAyetler, sonuc.defter.sira, sessiz = true)` ile projedeki tüm (yok sayılmış dahil) tefsirler için indirme başlatıyor.

#### M4. Flatpak paketleme eksikleri: `kmp/packaging/flatpak/.derleme/` gitignore dışı, `metainfo.xml` alanları ve `.desktop` `MimeType` eksik
- **Konum**:
  - `kmp/packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.metainfo.xml:1-49`
  - `kmp/packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.desktop:8`
  - `kmp/packaging/flatpak/kur.sh:15-16`
  - `.gitignore:29`
- **Sorun ve Kanıt**:
  - `kur.sh:16` derleme klasörünü `kmp/packaging/flatpak/.derleme` içine oluşturur; `.gitignore:29` yalnızca kök `packaging/flatpak/.derleme/` yolunu dışladığı için `git check-ignore kmp/packaging/flatpak/.derleme/` sonucu `NOT IGNORED` çıktı.
  - `io.github.vktx71.TefsirDefteri.Kmp.metainfo.xml` geçerli XML olmakla birlikte Flathub/AppStream doğrulamasının istediği `<url type="homepage">` (ve `<screenshots>`) öğelerini içermiyor.
  - `.desktop` dosyasında `Exec=tefsir-defteri-kmp %f` bulunduğu (`Ana.kt:77` `.tdp` açabildiği) halde `MimeType=` tanımı yok.
  - **Olumlu kontroller**: `kur.sh` ve `tefsir-defteri-kmp.sh` çalıştırılabilir (`0755`) ve `sh -n` temiz; YAML ve XML sözdizimi geçerli; `desktopApp/build.gradle.kts` (`packageName = "tefsir-defteri"`, `mainClass = ...AnaKt`) ile manifest (`cp -a tefsir-defteri/.`), başlatıcı (`exec /app/lib/tefsir-defteri/bin/tefsir-defteri "$@"`) ve `StartupWMClass` birebir uyumlu; simge dosyası `resources/io.github.vktx71.TefsirDefteri.svg` mevcut; `:ro` dosya sistemi izinleri yalnızca kapak/yerel kaynak seçicisi için kullanıldığından tutarlı.

---

### Küçük

#### U1. Arapça (RTL) arayüzde boş panel açıklaması yön hatası ve Arapça PDF başlığında parantez kayması
- **Konum**:
  - `kmp/shared/src/commonMain/composeResources/values-ar/strings_masaustu.xml:32`
  - `kmp/shared/src/masaustuMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/MasaustuPdfUretici.kt`
- **Kanıt**:
  - Arapça arayüzde `LayoutDirection.Rtl` ile ağaç paneli sağda yer alır, ancak `ms_panel_bos_aciklama` metni "من الشجرة على اليسار" ("soldaki ağaçtan") diyor.
  - Canlı Arapça Taberi PDF çıktısında `pdftotext` ile `Fatiha - Ayet 1 - Taberi Tefsiri (quran.com)` başlığının RTL kapsayıcı içinde kapanış parantezinin başa kaydığı (`)Fatiha - Ayet 1 - Taberi Tefsiri (quran.com`) görüldü.

#### U2. Kısayol yardım listesi eksik, ağaç odak göstergesi yok, yerleşim menüsünde seçili durum görünmüyor
- **Konum**:
  - `kmp/shared/src/commonMain/composeResources/values/strings_masaustu.xml:23` (ve `values-en`, `values-ar`)
  - `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MasaustuDefterEkrani.kt:328-333`
  - `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/Ana.kt:205-206`
- **Kanıt**:
  - `Kisayollar.kt`'de tanımlı `Ctrl+Q` (Çıkış) ve `F1` (Kısayollar) yardım penceresindeki `ms_kisayol_listesi` metninde yer almıyor.
  - `F6` ile odak ağaca geçtiğinde ağaç kapsayıcısında görsel odak çerçevesi çizilmiyor; ekran okuyucu alt durum çubuğundan duyursa da az gören büyüteç kullanıcısı için görsel odak belirsiz kalıyor.
  - Görünüm menüsündeki "Yan yana" ve "Alt alta" öğeleri sıradan `Item` olduğu için etkin yerleşim menüden anlaşılmıyor.

#### U3. Gradle 9.9.3 ve Compose kullanımdan kalkma (deprecation) uyarıları
- **Konum**:
  - `kmp/desktopApp/build.gradle.kts:17, 22, 27, 32-34, 42`
  - `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/Ana.kt:118`
  - `kmp/desktopApp/src/test/kotlin/com/vktx71/tefsirdefteri/masaustu/CokluPanelArayuzTest.kt:49`
- **Kanıt**: Derleme sırasında `getting`, `registering`, `compose.desktop.currentOs`, `compose.uiTest`, `painterResource(String)` ve `runDesktopComposeUiTest` için Gradle 10 / Compose uyumluluk uyarıları üretiliyor.
