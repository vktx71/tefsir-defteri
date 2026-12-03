# Düzeltme raporu: inceleme-kmp-codex-6.2-sol.md

3 Aralık 2026 · Taban commit `3536a3d` · Commit atılmadı.

Doğrulama: `:shared:masaustuTest` (356 test), `:shared:testAndroidHostTest` (274 test), `:androidApp:test` (modülde test sınıfı yok, görev boş geçer) hatasız. `:androidApp:assembleRelease` imzalı APK üretti; `apksigner verify` v2 imzasını doğruladı, sertifika SHA-256 özeti `kmp/androidApp/imza-sertifikasi.sha256` ile aynı. `kmp/signing/` git tarafından yok sayılıyor, imza dosyası değişiklik listesinde yok. Cihazda, emülatörde ve TalkBack'le çalışma zamanı denemesi yapılmadı.

## Kritik

K01 — İş akışı üç işe bölündü. `test` her olayda imzasız çalışır, sır görmez. `imza` yalnız `android-v*` etiketi itilince, `android-yayin` GitHub Environment'ı içinde ve `contents: read` ile çalışır; etiketin commit'i `origin/main` soyunda olmalı. `yayin` sır görmez, yalnız `contents: write` alır ve APK'yı iş çıktısından yükler. Bütün action'lar tam commit kimliğine sabitlendi, checkout `persist-credentials: false`. Depo ayarı gerekiyor (dosya başındaki yorumda): `android-yayin` ortamı, yalnız `android-v*` etiket kuralı, onaycı, sırların ortama taşınması, etiket koruma kuralı. Aynı dosyadaki C03 de çözüldü: sertifika özeti beklenen değerle karşılaştırılıyor, `versionCode` önceki yayın etiketinden büyük olmalı.

K02 — `DefterTasiyici` yeniden yazıldı: hazırlık klasörüne kopya, özetle doğrulama, üzerine yazmayan atomik yerleştirme, yeni yerin ayar dosyasına kalıcı yazımı, ancak sonra eski kopyanın yeniden doğrulanarak silinmesi. Her aşama `ayar/depolama-tasima.json` işlem günlüğüne yazılıyor; açılışta günlüğe ve ayar dosyasına bakılarak geri alınıyor ya da temizlik bitiriliyor. Ayar kaydı başarısızsa taşıma geri alınıyor. Taşıma `UygulamaKapsayici.depolamayiTasi` ile uygulama kapsamında koşuyor, Ayarlar sekmesi yalnız gözlüyor. Temizlik eksik kalırsa "eski kopyayı yeniden temizle" düğmesi var.

## Önemli

O01 — Yeni `DepolamaKilidi`: defter okuma, yazma, silme, oluşturma ve üretimlerin yazma kısmı paylaşımlı; taşıma özel. Taşıma başlamış işleri bekler, sonra gelenler kuyruğa girer. Yollar kilidin içinde `guncelYol` ile güncel köke çevriliyor. Temizlik listede olmayan ya da değişmiş dosyaya dokunmuyor.

O02 — `DefterModeli` kayıtları sıralı; her dönüşüm diskte onaylanmış son sürüme uygulanıyor. Kapsayıcıda defter yolu başına kilit var (okuma, özet denetimi, yedek, atomik değiştirme). Geçici dosya adları yazıcıya özgü. Çakışmada kullanıcının değişikliği saklanıyor; Snackbar'daki "Yeniden uygula" ile güncel deftere uygulanıyor.

O03 — Ayarlar tek yazıcıyla sıralı yazılıyor, her yazıcı o anki son ayarı yazıyor. Geçici dosya benzersiz, geri okunup doğrulanmadan asıl dosyaya taşınmıyor. Yazma hatası Ayarlar ekranında uyarı ve yeniden deneme ile görünüyor. Dil ve depolama yeri yalnız diske yazılınca etkinleşiyor (`ayarlariKaydet`).

O04 — OkHttp'ye özel `Dns` ve bağlantı denetimi eklendi; yerel ve özel adres denetimi gerçek bağlanılan adrese uygulanıyor. Her yönlendirmede şema, alan adı, port ve IP yeniden denetleniyor. Vekil sunucu bilerek kullanılmıyor (vekilde gerçek hedef denetlenemez); vekil zorunlu ağlarda indirme çalışmaz.

O05 — Yeni ortak `DepoIceAktarici`: rastgele adlı geçici alan, toplam 1 GiB, tek dosya 64 MiB, 200.000 girdi, derinlik 16 sınırı; çift ad ve dosya/klasör çakışması reddi; iptal noktaları; künye doğrulanınca tek hamlede yayımlama; hata ve iptalde temizlik. Ayarlar sekmesinde iptal artık yutulmuyor ve kısmi kopya kalmıyor.

O06 — Ayet aralıkları genişletilmeden sure ayet sayısıyla doğrulanıyor; taşma çökertmiyor; geçersiz işaret "bulunamadı" değil yeniden denenebilir ayrıştırma hatası.

O07 — İndirme yöneticisinde anahtar başına tek ortak iş: ikinci istek ilkinin sonucunu bekliyor, sahip iptal edilirse bekleyen devralıyor. Önbellek yazımı benzersiz geçici dosya ve atomik taşımayla; temizlik ile yazım yarışında yazma bir kez yineleniyor.

O08 — İçerik düzenleyici indirilmemiş, okunamamış ve kaynakta olmayan bölümü ayrı tutuyor; üretim sonucu bölüm sayılarını taşıyor ve sonuç kartında uyarı olarak gösteriliyor. Defterde "Önce indir" ve Hızlı Belge'de indirilemeyen bölüm varsa kitap sessizce üretilmiyor; "Yeniden dene", "Eksiklerle üret" ve "Vazgeç" soruluyor.

O09 — Her üretim denemesi kimlik alıyor, yalnız kendi durumunu değiştiriyor; yeni deneme eskisinin tamamen bitmesini bekliyor; biten işler haritadan siliniyor. EPUB, HTML ve PDF üreticilerinde iptal denetimleri ve denemeye özgü geçici dosyalar var.

O10 — Hızlı Belge her üretimde benzersiz klasöre yazıyor ("-2", "-3"); özgün başlık kitap meta verisinde kalıyor. Üzerine yazma hiç yapılmadığı için ayrı bir "üzerine yaz" seçeneği eklenmedi.

O11 — PDF aynı klasörde benzersiz geçici dosyaya yazılıp atomik taşımayla yerine konuyor; atomik taşıma yoksa eski dosyaya dokunmadan hata veriyor. Çoklu biçimde her dosyanın sonucu saklanıyor; başarılı olanlar listeleniyor, yazılamayanlar uyarı olarak gösteriliyor.

O12 — Kısmen ve gerekçeyle: genel API'ye geçilmedi. `PrintManager` her PDF için sistem yazdırma ekranı açtırıyor, WebView çizimini `PdfDocument`'a bölmek CSS sayfa sonlarını ve seçilebilir Arapça metni kaybettiriyor. Bunun yerine köprü yansıma ile bir kez denetleniyor, bütün çağrılar `Throwable` sınırında, `LinkageError` gelirse "PDF yerine EPUB ya da HTML seçin" diyen hata dönüyor. Küçültülmüş paketin API 26 ve güncel Android'de PDF üretimi cihazda sınanmalı.

O13 — Gezinme yığını kaydedilebilir durumda; sihirbaz ve Hızlı Belge modelleri kapsayıcıda yaşıyor (yeni `Taslak.kt`), süreç geri gelince ayetler ve tefsirler kimlikleriyle geri yükleniyor. Alt sekme değişince Hızlı Belge taslağı kaybolmuyor.

O14 — Sonuç bekleyicileri uygulama ölçeğindeki `EtkinlikSonuclari`/`SonucSahibi`'nde, istek kimliğiyle; yeniden kurulan etkinlik sonucu teslim alıyor; seçici tekil; bildirim izni istekleri birleşiyor ve üretim izni beklemiyor.

O15 — Görsel okuma ve doğrulama hata sınırında, üç ayrı erişilebilir ileti; yeni kapak benzersiz dosyaya yazılıyor, eski kapak defter kaydından sonra siliniyor, kayıt başarısızsa yeni dosya siliniyor.

O16 — Renk ayrıştırması sınırlı ve istisnasız; HTML dolaşımı yinelemeli ve 256 düzey sınırlı; okuma ekranında biçimlendirme hatası yalnız o bölümde, yeniden deneme düğmesiyle.

O17 — ZIP yazıcı doğrudan dosyaya akıtıyor, bellekte yalnız merkezi dizin kalıyor; 65.535 girdi ve 32 bit konum sınırı denetleniyor, aşılınca "kitabı bölün" hatası. Kalan: bölüm metinleri hâlâ tek listede bellekte (tembel okuma ayrı iş); ZIP64 okuyucu desteği doğrulanmadığı için eklenmedi.

O18 — `custom_path` yalnız uygulamanın ürettiği tek parçalı adları kabul ediyor; kanonik yol defter klasörünün doğrudan çocuğu ve sembolik bağlantı olmayan normal dosya olmalı; 25 MB sınırıyla okunuyor; raster doğrulamasını geçmeyen bayt çıktıya girmiyor.

## Orta

M01 — Sabit 400 ms bekleme yerine WebView çizim sinyali (3 sn yedek süre). Alfalı onaltılık ve modern rgb()/hsl() sözdizimi destekleniyor; desteklenmeyen yazı rengi `currentcolor`, zemin `transparent`. Koyu sayfanın tablo düzenine dokunulmadı; çok sayfalı PDF'in cihazda rasterleştirilerek denetlenmesi yapılmadı.

M02 — Belge dili üretim isteğinde taşınıyor (arayüz dili); kök lang/dir, EPUB dili ve gezinme metinleri üç dilde. Kalan: sure adları yalnız Türkçe (veride başka dilde ad yok).

M03 — Kaynak id/name değerleri bölüm ön ekiyle yeniden adlandırılıyor, yerel bağlantılar birlikte dönüşüyor; temizleyici izin listesine çevrildi.

M04 — `root-path` kaldırıldı; sağlayıcı yalnız çıktı klasörlerini ve önbellekteki paylaşım klasörünü açıyor; kanonik yol denetleniyor, hafıza kartındaki dosya önce paylaşım klasörüne kopyalanıyor.

M05 — Uri oluşturma ve Intent başlatma aynı hata sınırında; kayıp dosya, izin dışı konum, uygun uygulama yok ve genel hata için üç dilde duyurulan ileti.

M06 — HTTPS'ten HTTP'ye yönlendirme reddediliyor; şifresiz trafik yalnız katalogda http kullanan iki alan adına açık; manifestteki `usesCleartextTraffic` kaldırıldı. Açık kalan: kaynak listesinde http kaynağın arayüzde işaretlenmesi yapılmadı.

M07 — iframe adresi gerçek sayfa adresine göre çözülüyor; beklenen çerçeve, seçici ya da ayet listesi yoksa ayrıştırma hatası, önbelleğe yazılmıyor.

M08 — Sayfalı kaynakta iş başına 24 MB ham bayt sınırı, ağırlıklı 16 MB JSON önbelleği; indirme ilerlemesi liste kopyalamıyor, arayüz kümeleri anlık durum haritalarında; uzun hata listeleri 50'şer satır kademeli gösteriliyor (gövde kaydırılan sütunda olduğu için iç içe tembel liste kullanılamıyor). Kademeli JSON ayrıştırma yapılmadı.

M09 — İndirme işi tek sahipli ve sıralı, çalıştırma kimlikli; ön tarama hata ve iptal sınırında; önbellek gerçek okumayla sınıflanıyor; iptal ayrı durum olarak duyuruluyor; genel hata ekranındaki yeniden deneme son isteği yeniden çalıştırıyor.

M10 — Yerel kaynakta güvenli kimlik ile içerik dizini ayrıldı; içe aktarma ve okumada çözülmüş yolun depo kökünde kaldığı denetleniyor.

M11 — Ağaç en çok 320 dp ve pencerenin yüzde 40'ı (telefon çekmecesi dahil); iki panel kararı kalan genişlik ve etkin yazı ölçeğine göre; üst kontroller kaydırılabilir; aralık alanları dar pencerede alt alta. 320/360/600 dp'de yüzde 200 yazıyla cihaz denemesi yapılmadı.

M12 — Etiketler üç dilde "Ana okuma paneli", "Karşılaştırma paneli", "Karşılaştırma panelinde aç".

M13 — API 33 ve üstünde Android uygulama dili tek doğruluk kaynağı; açılışta ayar dosyası ona uyduruluyor; eski cihazda saklanan seçim geçerli.

M14 — Boyut başlıktan denetleniyor (kenar 20.000, toplam 64 MP), örneklenmiş çözümleme, 1600×1600 kutu; çözülemeyen görsel reddediliyor, gerçek içerik türüyle saklanıyor.

M15 — WebView pencereden ayrılınca iş tek temizleme yolundan bitiyor, kapanan etkinlik tutulmuyor; PDF en çok iki kez yeniden başlıyor. Cihazda sıra denemesi yapılmadı.

M16 — `allowFileAccess` kapalı; belge yapay https kökeninden, yalnız o belgeye GET yanıt veriliyor. Cihazda `blockNetworkLoads` ile araya girmenin çalıştığı doğrulanmalı.

## Eklenen testler

commonTest: DepolamaKilidiTest, DefterTasiyiciTest (yeniden yazıldı, yarıda kalma senaryoları), UygulamaKapsayiciTest (taşıma, açılışta kurtarma, ayar sırası, dil kaydı, eşzamanlı defter kaydı, çakışmada yeniden uygulama, üretim deneme kimliği), AyarlarTest ekleri, IndirmeTest ekleri (ortak iş, sahip iptali), DepoIceAktariciTest, SonucSahibiTest, KapakDosyasiTest, PaylasimVeDilTest, AgGuvenligiTest, AyetBolucuSinirTest, CssRenkTest, OkumaDayaniklilikTest, IcerikDurumuVeKimlikTest. masaustuTest: ZipSiniriTest, DisaAktariciTest, GuvenliOkHttpTest, KaynakDogrulamaTest, YerelKaynakKimlikTest, KapakTest ekleri. androidHostTest: PdfYayimlamaTest.

## Cihazda denenmesi gerekenler

Küçültülmüş dağıtım paketinde PDF üretimi (O12, M01, M15, M16), dosya seçicinin döndürme ve dil değişiminden sonra sonuç teslimi (O14), paylaşım ve açma iletileri (M05), hafıza kartına taşıma ve taşıma sırasında uygulamayı kapatıp açma (K02), büyük yazıda dar pencereler (M11).
