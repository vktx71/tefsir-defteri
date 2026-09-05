# Gruplu ayetlerde tefsir metni her ayette bastan tekrar ediyor

Kurulu surum: 0.8.2

## Durum

Klasik tefsirlerin cogu ayetleri gruplayarak yorumlar. Altafsir.com bu
gruplarin metnini gruptaki HER ayet icin ayni sekilde dondurur.
Onbellekte olculen tekrar orani kucuk degil:

- Ibn Kesir, Fatiha: 7 ayet, 7 tekil blok
- Ibn Kesir, Bakara: 286 ayet, 169 tekil blok
- Ibn Kesir, Al-i Imran ilk 71 ayet: 27 tekil blok

Yani Ibn Kesir'de ayetlerin yaklasik yarisi bir onceki ayetin metninin
birebir kopyasi.

Disa aktarma bunu goz onune almiyor. Her ayet icin ayri bir bolum
aciliyor ve ayni metin yeniden basiliyor. Sonuc: PDF sayfa sayisi
gercek icerigin iki kati, EPUB'da okuyucu ayni paragraflari pes pese
uc dort kez okuyor.

## Beklenen

Disa aktarmada ardisik ayetlerin tefsir metni birebir ayniysa tek bolum
uretilsin, baslik da araligi gostersin. Ornek:

    Al-i Imran - Ayet 38-40 - Tefsirul-Kur'anil-Azim (Ibn Kesir)

Bu birlestirme kaynagin kendi grubunu geri kazandirir; okuyucu ayetin
hangi grup icinde yorumlandigini da gorur.

Secenek olarak sunulabilir: `export --birlestir` ya da proje ayari.
Varsayilan acik olmasi daha dogru gorunuyor, cunku tekrar hicbir sey
kazandirmiyor.

## Gecici cozum

`project ignore` ile gruptaki ilk ayet disindaki ayetler o tefsir icin
listeleme disi birakilabiliyor. Ise yariyor ama baslik hala tek ayet
gosteriyor ve her proje icin disaridan hesaplama gerektiriyor.
