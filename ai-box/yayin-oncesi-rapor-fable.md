# Tefsir Defteri 0.13.3 — Yayın öncesi denetim raporu

Tarih: 20 Kasım 2026. Hazırlayan: Claude (Fable 5.2 ile başladı, Opus 5.5 ile tamamlandı).
Kapsam: bütün kaynak kodu (src/), paketleme (Windows, Flatpak, install.sh), CI iş akışları, belgeler, bağımlılıklar.
Hiçbir kaynak dosya değiştirilmedi. Denemeler /tmp altında yapıldı.

Test durumu: `pytest tests/` geçti, 539 test başarılı ve 1 test atlandı. Tek uyarı: WeasyPrint `default_url_fetcher` artık kullanımdan kalkıyor (sürüm 69'da kaldırılacak).

Doğrulama işaretleri: "çalıştırıldı" deneyle görüldü demek, "okundu" yalnız kod okunarak doğrulandı demek, "doğrulanmadı" ise olası ama sınanmamış demek.

---

## Yayına engel olanlar (kısa liste)

1. Genel istisna yakalayıcı yok. PyQt6'da bir slotta yakalanmayan her istisna uygulamayı kapatıyor. Aşağıdaki birçok hata bu yüzden çökmeye dönüşüyor (K1).
2. Kaydetme hatası ya da proje silme hatası uygulamayı kapatıyor; `msgbox.error` diye bir işlev yok (K2, K3).
3. Tefsir seçim listesi ekran okuyucuda boş okunuyor. Sihirbaz, Topluca İndir ve Tefsir Ekle/Çıkar ekranları NVDA ya da Orca ile kullanılamıyor (K4).
4. Tefsir sırası değiştirilince seçim düşüyor; Tefsir Ekle/Çıkar ekranında bu, tefsirin projeden sessizce çıkarılması demek (Y1).
5. Ayarlardaki Önbelleği Sil düğmesi kaydedilmemiş kutudaki yolu siliyor (Y2).
6. Arapça sarma işlevi temizlenmiş HTML'i yeniden çözümlüyor; kaçışlanmış `<script>` gerçek etikete dönüşüyor (Y3).
7. Büyük içerik EPUB için bölünürken başlıklar, çıplak metin ve sağdan sola yön bilgisi kayboluyor (Y4).
8. Yarım ya da boş önbellek dosyası kalıcı olarak "indirildi" sayılıyor (Y5).
9. Sabitlenmiş bağımlılıkların çoğunda bilinen güvenlik açığı var: Pillow, WeasyPrint, urllib3, lxml, requests, soupsieve, pip, setuptools (Y6).
10. Ağaçtaki bir ayet klavyeyle açılamıyor; Enter tuşu çalışmıyor (Y7).

---

## Kritik

### K1. Genel istisna yakalayıcı yok
- Yer: src/main.py:97-130. Depoda `sys.excepthook` kurulmuyor.
- Ne oluyor: PyQt6 6.10'da bir slot içinde yakalanmayan istisna süreci sonlandırıyor. Denemede süreç "Aborted" iletisi ve 134 çıkış koduyla bitti.
- Nasıl tetiklenir: K2, K3, Y2, O-arayüz-1, O-arayüz-3 ve D-iletişim-4 maddelerindeki her durum.
- Önerilen düzeltme: `main()` içinde `sys.excepthook` kurulsun. Hata bir günlük dosyasına yazılsın ve `msgbox.warning` ile gösterilsin.
- Doğrulama: çalıştırıldı.

### K2. Kaydetme hatası uygulamayı kapatıyor
- Yer: src/gui/main_window.py:1058, 1064, 812. Hata core/project.py:626'dan geliyor.
- Ne oluyor: `Project.save()` disk hatasında `RuntimeError` fırlatıyor. `_save_project`, `_close_project` ve `_new_project` bunu yakalamıyor.
- Nasıl tetiklenir: proje dizini salt okunurken ya da disk doluyken Ctrl+S'ye ya da Dosya, Kapat'a basın. Uygulama kapanır ve değişiklikler kaybolur. Windows'ta OneDrive kilidi de aynı hatayı verir (bkz. O-çekirdek-7).
- Önerilen düzeltme: `_close_active_project` içindeki try/except kalıbı bu üç yere de konsun.
- Doğrulama: okundu.

### K3. `msgbox.error` diye bir işlev yok
- Yer: src/gui/main_window.py:1860. msgbox.py'de yalnız warning, information, about ve question var.
- Nasıl tetiklenir: karşılama ekranında bir projeyi silmeye çalışın ve silme başarısız olsun; örneğin Windows'ta dosya başka bir programda açık olsun. Sonuç `AttributeError` ve çökme olur.
- Önerilen düzeltme: `msgbox.warning` kullanılsın.
- Doğrulama: okundu; grep ile kontrol edildi.

### K4. Tefsir seçim listesi ekran okuyucuyla kullanılamıyor
- Yer: src/gui/widgets/tafsir_pin_list.py:42-59 ve 163-174.
- Ne oluyor:
  - Liste öğeleri metinsiz.
  - Asıl içerik `setItemWidget` ile konan satırda duruyor: metinsiz ve adsız bir onay kutusu, ona bağlanmamış bir etiket ve adı yalnız raptiye emojisi olan bir düğme.
  - Her satırda iki sekme durağı var; yüz tefsir iki yüz durak eder.
- Nasıl tetiklenir: NVDA açıkken proje sihirbazının tefsir adımında oklarla gezin. Öğeler boş okunur ve Boşluk tuşu seçimi değiştirmez.
- Önerilen düzeltme: tefsir adı metin olarak verilsin; öğe `ItemIsUserCheckable` bayrağı ve `setCheckState` ile kurulsun. Sabitleme bağlam menüsüne ya da adı olan ayrı bir düğmeye taşınsın.
- Doğrulama: çalıştırıldı (ad ve metin boş döndü).

---

## Yüksek

### Y1. Sırayı değiştirmek seçimi düşürüyor ve tefsiri projeden çıkarıyor
- Yer: src/gui/project_wizard.py:667-692 ve src/gui/tafsir_manager_dialog.py:80-105. Etkisi main_window.py:1237'de.
- Ne oluyor: `takeItem` ve `insertItem` çağrıları, `setItemWidget` ile konmuş satır widget'ını yok ediyor. `get_selected_ordered` bu öğeyi atlıyor.
- Nasıl tetiklenir: Tefsir Ekle/Çıkar penceresinde projede olan bir tefsiri seçip Yukarı'ya, sonra Tamam'a basın. Tefsir projeden çıkarılır.
- Önerilen düzeltme: sıralama veri modeli üzerinde yapılsın ve liste yeniden kurulsun. K4'teki düzeltme yapılırsa bu sorun da ortadan kalkar.
- Doğrulama: okundu; çalıştırılmadı.

### Y2. Önbelleği Sil kaydedilmemiş yolu siliyor
- Yer: src/gui/settings_dialog.py:210-217. Aynı sorun 254. satırda da var.
- Ne oluyor: silinecek yer, kutuya yazılmış ama henüz kaydedilmemiş metinden alınıyor (`cache_edit.text()/sources`). Arka plandaki indirme durdurulmuyor, istisna da yakalanmıyor.
- Nasıl tetiklenir: önbellek kutusuna içinde "sources" alt klasörü olan başka bir klasör yazın, sonra Önbelleği Sil'e basıp onaylayın. O klasör silinir.
- Önerilen düzeltme: kayıtlı ve gerçekte kullanılan dizin silinsin. Silmeden önce `cancel_and_wait` çağrılsın ve silme try içine alınsın.
- Doğrulama: okundu.

### Y3. Arapça sarma işlevi temizleyiciyi geçersiz kılıyor
- Yer: src/utils/html_processor.py:177-229. Çağrıldığı yerler pdf_exporter.py:152-153 ve reader_panel.py:85-87.
- Ne oluyor: Arapça içeren metin düğümleri birleştirilip `BeautifulSoup(...)` ile yeniden çözümleniyor. Bu sırada `&lt;script&gt;` gerçek bir etikete dönüşüyor.
- Nasıl tetiklenir: denemede temizlenmiş HTML'den gerçek `<script>` ve `<img onerror>` etiketleri çıktı. Masum bir "x<y ise" metni de bozuk bir etikete dönüştü. JavaScript kapalı olduğu için doğrudan kod çalışmıyor, ama metin bozuluyor ve zararlı etiket çıktıya giriyor.
- Önerilen düzeltme: yeni span'lar `soup.new_tag` ile kurulsun ve metin `NavigableString` olarak eklensin.
- Doğrulama: çalıştırıldı.

### Y4. EPUB bölmede metin kaybı
- Yer: src/utils/html_processor.py:358-433 (`split_large_html`).
- Ne oluyor: yalnız üst düzeydeki p, div, blockquote, table, ul ve ol öğeleri toplanıyor. Başlıklar, çıplak metin, br ve span atılıyor. Kapsayıcının `dir="rtl"` özniteliği de kayboluyor.
- Nasıl tetiklenir: yaklaşık 69 bin karakterden uzun bir tefsir metnini EPUB olarak dışa aktarın.
- Önerilen düzeltme: metin düğümleri dahil bütün çocuklar sırayla toplansın, kapsayıcının öznitelikleri her parçaya taşınsın.
- Doğrulama: çalıştırıldı.

### Y5. Yarım ya da boş önbellek dosyası kalıcı "indirildi" sayılıyor
- Yer: src/core/cache.py:226 ve 132, src/core/downloader.py:735.
- Ne oluyor: önbelleğe yazma atomik değil. `is_cached` yalnız dosyanın var olup olmadığına bakıyor. Boş dosya önbellek isabeti sayılıyor.
- Nasıl tetiklenir: indirme sırasında disk dolsun, elektrik kesilsin ya da süreç öldürülsün. O ayet bir daha indirilmez ve kitaba boş girer.
- Önerilen düzeltme: önbelleğe `_atomic_write` ile yazılsın; boş içerik önbellekte yok sayılsın.
- Doğrulama: çalıştırıldı (0 baytlık dosya "downloaded" döndü).

### Y6. Bağımlılıklarda bilinen güvenlik açıkları
- Yer: constraints.txt, requirements-lock-linux.txt, packaging/flatpak/python-bagimliliklari.json.
- OSV veritabanı sorgusunda kaydı çıkan paketler:
  - pillow 12.1.1: yüzü aşkın kayıt
  - weasyprint 68.1: 6 kayıt
  - urllib3 2.6.3: 10 kayıt
  - soupsieve 2.8.3: 12 kayıt
  - lxml 6.0.2
  - requests 2.32.5
  - certifi 2026.1.4
  - idna 3.11
  - brotli 1.2.0
  - pip 26.0.1
  - setuptools 80.10.2
  - geliştirme araçlarından pytest ve Pygments
- Neden önemli: Pillow kapak görseli açarken, lxml ve soupsieve ise güvenilmeyen HTML işlenirken kullanılıyor. Uygulama bu kütüphanelere doğrudan güvenilmeyen girdi veriyor.
- Önerilen düzeltme: paketler en yeni sürüme yükseltilsin, testler koşulsun, sonra üç kilit dosyası yeniden üretilsin (`hash_kilidi_uret.py`, `bagimlilik_uret.py`). SECURITY.md'deki `pip-audit` adımı venv'de kurulu değil; CI'a eklensin.
- Doğrulama: OSV sorgusuyla. Kayıtların her birinin bu uygulamayı gerçekten etkileyip etkilemediği tek tek incelenmedi.

### Y7. Ağaçtaki ayet klavyeyle açılmıyor
- Yer: src/gui/tree_view.py:143. Karşılama metni i18n/tr.py:198'de.
- Ne oluyor: yalnız `itemDoubleClicked` sinyali bağlı; Enter ve Boşluk tuşları hiçbir şey yapmıyor. Bağlam menüsündeki "Yeni sekmede aç" eksik içeriği indirmiyor.
- Önerilen düzeltme: `itemActivated` sinyali de aynı işleve bağlansın ve karşılama metni buna göre güncellensin.
- Doğrulama: çalıştırıldı.

### Y8. Arayüz iş parçacığında ağ işi ve uzun işlemler
- Yerler:
  - main_window.py:1087-1099 ve 1549-1561: eksik ayet açılınca eşzamanlı indirme yapılıyor; üç deneme ve 30 saniyeye kadar zaman aşımı var.
  - project_wizard.py:743-747: çapraz referans taraması.
  - main_window.py:928-964: hızlı doküman çıktısı ve kart menüsünden yapılan dışa aktarma.
- Ne oluyor: pencere dakikalarca donabiliyor ve ekran okuyucu bu sürede hiçbir şey söylemiyor. Bu iş yollarında `requests` dışındaki istisnalar yakalanmıyor.
- Önerilen düzeltme: indirme için var olan DownloadDialog ya da CrossRefWorker deseni kullanılsın.
- Doğrulama: okundu.

### Y9. Hızlı Doküman sihirbazında İptal indirmeyi durdurmuyor
- Yer: project_wizard.py:921-928 ve 988-1000.
- Ne oluyor: `cleanupPage` yalnız Geri düğmesinde çalışıyor. İşçi iş parçacığı sürüyor ve bitince kapanmış sihirbazda `accept` çağırıyor. Uygulama bu sırada kapatılırsa çalışan bir QThread yok edilir.
- Önerilen düzeltme: `reject` ya da `done` geçersiz kılınsın; işçi iptal edilip beklensin.
- Doğrulama: okundu; çökme çalıştırılarak doğrulanmadı.

### Y10. Linux'ta okuma paneli Orca'ya kapalı olabilir
- Yer: src/main.py ve Flatpak manifestinin finish-args bölümü.
- Ne oluyor: QtWebEngine, Linux'ta erişilebilirliği `QTWEBENGINE_ENABLE_LINUX_ACCESSIBILITY` değişkenine bağlıyor. Bu değişken hiçbir yerde ayarlanmıyor.
- Önerilen düzeltme: `QApplication` oluşturulmadan önce `os.environ.setdefault(...,"1")` çağrılsın ve manifeste `--env` satırı eklensin.
- Doğrulama: kısmen; Orca ile sınanmadı.

### Y11. İndirme durumu klavyeyle açılmıyor ve sonuç duyurulmuyor
- Yer: download_status_widget.py:26-46 ve 66-86, main_window.py:2013-2028.
- Ne oluyor:
  - İndirme ayrıntı penceresi yalnız fareyle açılıyor; menüde karşılığı yok.
  - İndirmenin bitişi ve hatası yalnız durum çubuğunda görünüyor ve üç saniye sonra kayboluyor.
  - Uygulamadaki ilerleme çubuklarının hiçbirinin erişilebilir adı yok.
- Önerilen düzeltme: duruma bir menü eylemi ve kısayol verilsin. Hatalı bitişte iletişim kutusu, başarılı bitişte kalıcı bir ileti ve ses olsun. İlerleme çubuklarına ad verilsin.
- Doğrulama: çalıştırıldı.

### Y12. Windows kurulumu eski dosyaları silmiyor
- Yer: packaging/windows/kurulum.iss. `[InstallDelete]` bölümü yok.
- Ne oluyor: üstüne kurulumda eski sürümün `_internal` altındaki DLL ve modülleri kalıyor. 0.13.0'daki fontconfig sorunu da kökte kalan ikinci DLL kopyasından çıkmıştı. Eski bir kurulumdan kalan `_internal\libfontconfig-1.dll` aynı hatayı yeniden doğurabilir.
- Önerilen düzeltme: `[InstallDelete] Type: filesandordirs; Name: "{app}\_internal"` satırı eklensin.
- Doğrulama: okundu; Windows'ta sınanmadı.

### Y13. Güncelleyici yalnız aynı kaynaktan gelen sha256 özetine güveniyor
- Yer: src/core/updater.py:192-228.
- Ne oluyor: kurulum dosyası ve özeti aynı GitHub yayınından geliyor. Hesap ya da yayın ele geçirilirse sahte kurulum dosyası sessiz kipte çalıştırılır. Ayrıca `tag_name` temizlenmeden dosya adına giriyor; denemede `v99.0/../../x` etiketi kabul edildi.
- Önerilen düzeltme: yayın gömülü bir açık anahtarla doğrulansın (minisign ya da Ed25519) ya da kurulum dosyası Authenticode ile imzalansın. Sürüm `^\d+(\.\d+)*$` kalıbıyla sınırlansın.
- Doğrulama: etiket ayrıştırması çalıştırıldı.

### Y14. Diyanet sure haritası hatası uygulama açık kaldıkça sürüyor
- Yer: downloader.py:466-525. `_diyanet_map_failures` sözlüğü hiç temizlenmiyor.
- Nasıl tetiklenir: ağ bir anlığına kesilmişken Diyanet'ten bir ayet isteyin. Ağ geri gelse bile o surenin bütün ayetleri uygulama yeniden başlatılana kadar hata verir.
- Önerilen düzeltme: sözlük her indirme başında temizlensin.
- Doğrulama: okundu.

### Y15. Altafsir içeriği okunurken "tefsir yok" ile eziliyor
- Yer: cache.py:161-176.
- Ne oluyor: 40 KB'tan büyük metin okunurken dosyanın üzerine "tefsir yok" işaretçisi yazılıyor.
- Önerilen düzeltme: boyut denetimi kaydetmeden önce yapılsın; okuma yolu dosyaya yazmasın.
- Doğrulama: mekanizma çalıştırıldı; gerçek sitede bu boyutta bir ayet olduğu doğrulanmadı.

---

## Orta

### Çekirdek katman
1. `detect_encoding` UTF-8 sayfayı windows-1254 ya da iso-8859-9 sanabiliyor (downloader.py:27-42). Emoji, Kiril ya da Çince içeren sayfada oluyor. Önerilen düzeltme: metin katı UTF-8 olarak çözülebiliyorsa UTF-8 dönülsün; 007 kaynağına sabit `encoding` alanı verilsin. Doğrulama: çalıştırıldı.
2. Geçici engel ya da bakım sayfaları ve yönlendirmeler kalıcı "kaynakta yok" olarak önbelleğe yazılıyor (downloader.py:225, 599, 673, 877). Doğrulama: okundu.
3. Diyanet'te seçici tutmazsa sitenin bütün sayfası tefsir metni diye kaydediliyor, yeniden deneme de yapılmıyor (downloader.py:561-569). Doğrulama: okundu.
4. Yerel kaynak künyesinde `kodlama` ve `dosya_kalibi` alanları doğrulanmıyor. Yanlış değer her okumada `LookupError` ya da `AttributeError` veriyor (local_sources.py:142). Doğrulama: çalıştırıldı.
5. Arapça ya da Kiril proje adlarının hepsi "proje" adlı klasöre düşüyor. İkinci proje "dizin zaten var" hatası alıyor (path_utils.py:49-55). Doğrulama: çalıştırıldı.
6. Windows'ta OneDrive ya da virüs tarayıcı dosyayı kilitlediğinde `os.replace` yeniden denenmiyor. Ayar kaydında bu hatayı yakalayan yok (file_utils.py:52). Doğrulama: okundu.

### Arayüz
1. Proje Ayarları'nda kapak üretimi try içinde değil (main_window.py:1318).
2. Başka bir projeye geçince eski projenin sekmeleri kalıyor ve yeni projenin dosyasına kaydediliyor (main_window.py:836, 1018, 1132). Doğrulama: çalıştırılmadı.
3. Kapanışta ayarlar projeden önce ve korumasız kaydediliyor. `window_geometry` anahtarı yoksa KeyError çıkıyor (main_window.py:2149-2160).
4. Ağaç yenilenince odak ve konum kayboluyor (tree_view.py:212-230). Doğrulama: çalıştırıldı.
5. Tefsir, sure ya da ayeti çıkaran eylemler onay sormuyor; geri alma da yok (tree_view.py:448-527).
6. Silme onayında varsayılan düğme "Evet"; Enter tuşu geri alınamaz silmeyi onaylıyor (msgbox.py:38-47).
7. Hızlandırıcı harfler çakışıyor: &Dosya ile &Düzenle, &Kaydet ile &Kapat, Proje &Aç ile Proje &Ayarları (i18n/tr.py:13-23). Ctrl+W, panel değiştirme ve "öbür panele taşı" eylemleri yok; sekmeyi taşımak yalnız sürükle bırakla oluyor (tab_widget.py:75, reader_panel.py:191-223).
8. Seçim ve odak göstergesi zayıf:
   - Seçili satır karşıtlığı koyu temada 1,40:1, açık temada 1,27:1.
   - Düğme, ağaç ve sekmelerde `:focus` kuralı yok.
   - Devre dışı yazı karşıtlığı 2,1 ile 2,5 arasında (themes.py:47-50, 107-110, 287-338).
9. Arayüz ve okuma paneli için yazı boyutu ya da yakınlaştırma ayarı yok. Karşılama ekranında yazı boyutu 12 ve 13 piksel olarak sabit (welcome_widget.py:197, 436).

### İletişim kutuları
1. Dışa aktarma penceresi var olan dosyanın üzerine sormadan yazıyor (export_dialog.py:195-199; komut satırında cli.py:944-952). Hızlı Doküman ise `unique_output_path` kullanıyor. Yazma atomik değil; hata olursa yarım dosya kalıyor (epub_exporter.py:137, html_exporter.py:94, pdf_exporter.py:177).
2. Kuyruğa alınan dışa aktarma kapanmış, görünmeyen bir pencerede çalışıyor; ilerleme duyurulmuyor (export_dialog.py:157-164).
3. Şu kaydetme çağrılarında hata yakalanmıyor: export_dialog.py:234, crossref_dialog.py:301, settings_dialog.py:345.
4. Önbellek kontrol işçisinde istisna olursa kapatılamayan modal pencere kalıyor ve uygulama kilitleniyor (cache_check_dialog.py:21-29, 68-74).
5. Ayet Seçimi'ndeki "✓" ve "?" düğmeleri adsız ve 28x28 piksel sabit boyutlu (project_wizard.py:249-262).
6. Çapraz Referans penceresi Esc ile kapanınca ağaç güncellenmiyor; Kapat tarama bitene kadar arayüzü donduruyor (crossref_dialog.py, main_window.py:1805). Sonuç ağacındaki Ekle ve Kaldır düğmelerine oklarla ulaşılamıyor (crossref_dialog.py:249-256, project_wizard.py:780-786).
7. Sihirbazda boşluktan oluşan ad ve dolu hedef klasör ancak sihirbaz kapandıktan sonra hata veriyor; o noktada bütün seçim kayboluyor (project_wizard.py:126, main_window.py:767-777).
8. Önbellek taşıma:
   - Yarıda kesilirse hedefte yarım kopya kalıyor ve taşıma kalıcı olarak engelleniyor.
   - Yollar metin olarak karşılaştırılıyor.
   - Taşıma başarılı olup yeniden bağlama başarısız olursa ayar eski dizine dönüyor, oysa veri artık yeni dizinde (cache_move_progress_dialog.py:31-36, settings_dialog.py:272, main_window.py:1380-1388).
9. Varsayılan proje dizini boş kaydedilirse Hızlı Doküman çalışma dizinine yazıyor; Windows'ta bu kurulum dizinidir (project_wizard.py:1122-1130).
10. İndirme ayrıntı penceresi her saniye Hatalar sekmesine geri atlıyor; bu sürekli bir odak sıçraması yaratıyor (background_download_detail_dialog.py:183-214).
11. Sihirbaz 500 milisaniye sonra kendiliğinden sonraki adıma geçiyor ve bu duyurulmuyor (project_wizard.py:983-986).

### Dışa aktarma ve komut satırı
1. Temizleyici şu girdileri atlatıyor:
   - adres içine gizlenmiş javascript: şeması (`java&#9;script:`, `&#1;javascript:`)
   - `https:evil` biçimli adresler
   - ters bölüyle başlayan SMB adresleri
   - `ms-msdt:` gibi özel şemalar
   - `ping` özniteliği

   Yer: html_processor.py:56-125. Önerilen düzeltme: kara liste yerine izin listesi kullanılsın ve değerden önce denetim karakterleri atılsın. Doğrulama: çalıştırıldı.
2. EPUB temizleyicisi uzak kaynakları bırakıyor: `background: #fff url(...)`, `list-style-image`, kaçışlı CSS, `image-set`, `<image>` ve `<applet>` (html_processor.py:281-355). Doğrulama: çalıştırıldı.
3. `fix_encoding_artifacts`, U+200E ve U+200F yön işaretlerini koşulsuz "ı" ve "ş" harfine çeviriyor; Arapça metni bozuyor (html_processor.py:258). Doğrulama: çalıştırıldı.
4. EPUB kimliği proje adından kuruluyor ve benzersiz değil. Proje açıklaması yazar alanına yazılıyor. Dil her zaman "tr" ve sayfa yönü verilmiyor (epub_exporter.py:50-56).
5. PDF'de kapak kapatılınca içindekiler başlık sayfasından önce geliyor (pdf_exporter.py:165). Yazı boyutu doğrulanmadan CSS'e yazılıyor (106, 195).
6. Komut satırında şu durumlarda "HATA:" iletisi yerine iz dökümü çıkıyor: yalnız `project` yazmak, bozuk .tdp dosyası, `cache --surahs abc` (cli.py:1340-1349, 179-180, 1023). `manual | head` çıktısı BrokenPipeError veriyor. Doğrulama: çalıştırıldı.
7. `cache --surahs 200` sessizce 0 koduyla çıkıyor (cli.py:1023-1034).
8. `project delete` komutu `--yes` olmadan ve terminal yokken takılıyor ya da EOFError veriyor (cli.py:722-728).

---

## Düşük

- İptal bazı istek yollarına ulaşmıyor; yavaş bir sitede iptal istek başına 40 saniyeye kadar gecikebiliyor (downloader.py:835, 322, 487, 553, 695).
- `set_custom_cover` sembolik bağlantıyı izliyor ve proje klasörü dışındaki hedef dosyayı eziyor (project.py:442). Doğrulama: çalıştırıldı.
- Proje dosyası `[]` olduğunda yedeğe düşülmüyor; `{}` boş proje olarak açılıp sonraki kayıtta sağlam yedeği eziyor. Komut satırı `RecursionError` hatasını yakalamıyor (project.py:532-544).
- Ayar dosyalarındaki yanlış türler `TypeError` veriyor (file_utils.py:449-546). `recent_projects.json` içinde `name` yoksa KeyError çıkıyor (welcome_widget.py:67).
- Tek örnek kilidi yok: iki uygulama penceresi aynı projeyi ezebiliyor.
- 001 ve 002 kaynakları düz http kullanıyor. https'ten http'ye yönlendirmeye izin veriliyor (net_guard.py:86). DNS yeniden bağlama saldırısına karşı koruma yok (net_guard.py:106).
- Sürüm karşılaştırmasında 0.13.0, 0.13'ten yeni sayılıyor (updater.py:61-78). Güncelleme iptal edilince yarım kurulum dosyası geçici dizinde kalıyor; boyut bilinmeyince "0/0 MB" gösteriliyor.
- Arka plan işçisinde yarış durumu: döngü bittikten sonra eklenen öğeler hiç indirilmiyor (background_download_manager.py:131-151, 275-281).
- Tema değişince açık sekmeler eski renkte kalıyor (reader_panel.py:336). `setHtml` iki megabayt sınırına takılıp boş sayfa gösterebiliyor (doğrulanmadı).
- Emoji ve süs karakterleri şu yerlerde geçiyor: ağaç düğmeleri, "⋮", kutu ve ampul emojileri, yardım metnindeki oklar (tree_view.py:86-122, welcome_widget.py:119, tr.py:107, 463-495).
- Ağaç ve şu listelerin erişilebilir adı yok: ayet listeleri, yoksayılanlar listesi, başlıksız QGroupBox (crossref_dialog.py:78).
- Ayet aralığı hataları sessizce geçiştiriliyor; ters aralık ya da sınır dışı numara uyarı vermiyor (project_wizard.py:438-533).
- Sabit boyutlar var: cache_check 350x100, kapak önizlemesi 220x328, açıklama yazısı 11 piksel.
- "Icindekiler" başlığı kodda sabit ve yanlış yazılmış (html_exporter.py:198, pdf_exporter.py:274).
- Boş projenin dışa aktarılması başarılı (0) koduyla bitiyor.
- Kapak üreticisi gömülü Amiri yazı tipine bakmıyor; Windows'ta sistem yazı tiplerini yavaş tarıyor (cover_generator.py:87-103).
- "Tümünü yeniden indir" onayında Yes ve No düğmeleri İngilizce (main_window.py:1714).
- Silme ve kaldırma sonrasında Son Projeler menüsü yenilenmiyor.
- Yerel kaynak eklenince ağaç ve indirme yöneticisi eski yapılandırmayla kalıyor.

---

## Paketleme

- Windows:
  - Eski dosyalar siliniyor değil (bkz. Y12).
  - CI'daki Windows test adımı `continue-on-error: true` ile koşuyor; testler başarısız olsa bile yayın sürüyor. Yayından önce bu satır kaldırılsın.
  - Kod imzası yok; README bunu açıkça belirtiyor.
  - Yapılacaklar listesinde gerçek Windows makinesinde doğrulanmamış iki madde duruyor: uzun yol (MAX_PATH) sınırı ve Arapça önizlemede Amiri yazı tipinin görünmesi.
- install.sh:
  - Arch dışı dağıtımlarda çalışmıyor; README bunu söylüyor.
  - Başlatıcı `cd /opt/...` yapıyor. Bu yüzden komut satırında verilen göreli yollar, örneğin `--project ./x.tdp`, yanlış dizinde çözülüyor. Önerilen düzeltme: `cd` kaldırılsın, `PYTHONPATH` kullanılsın.
  - Kopyalamada rsync dışlama listesi ai-box, graft ve 11 MB'lık kök `cover.png` dosyasını da /opt altına taşıyor.
  - Simge olarak 10 MB'lık kapak görseli kullanılıyor; ImageMagick yoksa küçültülmüyor.
- Flatpak:
  - Y10'daki ortam değişkeni eksik.
  - typing_extensions sürümü Flatpak'ta 4.16.0, kilit dosyasında 4.15.0; iki ortam farklı sürümle kuruluyor.

## Belge ile davranış uyumsuzlukları ve yayın öncesi eksikler

- SECURITY.md'de "Şu an desteklenen sürüm: 0.6.1" yazıyor; 0.13.3 olmalı.
- Flatpak metainfo dosyasında "Yedi kaynak ve elli sekiz tefsir" yazıyor, İngilizce metinde de aynısı var. Gerçekte 10 kaynak ve 118 tefsir tanımlı; README doğru sayıyı veriyor.
- constraints.txt başlığında "(v0.6.1)" yazıyor.
- README "Windows ve macOS'ta düzenli test edilmez" diyor, oysa Windows artık birincil hedeflerden biri ve test ediliyor. macOS için paket yok; bu açıkça yazılsın.
- TESTING.md'deki tablo 10 test dosyası sayıyor, depoda 35 var.
- docs/cli-manual.md ile kod arasındaki farklar:
  - `--cli`, `--version` seçenekleri ve alt komutsuz `pin` kullanımı belgede yok.
  - Dil listesinde fa, ps ve id eksik.
  - `crossref --json --apply` birlikte verilince JSON çıktısına başka satırlar karışıyor; belgedeki "başka satır basılmaz" sözü tutmuyor.
  - Hata iletisinin "HATA:" önekiyle yazıldığı söyleniyor; bazı durumlarda iz dökümü basılıyor (bkz. Orta, komut satırı 6).
- Depo hijyeni:
  - Kökteki 11 MB'lık `cover.png` kullanılmıyor; kullanılan resources/cover.png.
  - Kökte `tefsir_dizini.egg-info` adlı eski bir dizin duruyor.
  - İzlenmeyen `.mcp.json`, `opencode.json` ve `AGENTS.md` dosyaları graft ile ilgili; yayın commit'ine girmemeli.
- Lisans: GPL-3.0 metni ve Amiri yazı tipinin OFL lisansı mevcut. Windows kurulumu LICENSE dosyasını gösteriyor. Pakete gömülen MSYS2 kütüphanelerinin (LGPL) lisans metinleri pakete eklenmiyor; eklenmeli.
- İzlenen dosyalarda gizli anahtar, parola ya da token bulunmadı.
- Sürüm numarası pyproject.toml, src/__init__.py, README, metainfo ve v0.13.3 etiketinde tutarlı.

## Eksik testler

Şu alanlarda test yok:
- slot istisnaları ve genel istisna yakalayıcı
- kaydetme hatasında arayüz davranışı
- tafsir_pin_list'te sıralama ve erişilebilir ad
- wrap_arabic_text ile temizleyicinin birlikte çalışması (kaçış korunuyor mu)
- split_large_html'de içerik korunması
- boş önbellek dosyası
- temizleyici atlatma girdileri: denetim karakterleri ve CSS içindeki url()
- komut satırında iz dökümü durumları
- Windows kurulumunun üstüne kurulması
- QtWebEngine erişilebilirliği

## Sorun bulunmayan alanlar

- .tdp dosyalarının şema doğrulaması ve kapak yolunun proje dizinine kapsamlanması sağlam.
- Proje kaydı atomik yapılıyor ve fsync ile diske yazılıyor; sahiplik işaretçili silme doğru çalışıyor.
- Windows'ta ayrılmış dosya adları temizleniyor; `open()` çağrılarında kodlama belirtiliyor.
- `safe_get` işlevinde zaman aşımı, boyut sınırı ve her adımda yönlendirme denetimi var.
- PDF'de url_fetcher yalnız `data:` adreslerine izin veriyor.
- Okuma panelinde JavaScript ve yerel dosya erişimi kapalı.
- Dışa aktarmalarda başlık alanları kaçışlanıyor.
- Proje kartları gerçek düğme olarak kurulmuş ve erişilebilir.
- Arka plan indirme iş parçacığı kapanışta bekleniyor.
