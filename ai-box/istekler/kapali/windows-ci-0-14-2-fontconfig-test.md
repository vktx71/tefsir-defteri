---
durum: cozuldu
cozum_surumu: v0.14.3
---

# Windows CI: 0.14.2 yayini test_epub_html_pdf_amiri_gomer'de dustu

Kaynak: Windows test ajani, 2026-11-20. Kosu 44760932643 (v0.14.2), "Testleri kos" adimi.
Sonuc: 1 failed, 636 passed. Kurulum paketi yayimlanmadi.

## Belirti

`tests/test_windows_testi_0_13.py::test_epub_html_pdf_amiri_gomer` satir 348:
`assert "Fontconfig error" not in sonuc.stderr` dusuyor. stderr:

    Fontconfig error: "...\msys64\mingw64\etc\fonts\fonts.conf", line 28: SHGetFolderPathA failed
    Fontconfig error: "...\fonts.conf", line 89: SHGetFolderPathA failed
    Fontconfig error: Cannot load config file from ...\fonts.conf
    Fontconfig error: "memory", line 2: SHGetFolderPathA failed

## Olasi neden (dogrulanmadi)

`tests/conftest.py` USERPROFILE, APPDATA ve LOCALAPPDATA'yi gecici `ev` altina
yonlendiriyor ama `ev\AppData\Local` ve `ev\AppData\Roaming` dizinlerini
olusturmuyor. fontconfig, fonts.conf icindeki `<dir prefix="...">`/`<cachedir>`
girislerinde (LOCAL_APPDATA_FONTCONFIG_CACHE vb.) SHGetFolderPathA cagiriyor;
profil dizini yoksa ya da tutarsizsa bu cagri basarisiz oluyor ve fontconfig
yapilandirmayi hic yuklemiyor. 0.14.2'de PDF testleri ilk kez zorunlu kostugu
icin (TEFSIR_PDF_TESTLERI_ZORUNLU) bu artik gorunur oldu.

Gercek kullanicida profil dizinleri hep var oldugundan bu uygulama hatasi
degil, test ortami hatasi gibi duruyor. Kurulu 0.14.1 CLI'yi bos USERPROFILE
ile calistirma denemem projesiz kaldigi icin sonuc vermedi.

## Istenen

- conftest'te `ev\AppData\Local`, `ev\AppData\Roaming` (ve gerekirse
  `ev\AppData\Local\Temp`) dizinlerini olusturun; tekrar kosun.
- Yetmezse bu testte USERPROFILE'i gercek degerinde birakip yalniz APPDATA ve
  LOCALAPPDATA'yi var olan gecici dizinlere yonlendirin, ya da FONTCONFIG_FILE
  ile prefix'siz kucuk bir fonts.conf verin.
- Yayin tekrar yesil olunca Windows ajani 0.14.2'yi kurup acik dosya isteğini sinayacak.
