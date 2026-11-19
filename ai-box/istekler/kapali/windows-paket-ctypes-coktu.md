---
baslik: 0.13.0 Windows paketi açılışta çöküyor (_ctypes, libffi-8.dll)
tarih: 2026-11-19
surum: v0.13.0
kaynak: windows-testi
oncelik: acil
durum: cozuldu
cozum_surumu: v0.13.1
---

v0.13.0 etiketiyle koşan Windows yayın işi "Paket duman testi"
adımında düştü, kurulum dosyası yayınlanmadı. `tefsir-defteri-cli.exe
--version` bile çöküyor:

    File "main.py", line 64, in _prepare_frozen_environment
    File "main.py", line 32, in _set_native_env
    File "ctypes\__init__.py", line 8, in <module>
    ImportError: DLL load failed while importing _ctypes:
    The specified module could not be found.

Neden: `tefsir-defteri.spec` içindeki yeni süzgeç, `gtk/bin` ile aynı adı
taşıyan bütün kök DLL'leri `a.binaries` listesinden atıyor. 0.12.1
paketinde kök ile gtk/bin arasında 38 ortak ad var; aralarında
`libffi-8.dll` (Python'un `_ctypes.pyd` modülü bunu kendi dizininde,
yani `_internal` kökünde arar), `zlib1.dll`, `libbz2-1.dll`,
`liblzma-5.dll`, `libexpat-1.dll` gibi Python eklenti modüllerinin de
kullandığı DLL'ler bulunuyor. Üstelik `_set_native_env` ctypes'ı
`os.add_dll_directory(gtk_bin)` çağrısından önce içe aktarıyor, yani o
anda gtk/bin arama yolunda da değil.

Windows'taki deneyde yalnız kökteki `libfontconfig-1.dll` kaldırılınca
Fontconfig uyarısı kayboldu; geri kalan DLL'leri atmaya gerek yok.

Önerilen düzeltme:
- Süzgeci daralt: kökten yalnız `libfontconfig-1.dll` atılsın (gerekirse
  açık bir küçük liste: fontconfig, pango, pangoft2, pangowin32, cairo,
  harfbuzz, freetype). `libffi-8.dll`, `zlib1.dll`, `libbz2-1.dll`,
  `liblzma-5.dll`, `libexpat-1.dll`, `libgcc_s_seh-1.dll`,
  `libwinpthread-1.dll`, `libstdc++-6.dll` kesinlikle kökte kalsın.
- `_prepare_frozen_environment` içinde `os.add_dll_directory(gtk_bin)`
  çağrısını `_set_native_env` çağrılarından önceye al; ctypes içe
  aktarmasını `try/except ImportError` ile koru ki ortam ayarı başarısız
  olsa bile uygulama açılsın (PDF yalnız uyarıyla devam eder).
- Duman testinin bu hatayı yakalaması iyi oldu; `pdf_sinama.sh` adımı da
  duman testinden sonra koşuyor mu, bir kez kontrol et.

Bitti sayılması için: Windows yayın işi yeşil bitsin, yayında kurulum
dosyası bulunsun.

Çözüm (0.13.1): spec süzgeci açık fontconfig/pango/cairo/harfbuzz/freetype listesine daraltıldı, add_dll_directory ortam ayarından önceye alındı, ctypes içe aktarması korundu; flatpak apt adımlarına Acquire::Retries=5 eklendi.
