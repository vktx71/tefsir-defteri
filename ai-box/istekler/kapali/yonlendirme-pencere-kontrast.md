---
cozum_surumu: v0.16.0
durum: cozuldu
oncelik: yuksek
surum: v0.16.0
kaynak: sef denemesi (1 Aralık 2026)
---

# Yönlendirme penceresi: kelime grubunda karşıtlık ve eksik satır

Şef offscreen görüntüsünde (koyu tema, 900x720) iki sorun gördü:

1. Arama kelimesi grubunun (yeni kaydırılabilir alan) arka planı AÇIK
   (beyazımsı), etiketler soluk açık gri; okunmuyor. Kullanıcı az görüyor.
   Kaydırma alanının iç widget'ı tema arka planını almalı (örn. viewport/
   widget autoFillBackground ya da QScrollArea'nın palette/stylesheet'i tema
   ile uyumlu), etiket rengi temanın metin rengi olmalı. Açık temada da doğru
   görünsün. Ayrıca grup 3 satırdan fazlasını kesik gösteriyor (3. satır yarım);
   tam satır yüksekliğine göre ayarla.
2. Özet "4 yönlendirme bulundu (0 tanesi projede yok)" diyor; biri yok sayılmış
   (gizli), ama listede yalnız 2 satır var (Ayet 8 -> 15, Ayet 9 -> 15).
   Tarama sonucu: (ayet, hedef) = (7,15), (8,15), (9,15), (9,10); (9,10) yok
   sayılmış. (7,15) satırı neden görünmüyor, incele. Proje: Şems 91:7,8,9,15,
   tefsirler 001-xxx (Tefsir Sitesi alt tefsirleri), initial_results ile açılış.
   Özetteki sayılar listedekiyle tutarlı olsun (yok sayılan ayrıca belirtilsin).
Testle doğrula.

Çözüm: Kaydırma alanının viewport'u kendi açık zeminini boyuyordu; artık
boyamıyor, pencerenin tema zemini ve etiket rengi görünüyor. Alan yüksekliği
gösterim anında gerçek satır ölçüleriyle 3 tam satıra ayarlanıyor. Özet yok
sayılanları ayrıca sayıyor ("N bulundu: X listede, Y yok sayıldı"). (7,15)
satırı birebir kurulan testte listede görünüyor; gizlenmesinin tek yolu yok
sayılmış olması. Şefin projesinde iki kayıt yok sayılmış olabilir; yeni özet
bunu açıkça gösterir.
