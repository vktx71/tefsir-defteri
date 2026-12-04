# Tefsir Defteri — Python'da Var Ama Kotlin'de Eksik veya Yarım Kalan Özellikler Denetim Raporu

İncelenen dal ve commit: `gelistirme` dalı, commit `4b0f36f`
Kapsam: Python masaüstü ve komut satırı (`src/`) ile Kotlin Multiplatform ortak çekirdek, masaüstü, Android ve komut satırı (`kmp/`) satır satır karşılaştırması.
Not: `config/kaynaklar.json` ve `config/tefsirler.json` katalog dosyaları iki tarafta bayt bayt aynıdır. Bu raporda yalnızca Python tarafında var olup Kotlin tarafında hiç bulunmayan ("Hiç yok") ya da eksik, farklı veya hatalı çalışan ("Yarım") maddeler somut kod kanıtlarıyla listelenmiştir.

---

## Bölüm 1: Ayarlar Penceresi ve Uygulama / Proje Ayarları (12 Madde)

### Madde 1: Proje bazlı dışa aktarma alt ayarları arayüzü (`export_settings`: PDF yazı boyutu, biçim bazlı kapak ve içindekiler, HTML yazı tipi gömme)
- Python karşılığı: `src/core/project.py:40-55, 358-378, 1004-1020` ve `src/gui/project_settings_dialog.py:59-68, 234-295, 315-328` içinde `Dosya > Proje Ayarları...` penceresinde PDF (`include_cover`, `include_toc`, `font_size` 8 ile 24 arası), EPUB (`include_cover`) ve HTML (`include_toc`, `embed_font`) sekmeleri bulunur.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/cekirdek/Defter.kt:215-225`, `DefterJson.kt:182-201, 259-272` ve `uygulama/DisaAktarici.kt:171-209` bu alanları `.tdp` dosyasından okuyup üretimde uygular; ancak arayüzün hiçbir ekranında (`ui/defter/DefterBilgiSekmesi.kt`, `ui/defter/DisaAktarSekmesi.kt`, `ui/bilesen/DisaAktarmaSecenekleri.kt`) bu ayarları gösteren veya değiştiren denetim yoktur. Ayrıca PDF `font_size` için `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Tanimlar.kt:140-155` içinde komut satırı seçeneği de yoktur.
- Kullanıcıya etkisi: Kullanıcı arayüzden PDF yazı boyutunu büyütemez, biçim bazlı içindekiler tablosunu veya HTML gömülü yazı tipini kapatamaz; Python sürümünde `include_cover: false` kaydedilmiş bir `.tdp` açıldığında kapak seçilse bile kapaksız çıktı üretilir ve arayüzden düzeltilemez.
- Önem derecesi: Kritik

### Madde 2: Uygulama genelinde kaynak başına yönlendirme arama kelimeleri ayarı (`settings.json["crossref_keywords"]`)
- Python karşılığı: `src/gui/settings_dialog.py:132-162, 432-452`, `src/gui/main_window.py:1522-1524, 1959-1965` ve `src/cli.py:855-859` uygulama ayarlarında tüm kaynaklar için varsayılan yönlendirme kelimelerini düzenletir, `settings.json` içine kaydeder ve `proje > uygulama > katalog` önceliğiyle hem arayüzde hem komut satırında uygular.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/yonlendirme/YonlendirmeTaramasi.kt:83, 246-248` içinde `uygulamaKelimeleri` parametresi bulunmasına rağmen `uygulama/Ayarlar.kt:43-70` (`UygulamaAyarlari`) içinde alanı yoktur, `ui/giris/AyarlarSekmesi.kt` içinde düzenleme kutuları yoktur ve `ui/defter/DefterModeli.kt:579, 667` ile `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:795` her zaman boş harita geçirir (yalnız defter bazlı `DefterBilgiSekmesi.kt:413-453` çalışır).
- Kullanıcıya etkisi: Kullanıcı bir kaynağın (örneğin `006` Quran.com veya özel yerel kaynağın) yönlendirme kelimesini uygulama genelinde bir kez tanımlayamaz; her defterde ayrı ayrı girmek zorunda kalır.
- Önem derecesi: Önemli

### Madde 3: Ayarlar ekranında varsayılan biçim PDF değilken varsayılan PDF teması (`pdfTema`) seçiminin gizlenmesi
- Python karşılığı: `src/gui/settings_dialog.py:54-67` ve `src/utils/file_utils.py:528` içinde varsayılan PDF teması (`Açık`, `Koyu`, `İkisi birden`) her zaman görünür ve değiştirilebilir.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/giris/AyarlarSekmesi.kt:341-345` ortak `ui/bilesen/DisaAktarmaSecenekleri.kt:72` bileşenini çağırır; `if (DisaAktarmaBicimi.PDF in bicimler)` koşulu yüzünden varsayılan çıktı biçimi yalnız `EPUB` iken (`uygulama/Ayarlar.kt:52`) kullanıcı Ayarlar ekranında varsayılan PDF temasını göremez ve değiştiremez.
- Kullanıcıya etkisi: Varsayılan biçimi EPUB tutan ama ara sıra PDF üreten veya CLI `export --format pdf` kullanan kullanıcı, Ayarlar ekranında varsayılan PDF temasını bulamaz.
- Önem derecesi: Önemli

### Madde 4: Önbellek taşıma ve temizleme öncesinde çalışan arka plan indirmelerinin durdurulmaması ve temizleme hatalarının bildirilmemesi
- Python karşılığı: `src/gui/settings_dialog.py:257-297, 352-369` ve `src/gui/main_window.py:1458-1491` önbelleği silmeden veya taşımadan önce çalışan arka plan indirmesini `cancel_and_wait()` ile durdurur, durdurulamazsa `CACHE_BUSY_ERROR` verir ve dosya silme hatalarını kullanıcıya bildirir.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/UygulamaKapsayici.kt:385-423, 456, 464-468` ve `ui/giris/AyarlarSekmesi.kt:134-137, 327-331` açık defter oturumlarındaki aktif indirme işlerini (`IndirmeIsi`, `cekirdek/Onbellek.kt:119-137`) durdurmadan önbellek taşıma/temizleme başlatır ve temizleme hatalarını ekrana yansıtmaz.
- Kullanıcıya etkisi: Masaüstünde indirme sürerken Ayarlar'a geçilip önbellek taşındığında veya temizlendiğinde indirme işçisi eski önbellek klasörüne yazmayı sürdürür; taşıma doğrulaması `"Taşıma sırasında dosya değişti"` hatasıyla kırılabilir veya temizlenen klasör yeniden oluşur.
- Önem derecesi: Kritik

### Madde 5: Önbellek klasörü değiştirirken eski önbelleği silme seçeneği, `sources/` kapsam sınırı, doğru taşıma metni ve elle yol girişi
- Python karşılığı: `src/gui/cache_move_dialog.py:12-72`, `src/gui/cache_move_progress_dialog.py:14-105` ve `src/gui/settings_dialog.py:85-93, 164-173, 370-424` üç seçenek sunar (`Yeni dizine taşı`, `Taşıma, eski önbelleği sil`, `Taşıma, eski önbellek kalsın`), yalnız `<cache_dir>/sources` alt klasörüne dokunur ve yol alanına klavyeyle elle yazılmasına izin verir.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/giris/AyarlarSekmesi.kt:303-312, 376-395, 454-473` ve `uygulama/DefterTasiyici.kt:302-307` içinde `"Taşıma, eski önbelleği sil"` seçeneği yoktur; taşıma yalnız `sources/` alt klasörünü değil klasördeki tüm dosyaları taşır; önbellek taşınırken bile ekranda sabit `"Defterler kopyalanıyor / Defterler taşındı"` metni gösterilir; yol metin kutusundan elle girilemez.
- Kullanıcıya etkisi: Eski önbellek tek adımda silinerek yeni klasöre geçilemez, aynı klasördeki yabancı dosyalar taşınabilir ve ekran okuyucuda önbellek taşınırken yanıltıcı biçimde `"Defterler taşındı"` okunur.
- Önem derecesi: Önemli

### Madde 6: Android'de hafıza kartına taşımada önbellek ve yerel kaynak klasörlerinin dahili hafızada kalması
- Python karşılığı: `src/gui/settings_dialog.py:79-93, 351-428` asıl disk alanını kullanan indirilen tefsir önbelleğinin (`cache_dir`) istenen diske/bölüme taşınmasını sağlar.
- Kotlin durumu: "Yarım" — `kmp/androidApp/src/main/kotlin/com/vktx71/tefsirdefteri/AndroidPlatformHizmetleri.kt:101-124` ve `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/UygulamaKapsayici.kt:234-242, 500-530` Android'de `Hafıza kartı` seçildiğinde yalnızca küçük `.tdp` dosyalarını barındıran `Defterler` klasörünü SD karta taşır; `onbellekKlasoru` ve `yerelKaynakKlasoru` telefonun dahili hafızasında sabit kalır.
- Kullanıcıya etkisi: Depolama alanı açmak için SD kart seçen Android kullanıcısının yüzlerce megabaytlık tefsir önbelleği ve yerel kaynak kopyaları iç hafızayı doldurmaya devam eder.
- Önem derecesi: Önemli

### Madde 7: Masaüstü varsayılan önbellek (`~/.cache`) ve defter konumları ile `XDG_DOCUMENTS_DIR` / Windows `Personal` çözümlemesi ve yazma hatasında geri düşme
- Python karşılığı: `src/utils/file_utils.py:412-519` ve `src/core/cache.py:177-188` sistem temizleyicileri önbelleği silmesin diye önbelleği `Belgeler/Tefsir Defteri Kaynaklar`, projeleri `Belgeler/Tefsir Defteri Projeleri` altında tutar; `XDG_DOCUMENTS_DIR`, `user-dirs.dirs` ve Windows Kayıt Defteri `Explorer\Shell Folders\Personal` yollarını çözer; seçilen önbellek dizini yazılamazsa veri dizinine geri düşer.
- Kotlin durumu: "Yarım" — `kmp/shared/src/masaustuMain/kotlin/com/vktx71/tefsirdefteri/uygulama/MasaustuPlatformHizmetleri.kt:24-67` ve `commonMain/.../cekirdek/Onbellek.kt:49-70` Linux'ta varsayılan önbelleği `~/.cache/tefsir-defteri-kmp` altına, varsayılan defterleri ise `~/.local/share/...` ve `%LOCALAPPDATA%` gizli uygulama dizinlerine koyar; `XDG_DOCUMENTS_DIR` / Windows `Personal` çözümlemesi ve yazılamayan önbellek yolunda yedek dizine geri düşme yoktur.
- Kullanıcıya etkisi: Linux'ta disk temizleme araçları `~/.cache` temizlediğinde indirilen bütün tefsir arşivi silinir; varsayılan kurulumda defterler kullanıcının Belgeler klasöründe görünmez.
- Önem derecesi: Önemli

### Madde 8: Python kurulumundan (`settings.json`, `recent_projects.json`, `yerel-kaynaklar.json`) KMP masaüstü ayarlarına göç mekanizması
- Python karşılığı: `src/utils/file_utils.py:391-400, 521-586, 664-677` ve `src/core/local_sources.py:49, 59-60` ayarları `~/.config/tefsir-defteri/settings.json` (`%APPDATA%\tefsir-defteri`), son projeleri `recent_projects.json` ve yerel kaynakları `yerel-kaynaklar.json` altında saklar.
- Kotlin durumu: "Hiç yok" — `kmp/shared/src/masaustuMain/kotlin/com/vktx71/tefsirdefteri/uygulama/MasaustuPlatformHizmetleri.kt:26, 54-65` ve `commonMain/.../uygulama/Ayarlar.kt:43-70, 106-115` ayrı dizin ve Türkçe JSON şeması (`ayarlar.json`) kullanır; mevcut Python kurulumundaki ayarları, sabit tefsirleri, klasör yollarını, son projeleri ve yerel kaynakları içe aktaran hiçbir göç kodu yoktur.
- Kullanıcıya etkisi: Python sürümünden KMP masaüstüne geçen kullanıcı eski projelerini, önbelleğini, sabitlediği tefsirleri ve yerel kaynaklarını ilk açılışta göremez; hepsini elle yeniden tanıtmak zorunda kalır.
- Önem derecesi: Önemli

### Madde 9: İlk açılışta sistem dili algılamasının masaüstünde ve Android 8–12'de çalışmaması ile İngilizce/Arapça dilde Türkçe hata ve başlık sızıntıları
- Python karşılığı: `src/utils/file_utils.py:524` ve `src/i18n/tr.py:1-584` tüm hata iletilerini, dosya seçici başlıklarını ve uyarıları merkezî dil modülünden üretir.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/DilEslesmesi.kt:8-24` yalnız Android 13+ için (`AndroidPlatformHizmetleri.kt:420, 440`) çağrılır; masaüstünde (`kmp/desktopApp/.../Ana.kt:77-78`) ve Android 8–12'de (`AnaEtkinlik.kt:22-27`) sistem diline bakılmadan uygulama Türkçe açılır. Ayrıca İngilizce veya Arapça seçildiğinde bile çekirdek/taşıma/yerel-kaynak istisna mesajları (`DefterDeposu.kt:28-36`, `DefterTasiyici.kt:103-132`, `YerelKaynaklar.kt:99-130`, `DepoIceAktarici.kt:64-220`), masaüstü dosya seçici başlıkları (`MasaustuPlatformHizmetleri.kt:158, 169-170`) ve sure adları (`Sureler.kt:31-145`) sabit Türkçe kalır.
- Kullanıcıya etkisi: Türkçe bilmeyen masaüstü ve eski Android kullanıcılarına uygulama ilk açılışta Türkçe gelir; dili değiştirdiklerinde ise hata mesajları ve dosya seçiciler Türkçe görünür.
- Önem derecesi: Önemli

### Madde 10: Ayarlar ekranı okuma yazı tipi önizlemesinde Arapça metne Amiri yazı tipinin uygulanmaması
- Python karşılığı: `src/utils/fonts.py:13-69` ve `src/main.py:158-159, 176-177` gömülü Amiri yazı tipini yükleyip Arapça metinlerde gösterir.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/giris/AyarlarSekmesi.kt:270-280` ve `ui/tema/OkumaYazisi.kt:22-35` örnek metindeki Arapça besmeleyi `OkumaBicimleyici` yerine yalnız `latinAilesi()` kullanan düz `okumaStili` ile çizdiğinden önizlemede Amiri hiç uygulanmaz ve `Varsayılan` ile `Sistem` seçenekleri aynı görünür.
- Kullanıcıya etkisi: Kullanıcı Ayarlar ekranında okuma yazı tipini seçerken Arapça Amiri görünümünü önizlemede göremez.
- Önem derecesi: Küçük

### Madde 11: Yakalanmayan istisna yakalayıcısı ve hata günlüğü (`hata-gunlugu.txt`)
- Python karşılığı: `src/main.py:81-136, 169` (`sys.excepthook = _handle_uncaught`) yakalanmayan istisnaları 512 KB rotasyonlu `hata-gunlugu.txt` dosyasına yazar, kullanıcıya günlük yolunu bildiren uyarı penceresi gösterir ve açık projenin kaydedilebilmesi için süreci hemen sonlandırmaz.
- Kotlin durumu: "Hiç yok" — `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/Ana.kt` ve `kmp/androidApp/src/main/kotlin/com/vktx71/tefsirdefteri/` içinde yakalanmayan istisnaları diske (`hata-gunlugu.txt`) kaydedip kullanıcıyı bilgilendiren bir kanca yoktur.
- Kullanıcıya etkisi: Beklenmeyen bir çalışma zamanı hatasında uygulama sessizce veya ham sistem çökmesiyle kapanır; hata raporu dosyası oluşmaz.
- Önem derecesi: Önemli

### Madde 12: Paketlerde `.tdp` dosya ilişkilendirmesi (`fileAssociations` / `ACTION_VIEW`), başlangıç argümanı hata bildirimi ve çift `hazirla()` çağrısı
- Python karşılığı: `src/main.py:138-149, 173`, `src/cli.py:168-189` ve `packaging/flatpak/io.github.vktx71.TefsirDefteri.mime.xml` `.tdp` dosyalarını ilişkilendirir, birden fazla `.tdp` içeren dizin verildiğinde belirsizlik uyarısı verir ve Wayland masaüstü uygulama kimliğini eşler.
- Kotlin durumu: "Yarım" — `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/Ana.kt:62-81`, `kmp/desktopApp/build.gradle.kts:66-101` ve `kmp/androidApp/src/main/AndroidManifest.xml:18-28`: masaüstü Gradle paketlerinde `.tdp` `fileAssociations` ve Android'de `ACTION_VIEW` intent-filter tanımlı değildir; `Ana.kt` bulunamayan `.tdp` yolunu uyarısız yutar, çoklu `.tdp` içeren klasörde sormadan alfabetik ilkini açar ve kurucuda zaten çağrılan `k.hazirla()` işlevini 81. satırda ikinci kez yarıştırır.
- Kullanıcıya etkisi: Kurulum sonrasında dosya yöneticisinde `.tdp` dosyasına çift tıklama uygulamayı başlatmaz; hatalı komut satırı dosya argümanında kullanıcı neden açılmadığını öğrenemez.
- Önem derecesi: Önemli

---

## Bölüm 2: Üst Menüler, Araç Çubukları, Kısayollar, Karşılama Ekranı, Sihirbazlar ve Bağlam Menüleri (15 Madde)

### Madde 13: `Dosya > Kaydet` (`Ctrl+S`) menü öğesi ve kısayolu ile Defter Adı / Açıklama alanlarının kaydedilmeden kaybolması
- Python karşılığı: `src/gui/main_window.py:370-372, 1169-1175` içinde `Dosya > Kaydet` menü öğesi ve `Ctrl+S` kısayolu tüm proje verisini ve arayüz durumunu diske yazar.
- Kotlin durumu: "Yarım" — `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MenuCubugu.kt:87-95` ve `Kisayollar.kt:39-58` içinde `Kaydet` ve `Ctrl+S` yoktur. Ayet ve tefsir işlemleri otomatik yazılsa da `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterBilgiSekmesi.kt:143-169` üzerindeki Defter Adı ve Açıklama kutuları yalnızca ekrandaki `"Kaydet"` düğmesine basılınca yazılır.
- Kullanıcıya etkisi: Ad veya açıklamayı düzenleyip alışkanlıkla `Ctrl+S` tuşuna basarak sekmeyi veya pencereyi kapatan kullanıcının yazdıkları uyarısız kaybolur.
- Önem derecesi: Önemli

### Madde 14: `Dosya > Son Projeler` alt menüsü
- Python karşılığı: `src/gui/main_window.py:364-365, 759-770, 941-942, 1136-1137` içinde `Dosya > Son Projeler` alt menüsü son açılan projeleri listeler ve açık projeden doğrudan diğerine geçiş sağlar.
- Kotlin durumu: "Hiç yok" — `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MenuCubugu.kt:87-95` ve `ui/defter/DefterEkrani.kt:315-331` içinde son projelere hızlı geçiş alt menüsü yoktur.
- Kullanıcıya etkisi: Açık bir defterden başka bir deftere geçmek için her seferinde önce defteri kapatıp karşılama ekranına dönmek gerekir.
- Önem derecesi: Küçük

### Madde 15: `Düzenle` üst menüsü (`Ayet Ekle/Çıkar...`, `Tefsir Ekle/Çıkar...`) ve sol ağaç üst çubuğu hızlı ekleme düğmeleri
- Python karşılığı: `src/gui/main_window.py:395-405` içinde `Düzenle` üst menüsü altında `Ayet Ekle/Çıkar...` ve `Tefsir Ekle/Çıkar...` öğeleri, `src/gui/tree_view.py:126-140` içinde ise sol ağaç üst çubuğunda her an görünür hızlı ekleme düğmeleri yer alır.
- Kotlin durumu: "Hiç yok" — `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MenuCubugu.kt:79-137` içinde `Düzenle` menüsü, `ui/defter/DefterEkrani.kt:435-470` sol ağaç çubuğunda da ekleme düğmeleri yoktur (ekleme yalnız okuma ekranından çıkılıp `Defter` görünümüne geçilerek yapılabilir: `DefterBilgiSekmesi.kt:181-213`).
- Kullanıcıya etkisi: Okuma sırasında deftere hızlıca ayet veya tefsir eklemek isteyen kullanıcı okuma bağlamından kopup sekme değiştirmek zorunda kalır.
- Önem derecesi: Önemli

### Madde 16: Üst menü çubuğunda `Alt` erişim tuşları (mnemonics) ve açık menüler arası Sol/Sağ ok dolaşımı
- Python karşılığı: `src/gui/main_window.py:349-545` ve `src/i18n/tr.py:18-70` yerel `QMenuBar` üzerinde `&Dosya`, `&Düzenle`, `&Görünüm`, `A&raçlar`, `&Yardım` erişim harflerini (`Alt+D`, `Alt+G` vb.) ve Sol/Sağ oklarla menüler arası geçişi destekler.
- Kotlin durumu: "Hiç yok" — `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MenuCubugu.kt:79-160` ve `Kisayollar.kt:33-37` Compose `Row` + `TextButton` kullandığından `Alt` veya `Alt+Harf` ile menü açma ve Sol/Sağ okla yan menüye geçme çalışmaz.
- Kullanıcıya etkisi: Klavye ve ekran okuyucu kullanıcıları standart masaüstü `Alt` menü kısayollarını kullanamaz.
- Önem derecesi: Önemli

### Madde 17: `Görünüm > Tam Ekran Okuma Modu (F11 / Esc)` (kenar çubuklarını ve araç çubuklarını gizleyen odak modu)
- Python karşılığı: `src/gui/main_window.py:480-488, 613-620, 624-693` içinde `F11` sol ağaç panelini, üst araç çubuğunu ve alt durum çubuğunu gizleyip pencereyi yalnız okuma panellerine ayırır, çıkış ipucu gösterir ve `Esc` tuşuyla normal görünüme döner.
- Kotlin durumu: "Yarım" — `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/Ana.kt:120-131`, `Kisayollar.kt:28, 30` ve `KomutYonlendirici.kt:64-82` içinde `F11` yalnızca işletim sistemi penceresini tam ekran yapar; üst menü çubuğu, defter üst çubuğu, sol ağaç ve alt durum çubuğu görünür kalır, `Esc` tam ekrandan çıkarmaz; Android'de ise tam ekran okuma modu hiç yoktur.
- Kullanıcıya etkisi: Büyüteç veya büyük yazı kullanan kullanıcı kenar ve üst çubukları tek tuşla gizleyip ekranın tamamını okuma metnine ayıramaz ve `Esc` ile tam ekrandan çıkamaz.
- Önem derecesi: Önemli

### Madde 18: `Görünüm > Tema (Açık / Koyu)` ve `Görünüm > Panel Sayısı (1 / 2 / 3 Panel)` alt menüleri
- Python karşılığı: `src/gui/main_window.py:409-426, 454-477, 698-748` okuma ekranından ayrılmadan `Görünüm` menüsünden doğrudan tema ve hedef panel sayısı seçimini sağlar.
- Kotlin durumu: "Hiç yok" — `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MenuCubugu.kt:96-119` içindeki `Görünüm` menüsünde tema seçimi ve doğrudan `1 / 2 / 3 Panel` seçimi yoktur (tema için `Ayarlar` ekranına gitmek, panel sayısını düşürmek için panelleri tek tek kapatmak gerekir).
- Kullanıcıya etkisi: Okuma sırasında hızlı gece/gündüz tema geçişi ve çok panelden tek panele tek adımda dönüş yapılamaz.
- Önem derecesi: Küçük

### Madde 19: `Araçlar > Yönlendirme Taraması...`, biçime özel dışa aktarma menü öğeleri (`EPUB` / `PDF` / `HTML`) ve `Ana Araç Çubuğu`
- Python karşılığı: `src/gui/main_window.py:509-529, 593-623` içinde `Araçlar` menüsünde doğrudan `Yönlendirme Taraması...`, `E-Kitap Oluştur (EPUB)...`, `PDF Oluştur...`, `HTML Olarak Dışa Aktar...` öğeleri ve üstte `Ana Araç Çubuğu` yer alır.
- Kotlin durumu: "Hiç yok" — `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MenuCubugu.kt:120-124` ve `MasaustuDefterEkrani.kt:325-347` içinde bu menü öğeleri ve ana araç çubuğu yoktur; yalnız genel `Dışa Aktar` ve `Defter bilgisi` sekme geçişleri vardır.
- Kullanıcıya etkisi: Menüden doğrudan yönlendirme taramasına veya tek tıkla belirli bir dışa aktarma biçimine ulaşılamaz.
- Önem derecesi: Küçük

### Madde 20: Karşılama ekranı proje kartlarında kapak küçük resmi, sağ tık / `Menu` tuşu, son açılma saati ve biçim seçerek hızlı dışa aktarma
- Python karşılığı: `src/gui/welcome_widget.py:70-73, 113-139, 155-206, 250-304` ve `src/gui/main_window.py:2041-2138` kartlarda `80x120` kapak küçük resmi ve son açılma tarih-saatini (`last_opened`) gösterir, `Menu` tuşuyla bağlam menüsü açar, tüm kartlarda `Son Projelerden Kaldır` ve ayrı ayrı `EPUB Çıktı Al` / `PDF Çıktı Al` / `HTML Çıktı Al` seçenekleri sunar ve üretim bitince dosya yöneticisini açar.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/giris/DefterlerSekmesi.kt:117-124, 140-154, 286-380` kartlarda kapak görseli göstermez, kart gövdesinde sağ tık ve `Menu` tuşunu desteklemez, son açılma saati yerine yalnız içerik güncellenme gününe göre sıralar, üç nokta menüsünde biçim seçtirmeyen tek bir `Hızlı dışa aktar` sunar ve `Listeden kaldır` seçeneğini yalnız dış defterlere verir.
- Kullanıcıya etkisi: En son okunan defterler listenin üstüne çıkmaz, karttan tek seferlik farklı bir biçimde (örneğin yalnız PDF) çıktı alınamaz ve masaüstünde karta sağ tıklama çalışmaz.
- Önem derecesi: Önemli

### Madde 21: Yeni Proje Sihirbazı 1. adımda özel proje yolu seçimi, gruplama modu, kapak seçimi/önizlemesi ve yazım anı karakter sınırı
- Python karşılığı: `src/gui/project_wizard.py:25-52, 70-187, 209-290` ilk adımda özel proje dizini (`Gözat...`), gruplama modu (`Tefsir Bazlı` / `Ayet Bazlı`), kapak türü (`Otomatik` / `Elle Yükle` / `Kapak Yok` + canlı önizleme) ve yazım anında `2000` karakter açıklama sınırı sunar.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/sihirbaz/SihirbazEkrani.kt:96-147, 240-270` yalnızca ad ve açıklama metin kutularını içerir; özel kayıt yolu, gruplama ve kapak seçimi yoktur; ad (`500`) ve açıklama (`2000`) sınırları yazarken denetlenmeyip kayıtta sessizce kırpılır (`cekirdek/DefterJson.kt:39-40, 289, 303`).
- Kullanıcıya etkisi: Yeni defter arayüzden özel bir klasörde oluşturulamaz; gruplama ve kapak tercihi için defter oluştuktan sonra başka sekmelere gitmek gerekir; uzun açıklamalar haber verilmeden kesilir.
- Önem derecesi: Önemli

### Madde 22: Sabitlenmiş (`pinned`) tefsirlerin sihirbazda ve Hızlı Belge'de varsayılan seçili gelmemesi ve seçicide `Yukarı / Aşağı` sıralama ile kaynak gruplaması olmaması
- Python karşılığı: `src/gui/widgets/tafsir_pin_list.py:98-107, 195-268, 302-340` ve `src/gui/project_wizard.py:696-725` sabit tefsirleri yeni proje ve hızlı belge açılışında otomatik işaretli getirir, sabitleme anında seçime ekler, kaynak başlıkları altında gruplar ve `Yukarı / Aşağı` düğmeleriyle seçili tefsirlerin sırasını değiştirir.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/sihirbaz/SihirbazEkrani.kt:100`, `ui/giris/HizliBelgeSekmesi.kt:101` ve `ui/secim/TefsirSecici.kt:73-78, 131-223` sabit tefsirleri yalnız listenin üstüne alır ama otomatik seçmez; `TefsirSecici` içinde kaynak başlığı gruplaması ve `Yukarı / Aşağı` sıralama düğmeleri yoktur (açık defterde `DefterBilgiSekmesi.kt:214-245` içinde sıralama vardır, fakat Sihirbaz ve Hızlı Belge'de yoktur).
- Kullanıcıya etkisi: Favori tefsirlerini sabitleyen kullanıcı yine de her yeni defterde ve her hızlı belgede bunları tek tek seçmek zorunda kalır; Hızlı Belge'de tefsir sırasını değiştirmek için tüm seçimi sıfırlayıp baştan sırayla işaretlemek gerekir.
- Önem derecesi: Önemli

### Madde 23: Ayet Yöneticisi penceresinden mevcut ayetleri toplu çıkarma ve ayet seçicide `--4-8` alt aralık çıkarma, 114 sure tümünü seçme ve `?` sözdizimi yardımı
- Python karşılığı: `src/gui/ayah_manager_dialog.py:24-58, 96-127, 223-236` mevcut ayetleri işaretli açıp toplu çıkarmaya izin verir; `src/gui/project_wizard.py:308, 335-359, 399-420, 467-490, 532-628` ise `--4-8` alt aralık çıkarma kısayolunu, `"Tümü -> Tümünü Seç"` ile 114 surenin tamamını seçmeyi ve `?` sözdizimi yardım penceresini sunar.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterBilgiSekmesi.kt:171-205, 290-297` `"Ayet ekle"` penceresini boş açar; `ui/secim/AyetSecici.kt:135-177, 297-342` ve `cekirdek/AyetAyristirici.kt:43-132` içinde `--4-8` çıkarma sözdizimi, tek tıkla 114 sure seçimi ve `?` yardım penceresi yoktur.
- Kullanıcıya etkisi: Uzun bir sureden belirli bir alt aralığı çıkarmak için ayetlere tek tek tıklamak, tüm Kur'an'ı seçmek için 114 sureyi ayrı ayrı eklemek gerekir.
- Önem derecesi: Küçük

### Madde 24: Ağaç ayet düğümü bağlam menüsünde `"Bu ayeti listeleme"` alt menüsü (`submenu`)
- Python karşılığı: `src/gui/tree_view.py:593-605` ayet bazlı görünümde ayet düğümüne sağ tıklandığında tefsir bazlı yok sayma öğelerini katlanabilir bir `"Bu ayeti listeleme"` alt menüsü altında toplar.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/okuma/DefterAgaci.kt:176-180` ve `ui/defter/DefterEkrani.kt:575-586` alt menü kullanmadığı için projedeki her tefsir için ayrı `"X tefsirinde yok say"` satırını ana menüye düz olarak alt alta ekler.
- Kullanıcıya etkisi: Çok sayıda tefsir içeren defterlerde ayet düğümünün üç nokta / sağ tık menüsü aşırı uzar ve kullanımı zorlaşır.
- Önem derecesi: Küçük

### Madde 25: Okumayı kesmeyen (modeless) arka plan indirme detay penceresi (`BackgroundDownloadDetailDialog`) ve indirme sürerken canlı akan 3 sekmeli kütük (`DownloadLogTabs`)
- Python karşılığı: `src/gui/background_download_detail_dialog.py:13-279`, `src/gui/widgets/download_log_tabs.py:19-121`, `src/gui/download_dialog.py:203-344` ve `src/gui/download_status_widget.py:9-108` durum çubuğundan açılan modeless pencerede önbellek tarama fazını ve indirme sürerken canlı akan 3 sekmeyi (`İndirilenler`, `Kaynakta Olmayanlar`, `Hatalar`) gösterir; tek bir bulunamayan veya hatalı öğe varsa pencereyi kapatmayıp sorunlu sekmeyi açar.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/EksikIndirmeUyarisi.kt:54-108`, `ui/bilesen/IndirmeGorunumu.kt:224-237, 277-357` ve `ui/defter/DefterBilgiSekmesi.kt:246-269` modeless detay penceresi sunmaz; indirme sürerken 3 listeyi canlı göstermez (yalnız tamamlanınca görünür); tüm eksikler `"kaynakta yok"` çıktığında üst uyarı şeridi sessizce kapanır; ilk indirme balon ipucu ve ayrı tarama fazı göstergesi yoktur.
- Kullanıcıya etkisi: Uzun indirmeler sürerken hangi kaynaklarda hangi hataların oluştuğu canlı izlenemez; okuma ekranındayken kaynakta bulunamayan ayetler fark edilmeden geçilir.
- Önem derecesi: Kritik

### Madde 26: Mevcut defter açılışında ve ayet/tefsir eklemede otomatik arka plan indirmesi, çalışan kuyruğa canlı ekleme (`add_to_queue`) ve `2000` öğe büyük indirme onayı
- Python karşılığı: `src/gui/main_window.py:56, 1150-1154, 1375-1381, 1417-1422, 2225-2258` ve `src/gui/background_download_manager.py:254-290, 610-617` mevcut proje açıldığında ve ayet/tefsir eklendiğinde eksikleri otomatik indirir, çalışan kuyruğa canlı ekler (`add_to_queue`) ve `2000` öğeyi aşan indirmelerde başlamadan önce onay alır.
- Kotlin durumu: "Yarım" — Mevcut defter açılışında (`MasaustuKoku.kt:134, 164, 188`, `ui/UygulamaKoku.kt:128`) ve açık deftere ayet/tefsir eklendiğinde (`DefterBilgiSekmesi.kt:295, 303`) otomatik indirme başlamaz, çalışan indirmeye canlı ekleme yapılamaz; buna karşılık Yeni Defter Sihirbazı bitişinde (`SihirbazEkrani.kt:167`) `2000` öğe üstü onay sorulmadan doğrudan indirme başlatılır.
- Kullanıcıya etkisi: Açık deftere yeni ayet veya tefsir ekleyen kullanıcı ayrıca indirme düğmesine basmak zorunda kalır; sihirbazda çok büyük kapsam seçildiğinde ise uyarısız binlerce istek başlatılır.
- Önem derecesi: Önemli

### Madde 27: Yeni şema sürümlü (`saltOkunur`) `.tdp` açılış uyarısı ve pencere kapanışında (`closeEvent`) son kayıt hatası kurtarma sorusu
- Python karşılığı: `src/gui/main_window.py:826-831, 1161-1162, 2399-2497` daha yeni şema sürümlü `.tdp` açıldığında hemen açılışta salt okunur uyarısı gösterir; pencere kapanırken son kayıtta çakışma veya disk hatası olursa kullanıcıya sorup isterse kapanışı iptal eder.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/cekirdek/DefterJson.kt:68-72` ve `ui/defter/DefterModeli.kt:181-184` salt okunur uyarısını açılışta değil değişiklik kaydedilirken gösterir; `kmp/desktopApp/.../Ana.kt:105-119` ve `DefterOturumu.kt:81-83` kapanış sırasındaki son düzen/pencere kayıt hatalarını `runCatching` ile sessizce yutar.
- Kullanıcıya etkisi: Kullanıcı daha yeni sürümlü bir defterin salt okunur olduğunu düzenleme yapana kadar anlamaz; kapanış anındaki disk hatası sessizce yutulur.
- Önem derecesi: Küçük

---

## Bölüm 3: Okuma Ekranı, Ağaç, Çoklu Panel, Arama, Kopyalama, Yazı Tipi, HTML Öğeleri ve Kontrast (15 Madde)

### Madde 28: Okuma ekranında HTML tablolarının (`<table>`, `<thead>`, `<tbody>`, `<tr>`, `<th>`, `<td>`, `colspan`, `rowspan`, kenarlıklar) çizilmemesi ve hücrelerin birbirine yapışması
- Python karşılığı: `src/gui/reader_panel.py:37, 92-120` ve `src/utils/html_processor.py:86-180` tüm tablo etiketlerini ve `colspan`/`rowspan`/kenarlık özniteliklerini koruyarak `QWebEngineView` içinde gerçek çok sütunlu tablo olarak çizer.
- Kotlin durumu: "Hiç yok" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/okuma/OkumaBicimleyici.kt:42-45, 51, 131-155` ve `ui/defter/OkumaSekmesi.kt:365-390` tablo ızgarası çizmez, `<th>` başlığını kalınlaştırmaz ve `<td>`/`<th>` hücreleri arasına boşluk veya ayırıcı koymadığı için `<tr><td>Bakara</td><td>255</td></tr>` metni `"Bakara255"` olarak düz paragrafa yapışır.
- Kullanıcıya etkisi: Tefsirlerdeki kıraat, sarf/nahiv çekimi, miras payları ve karşılaştırma tabloları tamamen bozulur ve okunamaz hale gelir.
- Önem derecesi: Kritik

### Madde 29: Okuma ekranında satır içi arka plan renklerinin (`background-color`, `bgcolor`) atılması ve açık temada koyu kutu içindeki açık yazının görünmez olması
- Python karşılığı: `src/gui/reader_panel.py:106-119` ve `src/utils/color_adjuster.py:113-244` hem yazı hem arka plan ve kenarlık renklerini çizer; koyu temada yazıyı açıp zemini koyulaştırır, açık temada ise koyu bilgi kutusunu kendi koyu zeminiyle birlikte çizdiği için içindeki beyaz yazı okunur.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/okuma/OkumaBicimleyici.kt:79, 136-142, 185-193` ve `ui/defter/OkumaSekmesi.kt:408-422` tüm arka plan/kenarlık renklerini ve `rgba` saydamlığını atıp yalnız `color` değerini alır ve `KontrastKoruma.okumaIcin` işlevini yalnız `koyu == true` iken çalıştırır; açık temada koyu zeminli kutu için verilmiş beyaz/açık sarı metinler krem zemin üstünde görünmez olur.
- Kullanıcıya etkisi: Açık temada renkli kutu veya tablo başlığı içeren tefsir bölümlerinde beyaz üstüne beyaz görünmez metin oluşur; her iki temada kutu ve vurgu arka planları kaybolur.
- Önem derecesi: Kritik

### Madde 30: Türkçe ve İngilizce tefsirlerdeki müstakil Arapça ayet/hadis paragraflarının çeviriyazı yüzünden soldan sağa (LTR) dizilmesi ve `dir="rtl"` / `lang="ar"` / `Locale("ar")` eksikleri
- Python karşılığı: `src/gui/reader_panel.py:101-104`, `src/utils/html_processor.py:215-270` ve `src/gui/themes.py:462-468, 482-488` HTML'deki `dir="rtl"` ve `lang="ar"` özniteliklerini korur, Arapça parçaları `<span lang="ar" dir="rtl">` ile sarar ve `direction: rtl; text-align: right; line-height: 2;` uygular.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/okuma/OkumaBicimleyici.kt:78, 89-90, 136-142, 172-177` HTML'deki `dir="rtl"` ve `lang="ar"` özniteliklerini yok sayar; üstelik 78. satırda çalışan `ArapcaCeviriYazi.cevir` her Arapça kelimenin yanına parantez içi Latin okunuş ekledikten sonra 90. satırda `yonu(metin, dilRtl)` (`arapca * 2 > harf`) hesaplandığı için, Türkçe tefsirdeki yüzde yüz Arapça bir ayet paragrafında bile eklenen Latin harfleri Arapça harf sayısını aşar ve paragraf yanlışlıkla soldan sağa (LTR) dizilir. Ayrıca `ui/defter/OkumaSekmesi.kt:416-420` Arapça `SpanStyle` üzerine `Locale("ar")` eklemez ve `ui/tema/OkumaYazisi.kt:34` `line-height: 2` yerine daha dar satır yüksekliği kullanır.
- Kullanıcıya etkisi: Türkçe ve İngilizce tefsirlerdeki bütün müstakil Arapça ayet ve hadis paragrafları sağdan sola yerine soldan hizalı ve noktalama/parantez yönü bozuk şekilde çizilir.
- Önem derecesi: Kritik

### Madde 31: Okuma ekranında sıralı liste (`<ol>`) numaralarının kaybolması, iç içe liste girintisinin düzleşmesi ve `<p>` içeren `<blockquote>` / `<li>` bloklarının sıfırlanması
- Python karşılığı: `src/gui/reader_panel.py:37, 119` ve `src/utils/html_processor.py:86-180` `<ol>` maddelerini sıra numaralarıyla (`1.`, `2.`, `3.`), iç içe listeleri kademeli girintiyle ve `<blockquote><p>...</p></blockquote>` ile `<li><p>...</p></li>` yapılarını blok girintisiyle gösterir.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/okuma/OkumaBicimleyici.kt:23, 43-44, 86-94, 131-135` ve `ui/defter/OkumaSekmesi.kt:384-388, 406, 409`: `<ol>` listeleri numara yerine sabit `"• "` alır, iç içe liste derinliği tutulmaz ve `<blockquote>` veya `<li>` içindeki `<p>` etiketine girildiği anda `bitir()` `tur = BlokTuru.PARAGRAF` sıfırlaması yaptığı için alıntı ve liste biçimi tamamen kaybolur.
- Kullanıcıya etkisi: Numaralı tefsir maddelerinde sıra numaraları kaybolur; çok paragraflı alıntılar (`<blockquote><p>...`) gövde metninden ayırt edilemez.
- Önem derecesi: Önemli

### Madde 32: Okuma ekranında gömülü görseller (`<img src="data:image/...">`), dipnot simgeleri (`<sup>`, `<sub>`), sayfa içi `#dipnot` bağlantıları ve yatay çizgi (`<hr>`)
- Python karşılığı: `src/gui/reader_panel.py:37, 119`, `src/utils/html_processor.py:86-180` ve `src/gui/themes.py:461, 481` gömülü `data:image/*` görsellerini çizer, `<sup>`/`<sub>` üst ve alt simgelerini küçültüp yükseltir, sayfa içi `href="#..."` dipnot bağlantılarına tıklanınca hedefe kaydırır ve `<hr>` ayırıcı çizgisini gösterir.
- Kotlin durumu: "Hiç yok" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/okuma/OkumaBicimleyici.kt:42-68, 86-94, 124-155` ve `ui/defter/OkumaSekmesi.kt:356-422` içinde `<img>` görselleri ve `alt` metni atlanır, `<sup>`/`<sub>` işlenmediği için dipnot numarası kelimeye aynı boyutta yapışır (`"kelime1"`), `#dipnot` tıklama/atlama yoktur ve `<hr>` boş metin ürettiği için sessizce düşürülür.
- Kullanıcıya etkisi: Dipnotlu tefsirlerde dipnot numaraları kelimelere karışır, dipnota tıklayıp gitme çalışmaz, ayırıcı çizgiler ve şema görselleri kaybolur.
- Önem derecesi: Önemli

### Madde 33: Okuma ekranında `<h1>`–`<h6>` başlık boyutu hiyerarşisi, `<pre>` / `<code>` / `<s>` / `<mark>` / `text-align` biçimleri ve boş panel kapak önizlemesi
- Python karşılığı: `src/gui/reader_panel.py:37, 119, 121-186` ve `src/utils/html_processor.py:86-180` 6 ayrı başlık düzeyini, eş aralıklı `<code>`/`<pre>` girintisini, üstü çizili/vurgulu/ortalı metinleri ve boş okuma panellerinde projenin kapak önizlemesini gösterir.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/okuma/OkumaBicimleyici.kt:23, 46, 198-222`, `ui/defter/OkumaSekmesi.kt:132-141, 368` ve `kmp/desktopApp/.../OkumaPaneliGorunumu.kt:210-218`: `<h1>` ile `<h6>` arası tüm başlıklar tek boy `titleLarge` çizer, `<pre>` içindeki satır başı girinti boşlukları kırpılır, `<code>`/`<s>`/`<mark>`/`text-align` uygulanmaz ve boş panelde kapak yerine genel simge gösterilir (masaüstü boş panelinde `"İlk bölümden başla"` düğmesi de yoktur).
- Kullanıcıya etkisi: Alt başlıklar ana başlık kadar iri görünür, hizalı/biçimli dizeler düzleşir ve okuma alanında kapak önizlemesi görülmez.
- Önem derecesi: Küçük

### Madde 34: Sekme veya görünüm değiştirildiğinde okuma kaydırma konumunun (scroll position) sıfırlanması
- Python karşılığı: `src/gui/reader_panel.py:211, 322, 336` ve `src/gui/widgets/tab_widget.py:58, 103-107, 189-194` her açık sekme için ayrı `WebReaderWidget` örneği tuttuğundan sekmeler arası geçişte kaydırma konumu piksel düzeyinde korunur.
- Kotlin durumu: "Hiç yok" — `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/OkumaPaneliGorunumu.kt:537-559` ve `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/OkumaSekmesi.kt:237-240, 322-336, 347` içinde `rememberLazyListState()` sekme kimliğine göre saklanmaz; başka sekmeye geçip geri dönüldüğünde metin her seferinde en başa (`0. satır`) zıplar.
- Kullanıcıya etkisi: Uzun bir tefsir metninin ortasını okurken yan sekmeye bakıp dönen kullanıcı kaldığı satırı tamamen kaybeder.
- Önem derecesi: Kritik

### Madde 35: Uzun tefsir metinlerinde ekran dışı paragrafları seçip kopyalama (`Ctrl+A` tümünü seçme) ve koyu temalı sağ tık menüsü
- Python karşılığı: `src/gui/reader_panel.py:37` ve `src/gui/themes.py:17-40, 257-280` tüm belge DOM'unu bellekte tuttuğundan `Ctrl+A` + `Ctrl+C` veya ekranlar boyunca sürükleme ile tüm bölümü kopyalar ve koyu temaya uyumlu `"Kopyala / Tümünü Seç"` sağ tık menüsü açar.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/OkumaSekmesi.kt:358-394` ve `ui/tema/Tema.kt:46-64`: `SelectionContainer` içindeki `LazyColumn` ekran dışı paragrafları kompozisyondan çıkardığından `Ctrl+A` yalnız o an ekranda görünen birkaç paragrafı seçer; seçim yokken sağ tık `"Tümünü Seç"` menüsü çıkmaz ve masaüstü sağ tık menüsü koyu temada parlak beyaz zeminle açılır.
- Kullanıcıya etkisi: Uzun bir tefsir bölümünün tamamını tek seferde seçip kopyalamak mümkün olmaz; koyu temada metin sağ tık menüsü göz alır.
- Önem derecesi: Önemli

### Madde 36: Sayfa içi aramada (`MetinArama.kt`) uzun paragraf içi eşleşmeye kaydırma, çok kelimeli Arapça ibare arama, `F3` genel kısayolu, şapkalı ünlü normalizasyonu ve Android arama çubuğu
- Python karşılığı: `src/utils/text_utils.py:1-110` metin normalizasyonu ve okuma/ağaç arama beklentisi (masaüstü KMP'de eklenen `Ctrl+F` sayfa içi aramanın okuma deneyimi denetimi).
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/OkumaSekmesi.kt:297, 349-352`, `ui/defter/MetinArama.kt:11-55` ve `kmp/desktopApp/.../OkumaPaneliGorunumu.kt:224-238, 570-639`: Android `OkumaPaneli` bileşeninde sayfa içi arama hiç yoktur; masaüstünde `animateScrollToItem` yalnızca paragraf başına kaydırdığından uzun paragrafın alt kısımlarındaki eşleşmeler ekrana gelmez; kelimeler arasına eklenen çeviriyazı yüzünden Türkçe tefsirlerde iki kelimeli Arapça aramalar (`"بسم الله"`) bulunamaz; `F3` / `Shift+F3` yalnız arama kutusu odaktayken çalışır ve şapkalı ünlüler (`â, î, û`) sadeleştirilmez.
- Kullanıcıya etkisi: Klasik uzun paragraflı tefsirlerde aranan kelime ekranda görünmez, çok kelimeli Arapça ibareler bulunamaz ve Android'de metin içi arama yapılamaz.
- Önem derecesi: Önemli

### Madde 37: Ağaçta kaynakta bulunamayan (`<!-- TEFSIR_NOT_FOUND -->`) ayetlerin `" [mevcut değil]"` ve gri renkle işaretlenmesi
- Python karşılığı: `src/gui/tree_view.py:170-176, 300-320, 364-386` ve `src/gui/main_window.py:244-246, 1747-1757` önbellekte `is_not_found` olan yaprakları gri renkle ve `" [mevcut değil]"` sonekiyle işaretler.
- Kotlin durumu: "Hiç yok" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterModeli.kt:393, 410-415`, `ui/bilesen/IndirmeGorunumu.kt:91` ve `ui/defter/DefterEkrani.kt:635-670` içinde `bulunamadiIsaretliMi` kontrol edilmez; kaynakta tefsiri olmayan ayetler ağaçta ve ekran okuyucuda normal `"Hazır"` bölüm olarak gösterilir.
- Kullanıcıya etkisi: Kullanıcı hangi ayetin hangi tefsirde mevcut olmadığını ağaçtan göremez; dolu sanıp tek tek açmak zorunda kalır.
- Önem derecesi: Önemli

### Madde 38: Ağaç tefsir düğümlerinde ve okuma paneli başlığında mezhep (`itikad, amel` ve Ehl-i Sünnet dışı uyarısı) ile kaynak adı gösterimi ve Peştuca (`"ps"`) dil etiketi
- Python karşılığı: `src/gui/tree_view.py:273, 371, 392-403` ve `src/utils/text_utils.py:33-44, 77-97` ağaçtaki her tefsir düğümünü `"Ad (itikad, amel) (Kaynak)"` biçiminde (Ehl-i Sünnet dışı itikad uyarısı dahil) gösterir ve `"ps": "Peştuca"` dil etiketini tanır.
- Kotlin durumu: "Hiç yok" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterEkrani.kt:403, 432`, `kmp/desktopApp/.../MasaustuDefterEkrani.kt:150` ve `OkumaPaneliGorunumu.kt:477` ağaçta ve panel başlığında yalnızca yalın tefsir adını gösterir; ayrıca `ui/secim/TefsirSecici.kt:82-95` içinde `"ps"` (Peştuca) dil adı eksiktir (`"PS"` görünür).
- Kullanıcıya etkisi: Farklı kaynaklardaki aynı adlı iki tefsir (örneğin iki ayrı İbn Kesîr veya Celâleyn) okuma ağacında birbirinden ayırt edilemez ve mezhep/itikad uyarısı okuma ekranında görülmez.
- Önem derecesi: Önemli

### Madde 39: Masaüstü ağaçta klavye ok tuşlarıyla gezinme (Yukarı/Aşağı satır, Sağ/Sol dal açma-kapama) ve `Menu` tuşu
- Python karşılığı: `src/gui/tree_view.py:16-31, 144` `QTreeWidget` üzerinden Yukarı/Aşağı oklarla satırlar arası tek odakta gezinmeyi, Sağ/Sol oklarla dal açıp kapatmayı, `Home`/`End` tuşlarını ve `Menu` tuşuyla bağlam menüsü açmayı destekler.
- Kotlin durumu: "Hiç yok" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterEkrani.kt:479-497, 589-671` ve `kmp/desktopApp/.../MasaustuDefterEkrani.kt:207, 372-391` ok tuşu işleyicisi olmayan düz `LazyColumn` kullanır; `F6` odaklaması son seçili satır yerine dış `Box`'a düşer, her satır hem satır hem üç nokta düğmesi olmak üzere iki `Tab` durağı tüketir ve `Key.Menu` bağlam menüsünü açmaz.
- Kullanıcıya etkisi: Klavye ve ekran okuyucu kullanıcıları masaüstünde sure/ayet/tefsir ağacında standart ok tuşlarıyla hızlı dolaşamaz.
- Önem derecesi: Kritik

### Madde 40: `.tdp` dosyasındaki `ui_state.expanded_nodes` açık dal anahtarlarının Python uyumluluğu ve varsayılan yeni defterde ilk dalın açık gelmesi
- Python karşılığı: `src/gui/tree_view.py:177-226` ve `src/gui/main_window.py:1312-1314, 1327-1329` açık dalları `"tafsir|<id>"`, `"surah|<id>|<sure>"`, `"surah|<sure>"`, `"ayah|<sure>|<ayet>"` anahtarlarıyla kaydeder ve ilk açılışta üst dalı açık getirir.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/okuma/DefterAgaci.kt:94-118` ve `ui/defter/DefterModeli.kt:140-148` `"t/<id>"`, `"t/<id>/s/<sure>"`, `"s/<sure>"`, `"a/<sure>:<ayet>"` biçimini kullanır (iki uygulama birbirinin açık dallarını sıfırlar); ayrıca `DefterModeli.kt:140-141` varsayılan ilk açık dalı yalnız `AYETE_GORE` anahtarıyla kurduğundan varsayılan `TEFSIRE_GORE` yeni defterlerde ağaç tamamen kapalı açılır.
- Kullanıcıya etkisi: Python ve Kotlin arasında paylaşılan defterlerde açık ağaç dalları kaybolur; yeni oluşturulan varsayılan defterlerde ağaç kapalı gelir.
- Önem derecesi: Önemli

### Madde 41: Ağaç yaprağına tıklamada etkin sekmede açma, eksik yaprağı otomatik indirme ve yok sayılanları ağaçtan / okuma sırasından gizleme
- Python karşılığı: `src/gui/tree_view.py:23-29, 283-288, 349-354, 425-445`, `src/gui/main_window.py:1188-1225` ve `src/gui/reader_panel.py:280-320` normal açmada etkin sekmenin içeriğini değiştirir (yeni sekme ayrı eylemdir), önbellekte olmayan yaprağı otomatik indirir ve yok sayılan bölümleri ağaçtan gizler.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterEkrani.kt:280, 408, 659`, `okuma/PanelDuzeni.kt:127-138`, `okuma/DefterAgaci.kt:63-69, 85-123` ve `kmp/desktopApp/.../OkumaPaneliGorunumu.kt:543-555`: normal tıklama her seferinde yeni sekme açar, eksik yaprağı otomatik indirmez (arka plan indirmesi sürerken `"Bu ayeti indir"` düğmesi de gizlenir), yok sayılan bölümler ağaçtan gizlenemez ve `Alt+Sol` / `Alt+Sağ` gezintisinde atlanmaz; geniş tablet ekranında görünür üç nokta menüsünde `"Yeni panelde aç"` kapalıdır.
- Kullanıcıya etkisi: Ağaçtan ayet okudukça sekme çubuğu onlarca sekmeyle dolar; yönlendirme taramasından eklenen tek-tefsirlik ayetler diğer tüm tefsirlerde ağacı ve önceki/sonraki bölüm gezintisini kirletir.
- Önem derecesi: Önemli

### Madde 42: Sol ağaç ve çoklu okuma panelleri arasında fareyle boyutlandırılabilir bölücü (`QSplitter`) ile ağaçtan panele ve sekmeler arası sürükle-bırak
- Python karşılığı: `src/gui/main_window.py:235-307`, `src/gui/reader_panel.py:442-492`, `src/gui/tree_view.py:32-56` ve `src/gui/widgets/tab_widget.py:10-56, 72-78, 122-200` ağaç ve paneller arasında sürüklenebilir `QSplitter`, sekme sırası değiştirme, sekmeyi paneller arası taşıma ve ağaçtan hedef panele sürükleyip bırakmayı destekler.
- Kotlin durumu: "Hiç yok" — `kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MasaustuDefterEkrani.kt:369-410, 449-464`, `OkumaPaneliGorunumu.kt:345-428` ve `ui/defter/DefterEkrani.kt:358-369` sabit genişlik ve eşit `Modifier.weight(1f)` + etkileşimsiz `Divider` kullanır; bölücü boyutlandırma, sekme sıralama ve sürükle-bırak hiç yoktur (Android ortak ekranda da en çok 2 yan yana panel açılabilir: `OkumaSekmesi.kt:154-175`).
- Kullanıcıya etkisi: Uzun başlıklar için ağacı genişletmek, ana okuma panelini büyütmek veya sekmeleri sürükleyerek düzenlemek mümkün değildir.
- Önem derecesi: Önemli

---

## Bölüm 4: Dışa Aktarma (EPUB, HTML, PDF, Kapak, Dosya Adlandırma, Birleştirme, İçindekiler) ve Hızlı Belge (11 Madde)

### Madde 43: Gruplu ayetlerde tekrar eden tefsir metnini birleştirme seçeneğinin (`merge_repeats` / `--birlestirme`) arayüzde ve CLI'da olmaması
- Python karşılığı: `src/core/exporter.py:11-35, 76, 161-162`, `src/gui/export_dialog.py:131-135, 304` (`EXPORT_MERGE_REPEATS` onay kutusu) ve `src/cli.py:1026-1028, 1459-1463` (`export --birlestirme` bayrağı) ardışık özdeş tefsir metinlerini birleştirmeyi kapatmaya izin verir.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/IcerikDuzenleyici.kt:183, 230` içinde `tekrarlariBirlestir: Boolean = true` parametresi kodlanmış olsa da `uygulama/DisaAktarici.kt:30-47, 136`, `ui/defter/DisaAktarSekmesi.kt` ve `kmp/cli/.../Tanimlar.kt:140-155` bunu dışarı açmaz; her zaman `true` çalışır.
- Kullanıcıya etkisi: Gruplu tefsirlerde her ayetin ayrı bölüm başlığıyla basılmasını isteyen kullanıcı ne arayüzden ne komut satırından birleştirmeyi kapatabilir.
- Önem derecesi: Önemli

### Madde 44: EPUB 3 sağdan sola (RTL) kitaplarda `<spine page-progression-direction="rtl">` eksikliği ve `toc.ncx` içinde sabit `dtb:depth="0"` meta verisi
- Python karşılığı: `src/exporters/epub_exporter.py:52, 128-130` (`ebooklib` bölümler varken `dtb:depth="1"` üretir ve dil/yön meta verisini işler).
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/EpubUretici.kt:83, 149, 171, 191` Arapça belge dilinde XHTML dosyalarına `dir="rtl"` yazsa da 171. satırdaki `<spine toc="ncx">` öğesine `page-progression-direction="rtl"` eklemez ve 191. satırda `toc.ncx` içine her zaman sabit `dtb:depth="0"` yazar.
- Kullanıcıya etkisi: Arapça dilde üretilen EPUB kitaplarda e-okuyucular sayfaları ters yönde (soldan sağa) çevirir; katı EPUB doğrulayıcıları `dtb:depth` uyarısı verir.
- Önem derecesi: Önemli

### Madde 45: Android PDF üretiminde yer imlerinin (`/Outlines`) hiç olmaması ve Masaüstü PDF'te `<h1>` kapak başlığı yer iminin eksikliği
- Python karşılığı: `src/exporters/pdf_exporter.py:203-216, 250-255, 271-275, 369-371` WeasyPrint üzerinden `<h1>` ve `<h2>` başlıklarından PDF okuyucu yan panel yer imlerini (`/Outlines`) otomatik üretir.
- Kotlin durumu: "Yarım" — Masaüstünde `kmp/shared/src/masaustuMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/MasaustuPdfUretici.kt:102, 130-142` yalnız `div.toc` ve `div.section[id] > h2` için düz yer imi ekler (`div.cover-page > h1` eklenmez); Android'de ise `androidMain/.../AndroidPdfUretici.kt:215-228` ve `android/print/PdfYazdirmaKoprusu.kt:43-90` WebView yazdırma altyapısı kullandığından üretilen PDF dosyasında hiçbir `/Outlines` yer imi bulunmaz.
- Kullanıcıya etkisi: Android cihazda üretilen PDF kitaplarda PDF okuyucuların içindekiler/yer imleri yan paneli tamamen boş gelir.
- Önem derecesi: Önemli

### Madde 46: Masaüstü PDF (`MasaustuPdfUretici.kt`) ve masaüstü otomatik kapakta (`Kapak.masaustu.kt`) OpenType `GSUB`/`GPOS` Arapça/Urduca/Farsça şekillendirme ve metin katmanı kısıtı
- Python karşılığı: `src/exporters/pdf_exporter.py:8-19, 271-275, 345-351` (WeasyPrint + Pango/HarfBuzz tam OpenType `GSUB`/`GPOS` şekillendirme ve mantıksal Unicode sırası) ve `src/utils/cover_generator.py:139-218`.
- Kotlin durumu: "Yarım" — `kmp/shared/src/masaustuMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/MasaustuPdfUretici.kt:90-99` OpenHTMLToPDF `ICUBidiReorderer` (Unicode Presentation Forms-B) kullandığından Amiri `GPOS` hareke/çeker/vakıf konumlandırması ve Presentation Forms-B karşılığı olmayan Farsça/Urduca/Kürtçe/Peştuca harfler eksik kalır ve PDF'ten kopyalanan Arapça metin görsel ters sırada çıkar; `masaustuMain/.../kapak/Kapak.masaustu.kt:41, 54` da `createGlyphVector` kullandığından Arapça defter başlıklarında şekillendirme bozulabilir.
- Kullanıcıya etkisi: Masaüstünde üretilen PDF'lerde harekeli Kur'an ibarelerinde kayma, Arapça metin kopyalama/ekran okuyucu bozulması ve Arapça kapak başlığı kopukluğu yaşanabilir.
- Önem derecesi: Önemli

### Madde 47: Koyu PDF (`PdfTema.KOYU`) üretiminde tüm kitabın tek bir `<td>` hücresine sarılması nedeniyle sayfa sonu ve iç tablo kırılmaları
- Python karşılığı: `src/exporters/pdf_exporter.py:278-287, 318-334` `@page { background: #1e1e24; }` kullandığından bölümler normal blok akışında kalır; kapak ve içindekiler sonrası sayfa sonları ile içerik tabloları düzgün bölünür.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/HtmlUretici.kt:251, 275, 280-303` ve `masaustuMain/.../MasaustuPdfUretici.kt:156-159` koyu temada kapak, içindekiler ve bütün bölümleri tek bir `<td class="koyu-icerik">` tablo hücresine koyar; tek `<td>` içindeki `page-break-after: always` kuralları ve iç içe `<table>` öğeleri sayfa kırma sorunlarına yol açar.
- Kullanıcıya etkisi: Koyu temalı PDF'lerde kapak, içindekiler ve ilk bölüm aynı sayfada birleşebilir; tablo içeren uzun tefsirlerde sayfa taşmaları görülebilir.
- Önem derecesi: Önemli

### Madde 48: Otomatik kapak canlı önizlemesi, küçültülmüş şablonda (`1073x1600`) ölçeklenmeyen `72 px` yazı boyutu, `auto_cover.png` kaydı ve proje `font.ttf` desteği
- Python karşılığı: `src/gui/project_wizard.py:48-52, 159-173, 240-268`, `src/gui/project_settings_dialog.py:52-56, 157-233`, `src/utils/cover_generator.py:21-35, 57-68, 144, 162-218` ve `src/cli.py:273-284, 986-994` canlı otomatik kapak önizlemesi gösterir, `1696x2528` şablonda `72..16 px` kullanır, proje klasörüne `auto_cover.png` yazar ve `<proje>/font.ttf` varsa kapakta onu kullanır.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DisaAktarSekmesi.kt:97-109` yalnız özel görsel seçildiğinde önizleme gösterir (`Kapak.kt:210` `otomatikPng` hiçbir yerde çağrılmaz); `kapak-sablonu.jpg` `1073x1600` boyutuna küçültüldüğü halde `Kapak.kt:28-29` `72..16 px` sınırlarını ölçeklemediği için yazılar yüzde 58 büyük basılır ve uzun açıklamalar taşar; proje klasörüne `auto_cover.png` yazılmaz (`Komutlar.kt:655-659, 687-691`) ve `font.ttf` okunmaz (`DisaAktarici.kt:239-246`).
- Kullanıcıya etkisi: Kullanıcı dışa aktarmadan önce otomatik kapağı göremez, otomatik kapak başlıkları çerçeveye göre iri veya taşmış çıkar ve KMP'de oluşturulan defter Python'da `auto_cover.png` bulamaz.
- Önem derecesi: Önemli

### Madde 49: Normal dışa aktarmada üzerine yazma onayı, `exports` sembolik bağlantı denetimi, Latin dışı adda klasör adı yedeği ve NFD dosya adı normalizasyonu
- Python karşılığı: `src/gui/export_dialog.py:256-295` var olan çıktıların üzerine yazmadan önce onay ister; `src/utils/path_utils.py:40-46, 109-165` `exports` klasörünün sembolik bağlantı olup proje dışını göstermesini engeller, Latin dışı adlı projede proje klasör adını yedek alır ve `NFKD` ile birleşik işaretleri temizler.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DisaAktarSekmesi.kt:224-235`, `uygulama/DisaAktarici.kt:143-144, 166-213` ve `cekirdek/DosyaAdi.kt:16-43`: mevcut dosyaların üzerine sormadan yazar, `exports` sembolik bağlantı denetimi yapmaz, Arapça adlı defterde klasör adı yerine sabit `"defter"` kullanır ve NFD birleşik işaretleri / transliterasyon harflerini `_` karakterine çevirir.
- Kullanıcıya etkisi: Önceki çıktılar uyarısız ezilir; dışarıdan alınan bir defter klasöründeki sembolik bağ defter dışına yazılmasına neden olabilir; Arapça adlı tüm defterlerin çıktıları `defter.epub` adını alır.
- Önem derecesi: Önemli

### Madde 50: Kilitli/açık çıktı dosyasına yazarken yeniden deneme, anlaşılır kilit hatası (`OutputFileLockedError`), `ATOMIC_MOVE` yedeği ve eski geçici dosya temizliği
- Python karşılığı: `src/utils/file_utils.py:83-199` ve `src/gui/export_dialog.py:57-59, 340-358` hedef dosya başka bir programda açıkken 5 kez yeniden dener, kilit sürüyorsa anlaşılır `OutputFileLockedError` uyarısı gösterir ve 1 saatten eski geçici dosyaları temizler.
- Kotlin durumu: "Hiç yok" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/ZipYazici.kt:160-171`, `masaustuMain/.../MasaustuPdfUretici.kt:174-181` ve `androidMain/.../PdfYayimlama.kt:29-36`: yeniden deneme ve anlaşılır kilit uyarısı yoktur, `ATOMIC_MOVE` desteklemeyen dosya sistemlerinde (ağ sürücüsü, FUSE) `REPLACE_EXISTING` yedeğine düşmeden hata fırlatır ve `.yaziliyor` kalıntılarını temizlemez.
- Kullanıcıya etkisi: Windows'ta PDF okuyucuda açık bir dosyanın üzerine yeniden çıktı alındığında teknik hata döner; `ATOMIC_MOVE` desteklemeyen bağlı disklere PDF kaydedilemez.
- Önem derecesi: Önemli

### Madde 51: Son dışa aktarma biçimini (`last_format`) hatırlama, arka plan indirmesi sürerken dışa aktarmayı kuyruğa alma (`queue_export`) ve HTML/PDF CSS beyaz liste kısıtı
- Python karşılığı: `src/gui/export_dialog.py:98-108, 166-219, 330-338` son üretilen biçimi hatırlar ve indirme sürerken projenin kopyasıyla dışa aktarmayı kuyruğa alır; `src/utils/html_processor.py:162-166` yalnız tehlikeli CSS ifadelerini süzüp diğer stilleri korur.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DisaAktarSekmesi.kt:90, 230` `sonBicim` alanını okumaz/güncellemez ve indirme sürerken üretim düğmesini kapatır; `disaaktarma/HtmlIsleyici.kt:112-124, 182-194` ise dar `IZINLI_CSS` listesi dışındaki güvenli satır içi stilleri düşürür.
- Kullanıcıya etkisi: Defterin son çıktı biçimi hatırlanmaz, indirme bitmeden üretim kuyruğa bırakılamaz ve bazı kaynak çerçeve/kutu stilleri çıktıda kaybolur.
- Önem derecesi: Küçük

### Madde 52: Hızlı Belge'de açıklama (`description`) alanı ve hedef kayıt klasörü seçimi (`Kayıt Yeri` / `Gözat`)
- Python karşılığı: `src/gui/project_wizard.py:936-940, 977-1009, 1022, 1028` ve `src/gui/main_window.py:976, 991, 1018, 1061-1063, 1083` Hızlı Belge'de açıklama kutusu ve hedef klasör seçicisi (`Gözat`) sunar; çıktıyı doğrudan seçilen klasöre yazıp dosya yöneticisinde açar.
- Kotlin durumu: "Hiç yok" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/giris/HizliBelgeSekmesi.kt:97-128, 224-235, 251, 270-273` içinde açıklama alanı ve kayıt klasörü seçimi yoktur; çıktılar her zaman sabit `<defterKoku>/Hizli-Belgeler` altına boş açıklamayla yazılır.
- Kullanıcıya etkisi: Hızlı Belge ile üretilen kitaplara kapak alt başlığı / açıklama eklenemez ve masaüstünde doğrudan Masaüstü veya İndirilenler gibi bir klasöre kayıt yapılamaz.
- Önem derecesi: Önemli

### Madde 53: Hızlı Belge indirme aşamasında 3 sekmeli kütük (`DownloadLogTabs`) ve kaynakta bulunamayan ayetlerde duraksama
- Python karşılığı: `src/gui/project_wizard.py:754-756, 801-841, 1065-1067` Hızlı Belge'nin indirme sayfasında indirilen, kaynakta bulunamayan ve hatalı ayetleri tek tek listeler; bulunamayan veya hatalı tek bir öğe bile varsa otomatik ilerlemeyip kullanıcıya gösterir.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/giris/HizliBelgeSekmesi.kt:202-216, 260-267` hangi ayetin hata aldığını listelemez (yalnız sayı gösterir) ve kaynakta bulunamayan (`bulunamayanlar`) bölümlerde hiç duraksamadan kitabı üretir.
- Kullanıcıya etkisi: Kullanıcı Hızlı Belge üretiminde hangi tefsir/ayetlerin kaynakta bulunmadığını veya neden hata aldığını madde madde göremez.
- Önem derecesi: Önemli

---

## Bölüm 5: Yönlendirme Taraması, Yok Sayma ve Tamamen Yönlendirme İçeren Ayetler (5 Madde)

### Madde 54: Yönlendirme sonuçlarında geniş bağlam önizlemesi (`baglam` ±300 karakter) ve özel şüphe sebebinin (`dipnot` / `kitap_adi` / `cilt_sayfa`) arayüzde gösterilmemesi
- Python karşılığı: `src/core/crossref_detector.py:31, 130-169, 286-287, 362-365` ve `src/gui/crossref_dialog.py:190-196, 277-290, 408-411` seçili satır için ±300 karakterlik bağlam önizlemesini ve şüpheli atıfların özel nedenini (`dipnot`, `kitap_adi`, `cilt_sayfa`) gösterir.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/yonlendirme/YonlendirmeTaramasi.kt:88-91, 134-156, 220-221` bu alanları üretip CLI JSON çıktısına (`Komutlar.kt:695-699, 716`) verse de `ui/defter/DefterBilgiSekmesi.kt:478, 491, 495` yalnızca `40` karakterlik kısa `parca` kesitini ve genel `"Şüpheli atıf"` metnini gösterir.
- Kullanıcıya etkisi: Kırk karakterlik kesit cümleyi yarıda kestiği için kullanıcı şüpheli bir atfın kitap künyesi mi yoksa gerçek ayet yönlendirmesi mi olduğunu arayüzden ayırt edemez.
- Önem derecesi: Önemli

### Madde 55: Masaüstü ekranında yönlendirme tarama durumu göstergesinin (`taranıyor` / `indirme bekleniyor` / `0 temiz`) olmaması
- Python karşılığı: `src/gui/widgets/crossref_status_button.py:9-62` ve `src/gui/main_window.py:2160-2223` durum çubuğunda her zaman görünür tıklanabilir düğmeyle `taranıyor`, `indirme bitince taranacak` ve `0` temiz durumlarını görsel ve ekran okuyucu etiketiyle duyurur.
- Kotlin durumu: "Yarım" — Mobil `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterEkrani.kt:706-717` (`YonlendirmeRozeti`) durumu duyurduğu halde masaüstü `kmp/desktopApp/.../MasaustuDefterEkrani.kt:328-330` `YonlendirmeRozeti` kullanmaz; yalnızca `cozulmemisYonlendirme > 0` iken sayı yazar, tarama sürerken veya indirme beklenirken hiçbir durum bildirmez.
- Kullanıcıya etkisi: Masaüstü ve ekran okuyucu kullanıcıları arka plan yönlendirme taramasının devam mı ettiğini yoksa tamamlandığını mı üst çubuktan anlayamaz.
- Önem derecesi: Önemli

### Madde 56: Geniş tarama (`genisTarama`) sonuçlarının arka plan tetikleyicisiyle dar taramaya ezilmesi ve ayet/tefsir çıkarıldığında sonuçların güncellenmemesi
- Python karşılığı: `src/gui/crossref_dialog.py:85-100, 210-255` ve `src/gui/main_window.py:1375-1422, 2155-2223` proje kapsamı değiştiğinde taramayı yeniler ve diyalogdaki geniş tarama seçimine uyar.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterModeli.kt:326-364, 544-589`: kullanıcı `genisTarama = true` açıp tarattıktan sonra bir indirme tamamlanırsa `yonlendirmeTaramasiIste(genis = false)` sonuçları dar taramayla ezer; ayrıca defterden ayet, sure veya tefsir çıkarıldığında `yonlendirmeTaramasiIste()` çağrılmadığı için silinen bölümlerin atıfları listede kalır.
- Kullanıcıya etkisi: Kullanıcının başlattığı geniş tarama sonuçları indirme bitince kendiliğinden kaybolur; silinen tefsir/ayetlerin eski yönlendirmeleri ekranda asılı kalır.
- Önem derecesi: Önemli

### Madde 57: Yok sayılan ayetleri ve tam sure yok saymalarını tek listede toplu görme ve toplu geri alma ekranı (`Listelenmeyenler`)
- Python karşılığı: `src/gui/ayah_manager_dialog.py:59-80, 128-194` ve `src/gui/main_window.py:1382-1422, 1612-1646` `Listelenmeyenler` bölümünde yok sayılmış tüm ayetleri ve tam sure yok saymalarını tefsir adlarıyla listeler; `Tümünü Seç / Tümünü Kaldır / Geri Al` ile topluca geri alır.
- Kotlin durumu: "Hiç yok" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/DefterBilgiSekmesi.kt:171-205` ve `ui/secim/AyetSecici.kt` içinde yok sayılan bölümleri toplu listeleyen veya toplu geri alan hiçbir arayüz yoktur; yalnız okuma ağacından tek tek geri alınabilir.
- Kullanıcıya etkisi: Çok sayıda yok sayılmış ayet veya sureyi inceleyip tek seferde geri almak mümkün değildir.
- Önem derecesi: Önemli

### Madde 58: Tamamen yönlendirme içeren ayetleri yok sayma özelliğinin hedef önkoşulu ve Sihirbaz / Hızlı Belge / Dışa Aktarma akışlarında bulunmaması
- Python karşılığı: `src/core/crossref_detector.py:18-20, 297-318` (300 karakter altı yönlendirme tespiti ve KMP tam yönlendirme yok sayma denetimi).
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/yonlendirme/YonlendirmeTaramasi.kt:51-53, 198-211, 279-302`, `YonlendirmeUygulama.kt:138-159` ve `ui/defter/DefterBilgiSekmesi.kt:378-406`: (1) otomatik değildir, yalnız `Defter` sekmesindeki düğmeye basılınca veya CLI `--ignore-redirect-only` ile çalışır; (2) hedef ayet henüz defterde değilse hepsi atlanır (önce hedefleri ekleyip sonra ikinci kez basmak gerekir); (3) `SihirbazEkrani.kt`, `HizliBelgeSekmesi.kt` ve `DisaAktarSekmesi.kt` akışlarında hiç yer almaz.
- Kullanıcıya etkisi: Kullanıcı `Defter` sekmesinde iki aşamalı elle işlem yapmadığı sürece (ve Hızlı Belge'de her durumda) yalnız `"6. ayete bakınız"` yazan boş yönlendirme bölümleri üretilen kitaba girer.
- Önem derecesi: Önemli

---

## Bölüm 6: Yerel Kaynaklar, Önbellek Onarım/Hiza/Temizleme Araçları, İndirici/Ağ, Güncelleyici ve CLI (14 Madde)

### Madde 59: Uygulama içi güncelleyici (`updater.py` + `update_dialog.py`), `check_updates` ayarı ve `Yardım > Güncellemeleri Denetle...` menüsü
- Python karşılığı: `src/core/updater.py:1-301`, `src/gui/update_dialog.py:1-160`, `src/utils/windows_package.py:7-21`, `src/gui/main_window.py:152, 537-542, 1530-1575` ve `src/gui/settings_dialog.py:70-76` GitHub sürümlerini açılışta ve elle denetler, sürüm notlarını gösterir, Windows klasik kurulumda SHA-256 doğrulamalı kurucuyu indirip çalıştırır ve MSIX paketinde denetimi kapatır.
- Kotlin durumu: "Hiç yok" — `kmp/` ağacının hiçbir modülünde (`shared`, `desktopApp`, `androidApp`, `cli`) sürüm denetleyicisi, güncelleme penceresi, `check_updates` ayarı veya `Güncellemeleri Denetle` menü öğesi (`MenuCubugu.kt:125-132`) yoktur.
- Kullanıcıya etkisi: Mağaza dışı kurulum yapan kullanıcılar yeni sürümlerden uygulama içinde haberdar olamaz ve tek tıkla doğrulanmış güncelleme yapamaz.
- Önem derecesi: Kritik

### Madde 60: Masaüstü kurulum paketlerinde (`MSI`, `EXE`, `Deb`, `Rpm`, `AppImage`) CLI ikilisinin paketlenmemesi ve sürüm numarasının `0.1.0` kalması
- Python karşılığı: `pyproject.toml:7` ve `src/__init__.py:3` (`0.17.1`), `src/main.py:142-148`, `packaging/windows/kurulum.iss` ve `packaging/flatpak/tefsir-defteri.sh:18` hem Windows kurulumunda `tefsir-defteri-cli.exe` ikilisini verir hem de Flatpak/ana giriş noktasından CLI alt komutlarını çalıştırır.
- Kotlin durumu: "Yarım" — `kmp/desktopApp/build.gradle.kts:10, 66-101`, `kmp/androidApp/build.gradle.kts:38` ve `kmp/cli/build.gradle.kts:35` içinde tüm hedeflerin sürümü `0.1.0` olarak kalmıştır; masaüstü kurucuları `:cli` modülünü paketlemez ve `kmp/desktopApp/.../Ana.kt:62-72` CLI alt komutlarını çalıştırmak yerine pencere açar.
- Kullanıcıya etkisi: Masaüstü kurulum paketini yükleyen kullanıcılar ve otomasyon ajanları kurulu paketten komut satırı aracına erişemez; paket sürümü `0.17.1` yerine `0.1.0` görünür.
- Önem derecesi: Kritik

### Madde 61: Yerel kaynakların masaüstü ve CLI'da yerinde (`base_path`) okunmayıp kopyalanması, güncellemede kimlik kopması, mükerrer CLI kopyası, `1 GB / 200.000 dosya` sınırı ve kodlama/kalıp doğrulaması
- Python karşılığı: `src/core/local_sources.py:34-37, 153-172, 220-245`, `src/gui/settings_dialog.py:203-241` ve `src/cli.py:501-510` yerel klasörü kopyalamadan yerinde bağlar, güncellemeleri anında yansıtır, aynı yolu mükerrer eklemez, boyut sınırı koymaz, tüm standart Python karakter kodlamalarını destekler ve bozuk `dosya_kalibi` sözdizimini ekleme anında reddeder.
- Kotlin durumu: "Yarım" — `kmp/shared/src/masaustuMain/kotlin/com/vktx71/tefsirdefteri/uygulama/MasaustuPlatformHizmetleri.kt:167-207`, `kmp/cli/.../Komutlar.kt:411-430`, `kaynak/DepoIceAktarici.kt:16-27, 78-99`, `kaynak/YerelKaynaklar.kt:225-238`, `kaynak/Kodlama.kt:17-24` ve `kaynak/Sablon.kt:10-35`: klasör her seferinde `yerel-kaynaklar/depo-<zaman>` altına kopyalanır (disk alanı ikiye katlanır, kaynakta yapılan düzeltmeler yansımaz, silip yeniden eklemek kimliği `100` -> `101` değiştirip mevcut defterleri koparır, CLI'da aynı yolu tekrar eklemek mükerrer kopyalar açar ve `1 GB` veya `200.000` dosya üstü arşivler reddedilir); ayrıca yalnız 5 kodlama tanınır ve bozuk `dosya_kalibi` ekleme anında hata vermez.
- Kullanıcıya etkisi: Büyük yerel tefsir külliyatları eklenemez, eklenenler iki kat disk harcar ve yerel depoyu güncellemek mevcut defterlerdeki tefsir kimliklerini bozar.
- Önem derecesi: Kritik

### Madde 62: Arayüzde projeden bağımsız toplu tefsir önbelleğe indirme aracı (`BulkDownloadDialog` — "Tüm tefsirleri indir")
- Python karşılığı: `src/gui/bulk_download_dialog.py:11-61` ve `src/gui/settings_dialog.py:100-103, 299-343` Ayarlar içinden açılan pencereyle proje oluşturmadan seçilen tefsirlerin 114 suresinin tamamını çevrimdışı kullanım için önbelleğe indirir.
- Kotlin durumu: "Hiç yok" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/giris/AyarlarSekmesi.kt:283-332` içinde toplu tefsir seçip önbelleğe indirme ekranı yoktur (yalnız masaüstü CLI'da `cache --all` vardır; Android'de hiç yapılamaz).
- Kullanıcıya etkisi: Android ve masaüstü arayüz kullanıcıları çevrimdışı çalışma öncesinde istedikleri tefsirlerin tamamını tek adımda önbelleğe indiremez.
- Önem derecesi: Kritik

### Madde 63: `Araçlar > Projedeki Tüm Ayet Tefsirlerini Yeniden İndir...` komutu ve zorla yeniden indirmede `Kaynakta Yok` yanıtının eski bozuk HTML'yi temizlememesi
- Python karşılığı: `src/gui/main_window.py:514-518, 1853-1904` ve `src/core/cache.py:401-441` projedeki tüm ayet tefsirlerini yedekli (`stash_cached` / `restore_stashed`) biçimde tek komutla yeniden indirir; kaynak `NOT_FOUND_MARKER` dönerse eski hatalı HTML silinip işaretçi yazılır.
- Kotlin durumu: "Yarım" — `kmp/desktopApp/.../MenuCubugu.kt:120-124` ve `ui/defter/DefterBilgiSekmesi.kt:246-269` tüm projeyi tek seferde yeniden indiren komut içermez (yalnız ağaç düğümünden tekil yeniden indirme vardır); ayrıca `cekirdek/Indirme.kt:302-306` `zorla = true` iken kaynak `Yok` dönerse eski hatalı HTML metnini silmeyip korur ve yerel kaynak üzerinde yeniden indirme denendiğinde yanıltıcı `"Kaynakta Yok"` sonucu döndürür (`kaynak/TefsirIndirici.kt:179-181`).
- Kullanıcıya etkisi: Çok tefsirli bir defterin tamamı tek tıkla yenilenemez ve eski sürümden kalma sahte/boş HTML önbellek dosyaları yeniden indirmeyle temizlenemez.
- Önem derecesi: Önemli

### Madde 64: CLI `cache --hiza-denetle` seçeneği ve mevcut önbellekte quran.com (`006`) hiza onarımı (`audit_alignment`)
- Python karşılığı: `src/cli.py:1094-1121, 1474-1479` ve `src/core/downloader.py:1238-1329` mevcut önbellekteki `006` (quran.com) dosyalarını tarar, `verses` alanına göre kayık ayet gruplarını düzeltir veya siler ve ağ hatasında eski dosyayı geri yükler.
- Kotlin durumu: "Hiç yok" — `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Tanimlar.kt:157-166`, `Komutlar.kt:1007-1040`, `cekirdek/Onbellek.kt` ve `kaynak/TefsirIndirici.kt:461-478` içinde `--hiza-denetle` seçeneği ve mevcut önbelleği denetleyip onaran araç yoktur.
- Kullanıcıya etkisi: Önceki sürümlerden devralınan önbellekteki hizasız quran.com kayıtları topluca tespit edilip onarılamaz.
- Önem derecesi: Önemli

### Madde 65: CLI `cache --temizle-hatali` seçeneği ve kaynak `005` (Altafsir) için `40 KB` üstü bozuk tam sayfa elemesi (`purge_invalid` + `SUSPICIOUS_CONTENT_SIZE`)
- Python karşılığı: `src/cli.py:1123-1126, 1480-1485` ve `src/core/cache.py:19, 245-285` kaynak `005` için `40 KB` üstü bozuk tam sayfa HTML kayıtlarını geçersiz sayar ve `cache --temizle-hatali` ile kalıcı olarak `<!-- TEFSIR_NOT_FOUND -->` işaretçisine dönüştürür.
- Kotlin durumu: "Hiç yok" — `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Tanimlar.kt:157-166`, `Komutlar.kt:1007-1040` ve `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/kaynak/TefsirKaynaklari.kt:50` içinde `--temizle-hatali` komutu, `purge_invalid` işlevi ve `40 KB` şüpheli boyut kontrolü yoktur.
- Kullanıcıya etkisi: Eski önbellekte uyarı metni içermeden tam Altafsir web sayfası olarak kalmış `>40 KB` bozuk dosyalar okuma ekranına ve üretilen e-kitaplara sızar.
- Önem derecesi: Önemli

### Madde 66: Defter silmede `owned_projects.json` sahiplik doğrulaması, kök altındaki klasörde yabancı dosya koruması ve okuma/UTF-8 hatasında `.yedek` kurtarması
- Python karşılığı: `src/utils/file_utils.py:202-350` kurulum sahipliğini `owned_projects.json` ile doğrular ve yabancı kullanıcı dosyalarını korur; `src/core/project.py:618-650, 681-714` dosya okuma veya UTF-8 çözme hatasında da `.tdp.bak` yedeğinden açmayı dener.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/cekirdek/DefterDeposu.kt:76-80, 110-128, 188-203` `owned_projects.json` tutmaz, etkin kök altındaki işaretçili klasörde yabancı kullanıcı dosyası olup olmadığına bakmadan tüm klasörü `deleteRecursively` ile siler ve yedeğe yalnız JSON ayrıştırma hatasında geçer (okuma hatasında veya bozuk UTF-8 baytlarında yedeğe düşmez).
- Kullanıcıya etkisi: Defter klasörüne kullanıcının sonradan koyduğu kişisel not/dosyalar defter silinirken kaybolabilir; disk okuma veya UTF-8 bozulmasında sağlam yedek varken defter açılamayabilir.
- Önem derecesi: Önemli

### Madde 67: İndirme iptalinin (`iptalIstendi`) sayfalı kaynak döngüsünde, yeniden deneme uykularında ve HTTP akışında denetlenmemesi ile `sslDogrula` parametresinin uygulanmaması
- Python karşılığı: `src/core/downloader.py:238, 261, 284-287, 451, 720, 746-756, 803-807, 887, 1091, 1463` ve `src/core/net_guard.py:128, 147-153, 174-176` iptal bayrağını her 64 KB akış parçasında, yeniden deneme beklemelerinde ve Tahavi (`004`) 50 alt sayfa döngüsünde denetler; ayrıca kaynak `"verify_ssl"` değerini TLS oturumuna uygular.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/bilesen/IndirmeGorunumu.kt:136-138`, `cekirdek/Indirme.kt:188, 221`, `kaynak/TefsirIndirici.kt:213, 231, 641-652` ve `kaynak/KtorHttpIstemcisi.kt:20-35`: iptal yalnız iki öğe arasında kontrol edilir (50 alt sayfalı sure ve hata beklemeleri hemen durmaz); `KtorHttpIstemcisi.getir` içindeki `sslDogrula` parametresi de gövdede hiç kullanılmaz.
- Kullanıcıya etkisi: Uzun sayfalı sure indirilirken veya yavaş bir kaynakta İptal düğmesine basıldığında indirme dakikalarca durmayabilir; `"verify_ssl": false` gerektiren kaynak tanımları çalışmaz.
- Önem derecesi: Önemli

### Madde 68: CLI `--json` çıktı şeması uyumsuzlukları (`kaynak listele --json`, `sources --json`, `recent --json`, `tafsirs --json`, `crossref --json`) ve `recent` dış defter takibi
- Python karşılığı: `src/cli.py:389, 395-418, 444-450, 470-499, 806-826` içinde `kaynak listele --json` kimlik anahtarlı sözlük (`base_path`, `enabled`, `tefsirs` dahil), `sources --json` tam kaynak alanlarını (`id`, `source_type`, `cross_ref_keyword`, `url_pattern`, `request_delay`), `recent --json` açılış sırasıyla dış projeler dahil `last_opened` alanını, `tafsirs --json` `note` alanını ve `crossref --json` boş `""` dizgesini döndürür.
- Kotlin durumu: "Yarım" — `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:257-318, 331-345, 387-410, 713`: `kaynak listele --json` sözlük yerine dizi döndürür ve `base_path`, `enabled`, `tefsirs` içermez; `sources --json` `source_type` yerine `type` yazar ve `id`, `cross_ref_keyword`, `url_pattern`, `request_delay` içermez; `recent` `disDefterler` ve `new --path` ile oluşturulan dış defterleri listelemez ve `last_opened` vermez; `tafsirs --json` `note` alanını düşürür; `crossref --json` `suspicion_reason: null` döndürür.
- Kullanıcıya etkisi: Mevcut CLI `--json` sözleşmesine göre yazılmış otomasyon betikleri ve ajan iş akışları tip/alan uyumsuzluğu nedeniyle kırılır; özel yolda oluşturulan defterler `recent` ve `--project <ad>` ile bulunamaz.
- Önem derecesi: Önemli

### Madde 69: Erişilemeyen yerel kaynak uyarılarının uygulama açılışında ve katalog kullanan tüm CLI komutlarında gösterilmemesi
- Python karşılığı: `src/gui/main_window.py:153, 167-176, 1503` uygulama açılışında erişilemeyen yerel depolar için uyarı penceresi açar; `src/cli.py:48-53` katalog yükleyen her komutta `stderr` üzerine `UYARI:` yazar.
- Kotlin durumu: "Yarım" — `kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/UygulamaKapsayici.kt:132-146` uyarıları toplar ama açılışta göstermez (yalnız `Ayarlar > Kaynaklar` açılırsa görünür: `AyarlarSekmesi.kt:492`); CLI'da da `Komutlar.kt:409` uyarıyı yalnız `kaynak listele` komutunda basar.
- Kullanıcıya etkisi: Harici diskteki yerel kaynağı bağlı olmayan kullanıcı tefsirlerin neden sessizce devre dışı kaldığını açılışta veya `export` sırasında fark edemez.
- Önem derecesi: Küçük

### Madde 70: CLI komut sözleşmesi farkları: üst seviye `--cli` bayrağı, alt komutsuz `pin`, `pin remove` / `project remove-tafsirs` kimlik doğrulaması, `new` komutunda `varsayilanGruplama` ve `cache --info` erken dönüşü
- Python karşılığı: `src/cli.py:151-165, 355-365, 542-570, 667-681, 1081-1092, 1210-1213, 1296-1305` içinde `--cli` bayrağı ve yalın `pin` geçerlidir, `pin remove` ve `project remove-tafsirs` bilinmeyen/sabit olmayan kimlikte hata verir ve `--info` / `--clear` işlendikten sonra erken döner.
- Kotlin durumu: "Yarım" — `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Ayristirici.kt:111-112, 148-151`, `Tanimlar.kt:22, 53-60, 170-174` ve `Komutlar.kt:263, 471-475, 543-547, 1010-1039`: `--cli` ve alt komutsuz `pin` çıkış kodu `2` ile reddedilir; `pin remove` ve `project remove-tafsirs` var olmayan kimliklerde bile `0` döner; `new` komutu ayardaki `varsayilanGruplama` yerine sabit `"tefsir"` kullanır; `cache --info` verildiğinde ek indirme bayraklarını da çalıştırır.
- Kullanıcıya etkisi: `tefsir-defteri --cli ...` veya `tefsir-defteri pin` kullanan betikler hata alır; yanlış yazılan tefsir kimlikleri sessizce başarılı görünür.
- Önem derecesi: Küçük

### Madde 71: Flatpak kum havuzu geçici dizin koruması (`/tmp` ve `/var/tmp` engeli) ile CLI `SIGINT (130)` ve `BrokenPipe (0)` çıkış kodları
- Python karşılığı: `src/cli.py:303-323, 358-360, 1521-1529` Flatpak kum havuzunda süreç kapanınca silinecek `/tmp` ve `/var/tmp` yollarına proje oluşturulmasını engeller; `KeyboardInterrupt` için `130`, `BrokenPipeError` için `0` çıkış kodu döndürür.
- Kotlin durumu: "Hiç yok" — `kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:257` ve `Main.kt:20-57` Flatpak geçici dizin denetimi ve `SIGINT` / `BrokenPipe` özel çıkış kodu eşlemesi içermez.
- Kullanıcıya etkisi: Flatpak içinden `/tmp` altına oluşturulan defter süreç bitince sessizce kaybolur; borulanan (`| head`) çıktılarda kırık boru istisnası oluşabilir.
- Önem derecesi: Küçük

### Madde 72: CLI `manual` kılavuzunun kısaltılmış olması (`kilavuz.md` 128 satır vs `docs/cli-manual.md` 533 satır)
- Python karşılığı: `src/cli.py:1174-1192` ve `docs/cli-manual.md:1-533` içinde `tefsir-kunye.json` yerel kaynak şeması, tüm `--json` çıktı alanları, kabuk tırnaklama örnekleri ve uçtan uca ajan iş akışı yer alır.
- Kotlin durumu: "Yarım" — `kmp/cli/src/main/resources/kilavuz.md:1-128` ve `Komutlar.kt:1044-1049` yalnızca kısa komut özetini içerir; yerel kaynak künyesi şeması, JSON çıktı şemaları ve `TEFSIR_DEFTERI_VERI` ortam değişkeni belgelenmemiştir.
- Kullanıcıya etkisi: `manual` çıktısını referans alan kullanıcılar ve yapay zeka ajanları yerel kaynak künyesi ile JSON şema ayrıntılarını kılavuzda bulamaz.
- Önem derecesi: Küçük

---

## Sayısal Özet

Toplam tespit edilen eksik veya yarım madde sayısı: 72

Kotlin durumuna göre dağılım:
- Hiç yok: 22 madde (Madde 8, 11, 14, 15, 16, 18, 19, 28, 32, 34, 37, 38, 39, 42, 50, 52, 57, 59, 62, 64, 65, 71)
- Yarım: 50 madde

Önem derecesine göre dağılım:
- Kritik: 12 madde (Madde 1, 4, 25, 28, 29, 30, 34, 39, 59, 60, 61, 62)
- Önemli: 47 madde
- Küçük: 13 madde (Madde 10, 14, 18, 19, 23, 24, 27, 33, 51, 69, 70, 71, 72)

Denetim alanlarına göre dağılım:
- Bölüm 1 (Ayarlar penceresi ve uygulama/proje ayarları): 12 madde (2 Kritik, 9 Önemli, 1 Küçük)
- Bölüm 2 (Üst menüler, araç çubukları, kısayollar, karşılama, sihirbazlar ve bağlam menüleri): 15 madde (1 Kritik, 8 Önemli, 6 Küçük)
- Bölüm 3 (Okuma ekranı, ağaç, çoklu panel, arama, kopyalama, yazı tipi, HTML öğeleri ve kontrast): 15 madde (5 Kritik, 9 Önemli, 1 Küçük)
- Bölüm 4 (Dışa aktarma, kapak ve Hızlı Belge): 11 madde (0 Kritik, 10 Önemli, 1 Küçük)
- Bölüm 5 (Yönlendirme taraması, yok sayma ve tamamen yönlendirme içeren ayetler): 5 madde (0 Kritik, 5 Önemli, 0 Küçük)
- Bölüm 6 (Yerel kaynaklar, önbellek araçları, indirici/ağ, güncelleyici ve komut satırı): 14 madde (4 Kritik, 6 Önemli, 4 Küçük)
