---
baslik: HTML çıktısına Amiri gömme açılıp kapanan bir ayar olsun
tarih: 2026-11-19
surum: v0.13.1
kaynak: kullanici
oncelik: bos-zamanda
durum: cozuldu
cozum_surumu: v0.13.2
---

0.13.0'dan beri HTML dışa aktarımı Amiri yazı tipini her zaman gömüyor,
dosya yaklaşık 1,2 MB büyüyor. Kullanıcı kararı (19 Kasım 2026): bu bir
ayar olsun.

İstenen:
- Dışa aktarma ayarlarına "HTML'ye Arapça yazı tipini göm" seçeneği.
  Varsayılan açık (bugünkü davranış korunur).
- Kapalıyken yazı tipi gömülmez, CSS yazı tipi zinciri olduğu gibi kalır.
- Komut satırında da karşılığı olsun (ör. `--no-embed-font`), cli
  kılavuzuna yazılsın.
- Seçeneğin erişilebilir adı ve araç ipucu Türkçe olsun.

Not: durum çubuğundaki emojinin kaldırılması kullanıcı tarafından
onaylandı; geri getirilmeyecek.

Çözüm: export_settings.html.embed_font (varsayılan true), proje ayarlarında HTML sekmesinde onay kutusu, CLI --no-embed-font, cli-manual'a yazıldı.
