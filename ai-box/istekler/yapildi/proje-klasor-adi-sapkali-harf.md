---
baslik: Proje klasör adında şapkalı harfler alt çizgiye dönüyor
tarih: 2026-11-19
surum: v0.12.1
kaynak: windows-testi
oncelik: sirada
durum: cozuldu
cozum_surumu: 0.13.0
---

`new --name "Fâtiha Çalışması"` klasörü ve dosyayı
`F_tiha Calismasi\F_tiha Calismasi.tdp` olarak açıyor. Türkçe harfler
sadeleşiyor ama `â`, `î`, `û` gibi şapkalı harfler `_` oluyor; dinî
metin adlarında bu harfler çok sık. Kaynak: `src/utils/path_utils.py`,
`_TURKISH_MAP` yalnız Türkçe harfleri çeviriyor, kalan her şeyi
`_UNSAFE` alt çizgiye çeviriyor. Bu Windows'a özgü değil, Linux'ta da
aynı.

Yan etkisi: kılavuzdaki örnek (`--project ".../<proje adı>"`) proje adı
ASCII değilse çalışmıyor; kullanıcı ya da ajan görünen adla yol kurunca
"Proje dosyası bulunamadı" alıyor.

İstenen: önce NFKD ayrıştırıp birleşik işaretleri atmak (â→a, î→i,
û→u, é→e), Türkçe eşlemeyi koruyup kalan güvensiz karakterleri ondan
sonra temizlemek. Ayrıca `--project` görünen adı ya da son projeler
listesindeki adı da kabul edebilir (yol yoksa recent listesinde ada
göre ara).
