# Flatpak paketi

Tefsir Defteri'nin Flatpak paketine ait dosyalar burada durur.

| Dosya | Ne işe yarar |
|---|---|
| `io.github.vktx71.TefsirDefteri.yml` | Flatpak manifesti |
| `io.github.vktx71.TefsirDefteri.desktop` | Menü girdisi |
| `io.github.vktx71.TefsirDefteri.metainfo.xml` | Mağaza (AppStream) meta verisi |
| `python-gereksinimleri.txt` | Python bağımlılık listesi (elle düzenlenir) |
| `python-bagimliliklari.json` | Manifest modülü (üretilir, elle düzenlenmez) |
| `bagimlilik_uret.py` | Yukarıdaki JSON'u üreten betik |
| `tefsir-defteri.sh` | Paket içindeki başlatıcı |
| `kur.sh` | Yerelde derleyip kuran yardımcı betik |

İkon `resources/io.github.vktx71.TefsirDefteri.svg` dosyasındadır.

## Paketin yapısı

PyQt6 ve PyQt6-WebEngine bu manifestte derlenmez; `com.riverbankcomputing.PyQt.BaseApp`
temel katmanı bunları hazır getirir, Qt'nin kendisi de `org.kde.Platform`
çalışma zamanından gelir. Böylece paket hem küçük kalır hem de Qt güvenlik
güncellemelerini çalışma zamanıyla birlikte alır.

Geriye kalan Python bağımlılıkları (weasyprint, lxml, requests, Pillow ve
bunların bağımlılıkları) PyPI'daki kaynak arşivlerinden kurulur. Sürümleri
`constraints.txt` ile birebir aynıdır.

Arapça metinde kullanılan Amiri yazı tipi pakete gömülüdür; böylece PDF ve
EPUB çıktısı sistemde hangi yazı tiplerinin kurulu olduğuna bakmaz.

## Yerelde derleme ve kurulum

```
./packaging/flatpak/kur.sh
```

Betik Flathub deposunu ekler, çalışma zamanını, SDK'yı ve PyQt temel
katmanını kurar, ardından paketi derleyip kullanıcı düzeyinde (`--user`,
yönetici yetkisi istemeden) kurar. İlk derleme uzun sürer; sonrakiler
önbellekten çok daha hızlıdır.

```
./packaging/flatpak/kur.sh --calistir   # derle, kur ve başlat
./packaging/flatpak/kur.sh --temiz      # derleme dizinlerini sil
./packaging/flatpak/kur.sh --kaldir     # paketi kaldır
```

Doğrudan çalıştırmak için:

```
flatpak run io.github.vktx71.TefsirDefteri
```

## Bağımlılık listesini güncelleme

`constraints.txt` içindeki bir sürüm değiştiğinde:

1. `python-gereksinimleri.txt` dosyasındaki sürümü aynı değere getirin.
2. `python packaging/flatpak/bagimlilik_uret.py` çalıştırın (ağ gerekir).
3. Paketi yeniden derleyip uygulamayı bir kez açarak deneyin.

### Derleme bir Python paketinde durursa

Bağımlılıklar kaynak arşivlerinden derlenir; böylece paket her mimaride
aynı manifestten üretilebilir. Derleme ağsız ve yalıtımsız
(`--no-build-isolation`) yapıldığı için bir paketin derleme aracı
eksikse kurulum orada durur.

Çözüm, eksik aracı `python-gereksinimleri.txt` içinde **ihtiyaç duyan
paketten önce** listelemektir; önceki modülde `/app` altına kurulan
paketler sonraki modüllerde görünür. Listedeki `pybind11` girdisi böyle
eklenmiştir: Pillow'un kaynak arşivi onsuz derlenmiyor.

Bu yolla çözülemeyen bir paket olursa o paket için hazır tekerlek
(wheel) kullanılabilir. `bagimlilik_uret.py` içindeki üretici komutuna
şu seçeneği ekleyip JSON'u yeniden üretin:

```
--prefer-wheels pillow,lxml
```

Bu durumda paket yalnızca listelenen mimariler için derlenebilir hale
gelir; Flathub'a gönderirken manifeste `x86_64` sınırlaması yazmak
gerekebilir.

## İzinler

| İzin | Gerekçe |
|---|---|
| `--share=network` | Tefsir içeriği kaynak sitelerden indirilir |
| `--filesystem=xdg-documents` | Projeler ve indirilen tefsirler Belgeler altında durur |
| `--socket=wayland`, `--socket=fallback-x11`, `--share=ipc`, `--device=dri` | Pencere ve QtWebEngine okuma paneli |
| `--talk-name=org.a11y.Bus` | Ekran okuyucu desteği (AT-SPI köprüsü) |

Belgeler dizini dışındaki konumlar dosya seçme kutusu (portal) üzerinden
açılır. Kalıcı olarak başka bir dizin gerekiyorsa:

```
flatpak override --user --filesystem=/veri/yolu io.github.vktx71.TefsirDefteri
```

Uygulama ayarları sandbox içinde
`~/.var/app/io.github.vktx71.TefsirDefteri/config/` altında tutulur.
Projeler ve indirilen tefsirler ise Belgeler dizininde durur; böylece
paket kaldırılsa bile içerik yerinde kalır.

## Flathub'a gönderim

Gönderimden önce tamamlanması gerekenler:

1. **Ekran görüntüsü.** `metainfo.xml` içindeki `screenshots` bloğu şu an
   yorumdadır. En az bir görüntü çekip depoya koyun (`docs/ekran/`), ham
   (raw) bağlantısını yazın ve bloğu yorumdan çıkarın.
2. **Sürüm etiketi.** `v0.7.0` etiketini ve GitHub sürümünü oluşturun.
3. **Doğrulama.** Şu iki denetim temiz geçmeli:

   ```
   appstreamcli validate packaging/flatpak/io.github.vktx71.TefsirDefteri.metainfo.xml
   desktop-file-validate packaging/flatpak/io.github.vktx71.TefsirDefteri.desktop
   flatpak run --command=flatpak-builder-lint org.flatpak.Builder \
       manifest packaging/flatpak/io.github.vktx71.TefsirDefteri.yml
   ```

4. **Kaynak bloğunu değiştirin.** Flathub, derlemenin yerel dizinden değil
   sabit bir sürümden yapılmasını ister. `tefsir-defteri` modülünün
   `sources` bloğu şununla değiştirilir:

   ```yaml
       sources:
         - type: git
           url: https://github.com/vktx71/tefsir-defteri.git
           tag: v0.7.0
           commit: <etiketin tam sha1 karmasi>
   ```

5. **Başvuru.** `github.com/flathub/flathub` deposunun `new-pr` dalına,
   manifest ve `python-bagimliliklari.json` dosyalarını içeren bir PR açın.
   Uygulama kimliği `io.github.vktx71.TefsirDefteri` olduğu için Flathub
   `github.com/vktx71/tefsir-defteri` deposunun sahipliğini doğrulamanızı
   ister; PR'ı o hesapla açmak yeterlidir.

Kabul edildikten sonra Flathub `flathub/io.github.vktx71.TefsirDefteri`
adıyla bir depo açar. Sonraki sürümlerde yalnızca o depodaki `tag` ve
`commit` değerleri güncellenir.
