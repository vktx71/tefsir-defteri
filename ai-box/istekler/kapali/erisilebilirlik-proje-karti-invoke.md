---
baslik: Ekran okuyucu proje kartını açamıyor (UI Automation Invoke)
tarih: 2026-11-19
surum: v0.13.1
kaynak: windows-testi
oncelik: sirada
durum: cozuldu
cozum_surumu: v0.13.2
---

0.13.1'de karşılama ekranındaki proje kartı odak alıyor ve klavyeyle
Enter'a basınca proje açılıyor; bu kısım Windows'ta doğrulandı. Ancak
ekran okuyucuların (NVDA, Ekran Okuyucu) "etkinleştir" komutunun
kullandığı UI Automation Invoke yolu çalışmıyor:

- Kart UI Automation'da `ControlType.Custom` olarak görünüyor, düğme
  olarak değil; ekran okuyucu onu "özel öğe" diye okur.
- Karta Invoke uygulanınca proje açılmadı. İlk denemede onun yerine
  "Hızlı Döküman Oluştur" penceresi açıldı (yanlış eylem), ikinci
  denemede hiçbir şey olmadı.

Neden: `ProjectCard` bir `QFrame`; Qt onun için düğme rolü ve "press"
eylemi sunmuyor, yalnız `keyPressEvent` var.

İstenen: kartın erişilebilirlik rolü düğme olsun ve varsayılan eylemi
`clicked` sinyalini tetiklesin. Yollar: kartı `QAbstractButton` (ya da
düz biçimli `QPushButton`) tabanına almak, ya da `QAccessible`
fabrikasıyla `Role.Button` ve `pressAction` döndüren bir arayüz
kaydetmek. Bitti sayılması için: Windows'ta Invoke kartı açsın, rol
`Button` görünsün.

Çözüm: ProjectCard artık QPushButton tabanlı (Role.Button, press eylemi click()); açma sinyali open_requested. Windows'ta Invoke ile doğrulanması bekleniyor.
