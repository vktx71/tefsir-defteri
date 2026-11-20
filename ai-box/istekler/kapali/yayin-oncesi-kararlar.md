# Yayın öncesi kararlar (yayin-oncesi-duzeltmeler açık soruları)

durum: cozuldu
cozum_surumu: v0.14.0
oncelik: yuksek
surum: 0.14.0
tarih: 20 Kasım 2026
kaynak: kullanici-karari

Önceki isteğin değişiklikleri hazırlanmış (staged) duruyor; üstüne çalış, onları bozma.

1. Sürüm 0.14.0 olsun: `src/__init__.py`, `pyproject.toml` ve sürüm geçen
   bütün yerler (paketleme, Flatpak metainfo sürüm kaydı, CHANGELOG varsa)
   tutarlı olsun.
2. Sihirbazda "özel kapak" seçilip dosya seçilmeden ilerlenmek istenirse
   uyarı versin ("Kapak dosyası seçmediniz") ve ilerletmesin. Varsayılan
   kapak ya da kapak yok seçiliyken bir şey değişmesin. Uyarı ekran
   okuyucuya da okunur olsun.
3. Dışa aktarmada hedef dosya zaten varsa "Dosya var, üzerine yazılsın mı?"
   diye sorsun. Evet derse yazsın, Hayır derse vazgeçsin. Soru penceresi
   klavyeyle kullanılabilir ve ekran okuyucuya okunur olsun.

Testlerini yaz ve tam paketi koş.

## Çözüm

Sürüm 0.14.0 her yerde (src/__init__.py, pyproject.toml, README, docker-compose, Flatpak metainfo; CHANGELOG yok). Sihirbaza "Elle Yükle" için kapak dosyası seçici eklendi (önceden yoktu); dosyasız ilerlemede "Kapak dosyası seçmediniz." uyarısı. Dışa aktarmada hedef varsa Evet/Hayır sorusu (Enter ve Esc Hayır). Testler tests/test_surum_0_14_0.py.
