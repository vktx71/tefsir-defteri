# crossref kitap atıflarını ayet atfı sanıyor

Tarih: 25 Eylül 2026, sürüm 0.12.0.

`crossref --project "Nisa 28.tdp"` Vahidi'nin et-Tefsiru'l-Basit'indeki
dipnotlarda geçen kitap atıflarını ayet referansı sayıyor:

    et-Tefsiru'l-Basit (Vahidi): Sure 4 Ayet 28 → Ayet 2 [EKSİK]
      "...انظر "الدر المنثور" 2/ 257..."
      "...[[انظر "معاني الزجاج" 2/ 44، "الكشف والبيان" 4/ 41 ب..."

"انظر" + kitap adı + cilt/sayfa kalıbı ayet atfı değildir. Beklenen: köşeli
çift parantez [[...]] içindeki dipnotlar ve tırnaklı kitap adından sonra gelen
"cilt/ sayfa" kalıpları taranmasın; yalnız gerçek Kur'an ayeti atıfları
(ayet no, sure adı + ayet, "الآية" vb.) listelensin.

## Ek (kullanıcı, 25 Eylül 2026): asıl ihtiyaç seçerek ekleme

Kitap atfı, hadis numarası ya da cilt/sayfa ile ayet atfını otomatik ayırmak
güvenilir değil; son karar elle verilir. GUI'de atfın geçtiği yeri gösteren
alan bu yüzden var: kullanıcı bağlama bakıp ayet atfı olanları tek tek ekliyor.
CLI de aynısını yapabilmeli:

- `crossref --project X --json` her atfa kararlı bir numara/kimlik versin,
  bağlam metni yeterince uzun olsun (atfın iki yanından birkaç yüz karakter).
- `crossref --project X --apply --only 3,7,12` yalnız seçilen atıfları eklesin;
  eklenen ayet GUI'deki gibi yalnız referans veren tefsirde listelensin.
- Sezgisel eleme yapılacaksa atıfları silmesin, yalnız "şüpheli" diye işaretlesin.
