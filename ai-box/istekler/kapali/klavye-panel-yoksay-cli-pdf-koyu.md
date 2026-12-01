---
durum: cozuldu
cozum_surumu: v0.17.0
oncelik: yuksek
surum: v0.17.0
kaynak: kullanici (Kâhya sohbeti, 1 Aralık 2026)
---

# Üç iş (tek sürüm, 0.17.0)

## 1. Etkin okuma panelini klavyeyle değiştirme (erişilebilirlik, yüksek)
Şu an etkin panel yalnız fare tıklaması, sekme değişimi ya da sürükle-bırakla
değişiyor; Tab odağı taşıyor ama paneli etkin yapmıyor. Kullanıcı az görüyor.
- Paneller arası geçiş kısayolu: F6 (ileri) ve Shift+F6 (geri); menüde
  Görünüm altında da yer alsın. Odak, etkin yapılan panelin içeriğine gitsin.
- Klavye odağı bir panele girince (Tab ile de) o panel etkin olsun.
- Geçişte ekran okuyucuya duyurulsun: "Panel 2: Şems 9 - Kurtubi Tefsiri" gibi
  (accessible name / durum çubuğu iletisi).
- Ağaçtan Enter ile açılan içerik etkin panele gitsin (zaten öyleyse koru).
- Belgede docs/nasil/okuma-paneli.html kısayolları güncelle.

## 2. Komut satırı taraması arayüzdeki yok saymaları dikkate alsın
`crossref` komutu projedeki yok sayılmış yönlendirmeleri varsayılan olarak
süzsün (arayüzle aynı kural; projedeki kayıtlı arama kelimeleri de kullanılsın).
`--include-ignored` ile görülebilsin. Komut satırından yok sayma/geri alma:
`crossref --ignore <ref_id>` ve `--unignore <ref_id>` (JSON çıktıda ref_id ve
ignored alanı). cli-manual.md ve docs/ajanlar/SKILL.md güncellensin.

## 3. PDF'i koyu temayla alma (to-do.md'deki not)
PDF dışa aktarmada tema seçeneği: Açık, Koyu, İkisi birden (iki ayrı dosya;
koyu olanın adı "-koyu" ekli). Koyu tema tam siyah değil, koyu gri arka plan
(örn. #1e1e24 civarı) ve açık renkli metin; ayet numarası ve vurgu renkleri
koyu zeminde okunur karşıtlıkta (WCAG AA). Kapak sayfası olduğu gibi kalabilir.
Varsayılan Uygulama Ayarları'nda seçilsin, Dışa Aktar penceresinde
değiştirilebilsin. EPUB'a dokunma. to-do.md'deki notu kapat, belgede
docs/nasil/e-kitap.html güncellensin.

Testler senin. Sürümü 0.17.0 yap. Commit atamazsan staged bırak.

Çözüm (v0.17.0): F6/Shift+F6 ve Görünüm menüsünde Sonraki/Önceki Panel,
odakla etkinleşme ve duyuru; `crossref` yok sayılanları süzer,
`--include-ignored`, `--ignore`, `--unignore`; PDF Açık/Koyu/İkisi birden
(Ayarlar, Dışa Aktar penceresi, `export --pdf-tema`). Testler:
tests/test_surum_0_17_0.py.
