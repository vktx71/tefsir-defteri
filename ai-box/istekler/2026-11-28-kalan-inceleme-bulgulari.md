# Geliştirme İsteği: Üçlü İnceleme Sonrası Kalan Bulgular

Tarih: 28 Kasım 2026
Kaynak raporlar:
- `ai-box/inceleme-antigravity-neon.md`
- `ai-box/inceleme-claude-fable-5.2.md`
- `ai-box/inceleme-codex-6.2-sol.md`
- `fb962af` commit'i sonrası Windows 11 Pro ve Linux test sonuçları

## 1. Hemen Çözülecek (Test İzolasyonu)

- **`test_dll_dizini_ortam_ayarindan_once_eklenir` ortam değişkeni sızıntısı:**
  Windows'ta tam `pytest` koşusunda bu test `WEASYPRINT_DLL_DIRECTORIES` değişkenini geçici `gtk\bin` yolunda bırakıyor. Ardından gelen `test_epub_html_pdf_amiri_gomer` testi `libgobject-2.0-0` yükleyemediği için düşüyor (tek başına koşunca geçiyor). Testte `monkeypatch` ile `WEASYPRINT_DLL_DIRECTORIES` ve ilgili değişkenlerin test sonunda eski haline dönmesi sağlanmalı.

## 2. Yüksek Öncelikli (Doğrulama Gerektiren İşlevsel Bulgular)

- **Arapça çok kelimeli ibarelerin kelime kelime `span` içine sarılması:**
  Türkçe paragraf içindeki çok kelimeli Arapça ibarelerin PDF ve okuyucuda ters sırada çıkma riski var. Bitişik Arapça kelime gruplarını tek `span` içinde toplama ve görsel doğrulama yapılmalı.
- **Altafsir sayfalama ve kırk kilobayt üstü metin sınırı:**
  Uzun tefsirlerde sayfalama izlenip izlenmediği canlı sitede doğrulanmalı; kırk kilobayt üstü gerçek tefsir metinlerinin "tefsir yok" sayılması ve `cache --temizle-hatali` komutunun bunları ezmesi düzeltilmeli.
- **Okuyucu paneli `setHtml` boyutu:**
  Çok uzun Arapça içeriklerde Qt `setHtml` sınırına takılıp boş ekran verme riski doğrulanmalı, gerekirse geçici dosya veya sayfalama/parçalama uygulanmalı.

## 3. Windows ve Paketleme İyileştirmeleri

- **Sessiz güncelleme ve kapanış sırası:**
  Güncelleme başlatılmadan önce açık projenin kaydedilmesi ve arka plan indirmelerinin güvenle durdurulması, sessiz güncelleme bittikten sonra uygulamanın yeniden açılması (Inno Setup / `updater.py`) Windows kurulumunda test edilerek düzeltilmeli.
- **`pango_topla.sh` bağımlılık denetimi:**
  `gdk-pixbuf` loader DLL bağımlılıklarının toplanması ve eksik kök DLL durumunda derlemenin sessizce devam etmeyip durması sağlanmalı.
- **Windows yayın iş akışı yeniden deneme:**
  Taslak yayının yeniden denemede yayımlanmadan başarılı bitmesi engellenmeli; PyInstaller / MSYS2 sürümleri sabitlenmeli.
- **Varsayılan önbellek ve OneDrive kilit riski:**
  Belgeler altındaki varsayılan önbellek yolunun OneDrive eşitlemesiyle çakışmaması için Windows'ta `%LOCALAPPDATA%` seçeneği değerlendirilmeli.

## 4. Performans ve Mimari İyileştirmeler (Ayrı Tur)

- **Arayüz iş parçacığını donduran işlemler:**
  Ana Qt iş parçacığında yapılan senkron ağ, disk, PDF/EPUB dışa aktarım ve ağaç kurma işlemlerinin arka plan iş parçacığına alınması.
- **Sayfa tabanlı (`page_based`) kaynaklarda önbellekten dönen ayetlerde bekleme:**
  Önbellekten okunan ayetler için hız sınırı beklemesinin atlanması.
- **Ayet seçim sihirbazı ve bölüm çözümleme:**
  `AyahSelectionPage` içindeki `O(N²)` döngülerin iyileştirilmesi ve her bölümün dört kez çözümlenmesinin tek geçişe indirilmesi.

## 5. Güvenlik ve Altyapı Kararları

- **Şifresiz HTTP kaynakları (001, 002):**
  HTTPS desteği canlıda doğrulanıp destekliyorsa HTTPS'e geçilmeli.
- **Flatpak bağımlılık sürüm eşitlemesi:**
  Flatpak manifestindeki `typing-extensions 4.16.0` ile Linux kilit dosyasındaki `4.15.0` farkı eşitlenmeli.
- **Yayıncı imzası ve CI güvenliği:**
  Windows kurulum dosyası için Authenticode imzalama ve GitHub Actions eylemlerinin commit özetiyle sabitlenmesi.
