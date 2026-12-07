# Tefsir Defteri KMP — Linux yayın öncesi son denetimi

**Yayın kararı: bekletilsin.** Ayarlar'daki klasör taşıma işlemi, hedefin yanında önceden bulunan bir dizini sahiplik kontrolü yapmadan silebiliyor. Normal taşıma denemesinde defterler ve önbellek eksiksiz taşındı. İki durumun farkı, hedefte önceden hangi dosyaların bulunduğu.

Denetlenen kayıt `gelistirme`, `4c77a6c8437ea748faef4d6bc9ce97edc4f82ff4`. Linux x86-64, OpenJDK 21.0.12.1. Kaynak satırları bu kayda aittir. Çalıştırma için geçici defter, ayar, önbellek ve sanal X11 ekranı kullanıldı.

## Kritik

**Klasör taşıma sırasında kullanıcı verisi silinebilir — kod incelemesi.** Taşıyıcı hedefin üst dizininde sabit adlı `.tefsir-defteri-tasima` dizinini seçiyor. Bu ad zaten varsa içeriğini özyinelemeli siliyor. Silme, yeni işlem günlüğünün yazılmasından önce gerçekleşiyor. Mevcut dizinin bu taşıma tarafından oluşturulduğuna ilişkin bir kayıt aranmıyor. Bu nedenle geri alma, o dizinin ilk içeriğini kurtaramaz. Defter ve önbellek taşıma aynı yolu kullanıyor. Çakışmada işlemi durdurmak veya yalnız o işleme ait ve yeni oluşturulmuş bir dizini temizlemek gerekir. Kanıt: `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/DefterTasiyici.kt:89`, `:115–121`, `UygulamaKapsayici.kt:569–584`. Veri kaybı sınıflandırması kaynak koduna dayanır.

## Önemli

**Beydavi Tefsiri, Fâtiha 1 indirilemiyor — gerçek ağ isteği ve kaynak sayfası.** `001-001` için komut “içerik ayıklanamadı” ile 2 döndürdü. Aynı katalog adresi HTTP 200 ve 35.738 bayt verdi. Sayfada doğru “001 / 001” başlığı ve Türkçe tefsir gövdesi var. Tek iframe, 1×1 boyutunda ve “Bislam” adında. Kod herhangi bir iframe görünce doğrudan gövde yolunu kapatıyor, ardından yalnız “SolTefsir” adlı çerçeveyi arıyor. Böylece kaynakta bulunan içerik kitaba alınamıyor. Geçerli gövdeyi yan çerçeveden ayıran bir kaynak örneği regresyon testine eklenmeli. Kanıt: `kmp/shared/src/commonMain/composeResources/files/katalog/kaynaklar.json:5–8`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/kaynak/TefsirIndirici.kt:303–305`, `:317–330`, `:344–348`.

**İki etkin internet kaynağında içerik bütünlüğü güvence altında değil — katalog ve kod incelemesi.** 001 ve 002 numaralı kaynakların başlangıç adresleri düz HTTP. Okuyucunun indirdiği, önbelleğe aldığı ve kitaba aktardığı tefsir için bu bağlantı sunucu kimliğini doğrulamıyor. Alan adı ve bağlantı hedefi kontrolleri mevcut. İlk isteğin şifrelenmesi ayrıca gerekli. HTTPS uçları kaynak bazında doğrulanmalı. Kanıt: `kmp/shared/src/commonMain/composeResources/files/katalog/kaynaklar.json:5` ve `:23`, `kmp/shared/src/masaustuMain/kotlin/com/vktx71/tefsirdefteri/kaynak/Ag.masaustu.kt:39–48`.

## Orta

**Flatpak kurulumunda eski Python ayarlarının otomatik bulunması eksik — kod ve manifest incelemesi.** Linux göçü yalnız geçerli `XDG_CONFIG_HOME/tefsir-defteri` konumuna bakıyor. Yeni Flatpak kimliğinin özel ayar alanı, yerel Python kurulumunun veya eski Flatpak kimliğinin ayarlarını içermiyor. Manifest Belgeler, İndirilenler ve Resimler erişimi veriyor. Bu durumda defter dosyaları Belgeler'de görünse bile önceki tema, sabit tefsir listesi ve kaynak kayıtları otomatik alınamayabilir. Eski ayar klasörünü kullanıcı seçimiyle içeri alma yolu bu geçişi kapsar. Kanıt: `kmp/shared/src/masaustuMain/kotlin/com/vktx71/tefsirdefteri/uygulama/MasaustuPlatformHizmetleri.kt:182–197`, `kmp/packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.yml:13–35`, `kmp/packaging/flatpak/tefsir-defteri-kmp.sh:5–9`. Yerel Linux göçünün gerçek sonucu aşağıda.

**Kısmi Python göçü tamamlanmış sayılabiliyor — kod incelemesi.** Yerel kaynak kayıtlarını kopyalama hatası sessizce `false` sonucuna dönüşüyor. Ardından ana ayarlar yazılıyor. Sonraki açılışta ana ayar dosyasının varlığı göçü tamamen atlatıyor. Eski dosyalar yerinde kalıyor, ancak alınamayan kaynak kayıtları için bir yeniden deneme yolu yok. Kanıt: `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/PythonGocu.kt:74–79`, `:125–137`.

## Küçük

**Paket başlatıcısı başarılı işlemde sonlanma hatası yazıyor — gerçek yayın dağıtımı.** Temiz dağıtımda `--cli --version` sürüm olarak 0.17.1 ve çıkış kodu 0 verdi. Standart hata akışına “pure virtual method called” ve “terminate called without an active exception” yazdı. Yalıtılmış ortamda iki tekrarda da aynı sonuç alındı. Aynı satırlar grafik penceresi açılırken ve üç sayfalık PDF başarıyla üretilirken de çıktı. Ayrı `:cli:installDist` başlatıcısında bu iki satır görülmedi. Mesajın yerel başlatıcıdaki veya çalışma ortamındaki kesin kaynağı belirlenmedi. Paket yapılandırması: `kmp/desktopApp/build.gradle.kts:58–71`, `:80–83`. Flatpak aynı programı çağırıyor: `kmp/packaging/flatpak/tefsir-defteri-kmp.sh:25`.

**Komut kılavuzu yerel kaynak için bağımsız kopya vaat ediyor.** Geçici kaynak klasörünü eklediğimde gerçek komut “yerinde bağlandı” yazdı ve özgün yol kaydedildi. Kullanıcı kılavuza güvenerek özgün klasörü kaldırırsa kaynağa erişim kesilir. Klasör bağlama ile arşivden içeri alma ayrı açıklanmalı. Kanıt: `kmp/cli/src/main/resources/kilavuz.md:94–96`, `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:479`.

**Flatpak belgesi önbellek konumunu kesin ifade ediyor.** Belge önbelleğin özel uygulama alanında olduğunu söylüyor. Kod, dolu bir eski önbellek yoksa önce yazılabilir Belgeler altını seçiyor. Başlatıcı yalnız defter kökünü değiştiriyor. Gerçek Linux denemesinde önbellek dokuz dosyayla “Belgeler/Tefsir Defteri Kaynaklar” altında oluştu. Flatpak'ta seçim Belgeler erişimine ve yazılabilirliğe bağlı. Kanıt: `kmp/packaging/flatpak/README.md:42–48`, `kmp/packaging/flatpak/tefsir-defteri-kmp.sh:13–24`, `kmp/shared/src/masaustuMain/kotlin/com/vktx71/tefsirdefteri/uygulama/MasaustuPlatformHizmetleri.kt:89–96`.

## Etkileşimli Linux masaüstü denemesi

Xvfb ve Openbox altında 1400×900 ekranda, ayrı bir kullanıcı profiliyle gerçek uygulamaya klavye ve fare girdisi gönderildi. Bu turda çalışma alanında bulunan masaüstü uygulama JAR'ı ve hazır çalışma zamanı kullanıldı. Eski test raporları bu denetimin çalıştırma sonucu olarak sayılmadı.

- **Menü ve tam ekran.** Alt+D, Dosya menüsünü açtı. Ayarlar'dan koyudan açığa geçince üst şeritte aynı pikselin RGB değeri (34,31,26) → (244,237,228) oldu. F11 ile pencere (0,0) konumunda 1400×900 oldu. İki karşı köşede (56,75,66) ve (21,19,14) ölçüldü. İkinci F11 pencereyi 1260×810'a getirdi. Ölçüm X11 ve tek ekran ölçeği içindir. Kaynak: `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/Ana.kt:245–264`, `PencereGorunumu.kt:57–66`.
- **Okuma ve gezinme.** Ağaçtan Fâtiha 2 açıldı. Panel içindeyken Ctrl+F ile “korun” için 1/1 eşleşme görüldü. Ctrl+Shift+F odağı ağaç aramasına aldı. Metinde sağ tık “Tümünü seç” ve “Tümünü kopyala” seçeneklerini açtı. Ctrl+T ikinci paneli ekledi. Kapatınca taşınmış defterin `ui_state` alanında iki panel, ilk panelde Fâtiha 2 sekmesi ve etkin panel indeksi 1 okundu. Kaynak: `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/Kisayollar.kt:47–54`, `OkumaPaneliGorunumu.kt:262–288`. Aynı panelde birden fazla sekme için otomatik arayüz senaryosu: `kmp/desktopApp/src/test/kotlin/com/vktx71/tefsirdefteri/masaustu/CokluPanelArayuzTest.kt:104`.
- **Defter ve önbellek taşıma.** Ayarlar'daki elle yol alanı ve Taşı onayı kullanıldı. Defter hedefindeki 14 dosya ve önbellek hedefindeki 9 dosya taşıma öncesi SHA-256 listesiyle eşleşti. Eski önbelleğin `sources` dizini kaldırıldı, yanındaki bağımsız kontrol dosyası korundu. Ayarlarda iki yeni yol da kalıcıydı. Komut satırı yeni önbelleği kullandı. Kaynak: `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/giris/AyarlarSekmesi.kt:328–335`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/UygulamaKapsayici.kt:563–586`.
- **Arapça ve çeviriyazı.** Türkçe bölümün HTML çıktısında “السلام” sözcüğünü “(elif, lam, sin, lam, elif, mim)” izledi. Harekeli ve harekesiz metin farklı kurallarla çevriliyor. Okuma biçimleyicisi yön hesabından çeviriyazıyı çıkarıyor. Bu son davranışın testleri `kmp/shared/src/commonTest/kotlin/com/vktx71/tefsirdefteri/okuma/OkumaBicimleyiciTest.kt:19–27` ve `OkumaTabloZeminYonTest.kt:85`. Gerçek Orca oturumu veya fiziksel ekranla optik okuma değerlendirmesi yapılmadı.
- **Python'dan göç.** Boş KMP ayar alanı ile geçici Python `settings.json` verildi. Komut satırından ilk açılışta açık tema, Arapça arayüz dili, kapalı güncelleme denetimi ve sabit 006-001 tefsiri yeni ayarda görüldü. Özgün ayar dosyası yerindeydi. Masaüstüyle ortak göç girişi: `kmp/shared/src/masaustuMain/kotlin/com/vktx71/tefsirdefteri/uygulama/MasaustuPlatformHizmetleri.kt:182–197`.

## Flatpak denetimi

`flatpak-builder --show-manifest` manifesti çözdü. Kaynak yolları mevcut çalışma alanındaki dağıtım ve simgeye ulaştı. İki XML dosyası `xmllint --noout`, iki kabuk betiği `sh -n` denetiminden geçti. Manifest X11, paylaşımlı IPC, DRI, ağ ve erişilebilirlik veri yolunu açıyor. Belgeler'in tamamı yazılabilir, İndirilenler ve Resimler salt okunur. Swing seçicisinin bu erişimlere dayanması `kmp/packaging/flatpak/README.md:50–64` içinde belgelenmiş. Paket yerel dizinden alınıyor ve manifest tek başına belirli bir derleme özetine bağlı değil. Yerel kurucu önce dağıtımı yeniden üretiyor. Kanıt: `kmp/packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.yml:19–35`, `:42–64`, `kmp/packaging/flatpak/kur.sh:22–35`.

Flatpak içinde çalıştırma doğrulanamadı. Bu kapsayıcıda hem `unshare -Ur true` hem Bubblewrap'ın en küçük çalıştırması ad alanı oluşturma izninde durdu. Manifestin okunabilmesi, paket kurulumunun, dosya seçicisinin veya Orca erişiminin çalıştığını kanıtlamıyor.

## Temiz derleme ve test sayıları

Hedef kaydın Git arşivinden ayrı dizinde Gradle 9.9.3 ile dört test görevi ve `:cli:installDist` birlikte çalıştırıldı. Sonuç `BUILD SUCCESSFUL`, 51 yürütülebilir görevin 51'i çalıştı. Yeni JUnit XML dosyalarındaki toplamlar:

- `:shared:masaustuTest` — 84 test sınıfında 521 test geçti.
- `:desktopApp:jvmTest` — 6 test sınıfında 30 test geçti. Gerçek Compose testinde üç panel, aynı panelde iki sekme, ağaçtan seçim ve düzenin diske yazılması doğrulandı.
- `:cli:test` — 5 test sınıfında 49 test geçti.
- `:shared:testAndroidHostTest` — 65 test sınıfında 409 test geçti. Bu görev Android ana makine testidir.
- Toplam 1.009 test çalıştırması, 0 başarısızlık, 0 hata, 0 atlama. Ortak testlerin iki platformdaki çalıştırmaları ayrı sayıldı.

Etkileşimli turdaki masaüstü JAR'ının SHA-256 özeti temiz derlemenin çıktısıyla birebir aynıydı: `57afae5cacc8973e092a47065a305a1e5a2baf57c7e3b67f9e1d41e3f25a575d`. F11 sırasında pencere zeminini uygulayan giriş: `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/Ana.kt:321`.

## Kurulan komut satırı dağıtımının gerçek sonuçları

Aşağıdaki komutlar temiz derlemenin `cli/build/install/tefsir-defteri/bin/tefsir-defteri` başlatıcısıyla ayrı süreçlerde çalıştı. Depolama kökü geçiciydi.

- **Defter ve indirme.** `new --no-download` üç ayetlik Yerel defterini ve otomatik kapağını oluşturdu. Ayrı Net defterinde Fâtiha 1 için 004-001, 006-001 ve 009-001 canlı kaynaklarından üç içerik indirildi. Aynı `project download` komutu ikinci seferde üç önbellek isabeti, sıfır indirme verdi. Her ikisi de 0 döndü. Beydavi için ayrı deneme 2 döndü ve oluşturulan defter yeniden denenebilmek üzere diskte kaldı. Kaynak: `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:103–110`, `:259`.
- **Yönlendirme.** Yerel 100-001 kaynağında birinci ayet yalnız “bkz: 3”, ikinci ayet açıklama ve aynı yönlendirme, üçüncü ayet düz metindi. `crossref --json` iki kayıt verdi. `redirect_only` değerleri sırasıyla true ve false idi. `--ignore-redirect-only` yalnız 1:1'i ekledi. Tekrarında iki sonuç listesi de boştu. `project info --json` ve üretilen kitaplarda 1:2 ile 1:3 korundu. Kaynak: `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:815`, `:866`.
- **EPUB ve HTML.** EPUBCheck 3.3 kurallarıyla sıfır hata ve sıfır uyarı verdi. Arşivde iki bölüm, gezinme belgesi, içindekiler ve Amiri yazı tipleri var. HTML'de 1:2 ve 1:3 için ayrı başlıklar ve iç bağlantı hedefleri var. Yok sayılan 1:1 bölüm olarak çıkmadı. Kaynak: `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:948`.
- **PDF ve yer imleri.** `--pdf-theme both` iki ayrı üç sayfalık A4 dosya verdi. Poppler ile her iki belge ağacında dört yer imi okundu: “Yerel” s. 1, “İçindekiler” s. 2, “Fâtiha - Ayet 2 - Bir” ve “Fâtiha - Ayet 3 - Bir” s. 3. Üç sayfanın her birinin sol üst zemin pikseli açık belgede (255,255,255), koyuda (30,30,36) idi. Kaynak: `kmp/shared/src/masaustuMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/MasaustuPdfUretici.kt:153`.
- **Önbellek ve süreç kodları.** `cache --info` 9 dosya saydı. 004-001 ve 1. sure ile sınırlı tarama yedi önbellek isabeti verdi. `--hiza-denetle` bir sağlam kaydı denetledi. `--temizle-hatali` sıfır düzeltme bildirdi. `--clear` sonrası dosya sayısı sıfırdı. Bu bakım denemesinde bozuk kayıt yoktu. Başarılı işlemler 0, bulunamayan defter 1, bilinmeyen komut ve indirme hatası 2 döndürdü. Kaynak: `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:54`, `:1082`, `:1146`.

## Yayın paketinin son kontrolü

Temiz kayıtta `:desktopApp:createReleaseDistributable` başarılı oldu. Manifestin altı yerel kaynağının tamamı temiz dağıtımla birlikte bulundu. Masaüstü giriş dosyası `desktop-file-validate` denetiminden geçti. Paket başlatıcısı test defterini açtı. Yalnız Alt tuşuyla Dosya menüsü açıldı. Fâtiha 3 panelinde Arapça sözcükler bağlı harfleriyle, Türkçe çeviriyazıları parantez içinde görüldü. Paket başlatıcısının komut satırı girişi de aynı defterden üç sayfalık PDF üretti. Flatpak derleme denemesi bu ortamda kurulu olmayan `org.freedesktop.Sdk/x86_64/25.08` gereksiniminde durdu. Ad alanı kısıtı nedeniyle Flatpak içi çalıştırma da açık doğrulama olarak kalıyor.
