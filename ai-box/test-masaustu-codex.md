# Tefsir Defteri Linux masaüstü ve Kotlin komut satırı testleri

3 Aralık 2026. Sürüm 0.1.0, git revizyonu `f6fce5c`. Ortam Arch Linux x86-64, OpenJDK 21, Gradle 9.9.3 ve 1600 × 1000 sanal X11 ekranı. Masaüstü uygulamasını gerçek pencerede fare ve tuş olaylarıyla sınadım. Sanal ekranda donanımlı çizim bağlamı kurulamadığı için Skiko yazılımsal çizimini kullandım. Defterler, ayarlar, önbellek, test görseli ve belgeler geçici dizinlerdeydi.

## Kritik

Bu kapsamda Kritik düzeyde bulgu saptamadım.

## Önemli

### 1. Dışa aktarma defterin kendi dosyasını silebiliyor

Tek ayetli geçici bir defterle `export --project Temiz.tdp --format html --output Temiz.tdp` çalıştırdım. Komut `Dışa aktarıldı` yazıp 0 döndü. Defter dosyasının ilk satırı `<!DOCTYPE html>` oldu. Ardından `project info --project Temiz.tdp --json`, `Defter dosyası JSON olarak okunamadı` ile 1 döndü. Aynı hedef işleme yolu, var olan boş dizini de 0 çıkış koduyla normal dosyaya çevirdi. Dolu dizinle deneme 1 döndü ve içindeki dosyayı korudu.

Hedef varsa türü ve açılan defterle aynı dosya olup olmadığı denetlenmeden siliniyor. Bu işlem geçici çıktının hedefe taşınmasından önce gerçekleşiyor. `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:799`, `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:833`, `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:841`

## Orta

### 2. Pencere hızlı kapatılırsa son panel değişikliği kayboluyor

İki panelli bir defterde ikinci paneli kapatıp 1,5 saniye bekledim. Defterin `ui_state.panels` alanında tek panel kaldı. Araç çubuğundan panel eklediğimde ekran görüntüsünde **Panel 2** belirdi. Hemen ardından X11 pencere kapatma olayı gönderdim. Uygulama 0 ile kapandı ve defterde `ui_state.panels` sayısı 1 kaldı. Yeniden açtığımda bir panel göründü. Aynı davranışı bu oturumda yeniden derlenen Linux dağıtımıyla da gördüm. Panel ekleme ile kapatma olayı arasında yaklaşık 319 milisaniye geçti. Daha önce diske yazılmış iki panelli düzen, uygulama yeniden açıldığında iki panel ve sekmeleriyle geri gelmişti.

Düzen kaydı 800 milisaniye bekleyen bir ekran görevinde yapılıyor. Pencere kapatma isteği doğrudan uygulamayı sonlandırıyor. `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MasaustuDefterEkrani.kt:151`, `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/Ana.kt:115`

### 3. Temiz kullanıcı kurulumunda Flathub önkoşulu eksik

Flathub deposu tanımlanmamış geçici kullanıcı ortamında `kur.sh` çalıştırıldı. Önceden üretilmiş Compose çıktısı kullanılarak betiğin Gradle adımı temsili olarak geçildi, Flatpak komutu gerçek çalıştırıldı. `flatpak install --user -y flathub …`, `No remote refs found for ‘flathub’` ile 1 döndü. Kurulum yönergesi Flathub deposunun eklenmiş olması gerektiğini belirtmiyor. `kmp/packaging/flatpak/kur.sh:14`, `kmp/packaging/flatpak/README.md:27`

## Küçük

### 4. Dosya seçicinin içi, Türkçe koyu temada açık ve İngilizce

Koyu temadaki `Galeriden görsel seç` düğmesi açık renkli bir pencere açtı. Başlık `Görsel`, alan ve düğmeler `Look In`, `File Name`, `Files of Type`, `Open` ve `Cancel` olarak göründü. Klasör ve ZIP seçicilerinde de İngilizce düğmeler görüldü. Dosya türü süzgeci ve seçim işlevi çalıştı. Linux yolu sistem varsayılanlarıyla bir Swing seçicisi oluşturuyor. `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/DosyaSecici.kt:18`, `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/DosyaSecici.kt:33`

### 5. Flatpak mağaza bilgisi doğrulayıcı uyarısı üretiyor

`appstreamcli validate --no-net`, `url-homepage-missing` uyarısıyla 3 döndü. Ayrıntılı kipte büyük harfli uygulama kimliği için de pedantik bir bildirim verdi. Uygulama kimliği manifest, masaüstü girdisi ve mağaza kaydında aynı. `kmp/packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.metainfo.xml:3`, `kmp/packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.metainfo.xml:16`

### 6. Masaüstü girdisinde iki ana kategori var

`desktop-file-validate` 0 döndü ve `Office;Education;Viewer;` listesinin bazı menülerde aynı uygulamayı birden fazla kez gösterebileceğini bildirdi. `kmp/packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.desktop:13`

## Test sonuçları

### Gradle

- `:desktopApp:test` bulunamadı. JVM hedefinin gerçek görevi olan `:desktopApp:jvmTest` ile 9 test geçti. `kmp/desktopApp/build.gradle.kts:12`, `kmp/desktopApp/build.gradle.kts:27`
- `:cli:test` ile 24 test ve `:shared:masaustuTest` ile 399 test geçti. Üç süitte toplam 432 test çalıştı. Atlanan veya başarısız test yoktu. `kmp/cli/build.gradle.kts:38`, `kmp/shared/build.gradle.kts:24`
- `:cli:installDist` ve `:desktopApp:createReleaseDistributable` çalıştı. İki dağıtımın çalıştırıcılarını ayrı ayrı açtım. `kmp/cli/build.gradle.kts:20`, `kmp/desktopApp/build.gradle.kts:55`

İlk Gradle çağrısında proje önbelleği kilitliydi. Son doğrulamayı aynı revizyonun geçici kopyasında, derleme ve yapılandırma önbelleklerini ve artımlı Kotlin derlemeyi kapatarak yaptım. Gradle için geçici bir başlangıç betiği Google deposu sorgularını ilgili grup adlarıyla sınırlandırdı. İlk geçici kopyaya eksik aldığım `config/` dosyalarını ekledikten sonra ortak modül testleri de geçti. Son toplu çağrı `BUILD SUCCESSFUL` döndü. `kmp/settings.gradle.kts:3`, `kmp/gradle.properties:2`

### Kotlin komut satırı

- `--help`, `new --help`, `project --help`, `crossref --help` ve `export --help` çalıştı. `--version` 0.1.0 döndü. `new` ile Fâtiha 1–3 ve Bakara 255'i üç tefsirle kaydettim. `project info --json` dört ayeti ve üç tefsir kimliğini doğruladı. `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Main.kt:20`, `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:217`
- Canlı `project download` koşusunda 12 eşleşmenin 6'sı Quran.com ve Tafsir.app'ten indirildi, Tafsir.app'te 2 eşleşme bulunamadı. Diyanet için bir `Connection reset by peer` ve üç `Sure haritası boş geldi` bildirimi çıktı. Özet 4 hata ve çıkış kodu 2 gösterdi. Ayrı Beydavi denemesinde Fâtiha 1–2 için `içerik ayıklanamadı` çıktı. Bu iki canlı kaynakta hizmet yanıtı ile ayrıştırma etkisini birbirinden doğrulayamadım. Quran.com ile tek ayetli tekrar 1 önbellek isabeti, 0 hata ve çıkış kodu 0 verdi. Yeni üretilen komut satırı dağıtımını boş önbellekle ayrıca sınadım. Quran.com, Fâtiha 1 ve 2 için 2 indirme ve 0 hata verdi. Her üç biçim de eksik bölüm uyarısı olmadan üretildi ve iki PDF de 50 sayfaydı. `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:168`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/kaynak/TefsirIndirici.kt:538`
- Canlı içerikle ilk yönlendirme taraması `[]` döndü. Olumlu senaryoda geçici önbelleğe `bkz: 5` ve `bkz: 2` içeren kontrollü bir kayıt koydum. Gerçek komut iki atıf buldu. Fâtiha 5'i `--ignore` ile gizleyip `--include-ignored` ile gördüm, `--unignore` ile geri aldım. `--apply --only '006-001/1:1->5#1' --no-download` yalnız 5. ayeti ekledi. Proje bilgisi ayet listesini 1, 2, 5 ve diğer tefsir için hariç tutma kaydını doğruladı. `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:716`
- EPUB, HTML ve `--format pdf --pdf-tema ikisi` 0 döndü. Her komut dört eksik bölüm uyarısı yazdı. EPUB arşiv bütünlüğü geçti, gezinme dosyaları ve Amiri yazı tipleri bulundu. HTML'de gömülü iki yazı tipi ve dokuz `dir="rtl"` ögesi vardı. Poppler açık PDF'yi 116, koyu PDF'yi 117 A4 sayfa olarak açtı. Her ikisinde Amiri gömülüydü ve içindekiler metni çıkarılabildi. İkinci sayfanın rasterize edilmiş arka planı açık dosyada `#FFFFFF`, `-koyu.pdf` dosyasında `#1E1E24` idi. `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:799`

### Linux masaüstü

- Aynı defterde iki panelde ikişer sekme açıldı. Birinci panelde Fâtiha 1–2, ikinci panelde Fâtiha 1 ve 3 vardı. Fareyle panel kapatma ve araç çubuğundan panel ekleme çalıştı. İki panel ve etkin sekmeler, kayıt tamamlandıktan sonra yeniden açılışta geri geldi. `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MasaustuDefterEkrani.kt:150`, `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/OkumaPaneliGorunumu.kt:201`
- Ağaçtan art arda F6, etkinliği Panel 1 ve Panel 2'ye taşıdı. İkinci panelde Ctrl+Tab Fâtiha 3'ten Fâtiha 1'e geçti. Ctrl+W etkin sekmeyi kapatıp Fâtiha 3'e döndü ve birinci paneldeki Fâtiha 2 açık kaldı. Ctrl+F arama alanını odakladı. Yazılan `zzz` için `Aramaya uyan ayet yok` göründü. `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/Kisayollar.kt:23`, `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MasaustuDefterEkrani.kt:208`
- Ağaçta Fâtiha 1'e sağ tıklayınca yeni sekme, yeniden indirme, kaynak sayfasını açma, iki yok sayma eylemi ve ayeti defterden çıkarma seçenekleri göründü. `Yeni sekmede aç` seçimi ilgili içeriği etkin panelde açtı. Tefsir düğümüne sağ tıklayınca `Yeniden indir` ve `Tefsiri defterden çıkar` seçenekleri açıldı. `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterEkrani.kt:578`
- Türkçe arayüzün içinde iki paneldeki Arapça Taberi metni birlikte sağa hizalı, bitişik Arapça gliflerle çizildi. Açık ve koyu temalar arasında geçiş yaptım. Koyu okumada ekran görüntüsündeki ana metin `#E8E2D9`, arka plan `#15130E` idi. Bu iki rengin kontrastı 14,42:1. Yüksek kontrast anahtarını açınca `yuksekKontrast=true` kaydedildi ve panel başlığı renk değiştirdi. `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/OkumaSekmesi.kt:337`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/tema/Renk.kt:69`
- Klasör seçici yalnız dizin gösterdi. Boş klasör seçimi `tefsir-kunye.json bulunamadı` ile reddedildi. ZIP seçicide ZIP filtresini gördüm ve iptal düğmesiyle ayarlara döndüm. Görsel seçici PNG, JPG, JPEG ve WEBP filtresiyle açıldı. Geçerli bir PNG seçildiğinde defter dizinine kopyalandı ve `cover_settings.type=custom` kaydedildi. `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/DosyaSecici.kt:18`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DisaAktarSekmesi.kt:284`

### Flatpak

İki betik `sh -n` ile, mağaza bilgisi `xmllint --noout` ile ve manifest `flatpak-builder --show-manifest` ile ayrıştırıldı. Beş manifest kurulum komutu geçici bir dizinde denendi. Kopyalanan Compose çalıştırıcısı X11'de açıldı, pencere sınıfı `.desktop` kaydıyla eşleşti. `flatpak-builder --download-only` 0 döndü. Tam derleme Freedesktop SDK 25.08 eksikliğiyle durdu. Ayrıca kapsayıcı `bwrap --unshare-user` ve `unshare -Ur true` çağrılarını reddetti. Gerçek Flatpak yalıtımı içinden açılış ve izinler bu ortamda doğrulanamadı. `kmp/packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.yml:13`, `kmp/packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.yml:36`, `kmp/packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.desktop:12`

Geçici çalışma dizini ile test defterleri ve üretilen belgeler temizlendi. Kaynak kod değişmedi. Git çalışma ağacına eklediğim tek dosya bu rapor.
