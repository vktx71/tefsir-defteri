# Tefsir Defteri — Android / Kotlin Multiplatform (KMP) Geliştirme Planı

Tarih: 2 Aralık 2026
Durum: Onaylandı, geliştirme başlıyor.

## 1. Mimari ve Temel Kararlar

- **Teknoloji**: Kotlin Multiplatform (KMP) ve Compose Multiplatform (Material 3).
  - İlk hedef: Android.
  - İş mantığı (çekirdek, modeller, JSON defter, kaynak indiricileri, yönlendirme taraması, EPUB/HTML üretimi) ortak katmanda (`commonMain`) yazılır; ileride Windows, Linux ve iOS hedeflerine temel oluşturur.
  - Platforma özgü katman (`androidMain`): WebView tabanlı PDF üretimi, bildirimler, dosya paylaşma/açma, depolama (telefon hafızası / SD kart), Android dinamik renk.
- **Konum**: Mevcut `tefsir-defteri` deposunun içinde `kmp/` klasörü altında.
- **Paket Adı ve Sürüm**:
  - Paket adı: `com.vktx71.tefsirdefteri`
  - En düşük desteklenen Android sürümü: Android 8.0 (API 26) — aktif cihazların yaklaşık %98,5–99'unu kapsar.
- **İmzalama ve Dağıtım**:
  - Hata ayıklama (debug) paketi değil, sabit imza anahtarıyla imzalanmış **dağıtım paketi (release APK)** derlenir.
  - İmza anahtarı (keystore ve parolaları) geliştirme başlamadan önce üretilip kullanıcının şifre kasasına kaydedilir.
- **Veri Biçimi**:
  - Masaüstü uygulamasıyla uyumlu JSON tabanlı defter yapısı korunur.
- **Depolama**:
  - Kullanıcıya karmaşık klasör seçici gösterilmez.
  - Cihazda hafıza kartı (SD kart) varsa algılanır ve varsayılan depolama yeri olarak seçilir; yoksa telefon hafızası kullanılır. Ayarlar ekranından değiştirilebilir.
  - Depolama yeri değiştirildiğinde (telefon hafızasından hafıza kartına ya da tersine) mevcut defter klasörü güvenli biçimde yeni yere taşınır (önce kopyala ve doğrula, sonra eskiyi sil); hiçbir defter kaybolmaz.
- **Terimler**:
  - "Proje" yerine **Defter** kullanılır.
  - "Çapraz referans" yerine **Yönlendirme** ve **Yönlendirme taraması** kullanılır.
- **Tema ve Görsel Kimlik**:
  - Varsayılan tema: **Koyu** (Ayarlar'da Koyu, Açık ve Sisteme göre seçenekleri; Android 8–9'da uygulama içi Koyu/Açık geçişi sorunsuz çalışır).
  - Android 12 ve üstünde dinamik renk desteklenir; yedek marka şeması koyu zümrüt yeşili ile sıcak krem tonları (koyu temada göz yormayan yumuşak kömür zemini).
  - `kmp-arayuz` skill kurallarına tam uyum: tek tasarım sistemi tokenları (çıplak renk/dp/sp yok), Material 3 bileşenleri, dört durum (yükleniyor, boş, hata, dolu), yazı ölçeği 2.0 desteği.
- **Erişilebilirlik**:
  - Ayrı erişilebilirlik arayüzü sonraki sürümlere bırakıldı.
  - Normal arayüzde görünümü değiştirmeyen TalkBack etiketleri (`contentDescription`, `heading`, `stateDescription`, satır birleştirme, `customActions`) her ekranda eksiksiz uygulanır.

## 2. Arayüz ve Akış Tasarımı

### Giriş Ekranı (Alt Gezinme Çubuğu — 3 Sekme)
1. **Defterler**: Mevcut defterler kartlar halinde listelenir; her kartta üç nokta menüsü (doğrudan dışa aktar, sil), sağ altta yeni defter oluşturma düğmesi.
2. **Hızlı Belge**: Defter oluşturmadan hızlıca ayet, tefsir ve biçim seçip kitap üretme akışı.
3. **Ayarlar**:
   - Görünüm: Tema (Koyu / Açık / Sisteme göre), dinamik renk, okuma yazı boyutu ve yazı tipi.
   - Depolama: Depolama yeri (Hafıza kartı / Telefon hafızası), önbellek boyutu ve temizleme.
   - Kaynaklar: Tüm tefsir kaynaklarının listesi, yerelden kaynak ekleme ve silme.
   - Dışa Aktarma Varsayılanları: Varsayılan biçim, gruplama, PDF teması.
   - Dil ve Hakkında: Uygulama dili (Türkçe, İngilizce, Arapça), sürüm bilgisi.

### Defter Oluşturma Sihirbazı (4 Adım)
1. **Defter Bilgisi**: Defter adı ve isteğe bağlı açıklama.
2. **Ayet Seçimi**: Sure seçip tüm sureyi ekleme, ayet aralığı girme, tek tek ayet seçme veya hızlı arama ("Bakara 255", "2:255").
3. **Tefsir Seçimi**: Dile göre filtreleme, arama kutusu, çoklu seçim ve altta "Yönlendirme taramasını otomatik yap" anahtarı.
4. **İndirme ve Özet**: İlerleme göstergesi; bitince indirilenler, kaynakta bulunamayanlar ve hata alanlar ayrı listelenir, hata alanlar tek dokunuşla yeniden denenebilir ve "Defteri aç" düğmesi görünür.

### Defter Çalışma Ekranı (Alt Gezinme Çubuğu — 3 Sekme + Uyumlu Ağaç)
- **Sure, Ayet ve Tefsir Ağacı**:
  - Telefonda ve dikey dar ekranda sol üstteki üç çizgiyle açılan yan çekmece (Navigation Drawer); içinde arama ve gruplama (ayete göre / tefsire göre).
  - Tablette (özellikle yan tutuşta ve geniş ekranda) ek bir tuşa basmadan solda sabit panel olarak doğrudan açık görünür (istenirse daraltılabilir).
- **Okuma Sekmesi**:
  - Arapça metinlerde sağdan sola hizalama ve uygun Arapça yazı tipi; Türkçe ve diğer dillerde soldan sağa düzen.
  - **Koyu mod kontrast koruması**: Masaüstü uygulamasındaki okuma ekranında kullanılan renk kontrast düzeltme mantığı (HTML içindeki koyu renkli yazıların koyu zeminde kaybolmasını önleyen renk manipülasyonu) Android/KMP okuma ekranına da birebir taşınır.
  - Önceki/sonraki tefsire geçiş, yazı boyutu büyütme/küçültme, ilgili tefsiri defterde **yok sayma / geri alma**.
  - **Sekmeli okuma yapısı (Compose)**: Masaüstündeki Qt sekme/panel yapısının karşılığı olarak Compose'da üstte kaydırılabilir sekme çubuğu (`PrimaryScrollableTabRow`, her sekmede kapatma düğmesi) kullanılır. Telefonda açık tefsir sekmeleri arasında tek dokunuşla geçilir; tablette ve geniş ekranda ek olarak yan yana bölünmüş panellerle birden fazla tefsir aynı anda karşılaştırmalı okunabilir.
- **Dışa Aktar Sekmesi**:
  - Biçim seçimi: EPUB, PDF, HTML (çoklu seçim destekli).
  - Gruplama: Ayete göre veya Tefsire göre.
  - PDF teması: Açık, Koyu veya İkisi birden.
  - Kapak: Otomatik kapak üretimi veya galeriden görsel seçme.
  - Üretim bitince ekranda ve (uygulama arka plandaysa) **Android bildiriminde** doğrudan **Aç** ve **Paylaş** düğmeleri.
- **Defter Sekmesi**:
  - Defter adı ve açıklaması düzenleme, yeni ayet veya kaynak ekleme/çıkarma, indirme durumu ve **Yönlendirme taraması** (bulunan ayetleri ekleme veya yok sayma).

## 3. Geliştirme Aşamaları (4 Aşama)

### Aşama 1: İmzalama, KMP İskeleti ve Ortak Çekirdek
- Sabit dağıtım imza anahtarının (keystore) oluşturulup şifre kasasına kaydedilmesi.
- `kmp/` altında Gradle + Kotlin Multiplatform + Compose Multiplatform proje iskeleti.
- Tasarım sistemi tokenları (renk, tipografi, şekil, boşluk; koyu varsayılan, açık/koyu tema).
- Ortak çekirdek: sure ve ayet modelleri, masaüstüyle uyumlu JSON defter okuma/yazma, önbellek ve indirme yöneticisi (indirilen, bulunamayan, hata alan ayrımı) ve birim testleri.
- İlk imzalı dağıtım paketinin (release APK) derlenmesi.

### Aşama 2: Kaynak İndiricileri, Yönlendirme Taraması ve Dışa Aktarma Motoru
- Mevcut Python tefsir kaynaklarının Kotlin'e taşınması (Ktor/OkHttp + HTML ayrıştırma).
- Yerelden kaynak ekleme desteği.
- Yönlendirme taraması ve yok sayma mantığı.
- EPUB, HTML ve Android WebView tabanlı (açık/koyu) PDF üretimi, kapak oluşturma.
- Ortak çekirdek ve dışa aktarma birim testleri.

### Aşama 3: Tüm Arayüz Ekranları ve Adaptif Düzen
- Giriş sekmeleri: Defterler, Hızlı Belge, Ayarlar (depolama yeri: SD kart / telefon hafızası, kaynak yönetimi).
- 4 adımlı Defter Oluşturma sihirbazı.
- Defter çalışma ekranı: Okuma (telefon 1–2 sekme, tablet çoklu sekme), Dışa Aktar (bildirim + Aç/Paylaş), Defter (yönlendirme taraması, ayet/kaynak ekleme), telefon çekmecesi / tablet sabit paneli.
- Tüm ekranlarda dört durum (yükleniyor, boş, hata, dolu) ve eksiksiz TalkBack etiketleri.

### Aşama 4: Doğrulama, Çok Dilli Arayüz ve Yayın
- TalkBack ile uçtan uca erişilebilirlik ve yazı ölçeği 2.0 doğrulaması.
- Çok dilli arayüz (Türkçe, İngilizce, Arapça).
- GitHub Actions ile otomatik imzalı dağıtım derlemesi.
- İlk imzalı dağıtım paketinin gerçek cihazda / emülatörde sınanması ve `docs/android.html` belgesinin güncellenmesi.
