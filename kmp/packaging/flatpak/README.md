# KMP masaüstü sürümü için Flatpak taslağı

Bu klasör Tefsir Defteri'nin Kotlin Multiplatform masaüstü sürümünü
(`kmp/desktopApp`) Flatpak olarak paketlemek için hazırlanmış bir
taslaktır. Python sürümünün Flatpak dosyaları (`packaging/flatpak/`)
değiştirilmedi; bu paket ayrı bir kimlikle
(`io.github.vktx71.TefsirDefteri.Kmp`) kurulur ve iki sürüm yan yana
çalışabilir.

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

Gereken: `flatpak`, `flatpak-builder` ve JDK 21 (Gradle için).

```
cd kmp
./packaging/flatpak/kur.sh
flatpak run io.github.vktx71.TefsirDefteri.Kmp
```

Ayarlar, önbellek ve defterler sandbox içinde
`~/.var/app/io.github.vktx71.TefsirDefteri.Kmp/` altında durur.

## İzinler

- X11 ve DRI: Compose Desktop AWT ile çizer, Wayland'da Xwayland
  üzerinden çalışır.
- Ağ: tefsir içeriği kaynak sitelerden indirilir.
- Belgeler, İndirilenler ve Resimler klasörleri salt okunur: kapak
  görseli ve yerel kaynak deposu seçimi için. Swing dosya seçicisi
  portal kullanmadığından seçici yalnız bu klasörleri görür.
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

Ayrıca: uygulama kimliğinin son hali (Python sürümünün yerini alacaksa
`io.github.vktx71.TefsirDefteri`), metainfo'daki ekran görüntüleri ve
sürüm notları.
