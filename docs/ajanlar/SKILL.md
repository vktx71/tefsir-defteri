---
name: tefsir-defteri
description: Tefsir Defteri uygulamasıyla Kur'an tefsirlerinden proje kurma, indirme, yönlendirme tarama ve EPUB, PDF ya da HTML e-kitap üretme. Kullanıcı tefsirlerden e-kitap, ayet derlemesi ya da tefsir karşılaştırması istediğinde kullan.
---

# Tefsir Defteri: ajan kılavuzu

Tefsir Defteri, tefsirleri çevrimiçi kaynaklardan indirip bir proje dosyasında
(`.tdp`) düzenleyen ve e-kitap olarak dışa aktaran masaüstü uygulamasıdır.
Ajan olarak komut satırını kullan; okuma paneli dışındaki her işlev oradadır.
Tam başvuru: `tefsir-defteri manual`.

## Komut adı

- Linux (kaynaktan kurulum): `tefsir-defteri`
- Linux (Flatpak): `flatpak run io.github.vktx71.TefsirDefteri` ardından alt
  komut. Flatpak içinde `/tmp` ve `/var/tmp` kum havuzuna özeldir; oraya yol verme.
- Windows: kurulum dizinindeki `tefsir-defteri-cli.exe`

Aşağıda kısaca `tefsir-defteri` yazılmıştır.

## Temel kavramlar

- **Ayet belirtimi**: sure grupları `;`, ayetler `,`, aralık `-`.
  `1` Fâtiha'nın tamamı, `2:255` tek ayet, `2:1-5,255`, `1;2:255;112`.
  Kabuk bozmasın diye tırnak içinde ver.
- **Tefsir kimliği**: `KAYNAK-SIRA`, örnek `001-006`. Kimliği tahmin etme;
  `tefsir-defteri tafsirs --json` ile öğren (`--language tr` gibi süzgeç var).
  `--tafsirs` boş bırakılırsa kullanıcının sabit listesi (`pin list`) kullanılır.
- **Proje**: `--project` dosya yolu, proje klasörü ya da son projelerdeki
  görünen ad olabilir. Klasör ve dosya adında Türkçe harfler düz harfe çevrilir.
- Liste veren komutlar `--json` alır; ayrıştırmak için onu kullan.

## İş akışı

```bash
tefsir-defteri tafsirs --json                       # 1. kimlikleri bul
tefsir-defteri new --name "Ayetel Kursi" --ayahs "2:255" \
    --tafsirs "001-006,001-007"                     # 2. oluştur ve indir
tefsir-defteri crossref --project "Ayetel Kursi" --json   # 3. yönlendirmeleri incele
tefsir-defteri crossref --project "Ayetel Kursi" --apply --only 3,7
tefsir-defteri export --project "Ayetel Kursi" --format epub  # 4. dışa aktar
```

Çıktı proje klasöründeki `exports/` altına, proje adıyla yazılır; başka yer
için `--output`.

## Proje düzenleme

`project info | set | add-ayahs | remove-ayahs | add-tafsirs |
remove-tafsirs | order | ignore | unignore | download | delete`, hepsi
`--project` ister. `order` projedeki tefsirlerin tamamını istenen sırayla
ister. `ignore --tafsir ID --ayahs SPEC` ayeti yalnız o tefsirde gizler.
`delete` geri alınamaz; kullanıcı açıkça istemedikçe `--yes` verme.

## Yönlendirmeler (crossref)

Tefsirdeki "bkz. ayet" tarzı atıfları bulur. Kitap künyesi ve hadis numarası
ayet atfından otomatik olarak güvenle ayrılamaz: `--json` çıktısında
`context` alanını oku, `suspicious` işaretli kayıtları kullanıcıya sor ya da
ekleme. Seçtiklerini `--apply --only` ile ekle; betikte sıra numarası yerine
kararlı `id` alanını kullan.
Yanlış eşleşmeyi `--ignore <ref_id>` ile yok say (arayüzle ortak, projeye
kaydedilir); `--unignore <ref_id>` geri alır. Yok sayılanlar varsayılan
olarak listelenmez; `--include-ignored` ile `ignored: true` alanıyla görünür.

## Dışa aktarma seçenekleri

`--format epub|pdf|html` zorunlu. `--no-toc`, `--no-cover`,
`--no-embed-font` (yalnız HTML), `--birlestirme` (ardışık ayetlerde aynı
metni birleştirme). PDF, sistemde Pango kütüphaneleri yoksa hata verir;
o zaman EPUB ya da HTML öner.

## İndirme sonuçlarını okuma

İndirme satırlarında `indi`, `yok` ve `HATA` görünür. `yok`: kaynakta o ayetin
tefsiri yok, yeniden denemek işe yaramaz. `HATA`: ağ ya da sunucu sorunu,
`project download` ile yeniden dene. Çıkış kodları: `0` başarı, `1` hata
(`HATA:` önekiyle standart hataya), `2` en az bir öge ağ hatasıyla indirilemedi.

## Kurallar

- Dinî metni kendin üretme ya da düzeltme; yalnız uygulamanın indirdiğini kullan.
- Uzun indirmeler (`cache --all` gibi) saatler sürebilir; başlatmadan önce sor.
- Önbelleği silen (`cache --clear`) ve projeyi silen komutlar için onay al.
- Kullanıcının dosya yollarını ve kişisel bilgilerini çıktıya ya da dış hizmetlere yazma.
