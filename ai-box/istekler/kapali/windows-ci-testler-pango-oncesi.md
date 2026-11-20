---
baslik: 0.14.0 Windows yayını düştü: testler Pango kurulmadan koşuyor
tarih: 2026-11-20
surum: v0.14.0
kaynak: windows-testi
oncelik: acil
cozum_surumu: v0.14.2
durum: cozuldu
---

v0.14.0 etiketinin Windows yayın işi (koşu 44732852678) "Testleri kos"
adımında düştü, kurulum dosyası üretilmedi; GitHub'da hâlâ en son yayın
0.13.3. Sonuç: 3 başarısız, 616 geçti, 3 atlandı.

    FAILED tests/test_security_hardening.py::TestPdfOfflineFetcher::test_data_uri_allowed
      OSError: cannot load library 'libgobject-2.0-0': error 0x7e
    FAILED tests/test_security_hardening.py::TestPdfFontGuard::test_missing_fonts_raise_runtime_error
      Beklenen 'yazı tipi', gelen "PDF oluşturulamıyor: WeasyPrint çizim
      kütüphanelerini yükleyemedi. Windows'ta Pango ... ayrıca kurulmalıdır"
    FAILED tests/test_windows_testi_0_13.py::test_epub_html_pdf_amiri_gomer
      OSError: cannot load library 'libgobject-2.0-0': error 0x7e

Neden: 0.14.0'da testler yayını durdurur hale getirildi
(`continue-on-error` kaldırıldı). Ama `windows-yayin.yml` içinde
"Testleri kos" adımı, Pango'yu kuran "MSYS2 ve Pango" adımından ÖNCE
koşuyor. O anda makinede Pango yok, WeasyPrint'i içe aktaran her test
düşüyor. İkinci test de aynı nedenle yazı tipi denetimine varmadan
"Pango yok" hatasına takılıyor. Kod hatası değil, adım sırası hatası;
0.13.x'te aynı testler de düşüyordu, `continue-on-error` gizliyordu.

Önerilen düzeltme (tercih edilen): PDF testleri Windows'ta gerçekten
koşsun.
- "MSYS2 ve Pango" adımını "Testleri kos" adımından önceye al.
- Test adımına `WEASYPRINT_DLL_DIRECTORIES` olarak MSYS2'nin
  `mingw64\bin` dizinini ver (setup-msys2 kurulum yolunu
  `steps.<id>.outputs.msys2-location` ile verir; dizin
  `<msys2-location>\mingw64\bin`). Uygulama paketlenmiş halde bu
  değişkeni zaten kullanıyor, test ortamında da aynısı olur.
- Fontconfig bu durumda MSYS2'nin kendi `etc/fonts` ayarını bulur;
  gerekirse `FONTCONFIG_PATH` da aynı kurulumun `mingw64\etc\fonts`
  dizinine verilir.

Yedek yol: Pango yüklenemiyorsa bu üç test `pytest.skip` ile atlansın
(WeasyPrint'i içe aktarmayı deneyen küçük bir fixture). Ama o zaman PDF
Windows'ta yalnız paketten sonraki "PDF yazi tipi sinamasi" adımında
sınanır; ilk yol daha iyi.

Yeniden yayın: etiket zaten itildi. Düzeltme main'e girince ya v0.14.1
etiketi çıkarılmalı ya da iş `workflow_dispatch` ile `etiket: v0.14.0`
verilerek koşturulmalı; ama o koşu etiketteki eski iş akışını değil,
seçilen dalınkini kullanır, bunu bir kez kontrol et.

Bitti sayılması için: Windows yayın işi yeşil bitsin ve bu üç test
Windows'ta atlanmadan geçsin.

Çözüm (v0.14.2): "MSYS2 ve Pango" (id: msys2) artık "Testleri kos"tan önce; test adımına WEASYPRINT_DLL_DIRECTORIES ve FONTCONFIG_PATH MSYS2 kurulumundan veriliyor, TEFSIR_PDF_TESTLERI_ZORUNLU=1 ile Pango yüklenemezse PDF testleri atlanmak yerine düşüyor. Windows yayın işinin yeşil bittiği etiket koşusunda doğrulanacak.
