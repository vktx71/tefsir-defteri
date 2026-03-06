# Tefsir Dizini - Proje Canli Degisiklik Kayitlari

## 2026-02-13 - Panel Sistemi Ayarlari

**Talep:** Okuma ekranindaki panel sistemi icin iki yeni ayar:
1. Panel bolme sayisi ayari (max 3 bolme)
2. Panellerin yatayda mi dikeyda mi bolunecegini ayarlayan bir ayar

**Durum:** Tamamlandi

**Yapilan Degisiklikler (Guncelleme 1):**
- `src/i18n/tr.py`: Panel ayarlari stringleri eklendi
- `src/gui/settings_dialog.py`: Panel sayisi (1-3) ve bolme yonu (yatay/dikey) ayarlari eklendi
- `src/gui/reader_panel.py`: `set_panel_count()`, `set_panel_orientation()`, `apply_settings()` metodlari eklendi
- `src/gui/main_window.py`: Ayarlar okunarak reader_area'ya uygulanir hale getirildi

**Yapilan Degisiklikler (Guncelleme 2):**
- `src/i18n/tr.py`: Gorunum menusu icin panel sayisi ve yon stringleri eklendi
- `src/gui/main_window.py`:
  - Gorunum menusune "Panel Sayisi" (1, 2, 3) ve "Bolme Yonu" (Yatay, Dikey) alt menuleri eklendi
  - `_set_panel_count()` ve `_set_panel_orientation()` metodlari eklendi
  - `_restore_tabs()` metodu tum paneller icin calisacak sekilde guncellendi
  - Her panelin sekmeleri ayri ayri hatirlanir, bos panelde hosgeldin sekmesi gosterilir
- `src/gui/reader_panel.py`: `get_panel()` ve `get_all_panels()` metodlari eklendi

## 2026-03-06 - Capraz Referans Tespiti

**Talep:** Tefsir metinlerindeki capraz referanslari (ornek: "bkz: 8") tespit eden bir arac. Kaynak bazli anahtar kelime sistemiyle farkli kaynaklarin farkli referans formatlarini destekler. Projede olmayan referans ayetlerinin eklenmesini saglar.

**Durum:** Tamamlandi

**Yapilan Degisiklikler:**
- `config/kaynaklar.json`: `cross_ref_keyword` alani eklendi
- `src/core/crossref_detector.py`: Capraz referans tespit motoru (yeni dosya)
- `src/gui/crossref_dialog.py`: Tarama ve ekleme dialogu (yeni dosya)
- `src/gui/main_window.py`: Araclar menusune "Capraz Referanslari Tespit Et" eklendi
- `src/i18n/tr.py`: Capraz referans stringleri eklendi
