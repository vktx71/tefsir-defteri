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
- ÇÖZÜLDÜ (2026-08-04, v0.6.1-dev rapor 06): Linux icin hash kilidi
  uretildi ve install.sh `--require-hashes` ile kuruyor
  (requirements-lock-linux.txt, requirements-lock-tools-linux.txt;
  uretici: packaging/hash_kilidi_uret.py)
- Kilit ayni surumun tum Linux dagitimlarinin (manylinux, musllinux,
  sdist, py3-none-any) ozetlerini birlikte tutar; farkli mimarideki
  Linux makinelerde de kurulum yapilabilir
- KALAN: Windows ve macOS icin hash kilidi yok. Bu platformlarda
  kurulum betigi de yok (install.sh Arch/pacman'a ozgu); paketleme
  eklendiginde kilit de o platformlar icin uretilmelidir
- Kilit yenileme kurali: constraints.txt surumleri guncellenir,
  testler kosar, ardindan packaging/hash_kilidi_uret.py calistirilir

### Semantik tefsir kimligi dogrulamasi
- validate_tdp ayet numaralarini sureler.json'a gore dogruluyor,
  tefsir kimliklerini tefsirler.json ile eslestirmiyor
- Eslestirme eklenirse yapilandirmadan cikarilmis bir tefsire ait
  kayitlar TDP acilirken sessizce silinir; once "bilinmeyen tefsir"
  icin kullaniciya gorunur bir uyari akisi tasarlanmali
