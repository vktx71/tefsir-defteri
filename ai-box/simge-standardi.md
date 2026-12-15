# Simge standardı (2026-12-15)

Tek kaynak: `resources/io.github.vktx71.TefsirDefteri.svg`.
Tek betik: `python3 scripts/simgeleri_uret.py` (önizleme kolajını da üretmek için `--onizleme`).
Gerekenler: `rsvg-convert`, ImageMagick 7 (`magick`), DejaVu Sans yazı tipi (açık lisanslı, Bitstream Vera türevi).
Betik ürettiği dosyaların üzerine yazar; bu dosyalar elle düzenlenmez.

## Hangi dosya nereden üretilir

| Çıktı | Nasıl |
|---|---|
| `kmp/desktopApp/simgeler/tefsir-defteri.png` (256) | SVG'nin doğrudan render'ı |
| `kmp/desktopApp/simgeler/tefsir-defteri.ico` (16, 24, 32, 48, 64, 128, 256) | Her boyut SVG'den ayrı render, magick ile birleştirildi |
| `packaging/windows/msix/Assets/{Square44x44,Square71x71,Square150x150,Square310x310,StoreLogo}Logo*.png` | SVG render'ı: nitelendirilmemiş dosya (temel boyut) ile scale-100/125/150/200/400 |
| `Square44x44Logo.targetsize-{16,24,32,48,256}[_altform-unplated / _altform-lightunplated].png` | SVG render'ı |
| `Wide310x150Logo[.scale-*].png` | Simge, saydam geniş tuvalin ortasında |
| `docs/magaza/microsoft/simge-300.png` | Tam kare türev (aşağıda), opak |
| `docs/magaza/play/simge-512.png` | Tam kare türev: yuvarlatılmış zemin ve kenar çizgisi kaldırılır, viewBox 8..120 olur, zemin geçişi kenara kadar uzar. 512x512, RGBA (32 bit), tamamen opak |
| `docs/magaza/play/tanitim-1024x500.png` | Yeşil geçiş zemin, solda simge, sağda DejaVu Sans Bold "Tefsir Defteri" ve "Tefsirlerden kendi derlemeni oluştur". Opak, 32 bit |
| `kmp/androidApp/src/main/res/drawable/ic_launcher_foreground.xml` | Betikteki küçük SVG→VectorDrawable dönüştürücüsü (path, rect, line, rotate grubu, doğrusal geçişler). Zemin dikdörtgenleri atlanır; içerik ortalanır ve en uzak noktası 31dp yarıçapa ölçeklenir (güvenli alan 33dp). Ölçek denetimi betikte yapılır: 33dp aşılırsa betik hata verir |
| `.../drawable/ic_launcher_background.xml` | SVG'deki `zemin` geçişi (#1d6b52 → #0d3b2c), 108dp tam kare |
| `.../drawable/ic_launcher_monochrome.xml` | Aynı geometri, tek renk: sayfalar kontur, satırlar ve kalem dolu |
| `ai-box/simge-onizleme.png` | Kolaj: kaynak, masaüstü, Android katmanları (güvenli alan çemberiyle, daire, yuvarlak kare ve yumuşak maskeli, temalı), Play, Microsoft, MSIX, tanıtım ve geniş döşeme. Android önizlemesi, üretilen XML'den yeniden SVG'ye çevrilerek render edilir |

Elle yapılan bağlantılar:
- `mipmap-anydpi-v26/ic_launcher.xml`: background, foreground ve monochrome katmanları yeni drawable'lara bağlandı. Kullanılmayan `ikon_zemini` ve `ikon_on` renkleri `colors.xml` dosyasından çıkarıldı.
- minSdk 26 olduğu için eski API'lere yönelik mipmap PNG'leri gerekmiyor, eklenmedi.
- `AppxManifest.xml`: `uap:DefaultTile` eklendi (Wide310x150, Square310x310, Square71x71, ShortName, ShowNameOnTiles). Mevcut Logo, Square44 ve Square150 yolları aynı kaldı.
- `packaging/windows/README.md`: Assets'in kaynağı ve makepri notu güncellendi.

## Doğrulama

- `python3 scripts/simgeleri_uret.py --onizleme`: hatasız çalıştı. Android ön planının en uzak noktası 31.00dp (sınır 33dp).
- Mağaza görselleri: 512x512, 1024x500 ve 300x300; `srgba` 4 kanal; `%[opaque]=True`. Türkçe harfler (ı, ş) kolajda düzgün görünüyor.
- `pytest tests/test_msix.py`: 25 test geçti. Nitelendirilmemiş 44, 50 ve 150 dosyalarının boyutları korunuyor. Manifest XML olarak ayrıştırılıyor.
- `kmp: ./gradlew :androidApp:assembleRelease`: BUILD SUCCESSFUL. `aapt2 dump xmltree` ile APK içindeki adaptive-icon dosyasında background, foreground ve monochrome katmanlarının üçünün de bulunduğu görüldü.
- `kmp: ./gradlew allTests`: BUILD SUCCESSFUL.
- Emülator: bu makinede tanımlı AVD ya da bağlı cihaz yoktu. Görünüm, render önizlemesiyle (maskeler ve temalı simge) doğrulandı. Gerçek cihazda bir kez bakılması önerilir.
- Flatpak: iki manifest de (`packaging/flatpak/io.github.vktx71.TefsirDefteri.yml:98`, `kmp/packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.yml:54,69`) aynı `resources/io.github.vktx71.TefsirDefteri.svg` dosyasını kuruyor. Dokunulmadı.

## Açık notlar

- Depoda MSIX'i paketleyen betik ya da iş akışı yok; README'de anlatılıyor, `windows-yayin.yml` içinde makeappx adımı bulunmuyor. Scale/targetsize varyantlarının Windows tarafından seçilmesi için paketlemede `makepri new` ile `resources.pri` üretilmesi gerekir. Üretilmezse nitelendirilmemiş dosyalar kullanılır, paket yine de bozulmaz.
- Masaüstü PNG'si yeniden üretildi ve önceki dosyayla bayt bayt aynı çıktı. ICO'ya 24 piksel boyutu eklendi.
