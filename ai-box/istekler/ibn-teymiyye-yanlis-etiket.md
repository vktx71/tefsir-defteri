# Hata: 005-016 kaydı yanlış etiketli

Durum: Tamamlandı, 23 Eylül 2026. Ayrıntı ai-box/project-live.md (23 Eylül 2026 kaydı).

Tarih: 15 Eylül 2026
Tür: veri hatası, düzeltilmeli

## Sorun

`config/tefsirler.json` içindeki kayıt:

```
id: 005-016
name: Tefsir (Ibn Teymiyye)
author: Ibn Teymiyye
itikad: itikadda Selefi - Ehl-i Sünnet dışı
amel: Hanbeli
source_id: 005
source_tefsir_id: 22
```

altafsir.com'da 22 numaralı kitap İbn Teymiyye'ye ait değil. O numara
Nizâmüddin en-Nîsâbûrî'nin Garâibü'l-Kur'ân ve Regâibü'l-Furkân adlı
eseri.

Doğrulama: sayfanın kendi künyesi bunu yazıyor.

```
https://www.altafsir.com/Tafasir.asp?tSoraNo=2&tAyahNo=255&tTafsirNo=22&...
meta name="description" content="(غرائب القرآن و رغائب الفرقان/القمي النيسابوري)"
```

Sitenin tefsir açılır listesinde de aynı kayıt şöyle geçiyor:
`22 | غرائب القرآن و رغائب الفرقان/القمي النيسابوري (ت 728 هـ)`

altafsir.com kataloğunda İbn Teymiyye tefsiri hiç yok. Yani bu kayıt
kurulduğundan beri yanlış eseri indiriyor ve yanlış adla sunuyor.

## Etkisi

İki yönlü:

Kullanıcı İbn Teymiyye okuduğunu sanarak Nîsâbûrî okuyor. Mezhep
etiketine bakarak seçim yapan biri için bu ciddi bir yanılma; kayıt
"Ehl-i Sünnet dışı" işaretliyken gelen metin Eş'arî ve Şafiî çizgide bir
eser.

Daha önce bu tefsirle üretilmiş projeler varsa onların içindeki metin de
yanlış adla etiketlenmiş durumda. Düzeltme yapılırken önbellekteki
005-016 verisinin de gözden geçirilmesi, gerekirse silinip yeniden
çekilmesi gerekir.

## Düzeltme

Kayıt silinmemeli, yeniden adlandırılmalı. İndirilen metin geçerli ve
değerli bir eser.

```
id: 005-016
name: Garaibu'l-Kur'an ve Regaibu'l-Furkan (Nisaburi)
author: Nizamuddin el-Hasen b. Muhammed en-Nisaburi
itikad: Eş'ari
amel: Şafii
vefat: 728h
source_id: 005
source_tefsir_id: 22
```

## İbn Teymiyye tefsiri eklenebilir mi

Şu an hayır.

altafsir.com'da yok. tafsir.app'in kitap listesinde `ibn-taymiyyah`
kısaltması görünüyor ama sınanan beş ayetin (2:255, 18:10, 4:34, 112:1,
67:1) hiçbirinde metin dönmedi; kayıt listede duruyor ama içerik boş.
quran.com kataloğunda da yok.

İbn Teymiyye'nin müstakil ve tam bir tefsiri zaten yok; elimizdeki
"tefsir" onun çeşitli eserlerinden yapılmış derlemeler. Aynı çizgiden
tam bir eser istenirse tafsir.app'teki `ibn-alqayyim` (İbn Kayyim
el-Cevziyye, 751h) kaydı sınamada dolu metin döndürdü, o değerlendirilebilir.
