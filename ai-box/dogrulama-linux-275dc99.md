# Tefsir Defteri KMP Linux doğrulaması

5 Aralık 2026 · `gelistirme` · `275dc9941907de179914ec60976ed3607500844b`

Dört Gradle test görevi yeniden çalıştırıldı. 971 test geçti, başarısız veya atlanan test yok. Komut satırı ve masaüstü paketleri üretildi. Android sürüm paketi yeniden paketlendi ve imzası doğrulandı. Uçtan uca denemelerde üç önemli, iki orta veya düşük öncelikli kusur görüldü.

## Önemli bulgular

### 1. Otomatik yok sayma, açıklama içeren ayeti dışa aktarmadan çıkarıyor

Yerel deneme tefsirinde Fâtiha 2'nin metni `Kandil kandil metni ve بِسْمِ عَرَبِيٌّ. Ayrıca bkz: 5.` idi. `crossref --json` bunu `redirect_only: true` olarak döndürdü. Fâtiha 5 deftere eklenince `crossref --ignore-redirect-only`, Fâtiha 2'yi bu tefsir için kalıcı yok sayma listesine yazdı. Ayetin açıklaması ilk HTML çıktısında vardı ve ikinci HTML çıktısından bütünüyle kayboldu. Gönderme öncesindeki açıklamanın korunması beklenir.

Yeniden üretmek için iki ayetli bir yerel kaynakta Fâtiha 2'ye yukarıdaki metni, Fâtiha 5'e normal bir tefsir metni verin. İki ayeti aynı deftere alın, `crossref --ignore-redirect-only --json` çalıştırın ve `export --format html` çıktısını inceleyin. Sınıflandırma, atıf çıkarıldıktan sonra kalan 60 harfe kadar olan metni tam yönlendirme sayabiliyor. [YonlendirmeTaramasi.kt](../kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/yonlendirme/YonlendirmeTaramasi.kt#L94)

### 2. Hedef ayetin tefsiri kaynakta yokken yönlendirme ayeti yok sayılıyor

Ayrı bir deftere Fâtiha 4 ve 6 eklendi. Aynı tefsirde Fâtiha 4 yalnızca `bkz: 6` içeriyordu ve Fâtiha 6'nın dosyası yoktu. Defter oluşturulurken Fâtiha 6 için «kaynakta yok» bildirildi. Buna rağmen `crossref --ignore-redirect-only --json` Fâtiha 4'ü `ignored` altında döndürdü ve yok sayma deftere kaydedildi. HTML'de Fâtiha 4 çıkarıldı, Fâtiha 6 için yalnızca «Bu bölümün içeriği indirilemedi ya da okunamadı» uyarısı kaldı. Aynı hedef deftere dahil edilmediğinde komut yönlendirmeyi atladı. [YonlendirmeUygulama.kt](../kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/yonlendirme/YonlendirmeUygulama.kt#L153)

### 3. Python'daki Türkçe tercihi ilk açılışta İngilizceye dönebiliyor

İngilizce sistem yerelinde Python `settings.json` dosyasına `"language": "tr"` yazıldı ve KMP ilk kez boş ayar dizininde açıldı. İlk pencerenin menüleri İngilizceydi ve KMP ayarına `INGILIZCE` kaydedildi. Python'da açıkça seçilmiş Türkçe arayüzün korunması beklenir. Aynı göçte diğer sınanan ayarlar ve iki eski defter alındı. [PythonGocu.kt](../kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/PythonGocu.kt#L92)

## Orta öncelikli bulgu

### 4. Okuma metninin sağ tık menüsünde tüm metin işlemleri eksik

Metin seçili değilken okuma metninin üstüne sağ tıklandığında yalnızca pasif «Copy» göründü. Boş okuma alanına sağ tıklanınca menü açılmadı. Beklenen «Tümünü seç» ve «Tümünü kopyala» işlemleri iki konumda da görünmedi. Yeniden açılışta da aynı sonuç alındı. Ayet ağacı ve sekme başlığının sağ tık menüleri açıldı. Ayet ağacından «Yeni sekmede aç» işlemi çalıştı. [OkumaPaneliGorunumu.kt](../kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/OkumaPaneliGorunumu.kt#L271)

## Düşük öncelikli bulgu

### 5. İngilizce önbellek taşıma penceresinde ters eğik çizgiler görünüyor

Önbellek klasörü taşıma onayında `Don\'t move` gibi ifadelerde ve `sources` etrafındaki tırnaklarda ters eğik çizgiler ekrana basıldı. Taşıma işlemi başarıyla tamamlandı. [strings_onemli.xml](../kmp/shared/src/commonMain/composeResources/values-en/strings_onemli.xml#L6)

## Gradle testleri

- `:shared:masaustuTest` · 508 geçti.
- `:shared:testAndroidHostTest` · 398 geçti.
- `:desktopApp:jvmTest` · 24 geçti.
- `:cli:test` · 41 geçti.

Güncel sayılar her görevin yeniden yazdığı JUnit XML raporlarından alındı. Gradle 9.9.3 ve OpenJDK 21.0.12.1 kullanıldı. Çevrimdışı hazırlık denemesinde eksik bağımlılıklar vardı. Bağımlılıklar ağdan alınarak asıl çalıştırma başarıyla tamamlandı.

## Kotlin komut satırı

- `:cli:installDist` ile üretilen başlatıcı, geçici veri kökünde çalıştırıldı. Yerel kaynak kaydı, iki tefsirli defter oluşturma, defter bilgisi, kayıtlı ve eksik yönlendirmelerin JSON taraması ve eksik hedefleri ekleme denendi. Gerçek bir tam yönlendirme yalnızca atfı veren tefsirde yok sayıldı. Diğer tefsirin aynı ayeti duruyordu. Yanlış yok saymalar ilk iki bulguda yer alıyor.
- Boş önbellekle Quran.com'dan dört ayet başarıyla indirildi. Tekrar indirme dört kaydı da önbellekten okudu. Sure bazlı toplu indirme iki var olan kaydı kullandı ve iki yeni kayıt indirdi.
- Önbellek hizalama denetimi dört gerçek Quran.com kaydından bilerek bozulan birini kaynak metne döndürdü. Altafsir temizleyicisi 45 kilobaytlık geçersiz deneme dosyasını «tefsir yok» işaretine çevirdi, sağlam dosyayı korudu. Genel temizlikten sonra önbellek sayacı sıfır gösterdi.
- EPUB arşivi okunabildi. Arşivde 17 XML dosyası ayrıştırıldı ve 12 içindekiler bağlantısının hedefi doğrulandı. HTML çıktısında örnek metin korundu. Ardışık aynı içeriğin varsayılan birleştirmesiyle 12 bölüm, `--no-merge` ile 13 bölüm çıktı.
- Açık, koyu ve iki temalı PDF komutları beklenen dosyaları üretti. Tekli ve ikili üretimlerde sayfalar beyaz veya koyu arka planla işlendi. Dört PDF'nin her biri dört sayfa içeriyordu ve 14 yer iminin tamamı geçerli bir sayfaya gidiyordu. `--no-toc` ile üç sayfa çıktı, içindekiler sayfası ve onun yer imi kaldırıldı, bölüm yer imleri korundu.

## Linux masaüstü

- `:desktopApp:createDistributable` ile üretilen başlatıcı, geçici XDG dizinleriyle Xvfb ve Openbox üzerinde çalıştırıldı. Python sürümünün kendisiyle oluşturulan iki eski defter listelendi. Bunlardan biri varsayılan defter kökündeydi, diğeri dış defterdi. Yerel kaynak kaydı, açık uygulama teması, koyu PDF tercihi, sabit tefsir, kapalı güncelleme denetimi ve eski klasör yolları göç etti. Sonraki açılışta değiştirilen eski Python ayarları KMP ayarlarının üzerine yazılmadı.
- Ayarlar ekranında defter klasörü klasör seçiciden, önbellek yolu elle yazılarak değiştirildi. Taşıma sonrası eski kökteki defter yeni yerden açıldı ve dış defter eski konumunda kaldı. Dört önbellek dosyasının tamamı yeni kökte aynı SHA-256 değerlerine sahipti. Eski `sources` dizini kaldırıldı ve yanındaki deneme dosyası korundu. Her iki yol yeniden açılışta kaldı.
- Açık defterde F11 pencereyi 1250 × 820 boyutundan 1440 × 960 tam ekrana taşıdı. Menü ve ayet ağacı gizlendi. İkinci F11 önceki konum ve boyutu geri getirdi. Tek başına Alt ve İngilizce arayüzde Alt+F, Dosya menüsünü açtı.
- Ctrl+T ile ikinci panel açıldı. Ayet ağacının sağ tık menüsünden ikinci panele yeni sekme eklendi. Ctrl+Tab etkin sekmeyi değiştirdi. İki panel ve üç sekme yeniden açılışta geri geldi.
- Okuma panelindeki Ctrl+F, `kandil` için büyük ve küçük harfli iki eşleşme buldu. F3 ikinci eşleşmeye geçti. Karışık Türkçe ve Arapça metinde Arapça ibareler ile parantezli Latin çeviriyazıları birlikte görüldü.

## Android sürüm paketi

`:androidApp:packageRelease` ve `:androidApp:assembleRelease` görevleri yeniden çalıştırıldı. APK için `apksigner verify --verbose --print-certs` sıfır çıkış kodu verdi. Tek imzalayıcı ve v2 imzası doğrulandı. `zipalign -c -P 16 4` denetimi de geçti.

- Paket ve sürüm · `com.vktx71.tefsirdefteri` · `0.17.1` · sürüm kodu `1701`.
- APK · `kmp/androidApp/build/outputs/apk/release/androidApp-release.apk` · 3.859.401 bayt.
- APK SHA-256 · `3de0ca87e6fa20c7b476afa78c93e3720c69074e15e249fd809188bc8227d214`.

Android doğrulaması Linux üzerindeki birim testlerini, sürüm paketlemesini ve imzayı kapsadı. Cihazda kurulum ve çalıştırma bu denemenin kapsamında değildi. Kaynak kodu düzenlenmedi. Geçici defterler, kaynak verileri, dışa aktarmalar, ekran görüntüleri ve yalıtılmış ayarlar temizlendi. Gradle'ın istenen paket çıktıları kendi derleme dizinlerinde bırakıldı.
