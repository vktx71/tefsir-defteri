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
