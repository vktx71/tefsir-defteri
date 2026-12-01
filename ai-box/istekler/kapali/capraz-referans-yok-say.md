---
durum: cozuldu
cozum_surumu: v0.16.0
oncelik: orta
surum: v0.16.0
kaynak: kullanici (Kâhya sohbeti, 1 Aralık 2026)
---

# Çapraz referans: sihirbazdan çıkar, otomatik tara, yok say, durum çubuğu simgesi

Kullanıcı kararları (hepsi onaylı):

1. Sihirbazdaki çapraz referans tarama düğmesini ve adımını kaldır
   (`src/gui/project_wizard.py` `_check_crossrefs` ve bağlı arayüz).
   Sihirbaz anında tefsir metinleri henüz inmemiş olabiliyor.
2. Proje açılınca (ve yeni proje oluşturulunca) tarama arka planda
   kendiliğinden koşsun. İndirme sürüyorsa beklesin; arka plan indirmesi
   bitince taramayı yenilesin. Arayüzü dondurmasın.
3. Menüden açılan çapraz referans penceresinde (`src/gui/crossref_dialog.py`)
   her satır için "Yok say" eylemi olsun. Yok sayılanlar proje dosyasına
   kaydedilsin (`src/core/project.py`), kapatıp açınca hatırlansın.
   Pencerede "Yok sayılanları göster" seçeneği olsun; oradan yok saymayı
   geri alma mümkün olsun. Gerekçe: tefsir bazen hadis numarası gibi ayet
   olmayan referans veriyor, sistem bulamıyor.
4. Sayaca giren referans: projede ayet olarak bulunmayan ve yok sayılmamış
   referanslar. Projeye eklenen ya da zaten projede olan sayılmaz.
5. Ayet olmayan referansları program kendisi AYIKLAMASIN; yalnız elle yok sayma.
6. Durum çubuğunda kalıcı bir SİMGE ve yanında yalnız sayı (yazı yok,
   durum çubuğu kalabalık). Sıfırsa "0" görünsün. Simge erişilebilir
   adlı ve ipuçlu olsun (örn. "Çözülmemiş çapraz referans: 3"), ekran
   okuyucu okuyabilsin, klavyeyle odaklanabilsin; tıklayınca ya da
   Enter/boşlukla çapraz referans penceresi açılsın. Tarama sürerken
   bunu belli etsin (ipucunda "taranıyor").
7. Metinler `src/i18n/tr.py` (ve varsa öteki dil dosyaları) üzerinden.

Çözüm: sihirbazdaki tarama kaldırıldı; tarama proje açılınca arka planda koşuyor (indirme sürerken bekleyip bitince yeniliyor), yok sayılanlar TDP `crossref_ignored` alanında, durum çubuğunda `CrossRefStatusButton` sayacı.
