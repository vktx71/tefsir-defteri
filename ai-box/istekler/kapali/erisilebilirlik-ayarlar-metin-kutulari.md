---
baslik: Ekran okuyucu: Proje Ayarları'nda ad ve açıklama kutularının adı yok
tarih: 2026-11-19
surum: v0.13.3
kaynak: windows-testi
oncelik: sirada
cozum_surumu: v0.13.3
durum: cozuldu
---

Windows UI Automation ağacında Proje Ayarları > Genel sekmesindeki iki
metin kutusunun erişilebilir adı boş (`ControlType.Edit | `). Ekran
okuyucu yalnız "düzenleme alanı" der, hangisinin ad hangisinin açıklama
olduğu anlaşılmaz. Etiketler (`QLabel(tr.WIZARD_PROJECT_NAME)`,
`QLabel(tr.WIZARD_PROJECT_DESC)`) kutulara bağlı değil.

İstenen: `label.setBuddy(...)` ile bağlamak ve ayrıca
`setAccessibleName` vermek. Aynı kalıp yeni proje sihirbazında ve öteki
pencerelerde de varsa (etiket + ayrı QLineEdit/QTextEdit/QSpinBox)
hepsine bakılmalı; en hızlısı `QFormLayout.addRow(etiket, kutu)`
kullanmak, Qt adı kendisi bağlar. Bitti sayılması için: Windows'ta bu
iki kutu UI Automation'da "Proje Adı" ve "Proje Açıklaması" adıyla
görünsün.

Not: aynı pencerede HTML sekmesindeki "HTML'ye Arapça yazı tipini göm"
kutusu adıyla doğru görünüyor ve varsayılan açık geliyor.

Çözüm (v0.13.3): src/gui/a11y.py buddy_label ile etiketler kutulara bağlandı ve accessibleName verildi (Proje Ayarları, sihirbaz, Ayarlar, dışa aktarma, ayet yöneticisi, atıf, dil süzgeci); Windows UI Automation doğrulaması bekliyor.
