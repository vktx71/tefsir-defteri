# Tefsir Defteri

Kur'an-ı Kerim tefsirlerini çeşitli çevrimiçi kaynaklardan indirip
düzenleyen ve EPUB, PDF veya HTML e-kitap olarak dışa aktaran bir
masaüstü uygulaması.

Sürüm: 0.17.0 — Lisans: GPL-3.0-only

## Belgeler

Kurulum, kullanım adımları, sık sorulan sorular ve yapay zeka ajanları
için kılavuz: <https://vktx71.github.io/tefsir-defteri/> (kaynağı `docs/`
klasöründedir).

## Ne işe yarar

Bir çalışma seçersiniz: hangi sureler ve ayetler, hangi tefsirler.
Uygulama bu içeriği kaynak sitelerden indirir, yerel bir önbellekte
saklar ve okuma panelinde gösterir. Çalışmanızı tek bir proje dosyası
olarak kaydeder, istediğinizde e-kitap olarak dışa aktarırsınız.

On kaynak ve yüz on sekiz tefsir tanımlıdır; Türkçe, Arapça ve İngilizce
yanında Urduca, Bengalce, Rusça ve Kürtçe tefsirler de vardır. Kaynak kapsamı Ehl-i
Sünnet külliyatıdır; ayrıntılar `kaynaklar.md` dosyasındadır.

## Kurulum

### Linux (Flatpak)

Uygulama Flatpak olarak, projenin kendi deposundan dağıtılır. Depoyu bir
kez ekleyin, güncellemeler `flatpak update` ile gelir:

```
flatpak remote-add --if-not-exists tefsir-defteri \
    https://vktx71.github.io/tefsir-defteri-depo/tefsir-defteri.flatpakrepo
flatpak install tefsir-defteri io.github.vktx71.TefsirDefteri
flatpak run io.github.vktx71.TefsirDefteri
```

Depo GPG ile imzalanmıştır; doğrulama için gereken ortak anahtar depo
tanımının içindedir.

Uygulama KDE çalışma zamanını (`org.kde.Platform` 6.11) kullanır; bu
çalışma zamanı Flathub'dan gelir. Sisteminizde Flathub deposu ekli
değilse kurulumdan önce ekleyin:

```
flatpak remote-add --if-not-exists flathub \
    https://dl.flathub.org/repo/flathub.flatpakrepo
```

Kaynaktan derleyerek kurmak için:

```
./packaging/flatpak/kur.sh
```

Betik gerekli çalışma zamanını ve SDK'yı kurar, paketi derler ve
kullanıcı düzeyinde (yönetici yetkisi istemeden) kurar. Ayrıntılar ve
izinler `packaging/flatpak/README.md` dosyasındadır.

### Linux (kaynaktan kurulum betiği)

Flatpak kullanmak istemeyenler için Arch tabanlı sistemlerde:

```
./install.sh
```

Betik sistem kütüphanelerini kurar, `/opt` altında bir sanal ortam
oluşturur ve Python bağımlılıklarını `requirements-lock-linux.txt`
içindeki sürüm ve sha256 özetlerine göre (`--require-hashes`) kurar;
kilit dosyası yoksa `constraints.txt` sürüm kilidine düşer. Masaüstü
kısayolu da eklenir.

### Windows

[Yayınlar sayfasından](https://github.com/vktx71/tefsir-defteri/releases/latest)
`TefsirDefteri-<sürüm>-Kurulum.exe` dosyasını indirip çalıştırın. Kurulum
kullanıcı hesabına yapılır, yönetici izni istemez; eski sürüm varsa
üstüne yazar.

Kurulum dosyası imzalı olmadığı için Windows SmartScreen ilk
çalıştırmada uyarı gösterebilir: "Ek bilgi" ve ardından "Yine de
çalıştır" seçin.

Uygulama açılışta yeni sürüm olup olmadığını GitHub üzerinden denetler;
varsa sorar, onaylarsanız indirip kurar ve kendini yeniden başlatır.
Denetim Araçlar, Uygulama Ayarları'ndan kapatılabilir; Yardım
menüsünden elle de yapılabilir.

PDF dışa aktarımı için gereken Pango kütüphaneleri pakete gömülüdür.
Komut satırı kullanımı için kurulum dizinindeki `tefsir-defteri-cli.exe`
kullanılır.

Kaynaktan çalıştırmak isteyenler için (Python 3.11 veya üzeri):

```
py -m venv venv
venv\Scripts\pip install -e . -c constraints.txt
venv\Scripts\python -m src.main
```

Bu yolda PDF için Pango ayrıca kurulmalıdır: [MSYS2](https://www.msys2.org/)
kurup MSYS2 kabuğunda `pacman -S mingw-w64-x86_64-pango` çalıştırın.
Kurulmazsa yalnızca PDF dışa aktarımı hata verir; EPUB ve HTML çalışır.

Windows'ta veriler şu konumlarda tutulur:

- Ayarlar: `%APPDATA%\tefsir-defteri`
- Projeler ve indirilen tefsirler: Belgeler klasörünüz (OneDrive'a
  yönlendirilmişse orası)

### Geliştirme ortamı

Kardeş konteyner yöntemiyle:

```
docker compose up -d
docker compose exec dev conda env create -f environment.yml --prefix ./venv
docker compose exec dev ./venv/bin/python -m pytest tests -q
```

VS Code kullanıyorsanız `.devcontainer` yapılandırması aynı imajı
kullanır. Konteyner imajı PyQt6 WebEngine ve WeasyPrint için gereken
sistem kütüphanelerini içerir.

## Kullanım

Grafik arayüz:

```
tefsir-defteri
```

Komut satırı (betiklerden veya yapay zekâ ajanlarından kullanmak için):

```
tefsir-defteri new --name "Bakara Calismasi" \
    --ayahs "2:1-20" --tafsirs "001-001,001-003"
tefsir-defteri project download --project <proje.tdp>
tefsir-defteri export --project <proje.tdp> --format epub
```

Tüm komutlar için `tefsir-defteri -h`.

Kendi diskinizdeki tefsir deposunu da kaynak olarak ekleyebilirsiniz
(Ayarlar penceresindeki "Yerel kaynak ekle" ya da `tefsir-defteri kaynak
ekle --yerel /yol/depo`). Depo, kökünde `tefsir-kunye.json` bulunan ve
ayetleri `<dizin>/<sure>/<ayet>.htm` düzeninde tutan bir klasördür; metin
diskinizde kalır, uygulama yalnız okur. Ayrıntı `tefsir-defteri manual`.

## Desteklenen platformlar

Linux üzerinde geliştirilir; Linux ve Windows'ta her sürüm test edilir.
Linux için Flatpak ve kaynaktan kurulum, Windows için kurulum paketi
yayımlanır. macOS için paket yoktur; kaynaktan çalışması beklenir ama
test edilmez. Kaynaktan çalıştırmak için Python 3.11 veya üzeri gerekir.

## Veri ve gizlilik

Uygulama yalnızca yapılandırmada tanımlı tefsir kaynaklarına bağlanır.
Tek istisna Windows paketindeki güncelleme denetimidir: açılışta
api.github.com adresine en son sürümü sorar; istekte uygulamanın sürüm
numarası yer alır. Bu denetim Uygulama Ayarları'ndan kapatılabilir.
Telemetri toplamaz, kişisel veri göndermez. İndirilen içerik ve projeleriniz
yalnızca kendi makinenizde tutulur:

- Projeler: seçtiğiniz dizin, varsayılan olarak belgeler klasörünüzün
  altında `Tefsir Defteri Projeleri`
- İndirilen tefsirler: belgeler klasörünüzün altında
  `Tefsir Defteri Kaynaklar`
- Ayarlar: Linux'ta `~/.config/tefsir-defteri`, Windows'ta
  `%APPDATA%\tefsir-defteri`

Belgeler klasörünün yeri işletim sisteminden okunur: Linux'ta
xdg-user-dirs ayarından, Windows'ta kayıt defterinden. Böylece klasörünüz
taşınmış ya da OneDrive'a yönlendirilmişse doğru yer bulunur.

İndirilen tefsirler bilerek `~/.cache` altında tutulmaz: orası sistem
temizlik araçlarının sildiği bir yerdir ve içeriğin silinmesi saatler
süren bir yeniden indirme demektir. Belgeler altındaki konum hem göze
görünür hem de yedeklemeye dahil olur. Kendi konumunuzu seçmek
isterseniz ayarlardan değiştirebilirsiniz.

Flatpak sürümünde ayarlar
`~/.var/app/io.github.vktx71.TefsirDefteri/config/` altına, projeler ve
indirilen tefsirler yine Belgeler dizinine yazılır.

## Bilinen sınırlar

- Kaynak siteler değişirse indirme ayrıştırıcıları güncelleme gerektirir.
- Bazı kaynaklar HTTPS sertifikası sunmaz; bu kaynaklar yapılandırmada
  ayrıca işaretlidir.
- İndirilen metinlerin doğruluğu kaynak siteye bağlıdır. Dinî içerik
  kullanırken metni asıl kaynağıyla karşılaştırmanız önerilir.

## Paylaşılan proje dosyaları

Başkasından gelen bir `.tdp` dosyası güvenilmez veri olarak işlenir:
şema doğrulaması yapılır, metin alanları kaçışlanır, kapak görseli
proje dizinine kapsamlanır ve boyut sınırları uygulanır. Yine de
tanımadığınız kaynaklardan gelen dosyaları açarken dikkatli olun.

## Güvenlik

Güvenlik açığı bildirimi için `SECURITY.md` dosyasına bakın.

## Katkı

Hata bildirimi ve öneriler için depo üzerinden iletişime geçin.
Kod değişikliklerinde testlerin geçmesi beklenir:

```
./venv/bin/python -m pytest tests -q
```
