# Tefsir Defteri - Komut Satırı Kılavuzu

Bu kılavuz `tefsir-defteri` komutunun tüm alt komutlarını açıklar.
Terminalden görüntülemek için: `tefsir-defteri manual`
(Windows kurulumunda komut adı `tefsir-defteri-cli.exe`, kurulum dizinindedir.)

CLI, GUI'nin okuma paneli dışındaki tüm işlevlerini sunar. Bir yapay
zeka ajanı bu komutlarla tam bir tefsir projesi oluşturup e-kitap
üretebilir. Liste veren komutların çoğu, ajanların kolay işlemesi için
`--json` bayrağını destekler.

---

## Ortak Kavramlar

### Ayet Belirtimi (SPEC)

Ayet kümesi tek bir metinle tarif edilir:

| Yazım | Anlamı |
|-------|--------|
| `1` | Fâtiha suresinin tamamı |
| `1:*` | Aynı (tamamı) |
| `2:255` | Bakara 255 |
| `2:1-5,255` | Bakara 1'den 5'e ve 255 |
| `1;2:255;112` | Fâtiha tamamı + Bakara 255 + İhlâs tamamı |

Kurallar: sure grupları noktalı virgül `;` ile, ayetler virgül `,` ile
ayrılır; aralık için tire `-` kullanılır. Kabuk yorumlamasın diye
belirtimi tırnak içine alın: `--ayahs "1;2:255"`

### Tefsir ID'leri

Tefsirler `KAYNAK-SIRA` biçiminde ID taşır. Türkçe örnekler:
`001-001` (Beydâvî), `001-002` (Celâleyn), `001-006` (Fahreddin Râzî),
`001-011` (Taberî).
Yalnız Türkçe tefsirleri görmek için: `tefsir-defteri tafsirs --language tr`. Tam listeyi `tefsir-defteri tafsirs` verir.
Sitede dile göre bölümlü katalog: <https://vktx71.github.io/tefsir-defteri/tefsirler.html>
Tefsir isteyen komutlarda `--tafsirs` boş bırakılırsa **sabit tefsir
listesi** kullanılır (bkz. `pin`).

### Windows kabuğu

Windows kurulumu komutu PATH'e eklemez. Örneklerdeki `tefsir-defteri`
yerine tam yolu yazın. Satır sonundaki `\` Linux kabuğuna özgüdür;
Windows'ta komutu tek satıra yazın ya da satırı cmd'de `^`,
PowerShell'de ters tırnakla (`` ` ``) bölün.

Komut isteminde (cmd):

```bat
set TD="%LOCALAPPDATA%\Programs\Tefsir Defteri\tefsir-defteri-cli.exe"
%TD% tafsirs --language tr
%TD% new --name "Ayetel Kursi" --ayahs "2:255" --tafsirs "001-001,001-006"
```

PowerShell'de (yol boşluk içerdiğinden başına `&` konur):

```powershell
$td = "$env:LOCALAPPDATA\Programs\Tefsir Defteri\tefsir-defteri-cli.exe"
& $td tafsirs --language tr
& $td new --name "Ayetel Kursi" --ayahs "2:255" --tafsirs "001-001,001-006"
```

Ayet belirtimini ve tefsir listesini her iki kabukta da çift tırnakla
verin; PowerShell virgülü tırnaksız bırakılınca diziye çevirir.

### Varsayılan Proje Dizini

Projeler `~/Belgeler/Tefsir Defteri Projeleri/` altına oluşturulur.
`new` komutundaki `--path` ile başka bir dizin verilebilir. Flatpak kurulumunda
`/tmp` ve `/var/tmp` kum havuzuna özeldir; oraya verilen yol reddedilir.

### Proje Dosyası

Komutlar `--project` ile `.tdp` dosyasını ister. Kolaylık: proje
dizininin yolu verilirse içindeki tek `.tdp` otomatik bulunur. Yol
yoksa verilen ad (ya da yolun son parçası) son projeler listesinde
aranır: `--project "Fâtiha Çalışması"` görünen adla da çalışır.

Klasör ve dosya adında Türkçe ve şapkalı harfler düz harfe çevrilir:
"Fâtiha Çalışması" projesi `Fatiha Calismasi/Fatiha Calismasi.tdp` olur.

---

## Komutlar

### new — Yeni Proje Oluştur

```bash
tefsir-defteri new --name "Fatiha Çalışması" --ayahs "1" \
    --tafsirs "001-001,001-006" --description "Fâtiha tefsirleri"
```

| Parametre | Açıklama |
|-----------|----------|
| `--name` | Proje adı (zorunlu) |
| `--ayahs SPEC` | Ayet belirtimi |
| `--tafsirs` | Tefsir ID'leri (boşsa sabit liste) |
| `--description` | Proje açıklaması |
| `--path` | Proje dizini (varsayılan: Belgeler klasörü) |
| `--grouping tefsir\|ayet` | Gruplama modu (varsayılan: tefsir) |
| `--cover auto\|yok\|DOSYA` | Kapak ayarı (varsayılan: auto) |
| `--no-download` | Oluşturduktan sonra indirme yapma |

Gruplama modu çıktı sıralamasını belirler: `tefsir` modunda
Tefsir > Sure > Ayet, `ayet` modunda Sure > Ayet > Tefsir.

Kapak `auto` iken proje adı ve açıklamasından otomatik kapak resmi
üretilir. Dosya yolu verilirse o resim özel kapak olarak kopyalanır.
`yok` seçilirse kapak kullanılmaz. Özel kapak PNG ya da JPEG olmalı ve
20 MB'ı geçmemelidir. Önerilen ölçü dikey 2:3 oranıdır (örneğin
1067×1600 piksel); e-kitaba gömülürken yüksekliği 1600 pikseli aşan
resim oranı korunarak küçültülür. Var olan projenin kapağını değiştirmek
için: `project set --project Proje.tdp --cover yeni-kapak.png`
(otomatiğe dönmek için `--cover auto`, kaldırmak için `--cover yok`).

Eski tek sure biçimi de çalışır:
`new --name X --surah 1 --ayahs "1-7" --tafsirs ...`

Oluşturulan proje son projeler listesine eklenir; GUI karşılama
ekranında da görünür.

### recent — Son Projeler

```bash
tefsir-defteri recent
tefsir-defteri recent --json
```

GUI ile ortak son projeler listesini gösterir. Her satırda proje adı,
`.tdp` dosya yolu ve son açılış tarihi bulunur. Diskte artık olmayan
projeler listelenmez.

### sources — Kaynak Listesi

```bash
tefsir-defteri sources
tefsir-defteri sources --json
```

Tüm tefsir kaynaklarını (site), dillerini ve aktiflik durumunu listeler.

### kaynak — Yerel Kaynaklar

```bash
tefsir-defteri kaynak listele
tefsir-defteri kaynak listele --json
tefsir-defteri kaynak ekle --yerel /yol/tefsir-deposu
tefsir-defteri kaynak sil 100
```

Kendi diskinizdeki tefsir deposunu kaynak olarak ekler. Depo, kaynak 001
ile aynı düzende ayet ayet HTML dosyası tutar ve kökünde bir künye dosyası
bulunur:

```
tefsir-deposu/tefsir-kunye.json
tefsir-deposu/safvetut-tefasir/002/255.htm
```

Künye örneği:

```json
{
  "kaynak_adi": "Yerel Kitaplık",
  "kodlama": "utf-8",
  "capraz_atif": "bkz:",
  "tefsirler": [
    {"dizin": "safvetut-tefasir", "ad": "Safvetü't-tefâsîr",
     "yazar": "Muhammed Ali es-Sâbûnî", "itikad": "Eş'ari",
     "amel": "Şafii", "dil": "tr", "tam": true}
  ]
}
```

`dizin` ve `ad` zorunludur; `dosya_kalibi` ile varsayılan
`{tefsir_dizin}/{sure_no:03d}/{ayet_no:03d}.htm` düzeni değiştirilebilir.
Depoya yeni klasör koyup künyeye satır eklemek yeter, uygulama sonraki
açılışta görür. Kaynak kimlikleri 100'den başlar; tefsirler `100-001`
biçiminde listelenir ve diğer komutlarda aynen kullanılır.

Yerel kaynakta indirme ve önbellek yoktur: dosya her seferinde doğrudan
depodan okunur, depo güncellenince değişiklik hemen görünür. Dosyası
olmayan ayet hata değil "kaynakta yok" sayılır. `kaynak sil` yalnız kaydı
siler, depodaki dosyalara dokunmaz. Depo taşınmış ya da silinmişse uygulama
çökmez, kaynağı devre dışı bırakıp uyarır. Depodaki HTML dışa aktarmada
temizlenir (betik ve gömülü içerik çıkarılır).

### tafsirs — Tefsir Listesi

```bash
tefsir-defteri tafsirs
tefsir-defteri tafsirs --source 001
tefsir-defteri tafsirs --pinned
tefsir-defteri tafsirs --language ur
tefsir-defteri tafsirs --json
```

Tüm tefsirleri ID, ad, mezhep bilgisi, yazar ve kaynakla listeler.
`--source` tek kaynağa filtreler, `--pinned` yalnızca sabitleri gösterir,
`--language` tek dile filtreler (tr, ar, en, ur, bn, ru, ku).
Devre dışı kaynakların tefsirleri listelenmez.

### surahs — Sure Listesi

```bash
tefsir-defteri surahs [--json]
```

114 sureyi numara, ad, ayet sayısı ve nüzul yeri ile listeler.

### pin — Sabit Tefsir Listesi

```bash
tefsir-defteri pin list [--json]
tefsir-defteri pin add "001-001,001-006"
tefsir-defteri pin remove "001-006"
```

Sabit liste, sık kullanılan tefsirlerin kısa yoludur. `--tafsirs`
parametresi boş bırakılan her komut bu listeyi kullanır. Liste GUI'deki
sabitleme (pin) özelliği ile ortaktır.

### project — Proje İşlemleri

Tüm alt komutlar `--project TDP_YOLU` ister.

```bash
tefsir-defteri project info --project Proje.tdp [--json]
tefsir-defteri project set --project Proje.tdp --name "Yeni Ad" \
    --description "..." --grouping ayet --cover auto
tefsir-defteri project add-ayahs --project Proje.tdp --ayahs "2:1-10"
tefsir-defteri project remove-ayahs --project Proje.tdp --ayahs "2:5"
tefsir-defteri project add-tafsirs --project Proje.tdp --tafsirs "001-011"
tefsir-defteri project remove-tafsirs --project Proje.tdp --tafsirs "001-011"
tefsir-defteri project order --project Proje.tdp \
    --tafsirs "001-006,001-001,001-011"
tefsir-defteri project ignore --project Proje.tdp \
    --tafsir 001-001 --ayahs "2:5-7"
tefsir-defteri project unignore --project Proje.tdp \
    --tafsir 001-001 --ayahs "2:5"
tefsir-defteri project download --project Proje.tdp
tefsir-defteri project delete --project Proje.tdp [--yes]
```

- **info**: Ad, açıklama, gruplama, kapak, ayetler, tefsirler ve
  listeleme dışı kayıtlar.
- **set**: Proje ayarlarını değiştirir. Ad/açıklama değişince kapağı
  yenilemek için `--cover auto` da ekleyin.
- **add-ayahs / add-tafsirs**: Ekler, projeyi kaydeder ve eksik içerikleri
  hemen indirir (`--no-download` ile indirme ertelenebilir; sonra
  `project download` ile indirilir).

  | Alt komut | Parametre | Açıklama |
  |---|---|---|
  | `add-ayahs` | `--project` | Zorunlu, `.tdp` yolu, proje dizini ya da proje adı |
  | `add-ayahs` | `--ayahs SPEC` | Zorunlu, ayet belirtimi (bkz. Ayet Belirtimi) |
  | `add-ayahs` | `--no-download` | İçeriği indirme |
  | `add-tafsirs` | `--project` | Zorunlu |
  | `add-tafsirs` | `--tafsirs LISTE` | Virgüllü tefsir ID listesi; verilmezse sabit liste |
  | `add-tafsirs` | `--no-download` | İçeriği indirme |

  ```bash
  tefsir-defteri project add-ayahs --project "Fâtiha Çalışması" \
      --ayahs "2:1-5;112"
  # 9 ayet eklendi.   (Bakara 1-5 ve İhlâs'ın 4 ayeti)
  tefsir-defteri project add-tafsirs --project "Fâtiha Çalışması" \
      --tafsirs "001-002,003-001" --no-download
  # Eklendi: 001-002, 003-001
  ```
- **remove-ayahs**: Ayeti ve ona ait listeleme dışı kayıtları temizler.
- **order**: Tefsirlerin çıktı sıralamasını belirler; projedeki
  tefsirlerin tamamı, istenen sırayla verilmelidir.
- **ignore / unignore**: Belirli ayetleri yalnızca belirli bir tefsir
  için çıktıdan gizler veya geri alır.
- **download**: Projedeki tüm eksik ayet tefsirlerini indirir.
  İndirme kaynak bazında paraleldir: her kaynak kendi kuyruğunu kendi
  bekleme süresiyle işler, farklı kaynaklar birbirini beklemez. GUI ile
  aynı ayarlar ve önbellek dizini kullanılır.
- **delete**: Projeyi (`.tdp` dosyasının bulunduğu dizinle birlikte)
  kalıcı olarak siler ve son projeler listesinden kaldırır. Onay
  sorar; `--yes` verilirse sormadan siler.

### crossref — Çapraz Referans Tarama

```bash
tefsir-defteri crossref --project Proje.tdp
tefsir-defteri crossref --project Proje.tdp --json
tefsir-defteri crossref --project Proje.tdp --apply
tefsir-defteri crossref --project Proje.tdp --apply --only 3,7,12
tefsir-defteri crossref --project Proje.tdp --include-ignored
tefsir-defteri crossref --project Proje.tdp --ignore "001-001/4:28->2#1"
tefsir-defteri crossref --project Proje.tdp --unignore "001-001/4:28->2#1"
```

Tefsir metinlerindeki "bkz. ayet N" tarzı yönlendirmeleri tarar.
`--apply` ile projede olmayan referans ayetleri eklenir; eklenen ayet
yalnızca referans veren tefsirlerde listelenir (diğer tefsirler için
otomatik listeleme dışı bırakılır) ve içerikleri indirilir
(`--no-download` ile ertelenebilir).

| Parametre | Açıklama |
|---|---|
| `--json` | Atıfları makine okunur biçimde yazar; başka hiçbir satır basılmaz |
| `--apply` | Eksik referans ayetlerini projeye ekler |
| `--only LISTE` | Yalnızca seçilen atıfları ekler |
| `--no-download` | Eklenen ayetlerin içeriğini indirmez |
| `--include-ignored` | Yok sayılmış atıfları da listeler |
| `--ignore REF_ID` | Atfı yok sayar ve projeye kaydeder; tekrarlanabilir |
| `--unignore REF_ID` | Yok saymayı geri alır; tekrarlanabilir |

#### Elle seçerek ekleme

Kitap künyesi, hadis numarası ve ayet atfı birbirinden otomatik olarak
güvenilir biçimde ayrılamaz; son kararı kullanıcı verir. Arayüzde atfın
geçtiği yer gösterilip atıflar tek tek eklenir, komut satırında aynısı
şöyle yapılır.

Önce atıflar bağlamıyla birlikte listelenir:

```bash
tefsir-defteri crossref --project Proje.tdp --json
```

Her kayıtta şu alanlar bulunur:

- `no`: listedeki sıra numarası, `--only` bu numarayı kabul eder
- `id` (ve aynı değerle `ref_id`): kararlı kimlik, örnek `001-001/4:28->2#1`; listeye başka atıflar
  girse de değişmez, betiklerde bunu kullanmak daha güvenlidir
- `context`: atfın iki yanından birkaç yüz karakterlik bağlam, karar
  bunun okunmasıyla verilir
- `snippet`: kısa eşleşme parçası
- `suspicious` ve `suspicion_reason`: sezgisel eleme atfı kitap künyesine
  benzetmişse doğru olur; atıf listeden düşürülmez, yalnızca işaretlenir
- `in_project`: hedef ayet projede var mı
- `ignored`: atıf yok sayılmış mı (yalnız `--include-ignored` ile doğru
  olabilir)

Örnek çıktı (tek kayıt, bağlam kısaltıldı):

```json
[
  {
    "no": 1,
    "id": "001-001/2:10->15#1",
    "ref_id": "001-001/2:10->15#1",
    "ignored": false,
    "tafsir_id": "001-001",
    "tafsir_name": "Beydavi Tefsiri",
    "surah": 2,
    "ayah": 10,
    "ref_ayah": 15,
    "in_project": false,
    "suspicious": false,
    "suspicion_reason": "",
    "suspicion_note": "",
    "snippet": "... (bkz: ayet 15) ...",
    "context": "..."
  }
]
```

Atıfta sure adı aranmaz; `ref_ayah` her zaman `surah` alanındaki
sureye bağlanır. "Bkz. Buhârî, hadis 15" gibi ayet olmayan sayılar da
eşleşebilir ve her zaman şüpheli işaretlenmez; `context` okunarak
elenmelidir.

Yok sayma kararları arayüzle ortaktır: arayüzde "Yok Say" denen atıf
komut satırında da varsayılan olarak listelenmez, `--apply` ile de
eklenmez; gizlenenlerin sayısı listenin başında yazar (`--json` hariç).
Görmek için `--include-ignored` verin. Komut satırından yok saymak ya da
geri almak için atfın kimliğini verin; bu işlem tarama yapmaz, yalnız
projeyi kaydeder (`--json` ile `[{"ref_id": ..., "ignored": true}]`
basar):

```bash
tefsir-defteri crossref --project Proje.tdp --ignore "001-001/4:28->2#1"
tefsir-defteri crossref --project Proje.tdp --unignore "001-001/4:28->2#1"
```

Tarama, arayüzdeki gibi projede kayıtlı arama kelimelerini de kullanır.

Sonra yalnız seçilenler eklenir. Numara, aralık ve kimlik karışık verilebilir:

```bash
tefsir-defteri crossref --project Proje.tdp --apply --only 3,7,12
tefsir-defteri crossref --project Proje.tdp --apply --only 3-7,12
tefsir-defteri crossref --project Proje.tdp --apply \
    --only "001-001/4:28->2#1"
```

`--only` verilmezse şüpheli işaretli atıflar eklenmez; silinmezler de,
listede kalır ve numaralarıyla tek tek eklenebilirler. Tanınmayan bir
numara ya da kimlik verilirse komut hata vererek durur.

Şüphe sebepleri: `dipnot` (köşeli çift parantez içinde geçiyor),
`kitap_adi` (sayıdan önce tırnak içinde kitap adı var), `cilt_sayfa`
(sayıdan sonra cilt bölü sayfa ayracı var).

### cover — Kapak Yönetimi

```bash
tefsir-defteri cover --project Proje.tdp              # otomatik kapağı yenile
tefsir-defteri cover --project Proje.tdp --image k.png # özel kapak yükle
```

### export — Dışa Aktarma

```bash
tefsir-defteri export --project Proje.tdp --format epub
tefsir-defteri export --project Proje.tdp --format pdf --no-toc
tefsir-defteri export --project Proje.tdp --format html \
    --output ~/cikti/tefsir.html
```

| Parametre | Açıklama |
|-----------|----------|
| `--format epub\|pdf\|html` | Çıktı biçimi (zorunlu) |
| `--output` | Çıktı yolu (varsayılan: proje exports dizini) |
| `--no-toc` | İçindekiler bölümü ekleme. EPUB'da gezinme belgesi biçim gereği korunur, yalnızca okuma sırasına konmaz |
| `--no-cover` | Kapak ekleme |
| `--no-embed-font` | Yalnız HTML: Amiri yazı tipini dosyaya gömme. Dosya yaklaşık 1,2 MB küçülür; Arapça metin okuyucunun bilgisayarındaki yazı tipiyle gösterilir. Verilmezse projenin ayarı geçerlidir (varsayılan: göm) |
| `--pdf-tema acik\|koyu\|ikisi` | Yalnız PDF: tema. `koyu` koyu gri zeminli dosyayı adına `-koyu` ekleyerek yazar; `ikisi` açık ve koyu iki ayrı dosya üretir. Verilmezse uygulama ayarlarındaki varsayılan geçerlidir (ilk kurulumda açık) |
| `--birlestirme` | Ardışık ayetlerde birebir aynı tefsir metnini birleştirme; her ayet ayrı bölüm olsun |

Klasik tefsirler ayetleri gruplayarak yorumlar ve kaynak aynı metni
gruptaki her ayet için verir. Varsayılan olarak ardışık ayetlerin özdeş
tefsir metni tek bölümde toplanır, başlık aralığı gösterir:
`Al-i İmran - Ayet 38-40 - Tefsirul-Kur'anil-Azim (İbn Kesir)`. Bu
birleştirme yalnızca tefsir bazlı gruplamada etkilidir; ayet bazlı
gruplamada tefsirler ayet ayet sıralandığı için ardışık tekrar oluşmaz.

### cache — Önbellek İşlemleri

```bash
tefsir-defteri cache --info
tefsir-defteri cache --clear
tefsir-defteri cache --tafsirs "001-001" --surahs "1-10"
tefsir-defteri cache --all
tefsir-defteri cache --temizle-hatali
tefsir-defteri cache --hiza-denetle --tafsirs "006-018"
```

İndirilen içerikler önbellekte tutulur; aynı ayet ikinci kez
indirilmez. `--all` tüm tefsirlerin tüm ayetlerini indirir (uzun sürer).

`--temizle-hatali`, Altafsir'den tefsiri olmayan ayet için sitenin tüm
sayfası olarak kaydedilmiş eski kayıtları "kaynakta yok" işaretçisine
çevirir. Sitenin "tefsir yok" cümlesini taşıyan kayıtlar okunurken de
kendiliğinden düzeltilir; yalnız boyutu şüpheli olan kayıtlar okunurken
silinmez, onları bu komut düzeltir.

`--hiza-denetle`, önbellekteki quran.com (006) kayıtlarını yeniden
sorgular. Bazı quran.com tefsirlerinde ayet grupları bir ayet kayıktır
(örneğin Rusça Sa'di'de 112:1 için Tebbet suresinin tefsiri döner).
Uygulama yeni indirmelerde bunu denetler; bu komut denetimden önce
inmiş kayıtları düzeltir. Doğru metin bulunursa yazılır, bulunamazsa
yanlış metin silinir ve ayet "kaynakta hizasız" hatasıyla gösterilir.
`--tafsirs` verilmezse bütün quran.com kayıtları denetlenir; her kayıt
bir istek olduğundan uzun sürebilir.

`--clear` yalnız uygulamanın indirdiği tefsir dosyalarını siler; önbellek
dizinine elle konmuş başka dosyalara dokunmaz.

#### İndirme çıktısı

İndirme yapan her komut (cache, new, download, add-ayahs, add-tafsirs)
her ayet tefsirinin sonucunu ayrı bir satırda terminale basar:

```
  [12/240] indi : Fahreddin Razi - Sure 2, Ayet 5
  [13/240] yok  : Fahreddin Razi - Sure 2, Ayet 6 - Kaynakta bu ayetin tefsiri yok
  [14/240] HATA : Fahreddin Razi - Sure 2, Ayet 7 - Sunucu 503 yanıtı verdi
```

`yok` ile `HATA` farklı şeylerdir. `yok`, kaynağın o ayet için tefsiri
olmadığı anlamına gelir; komutu tekrar çalıştırmak sonucu değiştirmez ve
o ayet belgede boş görünür. `HATA` ise ağ, sunucu ya da ayıklama
kaynaklıdır; yeniden denemek çoğu zaman işe yarar.

Koşu bitince bulunamayanlar ve hatalar ayrı başlıklar altında yeniden
listelenir. Çıktıyı saklamak isterseniz dosyaya yönlendirin:

```bash
tefsir-defteri cache --tafsirs "001-001" --surahs "1-10" > indirme.log
```

Önbellek varsayılan olarak `~/Belgeler/Tefsir Defteri Kaynaklar`
altındadır. Sistem temizlik araçlarının sildiği `~/.cache` yerine burası
seçilmiştir; indirilen içerik saatler süren bir emek olduğu için silinmesi
istenmez. Başka bir konum kullanmak isterseniz ayar dosyasındaki
`cache_dir` değerini değiştirin.

### manual — Bu Kılavuz

```bash
tefsir-defteri manual
```

---

## Örnek: Ajan İş Akışı

Bir yapay zeka ajanının Telegram üzerinden gelen "Bakara 255'in Râzî ve
Kurtubî tefsirlerinden bir e-kitap yap" talebini işlemesi:

```bash
# 1. Tefsir ID'lerini öğren
tefsir-defteri tafsirs --json

# 2. Projeyi oluştur (indirme otomatik yapılır)
tefsir-defteri new --name "Ayetel Kursi" --ayahs "2:255" \
    --tafsirs "001-006,001-007" --description "Âyete'l-Kürsî tefsirleri"

# 3. Çapraz referansları kontrol et ve ekle
tefsir-defteri crossref \
    --project ~/Belgeler/"Tefsir Defteri Projeleri"/"Ayetel Kursi" --apply

# 4. E-kitabı üret
tefsir-defteri export \
    --project ~/Belgeler/"Tefsir Defteri Projeleri"/"Ayetel Kursi" \
    --format epub
```

Çıktı: proje dizinindeki `exports/Ayetel Kursi.epub`

## Çıkış Kodları

- `0`: Başarılı
- `1`: Hata (mesaj standart hata çıkışına `HATA:` önekiyle yazılır)
- `2`: `cache` komutunda en az bir öge ağ ya da sunucu hatası yüzünden
  indirilemedi. Kaynakta tefsiri olmayan ayet (`yok`) hata sayılmaz.
