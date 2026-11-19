---
baslik: Diyanet sure haritası inemeyince ayetler sebepsiz 'İndirilemedi' alıyor
tarih: 2026-11-19
surum: v0.12.1
kaynak: windows-testi
oncelik: bos-zamanda
durum: cozuldu
cozum_surumu: 0.13.0
---

Windows testinde kuran.diyanet.gov.tr bağlantıyı sıfırladı (curl ile de
aynı; ağ ya da site kaynaklı, uygulama hatası değil). Bu durumda ilk ayet
"Ağ hatası (ConnectionError)" alıyor, sure haritası
(`_get_diyanet_ayah_map`) boş döndüğü için sonraki ayetler yalnız
"İndirilemedi" diyor, gerçek neden kayboluyor.

İstenen: harita indirme hatasının nedenini o surenin bütün ayetlerine
taşımak ("Sure listesi indirilemedi: ConnectionError") ve aynı koşuda
başarısız haritayı her ayet için yeniden istememek.
