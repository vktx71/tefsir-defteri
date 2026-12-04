# Düzeltme raporu: eksik-listesi-carbon.md, 12 Kritik madde

4 Aralık 2026 · Taban commit `4b0f36f`, dal `gelistirme` · Commit atılmadı.

Yeni arayüz metinleri Türkçe, İngilizce ve Arapça dosyalara eklendi (`values`, `values-en`, `values-ar`).

## Madde 1: Proje dışa aktarma alt ayarları
Önceki turda başlamıştı, tamamlandığı denetlendi. Dışa Aktar sekmesinde seçili biçimlere göre PDF (kapak, içindekiler, 8–24 punto yazı boyutu kaydırıcısı), EPUB (kapak) ve HTML (içindekiler, yazı tipi gömme) ayarları: `ui/bilesen/DisaAktarmaSecenekleri.kt` (`BicimAyarlari`), `ui/defter/DisaAktarSekmesi.kt`. `PdfAyarlari.yaziBoyutuyla` sınırı uygular. CLI'a `--font-size` eklendi (`cli/Tanimlar.kt`, `cli/Komutlar.kt`). Test: `DefterJsonTest`, `CalistirmaTest`.

## Madde 4: Önbellek taşıma ve temizleme öncesinde indirmeleri durdurma
Önceki turda başlamıştı, tamamlandığı denetlendi. `uygulama/IndirmeKaydi.kt` süren indirmeleri kaydeder ve `hepsiniDurdur` ile durdurup bekler; `UygulamaKapsayici.onbellekKilidi` indirmeler (paylaşımlı) ile temizlik ve taşımayı (özel) sıralar. Temizlik sonucu (`Tamam`, `Mesgul`, silinemeyen dosya sayısı, hata) Ayarlar'da gösterilir; taşımada `TasimaDurumu.OnbellekMesgul`. Toplu indirme (Madde 62) de aynı kayda girer. Test: `IndirmeKaydiTest`, `OnbellekTest`.

## Madde 25: Okumayı kesmeyen indirme ayrıntısı ve canlı kütük
Önceki turda başlamıştı; eksik olan ilk indirme ipucu bu turda eklendi. Canlı 3 sekmeli kütük `ui/bilesen/IndirmeKutugu.kt`, ortak ayrıntı içeriği `ui/bilesen/IndirmeDetayi.kt` (tarama fazı göstergesi dahil), masaüstünde ayrı ve okumayı kesmeyen pencere `masaustu/IndirmeDetayPenceresi.kt`, Android'de iletişim kutusu. Bütün eksikler "kaynakta yok" çıksa da üst şerit sorun özetini ve Ayrıntılar düğmesini gösterir. Yeni: oturumun ilk arka plan indirmesinde beş saniyelik ipucu (`EksikIndirmeUyarisi.kt`, `DefterModeli.ilkIndirmeIpucunuAl`). Test: `IndirmeKutuguTest`, `IlkIndirmeIpucuTest`.

## Madde 28: HTML tabloları
`okuma/OkumaBicimleyici.kt` tabloyu `BlokTuru.TABLO` bloğuna (`OkumaTablosu`, `TabloHucresi`) çevirir: thead/tbody/tfoot, th kalın, colspan genişlik, rowspan alttaki yer tutucularla ızgaraya yerleşir; aşırı birleştirme 50 sütun ve 100 satırla sınırlıdır. `ui/defter/OkumaSekmesi.kt` (`TabloGorunumu`) kenarlıklı ızgara çizer, çok sütunlu tabloyu dar ekranda yatay kaydırır, hücre içinde arama vurgusu gösterir. Düz metinde hücreler sekme, satırlar satır sonuyla ayrılır ("Bakara255" yapışması yok). Test: `OkumaTabloZeminYonTest`.

## Madde 29: Satır içi ve blok zemin renkleri
`background-color`, `background` (ilk renk) ve `bgcolor` okunur (`OkumaBicimleyici.zeminCoz`, saydamlık korunur). Blok öğesinin zemini bloğun kutusu olarak, satır içi zemin metin zemini olarak, hücre zemini hücrede çizilir. Koyu temada `KontrastKoruma` zeminleri koyulaştırmaya devam eder; açık temada koyu kutu kendi zemininde çizildiği için içindeki beyaz yazı okunur. Zemini bilinmeyen çok açık yazı açık temada tema rengine düşer. Test: `OkumaTabloZeminYonTest`.

## Madde 30: Arapça paragraf yönü ve dir/lang
Çeviriyazı artık HTML'e gömülmez; Arapça parçanın ardına `ceviriYazi` işaretli ayrı parça olarak eklenir ve yön hesabına katılmaz, böylece Türkçe tefsirdeki tamamen Arapça ayet paragrafı sağdan sola kalır. `dir="rtl|ltr"`, `direction:` stili ve `lang="ar|fa|ur|..."` blok yönünü belirler; `lang` Arapça ise parçalar Arapça (Amiri ve `ar` yerel ayarı) sayılır. Sağdan sola bloklar `LocaleList("ar")` ve `2em` satır yüksekliğiyle çizilir. Test: `OkumaTabloZeminYonTest`.

## Madde 34: Sekme değişince kaydırma konumu
`okuma/KaydirmaHafizasi.kt` panel ve sekme anahtarıyla ilk görünen öğe ve kaymayı tutar (en çok 256 kayıt, en eski kullanılan düşer). `DefterModeli.kaydirmaHafizasi`; `OkumaMetni` konumu geri yükler ve kaydeder; mobil (sol/sağ) ve masaüstü (panel kimliği) çağrıları bağlandı. Test: `OkumaTabloZeminYonTest.kaydirmaHafizasiSekmeBasinaKonumTutar`.

## Madde 39: Masaüstü ağaçta klavye gezinmesi
`okuma/AgacGezinme.kt` karar mantığı: Yukarı/Aşağı, Home/End, Sağ (dal aç ya da ilk çocuğa in), Sol (dal kapat ya da üst düğüme çık), Enter/Boşluk, Menu ve Shift+F10. `AgacPaneli` yeni `listeOdagi` parametresiyle ağaç listesini tek odak durağı yapar; satırlar ve üç nokta düğmesi ayrı Tab durağı tüketmez, odaklı satır çerçeveyle görünür ve ekran okuyucuya canlı bölge olarak bildirilir, odak görünür alana kaydırılır, liste değişince aynı satırda kalır. F6 artık doğrudan bu listeye gelir (`MasaustuDefterEkrani.kt`). Test: `AgacGezinmeTest`.

## Madde 59: Uygulama içi güncelleyici
`guncelleme/Guncelleme.kt`: Python `updater.py` karşılığı; sürüm karşılaştırma, GitHub Releases yanıtı ayrıştırma (taslak, ön yayın ve geçersiz etiket atlanır), yalnız izinli GitHub sunucularına yönlendirme, 200 dışı yanıt hata. Kurulum dosyası adı etiketten üretilir (MSI ya da Python Inno Setup kurucusu); özet `digest` alanından ya da `.sha256` varlığından. `ui/giris/GuncellemePenceresi.kt` (`GuncellemeModeli`): açılış denetimi sessiz (yalnız yeni sürüm varsa pencere), elle denetim her sonucu gösterir; sürüm notları, "İndir ve kur" ya da "Sürüm sayfasını aç". `check_updates` karşılığı `UygulamaAyarlari.guncellemeleriDenetle` ve Ayarlar'da anahtar ile "Güncellemeleri şimdi denetle". Masaüstünde `Yardım > Güncellemeleri Denetle…` menüsü. Windows klasik (jpackage) kurulumda `uygulama/GuncellemeIndirici.kt` dosyayı akışla indirir, SHA-256 doğrular, tutmazsa siler; MSI `msiexec /passive`, Inno `/SILENT ...` ile başlatılır ve uygulama kapanır. MSIX paket kimliği `masaustu/WindowsPaketi.kt` (JNA, `GetCurrentPackageFullName`) ile algılanır; o zaman denetim kapanır ve Ayarlar'da mağaza notu görünür. Android ve Linux'ta sürüm sayfası açılır. Test: `GuncellemeTest` (5 test).

## Madde 60: Sürüm ve CLI'ın masaüstü paketinde olması
Tek sürüm kaynağı `kmp/gradle.properties` içinde `tefsirdefteri.surum=0.17.1`; masaüstü paketleri, CLI jar bildirgesi ve Android (`versionName` 0.17.1, `versionCode` 1701) buradan okur. Masaüstü `:cli` modülüne bağlandı; `Ana.kt` ilk argüman bir alt komut, `--cli`, `--help` ya da `--version` ise pencere açmadan CLI'ı çalıştırır (`cli/CliGirisi.kt`; var olan dosya adı alt komut sayılmaz). Kurulum klasörüne `lib/app/resources/tefsir-defteri-cli` (Linux) ve `app\resources\tefsir-defteri-cli.bat` (Windows, konsola yazabilen başlatıcı) girer; paketle gelen Java'yı kullanır. jpackage çalıştırma iznini düşürdüğü için `createDistributable` sonrası izin geri verilir. Doğrulama: dağıtımda `bin/tefsir-defteri --version` ve `lib/app/resources/tefsir-defteri-cli --version` ikisi de "tefsir-defteri 0.17.1" yazdı. Test: `CliGirisiTest`.

## Madde 61: Yerel kaynakların yerinde bağlanması
Masaüstü ve CLI'da klasör artık kopyalanmaz, yerinde bağlanır (`MasaustuPlatformHizmetleri.kaynakDeposunuAktar`; künye kökte ya da iki alt düzeyde aranır). Kaynaktaki düzeltmeler anında yansır, disk iki kat harcanmaz, boyut ve dosya sayısı sınırı yoktur, aynı klasör yeniden eklenince aynı kimlik döner. ZIP, yoluna göre sabit adlı `zip-<özet>` klasörüne açılır; yeniden eklemek eski açılımın yerine geçer (kimlik değişmez, mükerrer kopya olmaz). Kayıttan çıkarınca yalnız uygulamanın kendi kopyası silinir. Android (SAF) kopyalamaya devam eder. Kodlama: beş yerleşik tablonun yanında platformun bütün standart kodlamaları (`PlatformKodlama`, expect/actual; Python adları `cp1252`, `koi8_r`, `shift_jis` gibi). `dosya_kalibi` Python `str.format` sözdizimine göre ekleme anında denetlenir (`Sablon.dogrula`). Test: `YerelKaynakDogrulamaTest`, `CalistirmaTest.yerelKlasorYerindeBaglanir`, `CalistirmaTest.yerelZipYenidenEkleninceGuncellenir`.

## Madde 62: Toplu tefsir indirme
`ui/giris/TopluIndirme.kt`: Ayarlar'da "Tefsirleri toplu indir…" düğmesi; pencerede etkin kaynakların tefsirleri aranıp seçilir, seçilenlerin 114 suresinin tamamı (6236 ayet) önbelleğe iner, önbellektekiler atlanır. İlerleme, iptal ve yeniden deneme mevcut indirme görünümüyle; indirme uygulama kapsamında sürer, pencere ya da Ayarlar kapansa da yarıda kalmaz (`UygulamaKapsayici.topluIndirme`). Android'de de çalışır. Test: `TopluIndirmeTest`.

## Testler ve derlemeler
Hepsi geçti: `:shared:masaustuTest` 455 test, `:shared:testAndroidHostTest` 363 test, `:desktopApp:jvmTest` 21 test, `:cli:test` 36 test; hata ve atlanan yok. `:desktopApp:compileKotlinJvm`, `:cli:installDist` (`tefsir-defteri --version` 0.17.1) ve `:androidApp:assembleRelease` sorunsuz. `apksigner verify`: "Verifies", v2 imzası doğrulandı; APK `versionCode 1701`, `versionName 0.17.1`.

Test sırasında bulunup düzeltilenler: açılıştaki güncelleme denetimi geliştirme ve test çalıştırmasında (sürüm "geliştirme") ağdan her yayını yeni sayıp pencere açıyordu; sürüm numarası olmayan çalıştırma artık açılışta denetlemez. Ağaç satırları ayrı Tab durağı olmaktan çıkınca fareyle tıklama odağı ağaca vermiyordu; tıklama artık odağı ağaç listesine ve o satıra verir (`CokluPanelArayuzTest` bunu bekliyor).

Not edilecekler: Bu makinede jpackage'ın Linux yerel başlatıcısı (`bin/tefsir-defteri`) her çalışmada başta "pure virtual method called" uyarısı basıyor, çıkış kodu 0 ve çıktı doğru; CLI betiği (`tefsir-defteri-cli`) bunu basmıyor. Bu turdaki değişiklikten mi yoksa başlatıcıdan mı geldiği ayrıca denenmedi. Windows'ta MSI ve EXE kurulum, `.bat` başlatıcı, güncelleyicinin indirip kurması ve MSIX algılaması Windows makinede elle denenmedi. Güncelleyicinin bulabilmesi için yayınlara `TefsirDefteri-<sürüm>.msi` (ya da `tefsir-defteri-<sürüm>.msi`) adlı kurulum ve GitHub özeti ya da yanında `.sha256` dosyası konmalı.
