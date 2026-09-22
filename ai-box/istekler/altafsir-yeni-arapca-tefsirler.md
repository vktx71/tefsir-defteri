# altafsir.com kaynağından yeni Arapça tefsirler

Durum: Tamamlandı, 23 Eylül 2026. Ayrıntı ai-box/project-live.md (23 Eylül 2026 kaydı).

Tarih: 15 Eylül 2026

## Gerekçe

Kaynak 005 (altafsir.com) uygulamada tanımlı ve çalışıyor, ama sitenin
kataloğundan yalnız 20 tefsir kayıtlı. Sitenin tefsir açılır listesinde
yaklaşık 90 eser var. Aşağıdaki eserler Ehl-i Sünnet çizgisinde, telif
süresi dolmuş (müellifleri klasik dönem), ve uygulamada karşılığı yok.

Kod değişikliği gerekmiyor. Kaynak 005'in url_pattern'i bunların hepsini
zaten karşılıyor; yapılacak iş `config/tefsirler.json` dosyasına yeni
kayıt eklemek.

## Doğrulama yöntemi

Her aday için beş ayet çekildi: 2:255, 18:10, 67:1, 4:34, 112:1.
İçerik `TD class='TextArabic'` bloğundan alındı, ayet başlığı
(`H2 class='TextAyah'`) çıkarıldı. Karşılaştırma tabanı olarak zaten
kayıtlı olan Taberi (no 1) kullanıldı; o beş ayette 1254 ile 3423 karakter
arasında metin döndürüyor.

Not: istek gönderirken tarayıcı User-Agent'ı ve oturum çerezi gerekiyor.
Çerezsiz istek sayfayı döndürüyor ama tefsir gövdesi boş geliyor. Mevcut
indirici bunu yapıyorsa sorun yok, yapmıyorsa eklenmeli.

Not: uzun tefsirlerde ayet başına içerik sayfalara bölünüyor; sayfanın
altında 1 2 3 ... şeklinde sayfa bağlantıları çıkıyor. Yalnız ilk sayfa
alınırsa metnin bir kısmı kaybolur.

## Önce düzeltilmesi gereken hata

Ayrıntı ve doğrulama artık ayrı dosyada: `ibn-teymiyye-yanlis-etiket.md`
Aşağıdaki özet orada genişletilmiştir.

`005-016` kaydı "Tefsir (Ibn Teymiyye)" adıyla duruyor ve
`source_tefsir_id` değeri 22. altafsir.com'da 22 numara İbn Teymiyye
değil, Nizâmüddin en-Nîsâbûrî'nin Garâibü'l-Kur'ân ve Regâibü'l-Furkân
adlı eseri. Sayfanın meta açıklaması bunu doğruluyor:
`(غرائب القرآن و رغائب الفرقان/القمي النيسابوري)`

altafsir kataloğunda İbn Teymiyye tefsiri hiç yok. Yani bu kayıt yanlış
etiketli; indirilen metin Nîsâbûrî'ye ait.

Düzeltme: ad "Garaibu'l-Kur'an (Nisaburi)", yazar "Nizamuddin
en-Nisaburi", itikad "Eş'ari", amel "Şafii", vefat 728h. Bu aynı zamanda
bir kazanç, çünkü Nîsâbûrî Ehl-i Sünnet çizgisinde ve mevcut kayıt
"Ehl-i Sünnet dışı" olarak işaretliydi.

## Eklenecek tefsirler

Beş ayetin beşinde de dolu metin dönenler. Öncelik sırası bende önemli
görülene göre.

| no  | eser | müellif | vefat | itikad | amel |
|-----|------|---------|-------|--------|------|
| 94  | Te'vîlâtü Ehli's-Sünne | el-Mâtürîdî | 333h | Maturidi | Hanefi |
| 28  | İrşâdü'l-Akli's-Selîm | Ebussuud Efendi | 951h | Maturidi | Hanefi |
| 52  | Rûhu'l-Meânî | el-Âlûsî | 1270h | Eş'ari | Hanefi |
| 19  | el-Bahru'l-Muhît | Ebû Hayyân el-Endelüsî | 754h | Eş'ari | Şafii |
| 18  | Lübâbü't-Te'vîl | el-Hâzin | 725h | Eş'ari | Şafii |
| 75  | el-Keşf ve'l-Beyân | es-Sa'lebî | 427h | Eş'ari | Şafii |
| 25  | Nazmü'd-Dürer | el-Bikâî | 885h | Eş'ari | Şafii |
| 92  | el-Hidâye ilâ Bulûği'n-Nihâye | Mekkî b. Ebî Tâlib | 437h | Eş'ari | Maliki |
| 104 | Tefsîru'l-Kur'âni'l-Azîz | İbn Ebî Zemenîn | 399h | Eseri | Maliki |
| 24  | el-Lübâb fî Ulûmi'l-Kitâb | İbn Âdil | 880h | Eş'ari | Hanbeli |
| 23  | el-Cevâhirü'l-Hisân | es-Seâlibî | 875h | Eş'ari | Maliki |
| 112 | es-Sırâtü'l-Müstakîm | el-Kâzerûnî | 923h | Eş'ari | Şafii |
| 96  | Hâşiye ale'l-Celâleyn | es-Sâvî | 1241h | Eş'ari | Maliki |
| 88  | et-Teshîl li-Ulûmi't-Tenzîl | İbn Cüzey el-Gırnâtî | 741h | Eş'ari | Maliki |
| 60  | el-Vecîz | el-Vâhidî | 468h | Eş'ari | Şafii |
| 102 | Mehâsinü't-Te'vîl | el-Kâsımî | 1332h | Eseri | müstakil |

### İkinci öbek: örtüşme ya da tartışma sebebiyle sonraya

| no  | eser | not |
|-----|------|-----|
| 90  | en-Nehru'l-Mâdd / Ebû Hayyân | 19 numaranın muhtasarı, ikisi birlikte gereksiz |
| 67  | Mukâtil b. Süleymân (150h) | en erken tam tefsir, itikadî yönü tartışmalı |
| 95  | Tefsîru'l-Ceylânî (713h) | nisbeti tartışmalı |

### Üçüncü öbek: tasavvufî işârî

Uygulamada bu türden Kuşeyrî, Bursevî ve İbn Acîbe zaten var. İstenirse:
30 es-Sülemî (412h), 29 et-Tüsterî (283h), 32 el-Baklî (606h),
97 Necmeddin Dâye (618h).

### Eklenmemesi önerilenler

Ölçümde çoğu ayette boş dönenler: 79 es-Semîn el-Halebî,
91 et-Taberânî, 111 er-Ress'ânî, 103 Reşid Rıza el-Menâr,
101 Abdürrezzak es-San'ânî, 100 en-Nesâî, 99 Süfyân es-Sevrî,
78 Mücâhid, 105 es-Sicistânî, 106 İbnü'l-Cevzî Tezkiretü'l-Erîb,
20 İbn Arafe. Bunların `complete` değeri false olarak eklenmesi de
düşünülebilir ama kullanıcı deneyimini bozar.

Ehl-i Sünnet dışı oldukları için kapsam dışı bırakılanlar: 2 Zemahşerî
(Mu'tezilî), 3 et-Tabersî, 38 el-Kummî, 39 et-Tûsî, 41 Feyz-i Kâşânî,
56 et-Tabâtabâî, 110 el-Bahrânî (Şiî), 47 el-A'kam, 89 Zeyd b. Ali
(Zeydî), 48 el-Hevvârî, 49 ve 50 Etfiyyiş, 51 el-Halîlî (İbâdî),
40 Molla Sadrâ.

Telif süresi dolmadığı için kapsam dışı: 54 İbn Âşûr (1393h / 1973),
55 eş-Şınkîtî (1973), 76 eş-Şa'râvî (1998), 68 el-Kattân (1984),
71 Es'ad Hûmed (2011), 66 el-Cezâirî, 83 ve 84 ve 85 es-Sâbûnî,
98 es-Sa'dî (1957), 65 el-Müntehab. Bunlardan Sa'dî ve Tantâvî zaten
kaynak 006 üzerinden kayıtlı.


---

# REVİZYON - 15 Eylül 2026 (aynı gün, sonraki tur)

Bu dosya yazıldıktan sonra quran.com ve tafsir.app da tarandı. Sonuçlar
yukarıdaki öncelik sırasını değiştiriyor.

## quran.com

Yeni bir şey yok. Katalogda 20 kayıt var ama Arapça olanlar yalnız yedi
tane (14, 15, 16, 90, 91, 93, 94) ve yedisi de uygulamada zaten kayıtlı.
Kalanlar Bengalce, Urduca, Rusça, Kürtçe ve İngilizce.

Hem `api.quran.com/api/v4/resources/tafsirs` hem
`api.qurancdn.com/api/qdc/resources/tafsirs` aynı sonucu veriyor.
Bu kaynak Arapça açısından tükenmiş durumda.

## tafsir.app bu listenin çoğunu gereksiz kılıyor

Ayrıntı: `tafsir-app-yeni-kaynak.md`

tafsir.app aynı eserleri çok daha dolu metinle, sayfalama olmadan,
çerez gerektirmeden veriyor. Bakara 255 için Âlûsî altafsir'de 3487,
tafsir.app'te 34692 karakter.

Yukarıdaki 16 eserlik listeden 12'si tafsir.app'te de var ve orada daha
iyi durumda: 19 Ebû Hayyân, 28 Ebussuud, 52 Âlûsî, 75 Sa'lebî,
25 Bikâî, 92 Mekkî, 104 İbn Ebî Zemenîn, 24 İbn Âdil, 23 Seâlibî,
88 İbn Cüzey, 60 Vâhidî el-Vecîz, 102 Kâsımî. Bunlar tafsir.app
üzerinden eklenmeli, buradan değil.

## Yalnız altafsir'de olanlar

Bu kaynağın vazgeçilmez olduğu eserler şunlar. Hepsi tafsir.app'te yok.

| no | eser | müellif | vefat | itikad | amel |
|----|------|---------|-------|--------|------|
| 94 | Te'vîlâtü Ehli's-Sünne | el-Mâtürîdî | 333h | Maturidi | Hanefi |
| 18 | Lübâbü't-Te'vîl | el-Hâzin | 725h | Eş'ari | Şafii |
| 112 | es-Sırâtü'l-Müstakîm | el-Kâzerûnî | 923h | Eş'ari | Şafii |
| 96 | Hâşiye ale'l-Celâleyn | es-Sâvî | 1241h | Eş'ari | Maliki |
| 22 | Garâibü'l-Kur'ân | en-Nîsâbûrî | 728h | Eş'ari | Şafii |
| 95 | Tefsîru'l-Ceylânî | el-Ceylânî | 713h | - | - |

22 numara zaten kayıtlı, yalnız adı düzeltilecek.

Tasavvufî işârî çizgide yine yalnız altafsir'de olanlar: 30 es-Sülemî
(412h), 29 et-Tüsterî (283h), 32 el-Baklî (606h), 97 Necmeddin Dâye
(618h).

## Sonuç: önerilen sıra

1. 005-016 kaydının adını düzelt (veri hatası, tek satırlık iş).
2. tafsir.app'i 009 olarak ekle, oradaki eserleri kaydet.
3. altafsir'den yalnız yukarıdaki altı kaydı ekle; başta Mâtürîdî.
