# Tefsir Dizini - Kapsamlı Test Stratejisi

## Proje Özeti
Tefsir Dizini, Kur'an-ı Kerim tefsirlerini indirip, düzenleyip, e-kitap olarak dışa aktaran masaüstü uygulamasıdır.

**Teknoloji Yığını:**
- PyQt6 (GUI)
- BeautifulSoup4 (HTML işleme)
- ebooklib (EPUB export)
- WeasyPrint (PDF export)
- Requests (İnternet istekleri)

## Test Senaryoları

### 1. Proje Yönetimi Testleri
**Amaç:** TDP proje dosyaları ve proje yaşam döngüsünün doğru çalışmasını test etmek

**Senaryolar:**
- ✓ Yeni proje oluşturma
- ✓ Proje açma/kapama
- ✓ Proje kaydedilme
- ✓ Ayah ekleme/çıkartma
- Tefsir sırası yönetimi
- Proje meta bilgileri güncelleme
- Proje doğrulama (veri bütünlüğü)

### 2. CLI Komutları Testleri
**Amaç:** Komut satırı arayüzünün tüm komutlarının doğru çalışmasını test etmek

**Senaryolar:**
- ✓ Sürüm bilgisi
- ✓ Yeni proje parametreleri
- ✓ Export parametreleri
- ✓ Cache komutları
- CLI bayrakları kombinasyonları
- Hatalı parametreleri işleme

### 3. HTML İşleme Testleri
**Amaç:** HTML'in EPUB/PDF için doğru şekilde işlenmesini test etmek

**Senaryolar:**
- ✓ Arapça metin sarma (rtl/dir)
- ✓ HTML sanitizasyonu
- ✓ Büyük HTML bölünmesi
- Özel karakterleri işleme
- Stil etiketlerini temizleme
- Bağlantıları işleme

### 4. İndirme Yönetimi Testleri
**Amaç:** Tefsir kaynaklarından indirme işlemlerini test etmek

**Senaryolar:**
- Bağlantı başarısı/başarısızlığı
- Cache yönetimi
- İndirme ilerlemesi takibi
- Hata işleme ve retry mekanizması
- Eş zamanlı indirleme

### 5. Export (Dışa Aktarma) Testleri
**Amaç:** Farklı formatlara export işlemlerini test etmek

**Senaryolar:**
- EPUB export fonksiyonelliği
- PDF export fonksiyonelliği
- HTML export fonksiyonelliği
- Kapak resmi ekleme
- İçindekiler oluşturma
- Meta bilgileri doğru işleme

### 6. Data Model Testleri
**Amaç:** Veri modeli ve yapısının doğru çalışmasını test etmek

**Senaryolar:**
- Ayah (verse) modeli
- Tefsir (tafsir) modeli
- Sure (surah) bilgileri
- Ayah sayıları doğruluğu

### 7. Dosya İşleme Testleri
**Amaç:** Dosya operasyonlarının güvenliğini ve doğruluğunu test etmek

**Senaryolar:**
- Dosya oluşturma/silme
- Yol yönetimi
- Ayarlar yükleme/kaydetme
- Kaynak dosyaları yükleme
- Klasör yapısı oluşturma

### 8. Tercih ve Ayarlar Testleri
**Amaç:** Kullanıcı ayarlarının doğru yönetilmesini test etmek

**Senaryolar:**
- Tema seçimi (dark/light)
- Dil ayarları
- Export tercihleri
- Proje ayarları
- Ayarları kaydet/yükle

## Test Kapsama Hedefleri

| Modül | Hedef Kapsama | Durum |
|-------|---------------|-------|
| core/project.py | 85% | 🟡 Kısmi |
| core/cache.py | 80% | 🔴 Yapılacak |
| core/downloader.py | 80% | 🔴 Yapılacak |
| core/exporter.py | 85% | 🔴 Yapılacak |
| utils/html_processor.py | 90% | 🟢 İyi |
| cli.py | 75% | 🟢 İyi |
| exporters/* | 80% | 🔴 Yapılacak |

## Test Çalıştırma Komutları

```bash
# Tüm testleri çalıştır
pytest tests/

# Kapsama raporu ile
pytest --cov=src tests/

# Belirli bir test dosyasını çalıştır
pytest tests/test_project.py -v

# İşaretlerle çalıştır
pytest -m "slow" tests/
```

## Entegrasyon Testleri

1. **Proje Oluştur → İndir → Export İş Akışı**
   - Yeni proje oluştur
   - Tefsir kaynağından ayetleri indir
   - EPUB olarak export et
   - PDF olarak export et
   - Dosyaların oluştuğunu doğrula

2. **CLI İş Akışı**
   - CLI ile yeni proje oluştur
   - Cache işlemlerini yönet
   - CLI ile export et

3. **Veri Bütünlüğü**
   - Proje kaydet/aç döngüsü
   - Verinin değişmediğini doğrula

## Performance Testleri

- Büyük projeler (1000+ ayah) yükleme zamanı
- Export işlemi zamanı
- İndirme hızı
- Bellek kullanımı

## Güvenlik Testleri

- Path traversal saldırıları
- Zararlı HTML injection
- Dosya sistemi erişim kontrolü
- Ayarlar doğrulama
