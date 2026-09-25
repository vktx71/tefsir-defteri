# Tefsir Defteri - Proje Canli Degisiklik Kayitlari

## 2026-02-13 - Panel Sistemi Ayarlari

**Talep:** Okuma ekranindaki panel sistemi icin iki yeni ayar:
1. Panel bolme sayisi ayari (max 3 bolme)
2. Panellerin yatayda mi dikeyda mi bolunecegini ayarlayan bir ayar

**Durum:** Tamamlandi

**Yapilan Degisiklikler (Guncelleme 1):**
- `src/i18n/tr.py`: Panel ayarlari stringleri eklendi
- `src/gui/settings_dialog.py`: Panel sayisi (1-3) ve bolme yonu (yatay/dikey) ayarlari eklendi
- `src/gui/reader_panel.py`: `set_panel_count()`, `set_panel_orientation()`, `apply_settings()` metodlari eklendi
- `src/gui/main_window.py`: Ayarlar okunarak reader_area'ya uygulanir hale getirildi

**Yapilan Degisiklikler (Guncelleme 2):**
- `src/i18n/tr.py`: Gorunum menusu icin panel sayisi ve yon stringleri eklendi
- `src/gui/main_window.py`:
  - Gorunum menusune "Panel Sayisi" (1, 2, 3) ve "Bolme Yonu" (Yatay, Dikey) alt menuleri eklendi
  - `_set_panel_count()` ve `_set_panel_orientation()` metodlari eklendi
  - `_restore_tabs()` metodu tum paneller icin calisacak sekilde guncellendi
  - Her panelin sekmeleri ayri ayri hatirlanir, bos panelde hosgeldin sekmesi gosterilir
- `src/gui/reader_panel.py`: `get_panel()` ve `get_all_panels()` metodlari eklendi

## 2026-03-06 - Capraz Referans Tespiti

**Talep:** Tefsir metinlerindeki capraz referanslari (ornek: "bkz: 8") tespit eden bir arac. Kaynak bazli anahtar kelime sistemiyle farkli kaynaklarin farkli referans formatlarini destekler. Projede olmayan referans ayetlerinin eklenmesini saglar.

**Durum:** Tamamlandi

**Yapilan Degisiklikler:**
- `config/kaynaklar.json`: `cross_ref_keyword` alani eklendi
- `src/core/crossref_detector.py`: Capraz referans tespit motoru (yeni dosya)
- `src/gui/crossref_dialog.py`: Tarama ve ekleme dialogu (yeni dosya)
- `src/gui/main_window.py`: Araclar menusune "Capraz Referanslari Tespit Et" eklendi
- `src/i18n/tr.py`: Capraz referans stringleri eklendi

## 2026-03-07 - Aktif Panel Vurgusu ve Surukle-Birak

**Talep:** Aktif panelin belirgin bir cerceve ile vurgulanmasi. Agac yapisindan (treeview) bir ayet tefsirini surukle-birak ile bir panele atarak yeni sekmede acabilme. Bos panelde hosgeldin sekmesi otomatik kapanir.

**Durum:** Tamamlandi (test bekleniyor)

**Yapilan Degisiklikler:**
- `src/gui/reader_panel.py`: ReaderPanel'e set_active() metodu, tema bazli accent border (dark: #89b4fa, light: #1e66f5), tree_item_dropped sinyal zinciri
- `src/gui/tree_view.py`: DraggableTreeWidget sinifi (yaprak dugumlerden drag, application/x-tefsir-tree-item MIME tipi)
- `src/gui/widgets/tab_widget.py`: tree_item_dropped sinyali, tree item drop kabulu
- `src/gui/main_window.py`: _on_tree_item_dropped metodu, drop sinyal baglantisi

## 2026-03-07 - Panel Sayisi Projeye Ozgu

**Talep:** Panel sayisi ve yonu proje bazli olmali, uygulama ayarlarindan cikarilmali.

**Durum:** Tamamlandi (test bekleniyor)

**Yapilan Degisiklikler:**
- `src/gui/main_window.py`: Panel sayisi TDP dosyasindan okunur, uygulama ayarlarindan cikarildi
- `src/gui/settings_dialog.py`: Panel ayarlari kaldirildi
- `src/gui/reader_panel.py`: Baslangicta 1 panel

## 2026-03-07 - UI'da "yoksay" ifadesini "listeleme" olarak degistir

**Talep:** Ayet icin "yoksay" kelimesi edebe aykiri olabilir. Olumsuz anlam tasiyan "listeleme" kelimesi kullanilmali. Arka plandaki "ignore" kodlamasi simdilik aynen kalacak.

**Durum:** Tamamlandi (test bekleniyor)

**Yapilan Degisiklikler:**
- `src/i18n/tr.py`: Tum "yoksay" iceren UI metinleri "listeleme" olarak degistirildi

## 2026-04-02 - Arka Plan Indirme Sistemi

**Talep:** Proje olusturma sihirbazinda indirme asamasi kalkacak. Proje olusturulunca veya acilinca eksik ayetler arka planda indirilecek. Kullanici beklemeden projeyi hemen kullanabilecek.

**Detaylar:**
1. Proje olusturma sihirbazinda 4. adim (indirme) kaldirilacak
2. Proje olusturulduktan/acildiktan sonra arka planda otomatik indirme baslayacak
3. Status bar'da ilerleme gosterilecek (tiklanabilir)
4. Detayli indirme penceresi modeless olacak (X'e tiklarsa gizlenir, indirme devam eder)
5. Export sirasinda indirme devam ediyorsa, export kuyruga alinacak ve indirme bitince otomatik baslatilacak
6. Ilk kez proje acildiginda kucuk tooltip gosterilecek
7. Hizli dokuman olusturma degismeyecek (indirme adimi kalacak)

**Durum:** Devam ediyor

**Yapilacak Degisiklikler:**
- Yeni dosya: `src/gui/background_download_manager.py` - Arka plan indirme yoneticisi
- Yeni dosya: `src/gui/download_status_widget.py` - Status bar widget (tiklanabilir)
- `src/gui/project_wizard.py`: DownloadPage sinifi kaldirilacak, 3 adima inecek
- `src/gui/main_window.py`: Arka plan indirme entegrasyonu, status bar widget
- `src/gui/export_dialog.py`: Export kuyruga alma mekanizmasi
- `src/gui/download_dialog.py`: Modeless yapabilmek icin duzenleme
- `src/i18n/tr.py`: Yeni stringler

## 2026-07-03 - Ayet Bolme ve Indirme Iyilestirmeleri

**Talep:**
1. Bazi kaynaklarda (orn. Omer Nasuhi Bilmen / tahavi.com) her ayet icin surenin tamami geliyor; Secde 7-9 istenirken 30 ayetin tamami gorunuyordu. Yazilimsal cozum istendi.
2. Ayarlar > Tefsirleri Indir bolumunde sabitlenmis tefsirler ustte gelsin, secilerek indirilsin.
3. Genel proje incelemesi ve gorulen sorunlarin duzeltilmesi.

**Durum:** Tamamlandi (manuel test bekleniyor)

**Yapilan Degisiklikler:**
- src/utils/ayah_splitter.py (yeni): "N. Ayet" basliklarina gore icerigi ayet bolumlerine ayirir. Aralikli basliklar (7-9. Ayet) ve kaynak yazim hatalari (81. Ayet -> 8) desteklenir.
- src/core/downloader.py: page_based kaynaklarda sure bir kez indirilir, tum ayetler kendi bolumleriyle onbellege yazilir.
- src/core/cache.py: Eski onbellekteki cok ayetli icerik okuma aninda bolunup onarilir (yeniden indirme gerekmez).
- src/gui/bulk_download_dialog.py: TafsirPinListWidget kullanimi - sabitliler ustte ve varsayilan secili.
- src/exporters/epub_exporter.py: Bolunmus xhtml parcalarinda baslik yalnizca ilk parcada (to-do.md sorunu).

## 2026-07-03 - Kaynak Denetimi (tum ayetler sorunu)

**Talep:** tahavi.com disindaki kaynaklarda da tum ayetlerin gelip gelmedigi kontrol edilsin.

**Bulgular:**
- 001, 002, 003, 007: ayet bazli, temiz.
- 005 (Altafsir) ve 006 (Quran.com): birkac ayetlik grup tefsiri (normal uygulama, icerikler kucuk). Dokunulmadi.
- 008 (englishtafsir.com): secici sitede yok, kaynak hic calismamis; ayet numaralari sayfada isaretli olmadigi icin bolme de mumkun degil.

**Yapilan:**
- kaynaklar.json: 008 enabled=false, gerekce not alanina yazildi.
- tafsir_pin_list: devre disi kaynaklarin tefsirleri secim listelerinde gizlenir (enabled filtresi ilk kez isler hale geldi).

**Durum:** Tamamlandi

## 2026-07-03 - Mezhep Bilgisi ve 008 Kaynaginin Kaldirilmasi

**Talep:**
1. Tefsirlerin itikadi ve ameli mezhebi tefsir adindan sonra parantez icinde gosterilsin.
2. englishtafsir.com (008) sadece Mevdudi tefsiri verdigi icin kaynak tamamen kaldirilsin (kullanici karari: Mevdudi itibar edilecek bir tefsir degil).

**Durum:** Tamamlandi (manuel test bekleniyor)

**Yapilan Degisiklikler:**
- config/kaynaklar.json: 008 kaynagi tamamen kaldirildi.
- config/tefsirler.json: 008-001 kaldirildi; kalan 58 tefsire "itikad" ve "amel" alanlari eklendi.
- src/utils/text_utils.py: mezhep_label() yardimcisi.
- src/gui/widgets/tafsir_pin_list.py ve src/gui/tree_view.py: etiketler "Ad (itikad, amel) (Kaynak)" bicimine guncellendi.

**Mezhep Bilgisi Notlari:**
- Siralama: once itikadi, sonra ameli mezhep.
- Taberi: kendi mezhebinin (Ceririyye) kurucusu, "mustakil" yazildi.
- Sevkani: Zeydi kokenli, ictihada yonelmis; "mustakil (Zeydi kokenli)".
- Tenvirul-Mikbas: Ibn Abbas rivayeti derlemesi (derleyen Firuzabadi, Safii); itikad alani bos birakildi.
- Tantavi: Ezher gelenegi geregi Es'ari; sahsi fikih mezhebi kaynaklarda net degil, amel alani bos.
- Maverdi: Es'ari yazildi; bazi gorusleri Mutezile'ye yakin bulunur (tartismali).
- Ibnu'l-Cevzi: Hanbeli fakih; itikadda tesbihe karsi tevilci cizgide, "Eseri" yazildi.
- Kur'an Yolu ve el-Muyesser: heyet calismasi.

## 2026-07-03 - Ehl-i Sunnet Disi Itikad Isareti

**Talep:** Onemli olan Ehl-i Sunnet tefsirleri ve onlarin kabul ettigi mustakil tefsirler. Itikadi Ehl-i Sunnet disinda olanlar (Sii, Mutezile, Vahhabi/Selefi) acikca belirtilmeli. Ornek: Ibn Teymiyye amelde Hanbeli ama itikadda Maturidi/Es'ari degil.

**Durum:** Tamamlandi

**Yapilan:**
- text_utils.mezhep_label(): itikadi EHLI_SUNNET_ITIKAD kumesinde (Maturidi, Es'ari, Eseri, Ehl-i Sunnet) olmayanlar "itikadda X - Ehl-i Sunnet disi, amelde Y" bicimiyle isaretlenir.
- Su an isaretlenenler: Ibn Teymiyye, Sevkani, Sa'di, el-Muyesser (dordu de Selefi itikadli).
- 5 yeni test (136/136 gecti).

## 2026-07-03 - Thread Kapanis Cokmesi Duzeltmesi

**Talep:** Ayarlardan toplu tefsir indirmesi sirasinda Iptal'e basinca uygulama coktu: "QThread: Destroyed while thread is still running" (SIGABRT). Diger threadlerde de ayni sorun var mi bakilsin.

**Bulgular (denetim):**
- download_dialog: Iptal, thread'i beklemeden dialogu kapatiyordu (cokme burada).
- export_dialog: Iptal/Escape ayni gizli cokmeye sahipti.
- crossref_dialog: Kapat/Escape tarama thread'ini beklemiyordu.
- cache_check_dialog ve cache_move_progress_dialog: Escape ayni risk (taşimada dosya kaybi riski de var).
- background_download_manager: saglamdi (durdururken bekliyor).
- Ek sorun: indirici cok sayfali kaynaklarda (tahavi) sayfa arasi 3-7 sn uykuda iptali kontrol etmiyordu; iptal dakikalarca surebilirdi.

**Yapilan:**
- downloader: download_ayah'a cancel_check parametresi; sayfalama dongusu ve uyku kesilebilir (_interruptible_sleep). Iptalde eksik birlesik icerik onbellege yazilmaz.
- download_dialog: Iptal/Escape/X thread'e iptal iletir, "Iptal ediliyor..." gosterir, worker bitince kapanir.
- export_dialog ve crossref_dialog: done() override ile kapanmadan once worker beklenir.
- cache_check ve cache_move dialoglari: islem surerken Escape yoksayilir.
- background_download_manager: cancel_check baglantisi (daha hizli iptal).
- 2 yeni test + offscreen iptal simulasyonu (138/138 gecti).

**Durum:** Tamamlandi (manuel test bekleniyor)

## 2026-07-08 - Test Tekillestirme ve Koyu Tema Arka Plan Filtresi

**Talep:**
1. Test onerisinin uygulanmasi: pytest tek test kapisi olsun, eskimis run_tests betikleri ve dagitik test belgeleri kaldirilsin.
2. README beklesin (proje bitince yazilacak, kullanici karari).
3. Diger duzenleme onerileri uygulansin (hot-fix.md, eskimis targets kayitlari).
4. Koyu tema renk filtresi yetersizse guncellensin.

**Durum:** Tamamlandi (renk filtresi icin manuel test bekleniyor)

**Yapilan Degisiklikler:**
- run_tests.py, run_tests_full.py, README_TESTS.md, TEST_INDEX.md, TEST_STRATEGY.md, TEST_RESULTS.md silindi; yerine TESTING.md.
- src/utils/color_adjuster.py: Filtre ozellik turune duyarli hale geldi.
  Onceki surum TUM renkleri aciyordu; kaynaktan acik zemin gelirse
  acilan yazi zeminde kayboluyordu. Artik yazi renkleri acilir
  (min_lightness=0.65), arka plan renkleri koyulasir (max_bg_lightness=0.25).
  Eski usul bgcolor ozelligi de islenir. font-family gibi renk tasimayan
  ozelliklere ve a:hover gibi secicilere dokunulmaz.
- src/gui/reader_panel.py: yeni max_bg_lightness parametresi kullanimi.
- tests/test_color_adjuster.py: 17 yeni test (155/155 gecti).
- ai-box/hot-fix.md olusturuldu; targets.txt eskimis kayitlari guncellendi.

## 2026-07-08 - Ajan Uyumlu CLI Genisletmesi

**Talep:** CLI gelistirilsin; bir yapay zeka ajani (orn. Telegram botuna
bagli) terminal komutlariyla tefsir projesi olusturabilsin. Gereksinimler:
proje olusturma (ayarlariyla birlikte), tefsir ekleme/cikarma, capraz
referans kontrolu, sabit tefsir listesi yonetimi (ekle/cikar/gor),
kaynak ve tefsir listeleri, kapak ayari (otomatik olusturma dahil),
tum komutlari aciklayan bir kilavuz. Varsayilan proje yeri
Belgeler/Tefsir Defteri Projeleri; komutta baska yer belirtilebilmeli.

**Durum:** Tamamlandi (manuel test bekleniyor)

**Yapilan Degisiklikler:**
- src/cli.py bastan genisletildi: sources, tafsirs, surahs, pin,
  project (9 alt komut), crossref, cover, manual komutlari eklendi.
- Ortak ayet belirtimi: "1;2:255;112:1-4" bicimi, dogrulamali.
- new: --grouping, --cover, --no-download, --path; --tafsirs bos
  birakilirsa sabit liste kullanilir.
- export: --output, --no-toc, --no-cover artik islevsel.
- CLI ayarlardaki cache_dir'i kullanir (GUI ile ortak onbellek).
- load_pinned/save_pinned file_utils'e tasindi (CLI PyQt6 gerektirmez).
- docs/cli-manual.md: ajan is akisi ornekli kapsamli kilavuz.
- Liste komutlarinda --json ciktisi (ajan entegrasyonu icin).

## 2026-07-09: CLI Proje Silme ve Hosgeldin Ekrani Temizligi

- CLI'a proje silme ozelligi eklensin (project delete).
- Hosgeldin ekrani silinmis (diskte olmayan) projeleri hic listelemesin;
  tiklaninca "dosya bulunamadi" hatasi veriyordu.

## 2026-07-09: Son Projeler Senkronu ve Paralel İndirme

- CLI'da oluşturulan projeler GUI'nin son projeler listesinde görünsün;
  iki taraf da aynı son projeler kaydını kullansın. CLI'dan son projeler
  listelenebilsin.
- İndirme sistemi kaynak bazında paralel çalışsın: her kaynak kendi
  indirme kuyruğunu kendi bekleme süresiyle işlesin, kaynaklar
  birbirini beklemesin. Bot algılamasına karşı kaynak içi bekleme korunur.
- CLI aynı ayarları ve önbellek (kaynak) dizinini kullanmalı; CLI'dan
  indirme ve paralel indirme yapılabilmeli.

## 2026-07-10: GUI indirme dialogu paralel calismiyor (hata bildirimi)
Kaynak bazinda paralel indirme ozelligi eklenmisti; ancak GUI'deki
DownloadDialog (ayarlar, disa aktarma, ana pencere, proje sihirbazi
tarafindan kullanilan DownloadWorker) hala eski seri donguyle indiriyordu.
DownloadWorker da kaynak basina bir thread ile paralel hale getirildi.

## 2026-07-10: tahavi.com (004) indirme guvenilirligi ve ayet bolme
- Eski sablonlu surelerde (Taha, Bakara) ayet basliklari olmadigi icin
  bolme calismiyor, her ayete tum sure metni yaziliyordu. Ayet sinirlari
  artik numarali basliklardan veya numarali meal paragraflarindan da
  tespit ediliyor; hicbir strateji tutmazsa eski davranis korunuyor.
- 403/429 ve gecici hatalarda artan bekleme ile yeniden deneme eklendi.
- Istekler arasi bekleme artik hata durumunda da (iki kat) uygulaniyor.
- Sayfali indirmede ara sayfa hatasi kismi icerigi basari saymiyor;
  eksik icerik onbellege yazilmiyor.

## 2026-08-01 - Paylasilabilirlik ve Guvenlik Incelemesi

**Talep:** Projenin baskalariyla paylasilmadan once genel ve guvenlik
odakli olarak incelenmesi, bulgularin kalici bir rapora yazilmasi.

**Durum:** Inceleme ve rapor tamamlandi; bulunan sorunlar duzeltme bekliyor.

**Yapilan:**
- Kaynak kod, yapilandirma, kurulum, bagimlilik ve gizli veri yuzeyleri incelendi.
- 204 otomatik test ile derleme ve yapilandirma kontrolleri gecti.
- Bes guvenlik davranisi gecici dizinlerde hedefli testlerle yeniden uretildi.
- Rapor: `ai-box/raporlar/v0.6.1-dev-01-codex.md`

## 2026-08-01 - Codex Rapor Duzeltmeleri Basladi

**Talep:** Codex raporundaki bulgularin dogrulanmasi ve duzeltilmesi.

**Durum:** 12 bulgunun tamami kodda dogrulandi. Ilk parti duzeltildi
(bulgu 1, 7, 11 ve 12'nin gitignore kismi), 10 yeni testle birlikte
main'e merge edildi. Kalan bulgular ASAMA 35'te listelendi.

## 2026-08-01 - Codex Rapor Duzeltmeleri Tamamlandi

**Durum:** Raporun 12 bulgusunun tamami duzeltildi.

**Yapilan:**
- Guvenli proje silme, onbellek tasima korumasi, kodlama tespiti.
- TDP semasi, HTML kacislamasi, merkezi HTML temizleme hatti,
  QWebEngine sertlestirmesi, CSP, PDF icin cevrimdisi url_fetcher.
- net_guard modulu ile SSRF korumasi ve yanit boyut sinirlari.
- Kapak ve proje adi icin yol kapsamlamasi.
- constraints.txt ile bagimlilik kilidi, Dockerfile.dev, README, SECURITY.

**Bekleyen:** Manuel GUI testi ve ardindan 0.6.2 surum etiketi.

## 2026-08-04 - Claude Duzeltme Raporunun Capraz Incelemesi

**Talep:** `v0.6.1-dev-02-claude.md` raporundaki duzeltmelerin gercekten
uygulandiginin, mevcut davranislari bozmadiginin ve testlerle dogrulandiginin
incelenmesi; sonucun yeni bir Codex raporuna yazilmasi. Sonraki Claude yaniti
geldigi zaman dusuk maliyetli bir alt ajan tarafindan otomatik incelenmesi.

**Durum:** Tamamlandi.

**Sonuc:** Claude'un bes bulguyu tam, alti bulguyu kismen kapattigi;
belge/hijyen duzeltmesinde yeni bir belge hatasi olustugu belirlendi. On yeni
bulgu raporlandi: bir kritik, iki yuksek, dort orta ve uc dusuk. GUI harici
268 test gecti; yeni GUI duman testi kendi fixture hatasi nedeniyle pytest
surecini SIGABRT ile dusurdu. Rapor:
`ai-box/raporlar/v0.6.1-dev-03-codex.md`.

Bir sonraki Claude yanitini bekleyip otomatik inceleyecek dusuk maliyetli
`gpt-5.6-terra` alt ajani baslatildi.

## 2026-09-23 - ai-box/istekler altindaki alti istek

**Talep:** 15 Eylul 2026 tarihli alti istek dosyasinin tamamlanmasi:
Nisaburi etiket hatasi, tefsirkutuphanesi.net (008), tafsir.app (009),
altafsir yeni Arapca eserler, diger diller (quran.com ve altafsir
Ingilizce), yerelden kaynak ekleme.

**Durum:** Tamamlandi; uc surum (v0.10.2, v0.11.0, v0.12.0) main'e
birlestirildi ve GitHub'a itildi.

**Kararlar:**
- altafsir Ingilizcesi istekteki `dil_no` alani yerine ayri kaynak (010)
  olarak tanimlandi. Sebep onbellek: dosya yolu kaynak/tefsir numarasiyla
  anahtarlaniyor; ayni numara iki dilde farkli eser oldugundan tek kaynak
  altinda carpisirdi.
- tefsirkutuphanesi.net'te obek metni istekte yazdiginin aksine obegin
  ILK degil SON ayetine yaziliyor (Kehf 1-4 bos, 5 dolu; 6-11 bos, 12
  dolu). Bos sayfa tespiti bayt esigi degil yapi kurali: ilk paragraf
  kapanisindan sonra metin yoksa "yalniz meal" sayilir
  (`meal_only_is_empty`). Nisa 34 gibi uzun ayetlerde meal 700 bayti
  gectigi icin esik yaklasimi yanlis olurdu.
- altafsir Ingilizce tefsiri olmayan ayette icerik kabini hic basmiyor;
  `missing_selector_is_not_found` ile "kaynakta yok" sayiliyor.
- quran.com bazi kitaplarda (381 Bengalce Fethu'l-Mecid) bos "text"
  donduruyor; artik hata degil "kaynakta yok".
- tafsir.app'te 32 eser eklendi; ahkam ve esbab kitaplari yalniz ilgili
  ayetlerde metin verir, `complete: false` isaretlendi.
- Yerel kaynak: onbellek yoneticisi depoya hicbir sey yazmiyor; icerik
  dogrudan okunuyor. Kunye dosyasi adi `tefsir-kunye.json`, kimlikler
  100'den basliyor, kayit `~/.config/tefsir-defteri/yerel-kaynaklar.json`.

**Canli denenmeyenler:** Arayuzdeki dil suzgeci, Ayarlar'daki yerel kaynak
bolumu ve acilis uyarisi yalniz offscreen Qt testleriyle sinandi; Flatpak
ve Windows paketiyle gercek makinede denenmedi. Bengalce ve Urduca icin
gomulu yazi tipi eklenmedi; sistemde yazi tipi yoksa e-kitapta kutu
cikabilir (istekte de acik birakilmisti). altafsir Arapca tarafinda ayet
basina sayfalama hala yalniz ilk sayfayi aliyor; ortusen eserler bu yuzden
tafsir.app'ten eklendi.

**Arastirma disi birakilanlar:** Endonezce tafsirq.com (govde sonradan
yukleniyor), Farsca (uygun Sunni kaynak bulunamadi), quranenc.com (yalniz
meal). Istekte de "simdilik onerilmiyor" deniyordu.

## 2026-09-25 - Bilmen tefsiri inmiyor ve kitap atfi ayet saniliyor (v0.12.1)

**Talep:** Iki hata: tahavi.com Omer Nasuhi Bilmen tefsiri (004-001) hic
inmiyor, sebep de yazilmiyor; crossref Arapca dipnotlardaki kitap
atiflarini ayet atfi saniyor. Ikinci istegin "Ek" bolumu asil ihtiyaci
soyluyor: kitap atfi ile ayet atfi otomatik ayrilamaz, karar elle
verilir; CLI de arayuz gibi tek tek secmeye izin vermeli.

**Durum:** Tamamlandi; testler gecti, canli ag ile dogrulandi.

**Kok nedenler:**
- Bilmen: site ve sayfa yapisi degismemis. `src/cli.py` icindeki
  `download_items` DownloadManager'i sure listesi vermeden kuruyordu
  (`DownloadManager(cache, sources)`), sure slug haritasi bos kaliyordu.
  `_download_page_based` adres uretemeyip `None` donuyor, hicbir sebep
  yazilmadigi icin ileti "Indirilemedi" ile kaliyordu. Yalniz
  `surah_url_overrides` tanimli sure 4 calisiyordu; istekteki 114 gibi
  butun sureler basarisiz oluyordu. Ayni eksik ayarlar penceresindeki
  toplu indirmede de vardi.
- crossref: `_find_refs` kalibi anahtar kelimeden sonraki ilk sayiyi ayet
  numarasi sayiyordu; `انظر "الدر المنثور" 2/ 257` kalibinda cilt
  numarasi ayet atfi oluyordu. Dipnotlar ([[...]]) hic ayirt
  edilmiyordu.
- Asil eksik: hangi sayinin ayet atfi oldugu ancak baglama bakilarak
  anlasiliyor. Arayuzde bunun icin atfin gectigi yeri gosteren alan ve
  tek tek ekleme dugmesi var; CLI'da yalniz "hepsini ekle" vardi, atfa
  kimlik ya da yeterli baglam verilmiyordu.

**Yapilan Degisiklikler:**
- `src/core/downloader.py`: `_get_surah_slug()` sure listesi verilmemisse
  paketteki `config/sureler.json` dosyasini bir kez okur; adres
  uretilemedigi durumda sebep yazilir.
- `src/cli.py`, `src/gui/settings_dialog.py`: DownloadManager sure
  listesiyle kuruluyor.
- `src/i18n/tr.py`: `DL_REASON_NO_SURAH_URL` eklendi.
- `src/core/crossref_detector.py`: Sezgisel eleme atfi SILMIYOR, supheli
  isaretliyor. `footnote_spans()`, `in_spans()`, `book_citation_reason()`
  ve `make_ref_id()` eklendi. `CrossRef` kaydina `ref_id` (kararli
  kimlik), `index` (sira no), `context` (iki yandan 300 karakter),
  `suspicious` ve `suspicion_reason` alanlari geldi. `_find_refs` artik
  demet degil sozluk donduruyor.
- `src/cli.py`: `crossref --only` eklendi (numara, 3-7 araligi ya da
  kimlik). `--json` ciktisina `no`, `id`, `context`, `suspicious`,
  `suspicion_reason`, `suspicion_note` girdi ve ciktiya baska satir
  karismiyor. `--only` verilmezse supheliler eklenmiyor ama listeden de
  dusmuyor. Ekleme yeniden kosulabilir: atfi veren tefsirin yoksaymasi
  geri aliniyor, boylece ayni ayete atif veren ikinci tefsir birinciyi
  bastirmiyor.
- `src/utils/text_utils.py`: `crossref_status_text()`; durum kolonu her
  tazelendiginde supheli isareti korunur.
- `src/gui/crossref_dialog.py`, `src/gui/project_wizard.py`: Supheli
  atiflar durum kolonunda isaretleniyor, sebep arac ipucunda; onizleme
  alani artik kisa parca yerine genis baglami gosteriyor.
- `config/tefsirler.json`: 004-001 kaydindaki "kaynak henuz
  desteklenmiyor" notu duzeltildi.
- `docs/cli-manual.md`: crossref bolumune parametre cizelgesi ve "elle
  secerek ekleme" akisi yazildi.
- `tests/test_tahavi_sayfa_tabanli.py`, `tests/test_crossref_kitap_atfi.py`,
  `tests/test_crossref_secmeli_ekleme.py` eklendi (toplam 42 test; canli
  ag testi `TEFSIR_AG_TESTI=1` ile kosar). Butun takim: 481 gecti.

**Canli denenmeyenler:** Flatpak paketi container icinde derlenemedi
(kullanici ad alani izni yok, bwrap kosamiyor); metaveri ve masaustu
dosyasi dogrulandi. Windows kurulum dosyasi yerelde uretilmedi, yayin
akisi denetlendi.
