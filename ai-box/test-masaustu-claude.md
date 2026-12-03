# Tefsir Defteri KMP: Linux masaüstü uygulaması ve Kotlin CLI test raporu

Tarih: 3 Aralık 2026. Test eden: Claude (Opus 5.5), Hisar container'ı.
Dal: `gelistirme`, son işleme `f6fce5c` (Paket 3). Kaynak koda dokunulmadı;
bütün denemeler geçici bir dizinde (`TEFSIR_DEFTERI_KOK` ile yalıtılmış)
yapıldı ve sonra silindi.

## Yöntem

- Birim testleri: `./gradlew :desktopApp:jvmTest :cli:test :shared:masaustuTest --rerun-tasks`
  iki kez çalıştırıldı.
- CLI: `:cli:installDist` ikilisiyle gerçek ağ üzerinden defter oluşturma,
  indirme, yönlendirme tarama, EPUB/HTML/PDF (açık, koyu, ikisi) üretimi ve
  hata durumları denendi. Çıktılar `epubcheck`, `pdfinfo`, `pdftotext` ve
  sayfa görüntüsüyle denetlendi. Aynı tefsirler karşılaştırma için Python
  sürümüyle (`venv/bin/tefsir-defteri`) de indirildi.
- Masaüstü: `:desktopApp:createDistributable` çıktısı Xvfb (1600x1000)
  altında açıldı. Tuş ve fare olayları geçici dizindeki küçük bir
  `java.awt.Robot` betiğiyle gerçek X olayı olarak gönderildi, her adımda
  ekran görüntüsü alındı. Kontrast oranları hem tema renklerinden hesaplandı
  hem ekran görüntüsündeki piksellerden ölçüldü.
- Flatpak: `flatpak`, `flatpak-builder`, `appstreamcli` ve
  `desktop-file-validate` container'da yok; manifest ve betikler yalnız
  okunarak incelendi.

## Birim testi sonuçları

Hepsi geçti, iki çalıştırmada da aynı sonuç:
- `:desktopApp:jvmTest`: 9 test, 0 hata.
- `:cli:test`: 24 test, 0 hata.
- `:shared:masaustuTest`: 399 test, 0 hata.

Not: istenen `:desktopApp:test` görevi yoktur ("Cannot locate tasks that
match ':desktopApp:test'"). Modül KMP `jvm()` hedefi kullandığı için görev
adı `jvmTest`'tir (ya da `allTests`). Belgelerde bu ad geçmiyor, yalnız
test isteminde geçiyordu.

Kapsam açığı: masaüstü testleri komutları `KomutYonlendirici.calistir`
ile doğrudan verir (`CokluPanelArayuzTest.kt`); pencere düzeyindeki
`onPreviewKeyEvent` yolu, sağ tık ve Ayarlar'a gidip dönme hiç sınanmıyor.
Aşağıdaki iki önemli bulgu tam bu açıklıktan çıktı.

## Kritik

### K1. Tefsir Sitesi'nin 13 tefsirinin hiçbiri KMP'de indirilemiyor

Kanıt: `new --ayahs "112:1-4;2:255" --tafsirs 001-002,006-001` çıktısında
Celaleyn'in (001-002) beş bölümünün beşi de "HATA ... içerik ayıklanamadı";
001-012 (Elmalılı Asıl) da aynı. Aynı bölümleri Python sürümü aynı anda
"indi" olarak indiriyor. `curl` ile alınan
`http://www.tefsirsitesi.com/Veri/Tefsir/T002/Turkce/112/001.htm` sayfası
200 dönüyor, 3310 bayt, windows-1254 ve içinde hiç `<iframe>` yok; tefsir
metni doğrudan sayfada.

Neden: kaynak 001 katalogda `requires_iframe_extraction: true,
iframe_name: SolTefsir` olarak tanımlı. KMP'de
`shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/kaynak/TefsirIndirici.kt:300-302`
iframe gerekli kaynakta `iframeIcerigi` çağırıyor, o da
`TefsirIndirici.kt:333` satırında iframe bulunamayınca `null` dönüyor ve
sonuç `IcerikAyiklanamadi` oluyor. Python ise iframe yoksa sayfanın kendi
HTML'ini kullanıyor (`src/core/downloader.py:420` belge dizgisi ve
`:432-433`). KMP'deki tek birim testi
(`shared/src/masaustuTest/.../TefsirIndiriciTest.kt:66`) yalnız iframe'li
sayfayı sınıyor. Belge dizgisi (`TefsirIndirici.kt:322-329`) bu davranışın
bilinçli olduğunu söylüyor; büyük olasılıkla Paket 1'deki güvenlik
düzeltmesi sırasında Python'dan ayrılmış.

Ek bilgi: İslam İlimleri (002) ve Diyanet (003) iki sürümde de başarısız;
bunlar site tarafındaki değişiklik, KMP hatası değil. Tahavi (004), Quran.com
(006) ve Tafsir.app (009) KMP'de sorunsuz indi.

### K2. Yüksek kontrast temalarında üç öğe neredeyse okunmuyor

Ekran görüntüsünden ölçülen oranlar (erişilebilirlik alt sınırı 4,5):
- Odaktaki panelin başlığındaki sekme adı (örnek "Bakara 255 · Taberi
  Tefsiri"): zemin #7DD3AF, yazı #B8FFDE, oran 1,56.
- Eksik indirme uyarı bandındaki "Kapat" düğmesi: zemin #DBC079, yazı
  #B8FFDE, oran 1,56.
- Ağaçta seçili yaprak ("Bakara 255"): zemin #B2C8BC, yazı beyaz, oran 1,77.

Tema renklerinden hesaplanan değerler aynı: koyu yüksek kontrastta
primary/primaryContainer 1,56, onSurface/secondaryContainer 1,77; açık
yüksek kontrastta primary/primaryContainer 1,56, onSurfaceVariant/
secondaryContainer 2,32. Normal koyu ve açık temada aynı çiftler 5,0 ile
7,3 arasında, yani sorun yalnız yüksek kontrast şemalarında.

Yerler:
- Renkler: `shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/tema/Renk.kt:134,136,141`
  (koyu YK) ve `:95,97,102` (açık YK). Yüksek kontrastta container renkleri
  açık tonda bırakılmış, ama üstlerine konan yazılar da açık tonda.
- Panel başlığı: `desktopApp/.../masaustu/OkumaPaneliGorunumu.kt:170`
  zemin primaryContainer; `:210-214` sekme çubuğu saydam, sekme yazısı
  varsayılan `primary` renginde çiziliyor.
- Ağaç: `shared/.../ui/defter/DefterEkrani.kt:596` zemin
  secondaryContainer, `:629` yazı açıkça `onSurface`.
- Uyarı bandı: `shared/.../ui/defter/EksikIndirmeUyarisi.kt:57` zemin
  tertiaryContainer, `:98` varsayılan renkli `TextButton`.

Yüksek kontrast seçeneği tam da görme güçlüğü olan kullanıcı için var;
bu yüzden kritik sayıldı. Ağaç ve uyarı bandı ortak bileşen olduğu için
Android'de de aynı sorun olmalı (orada denenmedi).

## Önemli

### Ö1. Defter açıkken Ayarlar'a gitmek indirmeyi ve dışa aktarmayı iptal ediyor, ekranı sıfırlıyor

Gerçek uygulamada denendi: Dışa Aktar görünümünde "Eksikleri indir"e
basıldı, ilerleme "15 / 25 tamamlandı" iken Ctrl+, ile Ayarlar açıldı, Esc
ile dönüldü. Dönüşte ilerleme çubuğu yoktu, indirme durmuştu; görünüm
Okuma'ya dönmüş, daha önce "Kapat" ile kapatılan uyarı bandı geri gelmiş,
ağaçtaki arama metni ve açık düğümler silinmişti.

Neden: Ayarlar gezinme yığınına defterin üstüne ekleniyor
(`desktopApp/.../masaustu/MasaustuKoku.kt:124`) ve `when (ust)` yalnız en
üstteki rotayı çiziyor (`MasaustuKoku.kt:144-145`). Defter rotası
kompozisyondan çıkınca `remember(yol) { DefterModeli(...) }`
(`MasaustuDefterEkrani.kt:101`) ve `rememberCoroutineScope` ile başlatılan
işler (`MasaustuDefterEkrani.kt:105, 324, 358`) iptal oluyor. Ayarlar
düğmesi defter ekranının kendi üst çubuğunda (`MasaustuDefterEkrani.kt:302`),
yani kullanıcıyı bu yola özellikle çağırıyor. Ctrl+N (yeni defter) de aynı
etkiyi yapar (kod incelemesi). Ayarlar'ı iletişim kutusu ya da yan panel
olarak açmak ya da modeli ve işleri rota dışında tutmak gerekiyor.

### Ö2. Paketlenen Java ortamında `jdk.localedata` yok; tarih Türkçe çıkmıyor

Kanıt: Dışa Aktar kartında belge tarihi "2026 Dec 3 09:07" olarak
görünüyor. `lib/runtime/release` içinde 13 modül var, `jdk.localedata`
yok. `desktopApp/build.gradle.kts:75` modül listesine eklenmemiş;
`shared/src/masaustuMain/.../ui/TarihBicimi.kt:8-10` yerel biçimi
kullanıyor ama Türkçe ve Arapça yerel verisi pakette olmadığı için kök
biçime düşüyor. Flatpak da aynı jlink çıktısını kullandığı için orada da
böyle olur.

### Ö3. Linux'ta ekran okuyucu bağlantısı büyük olasılıkla hiç çalışmıyor

Kod erişilebilirlik bilgisini özenle veriyor (`liveRegion`, `paneTitle`,
`customActions`, `stateDescription`), Flatpak manifesti de
`--talk-name=org.a11y.Bus` istiyor
(`packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.yml:32`). Ancak
Compose Multiplatform masaüstü erişilebilirliği yalnız Windows (Java Access
Bridge) ve macOS'ta destekliyor; Linux'ta AT-SPI köprüsü yok, Orca bu
bilgileri göremez. Container'da ekran okuyucu olmadığı için bu doğrudan
sınanamadı; gerçek masaüstünde Orca ile denenmeli. Doğrulanırsa durum
çubuğundaki duyurular ve sekme kapatma eylemleri Linux'ta yalnız görsel
kalır.

## Orta

### O1. Dar panelde sekme çubuğu yalnız bir sekme gösteriyor, ötekiler görünmüyor

Kanıt: iki panel yan yanayken Panel 2'de üç sekme açıldı (İhlâs 1, 2, 3).
Başlıkta yalnız etkin sekme görünüyordu; Ctrl+Tab ile geçince başka bir
sekme ortaya çıktı, ama kaç sekme olduğu, solda ya da sağda gizli sekme
bulunduğu hiçbir biçimde belli değil. `OkumaPaneliGorunumu.kt:210-230`
`PrimaryScrollableTabRow` her sekmeye uzun "ayet · tefsir adı" etiketi ve
kapatma düğmesi koyuyor; yarım genişlikte bir sekme bütün alanı dolduruyor.
Büyüteçle çalışan kullanıcı için açık sekmeleri bulmak çok zorlaşıyor.
Sekme sayısı göstergesi, kısa etiket ya da taşan sekmeler için açılır liste
önerilir.

### O2. Masaüstü Ayarlar'ında Android'e özgü Depolama bölümü çıkıyor

Kanıt: Ayarlar'da "Depolama: Hafıza kartı (Hafıza kartı takılı değil) /
Telefon hafızası" seçenekleri görünüyor. Masaüstünde tek depolama kökü
var (`MasaustuPlatformHizmetleri.kt:75`), ama ortak
`shared/.../ui/giris/AyarlarSekmesi.kt:257-266` bölümü koşulsuz çiziyor.
Ayrıca ekranda "Ayarlar" başlığı iki kez yazıyor (üst çubuk ve bölüm
başlığı).

### O3. CLI çıkış kodları tutarsız: indirme hatasında `new` ve `project add-tafsirs` 0 dönüyor

Kanıt: Celaleyn hataları varken `project download` çıkış kodu 2,
`project add-tafsirs --tafsirs 001-002` ve `new` ise 0. `INDIRME_HATASI_KODU`
yalnız `cli/.../Komutlar.kt:537` (project download) ve `:909` (cache)
kullanılıyor; `:247` (new), `:488` (add-ayahs) ve `:504` (add-tafsirs)
indirme özetini yok sayıyor. Betikle kullanımda hata fark edilmez.

### O4. İlk üretilen masaüstü dağıtımı sınıfsız jar'la çıktı ve açılmadı

İlk `:cli:installDist :desktopApp:createDistributable` çalıştırmasında
`lib/app/shared-masaustu-31d1....jar` içinde hiç `.class` yoktu (yalnız
50 kaynak dosyası), uygulama `NoClassDefFoundError:
com/vktx71/tefsirdefteri/uygulama/MasaustuPlatformHizmetleri` (`Ana.kt:91`)
ile hemen kapandı. Aynı komut sırası yeniden denendiğinde jar 777 sınıfla
sağlam çıktı; sorun tekrarlanmadı. O sırada başka bir süreç (PID 752,
bu container'da görünmüyor) aynı `kmp/.gradle` kilidini tutuyordu; büyük
olasılıkla eş zamanlı derleme yarışı. Yine de `packaging/flatpak/kur.sh:11`
derlemeden sonra hiçbir denetim yapmadan paketliyor; bozuk bir dağıtım
sessizce Flatpak'a girebilir. Paketlemeden önce jar'da ana sınıfı arayan
ya da uygulamayı başsız açıp kapatan küçük bir duman testi önerilir; aynı
depoda iki ajanın eş zamanlı Gradle çalıştırmaması da gerekir.

### O5. Flatpak'ta dışa aktarılan belgeler kullanıcının erişemeyeceği yerde kalıyor

Manifest yalnız salt okunur erişim veriyor (`...Kmp.yml:28-30`:
`xdg-documents:ro`, `xdg-download:ro`, `xdg-pictures:ro`). Masaüstü
uygulamasında çıktı klasörü seçilemiyor; belgeler defter klasörünün
`exports` alt dizinine yazılıyor (`DefterDeposu.kt:24`), Flatpak'ta bu
`~/.var/app/io.github.vktx71.TefsirDefteri.Kmp/data/...` altında kalır.
"Aç" düğmesi portal üzerinden çalışabilir ama kullanıcı EPUB'u e-kitap
okuyucusuna ya da telefona aktarmak için dosyayı bulmakta zorlanır.
"Belgeler'e kaydet" seçeneği ya da `xdg-documents` için yazma izni
düşünülmeli.

### O6. Son düzen değişikliği çıkışta kayboluyor; süren iş varken çıkış onay istemiyor

Kanıt: Ctrl+T ile üçüncü panel eklenip hemen Ctrl+Q'ya basıldı; `.tdp`
dosyasındaki `panels` listesinde yalnız iki panel vardı. Düzen 800 ms
gecikmeyle yazılıyor (`MasaustuDefterEkrani.kt:152-155`), çıkış ise
beklemeden süreci bitiriyor (`Ana.kt:101` Ctrl+Q, `Ana.kt:115` pencere
kapatma). Aynı yol, indirme ya da dışa aktarma sürerken de onay sormadan
kapatıyor.

## Küçük

- Kısayol penceresinde (F1) Ctrl+Q, Ctrl+PageUp/PageDown ve F1'in kendisi
  yazmıyor; menüde ve `Kisayollar.kt` içinde var.
- Okuma paneli sekmelerinde sağ tık menüsü yok (sağ tık yalnız paneli
  etkin yapıyor). Ağaçtaki sağ tık menüsü fare konumunda değil üç nokta
  düğmesinin yanında açılıyor; klavyeyle (Shift+F10 ya da Menü tuşu)
  açılamıyor, ancak Tab ile üç nokta düğmesine ulaşılabiliyor.
- Esc öncelik sırası (kod incelemesi, denenmedi): Dışa Aktar görünümündeyken
  F1 penceresi açılıp Esc'e basılırsa önce ekran işleyicisi çalışır
  (`KomutYonlendirici.kt:34`), görünüm Okuma'ya döner ama iletişim kutusu
  açık kalır. Pencere düzeyindeki kısayollar açık iletişim kutusunun
  arkasındaki ekranda da çalışır (örnek Ctrl+W sekme kapatır).
- Durum çubuğu odak ağaçtayken "Ağaç etkin" der; o sırada Ctrl+Tab ve
  Ctrl+W etkin panel üzerinde çalışır, hangi panelin etkileneceği
  duyurulmaz.
- Okuma panelinden tek bölüm indirmesi panelin kendi kapsamında başlıyor
  (`OkumaPaneliGorunumu.kt` `PanelIcerigi`, `rememberCoroutineScope`);
  sekme kapanınca indirme de iptal olur.
- Karşılama ekranında iki "Yeni defter" düğmesi var (rayın başında ve sağ
  altta).
- CLI: `--pdf-theme dark --output out/d.pdf` dosyayı `d-koyu.pdf` adıyla
  yazıyor; açıkça verilen ad değiştiriliyor (`Komutlar.kt:839-841`).
  `--pdf-tema koyu --output py-koyu.pdf` sonucu `py-koyu-koyu.pdf` oldu.
- CLI: argümansız çağrı yardımı basıp 0 dönüyor; `project delete`
  onaylanmayınca "İptal edildi." yazıp yine 0 dönüyor (`Komutlar.kt:607-609`).
- CLI: yazılamayan çıkış yolunda ileti İngilizce ham sistem iletisi:
  "HATA: failed to create directory: /proc/.tefsir-defteri-...".
- Xvfb altında her açılışta günlüğe "pure virtual method called /
  terminate called without an active exception" ve GL bağlamı kurulamadı
  uyarısı düşüyor; uygulama yazılım çizimine geçip çalışıyor. Gerçek
  ekranda da çıkıyor mu bakılmalı.
- Flatpak: `.desktop` dosyası `Exec=tefsir-defteri-kmp %f` diyor ve
  uygulama `.tdp` dosyası ya da klasörü kabul ediyor (denendi, çalışıyor),
  ama `MimeType=` satırı olmadığı için dosya yöneticisinde "birlikte aç"
  listesine girmez. `kur.sh:14` Flathub'un kullanıcı düzeyinde ekli
  olduğunu varsayıyor, `flatpak-builder` varlığını denetlemiyor.
  `StartupWMClass` değeri `xprop` olmadığı için doğrulanamadı.

## Çalıştığı doğrulananlar

- CLI yardım ve sürüm çıktıları, alt komut yardımları, geçersiz komut ve
  eksik zorunlu seçenekte çıkış kodu 2.
- `sources`, `tafsirs` (119 tefsir, `--source` ve `--language` süzgeci),
  `surahs`, `recent` (düz ve `--json`), `pin add/list`, `project info`,
  `cache --info`.
- Ayet belirtimi: sure adı ("ihlas"), `2:255;112:1-4`, geçersiz sure (115)
  ve geçersiz ayet (112:9) için anlaşılır Türkçe hata ve çıkış kodu 1;
  bilinmeyen tefsir kimliği, aynı adlı defter klasörü, bulunamayan proje.
- İndirme: Quran.com, Tahavi, Tafsir.app; önbellekten okuma; kaynakta yok
  ile hata ayrımı ve özet.
- Yönlendirme taraması çalışıyor (çıkış 0, `--json` geçerli boş dizi);
  indirilebilen içerikte yönlendirme çıkmadığı için bulma ve uygulama
  gerçek veriyle sınanamadı, birim testlerine bırakıldı.
- Dışa aktarma: EPUB `epubcheck` ile hatasız, `mimetype` ilk ve
  sıkıştırmasız; HTML `lang="tr"`, Arapça bloklarda `dir="rtl"`,
  `--no-embed-font` ile 1,35 MB'tan 215 KB'a iniyor; PDF açık 91, koyu 92
  sayfa A4, koyu sayfa zemini #1E1E24 ve yazı açık renk, Arapça metin
  doğru şekillenmiş ve sağa hizalı; `both` iki dosya üretiyor; eksik
  bölümler PDF'te "Bu bölümün içeriği indirilemedi ya da okunamadı" diye
  açıkça yazıyor ve CLI uyarı veriyor.
- Masaüstü: karşılama ekranı, defter kartından açma, komut satırından
  klasör vererek defter açma, ağaç (tefsire göre), yaprak seçince etkin
  panelde sekme açılması, Ctrl+T ile panel ekleme, F6 döngüsü (ağaç,
  Panel 1, Panel 2, ağaç) ve durum çubuğu duyurusu, Ctrl+Tab ile sekme
  geçişi, Ctrl+W ile sekme kapatma, Ctrl+F ile arama kutusuna odak ve
  büyük-küçük harf ve şapka duyarsız süzme ("ihl" İhlâs'ı buluyor), ağaçta
  sağ tık menüsü ve Esc ile kapanması, Ctrl+E Dışa Aktar görünümü, F1
  kısayol penceresi, Ctrl+Q çıkış, okuma düzeninin `.tdp` içine Python
  biçiminde kaydedilip yeniden açılışta geri gelmesi.
- Arapça RTL okuma panelinde doğru: bloklar sağdan başlıyor, Amiri yazı
  tipi kullanılıyor; Türkçe arayüz soldan sağa kalıyor.
- Normal koyu temada ölçülen bütün metin çiftleri 5,5 ve üstü.
