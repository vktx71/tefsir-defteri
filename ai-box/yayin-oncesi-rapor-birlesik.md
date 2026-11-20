# Yayın öncesi birleşik rapor (Astra + Fable)

Tarih: 20 Kasım 2026. Kaynak: `yayin-oncesi-rapor-astra.md` (A),
`yayin-oncesi-rapor-fable.md` (F). Durum: düzeltildi, kısmen, ertelendi,
doğrulanmadı. Testler `tests/test_yayin_oncesi.py` içinde; tam paket 609
geçti, 1 atlandı (canlı ağ testi).

## Kritik

1. Genel istisna yakalayıcı yok; slot hatası uygulamayı kapatıyor (F K1). **Düzeltildi**: `sys.excepthook` günlüğe yazar ve iletir.
2. Kaydet/Kapat/kapanışta yazma hatası çökmeye ya da veri kaybına yol açıyor (A8, F K2). **Düzeltildi**: `_try_save_project`, kapanışta önce proje kaydı.
3. `msgbox.error` yok (F K3). **Düzeltildi**.
4. Önbelleği Sil kaydedilmemiş yolu ve yabancı dosyaları siliyor (A1, F Y2). **Düzeltildi**: yalnız kayıtlı yol, yalnız uygulamanın dosyaları, bağlantı izlenmez.

## Yüksek

5. Tefsir sırası değişince seçim düşüyor, tefsir projeden çıkıyor (A3, F Y1). **Düzeltildi** (`move_current`; yönetici ve sihirbaz).
6. İkinci pencere ilkinin kaydını geri alıyor (A2; F düşük "tek örnek kilidi"). **Düzeltildi**: kayıtta disk özeti denetlenir, çakışmada varsayılanı Hayır olan soru; değişmeyen arayüz durumu kaydı tetiklemez.
7. Yerel kitaplık kimliği yeniden kullanılıyor, proje başka esere bağlanıyor (A4). **Kısmen**: kaldırılan kimlik bir daha verilmez. Künye sırası değişince eşlemenin kayması **ertelendi**.
8. Kuyruktaki dışa aktarma açık projeyi izliyor (A5, F İletişim 2). **Düzeltildi**: bağımsız proje kopyası. Kuyruk ilerlemesinin duyurulması **ertelendi**.
9. İndirme iptali eksik kitap üretimini durdurmuyor (A6). **Kısmen**: Dışa Aktar penceresinde iptal kitap üretimini durdurur. Hızlı dışa aktarmanın eksik içerik denetimi **ertelendi**.
10. Ayet klavyeyle açılmıyor; indirme göstergesine Tab ile ulaşılmıyor (A7, F Y7, F Y11). **Düzeltildi**: Enter ayeti açar, gösterge odak alır, Enter/Boşluk ile açılır. Sonuç duyurusu ve NVDA/Orca ile gerçek sınama **ertelendi** (kullanıcı kararı: kritik değil).
11. Otomatik hedefler sembolik bağlantıyla proje dışına yazıyor (A9, F düşük `set_custom_cover`). **Düzeltildi** (`project_exports_dir`, kapak bağlantısı reddi).
12. Windows'ta testler gerçek profile yazabiliyor (A10). **Düzeltildi** (APPDATA, LOCALAPPDATA, XDG_DOCUMENTS_DIR geçici).
13. Windows CI test hatası yayını durdurmuyor (A11, F Paketleme). **Düzeltildi**: `continue-on-error` kaldırıldı.
14. Güncelleme sırasında kapanış çalışan iş parçacığını sahipsiz bırakıyor (A12). **Düzeltildi** (indirme penceresi ve ana pencere iş bitince kapanır).
15. Python wheel config/resources/docs içermiyor (A13). **Ertelendi**: wheel dağıtılmıyor; Windows ve Flatpak paketleri etkilenmez.
16. Yeniden indirme eski metni yeni kopya gelmeden siliyor (A14). **Düzeltildi**: eski kopya kenara alınır, inmezse geri konur.
17. Kilitli bağımlılıklarda güvenlik kayıtları (A15, F Y6). **Düzeltildi**: Pillow 13.0.0, WeasyPrint 70.0, lxml 6.1.3, requests 2.34.2, urllib3 2.8.0, soupsieve 4.1.2, pip, setuptools; kilitler ve Flatpak listesi yeniden üretildi, tam paket geçti.
18. Arapça sarma kaçışlanmış `<script>`i gerçek etikete çeviriyor (F Y3). **Düzeltildi**.
19. EPUB bölmede başlık, çıplak metin ve sağdan sola yön kaybı (F Y4). **Düzeltildi**.
20. Boş ya da yarım önbellek dosyası "indirildi" sayılıyor (F Y5). **Düzeltildi** (boş dosya sayılmaz, kayıt atomik).
21. Tefsir seçim listesi ekran okuyucuda adsız (F K4). **Düzeltildi** (satır adı, sabitleme düğmesi adı, Boşluk ile işaretleme). NVDA/Orca ile sınanmadı.
22. Ağ işi ve uzun işlemler arayüz iş parçacığında (A21, F Y8). **Ertelendi**: büyük yapısal değişiklik.
23. Hızlı Doküman sihirbazında İptal indirmeyi durdurmuyor (F Y9). **Düzeltildi**: `QuickDocWizard.reject` işçiyi durdurur, gecikmeli ilerleme iptalden sonra çalışmaz.
24. Linux'ta okuma paneli Orca'ya kapalı (F Y10). **Düzeltildi**: Flatpak'a `QTWEBENGINE_ENABLE_LINUX_ACCESSIBILITY=1`. Orca ile sınanmadı.
25. Windows kurulumu eski dosyaları silmiyor; yayın kurucu yüklenmeden görünüyor (F Y12, A24). **Düzeltildi**: `[InstallDelete]` ve taslak yayın + varlık denetimi.
26. Güncelleyici yalnız aynı kaynaktaki sha256'ya güveniyor (F Y13). **Kısmen**: etiket biçimi denetlenir, 0.13 = 0.13.0. İmza doğrulaması **ertelendi** (kod imzası yok).
27. Diyanet sure haritası hatası uygulama açık kaldıkça sürüyor (F Y14). **Düzeltildi** (120 sn).
28. Altafsir içeriği okunurken "tefsir yok" ile eziliyor (F Y15). **Düzeltildi**.

## Orta

29. Dışa aktarma yazması atomik değil (A16, F İletişim 1). **Düzeltildi** (`atomic_output_path`, üç biçim). Var olan dosyanın üzerine sormadan yazılması **ertelendi** (ürün kararı).
30. Proje açıklaması yeniden açılınca kısalıyor (A17). **Düzeltildi**.
31. Sabit tefsir seçimi kapanışta eski haline dönüyor (A18). **Düzeltildi** (yalnız değişen anahtar yazılır).
32. Proje geçişinde eski sekmeler kalıyor (A19, F Arayüz 2). **Düzeltildi**.
33. Sihirbazda "özel kapak" görsel seçmeden tamamlanıyor (A20). **Ertelendi**: arayüz kararı gerekiyor (bkz. açık sorular).
34. İki kaynak şifresiz http kullanıyor; https→http yönlendirmesine izin (A22, F düşük). **Ertelendi**: sağlayıcının https desteği doğrulanmalı.
35. install.sh: rsync'siz kurulumda docs yok, başlatıcı `cd` yapıyor, gereksiz dizinler kopyalanıyor (A23, F Paketleme). **Düzeltildi**. Yükseltmenin ayrı dizinde kurulup sonra etkinleştirilmesi **ertelendi**.
36. Flatpak temiz kurulumda gereken çalışma zamanı belgelenmemiş (A25). **Düzeltildi** (README).
37. Yayın iş akışında etiket kabuğa gömülüyor; Flatpak üreteci sabitlenmemiş (A26). **Düzeltildi**.
38. Komut satırı hata durumunda 0 dönüyor, iz dökümü basıyor (A27, F Dışa 6–7). **Düzeltildi**.
39. Yeni şemalı proje eski sürümde açılınca alan kaybediyor (A29). **Düzeltildi** (salt okunur).
40. Tema değişince açık sekme eski renkte (A30, F düşük). **Düzeltildi**.
41. `detect_encoding` UTF-8 sayfayı windows-1254 sanıyor (F Ç1). **Düzeltildi** (katı UTF-8 önce).
42. Geçici engel sayfaları kalıcı "kaynakta yok"; Diyanet'te bütün sayfa kaydı (F Ç2–3). **Ertelendi**.
43. Yerel künyede `kodlama` ve `dosya_kalibi` doğrulanmıyor (F Ç4). **Düzeltildi**.
44. Arapça/Kiril proje adları aynı "proje" klasörüne düşüyor (F Ç5). **Düzeltildi** (`proje-2`, `proje-3`…).
45. Windows'ta kilitli dosyada `os.replace` yeniden denenmiyor (F Ç6). **Ertelendi**.
46. Temizleyici `java&#9;script:`, `https:evil`, SMB, özel şema ve `ping` ile atlatılıyor (F Dışa 1). **Düzeltildi** (şema izin listesi). EPUB CSS uzak kaynakları (F Dışa 2) **ertelendi**.
47. `fix_encoding_artifacts` Arapçadaki LRM/RLM işaretlerini harfe çeviriyor (F Dışa 3). **Düzeltildi** (yalnız Latin harfe bitişikken).
48. Geri alınamaz silme onayında varsayılan Evet (F Arayüz 6). **Düzeltildi** (`default_no`).
49. Kapanışta ayarlar korumasız ve `window_geometry` KeyError (F Arayüz 3); crossref, export, settings kayıt hataları (F İletişim 3). **Düzeltildi**.
50. Diğer Fable arayüz ve iletişim kutusu maddeleri (Arayüz 1, 4, 5, 7–9; İletişim 4–11; Dışa 4–5, 8). **Ertelendi**.

## Düşük ve belgeler

51. Gizlilik bölümü güncelleme denetimini söylemiyor; Flatpak'ta uygulama lisansı yok (A28). **Düzeltildi**. MSYS2 LGPL lisans metinleri **ertelendi**.
52. SECURITY.md sürümü, metainfo kaynak sayısı, constraints başlığı, README platformları, cli-manual farkları (F Belgeler). **Düzeltildi**. TESTING.md tablosu ve depo hijyeni (kök cover.png, eski egg-info) **ertelendi**.
53. `setHtml` 2 MB sınırında boş sayfa (F düşük). **Doğrulanmadı** (raporun kendisi de sınamamış).
54. Fable'ın diğer düşük maddeleri (iptal gecikmesi, ayar türleri, arka plan işçisi yarışı, emoji, sabit boyutlar, "Icindekiler" yazımı vb.). **Ertelendi**.
