# KMP masaüstü sürümünün Flatpak paketi

Bu klasör Tefsir Defteri'nin Kotlin Multiplatform masaüstü sürümünü
(`kmp/desktopApp`) Flatpak olarak paketler. İki kullanım vardır:

- **Yerel yan yana kurulum** (`kur.sh`): taslak kimlik
  `io.github.vktx71.TefsirDefteri.Kmp` ile kurulur; Python sürümünün
  Flatpak'ı yerinde kalır, iki sürüm yan yana çalışabilir.
- **Yayın** (`.github/workflows/flatpak-yayin.yml`, `v*` etiketi):
  `yayin_hazirla.sh` aynı dosyalardan nihai kimlikli
  (`io.github.vktx71.TefsirDefteri`) manifesti üretir ve
  `packaging/flatpak/depo_uret.sh` onu `TD_MANIFEST` ile derleyip
  imzalar. Depoyu eklemiş Python kullanıcıları `flatpak update` ile
  KMP'ye geçer; aynı kum havuzundaki Python ayarları
  (`~/.var/app/io.github.vktx71.TefsirDefteri/config/tefsir-defteri`)
  ilk açılışta göç eder. Taslak kimlikle kurulan pakette Python
  ayarları görünmez; orada göç beklenmez.

Dosyalar: `io.github.vktx71.TefsirDefteri.Kmp.yml` manifest,
`tefsir-defteri-kmp.sh` paket içi başlatıcı, `.desktop` menü girdisi,
`.metainfo.xml` mağaza bilgisi, `kur.sh` yerel derleme ve kurulum
betiği. Simge Python sürümüyle ortaktır
(`resources/io.github.vktx71.TefsirDefteri.svg`).

## Paketin yapısı

Paket, Compose Desktop'ın `createReleaseDistributable` görevinin
çıktısını olduğu gibi `/app/lib/tefsir-defteri` altına koyar. Bu çıktı
uygulama jar'larını ve jlink ile küçültülmüş bir Java çalışma ortamını
içerir; bu yüzden manifestte OpenJDK uzantısına gerek yoktur. Çalışma
zamanı `org.freedesktop.Platform` 25.08'dir.

PDF üretimi uygulamanın içindedir (OpenHTMLToPDF ve gömülü Amiri yazı
tipi). WeasyPrint, Pango ya da tarayıcı gerekmez.

## Yerelde kurulum

Gereken: `flatpak`, `flatpak-builder` ve JDK 21 (Gradle için). Flathub
deposu kullanıcı düzeyinde ekli değilse `kur.sh` onu ekler
(`flatpak remote-add --user --if-not-exists flathub
https://dl.flathub.org/repo/flathub.flatpakrepo`); çalışma ortamı ve SDK
oradan indirilir. Betik paketlemeden önce dağıtımı denetler: ana sınıf
jar'larda ve `jdk.localedata` Java çalışma ortamında yoksa durur.

```
cd kmp
./packaging/flatpak/kur.sh
flatpak run io.github.vktx71.TefsirDefteri.Kmp
```

Ayarlar, hata günlüğü ve yerel kaynak kopyaları sandbox içinde
`~/.var/app/<kimlik>/` altında durur. Defterler ve dışa aktarılan
belgeler kullanıcının Belgeler klasöründe,
`Belgeler/Tefsir Defteri/Defterler/<defter>/exports/` altındadır; EPUB ya
da PDF dosyası dosya yöneticisinden bulunup e-kitap okuyucusuna veya
telefona aktarılabilir. Başlatıcı Belgeler klasörünü `xdg-user-dir`,
`~/.config/user-dirs.dirs`, sonra var olan `~/Belgeler` ya da
`~/Documents` sırasıyla arar ve yalnız yazılabilir olanı seçer;
bulunamazsa defterler sandbox içinde kalır. Önceki bir kurulumda sandbox
içinde defter varsa yerleri değiştirilmez.

Önbellek (indirilen tefsirler) için konum kesin değildir: önceki
kurulumdan dolu bir önbellek yoksa ve Belgeler yazılabiliyorsa
`Belgeler/Tefsir Defteri Kaynaklar` seçilir, değilse sandbox içindeki
önbellek klasörü kullanılır. Gerçek konum Ayarlar > Depolama'da görünür.

Komut satırı: `flatpak run <kimlik> --cli <komut> ...` paketteki konsol
başlatıcısını çalıştırır (örnek: `--cli --version`, `--cli export ...`);
göreli yollar komutun çağrıldığı klasöre göre çözülür.

## İzinler

- X11 ve DRI: Compose Desktop AWT ile çizer, Wayland'da Xwayland
  üzerinden çalışır.
- Ağ: tefsir içeriği kaynak sitelerden indirilir.
- Belgeler klasörü okunur ve yazılır: defterler ve dışa aktarılan
  belgeler burada durur. Ayarlar'da defter ya da önbellek klasörü
  değiştirilirken yalnız Belgeler altı seçilmelidir; İndirilenler ve
  Resimler salt okunur, ev dizininin geri kalanı görünmez. Taşıma
  hazırlığı hedefin içinde yapıldığından doğrudan "Belgeler" ya da bir
  USB belleğin kökü de seçilebilir.
- İndirilenler ve Resimler klasörleri salt okunur: kapak görseli ve yerel
  kaynak deposu seçimi için. Swing dosya seçicisi portal kullanmadığından
  seçici yalnız bu klasörleri ve Belgeler'i görür.
- Ekran okuyucu (AT-SPI) veriyolu: izin verilir, ancak Compose
  Multiplatform masaüstü erişilebilirliği bugün yalnız Windows (Java
  Access Bridge) ve macOS'ta çalışır; Linux'ta Orca uygulamanın
  etiketlerini göremeyebilir. Bu, gerçek masaüstünde Orca ile ayrıca
  denenmelidir.
- Üretilen PDF, EPUB ve HTML dosyaları `xdg-open` üzerinden (Flatpak
  bunu portala yönlendirir) varsayılan uygulamayla açılır.

## Flathub'a göndermeden önce yapılacaklar

Bu taslak, önceden derlenmiş Gradle çıktısını `type: dir` kaynağıyla
alır. Flathub derlemeleri ağsız yapılır ve kaynaktan derleme ister; bu
yüzden gönderimden önce şu yollardan biri seçilmelidir:

- Sürüm etiketinde CI ile `createReleaseDistributable` çıktısı arşivlenir
  ve manifestte `type: archive` (adres ve sha256 ile) kaynak olarak
  verilir. Flathub önceden derlenmiş Java uygulamalarını bu biçimde kabul
  eder.
- Ya da `org.freedesktop.Sdk.Extension.openjdk21` ile kaynaktan derlenir;
  Gradle bağımlılıkları `flatpak-builder-tools` içindeki Gradle
  üreticisiyle çevrimdışı kaynak listesine dönüştürülür.

Ayrıca: metainfo'daki ekran görüntüleri. Her sürümde metainfo'ya yeni
`<release>` eklenmelidir; yayın iş akışı sürümün `kmp/gradle.properties`
ile aynı olmasını denetler.
