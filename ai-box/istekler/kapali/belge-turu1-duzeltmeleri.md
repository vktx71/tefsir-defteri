---
durum: cozuldu
cozum_surumu: belge
oncelik: orta
surum: belge
kaynak: sef, belge sınama turu 1 (Codex ve temiz Claude, 1 Aralık 2026)
---

# Belge sınaması 1. tur düzeltmeleri

İki ajan yalnız siteyi (vktx71.github.io/tefsir-defteri) okuyarak yedi iş
yapmaya çalıştı. Raporlar (oku, her EKSİK maddesini değerlendir):
- /home/vktx71/remote-control/calisma/Sohbet 01.12 05_12-0512md/belge-turu1/codex/rapor.md
- /home/vktx71/remote-control/calisma/Sohbet 01.12 05_12-0512md/belge-turu1/claude/rapor.md

Şefin doğruladıkları:
1. HATA: docs/ajanlar/SKILL.md sitede 404 (Jekyll .md'yi .html'e çeviriyor).
   docs/.nojekyll ekle; SKILL.md ham olarak sunulsun. Test: bağlantı testine
   .nojekyll varlığı.
2. Ekran görüntüleri sitede VAR (ajanlar metin okuduğu için görmedi); dokunma.

Kodla doğrulayarak belgeye eklenecekler (davranışı kaynaktan doğrula):
- Komut satırı: project add-ayahs / add-tafsirs tam parametreleri ve örnek;
  yönlendirmeyi komut satırından kalıcı yok sayma (yoksa belirt); gerçek
  JSON çıktı örneği; Türkçe tefsir kimlik örnekleri.
- Yönlendirmeler: hadis numarası gibi yanlış eşleşme örneği ve Yok Say;
  sure adı geçmeyen "Bkz. Ayet 15" hangi sureye bağlanıyor; pencere alan
  adları uygulamadakiyle aynı olsun.
- Okuma: klavyeyle ikinci panele tefsir açma, paneller arası geçiş (kısayollar);
  Bölme Yönü'nde yatay/dikey'in hangisinin yan yana olduğu.
- Kurulum (Windows): kurulum klasörü, Başlat menüsündeki ad,
  tefsir-defteri-cli.exe yolu ve PATH; güncelleme başarısız olursa ne yapılır.
  Microsoft Store sürümü: henüz yayında değil, gizlilik sayfasındaki söz
  "Store sürümü (yakında)" diye uyumlu olsun.
- Ayet/Tefsir Ekle-Çıkar pencerelerinde değişiklik ne zaman kaydedilir, yeni
  ayetler kendiliğinden iner mi.
- Kapak değişince eski EPUB güncellenmez, yeniden dışa aktarmak gerekir (doğrula).
- Raporlardaki öteki EKSİK maddeleri: gerçekten eksikse ekle, değilse geç.
Kişisel bilgi yazma. Commit atamazsan staged bırak.

Çözüm (1 Aralık 2026): docs/.nojekyll ve bağlantı testi eklendi; kurulum,
yönlendirme, okuma paneli, ekle/çıkar kaydı, kapak, gizlilik (Store yakında)
ve komut satırı kılavuzu koddan doğrulanarak güncellendi. İki rapor dosyası
kodlama uzmanının ortamında yoktu; "öteki EKSİK maddeleri" bakılamadı.
