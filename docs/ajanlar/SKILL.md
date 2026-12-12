---
name: tefsir-defteri
description: Tefsir Defteri komut satırıyla Kur'an tefsirlerinden defter kurma, indirme, yönlendirme tarama ve EPUB, PDF ya da HTML e-kitap üretme. Kullanıcı tefsirlerden e-kitap, ayet derlemesi ya da tefsir karşılaştırması istediğinde kullan.
---

# Tefsir Defteri: ajan kılavuzu

Tefsir Defteri tefsirleri çevrimiçi kaynaklardan indirip bir defter dosyasında
(`.tdp`) düzenler ve e-kitap olarak dışa aktarır. Ajan olarak komut satırını
kullan. Tam başvuru: `tefsir-defteri manual` ya da
<https://vktx71.github.io/tefsir-defteri/tr/komut-satiri.html>.

## Komut adı

- Linux (Flatpak): `flatpak run io.github.vktx71.TefsirDefteri --cli <komut>`.
  Flatpak içinde `/tmp` ve `/var/tmp` kum havuzuna özeldir; oraya yol verme.
- Linux (deb): `/opt/tefsir-defteri/lib/app/resources/tefsir-defteri-cli`
- Windows: kurulum klasöründeki `tefsir-defteri-cli.bat`
  (`%LOCALAPPDATA%\Programs\Tefsir Defteri\`)

Aşağıda kısaca `tefsir-defteri` yazılmıştır.

## İş akışı

    tefsir-defteri tafsirs --language tr --json
    tefsir-defteri new --name "Ayetel Kursi" --ayahs "2:255" --tafsirs "001-006,001-007"
    tefsir-defteri crossref --project "Ayetel Kursi" --json
    tefsir-defteri crossref --project "Ayetel Kursi" --apply
    tefsir-defteri crossref --project "Ayetel Kursi" --ignore-redirect-only
    tefsir-defteri export --project "Ayetel Kursi" --format epub

Çıktı defter klasöründeki `exports/` altına yazılır.

## Kurallar

- Ayet belirtimini, tefsir listesini ve boşluklu adları çift tırnakla ver.
- `--ayahs`: `2:255`, `Bakara 255`, `2:1-5,255`, `1; 2:255; 112`.
- `--project`: `.tdp` yolu, defter klasörü ya da varsayılan klasördeki defter adı.
- `--json` verilen komutlar yalnız JSON yazar; uyarılar standart hataya gider.
- Çıkış kodları: `0` başarılı, `1` hata (`HATA:` önekli), `2` kullanım hatası
  ya da indirilemeyen öge kaldı, `130` Ctrl+C.
- İndirme satırlarında `yok` kaynakta tefsir olmadığını söyler, yeniden
  denemek değiştirmez; `HATA` yeniden denenebilir.
