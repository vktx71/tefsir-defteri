# Şef notları

## Döngü (19 Kasım 2026, kullanıcı kararı)

- Windows sanal makinedeki test ajanı yeni sürümü kurup dener, isteklerini
  `ai-box/istekler/` altına (`durum: acik`, `kaynak: windows-testi`) yazıp
  GitHub'a gönderir.
- Ev bilgisayarındaki `kahya-gorev` görevi "tefsir-defteri gözcü" yarım
  saatte bir depoyu çeker. Açık istek görürse şef olarak hepsini tek devirde
  uzmana verir, ardından yayımlar.
- Şef Windows'ta deneme yapamaz. Linux'u bozmamış mı diye yalnız farka ve
  pakete bakar.

## Devir

`devret-hisar --arac yedek-claude --model claude-opus-5-5 --efor low --dizin <proje> --zaman-asimi 7200 "..."`
Uzun iş: `kahya-arkaplan <ad> bash <betik>`. Uzman commit atamayabilir
(imza yok), değişikliği hazırlanmış (staged) bırakır.

## Yayın (her biri ayrı çağrı, kum havuzu dışında)

1. `git -C <proje> fetch origin`, sonra uzaktaki Windows notlarını birleştir.
   Çakışmada iki tarafı da tut.
2. `git -C <proje> commit -F <mesaj dosyası>` (imzalı)
3. `git -C <proje> tag -s vX.Y.Z -m vX.Y.Z`
4. `git -C <proje> push origin main`, sonra `git -C <proje> push origin vX.Y.Z`.
   Etiket gidince Windows ve Flatpak iş akışları yayını kendisi yapar.
   ÖNCE main'i gönder: etiket main reddedilse bile gider.
5. `gh run list --limit 3` ile iş akışlarına bak.

## Sıra

- 0.13.2 yayımlandı (19 Kasım): kesme işareti, Diyanet boş harita nedeni,
  proje kartı düğme tabanlı (Invoke), HTML Amiri gömme ayarı. Windows testi
  bekleniyor; özellikle kartın UI Automation'da Button görünmesi.
- Amiri ve durum çubuğu soruları kullanıcı tarafından yanıtlandı.
- docker-compose.yml geliştirme imajı etiketi 0.13.1'de kaldı; zararsız,
  bir sonraki sürümle yükseltilebilir.
- Gözcü g9 açık, son tarih 3 Aralık; model claude/opus.
