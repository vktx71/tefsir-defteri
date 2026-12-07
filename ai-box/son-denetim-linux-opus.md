# Yayın Öncesi Son Denetim: Linux masaüstü, Kotlin CLI ve ortak çekirdek

Denetlenen kayıt: `gelistirme` dalı, `4c77a6c`. Tarih: 7 Aralık 2026.
Denetçi: Claude Opus 5.5. Kaynak kodda hiçbir değişiklik yapılmadı.

## Ne yapıldı

- Birim testleri sıfırdan (`--rerun-tasks`) koşturuldu:
  - `:shared:masaustuTest`: 521 test, 0 hata
  - `:desktopApp:jvmTest`: 30 test, 0 hata
  - `:cli:test`: 49 test, 0 hata
  - `:shared:testAndroidHostTest`: 409 test, 0 hata
  - Derleme başarılı. Uyarılar yalnızca kullanımdan kalkmış API ve gereksiz dönüşüm türünden (76 uyarı, hiçbiri hata değil).
- `:cli:installDist` ile kurulan CLI, geçici bir kökte (`TEFSIR_DEFTERI_KOK`) gerçek ağ indirmeleriyle çalıştırıldı: `sources`, `tafsirs`, `new`, `project add-tafsirs/remove-tafsirs/add-ayahs/info/download/delete`, `kaynak ekle/listele`, `crossref` (listeleme, `--apply`, `--ignore-redirect-only`, `--include-ignored`), `export` (EPUB, HTML, PDF `--pdf-theme both`), `cache` (`--info`, `--hiza-denetle`, `--temizle-hatali`, `--surahs`, `--clear`, hatalı girdi).
- Aynı ayetler Python sürümüyle (`venv/bin/tefsir-defteri`) indirilerek karşılaştırıldı.
- `:desktopApp:createReleaseDistributable` çıktısı Xvfb sanal ekranında açılıp Java Robot ile klavye ve fareyle kullanıldı: başlangıç argümanıyla defter açma, otomatik eksik indirme, ağaç (ayete ve tefsire göre), ağaçta arama, iki panel, Arapça RTL ve çeviriyazı, Ctrl+F, sağ tık menüsü, F11 tam ekran okuma modu ve Esc, Görünüm menüsünden koyu ve açık tema, Ayarlar, defter klasörü taşıma (başarısız ve başarılı senaryo), Ctrl+Q ile çıkış.
- Python ayar göçü, sahte ev dizininde hazırlanmış `settings.json` ve `recent_projects.json` ile denendi.
- Flatpak manifesti, başlatıcı, `.desktop`, `metainfo` ve MIME dosyaları incelendi. Bu makinede `flatpak`, `flatpak-builder`, `appstreamcli` ve `desktop-file-validate` yok; Flatpak paketi derlenemedi, yalnız `kur.sh` duman testindeki denetimler (ana sınıf jar'da, `jdk.localedata` çalışma ortamında) elle doğrulandı ve geçti.

---

## Kritik

### K1. Tefsir Sitesi (kaynak 001) sayfalarının çoğu indirilemiyor

`kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/kaynak/TefsirIndirici.kt:304`, `:334`, `:347`

Tefsir Sitesi'nin ayet sayfalarının büyük çoğunluğunda, tefsirin kendisiyle ilgisi olmayan 1x1 piksellik bir iframe var (`<iframe name="Bislam" src="../../../../../../Bislam.htm" width="1" height="1">`). Kotlin indirici sayfada herhangi bir iframe görünce (`cerceveVarMi`, satır 334) sayfayı "çerçeveli sarmalayıcı" sayıyor ve `SolTefsir` adlı çerçeveyi arıyor (satır 347). Bulamayınca `null` dönüyor ve ayet "içerik ayıklanamadı" hatasıyla düşüyor. Oysa tefsir metni sayfanın kendisinde duruyor.

Python sürümü (`src/core/downloader.py:416-464`, `_extract_iframe_content`) adı verilen iframe yoksa özgün sayfayı döndürüyor; aynı sayfaları sorunsuz indiriyor.

Gerçek çalıştırma kanıtı:
- Kotlin CLI: `new --ayahs "36:1-2;1:1" --tafsirs 001-012,001-002` → 6 ögenin 6'sı "içerik ayıklanamadı". Bakara 254-256 da aynı.
- Python CLI: aynı Bakara 255 / 001-002 → "indi".
- `curl` ile denenen 1:1, 2:1, 2:2, 2:100, 2:255, 2:286, 36:1, 67:1 sayfalarının hepsinde `Bislam` iframe'i var; yalnızca İhlâs 2-4 ve Nâs 1 gibi birkaç sayfada yok, o yüzden yalnız onlar iniyor.

Etki: Uygulamanın en çok kullanılan Türkçe kaynağının (13 tefsir, Elmalılı dahil) neredeyse tamamı Linux, Windows, Android ve CLI'da kullanılamaz durumda. Masaüstü uygulamasında da aynı: ağaçta "İndirme hatası", panelde "Sayfadan tefsir metni çıkarılamadı".

Testler bu durumu yakalamıyor: `TefsirIndiriciTest.kt:68` yalnızca `Ust` ve `SolTefsir` iframe'li sahte sayfayı, `:73` ise hiç iframe'i olmayan sayfayı sınıyor; "ilgisiz küçük iframe + doğrudan metin" durumu yok.

Öneri: Yalnızca adı verilen iframe (`iframe_name`) varsa çerçeve yoluna girilsin; yoksa çerçevesiz sayfa kuralı (`cercevesizSayfaAyetinMi`, başlıkta ayet/sure denetimi) uygulansın. Bakara 255 sayfasının başlığı `255 / 002 - Bakara Sûresi` olduğu için bu denetimden geçer. Gerçek sayfayı (Bislam iframe'li) içeren bir regresyon testi eklensin.

---

## Önemli

### Ö1. islamilimleri.com (kaynak 002) hiçbir ayette çalışmıyor (Python'da da aynı)

`kmp/shared/src/commonMain/composeResources/files/katalog/kaynaklar.json:20-43`

Sitenin `SolTefsir` çerçevesi artık başka bir alan adını gösteriyor: `src="http://www.tefsirsitesi.com/Veri/Tefsir/T002/Turkce/002/255.htm"`. İndirici güvenlik gereği iframe'i yalnızca kaynağın kendi alan adından çekiyor (`AgKorumasi.izinliAdlar`), bu yüzden 13 tefsirin hepsi "içerik ayıklanamadı" veriyor. Python sürümü de aynı hatayı veriyor ("Sayfa indirildi ama tefsir içeriği ayıklanamadı"); bu bir göç hatası değil, sitenin değişmesi. Ancak yayında katalogda 13 tefsir çalışmaz halde görünecek.

Öneri: Kaynak 002 için `tefsirsitesi.com` izinli ikinci alan adı olarak tanımlansın ya da kaynak kapatılsın. K1 düzeltilmeden bu kaynağın iframe hedefi (Tefsir Sitesi sayfası) de Bislam yüzünden düşer; ikisi birlikte ele alınmalı.

### Ö2. Klasör taşıma, hedefin üst klasörü yazılamıyorsa başarısız oluyor

`kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/uygulama/DefterTasiyici.kt:115`, `:227-240`

Hazırlık klasörü hedefin içine değil, üst klasörüne kuruluyor: `(hedef.parent ?: hedef) / ".tefsir-defteri-tasima"`. Kopyalar oradan `atomicMove` ile hedefe taşınıyor.

Gerçek çalıştırma: Ayarlar > Defter klasörü yolu `/tmp/sd-cli/kilitli/hedef` (hedef yazılabilir, üst klasör `chmod 555`) > Taşı. Sonuç: "Taşınamadı: Kopyalanamadı: failed to create directory: /tmp/sd-cli/kilitli/.tefsir-defteri-tasima. Defterler eski yerinde duruyor." Veriler korunuyor, ama geçerli bir hedef reddediliyor.

Gerçek hayatta bunun yaşanacağı yerler:
- Flatpak'ta kullanıcının doğrudan "Belgeler" klasörünü seçmesi: `--filesystem=xdg-documents` yalnız Belgeler'i açar, üstü olan ev dizini kum havuzunda yazılamaz.
- USB bellek ya da ikinci disk bağlama noktasının kendisini seçmek (`/run/media/kullanici/USB`; üst klasör root'a ait). Üst klasör yazılabilir olsa bile hazırlık klasörü başka dosya sisteminde kalacağı için `atomicMove` (rename) bağlama noktası sınırını geçemez.

Öneri: Hazırlık klasörü hedefin içinde (`hedef/.tefsir-defteri-tasima`) kurulsun; böylece hem yazma izni hem de aynı dosya sistemi garanti olur. Yerleştirme ve temizlik buna göre uyarlanır.

### Ö3. Taşıma hata iletisi görünür alanın dışında çıkıyor ve İngilizce parça içeriyor

`kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/giris/AyarlarSekmesi.kt:568`

Ö2'deki denemede hata iletisi "Depolama" başlığının altına eklendi; kullanıcı "Yazılan yolu uygula" düğmesinin yanındayken ileti ekranın üst kısmında, kaydırma alanının dışında kaldı. Ekranda hiçbir değişiklik görünmedi; ileti ancak yukarı kaydırınca bulundu. Büyüteçle çalışan kullanıcı için taşımanın başarısız olduğu anlaşılmıyor. İletinin ortasında Java'nın İngilizce metni de var ("failed to create directory").

Öneri: Sonuç iletisi tetikleyen düğmenin yanında ya da bir iletişim kutusunda gösterilsin; ham istisna metni yerine yerelleştirilmiş neden yazılsın.

---

## Orta

### O1. PDF'te Arapça metin aranamıyor ve kopyalanamıyor

`kmp/shared/src/masaustuMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/MasaustuPdfUretici.kt:91-92`

`pdftotext` ile çıkarılan Arapça metin Unicode sunum biçimlerinden (U+FB50-U+FEFF) oluşuyor: bir sayfada 166 sunum biçimi karakterine karşılık yalnız 6 temel Arapça harf. PDF okuyucusunda "الله" araması eşleşmez, kopyalanan metin başka yerde bozuk görünür, ekran okuyucu yanlış okur. Görsel çıktı (açık ve koyu) doğru ve sağdan sola dizilim düzgün. Python sürümünün PDF'iyle karşılaştırılmadı.

Öneri: openhtmltopdf'in ActualText ya da ToUnicode desteği araştırılsın; yoksa en azından bilinen sınırlama olarak belgelensin.

### O2. Flatpak başlatıcısı Belgeler klasörünü bulamazsa Türkçe sistemde yanlış klasöre düşüyor

`kmp/packaging/flatpak/tefsir-defteri-kmp.sh:18-21`, `kmp/shared/src/masaustuMain/kotlin/com/vktx71/tefsirdefteri/uygulama/MasaustuPlatformHizmetleri.kt:57-58`

`xdg-user-dir` boş dönerse `$HOME/Documents` kullanılıyor. Türkçe sistemlerde klasör `~/Belgeler` olduğu için bu yol kum havuzunda izinli değil. Kotlin tarafı `TEFSIR_DEFTERI_VERI` değerini yazılabilirlik denetimi yapmadan alıyor (satır 57-58); öteki yollarda olan "yazılamazsa eski klasöre düş" güvencesi burada yok. Ayrıca bu değişken yalnız defter kökünü değil `veri` klasörünü de değiştiriyor (`k.copy(veri = v, defter = v)`); böylece `hata-gunlugu.txt` ve `yerel-kaynaklar` (ZIP'ten açılan depolar) kullanıcının görünür Belgeler/Tefsir Defteri klasörüne düşüyor. Kod yorumu (satır 46-47) "yalnız defter kökünü değiştirir" diyor.

Öneri: Başlatıcıda `Documents` yerine Kotlin'deki gibi `Belgeler`/`Documents` sırasıyla var olan klasör aransın; Kotlin tarafında `TEFSIR_DEFTERI_VERI` yalnız `defter` alanını değiştirsin ve yazılabilirlik denetiminden geçsin.

### O3. Flatpak izinleri, Ayarlar'daki klasör seçiciyle uyumsuz

`kmp/packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.yml:30-33`

Swing klasör seçicisi portal kullanmadığı için kullanıcı yalnız kum havuzunun gördüğü yerleri seçebilir. İndirilenler ve Resimler salt okunur, ev dizininin geri kalanı görünmez. Defter ya da önbellek klasörü olarak bunlardan biri seçilirse taşıma "Kopyalanamadı" hatasıyla biter. Ayarlar'da Flatpak'ta yalnız Belgeler altının seçilebileceğine dair bir açıklama yok.

Öneri: Flatpak'ta (`/.flatpak-info` varsa) klasör seçimi Belgeler altıyla sınırlandırılsın ya da açıklama eklensin.

### O4. Ağaçtan açılan ayet, eksikse indirme özetinin üzerine yazıyor

Gözlem (masaüstü, gerçek çalıştırma). Önbellek boşken defter açıldı; 35 ögelik otomatik indirme sürerken bir ağaç ögesine tıklandı. Toplu indirme bittiğinde şerit "1 bölümde hata oluştu" dedi, "Ayrıntılar"da yalnız tek öge vardı (Celaleyn Tefsiri, Bakara 254). Oysa aynı indirmede en az 10 öge (kaynak 001'in Bakara ayetleri ve kaynak 002'nin hepsi) hata almıştı; ağaçtaki hata simgeleri de bunu gösteriyordu. Tek ögelik indirmenin sonucu, toplu indirmenin özetinin yerine geçmiş görünüyor. Kod düzeyinde nedeni ayrıca doğrulanmadı.

### O5. Görünüm menüsünde iki öge kırpılıyor

`kmp/desktopApp/src/main/kotlin/com/vktx71/tefsirdefteri/masaustu/MenuCubugu.kt:247`

Menü satırlarının yüksekliği 32 dp'ye sabitlenmiş (`KOMPAKT_SATIR`). Türkçede "Okuma panelini kapat" ve "Ağacı göster ya da gizle" iki satıra kırılıyor ve ikinci satırın alt yarısı kesiliyor ("kapat", "gizle" yarım okunuyor). Hem koyu hem açık temada görüldü. Yazı büyütüldüğünde daha da kötüleşir.

Öneri: Satır yüksekliği en az 32 dp olsun ama içeriğe göre büyüyebilsin (`heightIn(min = 32.dp)`), ya da kısayol etiketi için yer ayrılıp metin tek satıra sığdırılsın.

---

## Küçük

### Ç1. Metainfo sürümü uygulamayla uyuşmuyor

`kmp/packaging/flatpak/io.github.vktx71.TefsirDefteri.Kmp.metainfo.xml:47` sürüm `0.1.0` (3 Aralık 2026), `kmp/gradle.properties:9` ise `0.17.1`. Yazılım merkezleri yanlış sürüm gösterir. `.desktop` dosyasında kategoriler `Education;Literature;`, metainfo'da `Office`, `Education`; ikisinin aynı olması iyi olur.

### Ç2. Flatpak'ta Python ayar göçü hiç çalışmaz

`kmp/shared/src/masaustuMain/kotlin/com/vktx71/tefsirdefteri/uygulama/MasaustuPlatformHizmetleri.kt:189-191`. Kum havuzunda `XDG_CONFIG_HOME` uygulamanın kendi klasörüdür; Python sürümünün `~/.config/tefsir-defteri` ayarları görünmez. Flatpak sürümünde göç beklenmiyorsa sürüm notunda belirtilsin. (Masaüstünde ve CLI'da göç sahte ev dizininde denendi; tema, dil, PDF teması, sabit tefsirler, yönlendirme kelimeleri, pencere konumu, defter klasörü ve var olan son projeler doğru alındı, olmayan proje atlandı.)

### Ç3. Flatpak manifestindeki ekran okuyucu izni işe yaramıyor

`io.github.vktx71.TefsirDefteri.Kmp.yml:35`. Compose Desktop'ın Linux'ta AT-SPI köprüsü yok; jlink ile küçültülmüş Java'da `java-atk-wrapper` da yok. İzin zararsız ama yorumdaki "Ekran okuyucu" beklentisi karşılanmıyor.

### Ç4. `JAVA_TOOL_OPTIONS` her çalıştırmada stderr'e satır basar

`io.github.vktx71.TefsirDefteri.Kmp.yml:37`. JVM, `JAVA_TOOL_OPTIONS` tanımlıysa her açılışta "Picked up JAVA_TOOL_OPTIONS: ..." yazar. Flatpak içinden CLI kullanan ajan ya da betikler stderr'de bu satırı görür. `-Djava.util.prefs.userRoot` jpackage başlatıcısının `java-options` ayarına taşınabilir.

### Ç5. Flatpak manifesti derleme çıktısını yerel klasörden alıyor

`io.github.vktx71.TefsirDefteri.Kmp.yml:53`. Taslak olduğu belirtilmiş; Flathub'a gönderimde kaynaktan derleme gerekecek. Yayın listesine eklenmesi için not.

### Ç6. `recent` tarihi UTC, yerel tarih değil

`kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Komutlar.kt:330`. `guncellenme.take(10)` UTC zaman damgasının ilk 10 karakterini alıyor. Türkiye saatiyle 00:55'te oluşturulan defter bir önceki günün tarihiyle (`2026-12-06`) listelendi.

### Ç7. `kaynak ekle` yardım metni davranışla uyuşmuyor

`kmp/cli/src/main/kotlin/com/vktx71/tefsirdefteri/cli/Tanimlar.kt:46` "uygulamanın klasörüne kopyalanır" diyor; klasör verildiğinde çıktı "konum: /tmp/sd-cli/depo (yerinde bağlandı)" oluyor. Kopyalama yalnız ZIP için geçerli.

### Ç8. Salt okuma komutları Belgeler'de klasör açıyor

`MasaustuPlatformHizmetleri.kt:144-150` (`yazilabilirMi` içinde `mkdirs`). Boş bir ev dizininde yalnız `recent` çalıştırmak `Belgeler/Tefsir Defteri` ve `Belgeler/Tefsir Defteri Kaynaklar` klasörlerini oluşturdu.

### Ç9. Çeviriyazıda uzun ünlü ve hançeri elif

`kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/disaaktarma/ArapcaCeviriYazi.kt:12-27`. "اَلْحَمْدُ لِلّٰهِ" → "aalḥamdu lillhi", "مِّن" → "mmin", "العالمين" → "alʿaalamiyna". Hançeri elif (U+0670) atlanıyor, uzun ünlüler "aa/iy/uw" çıkıyor, kelime başı şedde harfi ikiliyor. Python sürümü birebir aynı çıktıyı veriyor (`src/utils/arabic_transliterator.py`); göç hatası değil, ortak bir kalite konusu.

### Ç10. Ctrl+F Arapçada elif-hemze biçimlerini eşlemiyor

`kmp/shared/src/commonMain/kotlin/com/vktx71/tefsirdefteri/ui/defter/MetinArama.kt:13-27`. Hareke yok sayılıyor, ancak أ إ آ ا ve ى/ي ile ة/ه eşlenmiyor; "احمد" araması "أحمد"yi bulmaz.

### Ç11. Hiza denetimi çıktısında anlaşılmaz sayı

`cache --hiza-denetle` her satırda `[1/7] 14 2:254` yazıyor; "14" quran.com kaynak numarası gibi görünüyor ama açıklaması yok. Tefsir adı yazılması daha anlaşılır olur.

### Ç12. Escape ile kapatılan menünün başlığı vurgulu kalıyor

Görünüm menüsü açılıp Esc ile kapatıldıktan sonra Ayarlar'a geçildiğinde "Görünüm" başlığı vurgulu (seçili zeminli) kaldı. Yalnız görsel.

---

## Sorunsuz bulunanlar

- Tüm birim testleri geçti (1009 test).
- CLI: sürüm, kaynak ve tefsir listeleri, defter oluşturma, tefsir ve ayet ekleme/çıkarma, `--json` çıktıları, onaylı silme (boş girdide iptal, `e` ile silme), hatalı girdiye 1 ve indirme hatasında 2 çıkış kodu.
- Yönlendirme: yerel depoda "bkz: 5" tam yönlendirme olarak (`redirect_only: true`) bulundu, `--apply` hedef ayeti yalnız atıf veren tefsirde ekledi, `--ignore-redirect-only` kaynak ayeti yalnız o tefsir için listeleme dışı bıraktı.
- HTML dışa aktarmada `<script>`, `onerror`, `javascript:` bağlantısı ve `background:url(...)` temizlendi; izinli etiketler kaldı.
- EPUB: `mimetype` ilk dosya ve sıkıştırmasız, `nav.xhtml`, `toc.ncx`, `content.opf`, Amiri yazı tipi gömülü.
- PDF: açık ve koyu tema ayrı dosyalara yazıldı (`-koyu` eki), 103 sayfalık çıktıda yer imleri var, Arapça sağdan sola ve harekeli doğru çiziliyor, indirilemeyen bölümler için uyarı metni basılıyor.
- Önbellek araçları: `--clear` yalnız `sources` altındaki bilinen uzantılı dosyaları sildi, aynı klasördeki kullanıcı dosyasına dokunmadı.
- Masaüstü: iki panel, panel başına sekme, Arapça RTL ve Latin metin içinde Arapça ibareye eklenen çeviriyazı, Ctrl+F (5 eşleşme, vurgulu), Esc ile arama kapanışı, sağ tık menüsünde "Kopyala / Tümünü seç / Tümünü kopyala", F11 okuma modunda menü ve ağaç gizlenip paneller tüm ekrana yayılıyor, Esc ile eski yerleşime dönüş, koyu ve açık temada menü çubuğu ve açılır menüler temaya uyuyor, başarılı defter klasörü taşıma (dosyalar yeni yerde, eski klasör silindi, ayar kaydedildi, CLI yeni yeri gördü), Ctrl+Q ile temiz çıkış.
- Panoya kopyalama sanal ekranda doğrulanamadı (pano aracı sanal ekrana bağlı değil); el ile denenmesi önerilir.
- Windows'a özgü F11 çerçevesiz tam ekran kodu (`PencereGorunumu.kt:77-132`) bu makinede çalışmadığı için yalnız okundu; Linux'ta etkisiz kalıyor, pencere zemini tema rengine boyanıyor.

## Yayın kararı için özet

K1 düzeltilmeden yayın önerilmez: Türkçe kullanıcıların ana kaynağı fiilen çalışmıyor. Ö1 (kaynak 002) ve Ö2 (Flatpak'ta Belgeler ya da USB bellek seçimi) de yayından önce ele alınmalı. Ötekiler sonraki sürüme kalabilir.
