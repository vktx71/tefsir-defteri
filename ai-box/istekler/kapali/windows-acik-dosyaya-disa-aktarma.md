---
baslik: Windows'ta çıktı dosyası açıkken dışa aktarma ham WinError 5 veriyor
tarih: 2026-11-20
surum: v0.14.1
kaynak: windows-testi
oncelik: sirada
cozum_surumu: v0.14.2
durum: cozuldu
---

0.14.0'daki `atomic_output_path` (geçici dosyaya yaz, `os.replace` ile
yerine koy) Windows'ta hedef dosya başka bir programda açıkken
başarısız oluyor. PDF okuyucuların çoğu dosyayı silme paylaşımı
vermeden açar. Deneme: `disa-aktarim.pdf` okuma kilidiyle açıkken
`export --format pdf`:

    HATA: [WinError 5] Erişim engellendi:
    '...\exports\.disa-aktarim.hnvp_riq.pdf' -> '...\exports\disa-aktarim.pdf'

İyi taraf: eski kitap bozulmadı, yeni geçici dosya silindi.

İstenenler:
- `os.replace` çağrısında `PermissionError` yakalanınca birkaç kez
  (ör. 5 kez, 200 ms arayla) yeniden dene; yine olmazsa anlaşılır
  Türkçe ileti: "<dosya> başka bir programda açık. Kapatıp yeniden
  deneyin." Arayüzde de aynı ileti çıksın (iletişim penceresi olarak,
  hata günlüğüne düşmeden).
- Süreç yarıda öldürülürse (bilgisayar yeniden başladı) geçici dosya
  kalıyor: `exports` altında 0 baytlık `.disa-aktarim.97o939qq.pdf`.
  Windows'ta nokta ile başlayan dosya gizli değil, kullanıcı görür.
  Dışa aktarma başlarken aynı dizindeki `.<ad>.*<uzantı>` kalıntılarını
  (ör. bir saatten eski olanları) silmek yeterli.

Küçük ek: Arapça adlı projede (klasör "proje") çıktı adı
"disa-aktarim.pdf" oluyor; klasör adıyla aynı ("proje.pdf") olması
daha tutarlı.

Çözüm (v0.14.2): os.replace PermissionError'da 5 kez 200 ms arayla yeniden deneniyor, olmazsa OutputFileLockedError "<ad> başka bir programda açık. Kapatıp yeniden deneyin." (arayüzde önek ve günlük olmadan uyarı penceresi); başlarken bir saatten eski `.<ad>.XXXXXXXX<uzantı>` kalıntıları siliniyor; Latin dışı adlı projede çıktı proje klasörünün adını alıyor.
