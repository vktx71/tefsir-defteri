# Arapça, Türkçe ve İngilizce dışındaki diller

Durum: Tamamlandı, 23 Eylül 2026. Ayrıntı ai-box/project-live.md (23 Eylül 2026 kaydı).

Tarih: 15 Eylül 2026

## Gerekçe

Uygulamada şu an yalnız üç dil var: Türkçe, Arapça, İngilizce. Kullanıcı
diğer dillerdeki tefsirlerin de eklenebileceğini belirtti. Aşağıdakiler
sınandı ve çalıştığı doğrulandı.

## 1. quran.com üzerinden on bir yeni kayıt (kod değişikliği yok)

Kaynak 006 zaten tanımlı ve çalışıyor. Katalogda yirmi tefsir var,
dokuzu kayıtlı. Kalan on biri yalnız `config/tefsirler.json`'a kayıt
eklenerek gelir.

| id | dil | eser | müellif / yayıncı |
|----|-----|------|-------------------|
| 157 | Urduca | Fî Zılâli'l-Kur'ân | Seyyid Kutub |
| 159 | Urduca | Beyânü'l-Kur'ân | Dr. İsrâr Ahmed |
| 160 | Urduca | Tefsîru İbn Kesîr | İbn Kesir |
| 818 | Urduca | Tezkîru'l-Kur'ân | Vahîdüddin Han |
| 164 | Bengalce | Tefsîru İbn Kesîr | Tawheed Publication |
| 165 | Bengalce | Tefsîr Ahsenü'l-Beyân | Bayaan Foundation |
| 166 | Bengalce | Tefsîr Ebû Bekr Zekeriyyâ | Kral Fahd Mushaf Kompleksi |
| 381 | Bengalce | Tefsîr Fethu'l-Mecîd | Abdurrahman b. Hasan Âl-i Şeyh |
| 170 | Rusça | es-Sa'dî | es-Sa'dî |
| 804 | Kürtçe | Rebar Kurdish Tafsir | Rebar |
| 817 | İngilizce | Tezkîru'l-Kur'ân | Vahîdüddin Han |

Notlar:

- 157 numara Urduca Fî Zılâl. Seyyid Kutub'un Türkçesi
  tefsirkutuphanesi.net üzerinden ekleniyor (bkz.
  `tefsirkutuphanesi-yeni-kaynak.md`); böylece aynı eser iki dilde
  bulunabilir olur.
- 160 ve 164 numaralar İbn Kesir. Uygulamada İbn Kesir Arapça ve
  İngilizce var, bunlarla Urduca ve Bengalce de eklenmiş olur.
- 818 ve 817 aynı eserin iki dildeki hali; Vahîdüddin Han 2021'de vefat
  etti, telif altında. Uygulama metni barındırmıyor, siteden çekiyor.
- 170 ve 804 tek başına bir dili temsil ediyor; arayüzde dil süzgeci
  varsa tek kayıtlı diller için de çalıştığı sınanmalı.

## 2. altafsir İngilizce tarafı: yedi yeni tefsir

Bu bir tasarım sorunu ortaya çıkarıyor.

Kaynak 005'in url_pattern'inde `LanguageID=1` sabit yazılı ve kaynak
tanımında `language: ar` deniyor. Ama aynı site `LanguageID=2` ile
tamamen ayrı bir İngilizce tefsir kümesi sunuyor; numaralandırma da
farklı.

Sınanıp çalıştığı doğrulanan İngilizce eserler:

| no | eser | not |
|----|------|-----|
| 74 | Tafsir al-Jalalayn | tam |
| 73 | Tanwîr al-Miqbâs (İbn Abbâs rivayeti) | tam |
| 109 | Kashf al-Asrar / Meybudî | tam |
| 108 | Al-Qushairi Tafsir | çoğu ayette dolu |
| 107 | Kashani Tafsir | çoğu ayette dolu |
| 93 | Tafsir al-Tustari | çoğu ayette dolu |
| 86 | Asbab al-Nuzul / el-Vâhidî | yalnız sebeb-i nüzûlü olan ayetler |

Ölçüm: 2:255, 18:10, 4:34 ve 112:1 ayetlerinde gövde metni uzunluğu.

### İstenen değişiklik

`LanguageID` kaynak tanımından çıkarılıp tefsir kaydına taşınmalı.
Öneri: tefsir kaydında isteğe bağlı bir `url_params` alanı olsun,
kaynak url_pattern'i bunu doldursun.

```
url_pattern: ...&tTafsirNo={tefsir_no}&tMadhNo=0&tDisplay=yes&LanguageID={dil_no}
```

ve tefsir kaydında `"dil_no": 2`, `"language": "en"`.

Aynı esneklik ileride başka çok dilli siteler için de gerekecek.
Alternatif olarak altafsir İngilizcesi ayrı bir kaynak (010) sayılabilir
ama aynı sitenin iki kez tanımlanması bakım açısından kötü.

LanguageID 3, 4, 5 ve 6 denendi; hepsi Arapça listeye düşüyor. Yani
sitede yalnız iki gerçek dil var.

## 3. Arayüz tarafında gereken

Dil sayısı üçten on bire çıkınca tefsir seçme ekranı bugünkü haliyle
zorlaşır. Gerekenler:

- Dile göre süzme.
- Proje oluştururken karışık dil seçilebilmesi (aynı projede Türkçe ve
  Urduca tefsir).
- Dışa aktarmada sağdan sola yazılan diller için yön ayarı. Arapça için
  zaten var olmalı; Urduca, Farsça ve Peştuca da sağdan sola. Bengalce,
  Rusça ve Kürtçe (Latin ya da Arap harfli olmasına göre) ayrı ayrı
  bakılmalı.
- Yazı tipi: Bengalce ve Urduca için sistemde uygun yazı tipi yoksa
  e-kitapta kutu çıkar. EPUB'a gömülü yazı tipi gerekebilir.

## 4. Araştırılmaya devam edilecekler

Endonezce: tafsirq.com ayet başına adres veriyor
(`tafsirq.com/2-al-baqarah/ayat-255`) ve Tafsir Jalalayn ile Tafsir
Quraish Shihab sunuyor. Ama sayfanın görünür metni yalnız 4 KB; tefsir
gövdesi sonradan yükleniyor görünüyor. Kaynak yapılabilmesi için gövdenin
hangi istekle geldiği çözülmeli. Şu an önerilmiyor.

Farsça: bakıldı, Ehl-i Sünnet çizgisinde ayet bazlı adres veren düzgün
bir site bulunamadı. Bulunan Farsça tefsir siteleri ağırlıkla Şiî
kaynaklı. Kullanıcı isterse ayrıca araştırılır.

quranenc.com: elli altı dilde kayıt var ama hepsi meal, tefsir yok.
Tefsir kaynağı olarak kullanılamaz.
