# Tefsir Defteri Android ve Kotlin Multiplatform kod incelemesi

3 Aralık 2026 · İncelenen commit: `3536a3d`

`ai-box/android-plani.md` esas alınarak `kmp/` ve `.github/workflows/android-kmp.yml` incelendi. Bulgular statik kaynak incelemesine dayanıyor. İmzalı paket, Android cihazı, PDF çıktısı ve TalkBack üzerinde çalışma zamanı doğrulaması yapılmadı. Cihaz ve depo yapılandırmasına bağlı koşullar ilgili bulguda belirtilmiştir.

## Kritik

### K01 — Dağıtım anahtarı, korumalı yayın ref’iyle sınırlanmıyor

**Konum** — `.github/workflows/android-kmp.yml:25–29,75–98,128–150,180–192`.

**Sebep ve etki** — `dagitim` işi olay veya güvenilir ref kısıtı olmadan çalışır. İmza sırrı erişilebilen aynı depo çekme isteklerinde veya seçili ref üzerinde elle tetiklemede, o ref’in Gradle kodu sabit dağıtım anahtarı ve parolalar diskteyken çalışır. İş aynı zamanda depo içeriğine yazma yetkisi alır. Çatallardan gelen standart çekme isteklerinde GitHub varsayılan olarak bu sırları vermez. Anahtarın açığa çıkması, aynı sertifikayı taşıyan sahte güncelleme imzalanmasına olanak verir.

**Çözüm** — Sırları yalnız korumalı yayın etiketlerine izin veren ve onay gerektiren bir GitHub Environment içinde tutun. Çekme isteği ve elle dal doğrulamasını imzasız çalıştırın. Yayına alınacak commit’in korumalı ana daldan geldiğini doğrulayın. İmza işini `contents: read`, yalnız yükleme işini `contents: write` ile çalıştırın. İmza ve yayın işlerinde action referanslarını tam commit kimliğine sabitleyin ve checkout kimlik bilgilerini çalışma dizinine kaydetmeyin. [GitHub Actions güvenli kullanım rehberi](https://docs.github.com/en/actions/reference/security/secure-use)

### K02 — Taşıma, eski kopyayı kalıcı konum kaydından önce siliyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/DefterTasiyici.kt:56–74`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/UygulamaKapsayici.kt:94–98,134–139`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/giris/AyarlarSekmesi.kt:184–185,323–330`.

**Sebep ve etki** — Kopya doğrulandıktan sonra kaynak dizin, Girdi/Çıktı iş parçacığında siliniyor. Depolama ayarı ancak çağrı ekrana dönerse güncelleniyor ve kalıcı yazma ayrı bir işte çalışıyor. Ayarlar sekmesinden çıkmak bu dönüşü iptal edebilir. Süreç sonlanması veya ayar yazma hatası da aynı aralığı açık bırakır. Uygulama bir sonraki açılışta silinen kökü seçer ve defterleri göstermez. Hedef bir SD kartsa, kart çıkarıldığında eski konumda sağlam bir kopya kalmaz. Kaynak temizliği hataları da başarı gibi raporlanır.

**Çözüm** — Taşımayı uygulama kapsamındaki tek bir işlem olarak yürütün. Kopya doğrulamasını ve hedef seçiminin kalıcı kaydını, eski kopya temizliğinden önce tamamlayın. Kaynak, hedef ve aşamayı kalıcı işlem günlüğüne yazın. Yeniden başlatmada devam edin veya eski kopyayı kullanın. Temizlik hatasını yeniden denenebilir bir durum olarak gösterin ve kullanıcı arayüzünü bu işlemden bağımsız gözlemci yapın. [Kotlin withContext iptal davranışı](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/with-context.html)

## Önemli

### O01 — Taşıma sürerken kaynak köke yazılan dosyalar kopyaya girmeden silinebiliyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/DefterTasiyici.kt:38–54,56–74`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/UygulamaKapsayici.kt:121–137,156–170`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/giris/HizliBelgeSekmesi.kt:191–202`.

**Sebep ve etki** — Taşıyıcı dosya listesini bir defa çıkarıyor, yalnız o listeyi doğruluyor, sonunda bütün kaynak ağacını siliyor. Arka plandaki hızlı belge ve defter dışa aktarımları eski yolu önceden alır. Uygulama yeni defter oluşturmayı, silmeyi veya yazmayı taşıma ile koordine etmiyor. Liste alındıktan sonra oluşturulan veya doğrulamadan sonra değiştirilen dosya hedefte yokken silinebilir.

**Çözüm** — Taşıma, defter yazıları, silmeler ve üretimler için ortak depolama kilidi kullanın. Başlamış üretimleri bekleyin ve yeni yazıları taşıma bitene kadar kuyruğa alın. Kaynak/hedef yollarını tek bir depolama anlık görüntüsünden alın. Hedefe yeni giren dosyanın üzerine yazmayan bir commit uygulayın ve temizlikten önce kaynak manifestini tekrar denetleyin.

### O02 — Aynı deftere eşzamanlı kayıt, değişikliği kaybedebiliyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterModeli.kt:122–137,240–245`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterEkrani.kt:186–191`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/cekirdek/DefterDeposu.kt:135–155,210–213`.

**Sebep ve etki** — Model, diske yazmadan önce yeni defteri bellekte yayınlıyor ve ardından bekliyor. İkinci kullanıcı işlemi veya gecikmeli okuma durumu kaydı, ilk işlemle aynı disk özeti üzerinden kaydetmeye başlayabilir. Özet denetimi ve yazma ayrı, geçici dosya adı ortak. Gerçek çatışma olmadan hata çıkabilir, geçici dosya taşınırken öteki yazıcı aynı dosyayı değiştirebilir veya bir hata dönüşü arayüzü daha eski içeriğe çekebilir.

**Çözüm** — Defter yolu başına okuma, özet denetimi, yedek ve atomik değiştirmeyi sıralayın. Dönüşümleri onaylanmış son durum üzerine uygulayın. Yazıcıya özgü geçici dosyalar kullanın ve çatışmada kullanıcı değişikliğini tekrar uygulanabilir biçimde tutun.

### O03 — Ayar yazımları yarışıyor ve yazma hatası kullanıcıya bildirilmiyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/UygulamaKapsayici.kt:94–98`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/Ayarlar.kt:71–87`.

**Sebep ve etki** — Her ayar değişikliği ayrı bir Girdi/Çıktı işi başlatır. Bütün işler aynı `ayarlar.json.yaziliyor` dosyasını açar. Kayıtlar kullanıcı sırasının tersine tamamlanabilir veya birbirini bozabilir. `yaz` işlevinin hata sonucu göz ardı edilir. Bozuk dosya yeniden açılışta varsayılan ayarlara dönülmesine, depolama seçimi ve sabitlerin kaybolmasına yol açabilir.

**Çözüm** — Ayar güncellemelerini tek yazıcı ile sıraya alın. Geçici dosya ve doğrulanabilir atomik kayıt kullanın. Disk hatasını ekrana taşıyın. Depolama ve dil değişimlerinde disk kaydı ile uygulamada etkinleştirmeyi aynı işlem kapsamında tamamlayın.

### O04 — DNS güvenlik denetimi ile bağlantı hedefi birbirinden ayrılıyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/kaynak/Ag.kt:265–271,281–291`, `kmp/shared/src/androidMain/kotlin/com/vktx71/tefsirdefteri/kaynak/Ag.android.kt:15–33`.

**Sebep ve etki** — Güvenlik katmanı DNS sonuçlarını inceleyip URL’yi döndürüyor. OkHttp gerçek bağlantı rotasını kendi DNS ve vekil ayarlarıyla yeniden çözüyor. Sonuçlar değiştiğinde yerel veya özel adres denetimi gerçek bağlantının adresine uygulanmayabilir.

**Çözüm** — IP sınıflandırmasını OkHttp’nin gerçek DNS/rota çözümüne bağlayın. Her yönlendirmede ayrıştırılmış URL, şema, alan adı ve portu yeniden doğrulayın. Vekil sunucu kullanımında hedef denetiminin nasıl sağlanacağını açıkça tanımlayın.

### O05 — ZIP ve klasör içe aktarmasının boyut ve derinlik sınırı yok

**Konum** — `kmp/androidApp/src/main/kotlin/com/vktx71/tefsirdefteri/AndroidPlatformHizmetleri.kt:201–264,268–273`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/giris/AyarlarSekmesi.kt:141–161`.

**Sebep ve etki** — ZIP’te kanonik kök sınırı denetlenir fakat açılmış toplam bayt, tek dosya, girdi sayısı ve derinlik sınırsızdır. Aynı hedefe denk gelen girdiler sessizce üzerine yazılır. Dosya sağlayıcı ağacı da sınırsız özyinelemeyle kopyalanır. Bozuk veya çok büyük girdi uygulama alanını doldurabilir. Çıkarma, kopyalama veya künye bulma başarısız olursa kısmi dizin temizlenmez.

**Çözüm** — Rastgele isimli geçici alana alın. Gerçekte yazılan baytı, toplam girdiyi ve yol derinliğini kopyalama sırasında sınırlayın. Çift adları ve dosya/klasör çakışmalarını reddedin. Düzenli iptal noktaları ekleyin, künye ve içerik yapısı doğrulanınca yayımlayın, hata ve iptalde geçici alanı temizleyin.

### O06 — Kaynaktan gelen ayet aralıkları doğrulanmadan bellekte genişletiliyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/kaynak/TefsirIndirici.kt:445–451`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/kaynak/AyetBolucu.kt:102–129`.

**Sebep ve etki** — Ayrıştırıcı, kaynaktaki sayı aralığını ilgili surenin ayet sayısıyla karşılaştırmadan genişletiyor. Bir dal aralığı doğrudan listeye çeviriyor. Bozuk kaynak içeriği gereksiz işlem ve bellek tüketimiyle uygulamayı kapatabilir.

**Çözüm** — Sure ayet sınırını ayrıştırıcıya aktarın. Başlangıç ve bitişi genişletmeden doğrulayın. Geçersiz işaretleri kaynağın bulunamadı sonucundan ayırın ve yeniden denenebilir ayrıştırma hatası olarak gösterin.

### O07 — Paralel indirmeler ortak önbellek geçici dosyasını kullanıyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/cekirdek/Onbellek.kt:105–111`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/cekirdek/Indirme.kt:105,126–142`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/giris/HizliBelgeSekmesi.kt:192–201`.

**Sebep ve etki** — Önbellek hedefi başına paylaşılan `.yaziliyor` dosyası var. Hızlı Belge ile sihirbaz veya defter aynı içeriği eşzamanlı indirebilir. İndirme yöneticisinin kilidi çağrıya özgü sayaç erişimini korur. Aynı anahtarı yazan işler birbirini kesebilir, taşıma hatası alabilir veya bozuk içerik yayımlayabilir.

**Çözüm** — Anahtar başına ortak tek iş kullanın. Benzersiz geçici dosyayı tamamlanınca atomik olarak yayımlayın. Eski kopyayı dönüştüren okuma akışı ve önbellek temizliğini aynı eşgüdüme alın.

### O08 — İndirme hataları varken kitap başarıyla üretilmiş görünüyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/giris/HizliBelgeSekmesi.kt:198–202`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterModeli.kt:324–335`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/IcerikDuzenleyici.kt:97–107`.

**Sebep ve etki** — Hızlı Belge özeti kullanmıyor. Defterdeki “Önce indir” akışı yalnız genel işlemin bittiğine bakıyor. Üretici, bulunamayan ve okunamayan içeriği boş bölüme indirger. Geçici ağ hatasıyla eksik kalan kitap, normal sonuç ve başarı bildirimiyle teslim edilebilir.

**Çözüm** — İndirilen, kaynakta bulunamayan ve hata alan bölümleri ayrı tutun. Yeniden deneme ve eksikleri açıkça belirterek kısmi üretim seçenekleri sunun. Başarı durumunda hangi dosyaların ve kaç bölümün teslim edildiğini belirtin.

### O09 — İptal edilen üretim, yeni üretimin durumunu silebiliyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/UygulamaKapsayici.kt:165–195`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/ZipYazici.kt:112–121`, `kmp/shared/src/androidMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/AndroidPdfUretici.kt:107–126`.

**Sebep ve etki** — İptal düğmesi durumu hemen kaldırır, eski işin bitmesini beklemez. Aynı anahtarla yeniden başlatılırsa eski işin iptal işleyicisi yeni girişi kaldırabilir. EPUB ve HTML üretiminin eşzamanlı çalışan kısımları hemen durmaz ve aynı hedefin geçici dosyası çakışabilir. Tamamlanan işler de iş haritasından çıkarılmıyor.

**Çözüm** — Her denemeye kimlik verin ve bitişte yalnız sahibi olduğu durumu değiştirin. Aynı hedefte yeni denemeden önce eskisinin bitmesini bekleyin. Döngüler ve dosya yayımlama öncesine iptal denetimi ekleyin, denemeye özgü geçici dosya kullanın ve biten işleri haritadan temizleyin.

### O10 — Hızlı Belge’de farklı başlıklar aynı dosyaların üzerine yazılabiliyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/giris/HizliBelgeSekmesi.kt:188–202`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/cekirdek/DosyaAdi.kt:32–51`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/DisaAktarici.kt:57–87`.

**Sebep ve etki** — Üretim dizini ve dosya adları kayıplı başlık dönüşümüne bağlıdır. Tekrar kullanılan başlık, aynı ada indirgenen iki farklı başlık ve Latin harfe çevrilemeyen birçok Arapça başlık mevcut çıktılara çarpar. Üretim yeni dosyaları aynı konuma yazar.

**Çözüm** — Hızlı Belge üretimine benzersiz dizin veya çakışmada artan dosya eki verin. Kullanıcının özgün başlığını belge meta verisinde ve listede koruyun. Üzerine yazma isteğini ayrı ve açık bir seçenek olarak ele alın.

### O11 — PDF dosyasının üzerine doğrudan kopyalama önceki çıktıyı bozabiliyor

**Konum** — `kmp/shared/src/androidMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/AndroidPdfUretici.kt:86–99,107–126`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/DisaAktarici.kt:61–93`.

**Sebep ve etki** — Geçici dosya yeniden adlandırılamazsa, hedef `overwrite = true` ile açılır. Kopya ortasında depolama hatası olursa önceki sağlam PDF kesilmiş olabilir. Geçici çıktı da `finally` içinde silinir. Birden çok biçim veya açık/koyu üretiminde son dosya hata verirse önceki çıktılar diskte kalsa da işlem sonucu bunları bildirmez.

**Çözüm** — Aynı dizinde benzersiz geçici dosya ve atomik değiştirme tercih edin. Desteklenmeyen hedefte hata döndürün veya geri yüklenebilir yedek kullanın. Çoklu üretim için her dosyanın sonucunu saklayın ve başarılı olanları kullanıcıya gösterin.

### O12 — PDF köprüsü Android’in herkese açık olmayan yazdırma arayüzüne bağlı

**Konum** — `kmp/shared/src/androidMain/kotlin/android/print/PdfYazdirmaKoprusu.kt:6–10,21–25`, `kmp/androidApp/proguard-rules.pro:10–13`, `kmp/shared/src/androidMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/AndroidPdfUretici.kt:166–190`, `.github/workflows/android-kmp.yml:61–65,148–159`.

**Sebep ve etki** — `LayoutResultCallback` ve `WriteResultCallback` yapıcıları genel SDK sözleşmesinde yer almıyor. R8 koruma kuralı sınıfı tutar fakat Android’in bu yapıcılara erişim kararını değiştiremez. Erişim kısıtı veya imza değişikliği olursa `LinkageError` yazdırma geri çağrısındaki `catch (Exception)` sınırını aşabilir. İmzalı APK’nın doğrulanması, bu çağrının bir cihazda çalıştığını doğrulamaz.

**Çözüm** — Doğrudan dosya üretimi için genel arayüz kullanan PDF motoruna geçin. Sistem yazdırma akışı kabul ediliyorsa `PrintManager` kullanın. Geçiş süresince küçültülmüş dağıtım paketinde API 26 ve güncel Android sürümünde açılış, kaynak indirme, JSON ve açık/koyu PDF üretimini sınayın. [AOSP yazdırma bağdaştırıcısı](https://android.googlesource.com/platform/frameworks/base/+/master/core/java/android/print/PrintDocumentAdapter.java), [Android SDK dışı arayüz kısıtları](https://developer.android.com/guide/app-compatibility/restrictions-non-sdk-interfaces)

### O13 — Etkinlik yeniden oluşturulunca rota, sihirbaz ve hızlı belge taslakları sıfırlanıyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/UygulamaKoku.kt:93–99,134–138`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/sihirbaz/SihirbazEkrani.kt:134–144`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/giris/HizliBelgeSekmesi.kt:101–103`, `kmp/androidApp/src/main/AndroidManifest.xml:19–24`.

**Sebep ve etki** — Rota ve modeller `remember` ile bileşime bağlı. Dil, yazı ölçeği veya süreç yeniden başlatması bileşimi yeniden kurduğunda açık defter veya kaydedilmemiş seçimler kaybolabilir. Hızlı Belge taslağı alt sekme değişiminde de bırakılır. Manifest sıradan döndürme dahil bazı yapılandırma değişikliklerini etkinliğe yönlendiriyor, diğer yeniden oluşturma yolları açık.

**Çözüm** — Rota ve küçük alanları kaydedilebilir durumla tutun. Sihirbaz ve hızlı belge modellerini ekrandan üst düzey bir yaşam döngüsü sahibine taşıyın. Kaydedilecek ayet ve tefsirleri küçük kimlikler şeklinde saklayıp geri yükleyin.

### O14 — Dosya seçici sonucu yeniden oluşturulan etkinlikte kayboluyor

**Konum** — `kmp/androidApp/src/main/kotlin/com/vktx71/tefsirdefteri/EtkinlikKoprusu.kt:15–55`, `kmp/androidApp/src/main/kotlin/com/vktx71/tefsirdefteri/AnaEtkinlik.kt:29–43`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/UygulamaKapsayici.kt:165–170`.

**Sebep ve etki** — Sonuç bekleyicileri etkinlik örneğine bağlı. Etkinlik yıkılınca eski bekleyici boş sonuçla tamamlanır, Android yeni etkinliğe gerçek sonucu teslim etse bile yeni alıcıda bekleyici yoktur. Aynı sözleşme için ikinci istek birincinin bekleyicisini de ezer. Farklı üretimlerin aynı anda bildirim izni istemesi bu beklemeyi uzatabilir.

**Çözüm** — İşlem kimliğini koruyan bir sonuç sahibi kullanın ve yeniden yaratılan etkinliğin sonucunu ona teslim edin. Seçicileri tekil çalıştırın, eşzamanlı izin isteklerini birleştirin ve belge üretimini bildirim izni beklemesinden ayırın.

### O15 — Kapak değiştirme, doğrulanmış kayıttan önce eski kapağı siliyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DisaAktarSekmesi.kt:145–159,235–246`, `kmp/androidApp/src/main/kotlin/com/vktx71/tefsirdefteri/AndroidPlatformHizmetleri.kt:191–198,298–307`.

**Sebep ve etki** — Seçicinin akış okuması hata sınırının dışında. Okuma veya boyut sınırı hatası ekrana dönmek yerine bileşimin coroutine’inden fırlayabilir. Yeni kapak yazılmadan diğer uzantılı kapak siliniyor. Aynı uzantıda eski dosya doğrudan kesiliyor. Yazma veya defter kaydı başarısızsa eski başvuru, sağlam kapağını kaybedebilir.

**Çözüm** — Okumayı ve görsel doğrulamayı hata sınırına alın. Yeni görseli benzersiz dosyaya yazıp defterdeki başvuruyu başarıyla kaydedin. Eski kapağı ancak bundan sonra temizleyin. Girdi hatasını erişilebilir bir mesajla gösterin.

### O16 — Hatalı renk değeri okuma ekranındaki biçimlendirmeyi çökertebiliyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/okuma/OkumaBicimleyici.kt:90–116,135–139`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/renk/KontrastKoruma.kt:126–130`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/OkumaSekmesi.kt:285–290`.

**Sebep ve etki** — Kaynaktan gelen CSS renk bileşenleri sınırsız sayı dizilerinden `toInt()` ile çevriliyor. Taşma biçimlendirme işinden istisna çıkarır. Okuma ekranı bu işi hata durumuna dönüştürmeden çalıştırdığı için tek bir hatalı bölüm uygulamayı kapatabilir. Özyinelemeli HTML dolaşımı da çok derin metinlerde yığın baskısını artırır.

**Çözüm** — Sınırlı ve hata döndüren renk ayrıştırması kullanın. Desteklenmeyen rengi atlayıp metni varsayılan renkle gösterin. Dolaşımı derinlik sınırı olan yinelemeli işleve taşıyın ve biçimlendirme hatasını bölüm düzeyinde gösterin.

### O17 — EPUB büyük derlemelerde ZIP sınırını aşabiliyor ve belleği tüketebiliyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/EpubUretici.kt:58–84,90–102`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/ZipYazici.kt:35,64–104`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/IcerikDuzenleyici.kt:97–126`.

**Sebep ve etki** — Aynı kitapta çok sayıda ayet ve kaynak seçildiğinde her bölüm, gerekirse birden çok ZIP girdisine dönüşür. ZIP yazıcısı girdi sayısını 16 bit, konumları 32 bit alana sınır doğrulaması yapmadan yazar. Girdi sayısı 65.535’i aşarsa arşiv dizini bozulur. Bölüm metinleri, sıkıştırılmış gövde ve sonuç dizisi aynı anda belleğe yük bindirir. Uygulama daha düşük boyutlarda da bellekten kapanabilir.

**Çözüm** — Üretim sırasında girdi ve konum sınırlarını doğrulayın. ZIP64 kullanımı hedef EPUB okuyucularında doğrulanmadan önce kullanıcıya kitabı bölme seçeneği verin. Bölümleri sırayla işleyecek ve arşiv gövdesini geçici dosyaya akıtacak bir yazıcı kullanın. Sınır testini ve EPUBCheck’i ekleyin.

### O18 — Özel kapak yolu defter klasörüne hapsedilmiyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/cekirdek/DefterJson.kt:91–95`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/DisaAktarici.kt:96–108`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DisaAktarSekmesi.kt:94–98`, `kmp/shared/src/androidMain/kotlin/com/vktx71/tefsirdefteri/kapak/Kapak.android.kt:68–92`.

**Sebep ve etki** — Diskten okunan `custom_path` uzunluk açısından temizleniyor ve olduğu gibi defter klasörüne ekleniyor. Değiştirilmiş veya taşınmış bir defter, defter dışındaki okunabilir bir dosyayı kapak olarak gösterebilir. Önizleme sınırsız okur. Android kapak işleyicisi, çözümleyemediği baytları sakladığından EPUB da bu baytları kapak girdisine koyabilir.

**Çözüm** — Yalnız uygulamanın ürettiği tek parçalı kapak adlarını kabul edin. Desteklenen eski adlar için kanonik yolun normal bir dosya olarak defterin içinde kaldığını doğrulayın. Dosyayı boyut sınırıyla açın ve raster doğrulamasını geçmeyen baytları dışa aktarmayın.

## Orta

### M01 — Koyu PDF’nin renk ve sayfalanma sözleşmesi cihazda doğrulanmıyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/HtmlUretici.kt:225–249,281–297`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/renk/KontrastKoruma.kt:42–47,126–139`, `kmp/shared/src/androidMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/AndroidPdfUretici.kt:193–199,228–239`, `kmp/shared/src/commonTest/kotlin/com/vktx71/tefsirdefteri/disaaktarma/UreticiTest.kt:143–155`.

**Sebep ve etki** — Bütün belge tek bir tablo satırına sarılıyor ve koyu kenarlar Chromium’un sayfa bölme, arka plan boyama ve tablo üst/altbilgisi davranışına bağlı. Yazdırma, yükleme çağrılarından sonra sabit 400 milisaniyede başlıyor. Geç hazırlanan yazı tipi ve farklı WebView sürümleri için görüntü sonucu doğrulanmış değil. Renk düzeltmesi alfa içeren onaltılık renk ve modern bileşen sözdiziminin bir bölümünü tanımıyor. Bu renkler koyu sayfada okunmaz kalabilir.

**Çözüm** — Desteklenmeyen ön ve arka plan renklerini okunabilir tema renklerine döndürün. Mümkünse yazı tipi ve çizim hazır olma sinyaline bağlayın. Çok sayfalı gerçek PDF’leri API 26 ve güncel WebView üzerinde rasterleştirip kenarların koyuluğunu, metin kontrastını, ilk ve son satırları, Arapça yazıyı ve görselleri denetleyin.

### M02 — Arapça ve İngilizce çıktıların üst düzey dil bilgisi Türkçe kalıyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/HtmlUretici.kt:66,254`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/EpubUretici.kt:15,119–124`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/DisaAktarici.kt:68–88`.

**Sebep ve etki** — HTML ve PDF kökü Türkçe olarak işaretleniyor. EPUB seçenekleri de üretim çağrısında dil verilmediği için Türkçeyi kullanıyor. Bölümlerde dil etiketi olsa da başlık, kapak ve içindekiler yanlış sesle okunabilir ve Arapça başlıklarda başlangıç yönü hatalı olabilir.

**Çözüm** — Belge dilini üretim isteğinde taşıyın ve çıktı üst bilgisine, yerelleştirilmiş başlıklara ve gezinme metinlerine uygulayın. Kaynağa özgü dil ve yön bilgilerini bölümde koruyun. Kullanıcı metninde otomatik yönü kullanın.

### M03 — PDF ve HTML içindekiler bağlantıları kaynak kimlikleriyle çakışabiliyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/HtmlUretici.kt:29–37,203–219`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/HtmlIsleyici.kt:85–112`.

**Sebep ve etki** — Üretici bölüm çapalarını kendi numaralarıyla eklerken temizleyici kaynak içindeki `id` ve `name` değerlerini bırakıyor. Farklı kaynaklar aynı kimliği tekrarlayabilir veya üretilmiş bölüm hedefiyle çakışabilir. İçindekiler yanlış bölüme gidebilir. HTML temizleme bloğu etiket ve öznitelik ret listesine dayandığı için yeni veya beklenmeyen biçimler de çıktıya taşınır.

**Çözüm** — Kaynağın kimliklerini bölüm ön ekiyle adlandırın ve yerel bağlantıları birlikte dönüştürün. Gereksiz kaynak kimliklerini kaldırın. HTML ve EPUB’da kullanılan biçimlendirme öğeleri, öznitelikler ve CSS özellikleri için izin listesi oluşturun, etkin içerik ve dış kaynak istekleri için regresyon örnekleri ekleyin.

### M04 — FileProvider paylaşım kökü bütün dosya sistemini kapsıyor

**Konum** — `kmp/androidApp/src/main/res/xml/dosya_yollari.xml:3–6`, `kmp/androidApp/src/main/AndroidManifest.xml:31–38`, `kmp/androidApp/src/main/kotlin/com/vktx71/tefsirdefteri/AndroidPlatformHizmetleri.kt:110–135`.

**Sebep ve etki** — `root-path` cihaz kökünü kapsıyor. Ayrıca iki uygulama kökünün tamamı tanımlanmış. Provider dışa kapalı ve çağrılar tekil dosyaya okuma izni veriyor. Mevcut çağrı yollarında başka uygulamaya yetkisiz dosya aktarıldığı doğrulanmadı. Ancak bir yanlış yolun paylaşım katmanına gelmesi halinde yapılandırma onu uygulama çıktılarıyla sınırlamaz.

**Çözüm** — Paylaşılacak dosyanın kanonik yolunu çıktı dizini altında doğrulayın. İkincil disk dahil paylaşılacak belgeleri dar kapsamlı bir paylaşım dizinine hazırlayın ve yalnız o dizini sağlayıcıya açın. [Android FileProvider güvenlik rehberi](https://developer.android.com/privacy-and-security/risks/file-providers)

### M05 — Yanlış veya erişilemeyen dosya açma ve paylaşma hatası görünür değil

**Konum** — `kmp/androidApp/src/main/kotlin/com/vktx71/tefsirdefteri/AndroidPlatformHizmetleri.kt:110,119–150`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/bilesen/UretilenBelgelerBolumu.kt:103–109`.

**Sebep ve etki** — İçerik adresi ve seçici `baslat` işlevinin hata sınırına girilmeden oluşturuluyor. Yol eşleme hatası callback dışına fırlayabilir. Başlatma hatası `false` dönerse belge listesi sonucu okumuyor. Dosya silindiğinde, harici depolama ayrıldığında veya uygun uygulama bulunmadığında işlem sessizce sonuçsuz kalabilir.

**Çözüm** — Adres oluşturmayı ve Intent başlatmayı aynı hata dönüşüne alın. Yetki, kayıp dosya ve uyumlu uygulama eksikliğini kullanıcıya ve TalkBack’e duyurulan mesajlara bağlayın.

### M06 — Kaynakların tümü için şifresiz ağ trafiğine izin veriliyor

**Konum** — `kmp/androidApp/src/main/res/xml/ag_guvenligi.xml:10–15`, `kmp/androidApp/src/main/AndroidManifest.xml:15–16`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/kaynak/Ag.kt:70–71,105–125,269–271`.

**Sebep ve etki** — İstisna tüm alanlara uygulanıyor ve HTTPS’ten HTTP’ye geçişi engelleyen ayrı bir kural bulunmuyor. Şifresiz kaynak içeriği ve bulunamadı cevabı ağ üzerinde değiştirilebilir. Değişen veri önbelleğe ve kitaba taşınabilir.

**Çözüm** — Desteklenen kaynaklarda HTTPS kullanın. Zorunlu eski kaynaklar için doğrulanmış tam alan adıyla istisna tanımlayın. HTTPS’ten şifresiz adrese yönlendirmeyi reddedin ve şifresiz içeriği kullanan kaynakları arayüzde belirtin.

### M07 — Kaynak ayrıştırıcıları beklenmeyen sayfayı veya ayeti de önbelleğe alabiliyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/kaynak/TefsirIndirici.kt:250–255,275–293,381–386,487–492`.

**Sebep ve etki** — Bazı kaynaklarda göreli çerçeve adresi nihai belge adresi yerine çıplak site köküne göre oluşturuluyor. Beklenen çerçeve veya içerik kapsayıcısı bulunmayınca sarmalayıcı ya da arıza sayfası tefsir olarak saklanabiliyor. Ayet listesi beklenen JSON kaynağı, doğrulama listesi boş veya geçersizken içeriği kabul edebiliyor.

**Çözüm** — Nihai ağ adresini ayrıştırıcıya geçirin ve göreli adresi buna göre çözün. Kaynak şablonunda zorunlu seçicileri ve ayet alanlarını açıkça tanımlayın. Eksik, bozuk veya eşleşmeyen sonucu ayrıştırma hatası olarak işaretleyin.

### M08 — Büyük kaynak sonuçları ve indirme listeleri toplam bellek sınırına sahip değil

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/kaynak/TefsirIndirici.kt:524–539,571–582`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/cekirdek/Indirme.kt:110–115,142–146`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/bilesen/IndirmeGorunumu.kt:132–134,185–186,221–231`.

**Sebep ve etki** — Tek ağ yanıtının sınırı, çok sayıda sayfayı biriktiren kaynakları ve bellekte tutulan ayrıştırılmış JSON’ların toplamını sınırlamıyor. Büyük iş listelerinde her tamamlamada büyüyen sonuç ve kalan iş listeleri kopyalanıyor. Tüm hata satırlarının tek seferde bileşime alınması, ağ işlemi bitse bile ekranı yavaşlatabilir.

**Çözüm** — Kaynak başına toplam bayt sınırı, ağırlıklı önbellek ve kademeli ayrıştırma kullanın. İndirme sonuçlarını eklemeli bir yapıda tutup arayüz için aralıklı anlık görüntü çıkarın. Hata listesini tembel liste ile gösterin.

### M09 — İndirme durumu, başlatma hatası veya yeni denemeyle çakışınca takılabiliyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/bilesen/IndirmeGorunumu.kt:112–154,208`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterEkrani.kt:139–146,264`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterBilgiSekmesi.kt:209–230`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/cekirdek/Indirme.kt:110–121,135–140`.

**Sebep ve etki** — “Sürüyor” ataması, önbellek taramasını kapsayan hata ve iptal sınırından önce yapılır. Öğe durumunu ekrandaki birden çok çağrı aynı anda değiştirebilir. Önceki denemenin temizliği yeni kuyruğu kaldırabilir. Bir dosyanın varlığı denetlendikten sonra okuma sonucu kayıp gelirse de sayaç önbelleği hazır sayabilir.

**Çözüm** — Deneme kimliğini tutan tek indirme sahibi kullanın. Ön taramayı hata ve iptal sınırına alın. Gerçek önbellek okumasını hazır saymanın koşulu yapın. Bulunamayanı, hatayı ve iptali ayrı durumlar olarak duyurun ve genel hata ekranındaki yeniden denemeyi son isteğe bağlayın.

### M10 — Yerel kaynakta kabul edilen dizin adları indirme ve okumada sessizce eleniyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/kaynak/YerelKaynaklar.kt:90–94,109–117,150–157`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/kaynak/TefsirKaynaklari.kt:99–103,115–117`.

**Sebep ve etki** — Yerel künye alt dizinleri, boşlukları ve Unicode adları kabul ediyor. Daha sonra aynı dizin adı tek parça ASCII tefsir kimliği gibi doğrulanıyor. Kullanıcı kaynağı katalogda görürken içeriği yüklenmeyebilir.

**Çözüm** — Sabit, güvenli tefsir kimliği ile göreli içerik yolunu ayrı alanlarda saklayın. İçe aktarmada ve okumada içerik konumunun kanonik depo kökünde kaldığını doğrulayın.

### M11 — Büyük yazıda sabit ağaç ve iki panel okuma alanını daraltıyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/tema/Pencere.kt:19–26`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/tema/Bosluk.kt:30,42`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterEkrani.kt:281–288`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/OkumaSekmesi.kt:150–156,226–259`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/secim/AyetSecici.kt:301–318`.

**Sebep ve etki** — Orta pencere sınırında sabit 320 dp ağaçtan sonra iki okuma paneline yaklaşık 140’ar dp düşebilir. Yüzde 200 yazı ve yatay ekranda üst kontroller kalan yüksekliği tüketebilir. Ayet aralığı satırı iki tek satırlık alanla eylemi aynı sıraya sığdırmaya çalışır.

**Çözüm** — Panel kararını ağacın ardından kalan genişlik ve etkin yazı ölçeğine göre verin. Gerekirse tek panele dönün, üst kontrolleri kaydırılabilir yapın ve aralık alanlarını alt alta alın. 320, 360 ve 600 dp pencerelerde yüzde 200 yazıyla ve TalkBack’le ana akışları sınayın.

### M12 — TalkBack etiketi Arapça arayüzde karşılaştırma panelinin ters tarafını söylüyor

**Konum** — `kmp/shared/src/androidMain/kotlin/com/vktx71/tefsirdefteri/ui/DilSaglayici.android.kt:25–27`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/OkumaSekmesi.kt:150–156`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterEkrani.kt:405–435`, `kmp/shared/src/commonMain/composeResources/values-ar/strings_defter.xml:19,30–31`.

**Sebep ve etki** — Arapça yerleşim ikinci paneli fiziksel olarak sola taşır. Eylem ve ekran okuyucu etiketleri onu sağ panel diye adlandırır. TalkBack kullanıcısı seçimin hangi panelde açılacağını yanlış öğrenir.

**Çözüm** — “Ana okuma paneli” ve “Karşılaştırma paneli” adlarını kullanın veya fiziksel yönü etkin yerleşim yönünden türetin. Görünür düğmenin ve özel erişilebilirlik eyleminin aynı hedefi söylemesini sağlayın.

### M13 — Sistem dil seçimi ile uygulama içi dil iki ayrı doğruluk kaynağı

**Konum** — `kmp/androidApp/src/main/AndroidManifest.xml:17`, `kmp/androidApp/src/main/kotlin/com/vktx71/tefsirdefteri/AndroidPlatformHizmetleri.kt:277–280`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/UygulamaKoku.kt:66–78`, `kmp/shared/src/androidMain/kotlin/com/vktx71/tefsirdefteri/ui/DilSaglayici.android.kt:15–27`.

**Sebep ve etki** — Android uygulama dili ayarını sunar. Yerel bileşenler sistem seçimini alırken Compose kökü JSON’daki dili ve yerleşim yönünü uygular. Android ayarlarından dil değiştirilince seçiciler ve uygulama ekranı farklı dil veya yönde kalabilir.

**Çözüm** — API 33 ve üzerinde uygulamaya özgü Android dilini tek doğruluk kaynağı yapın. Daha eski cihazda saklanan seçimi kullanın. Sistem yönü, Compose yönü ve bildirim kaynakları için aynı dil değişimini gözleyin.

### M14 — Galeri görselinde sıkıştırılmış dosya sınırı piksel belleğini sınırlamıyor

**Konum** — `kmp/androidApp/src/main/kotlin/com/vktx71/tefsirdefteri/AndroidPlatformHizmetleri.kt:191–198`, `kmp/shared/src/androidMain/kotlin/com/vktx71/tefsirdefteri/kapak/Kapak.android.kt:68–92`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/kapak/Kapak.kt:149–155`.

**Sebep ve etki** — Dosya boyutu sınırlı olsa da bitmap tam boy çözülüyor ve ikinci tuval ayrılıyor. Küçültme yalnız yüksekliği sınırlar. Bellek hatasında veya JPEG daha büyük çıktığında özgün veri gönderilir. Özgün biçim PNG dışındaysa JPEG olarak etiketlenebilir ve bazı EPUB okuyucularında kapak açılmaz.

**Çözüm** — Başlıktan genişlik, yükseklik ve toplam pikseli denetleyin. Örneklenmiş çözümleme kullanın. Geçersiz veya aşırı büyük görseli reddedin. Kabul edilen görseli gerçek uzantı ve içerik türüyle saklayın.

### M15 — PDF üretimi kapanan etkinliği işlem bitene kadar tutabiliyor

**Konum** — `kmp/shared/src/androidMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/AndroidPdfUretici.kt:55–60,130–158,202–205,242–258`, `kmp/androidApp/src/main/kotlin/com/vktx71/tefsirdefteri/AnaEtkinlik.kt:40–43`.

**Sebep ve etki** — PDF işini uygulama kapsamı başlatıyor, ancak WebView varsa etkinlik bağlamıyla oluşturulup etkinlik penceresine bağlanıyor. Etkinlik kapanırken köprü kopuyor, başlamış PDF işlemi bundan haberdar olmuyor. WebView, kapanan etkinliği ve görünüm ağacını usulüne uygun temizleme, zaman aşımı veya iptale kadar tutabilir. Bu aralıkta çizim kesilirse uzun bekleme oluşabilir.

**Çözüm** — PDF’yi etkinlikten bağımsız bir motorla üretin. WebView tutulacaksa görünüm sahibinin kapanışını gözleyip tek bir temizleme yoluyla işi bitirin veya güvenli bir noktadan yeniden başlatın. Pencere kapanması ile PDF yazma geri çağrılarının sırasını cihazda sınayın.

### M16 — PDF WebView genel dosya erişimini açıyor

**Konum** — `kmp/shared/src/androidMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/AndroidPdfUretici.kt:138–143,207–226,257–258`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/HtmlUretici.kt:253–257`.

**Sebep ve etki** — Yalnız uygulamanın hazırladığı HTML okunacak olsa da WebView `allowFileAccess` ayarını açıyor ve `file://` kökeni kullanıyor. JavaScript ve ağ kapalı, belge güvenlik politikası ve istek filtresi mevcut. Bu yapı, tek belgeye erişimi WebView’in genel dosya erişimi yerine uygulama filtresinin doğru çalışmasına bağlıyor.

**Çözüm** — `WebViewAssetLoader` veya yalnız hazırlanmış belgeyi sunan yapay HTTPS kökeni kullanın. Dosya, içerik ve ağ erişimini kapalı tutun ve izinli belge dışı isteklerin engellendiğini cihazda doğrulayın. [Android WebView dosya erişimi rehberi](https://developer.android.com/privacy-and-security/risks/webview-unsafe-file-inclusion)

## Küçük

### C01 — Sihirbazda planlanan indirme ve özet adımı görünmüyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/sihirbaz/SihirbazEkrani.kt:79–87,108–110,134–144`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterEkrani.kt:139–146,177–184`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterBilgiSekmesi.kt:209–230`.

**Sebep ve etki** — Sihirbaz üç adımda doğrudan defteri açıyor. İndirme ve tarama defter açılınca başlıyor. İndirme ayrıntılarına Defter sekmesinden ulaşılabiliyor. Kullanıcı planlanan son adımda özet görüp yeniden deneyemiyor veya otomatik tarama tercihi belirleyemiyor.

**Çözüm** — Dördüncü adımda indirme özetini ve yeniden denemeyi gösterin. Tefsir seçimine otomatik tarama seçeneğini ekleyin ve açılan defterin bunu kullanmasını sağlayın.

### C02 — Aralık girişinde taşan bitiş değeri tek ayete dönüşüyor

**Konum** — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/secim/AyetSecici.kt:301–318`, `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/cekirdek/AyetAyristirici.kt:68–73`.

**Sebep ve etki** — Boş bitiş ile sayı aralığını aşan bitiş aynı sonuca düşebilir. Kullanıcı görünen girdiyle uyuşmayan tek ayet seçimi alır. Hızlı ayrıştırma ayırıcıları Arapça virgül ve noktalı virgülü de kapsamıyor.

**Çözüm** — Boş bitiş ile geçersiz sayıyı ayrı doğrulayın. Hatalı alanı ve açıklamasını TalkBack’e bildirin. Arapça noktalama işaretlerini hızlı girişte tanıyın.

### C03 — Dağıtım doğrulaması beklenen sertifikayı ve artan sürüm kodunu denetlemiyor

**Konum** — `.github/workflows/android-kmp.yml:113–126,152–164`, `kmp/androidApp/build.gradle.kts:33–38`.

**Sebep ve etki** — İş akışı etiket ile görünen sürüm adını ve APK’nın geçerli bir imzası olduğunu doğruluyor. İmzalayan sertifika kimliği sabit beklenen değerle karşılaştırılmıyor. `versionCode` şu anda 1 ve sonraki yayınlarda artırılmasını denetleyen bir adım yok. Yanlış anahtar veya sürüm kodu kullanıcıların güncellemesini engelleyebilir.

**Çözüm** — İmzadan çıkan sertifikanın SHA-256 özetini depoda beklenen açık sertifika özetiyle karşılaştırın. Aday Android sürüm kodunun önceki yayımlanmış sürümden büyük olmasını yayın koşulu yapın.
