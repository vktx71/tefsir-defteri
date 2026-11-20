---
durum: cozuldu
cozum_surumu: 0.14.1
oncelik: acil
surum: 0.14.1
tarih: 2026-11-20
kaynak: windows-ci
---
# Windows CI testleri Pango yokluğunda kırılıyor

0.14.0'da Windows iş akışındaki continue-on-error kaldırıldı; artık 3 test kırılınca paket yayımlanmıyor (çalışma 44732852678). GitHub Windows makinesinde Pango/GTK yok, WeasyPrint libgobject-2.0-0 yükleyemiyor:
- tests/test_security_hardening.py::TestPdfOfflineFetcher::test_data_uri_allowed (OSError libgobject)
- tests/test_security_hardening.py::TestPdfFontGuard::test_missing_fonts_raise_runtime_error (beklenen "yazı tipi" yerine "Pango kurulmalı" iletisi geliyor)
- tests/test_windows_testi_0_13.py::test_epub_html_pdf_amiri_gomer (OSError libgobject)

WeasyPrint çizim kütüphaneleri yüklenemiyorsa bu testler gerekçeyle atlansın (skip); uygulamanın davranışı değişmesin. Öteki Windows testleri kırılınca yayın yine durmalı. Sürümü 0.14.1 yap (src/__init__.py, pyproject.toml, metainfo, README, docker-compose). Gerekirse gh run view 44732852678 --log-failed ile günlüğe bak. Tam paketi koş.

Çözüm: tests/helpers.py içindeki weasyprint_gerekli() WeasyPrint içe aktarılamazsa (ImportError/OSError) testi gerekçeyle atlıyor; üç teste uygulandı.
