---
durum: cozuldu
cozum_surumu: v0.16.0
oncelik: orta
surum: v0.16.0
kaynak: sef denemesi (1 Aralık 2026)
---

# Yönlendirme penceresinde sonuç listesi sıkışıyor

Şef görünmez kipte (offscreen) pencereyi açılış boyutunda (650x533) görüntüledi:
arama kelimesi kutuları, "Genişletilmiş" kutusu ve "Eşleşen metin" alanı
yeri kaplıyor; sonuç listesi yalnız BİR satır yüksekliğinde, yatay kaydırma
çubuğu çıkıyor, son sütundaki düğme ("Ayeti Kaldır"/"Yok say") kesiliyor.
Kullanıcı az görüyor, büyütme kullanıyor; liste en önemli alan.

İstenen: sonuç listesi pencerenin büyüyen (stretch) alanı olsun ve açılışta
en az birkaç satır görünsün; arama kelimesi grubu ve eşleşen metin alanı
sabit/küçük kalsın (ya da kelime grubu daraltılabilir olsun). Pencerenin
açılış boyutu içeriği sığdıracak kadar büyük olsun (ekrana sığacak sınırda).
Düğme sütunu kesilmesin. Testle doğrula (liste yüksekliği > başlık + 3 satır).

Çözüm: liste stretch alanı ve en az 5 satır; kelime grubu en çok 3 satırda kaydırılır; sütunlar içeriğe göre; açılış 900x720 (ekranın %90ına kısılır). Test: tests/test_yonlendirme_pencere_boyutu.py
