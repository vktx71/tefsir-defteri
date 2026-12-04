# Yapılacaklar


## Windows'da gerçek makine doğrulaması
Kurulum paketi ve uygulama içi güncelleyici 0.10.0 ile geldi
(`packaging/windows/README.md`). Gerçek Windows makinede doğrulanacak:
kurulum dosyasının açılması, arayüz ve okuma paneli (QtWebEngine),
indirme, EPUB/HTML/PDF dışa aktarımı (gömülü Pango), bir sonraki
sürümde güncelleyicinin sorup kurması, uzun yol (MAX_PATH) sınırı.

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

# PDF'i koyu temayla alma ✓
Çözüldü (0.17.0): PDF dışa aktarmada Açık, Koyu ve İkisi birden seçenekleri;
varsayılan Ayarlar'da, Dışa Aktar penceresinde ve `--pdf-tema` ile değiştirilebilir.

PDF dışa aktarmada koyu tema seçeneği: açık, koyu ya da ikisi birden
(iki ayrı PDF). Varsayılan Ayarlar'da seçilsin, dışa aktarma penceresinde
de değiştirilebilsin. EPUB'a gerek yok; okuyucu cihaz kendi temasını uygular.

# Android uygulaması (beklemede, kullanıcı kararı 1 Aralık 2026)
Android sürümü geliştirilecek; yeni bir bağlamda başlatılacak. Belgelerde
docs/android.html "hazırlanıyor" sayfası şimdiden bağlı; uygulama gelince
o sayfa yazılacak, ana sayfadaki indirme bölümü güncellenecek.

# Belgeler: Windows kurulum ekran görüntüsü (açık)
docs/nasil/kurulum.html için Windows kurulum sihirbazının ilk ekranı
Windows makinesindeki ajana çektirilecek (docs/img/kurulum-windows.png).

# Klavyeyle proje ağacına dönüş (düşünülecek, kullanıcı 1 Aralık 2026)
Okuma panelinden ağaca doğrudan kısayol yok (Shift+Tab üç kez). Ctrl+1 gibi
bir kısayol önerildi; kullanıcı "üzerine kafa yormak gerekecek, sonra bakarız"
dedi. Bütün klavye düzeni birlikte ele alınmalı.

# Veri hatası: Rusça Sa'di tefsiri (006-018, quran.com 170) bir grup kaymış
quran.com API'de tafsirs/170/by_ayah/112:1 İhlas yerine Tebbet (111:5 grubu,
Ebu Leheb) metni dönüyor; 111:1 ise Nasr (110:3) ile başlıyor. Kaynak verisi
kayık. Uygulama bunu bilmeden gösteriyor. Seçenek: kaynağı devre dışı bırak,
verses alanına göre doğru grubu seç ya da kullanıcıya uyarı. İncelenecek.

# Tefsir Kütüphanesi (008-001) İhlas indirmesi "Adres güvenlik denetiminden
geçmedi" hatası verdi (1 Aralık 2026, örnek kitap hazırlarken). İncelenecek.

# Masaüstü arayüzünde ve belgelerde "Proje" yerine "Defter" terimi (2 Aralık 2026)
Android/KMP uygulamasında "Proje" yerine "Defter" terimi kullanılacak.
Aynı tutarlılık için masaüstü uygulamasının arayüzünde de "Proje" yerine
"Defter" terimine geçilecek ve kullanıcı belgeleri (docs/ altındaki sayfalar)
buna göre güncellenecek.

# Masaüstü uygulamasında tefsir seçicisine dile göre filtreleme (2 Aralık 2026)
Android/KMP uygulamasındaki gibi masaüstü (Python/PyQt6) tefsir seçicisine de
dile göre filtreleme özelliği eklenecek.

# Tamamen yönlendirme içeren ayetleri otomatik yok sayma (3 Aralık 2026, KMP)
Kotlin Multiplatform arayüzüne ve komut satırı aracına eklenecek: bir ayet
içeriği tamamen başka bir ayete yönlendirmeden ibaretse (örneğin toplu tefsir
yapılan ayetlerin ilk birkaçının yalnız "6. ayete bakınız" demesi), boşuna
başlık ve sayfa tutmaması için bu tür ayetleri tek seferde otomatik yok sayan
bir menü/seçenek ve CLI komutu eklenecek.

# Android dağıtım imza anahtarını kasaya yedekleme ✓ (2 Aralık 2026)
`tefsir-defteri-release.jks` ve `tefsir-defteri-signing.properties` kasadaki
bot koleksiyonuna güvenli not olarak kaydedildi (kimlik: 1ed1961b-4f23-4e84-96a7-f45133d5973c).
