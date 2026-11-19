---
baslik: Proje Ayarları kapaksız projeyi sessizce otomatik kapağa çeviriyor
tarih: 2026-11-19
surum: v0.13.3
kaynak: windows-testi
oncelik: sirada
cozum_surumu: v0.13.3
durum: cozuldu
---

`new --cover yok` ile açılan projede (`project info`: "Kapak: none")
Proje Ayarları penceresinin Genel sekmesinde "Otomatik Oluştur" seçili
geliyor ve önizlemede şablon kapak görünüyor. Pencerede "Kapak yok"
seçeneği hiç yok. `src/gui/project_settings_dialog.py`:
- 117. satır civarı: tür `custom` değilse her durumda `radio_auto`
  seçiliyor.
- 266. satır civarı: kaydederken tür yalnız `auto` ya da `custom`
  olabiliyor; kullanıcı yalnız adı düzeltip Tamam'a bassa bile kapak
  `none` iken `auto` oluyor, bir sonraki dışa aktarmada kapak çıkıyor.

İstenen: üçüncü seçenek "Kapak yok" (CLI'daki `--cover yok` karşılığı);
pencere açılırken mevcut tür doğru seçilsin, `none` iken önizleme boş
ya da "kapak yok" yazısı göstersin. Bu Windows'a özgü değil.

Çözüm (v0.13.3): Genel sekmesine "Kapak Yok" seçeneği eklendi; açılışta mevcut tür seçiliyor, none kaydedilince korunuyor, önizlemede "Kapak yok" yazıyor.
