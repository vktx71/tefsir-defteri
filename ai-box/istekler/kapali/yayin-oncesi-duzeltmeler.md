# Yayın öncesi düzeltmeler (iki inceleme raporundan)

durum: cozuldu
cozum_surumu: v0.14.0
oncelik: yuksek
surum: 0.14.0
tarih: 20 Kasım 2026
kaynak: yayin-oncesi-inceleme

## Bağlam

Uygulama herkese açık yayınlanacak. Yayından önce iki model projeyi
yalnız okuyarak inceledi ve rapor yazdı:

- `ai-box/yayin-oncesi-rapor-astra.md` (GPT 6.2 Astra, 30 bulgu)
- `ai-box/yayin-oncesi-rapor-fable.md` (Fable 5.2)

## Yapılacaklar

1. İki raporu oku ve birleştir: `ai-box/yayin-oncesi-rapor-birlesik.md`.
   Aynı bulguyu bir kez yaz, hangi raporda geçtiğini belirt (Astra, Fable,
   ikisi). Önem sırasına diz. Raporlar yanlışsa ya da bulgu koda bakınca
   doğrulanmıyorsa birleşik raporda "doğrulanmadı" diye işaretle, düzeltme.
   İki özgün rapor olduğu gibi kalır.
2. Doğrulanan bulguları düzelt: önce kritik ve yüksek, sonra orta,
   yapılabiliyorsa düşük. Özellikle: önbellek silmenin kaydedilmemiş yolu
   silmesi, tefsir sırası değişince seçimin düşmesi, ikinci pencerenin
   kayıtlı ayeti geri alması, yarım indirmenin "indirildi" sayılması, EPUB
   bölmede başlık ve sağdan sola yön kaybı, Arapça sarmada kaçışlanmış
   etiketin gerçek etikete dönüşmesi, Windows kurulumunun eski dosyaları
   silmemesi, başlatıcının çalışma dizinini değiştirmesi, güvenlik kaydı olan
   kilitli bağımlılıkların yükseltilmesi, belgelerdeki eski bilgiler
   (SECURITY.md sürümü, Flatpak tanıtımı vb.), Enter ve Tab klavye sorunları.
3. Ekran okuyucu (NVDA, Orca) bulguları kullanıcı kararıyla KRİTİK DEĞİL,
   yayını bekletmez. Kolayca çözülebiliyorsa çöz; zor ya da riskliyse
   ertele ve birleşik raporda "ertelendi" diye yaz.
4. Her düzeltmeye uygun test yaz ve koş. Bağımlılık yükseltmesinden sonra
   bütün test paketini koş.
5. Sonunda birleşik raporun her bulgusunun yanına durumunu yaz:
   düzeltildi, ertelendi, doğrulanmadı.

## Ürün kararı

Davranışı ya da arayüzü değiştiren bir karar gerekirse varsayım yapma,
soruyu sonucunun başına yaz.

## Çözüm

Birleşik rapor `ai-box/yayin-oncesi-rapor-birlesik.md`; her bulgunun durumu orada. Testler `tests/test_yayin_oncesi.py`.
