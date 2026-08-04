# İleride Çözülecek Sorunlar

## 2026-03-21

### Ayet Seçim Ekranı - Buton Boyutu
- Ayet aralığı girişindeki uygula (✓) ve yardım (?) butonları çok büyük
- 28x28 piksel olarak ayarlandı ama etkisi yok
- StyleSheet ile font-size ayarlandı ama boyut sorununu çözmedi
- İncelenip düzgün bir çözüm bulunmalı

## 2026-07-03

### englishtafsir.com (008) kaynağı devre dışı
- Seçici (div.entry-content) sitede hiç yok; kaynak hiçbir zaman içerik indirememiş
- Sayfalarda ayet numarası işaretli değil, tefsir dipnotlarda (Tefhim E.N. yapısı)
- Ayet bazlı bölme teknik olarak mümkün değil; ayet bazlı alt sayfa da yok
- Mevdudi Tefhim için ayet bazlı veren alternatif bir kaynak bulunursa yeniden eklenebilir
- GÜNCELLEME (2026-07-03): Kullanıcı kararıyla kaynak yapılandırmadan tamamen kaldırıldı (yalnızca Mevdudi tefsiri veriyordu)

## 2026-08-04

### Bagimlilik zinciri: hash'li lock dosyasi
- constraints.txt surumleri sabitler ama artefakt hash'lerini tutmaz
- Yeniden yayimlanmis (ayni surum, farkli icerik) bir tekerlege karsi
  koruma yok; tam butunluk icin `pip install --require-hashes` ve
  platform basina uretilmis hash'li bir lock dosyasi gerekir
- Hash uretimi hedef platform basina ayri indirme gerektiriyor
  (Linux/Windows/macOS tekerlekleri farkli); surum yayin akisina
  baglanmasi gereken ayri bir is
- v0.6.1-dev turunda pip/wheel/setuptools surumleri ve Docker taban
  imaj digest'i sabitlendi; kalan is yalnizca hash kilididir

### Semantik tefsir kimligi dogrulamasi
- validate_tdp ayet numaralarini sureler.json'a gore dogruluyor,
  tefsir kimliklerini tefsirler.json ile eslestirmiyor
- Eslestirme eklenirse yapilandirmadan cikarilmis bir tefsire ait
  kayitlar TDP acilirken sessizce silinir; once "bilinmeyen tefsir"
  icin kullaniciya gorunur bir uyari akisi tasarlanmali
