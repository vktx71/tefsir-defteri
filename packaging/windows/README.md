# Windows Paketleme

Windows için hazır kurulum dosyası GitHub Actions'ta üretilir
(`.github/workflows/windows-yayin.yml`). `v*` etiketi itildiğinde:

1. Testler koşar, etiket ile `src/__init__.py` sürümü karşılaştırılır.
2. MSYS2'den Pango ve bağımlılıkları `build/gtk` altına toplanır
   (`pango_topla.sh`); WeasyPrint PDF için bunlara ihtiyaç duyar.
3. PyInstaller `tefsir-defteri.spec` ile `dist/TefsirDefteri/` dizinini
   üretir: `TefsirDefteri.exe` (pencereli) ve `tefsir-defteri-cli.exe`
   (konsollu).
4. Inno Setup `kurulum.iss` ile `TefsirDefteri-<sürüm>-Kurulum.exe`
   üretir; yanına `.sha256` özeti yazılır.
5. İkisi de GitHub Release'e eklenir. Release yoksa açılır.

## Kurulum davranışı

- Kullanıcı hesabına kurulur (`%LOCALAPPDATA%\Programs\Tefsir Defteri`),
  yönetici izni istemez.
- Aynı `AppId` ile yeni sürüm eskisinin üstüne yazar.
- `/SILENT /CLOSEAPPLICATIONS /RESTARTAPPLICATIONS` ile çağrıldığında
  soru sormadan kurar, çalışan uygulamayı kapatıp kurulum sonunda
  yeniden açar. Uygulama içi güncelleyici bu bayrakları kullanır.

## Uygulama içi güncelleme

`src/core/updater.py`, yalnızca PyInstaller paketinde ve Windows'ta
etkindir. Açılıştan dört saniye sonra `api.github.com` üzerinden son
yayını sorar. Yeni sürüm varsa sorar; evet denirse kurulum dosyasını
geçici dizine indirir, `.sha256` ile doğrular, kurulumu başlatır ve
uygulamayı kapatır. Ayarlardan açılış denetimi kapatılabilir; Yardım
menüsünden elle denetlenebilir.

Dosya adı deseni `TefsirDefteri-<sürüm>-Kurulum.exe` olarak sabittir;
güncelleyici `INSTALLER_PATTERN` ile bunu arar.

## Yerelde derleme

Windows makinede, MSYS2 kurulu olarak:

```
py -3.11 -m venv venv
venv\Scripts\pip install -e . -c constraints.txt pyinstaller
:: MINGW64 kabuğunda: pacman -S mingw-w64-x86_64-pango && bash packaging/windows/pango_topla.sh
venv\Scripts\pyinstaller --noconfirm packaging\windows\tefsir-defteri.spec
"%ProgramFiles(x86)%\Inno Setup 6\ISCC.exe" /DAppVersion=0.10.0 packaging\windows\kurulum.iss
```

## Bilinen sınırlar

- Kod imzası yok; SmartScreen ilk çalıştırmada "Windows korudu" uyarısı
  gösterir. Kullanıcı "Ek bilgi" ve "Yine de çalıştır" der.
- Pango gömme CI'da sınanır; tek bir makinede elle doğrulanmadı. PDF
  çalışmazsa uygulama ne kurulacağını söyleyen hata verir, EPUB ve HTML
  etkilenmez.

## Microsoft Store (MSIX)

Aynı PyInstaller çıktısı hem Inno Setup'a hem `makeappx pack` aracına
verilir; ikinci bir derleme yapılmaz. Partner Center'daki **Product identity**
sayfasından aşağıdaki iki değeri GitHub deposunda Actions değişkeni veya
secret olarak tanımlayın (değişken önceliklidir):

- `MSIX_PACKAGE_NAME`: Package/Identity/Name (mağazanın ayırdığı paket adı).
- `MSIX_PUBLISHER`: Package/Identity/Publisher (`CN=...` tam kimliği).

`Veysel Karani Tekgöz` görünen yayımcı adıdır; `CN=...` yerine kullanılmaz.
İkisi de yoksa MSIX adımı bildirimle atlanır ve klasik EXE yayını sürer.
Yalnız biri varsa veya değerler geçersizse yayın durur; yer tutucularla
sahte bir mağaza paketi yayımlanmaz.

`msix/AppxManifest.xml` açık yer tutucular içeren şablondur. Betik XML
kaçışlarını güvenle işler. Mağaza sürümü `(major + 1).minor.patch.0`
olarak üretilir: örneğin uygulama `0.14.3` iken paket `1.14.3.0` olur.
Bu eşleme sonraki sürümlerde de korunmalıdır; Store ilk bileşenin sıfır
olmamasını ve son bileşenin sıfır olmasını ister.

Paket x64 ve en az Windows 10 1809 içindir. `Assets/` altındaki bütün PNG
dosyaları (44, 50, 71, 150, 310 kare, 310x150 geniş; scale-100..400,
targetsize-16..256 ve altform-unplated) `resources/io.github.vktx71.TefsirDefteri.svg`
kaynağından `python3 scripts/simgeleri_uret.py` ile üretilir; elle düzenlenmez.
Nitelendirilmiş varyantların seçilmesi için paketlemede `makepri` ile
`resources.pri` üretilmelidir; üretilmezse nitelendirilmemiş dosyalar kullanılır. Windows SDK içindeki en yeni x64 `makeappx.exe` bulunur;
varsayılan manifest doğrulaması kapatılmaz. EXE ve MSIX dosyaları,
yanlarındaki SHA-256 özetleriyle GitHub Release'e eklenir.

MSIX, Partner Center'a gönderilmek üzere imzasız üretilir; mağaza
imzalamayı yapar. Doğrudan Windows'a kurmak için uygun sertifikayla
imzalama ve sertifikaya güvenme gerekir. MSIX paketinde uygulama içi
GitHub güncelleyicisi, yardım menüsü seçeneği ve otomatik denetim
kapalıdır; güncellemeleri Microsoft Store yönetir. Klasik EXE davranışı
korunur. Gerçek mağaza kurulumu ayrıca Windows'ta sınanmalıdır.

Gizlilik sayfası `docs/gizlilik.html` dosyasındadır. GitHub Pages kaynağı
`docs/` olarak ayarlandığında `/gizlilik.html` adresinden sunulur; aynı
sayfa Microsoft Store ve Google Play gizlilik bağlantısı olarak kullanılabilir.

### Güncel Mağaza Kaydı (28 Kasım 2026)

- **Geliştirici hesabı:** Bireysel geliştirici, `Veysel Karani Tekgöz`
- **Store ID:** `9NKDH95TWM4K` (`https://apps.microsoft.com/detail/9NKDH95TWM4K`)
- **Paket adı (`MSIX_PACKAGE_NAME`):** `VeyselKaraniTekgz.TefsirDefteri` (GitHub Actions değişkeninde tanımlı)
- **Yayımcı kimliği (`MSIX_PUBLISHER`):** `CN=9950CE7B-46F2-477C-88F7-F403B701D264` (GitHub Actions değişkeninde tanımlı)
- **Gizlilik politikası URL:** `https://vktx71.github.io/tefsir-defteri/gizlilik.html`
- **Durum:** Ad ayırtıldı, ilk MSIX paketi (`v0.15.0`, `TefsirDefteri-0.15.0-x64.msix`) GitHub Release üzerinde üretildi. Henüz mağazaya gönderilmedi; ad ayırtması 90 gün (yaklaşık 28 Şubat 2027) geçerlidir.
