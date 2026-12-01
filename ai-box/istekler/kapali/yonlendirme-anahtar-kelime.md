---
durum: cozuldu
cozum_surumu: v0.16.0
oncelik: orta
surum: v0.16.0
kaynak: kullanici (Kâhya sohbeti, 1 Aralık 2026)
---

# Yönlendirme taraması: çoklu arama kelimesi, ad değişikliği, proje ve uygulama ayarı

Önceki iş: ai-box/istekler/kapali/capraz-referans-yok-say.md (commit dd5333b).
Kullanıcı kararları (onaylı):

1. Bir kaynağa birden fazla arama kelimesi verilebilsin, virgülle ayrılmış
   (config `cross_ref_keyword` ve penceredeki kutu). Kelimelerden herhangi biri
   eşleşince referans sayılır; kısa metin sınırı kontrolü de her kelimeye bakar.
   Tefsir Sitesi (kaynak 001) varsayılanı "bkz:, için bak:" olsun.
   Gerekçe (şefin önbellek analizi): 001'de kısa yönlendirme sayfalarının
   yarısı "Âyetin tefsiri için bak:10 ﴾ 9 ﴿" kalıbında (22 sayfa), şu an
   hiç yakalanmıyor; "Bkz. Ayet:8" kalıbı (24 sayfa) yakalanıyor. Bu iki
   örnekle test yaz. Otomatik tarama varsayılanı yine kısa metin (genişletilmiş değil).
2. Kullanıcıya görünen ad "çapraz referans" yerine "yönlendirme":
   menü ve pencere "Yönlendirme taraması", durum simgesi erişilebilir adı
   "Çözülmemiş yönlendirme: N". Kod içi adları değiştirmek gerekmez.
3. Pencerede değiştirilen arama kelimesi o projeye kaydedilsin, kendiliğinden
   tarama da kayıtlı kelimeyi kullansın; kelime değişince tarama yenilensin.
   Boş bırakılırsa o kaynak taranmaz.
4. Uygulama ayarlarında kaynak başına varsayılan arama kelimesi düzenlenebilsin.
   Öncelik: proje ayarı > uygulama ayarı > config varsayılanı. Yeni proje
   uygulama ayarını kullanır.

Çözüm: virgüllü kelimeler (parse_keywords), proje alanı `crossref_keywords`, uygulama ayarı `crossref_keywords` (Ayarlar penceresi), görünen ad "Yönlendirme". Test: tests/test_yonlendirme_anahtar_kelime.py.
