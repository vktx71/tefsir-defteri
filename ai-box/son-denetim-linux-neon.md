# Tefsir Defteri KMP — Linux Yayın Öncesi Son Denetim Raporu

- **İncelenen kayıt:** `gelistirme` dalı, `4c77a6c` (`kmp: Türkçe Windows jpackage ProcessEnvironment düzeltmesi ve F11 tam ekran pencere zemini`)
- **Uygulama sürümü:** `0.17.1` (`kmp/gradle.properties:9`)
- **Denetim kapsamı:** `kmp/desktopApp/`, `kmp/cli/`, `kmp/shared/` ve `kmp/packaging/flatpak/` (kaynak kod değiştirilmeden gerçek çalıştırma, birim testleri ve kod denetimi)

---

## 1. Yürütülen Testlerin Özeti

### 1.1 Birim Testleri (Yalıtılmış `4c77a6c` kopyasında, `xvfb-run` ile)
| Görev | Test Paketi | Test Sayısı | Başarısız | Hata | Atlanan | Sonuç |
| --- | ---: | ---: | ---: | ---: | ---: | --- |
| `:shared:masaustuTest` | 84 | 521 | 0 | 0 | 0 | GEÇTİ |
| `:desktopApp:jvmTest` | 6 | 30 | 0 | 0 | 0 | GEÇTİ |
| `:cli:test` | 5 | 49 | 0 | 0 | 0 | GEÇTİ |
| **Toplam** | **95** | **600** | **0** | **0** | **0** | **GEÇTİ** |

- `:cli:installDist` dağıtımı hatasız üretildi.

### 1.2 Kotlin CLI Gerçek Çalıştırma Testleri (`TEFSIR_DEFTERI_KOK` geçici klasöründe)
- **Temel komutlar:** `--version` (`tefsir-defteri 0.17.1`), `sources`, `tafsirs`, `surahs`, `manual`, `pin add/list`, `recent`, `project info` sorunsuz çalıştı.
- **İndirme ve hata kodu:** `006-001` (Taberi / `quran.com`) gerçek ağ üzerinden Fâtiha 1-2 ayetleri indi ve sonraki komutlarda önbellekten okundu. Dış site erişim/ayıklama hatalarında (`001-012`, `003-001`) açıklayıcı hata iletisi ve `EXIT_DOWNLOAD_ERRORS = 2` çıkış kodu döndü.
- **Yerel kaynak + Yönlendirme + Otomatik yok sayma:** `kaynak ekle --yerel` ile eklenen `100-001` kaynağında `crossref --keyword "100=bakınız"`, `crossref --json`, `crossref --apply`, `crossref --ignore-redirect-only`, `crossref --ignore` / `--include-ignored` / `--unignore` akışlarının tamamı doğrulandı (yalnız yönlendirme içeren ayet otomatik yok sayıldı, hedef ayet yalnız atıf veren tefsirde listelendi).
- **Dışa aktarma ve doğrulama:**
  - **EPUB:** `epubcheck` (EPUB 3.3 kuralları) ile doğrulandı: **0 fatal, 0 error, 0 warning, 0 info**.
  - **HTML:** Tek dosya çıktı üretildi; `Content-Security-Policy` (`default-src 'none'; img-src data:; style-src 'unsafe-inline'; font-src data:`) ve gömülü 2 adet `data:font` (Amiri Regular/Bold) doğrulandı.
  - **PDF (Açık, Koyu, İkisi):** `kitap-acik.pdf`, `kitap-koyu-tek.pdf`, `kitap-ikisi.pdf` ve `kitap-ikisi-koyu.pdf` dosyalarının tamamı 50 sayfa olarak üretildi; dördünde de `/Outlines` yer imi ağacının (kapak, İçindekiler ve bölüm başlıkları dahil 7 yer imi) bulunduğu doğrulandı.
- **Önbellek araçları:** `cache --info`, `cache --temizle-hatali`, `cache --hiza-denetle --tafsirs 006-001` (2 kayıt denetlendi, 0 hata) ve `cache --clear` sorunsuz çalıştı.

### 1.3 Masaüstü Uygulaması ve Güvenlik Denetimi
- **Doğrulanan alanlar:** Çoklu panel/sekme düzeni (`MasaustuDefterEkrani.kt`, `OkumaPaneliGorunumu.kt`), koyu/açık Compose üst menü çubuğu ve Alt erişim harfleri (`MenuCubugu.kt`), F11 tam ekran pencere zemini boyaması (`Ana.kt:320-323`, `PencereGorunumu.kt:57-68`), Ctrl+F / F3 metin içi arama (`OkumaPaneliGorunumu.kt`), koyu/açık sağ tık menüsü (`MasaustuKoku.kt:125-131`, `OkumaPaneliGorunumu.kt:282-288`), Arapça RTL/Amiri ve çeviriyazı (`OkumaBicimleyici.kt`, `OkumaSekmesi.kt`, `OkumaYazisi.kt`), Ayarlar'dan günlük tabanlı SHA-256 doğrulamalı Defter/Önbellek klasörü taşıma (`DefterTasiyici.kt`, `UygulamaKapsayici.kt:547-645`, `AyarlarSekmesi.kt`), Python göçü (`PythonGocu.kt`), SSRF/DNS/soket IP koruması (`Ag.masaustu.kt`), HTML arındırma (`HtmlIsleyici.kt`), ZIP Slip/Bomb sınırları (`DepoIceAktarici.kt`) ve SHA-256 doğrulamalı güncelleme indiricisi (`GuncellemeIndirici.kt`).

---

## 2. Bulgular (Öncelik Sırasına Göre)

### Kritik
*Kritik düzeyde bulgu saptanmadı.*

---

### Önemli

1. **Çoklu okuma panelinde sayfa içi bağlantıların (`#dipnot`) yanlış paneli kaydırması (global `listeDurumuRef`)**
   - **Konum:** `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/OkumaSekmesi.kt:413-415`, `:429`, `:500`, `:548`
   - **Sorun:** `listeDurumuRef` dosya düzeyinde tekil bir değişken (`private var listeDurumuRef: LazyListState? = null`) olarak tutuluyor ve her `OkumaMetni` çağrısı kompozisyonda bu ortak değişkenin üzerine yazıyor (`:429`). Masaüstünde birden çok okuma paneli açıkken 1. paneldeki bir sayfa içi bağlantıya (`href="#hedef"`) tıklandığında `baglantiyaGit` en son çizilen diğer panelin `LazyListState` nesnesini kaydırır. Ayrıca `val yalin = remember(b, amiri) { annotated(b, amiri, baglantiyaGit) }` (`:500`) `listeDurumu` değişimini anahtar olarak içermez.
   - **Öneri:** Dosya düzeyindeki `listeDurumuRef` kaldırılmalı; `baglantiyaGit` işlevi `listeDurumu` (`:419`) tanımından sonra yerel `listeDurumu`'nu doğrudan yakalayacak şekilde taşınmalı ve `remember(b, amiri, listeDurumu)` kullanılmalıdır.

---

### Orta

1. **Flatpak'te `TEFSIR_DEFTERI_VERI` değişkeninin iç uygulama verilerini (`yerel-kaynaklar/`, `hata-gunlugu.txt`) `Belgeler/Tefsir Defteri/` içine yazması**
   - **Konum:** `kmp/shared/src/masaustuMain/kotlin/com/vktx71/tefsirdefteri/uygulama/MasaustuPlatformHizmetleri.kt:46-47`, `:57-58`, `:165`; `kmp/packaging/flatpak/tefsir-defteri-kmp.sh:5-8`, `:22`; `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/Ana.kt:134`
   - **Sorun:** Belge yorumu (`MasaustuPlatformHizmetleri.kt:46-47`) `TEFSIR_DEFTERI_VERI` değişkeninin yalnızca defter kökünü değiştireceğini söyler; ancak `:58` satırı `k.copy(veri = v, defter = v)` ile `veri` klasörünü de değiştirir. Flatpak başlatıcısı `TEFSIR_DEFTERI_VERI="$BELGELER/Tefsir Defteri"` verdiğinden `yerel-kaynaklar/` ve `hata-gunlugu.txt` XDG veri klasörü yerine kullanıcının `Belgeler/Tefsir Defteri/` klasöründe oluşur.
   - **Öneri:** `:58` satırında yalnızca defter kökü (`k.copy(defter = v)`) güncellenmelidir.

2. **F11 tam ekran okuma modundayken açık Ctrl+F arama çubuğunda `Esc` tuşunun aramayı kapatmak yerine tam ekrandan çıkması**
   - **Konum:** `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/Ana.kt:213-217`, `:245-266`; `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MasaustuDefterEkrani.kt:314`; `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/OkumaPaneliGorunumu.kt:221`, `:261-274`
   - **Sorun:** Pencere düzeyindeki `Window(onPreviewKeyEvent = ...)` olayı alt bileşenlerden önce işler. F11 okuma modu (`okumaModu == true`) etkinken `Ctrl+F` arama çubuğu açık veya `Ctrl+A` ile tüm metin seçili (`tumuSecili == true`) iken `Esc` basıldığında `Komut.GERI` doğrudan `Ana.kt:213` tarafından tüketilir ve tam ekrandan çıkılır; arama çubuğu kapanmaz ya da seçim kalkmaz.
   - **Öneri:** Etkin panelde metin araması açıksa veya `tumuSecili` etkinse `Komut.GERI` önce onu kapatıp `true` döndürmeli, ancak kapalıysa tam ekrandan çıkmalıdır.

3. **Flatpak kurulumunda Python sürümünden otomatik ayar göçünün çalışmaması**
   - **Konum:** `kmp/packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.yml:31-33`; `kmp/shared/src/masaustuMain/kotlin/com/vktx71/tefsirdefteri/uygulama/MasaustuPlatformHizmetleri.kt:182-198`
   - **Sorun:** Flatpak kum havuzunda `XDG_CONFIG_HOME` `~/.var/app/io.github.vktx71.TefsirDefteri.Kmp/config` olarak yönlendirilir ve manifestte host `~/.config/tefsir-defteri` okuma izni yoktur. Bu yüzden `pythondanGocEt()` mevcut yerel Python sürümünün `settings.json`, `recent_projects.json` ve `yerel-kaynaklar.json` dosyalarını bulamaz.
   - **Öneri:** Flatpak kurulumunda Python göçü hedefleniyorsa `--filesystem=xdg-config/tefsir-defteri:ro` izni ve ilgili yol kontrolü eklenmeli; kum havuzu gereği bilinçli dışarıda bırakılıyorsa `kmp/packaging/flatpak/README.md` içinde belirtilmelidir.

---

### Küçük

1. **Flatpak `metainfo.xml` sürüm ve kategori tutarsızlığı**
   - **Konum:** `kmp/packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.metainfo.xml:39-42`, `:47`; `kmp/packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.desktop:13`; `kmp/gradle.properties:9`
   - **Sorun:** Uygulama sürümü `0.17.1` iken `metainfo.xml:47` hâlâ `<release version="0.1.0" date="2026-12-03">` taşımaktadır. Ayrıca `.desktop:13` `Education;Literature;`, `metainfo.xml:40-41` ve `desktopApp/build.gradle.kts:98` ise `Office;Education;` kategorilerini kullanmaktadır.

2. **Defter kapalıyken (karşılama ekranında) F11 tam ekranında menü etiketi ve `Esc` davranışı**
   - **Konum:** `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/Ana.kt:207-217`; `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MenuCubugu.kt:196`
   - **Sorun:** Karşılama ekranında F11 ile tam ekrana geçildiğinde `yonlendirici.okumaModu` `false` kaldığı için `Görünüm` menüsü hâlâ `"Tam ekran"` gösterir (`MenuCubugu.kt:196`) ve `Esc` tuşu tam ekrandan çıkarmaz (`Ana.kt:213`).

3. **Derleme ve Gradle 10 kullanımdan kalkma (deprecation) uyarıları**
   - **Konum:** `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:722` (gereksiz `?:`), `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/Ana.kt:244` (`painterResource`), `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MenuCubugu.kt:266` (`Icons.Outlined.ManageSearch` -> `AutoMirrored`), `kmp/shared/src/masaustuMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/MasaustuPdfUretici.kt:90` (`useFastMode()`), `kmp/desktopApp/build.gradle.kts:17,24,30,35-37,45`, `kmp/shared/build.gradle.kts:50`.
   - **Not:** Çalışma anında hata üretmez; bir sonraki bakım turunda temizlenebilir.

---

## 3. Yayın Hazırlık Değerlendirmesi

Kritik hata bulunmamaktadır; 600/600 birim testi, EPUB 3.3 (`epubcheck`) doğrulaması, açık/koyu/ikisi PDF ve yer imi üretimi ile CLI/önbellek araçlarının tamamı geçmiştir. Yayın öncesinde özellikle çoklu paneldeki global `listeDurumuRef` (`OkumaSekmesi.kt:548`) düzeltmesi ile Flatpak `metainfo.xml` sürüm güncellemesi ve `TEFSIR_DEFTERI_VERI` ayrımı önerilir.
