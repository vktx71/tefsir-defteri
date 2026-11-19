---
baslik: Ana pencere küçük ekrana sığmıyor
tarih: 2026-11-19
surum: v0.12.1
kaynak: windows-testi
oncelik: sirada
durum: acik
---

1280x720 çözünürlüklü Windows ekranında ana pencere ilk açılışta ekranın
sağından taşıyor; kapatma düğmesi ve önizlemenin sağ kenarı ekran
dışında kalıyor. Arapça metin sağdan başladığı için satır başları
görünmüyor. Kullanıcı büyüteçle çalıştığı için bu daha da önemli.

İstenen: ilk açılışta ve kayıtlı geometri geri yüklenirken pencereyi
`QScreen.availableGeometry()` sınırına sığdırmak; kayıtlı geometri
ekran dışına düşüyorsa sıfırlamak.
