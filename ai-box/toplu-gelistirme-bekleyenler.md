# Toplu geliştirmede yapılacaklar

Acil olmayan, bir sonraki toplu geliştirme turunda ele alınacak işler.

## Okuma ekranı

- Defter bilgi sekmesinden "Bu ayeti bu tefsirde gizle" seçilince, o ayet o
  sırada okuma sekmesinde açıksa metin ekranda kalıyor; yalnız "yok sayıldı"
  uyarısı çıkıyor. Ağaçtan kalkıyor ama açık sekme kapanmıyor ya da
  değişmiyor. Kaynak: ai-box/yayin-hazirligi-android.md (12 Aralık 2026).
  Kod: kmp/shared/.../ui/defter/DefterBilgiSekmesi.kt, DefterModeli.kt.

## Talep gelirse

- Yalnız tek bir ayete başka tefsir ekleme. Şimdi eklenen tefsir bütün
  ayetlere eklenir, istenmeyenler yok sayılır (eski Python sürümünde de böyle).
