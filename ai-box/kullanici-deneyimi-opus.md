# Tefsir Defteri — İlk kez kullanan birinin deneyim raporu (Opus 5.5)

Tarih: 7 Aralık 2026. Sürüm: 0.17.1 (masaüstü dağıtımı ve komut satırı aracı).

Nasıl denendi: Kaynak koda hiç bakılmadı. Masaüstü uygulaması
`createDistributable` ile derlendi, pencere yöneticisi olmayan bir sanal
ekranda (Xvfb, 1600x1000) açıldı; tıklama, klavye ve ekran görüntüleriyle
gerçek kullanıcı gibi gezildi. Bütün veriler `TEFSIR_DEFTERI_KOK=/tmp/kd-opus-kok`
altında tutuldu, iş bitince silindi. Komut satırı aracı yalnız `--help` ve
`manual` okunarak kullanıldı.

Denenen akış: komut satırıyla "İhlas CLI" defteri (İhlâs 1-4, Türkçe Celâleyn
ve Arapça Celâleyn), arayüzle "Âyetü'l-Kürsî Çalışma" defteri (Bakara 255 ve
İhlâs, Türkçe Celâleyn ve Arapça Envâru't-Tenzîl), okuma, iki panel, sekmeler,
yazı boyutu, Ctrl+F, F11, EPUB + HTML + ikisi birden PDF, Hızlı Belge, Ayarlar,
açık tema.

---

## 1. Kritik: PDF'te Türkçe harfler bozuk basılıyor

Hem arayüzden hem komut satırından üretilen PDF'lerde, tefsir gövde metnindeki
ş, ı, ğ, İ gibi harflerin yerine `#` basılıyor. Bu yalnız metin kopyalamada
değil, sayfanın görüntüsünde de böyle (sayfayı resme çevirip baktım):

    Allahü teâlâ ki, ondan ba#ka ilâh varl#k hususunda bi-hakk#n mabûd yoktur.

- Başlıklar, içindekiler ve Arapça metin doğru (Amiri gömülü).
- `pdffonts` çıktısında gövde için gömülmemiş `Times-Roman` (WinAnsi) yazı
  tipi görünüyor; Türkçe harflerin bir kısmı bu kodlamada yok.
- Hem açık hem koyu PDF'te aynı. EPUB ve HTML'de Türkçe harfler doğru.
- Kullanıcı gözüyle: PDF, Türkçe tefsir için şu haliyle kullanılamaz. "PDF
  harici araç gerektirmez" diyen kılavuz ile çelişkili bir sonuç. Bu ortamda
  sistemde uygun bir yazı tipi bulunamadığında sessizce Times-Roman'a
  düşülüyor olabilir; böyle bir durumda en azından uyarı verilmeli ya da
  Türkçe harfleri kapsayan bir yazı tipi PDF'e gömülmeli.
- Ayrıca gövde metni iki yana yaslanırken harf aralıkları çok açılıyor
  (yazı daktilo gibi seyrek görünüyor).

## 2. Beğendiklerim

- İlk açılış temiz: koyu tema, solda "Defterler / Hızlı Belge / Ayarlar",
  ortada defter kartları. Komut satırında oluşturduğum defter arayüzde hemen
  göründü; iki tarafın aynı veriyi paylaşması çok iyi.
- Yeni defter sihirbazı üç adımlı ve anlaşılır (bilgi, ayet, tefsir).
  Adım çubuğu nerede olduğumu gösteriyor.
- Hızlı ayet girişi çok rahat: "Bakara 255" ve "112" yazıp Enter'a basınca
  ikisi de etiket olarak eklendi, "5 ayet seçili" dedi. Türkçe karakterli ad
  ("Âyetü'l-Kürsî Çalışma") sorunsuz yazıldı.
- Tefsir seçiminde arama ("Beydavi") hem Türkçe hem Arapça kaynakları
  getirdi; müellif, mezhep, dil ve kaynak tek satırda okunuyor.
- Arka planda indirme iyi düşünülmüş: üstte "Eksik ayetler indiriliyor 4/10"
  şeridi, İptal ve Ayrıntılar; bu sırada okumaya başlanabiliyor. Ağaçta
  inmekte olan ayetin yanında küçük dönen gösterge ve "İndiriliyor" yazısı var.
- Okuma ekranı güzel: Celâleyn'de meal kısımları renkli, açıklama düz.
  Arapça tefsir sağdan sola, harekeli, Amiri ile çok düzgün; içindeki şiir
  beyti tablo olarak hizalı.
- Sağ tık menüsü zengin ve işe yarar (yeni sekmede aç, yeni panelde aç,
  yeniden indir, kaynak sayfayı aç, bu tefsirde yok say, ayeti çıkar).
- "Yeni panelde aç" ile iki panel yan yana açıldı; Türkçe ve Arapça tefsiri
  karşılaştırarak okumak çok rahat. Alt durum çubuğu hangi panelin etkin
  olduğunu yazıyor.
- Ctrl+F panel içinde çalışıyor: "1 / 2 eşleşme", Enter ile sonrakine
  geçiyor, eşleşmeler vurgulu. Esc kapatıyor.
- F11 tam ekran, pencere yöneticisi olmadan bile çalıştı; "Çıkmak için Esc
  ya da F11" bildirimi yerinde.
- Dışa aktarma: EPUB, HTML ve iki PDF (açık ve `-koyu`) tek tıkla, birkaç
  saniyede üretildi. "Dosyalar şuraya yazılır: ..." satırı, ilerleme
  ("Yüzde 39") ve "Üretilen belgeler" listesi (Aç, Paylaş, Sil, boyut, saat)
  çok net.
- Hızlı Belge, defter açmadan birkaç saniyede EPUB üretti; Defterler
  listesini kirletmedi.
- Açık tema sıcak ve okunaklı. Ayarlar sayfası düzenli; okuma yazı boyutu
  için Arapça besmeleli canlı önizleme hoş.
- Ctrl+Q ile temiz kapanış.

## 3. Kafamı karıştıran ya da takıldığım yerler

1. **Ayarlar'a gidip dönünce Dışa Aktar seçimleri sıfırlandı.** PDF ve HTML'i
   işaretledim, PDF temasını aramak için Ayarlar'a gittim, döndüğümde yalnız
   EPUB işaretliydi. Bir şey üretmeden önce fark etmezsem eksik çıktı alırdım.
2. **PDF teması (Açık / Koyu / İkisi birden) Dışa Aktar ekranında yok.**
   Yalnız genel Ayarlar'da var. PDF ayarları bölümünde (kapak, içindekiler,
   yazı boyutu) bu seçeneği aradım, bulamadım. Komut satırında
   `--pdf-theme both` var; arayüzde de aynı yerde olmalı.
3. **Dosya ve klasör adlarında Türkçe harfler siliniyor.** Defter adı
   "Âyetü'l-Kürsî Çalışma" iken klasör ve dosyalar "Ayetul-Kursi Calisma.epub",
   "İhlas CLI" ise "Ihlas CLI" oldu. Kullanıcının verdiği adı dosya adında
   görmek isterdim; günümüz sistemleri bu harfleri destekliyor.
4. **Ağaçta tek tıklama sekmeyi değiştiriyor, yeni sekme açmıyor.** İhlâs 1'e
   sonra İhlâs 2'ye tıklayınca hep "1/1" kaldı. Sekme açmak için sağ tık →
   "Yeni sekmede aç" gerekiyor; orta tık bir şey yapmadı. Tarayıcı alışkanlığıyla
   orta tık ya da Ctrl+tık ile yeni sekme beklerdim.
5. **Dar panelde yalnız etkin sekme görünüyor.** Panel başlığında "2/2 ▾"
   açılır listesi var ama öteki sekmenin adı görünmüyor; tam ekranda iki sekme
   yan yana çıktı. Dar halde de sekmeler kısaltılmış adlarla yan yana dursa
   ya da en azından kaydırılabilse daha anlaşılır olur.
6. **Sağ tık menüsü fare imlecinin yanında açılmıyor.** Ağacın alt kısmındaki
   bir ayete sağ tıkladığımda menü yukarıda, başka bir satırın hizasında açıldı;
   hangi öğe için açıldığından emin olamadım (sağ tıklanan satır da
   vurgulanmıyor). Sonuçta doğru öğeye uygulandı ama güven vermedi.
7. **Ağaçta odak ve seçim iki ayrı vurgu.** Bir satırda yeşil çerçeve (odak),
   başka satırda dolu arka plan (açık ayet) oluyor; ikisi aynı anda görününce
   "hangisi seçili" sorusu doğuyor.
8. **İndirme ayrıntılarındaki sayılar tutmuyor.** Başlık "8 / 10 tamamlandı"
   derken sekmeler "İndirilenler (4), Kaynakta olmayanlar (0), Hatalar (0)"
   gösteriyordu. Önbellekten gelenler sayılıyor ama hiçbir sekmede
   listelenmiyor olmalı; "Önbellekten (4)" gibi bir sekme ya da satır eksik.
   Ayrıntılar penceresi de sol üstte, menü çubuğunun hemen altında, şeridin
   üstüne binmiş biçimde açıldı.
9. **İndirme bitişi sessiz.** Şerit kayboldu, bitti mi hata mı oldu diye
   anlamak için ağaca bakmam gerekti. Kısa bir "10 ayet indirildi" bildirimi
   iyi olur. Şeridin üst satırı ("Ayetler arka planda indiriliyor; ...")
   birkaç saniye sonra kaybolunca bütün sayfa yukarı kaydı.
10. **Okuma yazı boyutu üç farklı yerde, üç farklı değer.** Panel 1'de %120,
    Panel 2'de %100, Ayarlar'da "Yüzde 115". Hangisinin neyi etkilediği
    anlaşılmıyor. Ayarlar'da "yeni panellerin varsayılanı" gibi bir açıklama
    olmalı.
11. **Okuma ekranındaki dişli simgesi genel Ayarlar'ı açıyor.** Defterin
    içindeyken bu simgeyi defter ayarı sandım. "Defter" düğmesi zaten var;
    dişlinin ipucu "Uygulama ayarları" olsa karışıklık olmaz.
12. **"Yalnız başka ayete yönlendiren bölümleri çıkarma" ifadesi iki anlamlı.**
    "Çıkarma" hem "çıkar" emrinin olumsuzu (çıkarmayın) hem "çıkarma işlemi"
    diye okunabiliyor. "... bölümleri kitaptan çıkar" ya da "... bölümleri
    atla" daha açık olur.
13. **Hızlı Belge'nin ne olduğu ancak son adımda anlatılıyor.** "Defter
    oluşturmadan kitap üretilir" cümlesi 3. adımda çıkıyor; 1. adımda olmalı.
    Çıktı klasörü de `Defterler/Hizli-Belgeler`, yani defter klasörünün
    içinde; ayrı bir yer beklerdim.
14. **"Galeriden seçilen görsel" / "Galeriden görsel seç"** masaüstünde
    yabancı duruyor (telefon dili). "Bilgisayardan görsel seç" daha doğal.
    Ayrıca "Otomatik kapak" seçiliyken bu düğme yine görünüyor.
15. **"Dosyalar hazır" kartı Defterler listesine taşınıyor.** Dışa aktardıktan
    sonra Defterler'e dönünce o defterin kartının altında dört dosyalık yeşil
    kutu duruyordu; kart öbüründen iki kat uzun oldu. Kapat'a basana kadar
    kalıyor.
16. **Dışa aktar bitince sayfa yukarı zıplıyor.** "Dışa aktar"a bastıktan
    sonra sonuç kartını görmek için yeniden aşağı kaydırmam gerekti.
17. **Paylaş düğmesi bu ortamda hiçbir geri bildirim vermedi.** Masaüstü
    ortamı olmadığı için açılacak bir şey olmayabilir, ama "Paylaşım
    açılamadı, dosya şu klasörde" gibi bir ileti beklerdim.
18. **"Git" menüsü.** Türkçede "git" (gitmek) anlamında doğru, ama yazılımcı
    gözüyle ilk anda sürüm denetimi aracı Git sanılıyor. "Gezin" ya da
    "Konum" daha az karışır.
19. **Yeni defter sihirbazında sure seçimi alttan açılan telefon tarzı
    sayfa.** Menü çubuğunun üstünü kapatıyor; 1-286 ayet düğmeleri arasında
    seçili olan 255'i görmek için kaydırmak gerekiyor. Masaüstünde ortada
    açılan bir pencere daha doğal olur.
20. **Küçük görsel tutarsızlıklar:** Defter kartında tarih iki biçimde
    ("Son değişiklik 2026-12-07" ve "Son açılma: 7 Ara 2026 04:37"; birinde
    iki nokta var, birinde yok). Defterler ekranında iki ayrı "Yeni defter"
    düğmesi (sol üst ve sağ alt) var. Otomatik kapaktaki yazı küçük
    önizlemede okunmuyor. Sure listesindeki satırlar arama kutusundan birkaç
    piksel sola taşıyor. Bakara satırındaki "1" rozeti kırmızımsı; hata
    gibi görünüyor.
21. **Tefsir adları dar ağaçta üç-dört satıra bölünüyor.** "Envâru't-Tenzîl
    (Beydavi) (Eş'ari, Şafii) (Altafsir.com (Arapça))" ağacın yarısını
    kaplıyor. Ağaçta yalnız tefsir adı, ayrıntı ipucunda olsa yeter.
22. **Kaynak metindeki boşluk bozuklukları** (sözgelimi "nâzilolup",
    "“ Allah”lâfza-i", "“ ehad “ise") EPUB ve okuma ekranına aynen geliyor.
    Uygulamanın suçu değil ama tırnak çevresindeki boşluk temizliği okumayı
    çok iyileştirir.

## 4. Komut satırı aracı

Genel izlenim: çok iyi. `--help` kısa ve derli toplu, `manual` uzun ama
düzenli; örnekler, ayet belirtimi, çıkış kodları ve JSON alanları açık.
Kodu okumadan ilk denemede defter oluşturup üç biçimde dışa aktarabildim.

Beğendiklerim:
- `new --name "İhlas CLI" --ayahs "İhlas" --tafsirs "001-002,005-006"`
  25 saniyede bitti; her ayet için `[3/8] indi : ...` satırı ve sonunda özet.
- `--project "İhlas CLI"` adla buldu; klasör adı "Ihlas CLI" olsa da sorun
  çıkmadı.
- Hata iletileri Türkçe ve anlaşılır: `HATA: Sure bulunamadı: Bakra`,
  `HATA: Proje dosyası bulunamadı: yokboyle`, eksik `--name` için kullanım
  satırı, geçersiz `--format` için seçenek listesi.
- `export --format pdf --pdf-theme both` iki dosya üretti.
- Kılavuzdaki "ajan iş akışı" örneği bir yapay zeka ajanı için çok yararlı.

Öneriler:
- Yazım hatasında öneri: `Bakra` için "Bunu mu demek istediniz: Bakara?".
- `2:999` hatası "Bakara suresinde 999-999 ayetleri yok" diyor; tek ayet için
  "999. ayet yok" daha doğal.
- Aynı türden kullanıcı hatası bazen 1 (sure bulunamadı), bazen 2 (eksik
  argüman) ile çıkıyor; kılavuzdaki "2: kullanım hatası" tanımına göre
  ayet/sure belirtimi hataları da 2 olabilir.
- `sources` ve `tafsirs` çıktısında bazı Türkçe adlar harfsiz ("Ismail Hakki
  Bursevi", "Elmalili Muhammed Hamdi Yazir", "Diyanet Isleri Baskanligi",
  "Kadi Beydavi"), bazıları harfli ("Eş'ari", "Şafii"). Ayrıca
  "Beydavi Tefsiri (islamilimleri.com) ... (İslam İlimleri (islamilimleri.com))"
  satırında kaynak adı iki kez geçiyor.
- `tefsir-defteri` tek başına yazılınca yardımın tamamını basıp 0 ile
  çıkıyor (doğruladım). Komut verilmediği bir kullanım hatası sayılıp 2 ile
  çıkması betiklerde daha güvenli olurdu; küçük bir nokta.
- `pin` boşken "Sabit tefsir yok." yazıyor; yanına "Eklemek için:
  tefsir-defteri pin add 001-002" ipucu eklenebilir.
- PDF sorunu (bölüm 1) komut satırında da aynen var.

## 5. Öncelik sırasıyla önerilerim

1. PDF'te Türkçe harfleri kapsayan yazı tipini gömmek (ya da bulunamazsa
   açık uyarı vermek). Şu haliyle Türkçe PDF okunmuyor.
2. Dışa Aktar ekranına PDF tema seçimini koymak ve ekran seçimlerinin başka
   sayfaya gidip dönünce korunması.
3. Dosya ve klasör adlarında Türkçe harfleri korumak.
4. Sekme davranışı: orta tık / Ctrl+tık ile yeni sekme, dar panelde
   sekmelerin görünür kalması, sağ tık menüsünün imleç yanında açılması.
5. İndirme ayrıntılarında önbellekten gelenleri göstermek, bitişte kısa
   bildirim.
6. Yazı boyutu ayarlarının ilişkisini açıklamak; dişli simgesine
   "Uygulama ayarları" ipucu.
7. Metin düzeltmeleri: "çıkarma" ifadesi, "Galeriden", Hızlı Belge
   açıklamasının ilk adıma alınması, "Git" menü adı.

## 6. Ortam notları

- Pencere yöneticisi olmayan sanal ekranda pencere başlığı yoktu; bu normal.
- Günlükte `Cannot create Linux GL context` ve `pure virtual method called`
  uyarıları göründü; yazılım çiziciye düşüp sorunsuz çalıştı, kullanıcıya
  bir şey yansımadı.
- `xdotool` kurulu olmadığı için tıklama ve tuşlar `python-xlib` ile
  gönderildi; geçici sanal ortam ve bütün test verileri silindi.
