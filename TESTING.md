# Tefsir Defteri - Test Rehberi

Projenin tek test kapısı **pytest**'tir. Eski `run_tests.py`,
`run_tests_full.py` betikleri ve dağınık test belgeleri
(README_TESTS, TEST_INDEX, TEST_STRATEGY, TEST_RESULTS) kaldırılmıştır.

## Testleri Çalıştırma

```bash
# Tüm testler
venv/bin/python -m pytest tests/

# Ayrıntılı çıktı
venv/bin/python -m pytest tests/ -v

# Kapsam (coverage) raporu ile
venv/bin/python -m pytest tests/ --cov=src --cov-report=html
```

## Test Dosyaları

| Dosya | Kapsam |
|-------|--------|
| tests/test_project.py | Proje oluşturma, açma, kaydetme (TDP) |
| tests/test_cache.py | Önbellek yönetimi |
| tests/test_cli.py | CLI komutları ve parametreleri |
| tests/test_html_processor.py | Arapça sarma, HTML temizleme, bölme |
| tests/test_ayah_splitter.py | Sure HTML'ini ayet bölümlerine ayırma |
| tests/test_crossref_ignore.py | Çapraz referans ve listeleme dışı bırakma |
| tests/test_file_utils.py | Dosya yardımcıları |
| tests/test_text_processing.py | Metin işleme yardımcıları |
| tests/test_mezhep_label.py | Mezhep etiketi üretimi |
| tests/test_color_adjuster.py | Koyu tema renk filtresi |

## Kurallar

- Yeni bir modül eklerken testi `tests/test_<modül>.py` olarak eklenir.
- İş mantığı GUI'den bağımsız test edilebilir olmalıdır (project.md kuralı).
- GUI davranışları için gerekiyorsa `QT_QPA_PLATFORM=offscreen` kullanılır.
- Otomatik testler geçmeden commit yapılmaz.

## Manuel Test

GUI ile ilgili değişiklikler otomatik testlere ek olarak kullanıcı
tarafından manuel test edilir. Manuel test bekleyen işler
`ai-box/project-live.md` içinde "manuel test bekleniyor" olarak işaretlenir.
