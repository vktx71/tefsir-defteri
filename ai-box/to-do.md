# Yapılacaklar


## Windows'da test
Kodda tespit edilebilen platform sorunları giderildi: ayar dizini (%APPDATA%),
belgeler klasörünün kayıt defterinden okunması, Windows/macOS yazı tipi
dizinleri, WeasyPrint eksikse anlaşılır hata. README'ye Windows kurulum
bölümü eklendi.

Kalan iş gerçek makinede doğrulama: sanal ortam kurulumu, arayüzün açılması,
okuma panelinin (QtWebEngine) çalışması, indirme, EPUB/HTML dışa aktarımı ve
Pango kurulduktan sonra PDF. Ayrıca veri yollarının doğru yerde oluştuğu ve
uzun yol (MAX_PATH) sınırının derin önbellek yapısında sorun çıkarmadığı
kontrol edilmeli.

# Tamamlanan Görevler

## Flatpak paketi oluşturma ✓
Manifest, AppStream meta verisi, menü girdisi, SVG ikon ve yerel derleme betiği
`packaging/flatpak/` altında. PyQt6 ile WebEngine `com.riverbankcomputing.PyQt.BaseApp`
temel katmanından, Qt `org.kde.Platform 6.11` çalışma zamanından geliyor; kalan
Python bağımlılıkları constraints.txt ile aynı sürümlerde üretiliyor. Amiri yazı
tipi pakete gömülü. Ayar/önbellek yolları XDG değişkenlerine uyduruldu.

## karşılama ekranı ✓
Proje kartlarına 3 nokta menü eklendi. Menüde projeyi sil, son projelerden kaldır ve EPUB/PDF/HTML çıktı alma seçenekleri var.

## hızlı döküman oluşturma ✓
QuickDocWizard ile proje oluşturmadan hızlı döküman çıktısı alınabiliyor. Sırasıyla: döküman ayarları (ad, açıklama, çoklu format, gruplama, kayıt yeri), ayet seçimi, tefsir seçimi + çapraz referans, indirme ve otomatik döküman oluşturma.

## referans kontrolü ✓
Proje oluşturma sihirbazında tefsir seçim adımında çapraz referans kontrolü yapılabiliyor. Toggle butonla ayet ekle/kaldır ve referanstan eklenen ayetler sadece ilgili tefsirde görünüyor (ignore mekanizması). Araçlar menüsündeki çapraz referans dialogu da aynı davranışa sahip.

# font yükleyici
bazı dökümanlarda şapkalı a, şapkalı u gibi karakterler
olabiliyor. bu karakterlere destekleyen font sistemde
yoksa sorun oluyor. yine arapca karakterlere destekleyen ont yoksa da
sorun oluyor. bunun için kullanıcının işletim sistemine
göre ilgili fontları kırmayı teklif eden bir
modül oluşturmamız gerekiyor.

# çok uzun htmlleri birden fazla parçaya bölme ✓
Çözüldü (2026-07-03): epub_exporter'da başlık artık yalnızca ilk parçaya ekleniyor.

uzun htmlleri tek xhtmle aktarmak cihazların kasmasına
sebep olabiliyor. bu nedenle bunları küçük
xhtmllere bölen bir modül kodladık. ama
onda küçük bir pürüz var. her xhtmlin başına
başlık ekliyor. buna gerek yok. sadece ilk xhtmlde başlık olsa yeterli. 
ÖRneğin Fatiha 1.Ayet - Fahrettin Razi tefsiri
yaklaşık 20 parçaya bölünüyor. her parça başında
Fatiha 1.Ayet FAhrettin razi tefsiri diye yazıuor.
ilk parça olan xhtmlede bu başlık olsa yeterli.

# indirme sonuçlarının ayrılması ✓
Çözüldü (2026-08-24): indirme artık üç sonucu ayırıyor. İndirilen,
kaynakta bulunamayan (kalıcı, yeniden denemek değiştirmez) ve hata alan
(geçici, yeniden denenebilir). İndirme penceresi, proje sihirbazının
indirme adımı ve arka plan indirme penceresi bu üç sonucu ayrı sekmelerde
listeliyor; her başarısız satırda sebep yazıyor. CLI her öğeyi terminale
basıyor ve koşu sonunda bulunamayanları ve hataları ayrı başlıklarda
döküyor. Önbellekte duran "tefsir yok" işaretçileri de bulunamayan
sayılıyor, böylece ikinci koşuda liste boş görünmüyor.

# Flatpak deposunu yayına alma ✓
Çözüldü (2026-08-17): depo `vktx71/tefsir-defteri-depo` adresinde açıldı,
GitHub Pages `main / (root)` kaynağıyla yayında ve paket kuruluyor.
Dağıtım Flathub'dan değil, projenin kendi deposundan yapılıyor.

# Flatpak yayınının otomatikleştirilmesi ✓
Çözüldü (2026-08-24): `.github/workflows/flatpak-yayin.yml` iş akışı `v*`
biçiminde bir etiket itildiğinde testleri koşuyor, etiketin koddaki sürümle
eşleştiğini doğruluyor, paketi derleyip imzalıyor ve depoyu yayınlıyor.
Elle koşulan `depo_uret.sh` ve `depo_yayinla.sh` betiklerinin aynısını
çağırıyor, ikinci bir kod yolu yok.

Çalışması için iki depo sırrı tanımlanmalı: `FLATPAK_GPG_ANAHTARI` ve
`DEPO_SSH_ANAHTARI`. Ayrıntı `packaging/flatpak/README.md` dosyasında.
