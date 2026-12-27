# Yersiz "eksik bölüm" uyarısı düzeltmesi

## Sorun
Yönlendirme listesinde "Ayeti ekle" hedef ayeti deftere ekleyip atfı veren dışındaki tefsirlerde yok sayıyor. Eksik sayımı ve eksik indirme ise `indirmeListesi(d.ayetler, d.tefsirler)` ile bütün (tefsir, ayet) çiftlerini sayıyordu. Sonuç: "12 bölümden 2 tanesi henüz indirilmedi" uyarısı ve gereksiz indirme. Kitap çıktısı (`IcerikDuzenleyici`, `yokSayildiMi` ile atlar) bu bölümleri zaten basmıyordu.

## Değişiklik
- `kaynak/TefsirKaynaklari.kt`: `indirmeListesi` atlama işlevi alıyor (öntanımı hiçbir şeyi atlamaz, eski çağrılar aynı sonucu verir). Yeni aşırı yükleme `indirmeListesi(defter, ayetler = defter.ayetler, tefsirler = defter.tefsirler)` yok sayılan çiftleri listeye almıyor. Böylece sayım kitap çıktısıyla aynı kuralı kullanıyor.
- `ui/defter/DefterModeli.kt`: `indirmeSayilari`, `eksikleriIndir`, `otomatikIndir` defterli sürümü kullanıyor. `yenidenIndir` tek bölüm (1 ayet × 1 tefsir) için yok sayılanı da indiriyor, birden çok bölüm için yok sayılanları atlıyor.
- `DefterEkrani.kt`, `MasaustuDefterEkrani.kt` (eksik denetimi) ve `DefterBilgiSekmesi.kt` ("kaç ayet cihazda" sayısı): yeniden sayım anahtarlarına `defter.yokSayilanlar` eklendi. Yok sayma değişince sayım tazeleniyor; yok sayma kaldırılınca bölüm yeniden eksik görünüyor.
- `cli/Komutlar.kt`: `indir` isteğe bağlı `defter` parametresi aldı. Proje komutları defteri geçiriyor.

## Çağıranlar ve karar
| Çağıran | Karar | Gerekçe |
|---|---|---|
| `indirmeSayilari` (eksik uyarısı, ağaçtaki "indirilmedi", Defter sekmesindeki "X ayetten Y tanesi cihazda") | yok sayılan atlanır | kitap bu bölümleri basmıyor, eksik sayılmamalı |
| `eksikleriIndir` (şerit, Defter sekmesi, Dışa Aktar, dışa aktarma öncesi "önce indir") | atlanır | gereksiz indirme olmasın |
| `otomatikIndir` (defter açılışı, ilk oluşturma/sihirbaz, ayet ya da tefsir ekleme, yönlendirme ekleme) | atlanır | aynı gerekçe; yönlendirmede verilen tefsir yok sayılmadığı için iner |
| `tumunuYenidenIndir` (Defter sekmesi, masaüstü Araçlar) | atlanır | "defterdeki bölümler" kitaba girenlerdir |
| Ağaçtan `YenidenIndir`, birden çok bölüm (sure, tefsir düğümü) | atlanır | toplu istek; ağaç da yok sayılanları öntanımlı olarak gizliyor |
| Ağaçtan `YenidenIndir`, tek satır | atlanmaz | kullanıcı bilerek istiyor |
| `bolumuIndir` (okuma panelindeki "İndir") | atlanmaz | tek bölüm, açıkça istenmiş |
| `anahtar(s)` | atlanmaz | yalnız önbellek anahtarı hesaplıyor, indirme değil |
| CLI `project create/add-ayahs/add-tafsirs/download`, `refs` ekleme | atlanır (defter geçiriliyor) | proje indirmesi kitaba girecek bölümleri getirmeli |
| CLI `cache` | değişmedi | defter yok, sure ve tefsir listesi |
| Hızlı Belge (`hizliBelgeUret`) | değişmedi | geçici defterde yok sayma yok, sonuç aynı |
| Toplu İndirme (`TopluIndirmeModeli`) | değişmedi | defterden bağımsız önbellek doldurma |
| Android indirme servisi | ayrı çağrısı yok | `DefterModeli` / `uretimBaslat` üzerinden aynı yolları kullanıyor |

## Testler
- Yeni `shared/src/masaustuTest/.../kaynak/YokSayilanIndirmeTest.kt`: atıfla eklenen ayet, bütün sure yok sayma, yok saymayı kaldırma, yok sayma yokken aynı sonuç. Önce kırmızı doğrulandı: süzgeç geçici olarak kapatılınca 4 testin 3'ü düştü (7 yerine 9, 4 yerine 6, 5 yerine 6), "aynı sonuç" testi geçti.
- `:shared:masaustuTest` tamamı: 571 test, 0 hata. `:cli:test` geçti. `:androidApp:assembleRelease` başarılı (27.12 14:00).
- Gerçek uygulama (AVD tanitim-video-5, yeni APK, defter Mü'minûn 12-14 × Elmalılı (Sadeleştirilmiş), Razi, Ed-Durru'l-Mensur):
  - Razi 12 → 16 "Ayeti ekle": "İndirme tamamlandı: 1 bölüm hazır." Eksik uyarısı çıkmadı. Defter sekmesinde "10 ayetten 10 tanesi cihazda" görünüyor (eskiden 12'de 10 sayılıyordu).
  - Ağaçtan Elmalılı 16 için "yok saymayı geri al": "11 bölümden 1 tanesi henüz indirilmedi" ve "Eksikleri indir" çıktı. Basınca "11 bölüm hazır", "11 ayetten 11 tanesi cihazda".
  - Ekran görüntüleri `eksik-uyarisi-goruntuler/`: `is1-ayeti-ekle-sonrasi.png`, `is1-indirme-durumu.png`, `is1-geri-al-eksik.png`, `is1-geri-al-indi.png` (`is1-defter.png` ve `is1-disa-aktar.png` ara kareler, uyarısız).

## Bilinmesi gerekenler
- Yok sayma kaldırılınca bölüm kendiliğinden inmiyor; eksik sayılıp uyarıyla gösteriliyor ve "Eksikleri indir" ile iniyor. Ayet ya da tefsir eklemede olduğu gibi kendiliğinden indirme istenirse ayrıca eklenmeli.
- Masaüstü uygulamasında elle deneme yapılmadı; ortak model kodu ve testlerle kapsanıyor.
