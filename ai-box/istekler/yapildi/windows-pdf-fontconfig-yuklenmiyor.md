---
baslik: Windows PDF: fontconfig ayar dosyası yüklenmiyor, metin yanlış yazı tipine düşüyor
tarih: 2026-11-19
surum: v0.12.1
kaynak: windows-testi
oncelik: acil
durum: cozuldu
cozum_surumu: 0.13.0
---

Windows 11'de kurulum dosyasıyla (TefsirDefteri-0.12.1-Kurulum.exe) kurulan
paketle her PDF dışa aktarımında stderr'e üç kez şu basılıyor:

    Fontconfig error: Cannot load default config file: File not found

PDF yine de üretiliyor ama fontconfig ayarsız çalıştığı için `serif` takma
adı çözülmüyor. Fâtiha ve Bakara 255 için Türkçe, Arapça ve İngilizce beş
tefsirli denemede 230 sayfalık PDF'de İngilizce (alim.org) metnin 63
sayfası "MingLiU_HKSCS-ExtB" adlı Çince yazı tipiyle basıldı; harfler
eşit aralıklı, daktilo görünümünde.

Doğrulama: aynı komut `FONTCONFIG_PATH=<kurulum>\_internal\gtk\etc\fonts`
dışarıdan verilerek çalıştırılınca uyarı kayboluyor ve MingLiU hiç
kullanılmıyor. Yani `src/main.py` içindeki
`_prepare_frozen_environment()` değişkeni atıyor ama fontconfig onu
görmüyor.

Olası iki neden, ikisine de bakılmalı:
- MSYS2 mingw64 DLL'leri msvcrt.dll'e bağlı; Python'un `os.environ`
  ataması UCRT ortamını güncelliyor, msvcrt'nin `getenv` kopyası süreç
  başında alındığı için yeni değeri görmüyor. Çözüm: UCRT64 paketlerine
  geçmek ya da değişkeni msvcrt'ye de `_putenv` ile (ctypes) yazmak.
- `_internal` kökünde ikinci bir `libfontconfig-1.dll` var (gtk/bin'deki
  dışında). Kök kopya yüklenirse göreli arama `..\etc\fonts` yolunu
  kurulum kökünde arar, orada dosya yok. Kopyanın neden pakete girdiği
  (spec dosyası, PyQt ya da WeasyPrint bağımlılığı) bulunup tek kopyaya
  inilmeli.

Bitti sayılması için: kurulu pakette `export --format pdf` uyarısız
bitsin, PDF'deki yazı tiplerinde MingLiU ya da başka CJK yazı tipi
görünmesin. CI'daki Windows işine bunu yakalayan bir sınama eklenebilir
(stderr'de "Fontconfig error" geçerse başarısız).

Çözüm (0.13.0): FONTCONFIG_PATH/FONTCONFIG_FILE msvcrt ve ucrtbase'e _wputenv ile de yazılıyor; spec, gtk/bin'deki DLL'lerin _internal kökündeki ikinci kopyasını ayıklıyor; CI'da packaging/windows/pdf_sinama.sh. Gerçek Windows'ta henüz doğrulanmadı.
