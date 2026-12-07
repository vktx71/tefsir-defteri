# Dörtlü son denetim (Astra, Carbon, Neon, Opus) düzeltmeleri

Tarih: 7 Aralık 2026. Dal: `gelistirme` (taban `4c77a6c`). Commit atılmadı.

## Kritik

**Tefsir Sitesi, kaynak 001 (Opus K1, Astra Önemli).** Sitenin ayet sayfalarının çoğunda tefsirle ilgisi olmayan 1x1 boyutlu bir "Bislam" çerçevesi var. İndirici herhangi bir çerçeve görünce sayfayı sarmalayıcı sayıyor, sonra "SolTefsir" çerçevesini bulamayınca ayeti düşürüyordu. Artık yalnız katalogda adı verilen çerçeve varsa çerçeve yolu izleniyor. Öteki sayfalara çerçevesiz sayfa kuralı uygulanıyor: başlıkta istenen ayet ve sure numarası aranıyor. Düzeltme `TefsirIndirici.kt` içindeki `cerceveVarMi` işlevinde. Gerçek ağ denemesinde Beydâvî, Celâleyn ve Elmalılı'nın Fâtiha 1, Bakara 255 ve Yâsîn 1 ayetleri ile islamilimleri.com Celâleyn birlikte 12'de 12 indi; önceden 6'da 0 iniyordu. İnen içerik gerçek tefsir metni, Türkçe karakterler doğru.

**islamilimleri.com, kaynak 002 (Opus Ö1).** Site kapanmamış, ama "SolTefsir" çerçevesi artık tefsirsitesi.com'daki aynı sayfayı gösteriyor. Kataloğa yeni bir `iframe_allowed_hosts` alanı eklendi ve 002 için yalnız `www.tefsirsitesi.com` alan adına izin verildi. Başka bir alan adına giden çerçeve hâlâ engelleniyor. `config/kaynaklar.json` ile paketteki katalog birebir aynı tutuldu. Not: Python sürümü bu alanı tanımadığı için orada 002 hâlâ çalışmaz.

**HTTPS (Astra Önemli) uygulanamadı.** İki sitede de HTTPS bozuk. tefsirsitesi.com'un sertifikası www.example.com adına, islamilimleri.com'unkinin süresi dolmuş. Bu yüzden düz HTTP'de kalındı. Alan adı, bağlantı hedefi ve çerçeve izinleri eskisi gibi denetleniyor.

**Klasör taşıma güvenliği (Astra Kritik; Opus Ö2 ve Ö3).** Hazırlık klasörü artık hedefin içinde açılıyor. Adı her taşımada rastgele bir ekle benzersiz (`.tefsir-defteri-tasima-<rastgele>`). Klasör yalnız yeni oluşturulabiliyorsa kullanılıyor; önceden var olan hiçbir klasöre dokunulmuyor. Eski sürümün sabit adlı günlüğü geri alınırken yalnız taşıma listesindeki ve özeti tutan dosyalar siliniyor. Hazırlık hedefin içinde olduğu için üst klasörün yazılabilir olması gerekmiyor. Bu, Flatpak'te doğrudan "Belgeler"i ya da USB belleğin kökünü seçmeyi mümkün kılıyor; taşıma da hep aynı dosya sisteminde kalıyor. Hedefe yazılamıyorsa "Hedef klasöre yazılamıyor" iletisi veriliyor. Ham Java iletisi kullanıcıya gösterilmiyor: dosya sistemi hataları Türkçe nedenlere çevriliyor ve bunların İngilizce ile Arapça karşılıkları eklendi. Ayarlar'da sonuç iletisi artık işlemi başlatan klasör satırının altında çıkıyor ve kendiliğinden görünür alana kaydırılıyor.

**Yayın iş akışları (Carbon K-1).** `windows-yayin.yml` artık KMP'yi derliyor. Önce testler koşuyor, ardından MSI ve EXE paketleri üretiliyor, paket duman testinden geçiyor ve dosyalar `TefsirDefteri-<sürüm>.msi` / `.exe` adlarıyla, `.sha256` özetleriyle yükleniyor. Uygulama içi güncelleyici bu adları arıyor.

`flatpak-yayin.yml` artık KMP'yi derliyor: testler, metainfo sürüm denetimi, Compose dağıtımı, freedesktop 25.08 çalışma zamanı ve `depo_uret.sh` (`TD_MANIFEST` ile). Yayın, Python'un uygulama kimliği olan `io.github.vktx71.TefsirDefteri` ile çıkıyor. Böylece depoyu eklemiş kullanıcılar güncellemeyle KMP'ye geçiyor ve aynı kum havuzundaki Python ayarları ilk açılışta göç ediyor. Nihai kimlikli manifesti `kmp/packaging/flatpak/yayin_hazirla.sh` üretiyor; yerel yan yana kurulum (`kur.sh`) `.Kmp` kimliğinde kaldı.

`android-kmp.yml` artık `v*` etiketinde de imzalı APK üretip aynı yayına ekliyor. Sürüm denetimi `kmp/gradle.properties` dosyasına taşındı. Eski denetim `versionName = "..."` biçimini arıyordu, ama dosyada artık değişken kullanıldığı için zaten çalışmıyordu.

Yeni `kmp-masaustu.yml` her değişiklikte masaüstü, CLI ve ortak çekirdek testlerini, CLI kurulumunu ve dağıtım denetimini koşuyor. Yayını ilk açan akış onu taslak açıyor; Windows akışı kendi dosyalarını doğruladıktan sonra yayını görünür yapıyor.

Metainfo sürümü 0.17.1'e çekildi, kategoriler `.desktop` ile eşitlendi, GPL ve Amiri OFL lisansları pakete eklendi.

## Önemli

Önbellek taşıması yarıda kesildiğinde artık ayar bozulmuyor (Carbon Ö-1). İşlem günlüğünde hedef olarak `<kök>/sources` yazıyor, ayar ise kökü tutuyor; karşılaştırma ve geri yazma artık buna göre yapılıyor.

Çoklu panelde dipnot bağlantısı artık yalnız tıklandığı paneli kaydırıyor (Carbon Ö-2, Neon Önemli 1). Dosya düzeyindeki ortak liste durumu kaldırıldı.

Yerel kaynak silme ve ekleme hatası temizliği artık ham `startsWith` yerine dizin sınırıyla denetleniyor (Carbon Ö-3). "yerel-kaynaklar-arsivim" gibi aynı önekli bir kullanıcı klasörü silinmiyor.

Çift sürümlü JAR'lar incelendi (Carbon Ö-4). Eski sürümlerin hepsi sıfır sınıflı boş yönlendirme JAR'ı; çalışma anında çakışma yok. Yine de `kmp/packaging/dagitim_denetle.sh` eklendi: aynı adlı iki JAR'da da sınıf bulunursa yayın duruyor. Betik CI'da ve `kur.sh` içinde çalışıyor.

Görünüm menüsündeki kırpılma giderildi (Opus O5). Satır tek satırlık metinde 32 dp kalıyor; metin iki satıra kırılırsa satır büyüyor.

Flatpak başlatıcısı (Opus O2, Neon Orta 1, Carbon O-6). Belgeler klasörü `xdg-user-dir`, `user-dirs.dirs`, sonra var olan Belgeler ya da Documents sırasıyla, yalnız yazılabilirse seçiliyor. `TEFSIR_DEFTERI_VERI` artık yalnız defter kökünü değiştiriyor ve yalnız yazılabiliyorsa kullanılıyor. Klasör değişimi (`cd`) yalnız argümansız açılışta yapılıyor. `--cli` ile paketteki konsol başlatıcısı çalışıyor. `JAVA_TOOL_OPTIONS` kaldırıldı; aynı ayar jpackage `.cfg` dosyasına yazılıyor.

`recent` komutu tarihi yerel saat diliminde gösteriyor (Opus Ç6).

## Orta ve küçük

`pin --json` çalışıyor (Carbon Kü-4). `kaynak ekle` yardımı ve kılavuz, klasörün yerinde bağlandığını doğru anlatıyor (Astra, Opus Ç7).

Tam ekranda arama çubuğu açıkken ya da tümü seçiliyken Esc önce onu kapatıyor (Neon Orta 2). Defter kapalıyken F11 sonrası menü etiketi ve Esc doğru çalışıyor (Carbon Kü-1).

Dışa aktarmada sure adları belge dilinde yazılıyor (Carbon O-1).

Python göçü (Astra Orta, Carbon O-4). Yerel kaynak kayıtları kopyalanamazsa işaret bırakılıyor ve sonraki açılışta yeniden deneniyor. Son açılma zamanları ve `owned_projects.json` alınıyor. Ayarda proje klasörü yazmıyorsa Python'un varsayılan "Tefsir Defteri Projeleri" klasörü de denetleniyor.

Ayarlar'da elle yazılan yolda `~` ev klasörüne genişletiliyor; göreli yol hata iletisiyle reddediliyor (Carbon O-5).

Arapça arayüzde ağaçta Sol ve Sağ ok yönleri çevrildi (Carbon Kü-2). Ctrl+F aramasında elif-hemze, elif maksure ve te merbuta eşleniyor (Opus Ç10). Sağ tık artık "Tümünü seç" seçimini silmiyor (Carbon O-2'nin birinci kısmı). Flatpak README'si önbellek konumu, kimlik, göç, `--cli` ve izinler açısından güncellendi.

Ele alınmayanlar: PDF'te Arapça metnin aranabilmesi (Opus O1), indirme özetinin üzerine yazılması (Opus O4, kodda doğrulanmadı), tablo hücresinde çeviriyazılı arama (Carbon O-3), Skiko yazılımsal çizim yedeği (Carbon Kü-3), salt okuma komutlarının klasör açması (Opus Ç8), hiza denetimi çıktısı (Opus Ç11) ve menü vurgusu (Opus Ç12). Python sürümünün Windows güncelleyicisi `-Kurulum.exe` aradığı için Python kullanıcıları KMP yayınını kendiliğinden almaz; bu geçiş ayrıca düşünülmeli. Windows MSIX çıktısı Python'a bağlı olduğu için KMP iş akışından çıkarıldı.

## Yeni testler

Kaydedilmiş gerçek sayfalarla iki regresyon testi eklendi: Bislam çerçeveli Tefsir Sitesi sayfası ve tefsirsitesi.com'a giden islamilimleri çerçevesi. Katalogdaki ek alan adı alanı da test ediliyor.

Taşıyıcı için: yabancı klasörün korunması (taşımada ve geri almada), eski sabit adlı günlük, hazırlığın hedefin içinde açılması, istisna iletilerinin çevrilmesi ve gerçek dosya sisteminde salt okunur üst klasör (`GercekTasimaTest`).

Kapsayıcı için: yarım kalan önbellek taşıması ve kök çıkarımı. Gerçek Compose arayüz testiyle iki panelde dipnot bağlantısı (`PanelCapaArayuzTest`); bu test eski kodla düşüyor, yenisiyle geçiyor. Menü satırı yüksekliği (`MenuSatiriArayuzTest`).

Ayrıca: Esc'nin önce yerel öğeyi kapatması, F11 etiketi, metainfo sürümü ve kategoriler, `TEFSIR_DEFTERI_VERI`, Python göçünün son açılma ve sahiplik alımı ile yerel kaynak yeniden denemesi, hata iletisinin tamamen yerelleştirilmesi, dışa aktarmada sure adı, `~` genişletmesi, dizin sınırı, Arapça arama, sağdan sola ok yönü, `pin --json` ve `recent` yerel tarihi.

## Doğrulama

Tek Gradle çalıştırmasında `:shared:masaustuTest`, `:shared:testAndroidHostTest`, `:desktopApp:jvmTest`, `:cli:test`, `:desktopApp:compileKotlinJvm`, `:cli:installDist` ve `:androidApp:assembleRelease` koşturuldu; sonuç BUILD SUCCESSFUL. Test sayıları:

- masaustuTest: 539 test
- testAndroidHostTest: 423 test
- desktopApp jvmTest: 35 test
- cli test: 51 test

Hepsinde başarısızlık, hata ve atlanan test sıfır. `apksigner verify` v2 şemasıyla doğruladı. İmzacı sertifikasının SHA-256 özeti, `imza-sertifikasi.sha256` dosyasındaki değerle aynı.

Kurulu CLI ile gerçek ağ indirmesi (12'de 12), `pin --json`, `recent` ve `kaynak ekle --help` elle denendi. Dağıtım denetim betiği gerçek `createReleaseDistributable` çıktısında geçti. İş akışlarının dördü de YAML olarak ayrıştırıldı. GitHub üzerinde ise çalıştırılmadılar: Windows ve Flatpak yayın adımları ilk etiketle doğrulanmalı. Flatpak paketi de bu ortamda derlenemedi; çalışma zamanı kurulu değil ve ad alanı izni yok.
