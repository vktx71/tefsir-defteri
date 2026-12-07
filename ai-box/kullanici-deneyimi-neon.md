# Tefsir Defteri — İlk Kullanım Deneyim Raporu

Bu rapor, Tefsir Defteri masaüstü uygulaması ve komut satırı aracının kaynak kodlarına bakılmadan, yalıtılmış geçici klasörlerde (`TEFSIR_DEFTERI_KOK`) ilk kez açan bir son kullanıcı gözüyle denenmesi sonucu hazırlanmıştır.

## Genel İzlenim

Uygulama hem masaüstünde hem komut satırında olgun, kararlı ve amacına çok iyi hizmet eden bir araç hissi veriyor. İlk kurulumda hiçbir takılma ya da çökme yaşanmadan defter oluşturuldu, tefsirler indirildi, çoklu panelde okundu ve EPUB, HTML ile PDF çıktıları sorunsuz üretildi.

## Beğendiklerim

- **Koyu tema ve okunaklılık:** İlk açılışta koyu tema gözü yormuyor, kontrast dengeli. Tefsir metinlerindeki renkli vurgular koyu zemin üzerinde okunaklı kalıyor. Ayarlar ekranındaki Arapça Besmele önizlemesi ve Amiri yazı tipi seçeneği çok yerinde.
- **Arka planda indirme:** Defter oluşturulduktan sonra tefsirlerin inmesini beklemeden inen ilk ayeti hemen açıp okuyabilmek büyük rahatlık. İndirme ilerlemesi hem üst çubukta hem ağaçtaki ayet satırlarında net izleniyor.
- **Akıllı ayet seçimi:** Hızlı ayet ekleme kutusunda `1:1-3` ve `112:1-4` gibi girişler hem ekle düğmesiyle hem Enter ile hemen işleniyor; surenin tamamı girildiğinde sure adıyla tek etiket yapılması ve sure listesinde seçili ayet sayısının rozetle gösterilmesi çok temiz.
- **Ağaç ve sağ tık menüsü:** Sol ağaçtaki sağ tık menüsü ("yeni sekmede aç", "yeni panelde aç", "tekrar indir", "kaynağı tarayıcıda aç", "bu tefsirde yok say", "diğer tefsirlerde yok say", "defterden kaldır") beklenen bütün işlemleri tek yerde topluyor.
- **Çoklu panel, Ctrl+F ve F11:** `Ctrl+T` ile ikinci panel anında yan yana açılıyor ve aktif panel yeşil başlık çubuğuyla kolayca seçiliyor. `Ctrl+F` aktif panel içinde anında eşleşme sayısıyla arama yapıyor. `F11` tam ekran okuma modu tüm kenar çubuklarını kaldırıp sade bir okuma alanı sunuyor ve çıkış kısayolunu (`Esc` veya `F11`) ekranda açıkça hatırlatıyor.
- **Komut satırı kılavuzu ve çıktı kalitesi:** `tefsir-defteri manual` belgesi çok anlaşılır ve kendi kendine yetiyor. `new`, `recent`, `project info`, `export` (EPUB, HTML ve koyu temalı PDF) komutları tek seferde, temiz ilerleme satırlarıyla çalıştı. Hatalı ayet girişinde (`999:1`) yığın izi dökmeden `HATA: Sure bulunamadı: 999` deyip `1` koduyla çıkması çok düzgün.

## Kafa Karıştıran Yerler

- **Arayüz dili ve dil seçimi eksikliği:** Sistem yerel ayarı Türkçe olmayan bir ortamda masaüstü uygulaması İngilizce açılırken, aynı ortamda komut satırı aracı Türkçe çıktı verdi. Masaüstü Ayarlar ekranında uygulama dilini elle değiştirme seçeneği görünmüyor; İngilizce sistem kullanan ama uygulamayı Türkçe kullanmak isteyen kullanıcı bunu arayüzden değiştiremiyor.
- **Boş ekranda fazla sayıda "Yeni defter" düğmesi:** Hiç defter yokken ekranda aynı anda dört yerden yeni defter başlatılabiliyor: sol üstteki büyük düğme, ekranın ortasındaki boş durum düğmesi, sağ alttaki yüzen düğme ve sağ üst araç çubuğundaki artı simgesi. Bu durum ilk açılışta gereksiz tekrar oluşturuyor.
- **Dışa Aktar ekranındaki kapak seçenekleri:** "Include cover" (kapağı dahil et) işaret kutusu ile hemen altındaki "No cover" (kapak yok) radyo düğmesi aynı işi yapıyor gibi duruyor. Ayrıca "Automatic cover" seçiliyken bile "Choose image from gallery" düğmesi hep görünür ve etkin kalıyor.
- **Masaüstünde mobil ifade kullanımı:** Dışa Aktar ekranındaki "Image from gallery" / "Choose image from gallery" ifadesi telefon alışkanlığından kalmış gibi duruyor; masaüstünde "Dosyadan görsel seç" benzeri bir ifade daha doğal olur.
- **İki farklı indirme ilerleme çubuğu:** Okuma ve Defter sekmelerinde indirme durumu üstte sarı bir şerit olarak görünürken, Dışa Aktar sekmesine geçince üst şerit kaybolup sayfa içinde yeşil çubuklu başka bir ilerleme alanına dönüşüyor.
- **Komut satırında karışık dil ve kavramlar:** Alt komutların neredeyse tamamı İngilizceyken (`sources`, `tafsirs`, `surahs`, `project`, `export`, `cache`) yalnızca yerel kaynak komutu Türkçe (`kaynak listele | ekle | sil`). Ayrıca kılavuzda ve çıktılarda kimi yerde "Defter", kimi yerde "Proje" kelimesi kullanılıyor.

## Takıldığım veya Aksayan Yerler

- **Dışa aktarma sonrası kaydırma konumu:** Dışa Aktar sayfasının en altına inip `Export` düğmesine basıldığında EPUB dosyası başarıyla oluştu, ancak sayfa kendiliğinden biraz yukarı kaydığı için alttaki üretilen belge kartı ve başarı geri bildirimi görüş alanının altında kaldı. İlk kez deneyen bir kullanıcı işlemin bittiğini anlamakta tereddüt edebilir.
- **Küçük yazım ve yerelleştirme hataları:**
  - İngilizce arayüzde Hızlı Belge ve Yeni Defter ayet seçimi ekranındaki ipucunda `Example: Bakara 255` yazıyor; hemen altındaki sure listesinde ise `2. Al-Baqarah` geçiyor.
  - Tefsir kataloğunda `001-013` kodlu tefsirin adı `Elmalili Tefsiri (Sadelestirismis)` olarak yazılmış (`Sadeleştirilmiş` olmalı).
- **Ağaçtan seçim sonrası panel odağı:** Çoklu panel açıkken sol ağaçtan bir ayete tıklandığında odak ağaçta kalıyor (`Tree active`) ve her iki panel başlığı da soluklaşıyor. Hemen ardından klavyeyle metin içi arama yapmak isteyen kullanıcı hangi panelin hedefleneceğini görmek için önce panele tekrar tıklamak zorunda kalıyor.
- **Dil süzgeci taşması:** Tefsir seçimi adımındaki yatay dil düğmeleri satırında en sağdaki seçenek kenardan kesilmiş görünüyor; yatay kaydırılabildiği belirgin değil.

## İyileştirme Önerileri

1. **Ayarlara arayüz dili seçeneği eklenmeli** (Sistem varsayılanı, Türkçe, İngilizce) ve mümkünse masaüstü ile komut satırının dil davranışı tutarlı olmalı.
2. **Dışa Aktar düğmesi sayfa altında sabitlenmeli** ve dışa aktarma tamamlandığında kullanıcıya açık bir başarı bildirimi gösterilip üretilen dosya kartı görünür alanda tutulmalı.
3. **Kapak seçenekleri sadeleştirilmeli:** "Include cover" ile "No cover" tekrarı kaldırılmalı, dosya seçme düğmesi yalnızca özel görsel seçeneği işaretliyken aktif olmalı ve masaüstünde "galeri" yerine "dosya" ifadesi kullanılmalı.
4. **Boş ana ekrandaki tekrarlı "Yeni defter" düğmeleri azaltılmalı** (örneğin boş durumda sağ alttaki yüzen düğme gizlenebilir).
5. **Komut satırı alt komutları ve terimleri tekdüzeleştirilmeli:** `kaynak` komutu için İngilizce karşılık (veya diğer komutlar için Türkçe takma adlar) sağlanıp "Defter / Proje" kavram birliği netleştirilmeli.
6. **Katalogdaki küçük yazım hatası** (`Sadelestirismis`) ve İngilizce ekrandaki `Bakara` örneği düzeltilmeli.
