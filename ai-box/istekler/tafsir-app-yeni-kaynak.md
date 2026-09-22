# Yeni kaynak: tafsir.app (الباحث القرآني) - 009

Durum: Tamamlandı, 23 Eylül 2026. Ayrıntı ai-box/project-live.md (23 Eylül 2026 kaydı).

Tarih: 15 Eylül 2026

## Gerekçe

Arapça tarafta en iyi kaynak bu çıktı. altafsir.com'dan hem daha zengin
hem teknik olarak çok daha kolay.

Karşılaştırma, aynı ayet (Bakara 255) ve aynı eser için gövde metni
uzunluğu:

| eser | altafsir | tafsir.app |
|------|----------|------------|
| Âlûsî, Rûhu'l-Meânî | 3487 | 34692 |
| Ebû Hayyân, el-Bahru'l-Muhît | 3862 | 22436 |
| Sa'lebî, el-Keşf ve'l-Beyân | 2737 | 21305 |
| Bikâî, Nazmü'd-Dürer | 3841 | 16713 |
| İbn Âdil, el-Lübâb | 2356 | 23830 |

Aradaki farkın sebebi altafsir'in ayet başına metni sayfalara bölmesi ve
tek istekte yalnız ilk sayfayı vermesi. tafsir.app metnin tamamını tek
sayfada döndürüyor.

## Kaynak tanımı

```
id: 009
name: Tafsir.app (el-Bahisu'l-Kur'ani)
url_pattern: https://tafsir.app/{tefsir_no}/{sure_no}/{ayet_no}
language: ar
encoding: utf-8
source_type: html
enabled: true
```

Sure ve ayet numarası sıfırsız, düz sayı. Tefsir kimliği sayı değil metin
kısaltması (slug), örnek: `https://tafsir.app/alaloosi/2/255`

Bu yüzden `source_tefsir_id` alanının metin kabul etmesi gerekiyor.
Mevcut kayıtlarda zaten metin olarak tutuluyor ("1", "15"), sorun
çıkmamalı, ama biçimlendirme yapan yer varsa gözden geçirilmeli.

### Teknik notlar

- Sayfa sunucu tarafında üretiliyor, JavaScript gerekmiyor.
- Çerez ya da oturum gerekmiyor, altafsir'in aksine.
- Sayfalama yok, metnin tamamı tek istekte geliyor.
- Kodlama UTF-8.
- Bilinmeyen kısaltma ya da içeriği olmayan ayet için sayfa yine 200
  dönüyor. Boş olduğunu anlamanın yolu: `meta name="description"` içeriği
  `تفسير · قراءات · مصاحف` ile başlıyorsa içerik yok demektir. Ayrıca boş
  sayfanın görünür metni 7325 karakter; bunun üzerine çıkan kısım gövde.
- Kitap listesi ana sayfanın HTML'inde `data-src=` öznitelikleriyle
  duruyor, oradan ayrıştırılabilir. Toplam 63 eser var (tefsir, ahkâm,
  meânî, garîb, i'râb, kıraat).

## Yalnız bu kaynakta olan eserler

Aşağıdakiler ne altafsir'de ne quran.com'da var. Hepsi telif süresi
dolmuş, Ehl-i Sünnet çizgisinde.

| slug | eser | müellif | vefat | not |
|------|------|---------|-------|-----|
| aljasas | Ahkâmü'l-Kur'ân | el-Cessâs | 370h | Hanefi, ahkâm |
| ahkam-ibn-alarabee | Ahkâmü'l-Kur'ân | İbnü'l-Arabî el-Meâfirî | 543h | Maliki, ahkâm |
| ilkia-alharrasee | Ahkâmü'l-Kur'ân | İlkiyâ el-Herrâsî | 504h | Şafii, ahkâm |
| ibn-abi-hatim | Tefsîru'l-Kur'âni'l-Azîm | İbn Ebî Hâtim | 327h | rivayet |
| samaani | Tefsîru'l-Kur'ân | es-Sem'ânî | 489h | Şafii |
| albaseet | et-Tefsîru'l-Basît | el-Vâhidî | 468h | Şafii |
| iejee | Câmiu'l-Beyân | el-Îcî | 905h | Şafii |
| fath-albayan | Fethu'l-Beyân | Sıddîk Hasan Han | 1307h | |
| ibn-alqayyim | Tefsîr | İbn Kayyim el-Cevziyye | 751h | derleme |
| zajjaj | Meâni'l-Kur'ân | ez-Zeccâc | 311h | dil |
| nahaas-meanings | Meâni'l-Kur'ân | en-Nehhâs | 338h | dil |
| farraa | Meâni'l-Kur'ân | el-Ferrâ | 207h | dil |
| akhfash | Meâni'l-Kur'ân | el-Ahfeş el-Evsat | 215h | dil |
| majaz-alquran | Mecâzü'l-Kur'ân | Ebû Ubeyde | 209h | dil |
| ghareeb-ibn-qutaybah | Garîbü'l-Kur'ân | İbn Kuteybe | 276h | garîb |
| altibyan-ghreeb | Garîbü'l-Kur'ân | İbnü'l-Hâim | 815h | garîb |
| iraab-alnahas | İ'râbü'l-Kur'ân | en-Nehhâs | 338h | i'râb |
| wahidi-asbab | Esbâbü'n-Nüzûl | el-Vâhidî | 468h | esbâb |
| alikleel | el-İklîl | es-Suyûtî | 911h | ahkâm |

Ahkâm kitapları yalnız hüküm ayetlerinde metin döndürüyor; bu eserin
tabiatı gereği, eksiklik değil. Ölçümde Nisa 34'te dolu, İhlâs 1'de boş
geldiler. Bu tür eserler için arayüzde "yalnız ilgili ayetlerde içerik
verir" notu düşünülebilir.

## altafsir ile örtüşen ama burada daha dolu olanlar

Şunlar her iki kaynakta da var; eklenecekse bu kaynaktan eklenmeli:
alaloosi (Âlûsî), albahr-almuheet (Ebû Hayyân), althalabi (Sa'lebî),
nathm-aldurar (Bikâî), abu-alsuod (Ebussuud), althaalabi (Seâlibî),
makki (Mekkî), zimneen (İbn Ebî Zemenîn), altasheel (İbn Cüzey),
lubab (İbn Âdil), aldur-almasoon (Semîn Halebî),
mahasin-altaweel (Kâsımî), alwajeez (Vâhidî el-Vecîz).

## Telif süresi dolmadığı için alınmayacaklar

mukhtasar (Merkez Tefsir), ibn-uthaymeen (1421h), saadi (1376h),
tadabbur-wa-amal, ahkam-altarayfi, siraaj-ghareeb,
almuyassar-ghareeb, iraab-daas, iraab-aldarweesh, aljadwal,
mujtaba-mushkil-iraab, ishtiqaqi.

## İbn Teymiyye notu

tafsir.app'in kitap listesinde `ibn-taymiyyah` kısaltması görünüyor ama
sınanan beş ayetin hiçbirinde metin dönmedi. Yani burada da kullanılabilir
durumda değil. Ayrıntı için `ibn-teymiyye-yanlis-etiket.md` dosyasına
bakınız.
