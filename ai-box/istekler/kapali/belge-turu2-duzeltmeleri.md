---
durum: cozuldu
cozum_surumu: v0.17.0 (yalnız belge)
oncelik: orta
surum: belge
kaynak: sef, belge sınama turu 2 (Codex ve temiz Claude, 1 Aralık 2026)
---

# Belge sınaması 2. tur düzeltmeleri

Raporlar (her EKSİK maddesini değerlendir, koddan doğrula):
- /home/vktx71/remote-control/calisma/Sohbet 01.12 05_12-0512md/belge-turu2/codex/rapor.md
- /home/vktx71/remote-control/calisma/Sohbet 01.12 05_12-0512md/belge-turu2/claude/rapor.md

Öne çıkanlar:
- Türkçe tefsir kataloğu: ad, kaynak, CLI kimliği (config'ten üret; mümkünse
  tüm diller için tek sayfa docs/tefsirler.html, dile göre bölümlü). Bakara 255
  için üç eserle tam örnek.
- Tefsir sabitleme nasıl yapılır; sabit tefsirler yeni projede seçili gelir.
- Yönlendirme: aynı ayete düşen gerçek atıf ve hadis numarası ayrı satırdır
  (ref_id #nth ile ayrılır, src/core/crossref_detector.py make_ref_id); birini
  yok saymak ötekini etkilemez. Sure adı geçmeyen atıf aynı sureye bağlanır;
  üç durumlu örnek (aynı sure, başka sure, hadis numarası).
- Tam CLI kılavuzu sitede de yayımlansın (docs/cli-manual.md'den HTML ya da
  .md doğrudan; ajan sayfasından bağlantı). Windows kabuğu (cmd/PowerShell)
  örnekleri.
- Klavye: ağaca dönüş yolu; ayet numarası girince ne olur.
- Kapak: dosya boyut sınırı ve önerilen ölçü; komut satırından kapak değiştirme.
- Kurulum: lisans ekranından sonraki adımlar, kaldırma; güncellemede açık
  projeler.
- Nasıl yapılır listesine Kapak, Ayarlar, Yedek sayfaları eklensin.
Kişisel bilgi yazma. Commit atamazsan staged bırak.

Çözüm: docs/tefsirler.html ve docs/cli-manual.html scripts/belgeleri_uret.py ile
üretildi; sabitleme, üç durumlu yönlendirme örneği, ağaca dönüş, Ayet no gir
(Enter uygulamaz, ✓ uygular), kapak sınırı ve CLI, kurulum adımları, kaldırma,
güncellemede açık proje yazıldı. Raporlar oturumda erişilemediğinden yalnız
"Öne çıkanlar" listesi işlendi.
