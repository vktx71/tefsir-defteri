# Tefsir Defteri

Kur'an-ı Kerim tefsirlerini çeşitli çevrimiçi kaynaklardan indirip
düzenleyen ve EPUB, PDF veya HTML e-kitap olarak dışa aktaran bir
masaüstü uygulaması.

Sürüm: 0.7.0 — Lisans: GPL-3.0-only

## Ne işe yarar

Bir çalışma seçersiniz: hangi sureler ve ayetler, hangi tefsirler.
Uygulama bu içeriği kaynak sitelerden indirir, yerel bir önbellekte
saklar ve okuma panelinde gösterir. Çalışmanızı tek bir proje dosyası
olarak kaydeder, istediğinizde e-kitap olarak dışa aktarırsınız.

Yedi kaynak ve elli sekiz tefsir tanımlıdır. Kaynak kapsamı Ehl-i
Sünnet külliyatıdır; ayrıntılar `kaynaklar.md` dosyasındadır.

## Kurulum

### Linux

Depoyu indirdikten sonra kurulum betiğini çalıştırın:

```
./install.sh
```

Betik sistem kütüphanelerini kurar, `/opt` altında bir sanal ortam
oluşturur ve Python bağımlılıklarını `requirements-lock-linux.txt`
içindeki sürüm ve sha256 özetlerine göre (`--require-hashes`) kurar;
kilit dosyası yoksa `constraints.txt` sürüm kilidine düşer. Masaüstü
kısayolu da eklenir.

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

## Desteklenen platformlar

Linux üzerinde geliştirilir ve test edilir. Windows ve macOS'ta
çalışması beklenir ancak düzenli olarak test edilmez. Python 3.11
veya üzeri gerekir.

## Veri ve gizlilik

Uygulama yalnızca yapılandırmada tanımlı tefsir kaynaklarına bağlanır.
Telemetri toplamaz, veri göndermez. İndirilen içerik ve projeleriniz
yalnızca kendi makinenizde tutulur:

- Projeler: seçtiğiniz dizin, varsayılan olarak `~/Belgeler`
- Önbellek: `~/.cache/tefsir-defteri`
- Ayarlar: `~/.config/tefsir-defteri`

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
