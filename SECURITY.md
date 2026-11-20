# Güvenlik Politikası

## Desteklenen sürümler

Güvenlik düzeltmeleri yalnızca en son yayınlanan sürüm için yapılır.
Şu an desteklenen sürüm: 0.14.2.

## Açık bildirimi

Bir güvenlik açığı bulduysanız lütfen herkese açık bir hata kaydı
açmadan önce özel olarak bildirin:

- E-posta: veyselkaranitekgoz@gmail.com

Bildiriminize şunları eklerseniz inceleme hızlanır:

- Etkilenen sürüm ve işletim sistemi
- Sorunun nasıl tetiklendiği, mümkünse adım adım
- Beklenen ve gözlenen davranış
- Varsa örnek dosya veya istek

İlk yanıt için hedef süre bir haftadır. Düzeltme yayımlanana kadar
ayrıntıları herkese açık paylaşmamanızı rica ederiz.

## Güven sınırları

Uygulama şu girdileri **güvenilmez** kabul eder:

- Başkasından gelen proje dosyaları (`.tdp`)
- Kaynak sitelerden indirilen HTML içeriği
- Özel kapak olarak seçilen görseller

Bu girdiler için uygulanan korumalar:

- Proje dosyaları şemaya göre doğrulanır; bilinmeyen alanlar atılır,
  türler ve değer aralıkları denetlenir, boyut sınırlanır.
- Metin alanları HTML bağlamına yerleştirilmeden önce kaçışlanır.
- İndirilen HTML okuyucuya ve çıktılara verilmeden önce script,
  iframe, olay işleyicileri ve uzak kaynak başvurularından arındırılır.
- Gömülü tarayıcıda JavaScript ve yerel dosya erişimi kapalıdır.
- HTML çıktısı kısıtlayıcı bir Content Security Policy taşır; PDF
  motoru yalnızca gömülü `data:` kaynaklarını çözer.
- Ağ istekleri yalnızca yapılandırmadaki kaynak alan adlarına gider.
  Yönlendirmeler her adımda yeniden doğrulanır; loopback, özel ağ,
  link-local ve ayrılmış IP aralıkları IPv4 ve IPv6 için engellidir.
- Yanıt gövdeleri boyut sınırıyla akış halinde okunur.
- Proje adı dosya sistemi kimliğinden ayrılır; yazma hedefleri
  beklenen kök dizin içinde kalmaya zorlanır.
- Proje silme yalnızca uygulamanın oluşturduğu, sahiplik işaretçisi
  taşıyan dizinleri kaldırır.

## Kapsam dışı

- Kaynak sitelerin kendi güvenliği ve içerik doğruluğu
- Kullanıcının kendi makinesinde yönetici hakkıyla yaptığı değişiklikler
- Kurulum betiğinin çalıştırıldığı sistemin genel güvenliği

## Yayın öncesi kontrol listesi

Yeni bir sürüm yayımlanmadan önce:

1. `./venv/bin/python -m pytest tests -q` — tüm testler geçmeli
2. `./venv/bin/python -m compileall -q src` — derleme hatasız olmalı
3. `bash -n install.sh` ve `docker compose config --quiet`
4. `pip-audit` ile bağımlılık taraması
5. `constraints.txt` güncel `pip freeze` çıktısıyla eşleşmeli
6. Sürüm değiştiyse hash kilidi yenilenmeli:
   `./venv/bin/python packaging/hash_kilidi_uret.py` — üretilen
   `requirements-lock-linux.txt` ve `requirements-lock-tools-linux.txt`
   `install.sh` tarafından `--require-hashes` ile kullanılır
7. Depoda izlenen gizli anahtar, parola veya token bulunmadığı kontrolü
8. Sürüm numarası `pyproject.toml`, `README.md` ve git etiketinde tutarlı
