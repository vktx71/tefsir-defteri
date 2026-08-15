# Tefsir Defteri - Proje Geliştirme Promptu

## Proje Özeti

**Tefsir Defteri**, Kur'an-ı Kerim tefsirlerini çeşitli kaynaklardan indirip, düzenleyip, EPUB/PDF/HTML formatında e-kitap olarak dışa aktaran bir masaüstü uygulamasıdır. PyQt6 ile geliştirilecek, Windows/Linux/macOS'ta çalışacaktır.

## Geliştirme Talimatları

- Projeyi aşamalara bölerek geliştir. Her aşamayı `targets.txt` dosyasına yaz. Bir aşamayı tamamladığında durağını bildir ve onay bekle.
- SOLID prensipleri, uzun vadeli sürdürülebilirlik. Yeni tefsir kaynakları ve export formatları kolayca eklenebilmeli.
- Tüm stringler `i18n/tr.py`'den gelmeli (şu an sadece Türkçe).
- Tüm dosya I/O'da `encoding='utf-8'` kullan.
- Lisans: GPL-3.0
- Varsayılan tema: Koyu

## Teknoloji Stack

- **Python:** 3.11+
- **GUI:** PyQt6
- **Okuma Paneli:** QWebEngineView (Arapça/RTL rendering için)
- **HTML İşleme:** BeautifulSoup4, lxml
- **EPUB:** ebooklib
- **PDF:** WeasyPrint
- **HTTP:** requests
- **Kapak Oluşturma:** Pillow

## Modül Yapısı

```
tefsir-defteri/
├── src/
│   ├── __init__.py
│   ├── main.py                    # Uygulama giriş noktası
│   ├── cli.py                     # CLI arayüzü
│   │
│   ├── core/
│   │   ├── __init__.py
│   │   ├── project.py             # Proje yönetimi (oluştur, aç, kaydet)
│   │   ├── downloader.py          # İndirme yöneticisi
│   │   ├── exporter.py            # Export yöneticisi (abstract)
│   │   └── cache.py               # Önbellek yönetimi
│   │
│   ├── sources/
│   │   ├── __init__.py
│   │   ├── base.py                # Abstract base class
│   │   └── tefsirsitesi.py        # tefsirsitesi.com kaynağı (ID: 001)
│   │
│   ├── exporters/
│   │   ├── __init__.py
│   │   ├── base.py                # Abstract base class
│   │   ├── epub_exporter.py
│   │   ├── pdf_exporter.py        # WeasyPrint tabanlı
│   │   └── html_exporter.py
│   │
│   ├── gui/
│   │   ├── __init__.py
│   │   ├── main_window.py
│   │   ├── project_wizard.py      # Proje oluşturma sihirbazı
│   │   ├── settings_dialog.py     # Uygulama ayarları
│   │   ├── project_settings_dialog.py  # Proje ayarları (Dosya menüsünden)
│   │   ├── download_dialog.py
│   │   ├── export_dialog.py
│   │   ├── tree_view.py           # Sol panel + toolbar
│   │   ├── reader_panel.py        # Sekmeli, bölünebilir okuma paneli
│   │   ├── tafsir_manager_dialog.py  # Tefsir ekle/çıkar dialog
│   │   ├── ayah_manager_dialog.py    # Ayet ekle/çıkar dialog
│   │   ├── themes.py
│   │   └── widgets/
│   │       ├── __init__.py
│   │       └── tab_widget.py      # Sekme yönetimi widget
│   │
│   ├── utils/
│   │   ├── __init__.py
│   │   ├── html_processor.py      # HTML temizleme, Arapça etiketleme
│   │   ├── cover_generator.py     # Kapak oluşturma (Pillow)
│   │   ├── text_utils.py
│   │   └── file_utils.py
│   │
│   └── i18n/
│       ├── __init__.py
│       └── tr.py
│
├── config/
│   ├── kaynaklar.json
│   ├── tefsirler.json
│   └── sureler.json
│
├── resources/
│   ├── icons/
│   ├── styles/
│   └── cover.png                  # Kapak şablonu (projeye önceden eklenecek)
│
├── tests/
├── packaging/
├── pyproject.toml
├── setup.py
├── LICENSE
├── README.md
└── .gitignore
```

---

## Veri Yapıları

### config/kaynaklar.json

```json
{
  "001": {
    "id": "001",
    "name": "Tefsir Sitesi",
    "url_pattern": "http://www.tefsirsitesi.com/Veri/Tefsir/T{tefsir_no:03d}/Turkce/{sure_no:03d}/{ayet_no:03d}.htm",
    "language": "tr",
    "requires_iframe_extraction": true,
    "iframe_name": "SolTefsir",
    "file_extensions": [".htm", ".html"],
    "request_delay": [3, 7],
    "enabled": true
  }
}
```

### config/tefsirler.json

```json
{
  "001-001": {
    "id": "001-001",
    "source_id": "001",
    "source_tefsir_id": "001",
    "name": "Beydâvî Tefsiri",
    "author": "Kâdı Beydâvî",
    "language": "tr",
    "complete": true
  },
  "001-002": {
    "id": "001-002",
    "source_id": "001",
    "source_tefsir_id": "002",
    "name": "Celâleyn Tefsiri",
    "author": "Celâleddin el-Mahallî, Celâleddin es-Süyûtî",
    "language": "tr",
    "complete": true
  },
  "001-003": {
    "id": "001-003",
    "source_id": "001",
    "source_tefsir_id": "003",
    "name": "Ebussuûd Tefsiri",
    "author": "Ebussuûd Efendi",
    "language": "tr",
    "complete": true
  },
  "001-004": {
    "id": "001-004",
    "source_id": "001",
    "source_tefsir_id": "004",
    "name": "Ed-Dürrü'l-Mensûr",
    "author": "İmam Süyûtî",
    "language": "tr",
    "complete": true
  },
  "001-005": {
    "id": "001-005",
    "source_id": "001",
    "source_tefsir_id": "005",
    "name": "Zâdü'l-Mesîr",
    "author": "İbnü'l-Cevzî",
    "language": "tr",
    "complete": true
  },
  "001-006": {
    "id": "001-006",
    "source_id": "001",
    "source_tefsir_id": "006",
    "name": "Fahreddin Râzî Tefsiri",
    "author": "Fahreddin er-Râzî",
    "language": "tr",
    "complete": true
  },
  "001-007": {
    "id": "001-007",
    "source_id": "001",
    "source_tefsir_id": "007",
    "name": "Kurtubî Tefsiri",
    "author": "İmam Kurtubî",
    "language": "tr",
    "complete": true
  },
  "001-008": {
    "id": "001-008",
    "source_id": "001",
    "source_tefsir_id": "008",
    "name": "Medârik / Nesefî Tefsiri",
    "author": "Nesefî",
    "language": "tr",
    "complete": true
  },
  "001-009": {
    "id": "001-009",
    "source_id": "001",
    "source_tefsir_id": "009",
    "name": "Rûhu'l-Beyân Tefsiri",
    "author": "İsmail Hakkı Bursevî",
    "language": "tr",
    "complete": true
  },
  "001-010": {
    "id": "001-010",
    "source_id": "001",
    "source_tefsir_id": "010",
    "name": "Semerkandî Tefsiri",
    "author": "Ebü'l-Leys es-Semerkandî",
    "language": "tr",
    "complete": true
  },
  "001-011": {
    "id": "001-011",
    "source_id": "001",
    "source_tefsir_id": "011",
    "name": "Taberî Tefsiri",
    "author": "İmam Taberî",
    "language": "tr",
    "complete": true
  },
  "001-012": {
    "id": "001-012",
    "source_id": "001",
    "source_tefsir_id": "012",
    "name": "Elmalılı Tefsiri (Asıl)",
    "author": "Elmalılı Muhammed Hamdi Yazır",
    "language": "tr",
    "complete": true
  },
  "001-013": {
    "id": "001-013",
    "source_id": "001",
    "source_tefsir_id": "013",
    "name": "Elmalılı Tefsiri (Sadeleştirilmiş)",
    "author": "Elmalılı Muhammed Hamdi Yazır",
    "language": "tr",
    "complete": true
  }
}
```

### config/sureler.json

114 surenin tamamını içeren JSON dizisi:
```json
[
  {"no": 1, "name": "Fâtiha", "ayah_count": 7, "revelation": "mekki"},
  {"no": 2, "name": "Bakara", "ayah_count": 286, "revelation": "medeni"},
  ...
  {"no": 114, "name": "Nâs", "ayah_count": 6, "revelation": "mekki"}
]
```
Tüm 114 sureyi doğru ayet sayılarıyla oluştur.

---

## Proje Dosyası (.tdp)

TDP dosyası JSON formatında projenin tüm durumunu tutar:

```json
{
  "version": "1.0",
  "name": "Fatiha Suresi Çalışması",
  "description": "Fatiha suresinin tüm tefsirleri",
  "created_at": "2025-02-04T12:00:00Z",
  "updated_at": "2025-02-04T14:30:00Z",
  "grouping_mode": "tafsir_based",
  "cover_settings": {
    "type": "auto",
    "custom_path": null
  },
  "ayahs": [
    {"surah": 1, "ayah": 1},
    {"surah": 1, "ayah": 2}
  ],
  "tafsirs": ["001-001", "001-006", "001-012"],
  "tafsir_order": ["001-001", "001-006", "001-012"],
  "ignores": {
    "001-001": {
      "3": ["5", "10"],
      "108": "*"
    }
  },
  "ui_state": {
    "panels": [
      {
        "id": "panel-1",
        "orientation": "horizontal",
        "tabs": [
          {"surah": 1, "ayah": 1, "tafsir": "001-012", "active": true},
          {"surah": 1, "ayah": 2, "tafsir": "001-001", "active": false}
        ]
      }
    ]
  },
  "export_settings": {
    "pdf": {
      "include_cover": true,
      "include_toc": true,
      "font_size": 12
    },
    "epub": {
      "include_cover": true
    },
    "html": {
      "include_toc": true
    },
    "last_format": "epub"
  }
}
```

### TDP alanları açıklama:

- **grouping_mode**: `"tafsir_based"` veya `"ayah_based"`. Treeview yapısını ve export sıralamasını belirler.
  - `tafsir_based`: Tefsir > Sure > Ayet hiyerarşisi. Örn: Beydâvî > Kevser > Ayet 1, Ayet 2...
  - `ayah_based`: Sure > Ayet > Tefsir hiyerarşisi. Örn: Kevser > Ayet 1 > Beydâvî, Celaleyn...
- **cover_settings.type**: `"auto"` → resources/cover.png şablonu üzerine proje adı/açıklama yazılarak oluşturulur. `"custom"` → kullanıcının yüklediği dosya kullanılır.
- **ignores**: Tefsir bazlı yoksayma. Key = tefsir ID, value = { sure_no: [ayet_no listesi] veya "*" (tüm sure) }. Yoksayılan ayetler treeview'da ve export çıktılarında gösterilmez.
- **ui_state.panels**: Açık panellerin ve sekmelerinin durumu. Proje kapatılıp açıldığında kaldığı yerden devam eder.

---

## Dizin Yapıları

### Önbellek
```
~/.cache/tefsir-defteri/
└── sources/
    └── 001/
        └── tefsirs/
            └── 001/           # Sure no
                └── 001/       # Tefsir no (kaynak içi)
                    ├── 001.html
                    ├── 002.html
                    └── ...
```

### Proje Dizini
```
~/Belgeler/Tefsir Defteri Projeleri/
└── ProjeAdı/
    ├── ProjeAdı.tdp
    ├── auto_cover.png         # Otomatik oluşturulan kapak
    ├── custom_cover.png       # Kullanıcı yüklediyse
    └── exports/
        ├── ProjeAdı.epub
        ├── ProjeAdı.pdf
        └── ProjeAdı.html
```

### Uygulama Ayarları
```
~/.config/tefsir-defteri/
├── settings.json
└── recent_projects.json
```

**settings.json:**
```json
{
  "theme": "dark",
  "language": "tr",
  "default_project_dir": "~/Belgeler/Tefsir Defteri Projeleri",
  "cache_dir": "~/.cache/tefsir-defteri",
  "window_geometry": {
    "x": 100, "y": 100,
    "width": 1200, "height": 800,
    "maximized": false
  }
}
```

**recent_projects.json:**
```json
{
  "projects": [
    {
      "path": "/home/user/.../Fatiha/Fatiha.tdp",
      "name": "Fatiha Suresi Çalışması",
      "last_opened": "2025-02-04T14:30:00Z"
    }
  ],
  "max_recent": 10
}
```

---

## Sınıf Tasarımları

### sources/base.py

```python
from abc import ABC, abstractmethod
from typing import Optional, List, Dict
from dataclasses import dataclass

@dataclass
class TafsirContent:
    surah: int
    ayah: int
    tafsir_id: str
    html_content: str
    exists: bool = True
    error: Optional[str] = None

class BaseSource(ABC):
    @property
    @abstractmethod
    def source_id(self) -> str: pass

    @property
    @abstractmethod
    def name(self) -> str: pass

    @property
    @abstractmethod
    def language(self) -> str: pass

    @abstractmethod
    def get_available_tafsirs(self) -> List[Dict]: pass

    @abstractmethod
    def download_ayah(self, surah: int, ayah: int, tafsir_id: str) -> TafsirContent: pass

    @abstractmethod
    def check_ayah_exists(self, surah: int, ayah: int, tafsir_id: str) -> bool: pass
```

### exporters/base.py

```python
from abc import ABC, abstractmethod
from typing import Optional
from pathlib import Path

class BaseExporter(ABC):
    @property
    @abstractmethod
    def format_name(self) -> str: pass

    @property
    @abstractmethod
    def file_extension(self) -> str: pass

    @abstractmethod
    def export(self, project, output_path: Path, **options) -> bool: pass
```

---

## Karakter Encoding (KRİTİK)

tefsirsitesi.com'da karakter encoding sorunu var. Response encoding'i otomatik algılama güvenilmez. Şu yaklaşımı uygula:

1. Response'u raw bytes olarak al.
2. Sırayla şu encoding'leri dene: `utf-8`, `windows-1254`, `iso-8859-9`, `latin-1`.
3. Hangisi hatasız decode ediyorsa onu kullan.
4. Türkçe karakterleri doğrulama testi yap (ş, ğ, ı, ö, ü, ç, İ harflerinin varlığını kontrol et).
5. Doğru encoding'i bulduktan sonra bu bilgiyi kaynak config'ine kaydet, sonraki isteklerde tekrar deneme.

---

## Kritik İşlevler

### HTML İşleme (utils/html_processor.py)

```python
def wrap_arabic_text(soup):
    """
    Arapça metinleri <span lang='ar' dir='rtl'> ile sar.
    Unicode aralığı: U+0600 - U+06FF
    TTS uyumluluğu için kritik.
    """

def sanitize_html_for_epub(soup):
    """
    EPUB validasyonu için HTML temizle:
    - Yasaklı etiketler: <font>, <center> → kaldır
    - Yasaklı özellikler: align, bgcolor, border, face, size, color → kaldır
    - Tüm id özelliklerini kaldır
    - Linkleri unwrap et
    - xmlns="http://www.w3.org/1999/xhtml" ekle
    """

def split_large_html(html_content, max_chars=43758):
    """
    Büyük HTML'leri mobil cihazlar için parçala.
    max_chars = A5 sayfa karakter tahmini × 15
    Bölme noktası: <p>, <div> gibi blok element sınırları.
    Bir elementi ortadan bölme, her zaman etiket kapanışından sonra böl.
    """
```

### Kapak Oluşturma (utils/cover_generator.py)

Proje kök dizinindeki `resources/cover.png` şablonu üzerine Pillow ile proje adı ve açıklaması yazılır.

```
Yazı Alanı (ROI) - Oransal koordinatlar:
  Sol: W * 0.30    Sağ: W * 0.70
  Üst: H * 0.30    Alt: H * 0.68

Yazı rengi: RGB(62, 39, 35) - Koyu sepya/kahve (mürekkep etkisi)

Font arama sırası:
  1. Proje dizininde font.ttf varsa onu kullan
  2. Sistemde "Amiri" fontu varsa onu kullan
  3. Sistemde "Crimson Text" varsa onu kullan
  4. DejaVu Serif / Liberation Serif (fallback)

Font boyutu: Dinamik. Metin alana sığacak en büyük boyut.
Satır kaydırma (word wrap) uygula, asla taşmasın.
Türkçe + Arapça karakter desteği: ş, İ, ı, ğ, ü, ö, ç, â, î, û
Metin hem dikey hem yatay olarak ROI'nin ortasına hizalansın.
```

### Dosya Uzantısı Kontrolü

Bazı tefsirler `.htm`, bazıları `.html`. Önbellekte arama yaparken her ikisini de dene.

### Eksik Tefsir Yönetimi

Eksik tefsir dosyası için placeholder HTML göster: "Bu tefsirde ilgili ayet bulunmamaktadır." Uygulamayı çökertme.

### 000.html Dosyaları

Sure tefsirinin tamamını içerir. İndirme ve kullanma. Her ayet için ayrı dosya kullan.

---

## GUI Tasarımı

### Uygulama İlk Açılışı

Program ilk çalıştığında gerekli fontların (Arapça rendering, kapak oluşturma) sistemde yüklü olup olmadığını kontrol et. Eksik varsa kullanıcıya bilgi ver.

### Ana Pencere Düzeni

```
┌─────────────────────────────────────────────────────────────────┐
│ Dosya   Düzenle   Görünüm   Araçlar   Yardım                   │
├─────────────┬───────────────────────────────────────────────────┤
│ [Treeview]  │  [Sekmeli Okuma Paneli(leri)]                     │
│ ┌─────────┐ │  ┌──────┬──────┬──────┐                           │
│ │ Toolbar │ │  │ Skm1 │ Skm2 │ Skm3 │ ...                      │
│ │ (ikonlu)│ │  ├──────┴──────┴──────┤                           │
│ ├─────────┤ │  │                    │                           │
│ │         │ │  │  Tefsir İçeriği    │                           │
│ │ Ağaç    │ │  │  (QWebEngineView)  │                           │
│ │ yapısı  │ │  │                    │                           │
│ │         │ │  │                    │                           │
│ └─────────┘ │  └────────────────────┘                           │
├─────────────┴───────────────────────────────────────────────────┤
│ Durum Çubuğu                                                    │
└─────────────────────────────────────────────────────────────────┘
```

Proje açıldığında okuma alanında karşılama mesajı ve proje kapak fotosu (minimal) gösterilir.

### Treeview Sol Panel

Gruplama moduna göre hiyerarşi değişir:

**Tefsir bazlı (tafsir_based):**
```
▼ Beydâvî Tefsiri
  ▼ Fâtiha
    ├─ Ayet 1
    ├─ Ayet 2
    └─ ...
  ▼ Bakara
    ├─ Ayet 1
    └─ ...
▼ Celâleyn Tefsiri
  └─ ...
```

**Ayet bazlı (ayah_based):**
```
▼ Fâtiha
  ▼ Ayet 1
    ├─ Beydâvî Tefsiri
    ├─ Celâleyn Tefsiri
    └─ ...
  ▼ Ayet 2
    └─ ...
▼ Bakara
  └─ ...
```

#### Treeview Toolbar (sadece ikonlar, metin yok)

- Gruplama modu değiştir butonu (sol üstte)
- Tefsir ekle/çıkar butonu
- Ayet ekle/çıkar butonu

#### Treeview Etkileşimleri

- **Çift sol tık (yaprak elemanda):** Aktif paneldeki aktif sekmede aç
- **Sağ tık:** Bağlam menüsü (gruplama moduna göre değişir, detaylar aşağıda)
- Sağ tık menüsü sadece yaprak olmayan (parent) ögelerde ve root elemanlarda gösterilir. Yaprak elemanlarda sağ tık menüsü yok.

#### Sağ Tık Menüleri (gruplama moduna göre)

**Tefsir bazlı gruplama:**
| Öge | Menü Seçenekleri |
|-----|-----------------|
| Tefsir (root) | "XXX Tefsirini projeden çıkar" |
| Sure | "Bu sureyi XXX tefsiri için yoksay" |

**Ayet bazlı gruplama:**
| Öge | Menü Seçenekleri |
|-----|-----------------|
| Sure (root) | "Bu sureyi projeden çıkar" |
| Ayet | "Bu ayeti XXX tefsiri için yoksay" (alt menüde tefsir listesi) |

### Sekme/Panel Sistemi

- Sekmeler açılabilir, kapatılabilir, sırası değiştirilebilir (sürükleme ile).
- Okuma alanı yatay veya dikey olarak bölünebilir (Görünüm > Paneli Böl).
- Sekmeler paneller arasında taşınabilir.
- Bir paneldeki tüm sekmeler kapatılırsa o panel otomatik silinir.
- Boş panelde de panel kapatma butonu olmalı (kullanıcı eklediği panelden vazgeçebilir).
- Açılan/kapatılan paneller ve sekmeler anında TDP dosyasına yazılır.
- Tıklanan sekmenin paneli aktif panel olur.

### Menü Yapısı

**Dosya:**
- Yeni Proje... (Ctrl+N)
- Proje Aç... (Ctrl+O)
- Son Projeler >
- ---
- Kaydet (Ctrl+S)
- ---
- Proje Ayarları... → Proje ayarları dialog'unu açar
- ---
- Kapat
- Çıkış (Ctrl+Q)

**Düzenle:**
- Ayet Ekle/Çıkar...
- Tefsir Ekle/Çıkar...
- Sıralamayı Düzenle...

**Görünüm:**
- Paneli Böl > Yatay / Dikey
- Paneli Kapat
- ---
- Tema > Açık / Koyu

**Araçlar:**
- Tefsirleri Önbelleğe Al...
- Önbellek Yönetimi...
- ---
- E-Kitap Oluştur (EPUB)...
- PDF Oluştur...
- HTML Olarak Dışa Aktar...
- ---
- Uygulama Ayarları...

**Yardım:**
- Hakkında

---

## Proje Oluşturma Sihirbazı (Wizard)

### Adım 1: Proje Ayarları

Sol taraf: Form alanları. Sağ taraf: Kapak önizleme.

**Form alanları:**
- Proje Adı (text input)
- Proje Açıklaması (multiline text)
- Proje Yolu (dizin seçici, varsayılan: settings'teki default_project_dir)
- Gruplama Modu: Tefsir Bazlı / Ayet Bazlı (radio button)
  - Her seçeneğin altında açıklayıcı kısa metin olsun. Kullanıcıların anlamakta zorlanabileceği bir ayar.
  - Tefsir Bazlı: "Her tefsir altında sureler ve ayetler listelenir."
  - Ayet Bazlı: "Her ayet altında o ayetin farklı tefsirleri listelenir."
- Kapak Ayarı: Otomatik Oluştur / Elle Yükle (radio button, varsayılan: Otomatik)

**Kapak önizleme mantığı:**
- Otomatik seçiliyken: Proje adı veya açıklaması değiştiğinde 3 saniyelik debounce timer başlat. Timer bittiğinde metin hâlâ aynıysa önizlemeyi oluştur.
- Önizleme oluşturulurken "Sonraki" butonu pasif olsun.
- Oluşturulan kapak önbelleğe alınır, proje oluşturulduğunda proje dizinine `auto_cover.png` olarak kopyalanır.
- Elle yükleme seçiliyken: Dosya seçici açılır, seçilen dosya proje dizinine kendi adıyla kopyalanır.

**Kapak dosyası yönetimi:**
- Kullanıcı otomatikten elle yüklemeye geçerse: auto_cover.png silinir.
- Kullanıcı elle yüklemeden otomatiğe geçerse: eski custom kapak silinir.
- TDP'ye cover_settings kaydedilir.

### Adım 2: Ayet Seçimi

- Sure dropdown (Tümü seçeneği dahil, "Tümü" seçilince 114 surenin tüm ayetleri eklenir)
- Seçilen surenin ayetleri: Tümü seçeneği + ayet listesi (checkbox)
- Eklenen ayetler alt listede görüntülenir
- Seçim kaldırma butonu

### Adım 3: Tefsir Seçimi

- Tümünü Seç / Tümünü Kaldır butonları
- Checkbox listesi (tefsir adı + kaynak adı)
- Sıralama değiştirme (yukarı/aşağı)

### Adım 4: İndirme

- "Sonraki" veya "Projeyi Başlat" tıklandığında otomatik başlar.
- ProgressBar + bilgi metinleri:
  - "Önbellekte: X / İndirilen: Y / Kalan: Z"
  - Her indirilen öge listede ✓ ile işaretlenir
- İndirme bittiğinde proje otomatik açılır (uyarı kutusu yok).
- Önizleme kapağı bu aşamada proje dizinine kopyalanır.

---

## Proje Ayarları Dialogu (Dosya > Proje Ayarları)

Sekmeli dialog:

### Genel Sekmesi
Wizard 1. adımla neredeyse aynı. Farklar:
- Proje yolu ayarı **yok** (proje zaten oluşturulmuş).
- Proje adı, açıklama, gruplama modu, kapak ayarı düzenlenebilir.
- Kapak önizleme aynı mantıkla çalışır.

### PDF Sekmesi
- Kapak ekle (açık/kapalı)
- İçindekiler ekle (açık/kapalı)
- Yazı boyutu (sayısal input)

### EPUB Sekmesi
- Kapak ekle (açık/kapalı) — EPUB'da kapak her zaman ilk sayfa olur.

### HTML Sekmesi
- İçindekiler ekle (açık/kapalı)

---

## Tefsir Ekle/Çıkar Dialogu

Treeview toolbar'daki buton veya Düzenle menüsünden açılır.
Wizard'daki tefsir seçim ekranıyla aynı yapıda:
- Mevcut tefsirler işaretli, diğerleri işaretsiz.
- İşaret ekle → tefsir eklenir, gerekli ayetler indirilir (onay kutusu yok, otomatik).
- İşaret kaldır → tefsir projeden çıkar.
- Tamam butonuyla uygula.

## Ayet Ekle/Çıkar Dialogu

Benzer yapı:
- Sure seç → ayetleri listele, mevcut ayetler işaretli.
- Ekleme/çıkarma.
- Eğer seçilen surede yoksayılmış (ignores) ayetler varsa, bunlar ayrı bir listede gösterilir. "Geri Al" butonu ile yoksaymadan çıkarılabilir.

---

## Yoksayma (Ignores) Sistemi

Bazı tefsirlerin belirli ayetlerini veya surelerini çıktıdan ve treeview'dan gizlemek için:

- Yoksayılan ayetler treeview'da görünmez.
- Export çıktılarında da yer almaz.
- TDP dosyasında `ignores` düğümünde saklanır.
- Yoksayma tefsir bazlıdır: "Bu ayeti/sureyi sadece X tefsiri için yoksay".

### TDP ignores yapısı:
```json
"ignores": {
  "001-001": {           // Tefsir ID
    "3": ["5", "10"],    // Sure 3'ün 5. ve 10. ayetlerini yoksay
    "108": "*"           // Sure 108'in tamamını yoksay
  }
}
```

### Yoksayma menüleri (treeview sağ tık):

Gruplama moduna göre en uygun ögeye yerleştirilir:
- **Tefsir bazlı** → Sure ögesine sağ tık: "Bu sureyi sadece XXX tefsiri için yoksay"
- **Ayet bazlı** → Ayet ögesine sağ tık: "Bu ayeti sadece XXX tefsiri için yoksay" (tefsir seçimi alt menüde)

### Yoksaymayı geri alma:

Ayet ekle/çıkar dialogunda, seçilen surede yoksayılmış ayetler listelenir. Kullanıcı "Geri Al" ile istediğini dahil edebilir.

---

## Belge Oluşturma (Export)

### Genel kurallar:
- Gruplama modu (tafsir_based / ayah_based) export sıralamasını da belirler.
- Yoksayılan (ignores) ayetler/sureler hariç tutulur.
- Export bittiğinde dosya gezgini çıktı dizininde otomatik açılır (`xdg-open` Linux'ta, `os.startfile` Windows'ta, `open` macOS'ta).
- Her ayet için ayrı bölüm/heading.

### EPUB
- Kapak: Proje kapağı ilk sayfa olarak eklenir (cover_settings'e göre auto veya custom).
- EPUB chunking: Bazı tefsirler çok uzun (500+ sayfa). Büyük XHTML'leri mobil cihazların kasmaması için parçala.
  - max_chars = A5 sayfa karakter tahmini (yaklaşık 2000) × 15 ≈ 30000-45000 karakter.
  - Bölme noktası: `<p>`, `<div>` gibi blok element kapanışları. Elementi ortadan bölme.
- İçindekiler: Her ayet/tefsir bölümü navigation'da yer alır.

### PDF (WeasyPrint)
- Kapak ekleme: Ayara bağlı (Proje Ayarları > PDF sekmesi).
- İçindekiler: Ayara bağlı.
- Yazı boyutu: Ayardan gelir.

### HTML
- Tek HTML dosyası olarak üretilir.
- İçindekiler: Ayara bağlı.

---

## Uygulama Ayarları Dialogu (Araçlar > Uygulama Ayarları)

- Uygulama teması (Açık/Koyu)
- Önbellek dizini
- Varsayılan proje oluşturma dizini
- "İndirilmiş tefsirleri sil" butonu
- "Tüm tefsirleri indir" butonu

---

## İndirme Yöneticisi

```python
class DownloadManager:
    def __init__(self, cache_dir):
        self.delay_range = (3, 7)  # Sabit, kullanıcıya gösterilmez

    def download_with_progress(self, items, progress_callback):
        """
        - Önbellekte varsa atla
        - Rate limiting: 3-7 saniye rastgele bekleme
        - İlerleme callback'i gönder
        - Encoding sorununu otomatik algıla ve çöz
        """
```

---

## CLI Arayüzü

```bash
# GUI başlat
tefsir-defteri

# CLI interaktif menü
tefsir-defteri --cli

# Yeni proje
tefsir-defteri new --name "Fatiha Çalışması" --surah 1 --ayahs "*" --tafsirs "001-001,001-012"

# Export
tefsir-defteri export --project "/path/to/project.tdp" --format epub
tefsir-defteri export --project "/path/to/project.tdp" --format pdf --no-toc

# Önbellek
tefsir-defteri cache --tafsirs "001-001,001-012" --surahs "1-10"
tefsir-defteri cache --all
tefsir-defteri cache --info
tefsir-defteri cache --clear

# Versiyon
tefsir-defteri --version
```

---

## Platform Desteği ve Paketleme

- Windows: PyInstaller ile .exe
- Linux: Flatpak + kaynak kod
- macOS: PyInstaller ile .app bundle
- PyPI: `pip install tefsir-defteri`

---

## Test Stratejisi

pytest ile unit testler:
- test_html_processor.py: Arapça sarma, HTML sanitize, büyük HTML bölme
- test_project.py: Proje oluştur/yükle/kaydet
- test_exporter.py: EPUB/PDF/HTML export
- test_cli.py: CLI komutları

```bash
pytest --cov=src --cov-report=html
```

---

## Önemli Notlar

1. Karakter kodlama: Encoding bölümündeki algoritmayı uygula. Sadece `utf-8` yazmak yetmez.
2. Rate limiting: 3-7 saniye arası rastgele. Sabit, kullanıcıya gösterilmez.
3. 000.html dosyaları: Sure tefsirinin tamamını içerir, indirme ve kullanma.
4. Hata yönetimi: Placeholder göster, çökertme.
5. Tema: Koyu tema varsayılan. QWebEngineView okuma panelinde de koyu tema.
6. Yeni kaynak ekleme: sources/ altına modül + kaynaklar.json'a kayıt yeterli olmalı.
7. Test edilebilirlik: Tüm iş mantığı CLI'dan test edilebilmeli, GUI bağımlılığı olmamalı.
