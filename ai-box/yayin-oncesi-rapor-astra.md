# Tefsir Defteri 0.13.3 yayın öncesi incelemesi

## Yayın kararı ve engeller

**Yayını erteleyin.** Üç kayıp senaryosu ve bir kaynak karışması çevrimdışı denemede görüldü. Mevcut testlerin tamamına yakınının geçmesi bu işlemleri güvenceye almıyor.

- **Kullanıcı dosyaları ve proje kayıtları.** Önbellek temizliği kişisel dosya silebiliyor. İkinci bir pencere ilkinde kaydedilen ayeti geri alabiliyor. Tefsiri yukarı taşımak eseri ve ona bağlı seçimleri projeden çıkarabiliyor. Bulgular 1–3.
- **Kitabın doğruluğu.** Aynı proje, yerel kitaplık değişince başka eserin metnini basabiliyor. Kuyruktaki çıktı başka projeye geçebiliyor. Eksik metin indirmesini iptal etmek kitap üretimini durdurmuyor. Bulgular 4–6.
- **Ekran okuyucuyla temel kullanım.** Klavyeden ayet açma ve indirme ayrıntılarına erişme denemeleri başarısız oldu. Bulgu 7.
- **Kayıt ve dosya güvenliği.** Yazma hataları ana pencereye kadar çıkabiliyor. Projenin otomatik çıktı ve kapak yolları proje dışındaki bir dosyaya yazabiliyor. Bulgular 8–9.
- **Windows dağıtımı.** Testler gerçek kullanıcı profiline yazabiliyor ve başarısızlıkları yayını durdurmuyor. Güncelleme sırasında kapanış için çalışan iş parçacığı güvencesi eksik. Bulgular 10–12. Python wheel ayrıca dağıtılacaksa 13 de o kanal için engeldir.
- **Yeniden indirme ve bağımlılıklar.** Yeniden indirmeden vazgeçmek mevcut metinleri silebiliyor. Dağıtım kilidindeki 13 paket güvenlik taramasında işaretlendi. Bulgular 14–15.

## Bulgular

### 1. Kritik — Önbellek temizliği kullanıcının dosyalarını silebiliyor

**Yer:** `src/gui/settings_dialog.py:210–217,319–323`, `src/core/cache.py:97–111,245–251`. Ayarlar penceresi metin alanındaki yolu hemen kullanıyor. Onaydan sonra o yolun altındaki `sources` dizini bütün içeriğiyle kaldırılıyor. Alan boşsa geçerli çalışma dizini seçilebiliyor. Geçici dizinde kullanıcıya ait örnek bir `sources/taslak.txt` dosyasının silindiği doğrulandı. Önbellek yeri değişirken eski konumu silmek de aynı riski taşıyor.

**Öneri:** Silinecek çözülmüş yolu onayda okutun. Boş yolu reddedin. Uygulamanın oluşturduğunu doğruladığı kayıtları silin ve yabancı dosyaları koruyun. İki silme yolunu da kişisel dosya içeren dizinle sınayın.

### 2. Yüksek — İkinci pencere birincinin kaydını geri alıyor

**Yer:** `src/core/project.py:544–546,621–631`, `src/gui/main_window.py:1199–1208,2155–2160`. Kaydetme atomik, ancak açılıştan beri diskteki sürümün değişip değişmediği kontrol edilmiyor. İki bağımsız proje nesnesiyle denemede ilkine 1:2 eklendi. İkincisi yalnız panel durumunu kaydedince diskten 1:2 kayboldu. Pencereyi kapatmak bu ikinci kaydı tetikliyor. Tek önceki sürümü tutan yedek, sonraki kayıtta dönebiliyor.

**Öneri:** Kaydın taban sürümünü doğrulayın ve çakışmada ayrı kopyaya kaydetme sunun. Arayüz durumunu yalnız değiştiğinde yazın. İki pencere ve grafik arayüz ile komut satırının aynı dosyayı açtığı durumları sınayın.

### 3. Yüksek — Tefsir sıralama işlemi projeden tefsir çıkarıyor

**Yer:** `src/gui/tafsir_manager_dialog.py:89–105,112–132`, `src/gui/widgets/tafsir_pin_list.py:303–311`, `src/gui/main_window.py:1231–1243`, `src/core/project.py:683–692`. Üç seçili eserden ortadaki yukarı taşındığında Qt denemesinde seçili liste üçten ikiye indi ve taşınan eser “çıkarılanlar” listesine girdi. Tamam'a basmak eseri çıkarıyor, ona ait listeleme dışı ayetleri de siliyor. Ayrıca mevcut eserlerin sırası sonuç üretilirken eski sıradan alınıyor. Sihirbaz da aynı satır taşıma biçimini kullanıyor (`src/gui/project_wizard.py:667–692`).

**Öneri:** Seçim ve sırayı eser kimlikleri üzerinde taşıyın. Kayıt sonrasında yalnız sıranın değiştiğini, eser kümesinin ve istisnaların korunduğunu her iki yönde test edin.

### 4. Yüksek — Kaydedilmiş proje başka bir tefsire bağlanıyor

**Yer:** `src/core/local_sources.py:149–156,166–171,185–197`, `src/core/exporter.py:106–130`. Yerel kitaplık numarası kaldırıldıktan sonra yeniden kullanılabiliyor. Eser numarası da künyedeki sıra üzerinden üretiliyor. Denemede A kitaplığı ile kaydedilen proje HTML'de “Kitap A / Metin A” üretti. A kaldırılıp B eklendiğinde aynı proje dosyası, aynı `100-001` kimliğiyle “Kitap B / Metin B” üretti. Künye sırasının değiştirilmesi de eski eşlemeyi değiştirebilir.

**Öneri:** Depoya ve esere kalıcı kimlik verin. Eski proje için eşleme belirsizse kullanıcı eseri doğrulayana kadar çıktıyı durdurun. Depo değiştirme ve künye sıralama testlerinde kitap adıyla birlikte gerçek metni de karşılaştırın.

### 5. Yüksek — Kuyruğa alınan dışa aktarma açık projeyi izliyor

**Yer:** `src/gui/export_dialog.py:157–164,194–215`, `src/gui/main_window.py:730–749,1012–1022,1814–1819`, `src/gui/background_download_manager.py:470–485`. A projesi indirilirken dışa aktarmayı kuyruğa alıp B'yi açınca bekleyen işlem aynı değişken proje nesnesinden adı, içeriği ve hedefi okuyor. Geri çağrı çalıştığında B'nin kitabı B'nin dizinine yazılabilir. Arada yalnızca proje kapatılırsa hedef dizin de kalmaz. Kod yolu üzerinden saptandı.

**Öneri:** Kuyruk kaydını değişmez proje kimliğine ve hedefe bağlayın. Geçişte bekleyen işi iptal edin veya A'nın bağımsız görüntüsüyle tamamlayın. İndirme sürerken proje değiştirme ve kapatma testinde iki projenin çıktısını da denetleyin.

### 6. Yüksek — İndirmeyi iptal etmek eksik kitap üretimini durdurmuyor

**Yer:** `src/gui/export_dialog.py:269–279`, `src/gui/download_dialog.py:295–298,320–335`, `src/core/exporter.py:119–130,147–158`, `src/gui/main_window.py:1920–1944`. Normal dışa aktarmada eksik ayetleri indirirken İptal veya Escape ile dönülse de üst pencere devam kararı veriyor. Hızlı dışa aktarma da eksik içerik denetimini atlıyor. Önbellekte bulunmayan metin boş içerik olarak kitap oluşturucuya geçiyor. Önceden üretilmiş tam kitap aynı hedefteyse eksik sürümü onun yerini alabilir.

**Öneri:** İptali üst pencereye taşıyın. Ağ hatası, kaynağın o ayeti içermemesi ve kullanıcının henüz indirmemesi ayrı sonuçlar olsun. Kısmi kitap için eksik ayetleri bildirip açık onay alın. İptal sonrasında önceki dosyanın korunduğunu sınayın.

### 7. Yüksek — İki temel işleme klavyeden erişimde engel var

**Yer:** `src/gui/tree_view.py:140–143,409–428`, `src/gui/download_status_widget.py:9–17,36–46`, `src/gui/main_window.py:307–310,2043–2061`. Ayet yaprağında Enter ile Qt'nin etkinleştirme sinyali geldi, uygulamanın ayeti açan sinyali gelmedi. Ağaç çift tıklamayı dinliyor. Ayrı denemede Tab, görünür indirme göstergesini atladı. Göstergenin odak ilkesi NoFocus ve Enter ile Boşluk tıklama üretmedi. Böylece durum penceresindeki duraklatma ve iptal işlemlerine normal klavye gezinmesiyle ulaşılamıyor.

**Öneri:** Ayet açmayı standart öğe etkinleştirmesine bağlayın. İndirme ayrıntısını erişilebilir adı olan bir düğme ve menü komutuyla sunun. İki gruplama biçiminde ayeti açmayı, ayrıntıya gitmeyi ve odağın dönüşünü Qt testiyle, ardından Windows'ta NVDA ve Linux'ta Orca ile doğrulayın.

### 8. Yüksek — Kaydet ve Kapat yollarında yazma hatası yakalanmıyor

**Yer:** `src/gui/main_window.py:1054–1065,2151–2167`, `src/core/project.py:623–631`. Disk dolduğunda veya dizine yazma izni kalktığında proje kaydı hata yükseltiyor. Elle Kaydet ve Projeyi Kapat işlemlerinde bu hata Qt çağrısından dışarı çıkıyor. Uygulama kapanışında genel ayarları yazmak da proje kurtarma sorusundan önce hata verebiliyor. Kullanıcı düzenlemeyi kurtarma fırsatını kaybedebilir. Süreç sonlanması gerçek masaüstünde sınanmadı.

**Öneri:** Başarısız kayıtları aynı hata işleyicisine yönlendirin. Pencereyi ve değişiklik durumunu koruyun, hedefi ve hatayı seslendirilebilir iletiyle bildirin. Proje ve ayar dizinlerinin ayrı ayrı yazılamadığı koşulları sınayın.

### 9. Yüksek — Otomatik dosya hedefleri proje dışına yazmayı önlemiyor

**Yer:** `src/utils/path_utils.py:91–94`, `src/gui/export_dialog.py:194–199`, `src/core/project.py:441–444`, `src/exporters/html_exporter.py:94–95`. Dosya adının temizlenmesi, var olan çıktı dizini veya kapak hedefi sembolik bağlantı olduğunda gerçek yazma konumunu sınırlamıyor. Böyle bir klasörden açılan projede olağan dışa aktarma ya da özel kapak kaydetme, kullanıcının yazabildiği proje dışı dosyayı değiştirebilir. Bu bulgu otomatik proje hedefleri için statik incelemeye dayanıyor.

**Öneri:** Hedefin çözümlenmiş üst dizinini proje köküne göre doğrulayın, bağlantıya yazmayı reddedin ve güvenli geçici dosyadan atomik değiştirin. Bağlantılı üst dizin ile bağlantılı hedef dosyayı ayrı sınayın.

### 10. Yüksek — Windows'ta test çalıştırmak gerçek ayarları değiştirebilir

**Yer:** `tests/conftest.py:24–30,40–47`, `tests/test_file_utils.py:92–104`, `src/utils/file_utils.py:260–275,284–286,340–350`. Testler ev dizinini değiştiriyor, fakat Windows'ta uygulama önce APPDATA, LOCALAPPDATA ve Belgeler için kayıt defterini kullanıyor. Gerçek bir kullanıcı hesabında ayar kaydetme testi kişisel ayar dosyasına yazabilir. Linux'ta da önceden tanımlı XDG_DOCUMENTS_DIR, geçici evin dışına yöneltebilir.

**Öneri:** Test başlangıcında bu üç dizini geçici profilin altına alın. İlk uygulama içe aktarımından itibaren yolları denetleyin. Gerçek profili temsil eden ikinci bir geçici dizindeki örnek ayarın baytlarının değişmediğini sınayın.

### 11. Yüksek — Başarısız Windows testleri kurulumu yayımlamayı engellemiyor

**Yer:** `.github/workflows/windows-yayin.yml:65–73,91–105,123–135`, `SECURITY.md:62`. Windows'a özgü bir test kırıldığında iş akışı devam ediyor. Paket komut satırı ve PDF yazı tipi denemeleri geçerse kurucu yayımlanabiliyor. Linux testlerinin geçmesi Windows profil yollarını, kurulu arayüzü ve yükseltmeyi doğrulamıyor.

**Öneri:** Test profilini yalıttıktan sonra Windows testlerini zorunlu kılın. Temiz kurulum ve bir önceki sürümden yükseltme üzerinden örnek projeyi açıp kaydeden ve dışa aktaran bir kabul testi ekleyin.

### 12. Yüksek — Güncelleme sırasında kapanış çalışan iş parçacığını sahipsiz bırakabilir

**Yer:** `src/gui/main_window.py:1405–1425,2133–2169`, `src/gui/update_dialog.py:103–107`, `src/core/updater.py:134–135`. Windows'ta açılış sorgusu sürerken ana pencere kapatılabiliyor. Kapanış denetimi tefsir indirme işini bekliyor. Güncelleme indirmesini iptal eden pencere ise beş saniyelik beklemenin sonucunu kontrol etmiyor. Ağ okuması altmış saniyeye kadar bekleyebildiğinden Qt nesnesi işi bitmeden yok edilebilir.

**Öneri:** Pencereyi iş parçacığının bittiği bildirimiyle kapatın ve geciken ağ isteğinde arayüzü kullanılabilir tutun. Sürüm sorgusunun ortasında çıkış ve kurucu indirmesi sırasında iptal ayrı Windows senaryoları olsun.

### 13. Yüksek — Üretilen Python wheel kaynak kataloğunu içermiyor

**Yer:** `pyproject.toml:37–39`, `src/utils/file_utils.py:575–585`, `src/core/local_sources.py:248–250`, `src/cli.py:1041–1044`. 0.13.3 wheel'i derlendi. Arşivde config, resources ve docs dizinleri yok. Kaynak ağacından ayrılmış arşiv içeriğiyle “sources” eksik kaynaklar.json nedeniyle, “manual” eksik kılavuz nedeniyle 1 koduyla sonlandı. Düzenlenebilir kurulumla çalışan testler bunu görmüyor.

**Öneri:** Verileri Python paketinin parçası yapın, paket kaynakları üzerinden okuyun. Temiz konumdan kurulu wheel ile katalog, kılavuz, yazı tipi ve çevrimdışı dışa aktarma denemelerini zorunlu kılın. Bu sonuç ayrı paketlenen Windows ve Flatpak ürünlerine doğrudan genellenemez.

### 14. Yüksek — Yeniden indirme, eldeki metni yeni kopya gelmeden siliyor

**Yer:** `src/gui/main_window.py:1687–1701,1724–1737,1972–1980`, `src/core/cache.py:297–306`. Çevrimiçi bir kaynağı yeniden indirirken eldeki dosya önce siliniyor. Büyük projede ikinci kapsam sorusuna Hayır denirse indirme hiç başlamıyor. Ağ hatasında da önceki içerik kayıp. Aynı önbelleği kullanan diğer projeler etkileniyor.

**Öneri:** Tüm onayları işleme başlamadan alın. Yeni metni indirip doğruladıktan sonra eski kopyayı değiştirin. İkinci onay reddedildiğinde ve çevrimdışı çalışırken mevcut metnin korunduğunu sınayın.

### 15. Yüksek — Dağıtım için kilitlenen bağımlılıklarda güvenlik bildirimleri var

**Yer:** `constraints.txt:21–37,43–53`, `SECURITY.md:65–70`. Sabit sürüm listesinin pip-audit taraması, kurulum araçları dahil 13 paket için 123 eşleşme bildirdi. Yinelenen satırlar çıkarılınca 89 ayrı paket ve bildirim kimliği çifti kaldı. Örneğin lxml 6.0.2 için PYSEC-2026-87, Pillow 12.1.1 için PYSEC-2026-165 ve WeasyPrint 68.1 için PYSEC-2026-3940 listelendi. Uygulama dış kaynaklı metin, kapak ve belge işlediği için bu bileşenler dağıtım açısından önemli. Sayılar sürüm eşleşmesidir. Uygulamada her bildirimin tetiklenebilirliği ve Flatpak çalışma zamanının kendi paketleri ayrıca değerlendirilmeli.

**Öneri:** Önce dağıtılan ve dış girdiyi işleyen bileşenlerin bildirimlerini inceleyin. Etkilenen sürümleri güncelleyin, platform kilitlerini ve özetleri yeniden üretin. Kitap ve kapak örnekleriyle regresyon testini geçirdikten sonra taramayı tekrar edin. Açık kalan kayıtların ürün üzerindeki etkisini yayın kararında belirtin.

### 16. Orta — Başarısız dışa aktarma önceki kitabı bozabilir

**Yer:** `src/exporters/html_exporter.py:94–95`, `src/exporters/epub_exporter.py:137`, `src/exporters/pdf_exporter.py:177`. Aynı isimle yeniden dışa aktarırken üç üretici de son dosya yoluna doğrudan yazıyor. Yazma başladıktan sonra alan biter veya işlem kesilirse önceki sağlam dosyanın yerinde yarım dosya kalabilir.

**Öneri:** Aynı dosya sisteminde geçici dosyaya yazıp biçimi doğruladıktan sonra hedefi atomik değiştirin. Üç biçimde de yazma hatası sonrası önceki dosyanın özetini karşılaştırın.

### 17. Orta — Proje açıklaması yeniden açılınca kısalıyor

**Yer:** `src/gui/project_settings_dialog.py:276–279`, `src/core/project.py:56–57,139–149,226–229`. Arayüzden uzun veya çok satırlı açıklama yazılabiliyor. Açılırken 2.000 karakter sınırı uygulanıyor ve satır sonları süzülüyor. Sonraki kayıt bu kısaltılmış metni kalıcılaştırıyor.

**Öneri:** Açıklamanın desteklenen biçimini düzenlerken gösterin. Uzunluğu ilk kayıttan önce doğrulayın, çok satırlı metni gidiş dönüşte koruyun. Eski uzun kayıtları sessizce değiştirmeyin.

### 18. Orta — Sabit tefsir seçimi kapanışta eski haline dönebiliyor

**Yer:** `src/gui/widgets/tafsir_pin_list.py:255`, `src/utils/file_utils.py:549–553`, `src/gui/main_window.py:105,667–669,2151–2153`. Önceden sabit tefsiri olan kullanıcı yeni seçimini yaptığında liste diske yazılıyor. Tema değişiminde veya kapanışta ana pencerenin açılışta okuduğu sözlük güncel ayarların üzerine yazılabiliyor.

**Öneri:** Her işlem yalnız değiştirdiği anahtarları güncellesin. Var olan bir listeyle sabitleme, tema değiştirme, kapatma ve yeniden açmayı aynı testte yürütün.

### 19. Orta — Projeler arasında önceki okuma sekmeleri kalabilir

**Yer:** `src/gui/main_window.py:1017–1035,1127–1150,1199–1208`, `src/gui/reader_panel.py:451–473`. A'nın ilk panelinde birden fazla sekme varken sekme kaydı boş B açıldığında panel sayısını bire düşürmek ilk paneli temizlemiyor. B'nin boş sekme durumu erken dönüyor. Önceki ayet yeni projede görünebilir ve B'nin durumuna kaydedilebilir.

**Öneri:** Proje geçişinde okuma panellerini temiz bir başlangıç durumuna getirin. A ve B arasında gidip gelerek etkin ayetin ve kayıtlı sekmelerin hangi projeye ait olduğunu sınayın.

### 20. Orta — Özel kapak seçimi görsel seçmeden tamamlanabiliyor

**Yer:** `src/gui/project_wizard.py:96–105,192–195`, `src/gui/main_window.py:768–775,814–829`, `src/gui/project_settings_dialog.py:285–293`, `src/core/project.py:403–409,492–495`. Yeni projede “özel kapak” seçilse de sihirbaz yalnız kapak türünü döndürüyor. Önceden atanmış bir görsel yoksa proje geçerli özel kapak yolu almıyor, çıktı kapaksız kalabiliyor.

**Öneri:** Bu seçeneğe erişilebilir bir dosya seçici bağlayın ve seçilen resmi ortak kapak kaydetme işlemiyle projeye kopyalayın. Başka dizine taşınan projeden üretilen kitaptaki kapağı doğrulayın.

### 21. Orta — Uzun işlemler sırasında ekran okuyucu ve pencere bekliyor

**Yer:** `src/gui/main_window.py:1087–1099,913–926,960–973,1920–1933`. Önbelleksiz ayet açmak eşzamanlı ağ isteği başlatıyor. Hızlı belge ve hızlı çıktı da içerik toplama veya biçim üretimini arayüz iş parçacığında yürütüyor. Yavaş ağda ya da büyük kitapta odak gezintisi ve durum bildirimleri işlem bitene kadar gecikebilir.

**Öneri:** İndirme ve kitap üretimini arka planda çalıştırın. İlerleme ve hata bilgisini odak çalmadan sunun. Yavaş yanıt ve büyük belge denemesinde klavye etkileşiminin sürdüğünü ölçün.

### 22. Orta — İki etkin kaynak metni şifresiz bağlantıyla istiyor

**Yer:** `config/kaynaklar.json:5,17,23,35`, `src/core/net_guard.py:79–87`, `src/core/downloader.py:220–228`. Bu kaynaklardan ilk istekte aktarılan metnin veya yönlendirmenin bütünlüğü ağ üzerinde doğrulanamıyor. Alan adı denetimi ve sonradan yapılan HTML temizliği, yorumun aslına uygunluğunu sağlamıyor.

**Öneri:** Kaynak ve gömülü sayfa adreslerini doğrulanmış HTTPS'e geçirin, şifresiz yönlendirmeyi reddedin. Sağlayıcı bunu desteklemiyorsa kitap oluşturulmadan önce kullanıcıya kaynağın durumunu bildirin.

### 23. Orta — Kaynaktan Linux kurulumunda iki yükseltme sorunu var

**Yer:** `install.sh:223–240,393–398`, `src/cli.py:1041–1044`. rsync bulunmadığında kopyalama listesi docs dizinini almıyor, dolayısıyla kurulu uygulamada “manual” hata veriyor. Ayrıca yükseltme önce çalışan kaynakları değiştiriyor, sonra bağımlılıkları kuruyor. İndirme veya özet doğrulaması başarısız olursa yeni kod ile eksik/eski ortam birlikte kalabiliyor.

**Öneri:** İki kopyalama yolu aynı dağıtım listesini kullansın. Yeni sürüm ve ortamı ayrı dizinde kurup kılavuz, katalog ve açılış denemesinden sonra etkinleştirin. Yükseltmenin ortasında bağımlılık kurulumunu keserek geri dönüşü sınayın.

### 24. Orta — Windows yükseltmesi ve sürümün görünür hale gelmesi yarım kalabilir

**Yer:** `packaging/windows/kurulum.iss:50–51,61–63`, `packaging/windows/tefsir-defteri.spec:47–64`, `.github/workflows/windows-yayin.yml:123–135`. Yerinde yükseltme yeni dosyaları kopyalıyor. Yeni pakette bilerek dışlanan eski kütüphaneler kurulum dizininde kalabilir ve yazı tipi/PDF davranışı temiz kurulumdan farklı olabilir. Ayrı olarak, yeni GitHub sürümü görünür hale getirildikten sonra kurucu ve özeti yükleniyor. O sırada yükleme kesilirse kullanıcı eksik sürüm görür.

**Öneri:** Yalnız bilinen eski paket dosyalarını yükseltmede kaldırın ve önceki kurulum üstünde Arapça PDF üretin. Çevrimiçi sürümü önce taslakta oluşturun, her iki varlığı ve özeti doğruladıktan sonra yayımlayın.

### 25. Orta — Flatpak temiz kurulumunda gereken çalışma zamanı belgelenmemiş

**Yer:** `README.md:24–31`, `packaging/flatpak/io.github.vktx71.TefsirDefteri.yml:14–19`, `packaging/flatpak/depo_uret.sh:146–155`. Belgelenen adımlar yalnız uygulama deposunu ekliyor. Uygun KDE çalışma zamanı kurulu olmayan ve onu sağlayan bir depo etkinleştirilmemiş temiz sistemde bağımlılık çözülemeyebilir. İş akışının kendisi derleme için Flathub'ı kullanıyor.

**Öneri:** Gereken çalışma zamanı deposunu ve kullanıcı/sistem kurulum kapsamını belirtin. Boş kullanıcı profilinde yayıma aday depodan kurup ağsız örnek kitabı açın. Komut satırı ile masaüstü başlatıcısını ayrı deneyin.

### 26. Orta — Yayın otomasyonunun girdi ve araç güveni sıkılaştırılmalı

**Yer:** `.github/workflows/windows-yayin.yml:44`, `.github/workflows/flatpak-yayin.yml:65`, `packaging/flatpak/bagimlilik_uret.py:23–25,44–45,63–67`. Etiket iş akışında doğrudan kabuk metnine yerleştiriliyor. Özel karakter içeren bir ref veya elle verilen etiket betiğin yorumlanmasını değiştirebilir. Flatpak bağımlılık listesini yenileyen bakım aracı ise değişebilir bir dalın Python dosyasını indirip içerik özeti kontrol etmeden çalıştırıyor.

**Öneri:** Etiketi ortam değişkeniyle geçirin ve sürüm biçimini izin verilen karakterlerle sınırlandırın. Yazma yetkisini yayın adımına daraltın. Üreticiyi gözden geçirilmiş commit ve içerik özetine sabitleyin.

### 27. Orta — Komut satırı indirme başarısızlığında başarılı çıkış verebiliyor

**Yer:** `src/cli.py:224–251,702–707,1021–1036,1343–1349`. Ağ hataları ekrana yazılıyor fakat hata sayısı süreç çıkış koduna aktarılmıyor. İndirmeyi izleyip başarılı dönüşte dışa aktarmaya geçen betik eksik kitap üretebilir. Önbellek komutunda sayısal olmayan sure girdisi de doğrudan tam sayıya çevriliyor ve kullanıcıya hata dökümü gösterebiliyor.

**Öneri:** Ağ/işlem hatasına belgelenmiş başarısız çıkış kodu verin. Kaynakta metin bulunmamasını ayrı bildirin. Sure aralığını ortak ayrıştırıcıyla doğrulayın. Testlerde ekrandaki metinle birlikte süreç çıkış kodunu ölçün.

### 28. Düşük — Gizlilik açıklaması ve Flatpak içindeki lisans eksik

**Yer:** `README.md:72–78,144–148`, `src/core/updater.py:27–29,90–95`, `packaging/flatpak/io.github.vktx71.TefsirDefteri.yml:74,83–97`. Gizlilik bölümü yalnız tefsir kaynaklarına bağlanıldığını söylüyor. Windows güncelleme denetimi GitHub'a başvuruyor ve uygulama sürümünü istek başlığında taşıyor. Ayrıca depoda uygulamanın GPL lisansı mevcutken Flatpak manifesti pakete açıkça yalnız Amiri yazı tipinin lisansını yerleştiriyor.

**Öneri:** Gizlilik bölümünde güncelleme isteğinin hedefini, zamanını ve paylaşılan sürüm bilgisini açıklayın. Uygulamanın LICENSE dosyasını da Flatpak lisans dizinine kurup paketten okunabildiğini doğrulayın.

### 29. Orta — Yeni biçimdeki bir proje eski sürümle açılınca alan kaybedebilir

**Yer:** `src/core/project.py:211–229,335,544–546`, `src/gui/main_window.py:2155–2160`. Dosyadaki sürüm metni okunuyor, ancak desteklenen sürümle karşılaştırılmadan yalnız bilinen alanlar belleğe alınıyor. Daha yeni bir uygulamada kaydedilmiş proje eski uygulamada açılıp kapatıldığında otomatik kayıt, tanınmayan alanları ana dosyadan kaldırabilir.

**Öneri:** Desteklenmeyen yeni şemayı salt okunur açın veya kaydetmeden önce dönüştürülmüş ayrı kopya önerin. İleri sürüm örneğini açıp kapatmanın özgün dosyayı koruduğunu sınayın.

### 30. Orta — Tema değişince açık okuma sekmesinin renkleri güncellenmiyor

**Yer:** `src/gui/reader_panel.py:78–103,265–270,336–338`, `src/gui/main_window.py:660–665`. Tema, metin ilk gösterilirken içeriğe uygulanıyor. Açık sekmede tema tercihi değiştirilince panel yeni tercihi saklıyor. Aynı ayete tekrar gidildiğinde eski sekmeye geçilip çizim atlanıyor. Büyüteçle okuyan kullanıcı, yeni kontrast tercihini açık metinde göremeyebilir.

**Öneri:** Açık içeriğin renklerini odak, kaydırma konumu ve seçili metni koruyarak yeniden uygulayın. Açık ve koyu tema geçişini mevcut bir ayet üzerinde sınayın.

## Yapılan doğrulamalar ve kalan kabul testleri

İnceleme 20 Kasım 2026 tarihinde, çalışma ağacının `1fd1455` kaydı üzerinde yapıldı. Yerel `v0.13.3` etiketinden sonraki iki kaydın toplam farkı yalnızca ai-box içindeki çalışma notunda. Uygulama sürümü, README ve Python paket sürümü 0.13.3 ile uyumlu. Depoda GPL-3.0-only lisans metni ve Amiri için OFL metni var. Katalogda README ile uyumlu olarak 10 kaynak ve 118 tefsir tanımlı.

- Graft haritası üzerinden proje, önbellek, indirme, dışa aktarma, grafik arayüz ve komut satırı girişleri izlendi. Windows ve Linux kurulum betikleri, yayın iş akışları, lisanslar, kılavuz ve mevcut testler ayrıca okundu.
- Geçici çalışma kopyasında Python 3.11 ile tam test koşusunda **539 test geçti, 1 test atlandı**. Atlanan tek test Tahavi canlı ağ testi (`tests/test_tahavi_sayfa_tabanli.py:146`). Bu test daha sonra ağ seçeneği açılarak tek başına çalıştırıldı ve 17 saniyede geçti. Böylece 540 testin her biri en az bir koşuda başarılı oldu. Tek uyarı, WeasyPrint'in PDF kaynak okuyucu arayüzünün kullanımdan kaldırılmasına ilişkin. Kaynak derleme kontrolü, kurulum/paketleme kabuk betiklerinin sözdizimi ve Docker Compose yapılandırma denetimi geçti.
- Yerel kitaplık değişimi, çakışan proje kayıtları ve önbellekteki yabancı dosyanın silinmesi geçici verilerle doğrulandı. Tefsir taşıma, ayet etkinleştirme ve indirme göstergesinin odak davranışı gerçek Qt bileşenleriyle, ekransız oturumda sınandı. Wheel derlenip kaynak ağacının dışında açıldı ve katalog ile kılavuz girişleri çalıştırıldı.
- Gerçek Windows kurulumu/yükseltmesi, kurulu Flatpak, NVDA ve Orca sesli çıktısı bu oturumda sınanmadı. Linux konteynerinde Flatpak ve Docker soketi yoktu. Ağ kaynaklarının tamamının canlı içerik doğruluğu ve üretim yayın anahtarları da doğrulanmadı. Yayın öncesi son kullanıcı denemesinde klavyeyle proje açma, ayet okuma, indirme iptali, çıktı alma ve önceki kurulumu yükseltme aynı örnek proje üzerinde tamamlanmalı.
