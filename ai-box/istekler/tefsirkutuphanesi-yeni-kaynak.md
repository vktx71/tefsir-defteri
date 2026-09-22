# Yeni kaynak: tefsirkutuphanesi.net (008)

Durum: Tamamlandı, 23 Eylül 2026. Ayrıntı ai-box/project-live.md (23 Eylül 2026 kaydı).

Tarih: 15 Eylül 2026

## Gerekçe

Kaynak 001 tefsirsitesi.com'dan 13 Türkçe tefsir çekiyor.
tefsirkutuphanesi.net aynı aileden ikinci bir site ve dosya düzeni
birebir aynı biçimde: kitap, sure, ayet, htm. Sitede 17 tefsir listeli
ve bunların beşi uygulamada hiç yok.

En önemlisi İbn Kesir'in Türkçesi. Uygulamada İbn Kesir yalnız Arapça
(005-005, 006-002) ve İngilizce (006-003, 007-001) olarak var, Türkçesi
yoktu. Seyyid Kutub ve Mevdudi ise hiçbir dilde yoktu.

## Kaynak tanımı

```
id: 008
name: Tefsir Kütüphanesi (tefsirkutuphanesi.net)
url_pattern: https://tefsirkutuphanesi.net/Kitaplar/Tefsir/{tefsir_no:02d}/{sure_no:03d}/{ayet_no:03d}.htm
language: tr
encoding: utf-8
file_extensions: [".htm", ".html"]
requires_iframe_extraction: false
```

Doğrulandı: dosyalar doğrudan erişilebiliyor, oturum, çerez ya da
JavaScript gerekmiyor. İçerik iframe içinde değil, dosya doğrudan HTML
parçası. Kodlama UTF-8. Bazı dosyalar HTML varlık kodu kullanıyor
(&#351; gibi), çözümlenmeli.

Sitenin arayüzü changesession.php ve gettext.php üzerinden vekil istek
yapıyor ama buna gerek yok, statik dosya yolu çalışıyor.

## Eklenecek tefsirler

Sitenin açılır listesindeki kitap numarası ile dosya yolundaki numara
aynı değil. Aşağıdaki numaralar dosya yolunda kullanılacak olanlar,
her biri doğrudan çekilerek doğrulandı.

| no | eser | müellif | itikad | amel |
|----|------|---------|--------|------|
| 15 | Tefsîru'l-Kur'âni'l-Azîm (Türkçe) | İbn Kesir | Eseri | Şafii |
| 16 | Fî Zılâli'l-Kur'ân (Türkçe) | Seyyid Kutub | müstakil | müstakil |
| 17 | Tefhîmu'l-Kur'ân (Türkçe) | Ebu'l-A'lâ el-Mevdûdî | müstakil | Hanefi |
| 18 | el-Keşşâf (Türkçe) | ez-Zemahşerî | Mu'tezilî | Hanefi |
| 14 | Besâiru'l-Kur'an | çağdaş | Ehl-i Sünnet | Hanefi |

Zemahşerî Mu'tezilî olduğu için mezhep alanında açıkça işaretlenmeli.
Uygulamada şu an Mu'tezilî çizgide hiç eser yok, dolayısıyla karşı görüş
okuması için de bir boşluğu dolduruyor.

Doğrulama örnekleri: 15/018/010 İbn Kesir Kehf 10 metnini,
16/002/255 Fizilal Ayetel Kürsi metnini (33 KB), 17/004/034 Tefhim
Nisa 34 metnini, 18/002/255 Keşşaf Ayetel Kürsi metnini döndürdü.

## Zaten kayıtlı olanlar

Sitedeki 1 ile 13 arası numaralar (Celâleyn, Beydâvî, Nesefî, Kurtubî,
Zâdü'l-Mesîr, Dürrü'l-Mensûr, Ebussuud, Râzî, Taberî, Rûhu'l-Beyân,
Elmalılı asıl ve sadeleştirilmiş) kaynak 001'de zaten var. İkinci kez
eklenmesine gerek yok. İstenirse kaynak 001 çöktüğünde yedek olarak
kullanılabilir.

Sitenin dosya yolundaki 09 numarası ölü: hangi sure ve ayet istenirse
istensin hep aynı 2225 baytlık sabit sayfayı döndürüyor. Kullanılmamalı.

## Bilinmesi gereken davranış

Bu beş tefsirin hiçbiri her ayeti tek tek açıklamıyor, ayet öbeklerini
birlikte ele alıyor. Metin öbeğin ilk ayetine yazılmış, öbeğin kalan
ayetleri neredeyse boş dosya döndürüyor (24 ile 200 bayt arası).

Örnek: 16/036/002 yalnız 48 bayt, içinde sadece ayet meali var,
tefsir yok.

Uygulamanın bu boş sayfalarla ne yapacağına karar verilmeli. Öneri:
belirli bir eşiğin altındaki içerik "bu ayet için müstakil açıklama yok"
sayılsın ve dışa aktarmada o tefsir başlığı hiç açılmasın; ya da bir
önceki dolu ayete bağlansın.

## Telif

Bu beş eserin Türkçe çevirileri telif altında. Kullanıcının tercihi,
metni kendi deposunda barındırmak yerine siteden çekmek; bu yüzden
kaynak olarak eklenmesi isteniyor.
