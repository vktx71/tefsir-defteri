# Yerelden kaynak ekleme özelliği

Durum: Tamamlandı, 23 Eylül 2026. Ayrıntı ai-box/project-live.md (23 Eylül 2026 kaydı).

Tarih: 15 Eylül 2026

## İstek

Uygulamanın yedi kaynağının hepsi web sitesi. Kullanıcının elinde
siteler üzerinden erişilemeyen tefsirler var; bunları kendi özel GitHub
deposunda ayet ayet HTML olarak biriktiriyor, depoyu yerele klonluyor ve
o klasörü Tefsir Defteri'ne kaynak olarak eklemek istiyor.

Bu, telif sorunlu ya da hiçbir sitede bulunmayan eserleri sisteme
sokmanın yolu: metin kullanıcının kendi diskinde kalıyor, uygulama
yalnız okuyor.

## Neden gerekli

Şu anda bir tefsiri eklemenin tek yolu onu yayınlayan bir site
bulmak. Sitede olmayan bir eser (kullanıcının PDF'ten kendi ayrıştırdığı
Sâbûnî'nin Safvetü't-tefâsîr'i gibi) sisteme hiç giremiyor.

Kullanıcı Sâbûnî'yi zaten ayrıştırmış durumda ve çıktı şu düzende:

```
safvetut-tefasir/001/001.htm
safvetut-tefasir/001/002.htm
safvetut-tefasir/002/255.htm
```

Yani sure numarası üç haneli klasör, ayet numarası üç haneli htm dosyası.
Bu, kaynak 001'in ve yeni 008'in adres kalıbıyla aynı mantık; tek fark
şemanın http yerine dosya sistemi olması.

## Önerilen tasarım

### Kaynak tanımına yeni tür

```
id: 100
name: Yerel Kitaplık
source_type: local
base_path: /home/vktx71/Depo/tefsir-deposu
path_pattern: {tefsir_dizin}/{sure_no:03d}/{ayet_no:03d}.htm
language: tr
encoding: utf-8
enabled: true
```

`request_delay` bu türde anlamsız, yok sayılmalı. İndirme adımı da
atlanmalı; dosya zaten yerelde.

### Depo içinde künye dosyası

Yeni bir tefsir eklemek için uygulamanın yapılandırmasını elle
düzenlemek gerekmemeli. Deponun kökünde bir künye dosyası olsun,
uygulama onu okusun:

```json
{
  "kaynak_adi": "Yerel Kitaplık",
  "tefsirler": [
    {
      "dizin": "safvetut-tefasir",
      "ad": "Safvetü't-tefâsîr",
      "yazar": "Muhammed Ali es-Sâbûnî",
      "itikad": "Eş'ari",
      "amel": "Şafii",
      "dil": "tr",
      "tam": true
    }
  ]
}
```

Böylece kullanıcı depoya yeni bir tefsir klasörü koyup künyeye bir satır
ekleyince uygulama onu kendiliğinden görür.

### Arayüz

Ayarlar penceresinde "Yerel kaynak ekle" düğmesi olsun, klasör seçtirsin,
seçilen klasörde künye dosyası varsa okusun ve içindeki tefsirleri
listelesin. Kaldırma da aynı yerden yapılabilsin.

Komut satırında karşılığı:

```
tefsir-defteri kaynak ekle --yerel /yol/depo
tefsir-defteri kaynak sil 100
tefsir-defteri kaynak listele
```

### Davranış ayrıntıları

- Dosya yoksa hata verilmemeli, "bu ayet için içerik yok" sayılmalı.
  Kullanıcının deposu eksiksiz olmayabilir.
- Künyedeki `tam` alanı false ise arayüzde eksik olduğu belirtilmeli.
- Çapraz atıf taraması yerel kaynaklarda da çalışmalı; anahtar kelime
  kaynak tanımında verilebilsin.
- Önbellek mantığı yerel kaynakta gereksiz; dosya doğrudan okunmalı ki
  kullanıcı depoyu güncelleyince değişiklik hemen görünsün.
- Kodlama künyede belirtilebilsin, varsayılan UTF-8.
- Depo silinmiş ya da taşınmışsa uygulama açılışta uyarsın, çökmesin.

### Güvenlik

Depodaki dosyalar HTML. Dışa aktarmada doğrudan gömülüyorsa betik ve
gömülü içerik temizlenmeli. Kaynak kullanıcının kendi diski olsa da
kitaplar internetten toplanmış olabilir.

## Sıralama önerisi

Bu özellik, tek tek site kaynağı eklemekten daha değerli. Bir kez
yapılınca kullanıcı hangi tefsiri isterse kendi ayrıştırıp ekleyebilir
ve uygulamada kod değişikliği gerekmez.
