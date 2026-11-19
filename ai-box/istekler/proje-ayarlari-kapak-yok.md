---
baslik: Proje Ayarları kapaksız projeyi sessizce otomatik kapağa çeviriyor
tarih: 2026-11-19
surum: v0.13.2
kaynak: windows-testi
oncelik: sirada
durum: acik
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
