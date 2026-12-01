---
cozum_surumu: v0.17.1
durum: cozuldu
oncelik: yuksek
surum: v0.17.1
kaynak: kullanici (Kâhya sohbeti, 2 Aralık 2026)
---

# quran.com hiza hatası, Tefsir Kütüphanesi indirme hatası, örnek kitaplar

## 1. quran.com kayık veri (yüksek)
api.quran.com/api/v4/tafsirs/170/by_ayah/112:1 dönen tafsir.verses anahtarları
['111:5','112:1','112:2','112:3'], metin ise Tebbet (Ebu Leheb). 111:1 ise
['110:3','111:1',...] ve Nasr ile başlıyor. Yani bazı tefsirlerde metin bir grup
kayık. Uygulama 112:1 için Ebu Leheb metnini gösteriyor.
İstenen: indirici, dönen metnin istenen ayete ait olduğunu doğrulasın (verses
anahtarları ve gerekirse grubun ilk ayeti). Kayık gruplarda doğru metni bul
(ör. komşu ayet çağrısıyla istenen ayeti İLK ayet olarak içeren grubu ara) ya
da bulunamazsa "kaynakta hizasız" diye işaretleyip yanlış metni kaydetme.
Önbellekteki eski yanlış kayıtlar için de bir denetim/yeniden indirme yolu.
Bütün quran.com tefsirlerinde (006-xxx) etkisini ölç; test yaz (ağ çağrısını
taklit et).

## 2. Tefsir Kütüphanesi (008-001) İhlas 112:1-4 indirmesi
"Adres güvenlik denetiminden geçmedi" hatası. Nedenini bul, düzelt.

## 3. Örnek kitaplar belgelerde
docs/ornekler/ altında ihlas-ornek.pdf, ihlas-ornek-koyu.pdf, ihlas-ornek.epub
(şef koydu). İhlas, 4 ayet, ayete göre gruplu; tefsirler: Türkçe Celaleyn,
Kurtubi (001), Kur'an Yolu (003), Ömer Nasuhi Bilmen (004); Arapça İbn Kesir,
Celaleyn (005), Sem'ani (009); İngilizce İbn Kesir (006-003), Celaleyn (010);
Urduca, Bengalce İbn Kesir, Kürtçe Rebar (006). Rusça çıkarıldı (madde 1).
Ana sayfaya ve docs/nasil/e-kitap.html'e "Örnekleri indir" bölümü: üç dosya,
boyutları, ne içerdiği, kaynak siteler ve "Bu örnekler yalnız uygulamayı
tanıtmak içindir; metinlerin hakları kaynaklarına aittir" notu.
Madde 1 düzelince Rusça eklenip örnekler yeniden üretilecek (şef yapar).

Sürüm 0.17.1. Commit atamazsan staged bırak.

## Çözüm (v0.17.1)
1. İndirici `tafsir.verses` anahtarlarını denetliyor. Kayık imzası: ilk anahtar
   bir surenin son ayeti, kalanlar sonraki surede. Bu durumda istenen ayet ilk
   anahtar değilse son anahtardan sonraki ayet sorgulanır; o yanıt da aynı
   imzayı taşıyorsa metni alınır, taşımıyorsa ya da istenen ayet anahtarlarda
   yoksa "Kaynakta hizasız" hatası verilir, kaydedilmez. Eski kayıtlar için
   `tefsir-defteri cache --hiza-denetle [--tafsirs ...]`. Ölçüm (20 tefsir, 8
   sınır ayeti): 006-018 (Rusça Sa'di) kayık, doğru metin bulunuyor; 006-011
   (Urduca Beyanü'l-Kur'an) sınırda kayık, metin yalnız ilk ayeti açıklıyor →
   hizasız; 006-013 (Urduca Tezkir) 97:1'de anahtarlar 96'yı gösteriyor →
   hizasız (96:1 de Kadir metnini veriyor, anahtarlardan anlaşılmıyor);
   006-010 ve 006-017 Felak-Nas birleşik şerh, doğru veri. Diğer 15 temiz.
2. Site tefsir.tevessum.com'a taşınmış, eski adres ana sayfaya 301 veriyordu
   (izinsiz alan adı → engel). Kaynak 008 yeni `section_json` türüyle sure
   JSON'larından iniyor; tefsir numaraları korunup `book_slugs` ile eşleniyor.
3. Ana sayfa ve docs/nasil/e-kitap.html'e "Örnekleri indir" bölümü eklendi.
