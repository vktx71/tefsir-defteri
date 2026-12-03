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

`devret-hisar --arac claude --model claude-opus-5-5 --efor low --dizin <proje> --zaman-asimi 7200 "..."`
(20 Kasım: yedek-claude kredisi bitti; şimdilik ana hesap `--arac claude`. Kredi gelince yedek-claude.)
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

- 20 Kasım: yayın öncesi inceleme (Astra, Fable, birleşik rapor ai-box/yayin-oncesi-rapor-birlesik.md)
  düzeltmeleri 0.14.0, Windows CI Pango atlaması 0.14.1 yayında (exe ve Flatpak çıktı).
- 0.14.2: Windows CI'da Pango testlerden önce, PDF testleri zorunlu kipte (TEFSIR_PDF_TESTLERI_ZORUNLU);
  açık dosyaya dışa aktarmada yeniden deneme ve anlaşılır ileti, eski geçici dosya temizliği,
  Latin dışı adlı projede çıktı adı klasör adı. Gözcü g9 açık.
- Ertelenenler (ekran okuyucu ile gerçek sınama vb.) birleşik raporda "ertelendi" diye duruyor.
- Dikkat: önce main gönderilir, sonra etiket; ikisini paralel gönderme.
- 1 Aralık: 0.16.0 yayında (yönlendirme taraması: otomatik tarama, yok sayma, durum simgesi,
  çoklu arama kelimesi, proje ve uygulama ayarı). Offscreen deneme betiği çalışma klasöründe
  (QtWebEngineWidgets QApplication'dan önce içe aktarılmalı; XDG_CONFIG_HOME ile ayrı ayar).
  Store gönderimi kullanıcı kararını bekliyor.
- 2 Aralık: 0.17.1 yayında (F6 panel geçişi, koyu PDF, CLI yok sayma, quran.com hiza
  denetimi, Tefsir Kütüphanesi yeni adres). Belgeler docs/ altında GitHub Pages'te,
  iki belge sınama turu yapıldı (Codex + temiz Claude; agy devret aracında efor hatası).
  Örnek kitaplar docs/ornekler (İhlas, 13 tefsir). Store taslağı: paket 0.16.0, özellikler
  tamam; fiyat, yaş anketi, ekran görüntüleri, İngilizce sayfa, runFullTrust gerekçesi kaldı.
  Bekleyen: Android (yeni bağlam), ağaç kısayolu (düşünülecek), Urduca 006-011/006-013 hizasız.
- 2 Aralık: GitHub'daki kullanıcı belgeleri (docs/) şu an Türkçe, ancak kolaylıkla çok dilli hale getirilebilir yapıda olmalı; Android belgeleri yazılıp belgeler düzenlenirken bu çok dillilik konusuna da bakılacak.
- 3 Aralık (kalıcı dal kuralı, kullanıcı kararı): `main` dalı yalnız herkese açık, test edilmiş, yayına hazır sürümler içindir. Bütün geliştirmeler `gelistirme` dalında yapılır ve test için `origin/gelistirme` dalına gönderilir; her şey yolundaysa en son `main` dalına aktarılır.
