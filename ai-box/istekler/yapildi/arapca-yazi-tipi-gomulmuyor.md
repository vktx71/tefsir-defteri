---
baslik: Arapça yazı tipi pakete gömülmüyor; Windows'ta Amiri yerine Times New Roman çıkıyor
tarih: 2026-11-19
surum: v0.12.1
kaynak: windows-testi
oncelik: sirada
durum: cozuldu
cozum_surumu: 0.13.0
---

PDF, EPUB ve HTML şablonlarındaki Arapça yazı tipi zinciri
`"Amiri", "Scheherazade New", "Noto Naskh Arabic", "Traditional Arabic"`
ile başlıyor. Bunların hiçbiri Windows 11'de varsayılan olarak kurulu
değil (Traditional Arabic bile isteğe bağlı "Arapça ek yazı tipleri"
özelliğiyle geliyor). Linux'ta Amiri kurulu olduğu için fark edilmiyor.

Windows'ta görülen:
- PDF: Arapça metin Times New Roman ile basılıyor (harfler doğru
  bağlanıyor, okunuyor ama nesih değil). FONTCONFIG_PATH verilince
  Microsoft Sans Serif'e düşüyor.
- EPUB: içinde hiç yazı tipi dosyası yok, `@font-face` yok; görünüm
  tamamen okuyucu uygulamaya kalıyor.
- HTML: aynı, `@font-face` yok.
- Arayüz önizlemesi (QtWebEngine): sistem yedeğine düşüyor.

İstenen: Amiri'yi (SIL OFL lisanslı) `resources/fonts/` altına koyup
PyInstaller ve Flatpak paketlerine eklemek; PDF'de WeasyPrint'e
`@font-face` ile vermek, EPUB'a gömmek (manifest ve CSS), HTML'de
isteğe bağlı gömmek ya da göreli yol vermek, önizlemede de
`QFontDatabase.addApplicationFont` ile yüklemek. EPUB boyutu için
yalnız normal ve kalın kesitler yeter.

Bitti sayılması için: Windows'ta PDF yazı tipi listesinde Amiri görünsün,
EPUB içinde yazı tipi dosyası bulunsun.

Çözüm (0.13.0): Amiri normal ve kalın resources/fonts altında; PDF ve HTML'e data: URI, EPUB'a dosya olarak gömülüyor, önizlemeye tdfont: şemasıyla veriliyor. Gerçek Windows'ta henüz doğrulanmadı.
