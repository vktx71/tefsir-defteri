# Son rötuş: Windows ve Linux doğrulama bulguları, Carbon Küçük maddeleri

5 Aralık 2026 · `gelistirme` · taban `275dc99` · commit atılmadı.

## Windows doğrulama bulguları

- MSI/EXE Türkçe yerel hatası (CNDL0014): `desktopApp/build.gradle.kts` Windows'ta her jpackage görevinin başında `JAVA_TOOL_OPTIONS` değişkenine `-Duser.language=en -Duser.country=US` ekler, görev bitince eski değeri geri yazar. Compose bağımsız değişkenleri jpackage'a `@dosya` ile verdiği için `-J` bayrağı kullanılamıyor; jpackage çocuk süreci ortamını Gradle daemon'ının `System.getenv()` haritasından aldığından bu harita yansımayla güncelleniyor (daemon `java.base/java.util` paketini açık başlatıyor). Yansıma başarısız olursa derleme durmaz, elle `set JAVA_TOOL_OPTIONS=...` öneren uyarı yazılır. Gerçek Windows'ta MSI üretimiyle denenmedi.
- Paketteki `tefsir-defteri-cli.bat`: Compose jlink'i `--strip-native-commands` ile çağırıp `runtime\bin\java.exe` dosyasını siliyordu. `AbstractJLinkTask` görevlerinde bu iç ayar yansımayla kapatıldı; Linux paketinde `lib/runtime/bin/java` artık var. Betik ayrıca `JAVA_HOME` ve PATH'e düşer, satır sonları CRLF.
- `MasaustuKlasorTest.belgelerKlasoruXdgVeUserDirsIleBulunur`: test `/xdg/...` gibi yalnız Unix'te mutlak olan yollar kullanıyordu. Yollar geçici klasörden mutlak üretiliyor, göreli XDG değerinin yok sayıldığı da sınanıyor.
- F11: Windows'ta Compose tam ekranı başlık çubuğunu bırakıyordu. `WindowsTamEkran` (PencereGorunumu.kt) tam ekrana geçişte JNA ile `WS_CAPTION` ve `WS_THICKFRAME` biçemlerini kaldırıp pencereyi bulunduğu ekranın tamamına yerleştiriyor, çıkışta eski biçemi geri veriyor. Windows dışında hiçbir şey yapmaz.
- PDF yer imleri: çıktı başlıkları Python'dan kalan ASCII adı (`Ihlas`) kullanıyordu. `IcerikDuzenleyici` artık Türkçe yazımı (`İhlâs`, `Fâtiha`) veriyor; EPUB, HTML ve PDF başlıkları ile yer imleri böyle. Yer imi adları ayrıca NFC'ye çevriliyor (ayrık işaretli yazım Windows okuyucularında işaretsiz görünüyordu).
- Görünüm menüsü 1280x720'de başlığı örtüyordu: menü satırları 48 dp yerine 32 dp; panel, sekme ve bölüm gezintisi ile arama yeni `Git` menüsüne taşındı (Türkçe ve İngilizce erişim harfi G; Görünüm ile aynı harf art arda basışla sırayla açılır).

## Linux doğrulama bulguları (dogrulama-linux-275dc99.md)

1. Açıklama içeren ayetin yok sayılması: `tamYonlendirmeMi` ilk atıftan önce atıf içermeyen tam bir cümle (en az üç harf) varsa içeriği yalnız yönlendirme saymıyor. "Kandil kandil metni ... . Ayrıca bkz: 5." artık korunuyor; "Hz. Peygamber ... bkz: 5." gibi kısaltmalar cümle sayılmıyor.
2. Hedefin tefsiri kaynakta yokken yok sayma: tarama, tam yönlendirmenin hedefi o tefsirde "kaynakta yok" işaretliyse `hedefKaynaktaYok` alanını doldurur; `tamYonlendirmeleriYokSay` bu ayetleri hem doğrudan hem hedef ekleme yolunda atlar. CLI JSON'una `target_not_in_source` alanı ve atlama iletisine neden eklendi.
3. Python'daki Türkçe tercih: göç `"language": "tr"` (ve `tr_TR` gibi yerel adlar) değerini artık Türkçe alıyor; Python'da dil yazılı değilse sistem dili geçerli.
4. Okuma metni sağ tık menüsü: metnin seçim kapsayıcısı sağ tıkı kendi menüsüyle karşılayıp dış menüyü engelliyordu. "Tümünü seç" ve "Tümünü kopyala" `ContextMenuDataProvider` ile o menüye ekleniyor (seçim varken "Kopyala" ile birlikte); dış alan boş listeli menüyle aynı öğeleri gösterir. Gerçek pencerede elle denenmedi.
5. İngilizce önbellek taşıma penceresindeki ters eğik çizgiler: Compose kaynakları `\'` ve `\"` kaçışlarını çözmüyor. Bütün `composeResources` dizelerinden bu kaçışlar kaldırıldı; `DizeKaynaklariTest` yeniden girmesini engelliyor.

## Carbon Küçük maddeleri

- 10: Ayarlar'daki okuma önizlemesinde Arapça parça Amiri ile çiziliyor (`okumaOnizlemesi`); "Sistem" seçiliyse sistem yazı tipi kalıyor.
- 14: Dosya menüsünde son açılan altı defter (yalnız var olanlar); seçince karşılama üstünde yalnız o defter kalır.
- 18: Görünüm menüsünde panel sayısı (1-4, fazlası sondan kapanır) ve tema (Açık, Koyu, Sisteme göre) tekli seçim olarak.
- 19: Araçlar menüsünde EPUB, PDF ve HTML'e özel dışa aktarma (yalnız o biçim seçili açılır) ve Yönlendirme taraması; menü çubuğunun sağında ana araç çubuğu (yeni, aç, kaydet, dışa aktar, yönlendirme taraması).
- 23: "Ayet ekle" penceresi Ayet yöneticisi oldu: defterdeki ayetler seçili açılır, işareti kalkanlar toplu çıkar, yeniler eklenir. Hızlı girişte `--2:4-8` seçimden çıkarır, `tümü`/`*`/`hepsi` 114 sureyi seçer, `?` ve alandaki yardım düğmesi sözdizimi yardımını açar; Sureler başlığında "Tümünü seç (114 sure)".
- 24: Ayet düğümünde iki ve daha fazla tefsir başına yok sayma satırı "Bu ayeti listeleme" başlığı altında açılır kapanır bölümde toplanıyor. Compose'da iç içe açılır menü olmadığından gerçek alt menü yerine yerinde açılan bölüm kullanıldı.
- 27: Daha yeni sürümün yazdığı defter açılışta hemen bildiriliyor. Kapanışta defter kaydı başarısızsa çıkış durur, "Son değişiklikler kaydedilemedi" sorusu gelir (vazgeç ya da yine de çık). Salt okunur defterin düzeni kapanışta yazılmaya çalışılmaz.
- 33: `<h1>`-`<h6>` ayrı boyda; `<pre>` girinti ve satır sonlarını koruyup eş aralıklı; `<code>`, `<kbd>`, `<samp>`, `<tt>` eş aralıklı; `<s>`, `<strike>`, `<del>` ve `line-through` üstü çizili; `<mark>` vurgu zemini; `text-align` ve `align` (sağdan sola blokta mantıksal) hiza. Boş okuma panelinde (mobil ve masaüstü) defter kapağı, masaüstünde "İlk ayetten başla" düğmesi. `<center>` öğesi HTML temizliğinde açıldığı için yalnız `align`/`text-align` hizası işler.
- 51: Defter son üretilen biçimi `last_format` olarak hatırlıyor (hiç üretilmemişse yazılmıyor, ayardaki varsayılan biçimler seçiliyor; Python yoksa `epub` sayar). İndirme sürerken düğme "İndirme bitince dışa aktar" olur, istek sıraya alınır, indirme bitince olağan akışla (üzerine yazma ve eksik sorusu dahil) üretilir. CSS süzgecine güvenli kutu stilleri (`border-radius`, `box-shadow`, `border-*`, `font-*`, `text-*` alt özellikleri, taşma, sütun, sayfa kırılması) eklendi; konum ve katman özellikleri yine düşüyor.
- 69: Erişilemeyen yerel kaynaklar masaüstü ve Android açılışında bir kez pencereyle bildiriliyor; komut satırında kataloğu yükleyen her komut standart hataya `UYARI:` yazıyor.
- 70: Üst seviye `--cli` kabul ediliyor; yalnız `pin` `pin list` demek; `pin remove` bilinmeyen ya da sabit olmayan, `project remove-tafsirs` bilinmeyen ya da defterde olmayan kimlikte 1 ile duruyor; `new` gruplama verilmezse ayardaki varsayılanı kullanıyor; `cache --info` ve `--clear` işini yapıp çıkıyor.
- 71: Flatpak kum havuzunda `/tmp` ve `/var/tmp` altına defter oluşturma reddediliyor; Ctrl+C 130 ile çıkıyor; borulanan çıktıyı okuyan taraf kapanınca (`manual | head`) komut 0 ile çıkıyor.
- 72: `kilavuz.md` 128 satırdan 281 satıra çıktı: klasörler ve ortam değişkenleri (`TEFSIR_DEFTERI_KOK`, `TEFSIR_DEFTERI_VERI`, XDG), kabukta tırnaklama ve Windows kullanımı, `tefsir-kunye.json` şeması, indirme çıktısı, bütün `--json` alanları, ajan iş akışı ve çıkış kodları.

## Testler

Yeni test dosyaları: `shared/.../sonrotus/SonRotusTest.kt`, `shared/.../kaynakdosyalari/DizeKaynaklariTest.kt`, `cli/.../SonRotusCliTest.kt`, `desktopApp/.../SonRotusMasaustuTest.kt`. Ek olarak YonlendirmeTaramasiTest (iki bulgu), OnemliAyarTest (dil göçü), MasaustuPdfUreticiTest (Türkçe yer imi), MasaustuKlasorTest güncellendi. Sure adı ve `last_format` beklentileri değişen davranışa göre düzeltildi.

Sonuçlar (Linux, Gradle 9.9.3, OpenJDK 21):

- `:shared:masaustuTest` 521 test, `:shared:testAndroidHostTest` 409 test, `:desktopApp:jvmTest` 30 test, `:cli:test` 49 test; hiçbiri başarısız ya da atlanmış değil.
- `:desktopApp:compileKotlinJvm`, `:cli:installDist`, `:desktopApp:createDistributable` ve `:androidApp:assembleRelease` başarılı. APK için `apksigner verify` sıfır kodla döndü (tek imzalayıcı, v2), `zipalign -c -P 16 4` geçti. APK SHA-256 `23e19d8b829262df0cc9ee0d19a83a862871b69ae79762275a8ac3e93ce8e9d5`.
- Linux paket görüntüsünde `lib/runtime/bin/java` var; `tefsir-defteri-cli surahs` paketteki Java ile çalıştı.

Bu ortamda denenemeyenler: Türkçe Windows'ta MSI/EXE üretimi ve paketteki `.bat`, Windows F11 çerçevesiz tam ekran, okuma panelindeki sağ tık menüsü ile 1280x720 Görünüm menüsünün gerçek pencerede görünümü. Bunlar Windows doğrulamasında yeniden bakılmalı.
