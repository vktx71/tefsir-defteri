---
cozum_surumu: v0.16.0
durum: cozuldu
oncelik: orta
surum: belge (sürüm gerekmez)
kaynak: kullanici (Kâhya sohbeti, 1 Aralık 2026)
---

# Kullanıcı belgeleri (GitHub Pages, docs/)

Kullanıcı planı onayladı. Belgeler `docs/` altında, GitHub Pages'te
yayımlanacak (gizlilik.html zaten orada; aynı görsel dilde, erişilebilir
HTML: başlık sırası doğru, alt metinler, yüksek karşıtlık, klavyeyle gezinme).
Dil: Türkçe, sade. Tek belge takımı; Windows ve Linux arasında fark olan
yerlerde (kurulum, dosya konumları, güncelleme) "Windows'ta ... Linux'ta ..."
kısa notları. Android ayrı bölüm: şimdilik "hazırlanıyor" sayfası, ana
sayfada ve menüde bağlantısı görünsün.

Sayfalar:
1. Ana sayfa (index.html): kısa tanıtım. Kaynak metin:
   /home/vktx71/remote-control/teslim/Sohbet 01.12 05_12-0512md/store-aciklama.md
   (bu metni temel al; EPUB açıklaması oradaki gibi). Altında indirme:
   Windows (GitHub sürüm sayfası, Kurulum.exe), Linux (Flatpak, README'deki
   komutlar), Android (hazırlanıyor). Ardından "Nasıl yapılır" bağlantıları.
2. Nasıl yapılır sayfaları, her biri tek iş: kurulum; ilk proje (sihirbaz);
   ayet ve tefsir seçme; okuma paneli; yönlendirmeleri bulma, ekleme, yok
   sayma (durum çubuğu simgesi, ayarlar > arama kelimeleri); e-kitap alma
   (PDF, EPUB, HTML); kapak; ayarlar; yedek ve proje dosyası.
   Davranışı KAYNAK KODDAN doğrula, uydurma. Menü ve düğme adları
   src/i18n/tr.py'deki metinlerle birebir olsun.
3. Sık sorulan sorular.
4. Ajanlar için sayfa: docs/cli-manual.md temel alınarak, bir yapay zeka
   ajanının uygulamayı (komut satırı dahil) kullanmayı öğreneceği,
   kişisel bilgi içermeyen genel bir beceri dosyası (docs/ajanlar/SKILL.md
   ve HTML karşılığı). Kişisel yollar, adlar, ev dizini yazma.
Ekran görüntüsü için yer tutucu bırak (dosya adıyla, alt metin yazılmış);
görüntüleri şef sonra çekecek. README'ye belgelere bağlantı ekle.
Commit atamazsan staged bırak.

Çözüm: docs/ altında ana sayfa, dokuz "Nasıl yapılır" sayfası, SSS, Android yer tutucu, ajanlar/SKILL.md ve HTML karşılığı; README bağlantısı; tests/test_docs_links.py. Ana sayfa metni store-aciklama.md bulunamadığı için README temel alınarak yazıldı.
