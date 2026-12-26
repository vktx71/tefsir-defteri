# EPUB'da yazı büyütme ve koyu mod hatası: düzeltme raporu

Tarih: 26 Aralık 2026. Dal: gelistirme. Commit atılmadı.

## Sorun

Kaynak sitelerin satır içi stilleri EPUB'a aynen geçiyordu. Mü'minûn 12-14 defterinin Tefsir Sitesi EPUB'unda 86 mutlak line-height (19pt), 73 mutlak font-size (10pt), 73 font-family (Verdana), 2 siyah yazı rengi vardı; islamilimleri.com EPUB'unda 60, 21, 21 ve 1. KOReader varsayılan ayarlarla büyük yazıda satırlar tamamen üst üste biniyordu, koyu mavi yazılar gece modunda okunmuyordu (kanıt: `tanitim-video-3/epub-kanit/once-koreader-38pt.png`).

## Çözüm

Yeni dosya `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/EpubBicimi.kt`. Yalnız `HtmlIsleyici.epubIcinTemizle` çağırır, onu da yalnız `EpubUretici` çağırır; HTML, PDF ve uygulama içi okuma (`goruntulemeIcinTemizle`) değişmedi.

- Satır yüksekliği: mutlak birimli değer (pt, px, cm, mm, in, pc, q) kalkar, varsayılan CSS'teki 1.6 geçer. Birimsiz ve em değeri 1 ile 3 arasında, yüzde değeri 100 ile 300 arasında kalır, dışındakiler kalkar. "font" kısaltması açılır: kalın, italik ve small-caps kalır, boyut ve satır yüksekliği aynı kurallardan geçer, aile atılır.
- Yazı boyutu: bölümün gövde boyutu, metnin en çok yazıldığı mutlak boyuttur. EpubUretici bunu bölünmeden önce bütün içerikten bulur, böylece buyukHtmliBol parçalarının hepsi aynı ölçüyü kullanır. Gövdeye yüzde 6'dan yakın değer kalkar; farklı olan gövdeye oranla em olur, 0.8 ile 1.8 arasında sınırlanır. Her öğenin gövdeye oranı ağaç boyunca taşınır ve em değeri üst öğeye göre yazılır; iç içe öğelerde oran çarpılıp büyümez (iç içe 2em, 2em sonuçta 1.8'de kalır). Anahtar sözcükler (small, x-large...), larger/smaller, rem ve `<font size>` (1-7 ve +n/-n) aynı mantıktan geçer.
- Yazı tipi: satır içi font-family ve `<font face>` kalkar; Arapça bölümler lang/dir öznitelikleriyle CSS'teki Amiri/Scheherazade yığınını alır.
- Boşluklar: margin, padding (ve kenar alt özellikleri) ile text-indent em'e çevrilir (gövde pt'ye bölünür). margin -0.5 ile 2em, padding 0 ile 2em, text-indent -2 ile 2em arasında sınırlanır; yüzdeler 10 ile sınırlanır. width, min-width, height, min-height, max-height mutlaksa kalkar (yüzde genişlik kalır), width/height öznitelikleri zaten düşüyordu. white-space: nowrap kalkar, pre yerine pre-wrap yazılır. Kenarlık px kalır.
- Renkler: adlı (148 CSS adı ve windowtext), #rgb, #rgba, #rrggbb, #rrggbbaa, rgb() ve rgba() ile eski "#"siz onaltılık çözülür. Siyaha ya da beyaza yakın nötr yazı rengi kalkar (okuyucunun rengi geçer). Öteki renkler HSL'de ton ve doygunluk korunup göreli parlaklık 0.18'e en yakın 8 bitlik renge çekilir; her sonuç beyaz ve siyah zeminde 4.5:1 denetiminden geçer, geçemezse #767676 kullanılır. Bilinmeyen renk değeri kalkar. Kenarlık renkleri de aynı çekmeden geçer. `<font color>` stile taşınır; `<font>` blok içeriyorsa div, içermiyorsa span olur.
- Zemin: background, background-color ve bgcolor her zaman kalkar. Yazıyla birlikte her temada okunurluğunu güvenle sağlamak mümkün olmadı (zeminli öğenin içindeki renkli alt öğeler de ara parlaklığa çekildiği için karşıtlık garanti edilemiyor); istekteki "emin olunamıyorsa kaldır" kuralı uygulandı. Sonuç: sarı vurgu gibi zemin vurguları EPUB'da görünmez.
- Varsayılan CSS: h2 alt çizgisi #ccc yerine #767676; başlık sayfasındaki açıklama yazısı #444 yerine #767676 (koyu modda kayboluyordu).
- Yapı: `<center>` ortalı div olur, p/div/h1-h6/td/th/tr üzerindeki align özniteliği text-align olur (önceden düşüyordu). Kalın, italik, liste ve tablo yapısı korunur.

Gerçek çıktıda kalan renkler ve karşıtlıkları (beyazda / siyahta): #dc00a5 (#FF33CC'den) 4.58 / 4.59, #6060ff (blue) 4.55 / 4.61, #ed0000 (red) 4.56 / 4.60, #d000d0 (fuchsia) 4.57 / 4.59, #767676 (gray) 4.54 / 4.62.

## Testler

- `HtmlIsleyiciTest`: yedi yeni test (mutlak satır yüksekliği ve font kısaltması; gövdeye göre em, sınırlar, iç içe çarpılmama, `<font size>`; boşluk, genişlik ve nowrap; renklerin beyaz ve siyah zeminde 4.5:1 hesapla doğrulanması ve tonun korunması; siyah yazı ve açık zeminin kalkması; yapı ve Arapça yazı tipinin korunması; bölmede ortak gövde boyutu). Var olan `epubTemizligi` testinde kırmızının artık ara parlaklığa çekilmesi ve align'ın text-align olması için iki beklenti güncellendi.
- `UreticiTest`: `epubBicimDuzeltmesiHtmlVePdfeDokunmaz`, aynı içeriğin HTML ve PDF HTML'inde line-height 19pt, font-size 10pt, Verdana, color: blue ve margin 7pt ile aynen kaldığını, EPUB temizliğinde kalktığını gösterir.
- `EpubUreticiTest` (masaüstü): bölünecek kadar uzun içerikten EPUB üretip her bölümün iyi biçimli XML olduğunu, mutlak boyut, font-family, siyah ve mavi kalmadığını, parçaların hepsinde 1.4em ve 0.7em bulunduğunu denetler.
- `:shared:masaustuTest` tamamı geçti (567 test; ilk koşuda yalnız benim iki yanlış test beklentim düştü, düzeltilip yeniden koşuldu). `:androidApp:assembleRelease` başarılı.
- epubcheck (sistemdeki sürüm): düzeltme öncesi ve sonrası dört EPUB'da da "No errors or warnings detected".

## Gerçek EPUB'lar

KMP komut satırı aracı (`kmp/cli`, uygulamayla aynı shared modülü) ile Mü'minûn 12-14 için iki proje indirildi: Tefsir Sitesi (Elmalılı Sadeleştirilmiş, Ed-Durru'l-Mensur, Razi) ve islamilimleri.com (Elmalılı Sadeleştirilmiş, Razi, Beydavi). Öncesi, HEAD'den geçici worktree'de derlenen eski araçla aynı projelerden üretildi. Dosyalar ve grep sonucu `tanitim-video-3/epub-kanit/` altında (`grep-denetimi.txt`, betik bölüm xhtml'lerinde sayar):

- Öncesi, Tefsir Sitesi: line-height 86, font-size 73, font-family 73, siyah 2. islamilimleri.com: 60, 21, 21, 1.
- Sonrası, ikisinde de: mutlak line-height 0, mutlak font-size 0, font-family 0, siyah 0, zemin rengi 0, mutlak width/height ve nowrap 0.

KOReader (varsayılan ayarlar, gece modu) 22, 28, 34, 38 puntoda satırlar binmiyor, mavi yazılar okunuyor; Librera koyu modda da okunuyor (`sonra-koreader-*.png`, `sonra-librera-koyu.png`).

## Bilinmesi gerekenler

- Zemin renkleri hep kalkıyor (yukarıda gerekçesi).
- Gövde boyutu metin çoğunluğundan bulunur. Bir bölümün metninin çoğu büyük puntolu Arapçaysa o boyut gövde sayılır ve Türkçe kısım küçük (en az 0.8em) görünebilir.
- Elmalılı metni kaynağında tablo içinde; tablo yapısı korunduğu için sol ve sağ kenarlık çizgileri EPUB'da görünmeye devam ediyor (renkleri ara griye çekildi).
- Gerçek EPUB'lar Android uygulamasının arayüzünden değil, aynı ortak kodu kullanan komut satırı aracından üretildi.

## Değişen dosyalar

- kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/EpubBicimi.kt (yeni)
- kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/HtmlIsleyici.kt
- kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/EpubUretici.kt
- kmp/shared/src/commonTest/kotlin/com/vktx71/tefsirdefteri/disaaktarma/HtmlIsleyiciTest.kt
- kmp/shared/src/commonTest/kotlin/com/vktx71/tefsirdefteri/disaaktarma/UreticiTest.kt
- kmp/shared/src/masaustuTest/kotlin/com/vktx71/tefsirdefteri/disaaktarma/EpubUreticiTest.kt
