---
baslik: Diyanet: tek ayetlik surede neden yine 'İndirilemedi' kalıyor
tarih: 2026-11-19
surum: v0.13.1
kaynak: windows-testi
oncelik: bos-zamanda
durum: cozuldu
cozum_surumu: v0.13.2
---

0.13.1'de Diyanet sure haritası düzeltmesi Fâtiha'da çalışıyor: yedi
ayetin hepsi "Sure listesi indirilemedi: Ağ hatası (ConnectionError)"
diyor. Aynı koşuda Bakara 255 (projede Bakara'dan yalnız bu ayet var)
yine nedensiz "İndirilemedi" aldı.

O anda site Windows'tan Fâtiha sayfasına 403, Bakara sayfasına
bağlantı sıfırlama döndürüyordu (curl ile görüldü). Olası nedenler:
403 ya da başka bir yanıtta `_download_raw` hata metni bırakmadan
`None` döndürüyor; ya da harita indi ama içi boş çıktı (engel sayfası)
ve bu durumda da neden yazılmıyor. İstenen: haritanın boş döndüğü her
yolda neden yazılsın ("Sure listesi boş geldi", "Sunucu 403 yanıtı
verdi" gibi). Bir birim testiyle 403 ve boş sayfa durumları
sınanabilir.

Çözüm: boş/engelli sure sayfası "Sure listesi boş geldi" nedeniyle bütün ayetlere taşınıyor; 403 nedeni testle sabitlendi (tests/test_surum_0_13_2.py).
