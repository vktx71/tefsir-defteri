---
baslik: Klasör adında kesme işareti alt çizgiye dönüyor
tarih: 2026-11-19
surum: v0.13.1
kaynak: windows-testi
oncelik: bos-zamanda
durum: cozuldu
cozum_surumu: v0.13.2
---

0.13.1'de şapkalı harfler düzeldi: "Âyetü'l-Kürsî Sınama" klasörü
"Ayetu_l-Kursi Sinama" oldu. Kesme işareti (' ve ’) ise alt çizgiye
dönüyor. Proje adlarında çok sık ("Âyetü'l-Kürsî", "Kur'an"); kesme
işaretini düpedüz atmak ya da tireye çevirmek daha okunur olur
("Ayetul-Kursi Sinama"). `src/utils/path_utils.py`, `safe_filename`.

Çözüm: safe_filename kesme işaretlerini (' ’ ‘ ʼ) atıyor; tests/test_surum_0_13_2.py.
