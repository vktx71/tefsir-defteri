# Düzeltme raporu: eksik-listesi-carbon.md, Bölüm 1–3 Önemli maddeler

5 Aralık 2026 · Taban commit `42dfe73`, dal `gelistirme` · Commit atılmadı.

Yeni arayüz metinleri Türkçe, İngilizce ve Arapça dosyalara eklendi. Çoğu yeni dosyada: `composeResources/values{,-en,-ar}/strings_onemli.xml`; değişen eski metinler kendi dosyalarında (`strings_ayarlar.xml`, `strings_masaustu.xml`).

## Bölüm 1

## Madde 2: Kaynak başına yönlendirme arama kelimeleri
`UygulamaAyarlari.yonlendirmeKelimeleri` alanı ve `yonlendirmeKelimesiAyarla` eklendi. Katalog varsayılanına eşit değer kaydı siler, böylece katalog güncellenince yeni varsayılan izlenir (Python davranışı). Ayarlar'da kaynak başına alan var (`AyarlarSekmesi.kt`, `UygulamaYonlendirmeKelimeleri`). Tarama (`DefterModeli`) ve CLI `crossref` komutu bu ayarı kullanır. Test: `OnemliAyarTest`.

## Madde 3: Varsayılan PDF teması seçimi
Ayarlar ekranında PDF teması, varsayılan biçim PDF olmasa da her zaman görünür (`DisaAktarmaSecenekleri.kt`, `pdfTemaHepGorunur`).

## Madde 5: Önbellek klasörünü değiştirirken seçenekler
Klasör değiştirirken üç seçenek sunuluyor: taşı, eskisini sil, eskisi kalsın. Taşıma ve silme yalnız `sources/` alt klasörüne dokunur. Taşıma metni konuya göre yazılır (defter, önbellek, yerel kaynak). Klasör satırına elle yol girişi eklendi (`UygulamaKapsayici.klasoruDegistir(..., eskiyiSil)`, `AyarlarSekmesi.kt`).

## Madde 6: Android'de hafıza kartına taşıma
Depolama yeri değişince önbellek ve yerel kaynak kopyaları da kart üzerindeki `onbellek` ve `yerel-kaynaklar` klasörlerine taşınıyor. Taşımadan önce süren indirmeler durdurulur. Her taşımanın kendi `DefterTasiyici` günlüğü var, yarıda kalırsa tamamlanır. Yerel kaynak kayıtları `YerelKaynaklar.kokuDegistir` ile yeni köke bağlanır. Test: `OnemliAyarTest.yerelKaynakKokuDegisir`.

## Madde 7: Masaüstü varsayılan konumlar
Önbellek varsayılanı `Belgeler/Tefsir Defteri Kaynaklar`, defter varsayılanı `Belgeler/Tefsir Defteri` oldu. Belgeler klasörü şu sırayla bulunur: `XDG_DOCUMENTS_DIR`, Windows kayıt defteri (`Shell Folders\Personal`), `user-dirs.dirs`, sonra `Belgeler` ya da `Documents`. Klasöre yazılamazsa eski gizli klasöre düşülür. Eski yerde içerik varsa o yer korunur (`MasaustuKlasorleri.bul`, `belgelerKlasoru`). Test: `MasaustuKlasorTest`.

## Madde 8: Python'dan ayar göçü
Yeni dosya `uygulama/PythonGocu.kt`. Göç yalnız KMP ayar dosyası yokken bir kez çalışır ve şunları alır: tema, dil (yalnız en/ar), güncelleme denetimi, PDF teması, önbellek klasörü, proje klasörü (içinde defter varsa), sabit tefsirler, yönlendirme kelimeleri, pencere konumu, son projeler (dış defter olarak) ve yerel kaynak kayıtları. Masaüstü açılışında ve CLI'da çalışır; `TEFSIR_DEFTERI_KOK` verilmişse çalışmaz. Test: `OnemliAyarTest`.

## Madde 9: Sistem dili ve Türkçe sızıntılar
İlk açılışta dil sistemden algılanır (`DilEslesmesi.ilkAcilisDili`) ve ayar dosyası hemen yazılır. Sistem dili masaüstünde `LANGUAGE` ve JVM yerel ayarından, Android 8–12'de `Resources.getSystem()` üzerinden okunur. Çekirdek hata iletileri CLI için Türkçe kalır; arayüzde ise `ui/YerelMetinler.kt` kalıp tablosuyla üç dile çevrilerek gösterilir (47 `hc_*` şablonu). Dosya seçici başlıkları ve sure adları da arayüz dilinde: `Sureler` İngilizce ve Arapça ad tablosu tutar ve bu adlarla arama yapılabilir. Test: `OnemliAyarTest`.

## Madde 11: Hata yakalayıcı ve hata günlüğü
Yeni dosya `uygulama/HataGunlugu.kt`: kayıtları `hata-gunlugu.txt` dosyasına ekler, dosya 512 KB'ı aşınca sıfırlanır. Masaüstünde `HataYakalayici.kt` işlenmeyen istisnaları ve pencere bileşim hatalarını günlüğe yazar ve kullanıcıya bildirir. Android'de çökme günlüğe yazılır, sonraki açılışta günlük yolu kısa bir bildirimle (Toast) gösterilir. Test: `OnemliAyarTest`.

## Madde 12: .tdp ilişkilendirmesi, başlangıç argümanı, çift hazırla
Masaüstü paketine `.tdp` dosya ilişkilendirmesi eklendi (`fileAssociation`). Android'de `ACTION_VIEW` intent filtreleri eklendi: gelen dosya en çok 8 MB okunur, `DefterDeposu.iceAktar` ile defter klasörüne alınır ve açılır. Başlangıç argümanı sonucu üç durumda ele alınır: dosya yoksa uyarı, klasörde birden çok `.tdp` varsa seçim sorusu (`BaslangicDefteri`). Yinelenen `hazirla()` çağrısı kaldırıldı. Test: `OnemliMasaustuTest`, `OnemliAyarTest`.

## Bölüm 2

## Madde 13: Kaydet (Ctrl+S) ve ad/açıklama taslağı
Defter adı ve açıklaması model taslağında tutulur. Ctrl+S, Dosya > Kaydet, ekrandan çıkış ve pencere kapanışı taslağı yazar; ad boşsa kaydetmez ve bunu bildirir (`DefterModeli.bilgiTaslaginiKaydet`, `DefterOturumu.kaydet`).

## Madde 15: Düzenle menüsü ve ağaç hızlı ekleme
Masaüstüne Düzenle menüsü eklendi (Ayet ekle, Tefsir ekle, Defter bilgisi). Ağaç başlığında ekleme düğmeleri var. Ekleme pencereleri okuma ekranından da açılır (`DefterOrtakPencereleri`). Ayetler bu pencereden çıkarılmaz, çıkarma Defter sekmesinde ve ağaç menüsünde kaldı.

## Madde 16: Alt erişim tuşları
Alt tek başına menü çubuğunu açar ya da kapatır. Alt+harf ilgili menüyü açar; aynı harfi taşıyan menüler arasında (Türkçede Dosya ve Düzenle) art arda basış sıradakine geçer. Açık menüde Sol ve Sağ oklar yan menüye geçer, sağdan sola düzende yön çevrilir. Harf menü başlığında altı çizili görünür. Arapça arayüzde erişim harfleri Latin harfidir (F, E, V, T, H), çünkü klavye kısayolu Latin tuşla gelir. Test: `OnemliMasaustuTest`.

## Madde 17: Tam ekran okuma modu
F11 ya da Görünüm menüsü okuma modunu açar: ağaç, üst ve alt çubuklar, uyarı şeridi ve menü gizlenir, pencere tam ekran olur. Esc ya da F11 çıkar. Android'de okuma çubuğunda tam ekran düğmesi var; çıkış için küçük bir düğme ve geri tuşu kullanılır. Android'de yalnız uygulamanın kendi çubukları gizlenir, sistem çubukları yerinde kalır.

## Madde 20: Karşılama kartları
Kartlara kapak küçük resmi, son açılma saati, sağ tık ve Menu/Shift+F10 bağlam menüsü, biçim seçerek hızlı dışa aktarma ve "Listeden kaldır" eklendi. Liste son açılana göre sıralanır (`defterSiralamasi`). Python'daki "Listeden kaldır" dosyaya dokunmadan gizleme olarak uygulandı (`gizlenenDefterler`); defter yeniden açılınca listeye döner, "Gizlenenleri göster" düğmesi de hepsini geri getirir. Otomatik kapakta küçük resim şablon ve başlıktan oluşur, tam kapak çizilmez. Test: `OnemliAyarTest`.

## Madde 21: Sihirbazda konum, gruplama, kapak ve karakter sınırı
Sihirbazın ilk adımına şunlar eklendi: özel defter klasörü seçimi, gruplama seçimi, kapak seçeneği (otomatik, elle seçilen görsel, kapaksız) ve kapak önizlemesi. Ad ve açıklama alanlarında yazarken sayaç görünür ve sınırda kesilir.

## Madde 22: Sabitlenen tefsirler ve sıralama
Sabitlenen tefsirler sihirbazda ve Hızlı Belge'de seçili gelir. Seçicide sabitlenenler başta durur, kalanlar kaynağa göre gruplanır. "Seçim sırası" bölümünde Yukarı ve Aşağı düğmeleri ile ekran okuyucu eylemleri var. Peştuca dil adı eklendi. Test: `OnemliAyarTest`.

## Madde 26: Otomatik indirme ve büyük indirme onayı
Defter açılınca, ayet ya da tefsir eklenince ve sihirbaz bitince eksikler kendiliğinden indirilir; 2000'i aşan iş için önce onay sorulur (`DefterModeli.otomatikIndir`). Hepsi önbellekteyse indirme şeridi açılmaz. İndirme sürerken gelen yeni istek sıraya girer ve süren iş biter bitmez başlar. Python'daki canlı kuyruğa ekleme bu yüzden "hemen ardından gelen ikinci çalıştırma" olarak uygulandı; kullanıcı tarafında fark yok.

## Bölüm 3

## Madde 31: Sıralı liste, iç içe girinti, alıntı
`OkumaBicimleyici` liste öğesine işaret verir: `ol` öğelerinde `start`, `type` (1, a, A, i, I) ve `value` desteklenir, `ul` öğelerinde düzeye göre •, ◦, ▪ kullanılır. İç içe liste ve alıntıların her düzeyi bir girinti alır. `p` içeren `li` ve `blockquote` blokları artık sıfırlanmıyor. Test: `OnemliOkumaTest`.

## Madde 32: Görsel, sup/sub, dipnot bağlantısı, çizgi
Gömülü `data:image` görselleri 8 MB'a kadar çizilir; `alt` metni ekran okuyucuya verilir, görsel çözülemezse alt metin yazılır. `sup` ve `sub` küçük yazı ve kaydırılmış taban çizgisiyle gösterilir. Sayfa içi `#dipnot` bağlantısına tıklanınca hedef bloğa kaydırılır. `hr` yatay çizgi olarak çizilir. Test: `OnemliOkumaTest`.

## Madde 35: Tümünü seç, tümünü kopyala, koyu sağ tık menüsü
Masaüstünde Ctrl+A bölümün tamamını seçili gösterir; ardından Ctrl+C, ekran dışındaki paragraflar dahil bütün metni panoya kopyalar. Sağ tık menüsünde seçim olmasa da "Tümünü seç" ve "Tümünü kopyala" var. Sağ tık menüsü koyu temada koyu açılır (`LocalContextMenuRepresentation`). Android okuma çubuğuna "Tümünü kopyala" düğmesi eklendi.

## Madde 36: Sayfa içi arama
Uzun paragrafta eşleşme alt satırlardaysa liste paragrafın içine de kaydırılır (`MetinArayici.icKaydirma`, metin yerleşimi). Çeviriyazı parçaları aramada atlanır ve boşluklar tek boşluğa iner, böylece "بسم الله" gibi çok kelimeli ibareler bulunur. Şapkalı ünlüler ve ı/İ eşitlenir. F3 ve Shift+F3 her yerden çalışır; arama kapalıysa açar. Arama çubuğu ortak modüle taşındı ve Android okuma paneline de eklendi (`MetinAramaCubugu.kt`). Test: `OnemliOkumaTest`.

## Madde 37: Kaynakta olmayan ayetler
Önbellekte "kaynakta bulunamadı" işareti olan bölümler ağaçta " [mevcut değil]" ekiyle ve gri görünür. Ekran okuyucu durumu "Bu kaynakta mevcut değil" olarak okur (`BolumIndirmeDurumu.BULUNAMADI`, `DefterModeli.bulunamayanAnahtarlar`).

## Madde 38: Mezhep ve kaynak adı
Ağaçtaki tefsir düğümleri ile Android ve masaüstü panel başlıkları "Ad (itikad, amel) (Kaynak)" biçiminde gösterilir; Ehl-i Sünnet dışı uyarısı da bu adda yer alır (`tefsirTamAdiSaglayici`). Sekme etiketleri dar kalsın diye kısa adla bırakıldı. Peştuca dil etiketi Madde 22'de eklendi. Test: `OnemliOkumaTest`.

## Madde 40: Açık dal anahtarları
Açık dallar Python'daki anahtarlarla kaydedilir: `tafsir|<id>`, `surah|<id>|<sure>`, `surah|<sure>`, `ayah|<sure>|<ayet>`. Önceki KMP biçimindeki anahtarlar açılışta bu biçime çevrilir. Saklı dal yoksa her iki gruplamada da ilk dal açık gelir (`DefterAgaci.ilkAcikDugumler`). Test: `OnemliOkumaTest`; eski anahtar kullanan testler yeni biçime göre güncellendi.

## Madde 41: Etkin sekmede açma, otomatik indirme, yok sayılanları gizleme
Ağaçta normal tıklama, etkin sekmenin içeriğini değiştirir; bölüm zaten açıksa ona geçilir. Yeni sekme ve yeni panel menüden açılır (`AcmaYeri`, `PanelDuzeni.etkinSekmedeAc`). İndirilmemiş yaprak açılınca kendiliğinden iner. "Bölümü indir" düğmesi indirme sürerken de görünür ve bölümü sıraya alır. Yok sayılan bölümler ağaçta varsayılan olarak gizlidir, ağaç başlığındaki göz düğmesiyle gösterilir; Alt+Sol ve Alt+Sağ gezintisi bunları atlar. Geniş Android ekranında yaprak menüsünde "Yeni panelde aç" var; bölümü sağ panelde açar. Test: `OnemliOkumaTest`; `CokluPanelArayuzTest` yeni tıklama davranışına göre güncellendi.

## Madde 42: Bölücüler ve sekme taşıma
Masaüstünde ağaç ile okuma alanı arasında ve paneller arasında sürüklenebilir bölücüler var (`Bolucu.kt`). Bölücüler klavyeyle (odakta ok tuşları) ve ekran okuyucu "Genişlet / Daralt" eylemleriyle de kullanılır. Genişlikler oturum boyunca korunur. Sekme fareyle yana sürüklenerek sıralanır; sekme menüsünde ve ekran okuyucu eylemlerinde "sola/sağa taşı" ile "önceki/sonraki panele taşı" var (`PanelDuzeni.sekmeyiKaydir`, `sekmeyiPaneleTasi`). Test: `OnemliOkumaTest`.
Farklı kalanlar: Ağaçtan panele sürükle-bırak yapılmadı. Yerine yaprak menüsünde "Yeni panelde aç" ve "Yeni sekmede aç" eylemleri var; bunlar klavye ve ekran okuyucuyla da çalışır. Android'de yan yana en çok iki panel kaldı; telefon ve tablet genişliğinde üçüncü panel okunaksız olur.

## Testler ve derlemeler
`:shared:masaustuTest` 481, `:shared:testAndroidHostTest` 387, `:desktopApp:jvmTest` 24, `:cli:test` 36 test; hata ve atlanan yok. Ortak testler `--rerun-tasks` ile üç kez art arda temiz geçti.

Yeni test dosyaları: `OnemliOkumaTest`, `OnemliAyarTest` (commonTest), `MasaustuKlasorTest` (masaustuTest), `OnemliMasaustuTest` (desktopApp).

Derlemeler sorunsuz: `:desktopApp:compileKotlinJvm`, `:cli:installDist` (`tefsir-defteri --version` 0.17.1) ve `:androidApp:assembleRelease`. `apksigner verify` sonucu "Verifies", v2 imzası doğrulandı. APK `versionCode 1701`, `versionName 0.17.1`.

Test sırasında bulunup düzeltilenler:
- Aynı metin anahtarı (`agac_yeni_sekmede_ac`) iki dosyada tanımlanmıştı; masaüstü arayüz testlerini çalışma anında düşürüyordu. Yenisi silindi ve üç dilde yinelenen anahtar kalmadığı denetlendi.
- İlk açılış ayar kaydı arka planda yazılıyordu; testlerde dosya işlemleriyle yarışıp ara sıra hata veriyordu. Artık kapsayıcı kurulurken, başka iş başlamadan yazılıyor.
- "fat" aramasına İngilizce takısız adlar karışıyordu. Takısız ad ("Baqarah") artık yalnız tam eşleşmede kullanılıyor.
- Uygulama modülü kaynak sınıfına erişemediği için Android bildirim metinleri ortak `BildirimMetinleri` nesnesine taşındı.
- Yeni dil algılaması yüzünden arayüz testi İngilizce açılıyordu; test artık Türkçe ayar dosyasıyla başlıyor.

Not edilecekler:
- Yeni davranışlar yalnız birim testlerle ve masaüstü arayüz testleriyle denendi, elle denenmedi. Elle denenmeyenler: sürükleme, sağ tık menüsü, F11, Alt menüleri, Windows kayıt defteri okuması, Android dosya ilişkilendirmesi ve tam ekran.
- Android'de Ctrl+A ile tümünü seçme yok; yerine "Tümünü kopyala" düğmesi konuldu.
