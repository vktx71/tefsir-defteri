---
baslik: Ekran okuyucu: simge düğmelerinin adı yalnız emoji
tarih: 2026-11-19
surum: v0.12.1
kaynak: windows-testi
oncelik: sirada
durum: cozuldu
cozum_surumu: 0.13.0
---

Windows UI Automation ağacında (ekran okuyucuların gördüğü) şu öğelerin
erişilebilir adı yalnız simge:
- Proje penceresinde sol panelin üstündeki dört düğme: "📚", "📜",
  "🔖", "📖".
- Karşılama ekranındaki proje kartının menü düğmesi: "⋮".
- Durum çubuğundaki "İndiriliyor: 31/36 📥" metni simgeyle bitiyor.

Ayrıca karşılama ekranındaki son proje kartı düğme olarak değil düz
metin olarak görünüyor; klavyeyle ya da ekran okuyucuyla açılabildiği
belli değil.

İstenen: her simge düğmeye `setAccessibleName` ve araç ipucu olarak
anlamlı Türkçe ad ("Tefsirlere göre göster", "Proje menüsü" gibi);
proje kartını odak alabilen, Enter ile açılan bir öğe yapmak.
