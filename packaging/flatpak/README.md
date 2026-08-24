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
| `depo_uret.sh` | Dağıtım için imzalı Flatpak deposu üretir |
| `depo_yayinla.sh` | Üretilen depoyu dağıtım deposuna yayınlar |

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

## Dağıtım: kendi depomuz

Paket Flathub üzerinden değil, projenin kendi Flatpak deposundan dağıtılır.
Depo, kod deposundan ayrı bir GitHub deposunda (`tefsir-defteri-depo`)
durur ve GitHub Pages ile yayınlanır; kullanıcılar onu bir kez ekler,
güncellemeler `flatpak update` ile gelir.

Paket yaklaşık 195 MB'dır. Bunun büyük bölümü okuma panelinin kullandığı
QtWebEngine (Chromium) motorudur; WebEngine kullanan her Flatpak bu
boyuttadır.

| | |
|---|---|
| Depo adresi | `https://vktx71.github.io/tefsir-defteri-depo/repo/` |
| Depo tanımı | `https://vktx71.github.io/tefsir-defteri-depo/tefsir-defteri.flatpakrepo` |
| Yayınlandığı depo | `vktx71/tefsir-defteri-depo` (her yayında tek commit, geçmiş tutulmaz) |

### Yeni sürüm yayınlama

```
./packaging/flatpak/depo_uret.sh
./packaging/flatpak/depo_yayinla.sh
```

Birinci betik paketi derler, GPG ile imzalar ve statik bir OSTree deposu
üretir. İmza anahtarı olarak git'in commit imzalama anahtarı kullanılır;
başka bir anahtar için `--anahtar KIMLIK` verin. Depoyu doğrulamak için
gereken ortak anahtar `.flatpakrepo` dosyasının içine gömülür, kullanıcı
tarafında ayrıca bir işlem gerekmez.

İkinci betik üretilen dizini `vktx71/tefsir-defteri-depo` deposuna iter.
Paket verisi yüz megabaytlar tuttuğu için kod deposunda tutulmaz; kodu
klonlayanın bunu indirmesi anlamsız olurdu. Uzak depo sürekli büyümesin
diye her yayın tek commit olarak yazılır ve dal zorla güncellenir.

İlk yayından önce `tefsir-defteri-depo` deposunun açılmış olması gerekir;
betik yoksa bunu söyler. İlk yayından sonra da o deponun
**Settings > Pages** bölümünde kaynak olarak `main / (root)` seçilir. Her
ikisi de bir kez yapılır.

### Kullanıcı tarafı

```
flatpak remote-add --if-not-exists tefsir-defteri \
    https://vktx71.github.io/tefsir-defteri-depo/tefsir-defteri.flatpakrepo
flatpak install tefsir-defteri io.github.vktx71.TefsirDefteri
```

Yayın dizininde ayrıca bu komutları gösteren bir kurulum sayfası
(`index.html`) üretilir.

### Otomatik yayın

`v` ile başlayan bir etiket itildiğinde
`.github/workflows/flatpak-yayin.yml` iş akışı yayını kendisi yapar.
Elle yapılacak bir şey kalmaz:

```bash
git tag -s v0.9.0 -m "..."
git push origin v0.9.0
```

İş akışı sırasıyla şunları yapar. Önce testleri koşar ve etiketin
`src/__init__.py` içindeki sürümle eşleştiğini doğrular; eşleşmezse
yayına geçmez. Sonra Flatpak araçlarını ve çalışma zamanını kurar, GPG
anahtarını içe aktarır, `depo_uret.sh` ile paketi derleyip imzalar ve
`depo_yayinla.sh --onayla` ile depoyu iter. Yani elle koşulan betiklerin
aynısını çağırır; ikinci bir kod yolu yoktur.

Yayını elle tetiklemek için Actions sekmesindeki **Run workflow**
düğmesi kullanılır; etiket adı sorulur.

#### Gereken depo sırları

`tefsir-defteri` deposunda **Settings > Secrets and variables >
Actions** altında iki sır tanımlanır:

| Sır | Ne konur |
|---|---|
| `FLATPAK_GPG_ANAHTARI` | Depoyu imzalayan GPG **gizli** anahtarı, zırhlı metin olarak |
| `DEPO_SSH_ANAHTARI` | `tefsir-defteri-depo` deposuna yazma yetkisi olan dağıtım anahtarının gizli yarısı |

GPG anahtarını dışa aktarmak için:

```bash
gpg --armor --export-secret-keys ANAHTAR_KIMLIGI
```

Anahtar parolasız olmalıdır; koşucuda parola soracak bir arayüz yoktur.

Dağıtım anahtarını üretmek ve tanıtmak için:

```bash
ssh-keygen -t ed25519 -N "" -C "tefsir-defteri yayin" -f ~/.ssh/td-yayin
gh repo deploy-key add ~/.ssh/td-yayin.pub \
    --repo vktx71/tefsir-defteri-depo --title "Actions yayin" --allow-write
```

Sonra `~/.ssh/td-yayin` dosyasının içeriği `DEPO_SSH_ANAHTARI` sırrına
konur. Dağıtım anahtarı yalnızca o tek depoya yazabilir; hesabın
tamamına erişen bir belirteç kullanmaya gerek yoktur.

#### İmza anahtarı değişirse

Depoyu daha önce ekleyen kullanıcıların `flatpak update` komutu imza
doğrulamasında kalır ve güncelleme gelmez. Anahtarı değiştirmek
gerekirse kullanıcıların uzak depoyu silip yeniden eklemesi gerekir:

```bash
flatpak remote-delete tefsir-defteri
flatpak remote-add --if-not-exists tefsir-defteri \
    https://vktx71.github.io/tefsir-defteri-depo/tefsir-defteri.flatpakrepo
```

Bu yüzden imza anahtarını bir kez seçip sabit tutmak gerekir.

#### Betiklerin ortam değişkenleri

İş akışı betiklere şu değişkenlerle seslenir; elle de kullanılabilirler:

| Değişken | Ne işe yarar |
|---|---|
| `TD_IMZA_ANAHTARI` | İmza anahtarı; `--anahtar` verilmediğinde kullanılır |
| `TD_UZAK_DEPO` | Yayın hedefi; SSH adresi vermek için |
| `TD_SURUM` | Commit mesajındaki sürüm; `git describe` yerine |

### Sürüm öncesi denetimler

Zorunlu değildir ama meta verinin sağlığını gösterir:

```
appstreamcli validate packaging/flatpak/io.github.vktx71.TefsirDefteri.metainfo.xml
desktop-file-validate packaging/flatpak/io.github.vktx71.TefsirDefteri.desktop
```

`metainfo.xml` içindeki `screenshots` bloğu şu an yorumdadır. Kendi
depomuzda ekran görüntüsü zorunlu değil; yine de eklenirse yazılım
merkezlerinde depo eklendikten sonra görünür.

### İleride Flathub düşünülürse

Manifest olduğu gibi kullanılabilir; yalnızca `tefsir-defteri` modülünün
`sources` bloğu yerel dizin yerine sabit bir sürüme bağlanır:

```yaml
    sources:
      - type: git
        url: https://github.com/vktx71/tefsir-defteri.git
        tag: v0.8.0
        commit: <etiketin tam sha1 karmasi>
```
