# Tefsir Defteri: Python (`src/`) ve Kotlin Multiplatform (`kmp/`) Özellik ve Davranış Farkları

Bu rapor, mevcut Python masaüstü uygulaması (`src/`) ile yeni Kotlin Multiplatform uygulaması (`kmp/`) arasında yapılan bağımsız kod incelemesinin bulgularını içerir. Tüm bulgular kaynak dosya ve satır aralıklarıyla doğrulanmıştır.

---

## 1. Ağaç Görünümü, Sağ Tık Menüsü ve Proje/Ayet/Tefsir Yönetimi

### 1.1. Ağaç Görünümü Davranış Farkları

| Özellik | Python (`src/`) | KMP (`kmp/`) Durumu |
|---|---|---|
| **Gruplama modu ve kalıcılık** | `src/gui/tree_view.py:97-118, 692-715`, `src/gui/main_window.py:1226-1229`: Tefsir/Ayet bazlı geçiş `project.set_grouping_mode()` ile `.tdp` dosyasına kalıcı yazılır. | **Kısmi** (`ui/defter/DefterEkrani.kt:334-351`, `DefterModeli.kt:80, 105, 247`): Geçiş var ancak yalnızca bellek içi `model.agacGruplamasi` değişir, `.tdp`'ye kaydedilmez (kalıcı değişiklik yalnız `DisaAktarSekmesi.kt:135` üzerinden yapılır). |
| **Ağaç araç çubuğundan hızlı ayet/tefsir ekleme** | `src/gui/tree_view.py:126-140`, `src/gui/main_window.py:253-258`: Ağaç üst çubuğunda doğrudan ayet ve tefsir yöneticisi düğmeleri var. | **Eksik** (`DefterEkrani.kt:309-374`): Ağaçta ekleme düğmesi yok; kullanıcı alt çubuktan `Defter` sekmesine (`DefterBilgiSekmesi.kt:162, 190`) geçmek zorunda. |
| **Ağaç içi arama / filtreleme** | `src/gui/tree_view.py`: Yok. | **KMP'de fazladan var** (`DefterEkrani.kt:323-333`, `okuma/DefterAgaci.kt:67-113`): Tefsir adı, sure adı veya ayet (`2:255`, `Bakara 255`) ile canlı süzme ve eşleşen dalları otomatik açma. |
| **Açık/kapalı düğümlerin saklanması** | `src/gui/tree_view.py:177-227`, `src/gui/main_window.py:1311-1329`: `ui_state.expanded_nodes` altında `.tdp`'ye kaydedilir. | **Var / Anahtar farkı** (`DefterModeli.kt:82, 111-114, 240-245`, `DefterEkrani.kt:188-191, 395`): 800 ms debounce ile kaydedilir, kapalı düğümlerde alt yaprak sayısı gösterilir. Not: Anahtar biçimleri farklıdır (Python `surah\|tid\|2`, KMP `t/tid/s/2` veya `s/2`). |
| **Yok sayılan öğelerin ağaçta görünümü** | `src/gui/tree_view.py:283-288, 349-354, 404-415`: Yok sayılan ayetler (ve boşalan sureler) ağaçtan **tamamen gizlenir**. | **Farklı** (`okuma/DefterAgaci.kt:58`, `DefterEkrani.kt:415-426`): Gizlenmez; soluk renk, `"Yok sayıldı"` alt yazısı ve `VisibilityOff` ikonuyla listelenir. |
| **"Kaynakta bulunamadı" (`not_found`) işareti** | `src/gui/tree_view.py:301-320, 365-386`, `src/gui/main_window.py:1747-1757`: Önbellekte `not_found` olan yapraklar gri ve özel işaretle gösterilir. | **Eksik (ağaçta)** (`DefterModeli.kt:266-275`, `DefterEkrani.kt:407-426, 454-465`): Canlı indirme durumları (`INDIRILIYOR`, `SIRADA`, `HATA`, `INDIRILMEDI`) ağaçta gösterilir (Python'da yok); ancak `BULUNAMADI_ISARETI` önbellekte dosya olarak bulunduğu için ağaçta `HAZIR` gibi görünür, yalnız sekme açılınca (`OkumaSekmesi.kt:275`) fark edilir. |
| **Tefsir düğüm etiketi** | `src/gui/tree_view.py:392-402`: `"Ad (itikad, amel) (Kaynak)"` biçiminde mezhep ve kaynak adı gösterilir. | **Kısmi** (`DefterEkrani.kt:314`): Yalnızca tefsir adı gösterilir; mezhep ve kaynak adı yer almaz. |
| **Yaprak tıklama ve sürükle-bırak** | `src/gui/tree_view.py:16-57, 425-444`, `src/gui/main_window.py:1188-1225, 1668-1704`: Çift tık/Enter aktif sekmede açar (yoksa anında indirir); sürükle-bırak ile okuma panelinde yeni sekmede açılır. | **Kısmi / Farklı** (`DefterEkrani.kt:199-203, 429-437`, `OkumaSekmesi.kt:262-274`): Tek tıklama yeni sekme açar, eksikse otomatik indirmez ("İndir" düğmesi çıkar). **Sürükle-bırak eksiktir**; sağ panele gönderme yalnız TalkBack `CustomAccessibilityAction` (`sag_panelde_ac`, `DefterEkrani.kt:435`) olarak vardır. |

### 1.2. Ağaç Sağ Tık Menüsü Tam Karşılaştırması

Python'da `src/gui/tree_view.py:446-690` altında sure, ayet ve tefsir düğümlerine sağ tıklayınca açılan tüm menü öğeleri aşağıdadır. KMP'de (`DefterEkrani.kt:377-441`) **hiçbir ağaç düğümünde görsel sağ tık / uzun basma / üç nokta bağlam menüsü yoktur**.

| Gruplama | Düğüm Türü | Python Menü Öğesi ve Satır | Python İşleyicisi (`main_window.py`) | KMP Durumu |
|---|---|---|---|---|
| Tefsir bazlı | **Tefsir** | `"{Tefsir} tefsirini projeden çıkar"` (`tree_view.py:459-469`) | `_remove_tafsir` (`1586-1590`) | **Ağaçta eksik** (yalnız `DefterBilgiSekmesi.kt:195-208`). |
| Tefsir bazlı | **Sure** | `"Bu sureyi {Tefsir} tefsirinde listeleme"` (`tree_view.py:470-483`) | `_ignore_surah` (`1592-1596`) | **Eksik** (UI'da hiçbir ekranda yok; veri katmanında `SureYokSayma.TumSure` var). |
| Tefsir bazlı | **Sure** | `"Bu sureyi projeden çıkar"` (`tree_view.py:487-496`) | `_remove_surah` (`1736-1745`) | **Eksik** (Defter sekmesinde de tüm sureyi tek işlemde çıkarma yok, yalnız tek tek ayet silme var). |
| Tefsir bazlı | **Ayet (yaprak)** | `"Yeni sekmede aç"` (`tree_view.py:505-512`) | `_on_open_in_new_tab` (`1647-1666`) | **Kısmi/Farklı** (tıklama zaten yeni sekme açar, bağlam menüsü yok). |
| Tefsir bazlı | **Ayet (yaprak)** | `"Bu ayeti {Tefsir} tefsirinde listeleme"` (`tree_view.py:516-523`) | `_ignore_ayah` (`1598-1602`) | **Kısmi** (ağaçta görsel menü yok; TalkBack `customActions` `DefterEkrani.kt:434` ve okuma çubuğu `OkumaSekmesi.kt:240-247`). |
| Tefsir bazlı | **Ayet (yaprak)** | `"Bu ayeti {Tefsir} dışındaki tefsirlerde listeleme"` (`tree_view.py:525-534`) | `_ignore_ayah_except` (`1604-1610`) | **Eksik** (hiçbir ekranda yok). |
| Tefsir bazlı | **Ayet (yaprak)** | `"Bu ayeti projeden çıkar"` (`tree_view.py:536-543`) | `_remove_ayah` (`1725-1734`) | **Ağaçta eksik** (yalnız `DefterBilgiSekmesi.kt:174-185`). |
| Tefsir bazlı | **Ayet (yaprak)** | `"Kaynaktaki sayfayı gör"` (`tree_view.py:547-554`) | `_view_source_page` (`1759-1823`) | **Eksik** (kaynak URL'sini tarayıcıda açma yok). |
| Tefsir bazlı | **Ayet (yaprak)** | `"Yeniden indir"` (`tree_view.py:556-563`) | `_redownload_ayah` (`1825-1851`) | **Eksik** (önbellekteki bölümü zorla yeniden indirme yok). |
| Ayet bazlı | **Sure** | `"Bu sureyi projeden çıkar"` (`tree_view.py:565-576`) | `_remove_surah` (`1736-1745`) | **Eksik**. |
| Ayet bazlı | **Ayet** | `"Bu ayeti projeden çıkar"` (`tree_view.py:582-589`) | `_remove_ayah` (`1725-1734`) | **Ağaçta eksik** (`DefterBilgiSekmesi.kt:174-185`). |
| Ayet bazlı | **Ayet** | `"Bu ayeti listeleme"` alt menüsü (tefsir bazında) (`tree_view.py:593-605`) | `_ignore_ayah` (`1598-1602`) | **Eksik**. |
| Ayet bazlı | **Tefsir (yaprak)** | `"Yeni sekmede aç"` (`tree_view.py:614-621`) | `_on_open_in_new_tab` (`1647-1666`) | **Kısmi/Farklı** (tıklama zaten yeni sekme açar). |
| Ayet bazlı | **Tefsir (yaprak)** | `"Bu ayeti {Tefsir} tefsirinde listeleme"` (`tree_view.py:626-633`) | `_ignore_ayah` (`1598-1602`) | **Kısmi** (TalkBack `customActions` + okuma çubuğu). |
| Ayet bazlı | **Tefsir (yaprak)** | `"Bu ayeti {Tefsir} dışındaki tefsirlerde listeleme"` (`tree_view.py:636-645`) | `_ignore_ayah_except` (`1604-1610`) | **Eksik**. |
| Ayet bazlı | **Tefsir (yaprak)** | `"Bu sureyi {Tefsir} tefsirinde listeleme"` (`tree_view.py:648-655`) | `_ignore_surah` (`1592-1596`) | **Eksik**. |
| Ayet bazlı | **Tefsir (yaprak)** | `"{Tefsir} tefsirini projeden çıkar"` (`tree_view.py:660-667`) | `_remove_tafsir` (`1586-1590`) | **Ağaçta eksik** (`DefterBilgiSekmesi.kt:195-208`). |
| Ayet bazlı | **Tefsir (yaprak)** | `"Kaynaktaki sayfayı gör"` (`tree_view.py:671-678`) | `_view_source_page` (`1759-1823`) | **Eksik**. |
| Ayet bazlı | **Tefsir (yaprak)** | `"Yeniden indir"` (`tree_view.py:680-687`) | `_redownload_ayah` (`1825-1851`) | **Eksik**. |

### 1.3. Proje, Ayet, Tefsir Yönetimi ve Karşılama Ekranı Farkları

- **Yoksayılan ayet/sureleri topluca listeleme ve geri alma**: Python'da `src/gui/ayah_manager_dialog.py:59-80, 128-194` ve `src/gui/main_window.py:1612-1645` tüm yoksaymaları listeler ve topluca geri almayı sağlar. KMP'de **eksik** (yalnız tekil yaprak üzerinden tek tek geri alınabilir).
- **Ayet/tefsir eklenince otomatik indirme**: Python'da `src/gui/main_window.py:1375-1380, 1382-1421` yeni eklenen ayet veya tefsirlerin eksiklerini otomatik indirir. KMP'de (`DefterBilgiSekmesi.kt:251-265`) yalnız eksik sayısı güncellenir, indirme otomatik başlamaz.
- **Ayet seçici metinle aralık çıkarma (`--4-8`)**: Python `src/gui/project_wizard.py:335-359, 532-628` içinde var. KMP `AyetSecici.kt:132-174` hızlı giriş (`Bakara 255`, `2:1-5`) ve sure içi tümünü ekle/çıkar sunar ama `--4-8` çıkarma sözdizimi **eksik**.
- **Tefsir sıralama (Yukarı/Aşağı)**: Python'da `src/gui/tafsir_manager_dialog.py:51-60, 82-107`, `src/gui/project_wizard.py:696-725` ve `src/gui/widgets/tafsir_pin_list.py:302-339` içinde var. KMP'de `Defter.tefsirSirasiniAyarla` (`Defter.kt:69`) çekirdekte olmasına karşın **UI'da eksik**.
- **Sabitlenen (pin) tefsirlerin otomatik seçili gelmesi ve kaynak gruplaması**: Python `src/gui/widgets/tafsir_pin_list.py:77-268` sabitleri otomatik seçili getirir ve diğerlerini kaynağa göre gruplar. KMP `TefsirSecici.kt:73-223`, `SihirbazEkrani.kt:94` sabitleri üste alır ama otomatik işaretlemez, kaynak başlıklarıyla gruplamaz (KMP'de ek olarak tefsir arama kutusu vardır).
- **Sihirbaz 1. adım alanları**: Python `src/gui/project_wizard.py:39-290` kayıt dizini, gruplama modu, kapak seçimi ve canlı kapak önizlemesi sunar; açıklama `MAX_DESCRIPTION_LENGTH` ile sınırlıdır. KMP `SihirbazEkrani.kt:212-242` yalnızca ad ve açıklama sorar (kapak ve kalıcı gruplama defter açıldıktan sonra `DisaAktarSekmesi.kt`'de düzenlenir).
- **Karşılama / Defterler ekranı**:
  - Harici `.tdp` açma (`src/gui/welcome_widget.py:365-369`, `main_window.py:1100-1109`): KMP'de **eksik** (`DefterlerSekmesi.kt:159-228` yalnız depo klasörünü tarar).
  - Proje kartında kapak küçük resmi (`welcome_widget.py:113-206`): KMP'de **eksik** (`DefterlerSekmesi.kt:244-319` yerine açıklama ve ayet özeti gösterir).
  - Kart üç nokta menüsü (`welcome_widget.py:250-294`, `main_window.py:2000-2080`): Python'da 5 öğe (Sil, Son projelerden kaldır, EPUB/PDF/HTML ayrı hızlı çıktı); KMP'de (`DefterlerSekmesi.kt:295-310`) 2 öğe (Hızlı dışa aktar — varsayılan biçimlerle, Sil).
  - Tüm projeyi yeniden indirme (`src/gui/main_window.py:1865-1890`): KMP'de **eksik**.

---

## 2. İndirme, Önbellek ve Ağ Davranışı

### 2.1. İndirme Akışı, Eşzamanlılık, Gecikme ve Yeniden Deneme

- **Eşzamanlılık modeli**: Her iki tarafta da kaynak bazlı paralellik, aynı kaynak içinde sıralı kuyruk (`src/core/downloader.py:1401-1476` vs `cekirdek/Indirme.kt:127-160`).
- **Liste tekilleştirme**: Python (`downloader.py:1359-1405`) yinelenen öğeleri elemez; KMP (`Indirme.kt:103`, `IndirmeGorunumu.kt:113`) `distinctBy { it.anahtar }` ile tekilleştirir.
- **Gecikme (rate-limit)**: İkisinde de varsayılan `2.25–5.25` sn rastgele bekleme, hata sonrası 2 katına çıkma, `not_found` sonrası uzamama (`downloader.py:94, 198-202, 1459-1464` vs `TefsirKaynaklari.kt:73-77`, `Indirme.kt:136, 153-156`). KMP ayrıca sayfa tabanlı kaynakta zaten önbelleğe düşmüş öğelerde beklemeyi GUI'de de tutarlı biçimde atlar (Python GUI işçileri `download_dialog.py:144-153` ve `background_download_manager.py:231-240` `was_cached` atlaması yapmaz).
- **Yeniden deneme (retry)**: Büyük ölçüde aynı (`downloader.py:235-289, 1095-1188` vs `TefsirIndirici.kt:155-187, 223-272`): 404/yönlendirme kalıcı, geçici hatalarda `3s * (i+1)` ile 3 deneme, `html/json_api` dış döngüde 1 sn arayla 3 deneme, `diyanet` 1 deneme (yeniden deneme yok). İki tarafta da circuit breaker ve HTTP 429 `Retry-After` okuma yoktur.
- **Önbelleğe yazma sonrası disk doğrulaması**: Python (`downloader.py:1181-1197`) `save_to_cache` sonrası `_verify_cached` ile diski tekrar doğrular, başarısızsa yeniden dener. KMP (`Indirme.kt:195-207`) atomik yazma + `IOException` yakalama ile yetinir, yazma sonrası disk doğrulaması/yeniden deneme yapmaz.
- **Önbellek tarama fazı I/O maliyeti**: Python (`downloader.py:1369-1376`) `is_not_found_file()` içinde yalnız `<= 256` bayt dosyaları okur. KMP (`Indirme.kt:112-117`) işaretçi olmayan her dosya için `onbellek.oku()` çağırarak tüm dosyayı belleğe okuyup `gecersizIcerik` kontrolü yapar; büyük defterlerde daha yüksek disk I/O oluşturur.
- **Karakter kodlaması**: Python (`downloader.py:23-50`) kaynakta verilen herhangi bir Python codec'ini kullanabilir; KMP (`Kodlama.kt:17-24`) yalnızca 5 sabit kodlamayı (`utf-8`, `windows-1254`, `iso-8859-9`, `windows-1256`, `latin-1`) destekler, bilinmeyenlerde UTF-8'e düşer.

### 2.2. İptal, Duraklatma, Kuyruk ve Yeniden İndirme

- **İptal ve Duraklatma/Devam Etme**:
  - Python: `DownloadManager._interruptible_sleep` (`downloader.py:746-756`), `safe_get` her 64 KB parçada `cancel_check()` (`net_guard.py:147, 175`), `DownloadDialog` iptal (`download_dialog.py:313-344`), `BackgroundDownloadManager` iptal + duraklat/devam et + çalışan kuyruğa öğe ekleme (`background_download_manager.py:242-252, 557-600`).
  - **KMP'de eksik / bağlı değil**: `IndirmeYoneticisi.indir` (`Indirme.kt:101`) `iptalIstendi` parametresi alsa da `IndirmeIsi.indir`/`yenidenDene` (`IndirmeGorunumu.kt:118, 129`) ve `TefsirIndirici.hamIndir` (`TefsirIndirici.kt:166`) bu parametreyi hiç geçirmez. Arayüzde (`IndirmeGorunumu.kt`, `EksikIndirmeUyarisi.kt`) kullanıcıya sunulan **İptal** veya **Duraklat/Devam Et** düğmesi ve çalışan indirmeye öğe ekleme yoktur.
- **Güvenli yeniden indirme (Stash/Restore) vs Hata alanları yeniden deneme**:
  - Python (`src/gui/main_window.py:1825-1903`): Tek ayet veya tüm proje için eski önbelleği `.yedek` olarak kenara alıp (`stash_cached`) başarısızlık/iptalde geri yükler (`restore_stashed`).
  - **KMP'de farklı / karşılıklı eksik**: KMP'de stash/restore ve mevcut önbelleği zorla yeniden indirme **eksiktir**; buna karşılık KMP'de yalnızca hata alanları (bulunamayanları atlayarak) tek tuşla tekrar deneyen `"Hata alanları yeniden dene"` düğmesi vardır (`Indirme.kt:80, 165-176`, `IndirmeGorunumu.kt:227-230`).
- **Önbellek toplu bakım (`audit_alignment` ve `purge_invalid`)**: Python (`downloader.py:1238-1328`, `cache.py:271-285`) quran.com hiza denetimi ve altafsir geçersiz kayıt temizliği sunar. KMP'de **eksik** (indirme anındaki `jsonHizala` `TefsirIndirici.kt:380-397` vardır).

### 2.3. Önbellek Yönetimi (`src/core/cache.py` vs `Onbellek.kt`)

- **Boş / yalnız boşluk içeren dosya kontrolü**: Python (`cache.py:34-51`) `<= 256` bayt dosyada `strip()` kontrolü yapar. KMP (`Onbellek.kt:72-77`) yalnız `size > 0L` bakar; sadece boşluk içeren dosya "önbellekte var" sayılır.
- **Altafsir (`005`) 40 KB şüpheli boyut eşiği (`SUSPICIOUS_CONTENT_SIZE`)**: Python (`cache.py:19, 253-262`) `005` için 40 KB üstünü tam sayfa sanıp geçersiz sayar. KMP (`TefsirKaynaklari.kt:49`) yalnız kesin işaret cümlelerine bakar; **40 KB boyut eşiği eksiktir**.
- **Önbellek temizleme ve boyut hesabı**: Python (`cache.py:54-87, 319-342`) yalnız `sources/<id>/tefsirs/` altındaki `.html`/`.htm`/`.yedek` dosyalarını sembolik bağları atlayarak siler, yerel kaynakta silme yapmaz. KMP (`Onbellek.kt:131-164`) `sources/` altında özyinelemeli tüm `.html`/`.htm` dosyalarını siler, `.yedek`/`.yaziliyor` artıklarını temizlemez, sembolik bağ atlaması ve `kaynagiTemizle` içinde yerel kaynak koruması yoktur. UI'da kaynak bazlı temizleme de yoktur (`AyarlarSekmesi.kt:277-288`).
- **Önbellek dizini değiştirme, taşıma ve yazma hatası yedeği (fallback)**: Python (`cache.py:177-187`, `cache_move_dialog.py`, `cache_move_progress_dialog.py`, `settings_dialog.py:371-425`) önbellek dizinini değiştirme/taşıma ve yazılamayan dizinde otomatik fallback sağlar. KMP'de (`UygulamaKapsayici.kt:84`, `AyarlarSekmesi.kt:252-288`) önbellek dizini sabittir, taşınamaz ve fallback dizini **eksiktir**.

### 2.4. Ağ Güvenliği, HTTP İstemcisi ve Hata Sınıflandırması

- **`verify_ssl` / `sslDogrula` parametresinin uygulanması (kritik fark)**: Python (`net_guard.py:128, 151`) `verify_ssl` değerini gerçekten uygular. KMP (`KtorHttpIstemcisi.kt:20-24`, `Ag.android.kt:25-33`, `Ag.masaustu.kt:21-29`) `sslDogrula` parametresini imzada alır ama **hiç kullanmaz** (her zaman SSL doğrular).
- **Oturum (Session) ve Çerez (Cookie) kalıcılığı**: Python (`downloader.py:183-196`) thread başına `requests.Session()` ile çerezleri korur. KMP (`KtorHttpIstemcisi.kt:19-66`) `HttpCookies` / `CookieJar` yapılandırmadığı için **çerezler istekler arasında saklanmaz**.
- **Zaman aşımı ve gövde akışı**: Python (`net_guard.py:128, 172-186`) `timeout=(10, 30)`, toplam sınır yok, 64 KB akışta `cancel_check()`. KMP (`KtorHttpIstemcisi.kt:31-32, 60-64`, `Ag.kt:266-276`) ek olarak `requestTimeoutMillis = 120_000` (2 dk toplam sınır) uygular; `iptalIstendi` yalnız yönlendirme döngüsü başında kontrol edilir.
- **DNS hatası, çevrimdışı ayrımı ve NAT64 IPv6**: Python (`net_guard.py:58-63, 110-113`) DNS çözümleme hatasını `BlockedRequestError` olarak sınıflandırıp yeniden denemez ve NAT64 `64:ff9b::/96` istisnası yoktur. KMP (`Ag.kt:221-227, 281-292`, `AgHataCevirici.kt:19-38`, `Ag.android.kt:40-81`) DNS hatasını ağ hatası olarak ayırır, Android `ConnectivityManager` ile `BaglantiYok` / `SunucuyaUlasilamadi` ayrımı yapar ve NAT64 IPv6 önekini destekler (KMP'de iyileştirme).

### 2.5. İndirme Arayüzü, Toplu İndirme ve Dışa Aktarma Öncesi Akış

- **Topluca tefsir indirme (`BulkDownloadDialog`)**: Python (`src/gui/bulk_download_dialog.py:11-61`, `settings_dialog.py:301-320`) proje açmadan toplu indirme sunar. KMP'de **eksik**.
- **Global arka plan indirme yöneticisi ve 3 sekmeli canlı kütük penceresi**: Python (`background_download_manager.py:292-617`, `download_status_widget.py`, `background_download_detail_dialog.py`, `download_log_tabs.py`) uygulama çapında tek yönetici, durum çubuğu göstergesi ve 3 sekmeli (İndirilenler/Bulunamayanlar/Hatalar) canlı kütük diyaloğu sunar. KMP'de her `DefterModeli` kendi `IndirmeIsi`'ni tutar (defter ekranından çıkılınca iptal olur) ve canlı 3 sekmeli pencere yerine özet kartı (`IndirmeGorunumu.kt:185-236`) vardır.
- **Hatalı indirme sonrası dışa aktarmayı engelleme (kritik davranış farkı)**: Python (`background_download_manager.py:467-474`) kuyruktaki dışa aktarmayı indirmede hata veya iptal varsa `queued_export_blocked` ile durdurur. KMP'de `DefterModeli.disaAktar(onceIndir = true)` (`DefterModeli.kt:324-336`) yalnızca `indirme.durum !is IndirmeDurumu.Bitti` kontrolü yapar; indirme **hata alan öğelerle** bitse bile `IndirmeDurumu.Bitti` olduğundan dışa aktarmayı engellemeden başlatır.

---

## 3. Okuma Ekranı, Çoklu Sekme, Panel Yönetimi, Tema, Kontrast ve Kısayollar

### 3.1. İçerik İşleme ve Render Farkları

- **Render motoru**: Python `QWebEngineView` (JS/uzak erişim/WebGL/pano kapalı, `src/gui/reader_panel.py:37-75`); KMP yerli Compose `LazyColumn` + `OkumaBicimleyici` (`OkumaSekmesi.kt:284-339`, `OkumaBicimleyici.kt:39-175`).
- **Okuma ekranında Arapça çeviriyazı (transliterasyon)**: Python (`reader_panel.py:102`) okuma ekranında `transliterate_arabic()` uygular. **KMP'de okuma ekranında eksik**: `ArapcaCeviriYazi` yalnızca `EpubUretici.kt:67` ve `HtmlUretici.kt:35` içinde çağrılır, `OkumaBicimleyici.kt:60-63` içinde çağrılmaz.
- **Zengin HTML öğeleri (tablo, satır içi görsel, `<hr>`, arka plan rengi)**: Python `QWebEngineView` ile doğal destekler (`reader_panel.py:92-119`, `html_processor.py:130-135`). KMP `OkumaBicimleyici.kt:21, 32-33, 40-44, 96-117` yalnız paragraf/başlık/alıntı/liste ile kalın/eğik/altı çizili/yazı rengini aktarır; **tablolar düz metne düşer, `<img>`, `<hr>` ve arka plan renkleri gösterilmez**.
- **Karşılama ekranında proje kapağı**: Python (`reader_panel.py:121-186`) sekme yokken proje kapağını gösterir. KMP (`OkumaSekmesi.kt:124-134`) boş durum + "İlk bölümden başla / Ağacı aç" gösterir, kapak göstermez.
- **Kaydırma pozisyonu koruma**: Python (`reader_panel.py:322-336`) her sekme kendi `WebReaderWidget` örneğinde yaşadığı için sekmeler arası geçişte kaydırma pozisyonu korunur. **KMP'de eksik** (`OkumaSekmesi.kt:296`): Sekme bazlı `LazyListState` tutulmadığı için sekme/bölüm değişince kaydırma başa döner.
- **Önceki / Sonraki bölüm gezinmesi**: Python okuma panelinde yok; **KMP'de fazladan var** (`OkumaSekmesi.kt:236-237`, `DefterModeli.kt:173-195`).

### 3.2. Çoklu Sekme ve Panel Yönetimi

- **Sekme açma davranışı**: Python (`reader_panel.py:280-336`) normal tıklamada aktif sekmenin üzerine yazar, yeni sekme sağ tık/sürükleme iledir. KMP (`DefterModeli.kt:142-146`) ağaç tıklamasında her zaman yeni sekme açar (aynı öğe açıksa ona geçer).
- **Sekme sürükleyerek sıralama ve paneller arası taşıma**: Python (`src/gui/widgets/tab_widget.py:10-56, 76, 122-200`, `reader_panel.py:249-270`) destekler. **KMP'de eksik**.
- **Çoklu panel sayısı, bölme yönü ve splitter**:
  - Python (`reader_panel.py:198-201, 346-358, 413-588`, `main_window.py:237, 305, 410-450, 734-757`): 1, 2 veya **3 bağımsız panel**, **yatay veya dikey** bölme, **sürüklenebilir `QSplitter`**, aktif panel çerçeve vurgusu (`3px/1px`), panel başına ayrı sekme listesi.
  - **KMP'de kısmi** (`OkumaSekmesi.kt:139-161, 188-198`, `OkumaDurumu.kt:10-50`): Geniş ekranda en fazla **2 yan yana (yatay)** eşit 50/50 panel; sağ panelde `IkinciPanelSecici` (`FilterChip`) ile tek sekme seçilir. **3. panel, dikey bölme, sürüklenebilir splitter, aktif panel vurgusu ve panel başına bağımsız sekme listesi eksiktir** (`.tdp` `ui_state.panels` okunurken 3. panel ve panel listeleri tek havuzda düzleştirilir).
- **Tam ekran okuma modu (F11 / ESC + toast)**: Python (`src/gui/main_window.py:481-488, 614-692`) destekler. **KMP'de eksik**.

### 3.3. Arama, Yazı Tipi, Tema ve Kontrast Koruması

- **Okuma metni içi arama (`Ctrl+F`)**: Hem Python'da hem KMP'de **yok**.
- **Yazı tipi ve boyutu**: Python okuma ekranında sabit CSS (`Georgia, serif`, Amiri Arapça `1.2em`, `src/gui/themes.py:452-489`). **KMP'de fazladan var**: `0.8x–2.4x` büyütme/küçültme ve `VARSAYILAN / TIRNAKLI / SISTEM` yazı tipi seçimi (`OkumaSekmesi.kt:238-239`, `OkumaYazisi.kt:15-42`, `Ayarlar.kt:32-33`).
- **Tema**: Python Koyu/Açık Catppuccin (`src/gui/themes.py:4-496`). KMP Koyu/Açık/Sistem + Android 12+ Dinamik Renk + Yüksek Kontrast Material 3 (`Tema.kt:10-64`, `Renk.kt:16-170`).
- **Kontrast koruması (`color_adjuster.py` vs `KontrastKoruma.kt`)**:
  - Çekirdek algoritma (HLS parlaklık sıkıştırma `min_lightness=0.65`, `max_bg_lightness=0.25`, 148 CSS renk adı) birebir porttur (`src/utils/color_adjuster.py:28-260` vs `renk/KontrastKoruma.kt:23-241`).
  - **KMP'de açık tema renk farkı**: `OkumaBicimleyici.kt:62, 113, 135-147` içindeki `renkCoz` yalnızca `rgb/rgba/#hex` çözer; dolayısıyla **açık temada** (`KontrastKoruma` devreye girmediğinde) kaynak HTML'deki isimli CSS renkleri (örn. `color: darkred`) `null` döner ve uygulanmaz. Ayrıca arka plan renkleri bilerek uygulanmaz.

### 3.4. Kopyalama, Yok Sayma ve Klavye Kısayolları

- **Kopyalama**: Python `QWebEngineView` (`reader_panel.py:37`) hem zengin HTML hem düz metin kopyalar. KMP (`OkumaSekmesi.kt:295`) `SelectionContainer` ile yalnız **düz metin** kopyalar; HTML kopyalama ve özel bağlam menüsü **eksik**.
- **Okuma ekranından yok sayma**: Python'da okuma panelinde yok sayma düğmesi yoktur (ağaç sağ tıkından yapılır); **KMP'de fazladan var** (`OkumaSekmesi.kt:240-256`, `LiveRegionMode.Polite` uyarı bandı). Buna karşılık tüm sureyi veya diğer tefsirleri yok sayma KMP arayüzünde **eksik**.
- **Klavye kısayolları ve panel odak geçişi**:
  - Python (`src/gui/main_window.py:357, 361, 371, 392, 484, 494, 501, 637, 773-792`, `reader_panel.py:401-410, 449-451, 615-668`): `Ctrl+N`, `Ctrl+O`, `Ctrl+S`, `Ctrl+Q`, `F11`, `ESC`, `F6`/`Shift+F6` ile panel odak geçişi ve ekran okuyucu duyurusu (`QAccessibleAnnouncementEvent`).
  - **KMP'de eksik**: Hiçbir `onKeyEvent`/`onPreviewKeyEvent` klavye kısayolu ve `F6` panel odak geçişi tanımlı değildir (yalnız mobil sistem geri tuşu `GeriTusu` işlenir; buna karşılık Compose semantik erişilebilirlik özellikleri güçlüdür).

---

## 4. Dışa Aktarma, Hızlı Belge, Yönlendirme Taraması, Ayarlar, Kaynaklar, Güncelleme ve CLI

### 4.1. Dışa Aktarma ve Hızlı Belge

- **EPUB / HTML / PDF çekirdek üretimi**: Birebir port (`src/core/exporter.py`, `src/exporters/*`, `src/utils/arabic_transliterator.py` vs `disaaktarma/*`, `kapak/*`).
- **PDF motoru ve masaüstü PDF eksiği**: Python WeasyPrint (`src/exporters/pdf_exporter.py:19-79, 82-388`) ile her platformda PDF üretir. KMP yalnız Android'de WebView + `PrintDocumentAdapter` (`AndroidPdfUretici.kt:49-260`) ile PDF üretir; **masaüstü hedefinde (`masaustuMain`) PDF basıcısı yoktur** (`Platform.kt:49`, `DisaAktarici.kt:83` hata fırlatır).
- **Tekrar eden ayetleri birleştirme (`merge_repeats`) seçeneği**: Python'da GUI (`src/gui/export_dialog.py:132-135, 304`) ve CLI (`src/cli.py:1459-1463`) üzerinden kapatılabilir. KMP'de çekirdek (`IcerikDuzenleyici.kt:94`) desteklese de `DisaAktarici.kt:54` her zaman `true` gönderir, **UI seçeneği eksik**.
- **EPUB `include_toc` (İçindekiler) proje ayarı**: Python (`src/exporters/epub_exporter.py:67-69, 120-121`) proje/seçenekten okur. KMP'de `EpubSecenekleri.icindekilerDahil` (`EpubUretici.kt:13`) var ama `Defter.kt:205` (`EpubAyarlari`) içinde alanı yok ve `DisaAktarici.kt:70` her zaman `true` gönderir.
- **Üzerine yazma onayı ve son kullanılan biçimin projeye kaydedilmesi**: Python (`src/gui/export_dialog.py:98-103, 279-295, 330-338`) hedef dosya varsa onay sorar ve `last_format`'ı projeye kaydeder. KMP'de (`DisaAktarici.kt:67-89`, `DisaAktarSekmesi.kt:87`) **eksik**.
- **Otomatik kapakta proje içi `font.ttf` ve sistem font dizini arama**: Python (`src/utils/cover_generator.py:82-137`) `proje/font.ttf` > Amiri > sistem fontları sırasıyla arar. KMP (`DisaAktarici.kt:111-118`, `Kapak.android.kt:21-29`) yalnız paketli Amiri ve platform `SERIF` kullanır.
- **Hızlı Belge (QuickDoc)**:
  - Python: `src/gui/project_wizard.py:920-1099` (`QuickDocWizard`) ile çok adımlı sihirbaz (format, gruplama, kayıt dizini, ayet, tefsir, indirme).
  - KMP: Giriş ekranında ayrı `HizliBelgeSekmesi.kt:80-204` sekmesi (3 adımda Ayet -> Tefsir -> Biçim/Ad, çoklu biçim seçimi, `Hizli-Belgeler/<ad>/` altına üretim ve üretilen belgeler listesi). KMP'de ayrıca **aynı anda çoklu biçim üretimi**, **dışa aktarma iptali**, **arka plan bildirimi** ve **uygulama içinden Aç/Paylaş** özellikleri Python'a göre fazladır (`DisaAktarmaSecenekleri.kt:42-60`, `DisaAktarmaIsleri.kt:26-35`, `Platform.kt:55-62`).

### 4.2. Yönlendirme Taraması (Crossref)

- **Tarama motoru**: Birebir port (`src/core/crossref_detector.py:11-392` vs `yonlendirme/YonlendirmeTaramasi.kt:16-330`, `YonlendirmeUygulama.kt:15-116`). Arka plan tarama, genişletilmiş tarama, yoksayılanları gösterme ve ekle/kaldır/yoksay KMP'de mevcut (`DefterModeli.kt:350-425`, `DefterBilgiSekmesi.kt:233-376`).
- **Proje bazlı yönlendirme arama kelimesi düzenleme UI'ı**: Python (`src/gui/crossref_dialog.py:101-137, 291-307`) kaynak bazlı kelime kutuları sunar. KMP'de `Defter.yonlendirmeKelimesiAyarla` (`Defter.kt:140`) çekirdekte var ama **UI'da eksik**.
- **Uygulama geneli yönlendirme arama kelimeleri (`app_keywords`)**: Python (`src/gui/settings_dialog.py:132-161, 434-446`, `crossref_detector.py:166, 313-318`) destekler. KMP'de `Ayarlar.kt`'de alan yok, `DefterModeli.kt:385` boş harita ile tarar (**eksik**).
- **Geniş bağlam (300 karakter) gösterimi**: Python (`crossref_dialog.py:190-196, 277-289`) `ref.context` gösterir. KMP çekirdekte `baglam` üretse de `DefterBilgiSekmesi.kt:370` yalnız 40 karakterlik `r.parca` gösterir (**UI'da eksik**).
- **Şüpheli atıf sebep detayı (`dipnot` / `kitap_adi` / `cilt_sayfa`)**: Python (`crossref_dialog.py:408-411`) sebebe özel açıklama verir; KMP (`DefterBilgiSekmesi.kt:356, 369`) tek genel `"Şüpheli atıf"` etiketi gösterir (**kısmi**).

### 4.3. Uygulama ve Proje Ayarları

- **Uygulama ayarlarında Python'da olup KMP'de olmayanlar** (`src/gui/settings_dialog.py` vs `AyarlarSekmesi.kt`, `Ayarlar.kt`):
  - Güncelleme denetimi (`check_updates`, `settings_dialog.py:70-76`)
  - Serbest önbellek dizini seçimi ve taşıma (`settings_dialog.py:79-94, 346-423`) — KMP'de yerine Android Telefon/Hafıza Kartı seçimi ve SHA-256 doğrulamalı `DefterTasiyici` var (`AyarlarSekmesi.kt:252-276`, `DefterTasiyici.kt:30-100`).
  - Toplu tefsir indirme (`settings_dialog.py:100-102, 299-342`)
  - Uygulama geneli yönlendirme kelimeleri (`settings_dialog.py:132-161`)
  - Varsayılan proje dizini (`default_project_dir`, `settings_dialog.py:163-173`)
- **Uygulama ayarlarında KMP'de fazladan olanlar** (`Ayarlar.kt:27-41`, `AyarlarSekmesi.kt:200-318`): Sistem teması, Material You dinamik renk, yüksek kontrast, okuma yazı boyutu/tipi, varsayılan dışa aktarma biçimleri ve gruplama, uygulama içi dil seçimi (`tr`/`en`/`ar`), ZIP'ten yerel kaynak ekleme, tüm yerleşik kaynak kataloğunu görüntüleme.
- **Proje ayarlarında Python'da olup KMP'de olmayanlar** (`src/gui/project_settings_dialog.py` vs `DefterBilgiSekmesi.kt`, `DisaAktarSekmesi.kt`):
  - Otomatik kapak canlı önizlemesi (`project_settings_dialog.py:49-55, 157-232`) — KMP `DisaAktarSekmesi.kt:94-100, 170-177` yalnız `KapakTuru.OZEL` görselini önizler.
  - Biçim bazlı proje ayarları UI'ı: PDF kapak/içindekiler/yazı boyutu (8–24pt), EPUB kapak, HTML içindekiler/yazı tipi gömme (`project_settings_dialog.py:234-295`) — KMP'de `.tdp` veri modelinde (`Defter.kt:204-213`) var ama **UI'da eksik**.
  - Açıklama karakter sınırı (`MAX_DESCRIPTION_LENGTH`, `project_settings_dialog.py:22-35`).

### 4.4. Kaynaklar

- **Katalog (`kaynaklar.json`, `tefsirler.json`), yerel kaynaklar (`local_sources.py` vs `YerelKaynaklar.kt`) ve ayet bölücü (`ayah_splitter.py` vs `AyetBolucu.kt`)**: Birebir port ve tam uyumlu.
- **Yerel kaynak depolama farkı**: Python (`src/core/local_sources.py:48-304`) kullanıcının diskindeki klasöre doğrudan işaret eder; KMP (`AndroidPlatformHizmetleri.kt`) klasör veya ZIP seçip uygulama içi `yerel-kaynaklar/` dizinine kopyalar.

### 4.5. Güncelleme, Platform ve Masaüstü Hedefi

- **Uygulama içi güncelleme denetimi ve kurulumu**: Python (`src/core/updater.py:28-301`, `src/gui/update_dialog.py:13-160`, `src/utils/windows_package.py:7-21`) GitHub Releases API, SHA-256 doğrulama, Inno Setup sessiz kurulum ve MSIX/Store tespiti içerir. KMP'de **eksik** (mobil mağaza dağıtımı hedeflendiği için).
- **Masaüstü KMP uygulaması**: `kmp/shared/src/masaustuMain/` altında yalnızca paylaşılan platform bağdaştırıcıları ve testler bulunur; çalıştırılabilir bir `desktopApp` modülü, masaüstü `PlatformHizmetleri` veya masaüstü PDF üreticisi **yoktur**.

### 4.6. Komut Satırı Aracı (`src/cli.py`)

**KMP'de komut satırı aracı (CLI) tamamen EKSİKTİR.** Python `src/cli.py` (1533 satır) aşağıdaki 13 alt komutu ve bayrakları sunar:

1. `new` (`src/cli.py:325-393, 1218-1250`): `--name`, `--ayahs`, `--surah`, `--tafsirs`, `--description`, `--path`, `--grouping`, `--cover`, `--no-download`.
2. `recent` (`src/cli.py:395-410, 1253-1257`): `--json`.
3. `sources` (`src/cli.py:412-425, 1259-1262`): `--json`.
4. `tafsirs` (`src/cli.py:427-464, 1264-1273`): `--source`, `--pinned`, `--language`, `--json`.
5. `kaynak` (`src/cli.py:466-521, 1276-1288`): `listele [--json]`, `ekle --yerel <dizin>`, `sil <id>`.
6. `surahs` (`src/cli.py:523-535, 1290-1293`): `--json`.
7. `pin` (`src/cli.py:537-571, 1296-1305`): `list [--json]`, `add <ids>`, `remove <ids>`.
8. `project` (`src/cli.py:573-758, 1308-1382`): `info`, `set`, `add-ayahs`, `remove-ayahs`, `add-tafsirs`, `remove-tafsirs`, `order`, `ignore`, `unignore`, `download`, `delete [--yes]`.
9. `crossref` (`src/cli.py:829-984, 1385-1415`): `--project`, `--apply`, `--only`, `--no-download`, `--json`, `--include-ignored`, `--ignore`, `--unignore`.
10. `cover` (`src/cli.py:986-994, 1418-1426`): `--project`, `--image`.
11. `export` (`src/cli.py:996-1074, 1429-1463`): `--project`, `--format`, `--output`, `--no-toc`, `--no-cover`, `--no-embed-font`, `--pdf-tema`, `--birlestirme`.
12. `cache` (`src/cli.py:1076-1157, 1466-1485`): `--info`, `--clear`, `--all`, `--tafsirs`, `--surahs`, `--hiza-denetle`, `--temizle-hatali`.
13. `manual` (`src/cli.py:1185-1190, 1488`): `docs/cli-manual.md` kılavuzunu yazdırır (ek genel bayraklar: `--version`, `--cli`).

---

## 5. Öne Çıkan Sessiz / Kritik Davranış Farkları Özeti

1. **İndirme hatası sonrası dışa aktarma durdurulmuyor**: `DefterModeli.kt:324-336` `onceIndir = true` iken indirme hata alan öğelerle bitse bile `IndirmeDurumu.Bitti` sayıp dışa aktarmayı başlatıyor (Python `queued_export_blocked` ile engeller).
2. **`iptalIstendi` KMP arayüzünden hiç geçirilmiyor**: Çekirdekte iptal kancası olsa da UI'da indirme iptal/duraklatma düğmesi yok (`IndirmeGorunumu.kt:118, 129`, `TefsirIndirici.kt:166`).
3. **`sslDogrula` Ktor istemcisinde yok sayılıyor** (`KtorHttpIstemcisi.kt:20-24`) ve **çerezler saklanmıyor**.
4. **Ağaçta gruplama değişimi `.tdp`'ye kaydedilmiyor** (`DefterEkrani.kt:348`) ve **`not_found` kayıtları ağaçta `HAZIR` görünüyor** (`DefterModeli.kt:266-275`).
5. **Okuma ekranında Arapça çeviriyazı (`ArapcaCeviriYazi`) çağrılmıyor** (`OkumaBicimleyici.kt:60-63`), **açık temada isimli CSS renkleri çözülmüyor** (`OkumaBicimleyici.kt:135-147`) ve **sekme kaydırma konumu sıfırlanıyor** (`OkumaSekmesi.kt:296`).
6. **Altafsir (`005`) 40 KB şüpheli boyut eşiği** (`TefsirKaynaklari.kt:49`) ve **boşluk-only önbellek dosyası kontrolü** (`Onbellek.kt:72-77`) KMP'de yok; tarama fazında tüm normal önbellek dosyaları belleğe okunuyor (`Indirme.kt:112-117`).
