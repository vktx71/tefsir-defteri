# Düzeltme raporu: eksik-listesi-carbon.md, Bölüm 4–6 Önemli maddeler

5 Aralık 2026 · Taban commit `7e9ad4c`, dal `gelistirme` · Commit atılmadı.

Kapsam: Bölüm 4'te 10 (43–50, 52, 53), Bölüm 5'te 5 (54–58), Bölüm 6'da 6 (63–68) Önemli madde. Küçük maddeler (51, 69–72) kapsam dışında.

Yeni arayüz metinleri Türkçe, İngilizce ve Arapça olarak `composeResources/values{,-en,-ar}/strings_onemli46.xml` dosyasında. Değişen eski metinler kendi dosyalarında (`strings_defter.xml`: tam yönlendirme açıklaması ve sonucu).

Yeni testler: `masaustuTest/.../disaaktarma/Onemli46DisaAktarmaTest.kt`, `masaustuTest/.../uygulama/Onemli46UygulamaTest.kt`, `commonTest/.../disaaktarma/Onemli46OrtakTest.kt`, `commonTest/.../yonlendirme/Onemli46YonlendirmeTest.kt`, `commonTest/.../cekirdek/Onemli46CekirdekTest.kt`, `cli/src/test/.../Onemli46CliTest.kt`. Değişen davranışa göre güncellenen eski testler: `UreticiTest`, `MasaustuPdfUreticiTest`, `KapakTest`, `YenidenIndirmeTest`, `CalistirmaTest`.

## Bölüm 4

## Madde 43: Tekrar eden tefsir metnini birleştirme seçeneği
`DisaAktarmaIstegi.tekrarlariBirlestir` eklendi ve `IcerikDuzenleyici.duzenle` çağrısına geçiyor. Dışa Aktar sekmesinde onay kutusu var (varsayılan açık, Python ipucu metniyle). CLI'da `export --birlestirme` ve eşi `--no-merge` var.

## Madde 44: EPUB sağdan sola sayfa yönü ve dtb:depth
Sağdan sola belge dilinde `<spine toc="ncx" page-progression-direction="rtl">` yazılıyor. `toc.ncx` içinde bölüm varsa `dtb:depth` değeri 1, yoksa 0.

## Madde 45: PDF yer imleri
Masaüstünde kapak başlığı (`div.cover-page > h1`) ilk yer imi oldu; kapak sayfasına `id="kapak"`, içindekilere `id="icindekiler"` çapası verildi. Android için yeni `disaaktarma/PdfYerImleri.kt` yazıldı. WebView yazdırması yer imi üretmez ama kimliği olan öğeler için katalogda adlandırılmış hedef (`/Dests`) yazar. Bu sınıf PDF'e artımlı güncellemeyle `/Outlines` ekler ve her yer imini bu hedeflere bağlar. Özgün baytlara dokunulmaz. Beklenmeyen yapıda (xref akışı, şifreleme, hedef yok) PDF olduğu gibi kalır. `AndroidPdfUretici` yayımlamadan önce bunu çağırır; yer imleri `PdfHtmlUretici.yerImleri` ile verilir. Not: Skia benzeri bir PDF ile birim testi var, gerçek cihazda üretilen PDF'te denenmedi.

## Madde 46: Arapça şekillendirme (kısmen; gerekçe aşağıda)
Masaüstü otomatik kapak artık `createGlyphVector` yerine `TextLayout` ile ölçülüp çiziliyor. JDK bunu HarfBuzz ile yapıyor; çift yönlü sıralama ve OpenType GSUB/GPOS uygulanıyor, Arapça defter adları bitişik ve harekeleri yerinde çıkıyor.
Masaüstü PDF gövdesi değişmedi, bu bir platform kısıtı. OpenHTMLToPDF'in OpenType şekillendirmesi yok; ICU ile Sunum Biçimleri-B'ye çeviriyor. Amiri'nin GPOS hareke konumları ve kopyalamadaki mantıksal sıra için tam bir şekillendirme motoru gerekir (Python'daki WeasyPrint, Pango ve HarfBuzz gibi). JVM'de bunu yerel kitaplık eklemeden sağlayan bir HTML'den PDF'e motor yok; ancak PDF motorunun değiştirilmesiyle çözülebilir. Android PDF'i Chromium ile basıldığı için bu sorun orada yok.

## Madde 47: Koyu PDF'te tek hücre
`PdfHtmlUretici` artık blok listesi üretiyor. Koyu temada Android (Chromium) için her blok (kapak, içindekiler, her bölüm) ayrı tablo satırında. Sayfa sonları hücrenin içinde değil satırlar arasında (`tr.sayfa-sonu { break-after: page }`), thead ve tfoot boşlukları her sayfada tekrarlanıyor. Masaüstü (`koyuSayfaTablosu = false`) hiç tablo kullanmıyor: `@page { margin: 2cm; background-color }` ile bölümler normal akışta (Python WeasyPrint gibi).

## Madde 48: Otomatik kapak
- Canlı önizleme: Dışa Aktar sekmesinde otomatik kapak seçiliyken basılacak görselin aynısı gösteriliyor (ad ve açıklama değişince yenilenir).
- Ölçek: 72–16 px sınırları Python'un 1696 px şablonu içindi; `KapakDuzeni.boyutSinirlari` şablon genişliğiyle orantılı küçültüyor. 1073 px şablonda sınırlar 46–10 px.
- `auto_cover.png`: dışa aktarmada ve CLI'da (`cover`, `new --cover auto`) defter klasörüne atomik yazılıyor.
- `font.ttf`: defter klasöründe varsa kullanılıyor. Dosya düzenli olmalı (sembolik bağ değil), en çok 32 MB ve TrueType ya da OpenType imzalı.
Kod: yeni `kapak/OtomatikKapak.kt`.

## Madde 49: Adlandırma, üzerine yazma, exports
- Üzerine yazma onayı: Dışa Aktar düğmesi var olan çıktıları (`disaAktarmaHedefleri`) bulursa "Dosya var, üzerine yazılsın mı?" diye soruyor, varsayılan seçenek vazgeçmek.
- `exports` sembolik bağsa ya da defter klasörünün dışını gösteriyorsa yazılmıyor (`DisaAktarmaKlasoruHatasi`); hata metni üç dilde.
- Latin harfe çevrilemeyen adda dosya adı olarak defter klasörünün adı kullanılıyor (`ciktiAdi`).
- `DosyaAdi`: birleşik (NFD) işaretler atılıyor, çeviriyazı harfleri (ḫ ṯ ḏ ǧ š ž ż …) karşılık gelen Latin harfine çevriliyor.

## Madde 50: Kilitli dosya ve atomik taşıma yedeği
Yeni `disaaktarma/CiktiYayimlama.kt`. Hedef kilitliyse taşıma 5 kez 200 ms arayla yeniden deneniyor, olmazsa "X başka bir programda açık. Kapatıp yeniden deneyin." (`CiktiDosyasiKilitliHatasi`, üç dilde) gösteriliyor. `ATOMIC_MOVE` desteklenmiyorsa aynı klasörde düz değiştirmeye düşülüyor. Her yazımdan önce o hedefin bir saatten eski `.yaziliyor` kalıntıları temizleniyor. EPUB, HTML, masaüstü PDF ve Android PDF bu yoldan geçiyor.

## Madde 52: Hızlı Belge açıklaması ve kayıt yeri
Açıklama alanı eklendi; kapakta ve başlık sayfasında görünüyor. Masaüstünde "Kayıt yeri" ve "Gözat…" var: çıktı doğrudan seçilen klasöre yazılıyor, var olan dosyanın üzerine yazılmıyor ("ad-1", "ad-2"…, `cakismayanDosyaAdi`). Klasör açma ve paylaşma izinlerine ekleniyor. İkisi de taslağa kaydediliyor.
Android'de kayıt yeri seçimi yok, platform kısıtı. Kapsamlı depolama (scoped storage) yüzünden uygulama seçilen klasöre doğrudan dosya yolu üzerinden yazamıyor; çıktı uygulama klasörüne yazılıyor ve Paylaş ile istenen yere gönderiliyor.

## Madde 53: Hızlı Belge kütüğü ve duraksama
İndirme aşamasında üç sekmeli kütük (İndirilenler, Kaynakta olmayanlar, Hatalar) canlı doluyor. Önbellekteki "tefsir yok" işaretçileri de sonradan ekleniyor (`IndirmeKutugu.ozettenTamamla`). Tek bir bulunamayan ya da hatalı öğede bile üretim duruyor ve liste gösteriliyor. Seçenekler: hata varsa "Yeniden dene", her durumda "Eksiklerle üret".

## Bölüm 5

## Madde 54: Bağlam ve özel şüphe sebebi
Yönlendirme satırında özel sebep yazıyor ("Şüpheli atıf: sayıdan önce tırnak içinde kitap adı var" gibi). "Bağlamı göster" düğmesi iki yandan 300 karakterlik bağlamı açıyor.

## Madde 55: Masaüstü durum göstergesi
Masaüstü durum çubuğunda her zaman görünen bir düğme var: "Çözülmemiş yönlendirme: n", "(taranıyor)", "(indirme bitince taranacak)". Sıfır da yazılıyor. Tıklanınca Defter görünümü açılıyor. Metin ortak `yonlendirmeDurumMetni` işlevinden geliyor, mobil rozet de aynısını kullanıyor.

## Madde 56: Geniş tarama ve kapsam daralması
Arka plan tetikleri (indirme bitti, kapsam değişti) kullanıcının geniş tarama seçimine uyuyor; geniş tarama sonuçları artık dar taramayla ezilmiyor. Ayet, sure ya da tefsir çıkarılınca artık deftere ait olmayan atıflar listeden hemen düşüyor (`kapsamDaraldi`) ve ekran `kapsamSurumu` değişince taramayı yeniliyor.

## Madde 57: Listelenmeyenler
Defter sekmesinde "Listelenmeyenler (n)" bölümü var: yok sayılan bütün ayetler ve tam sure kayıtları tefsir adlarıyla tek listede. Tümünü seç, Tümünü kaldır ve "Seçilenleri geri al" düğmeleri var. Geri alınan bölümlerin eksikleri arka planda iniyor. Mantık yeni `cekirdek/Listelenmeyenler.kt` dosyasında.

## Madde 58: Tam yönlendirmeleri yok sayma
- Hedef önkoşulu: `tamYonlendirmeleriYokSay(hedefleriEkle = true)`. Hedef ayet görünmüyorsa önce ekleniyor (yalnız atfı veren tefsirde listelenir), sonra kaynak ayet yok sayılıyor, tek adımda. Eklenen hedefler arka planda iniyor. Defter sekmesindeki düğme artık böyle çalışıyor.
- Sihirbaz: "Yalnız başka ayete yönlendiren bölümleri çıkarma" seçeneği. İndirme ve ilk taramadan sonra bir kez kendiliğinden uygulanıyor.
- Dışa Aktar ve Hızlı Belge: aynı seçenek (Hızlı Belge'de varsayılan açık). `DisaAktarmaIstegi.tamYonlendirmeleriAtla` önbelleği tarıyor ve yalnız yönlendirmeden ibaret, hedefi aynı tefsirde çıktıda olan bölümleri atlıyor. Defter dosyası değişmiyor, içerik kaybolmuyor.

## Bölüm 6

## Madde 63: Tümünü yeniden indir
Masaüstünde "Araçlar > Projedeki tüm ayet tefsirlerini yeniden indir…", mobilde Defter sekmesindeki düğme; ikisi de onay soruyor. Eski metin yenisi gelene kadar yerinde kalıyor (Python stash/restore karşılığı). Zorla indirmede kaynak açıkça "yok" derse eski bozuk HTML işaretçiyle değişiyor. Yerel kaynaklar zorla indirmeye sokulmuyor; dosya depodan sayılıyor, yanıltıcı "Kaynakta yok" çıkmıyor.

## Madde 64: cache --hiza-denetle
Yeni `cekirdek/OnbellekAraclari.kt` içinde `hizaDenetle` var. Önbellekteki quran.com (006) kayıtları yeniden sorgulanıyor: farklıysa düzeltiliyor, hizasızsa siliniyor, ağ hatasında eski metin korunuyor. Seçenek: `cache --hiza-denetle [--tafsirs ...]`. Çıktı Python'la aynı biçimde, hata kalırsa çıkış kodu 2.

## Madde 65: cache --temizle-hatali ve 40 KB elemesi
`KaynakIsaretleri.gecersizMi`: Altafsir (005) için 40 KB üstü kayıt okunurken "tefsir yok" sayılıyor. `cache --temizle-hatali` bu kayıtları ve "tefsir yok" sayfalarını kalıcı olarak işaretçiye çeviriyor.

## Madde 66: Defter silme ve yedekten kurtarma
`owned_projects.json` (ayar klasöründe) eklendi; defter oluşturma ve içe aktarma kimliği oraya yazıyor. Silmede işaretçi tek başına güven kökü sayılmıyor, kimlik kayıtta aynı klasörü göstermeli. Kayıtta yoksa klasör adı ve içerik denetimine düşülüyor; yabancı tek dosya bile klasörün silinmesini engelliyor (kök altındaki işaretçili klasörlerde de). Disk okuma hatasında ve geçersiz UTF-8 baytlarda `.bak` yedeğinden açılıyor.

## Madde 67: İptal ve sslDogrula
İndirme yöneticisine iptal olayı (`iptalOlayi`) eklendi. İndirme ekranı iptal edilince süren öğenin işi de hemen kesiliyor: sayfalı kaynağın alt sayfa döngüsü, yeniden deneme beklemeleri ve HTTP akışı. Yarım öğe önbelleğe yazılmıyor. `KtorHttpIstemcisi` artık `sslDogrula = false` olan kaynakta sertifika doğrulaması kapalı ayrı bir OkHttp istemcisi kullanıyor; adres ve bağlantı hedefi denetimleri bunda da aynı.

## Madde 68: CLI --json şemaları ve recent
- `kaynak listele --json`: kimlik anahtarlı sözlük, `base_path`, `enabled`, `error` ve `tefsirs` alanlarıyla.
- `sources --json`: katalogdaki bütün alanlar, ayrıca `id`, `source_type`, `cross_ref_keyword`, `url_pattern`, `request_delay` (eski `type` korundu).
- `tafsirs --json`: varsa `note` alanı.
- `crossref --json`: `suspicion_reason` boşken `""`.
- `recent`: kök altındakilerle birlikte dış defterleri de listeliyor; sıra son açılmaya göre, `last_opened` alanı var. `new --path` ile oluşturulan defter dış defterlere ve son açılanlara yazılıyor, `--project <ad>` ile bulunuyor. Boş listedeki metin Python'daki gibi "Son proje kaydı yok."

## Doğrulama
Testler: `:shared:masaustuTest` 508, `:shared:testAndroidHostTest` 398, `:desktopApp:jvmTest` 24, `:cli:test` 41 test; hiçbirinde başarısızlık yok. Android host testlerinde bir koşuda `UygulamaKapsayiciTest.ayarYazimlariSiralidirVeSonuncuKalir` bir kez düştü; iki yeniden koşuda da geçti, zamanlamaya bağlı görünüyor.

Derlemeler: `:desktopApp:compileKotlinJvm`, `:cli:installDist` ve `:androidApp:assembleRelease` hatasız bitti. `apksigner verify --print-certs` sürüm APK'sının imzasını doğruladı (CN=Veysel Karani Tekgoz, SHA-256 219aab3e…d411).
