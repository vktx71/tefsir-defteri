# Tefsir Defteri

Kur'an tefsirlerinden kendi derlemenizi oluşturan uygulama. Ayetleri ve
tefsirleri seçersiniz; uygulama metinleri kaynak sitelerden indirir,
cihazda saklar ve okuma panellerinde gösterir. Tefsirleri yan yana
karşılaştırır, sonra EPUB, PDF ya da HTML olarak dışa aktarırsınız.

Sürüm: 0.17.1. Lisans: GPL-3.0-only.

**Belgeler:** <https://vktx71.github.io/tefsir-defteri/tr/>
(kaynağı [`docs/tr/`](docs/tr/index.html) klasöründedir).

## Platformlar

- Android (telefon ve tablet; tablette iki panel yan yana)
- Windows (MSI ya da EXE)
- Linux (Flatpak, AppImage, deb)
- Komut satırı aracı (masaüstü kurulumuyla gelir)

Kurulum dosyaları [sürüm sayfasındadır](https://github.com/vktx71/tefsir-defteri/releases/latest).
Linux için imzalı Flatpak deposu:

```
flatpak remote-add --if-not-exists tefsir-defteri \
    https://vktx71.github.io/tefsir-defteri-depo/tefsir-defteri.flatpakrepo
flatpak install tefsir-defteri io.github.vktx71.TefsirDefteri
```

Ayrıntı: [İndirme ve kurulum](docs/tr/indir.html).

## Özellikler

On kaynak ve yüz on sekiz tefsir tanımlıdır (Türkçe, Arapça, İngilizce,
Urduca, Bengalce, Rusça, Kürtçe); kaynak kapsamı Ehl-i Sünnet külliyatıdır
(`kaynaklar.md`). Yeni defter sihirbazı, arka planda indirme, birden çok
okuma paneli ve sekme, metin içi arama, yönlendirme taraması ("şu ayete
bakınız" atıfları), açık ve koyu PDF, Hızlı Belge, yerel tefsir arşivi
ekleme ve Türkçe, İngilizce, Arapça arayüz vardır.

Eski Python sürümü artık geliştirilmiyor. Yeni sürüm onun ayarlarını ve
defterlerini ilk açılışta alır: [Python sürümünden geçiş](docs/tr/gecis.html).

## Geliştirme

Kaynak kodu `kmp/` altındadır (Kotlin Multiplatform, Compose Multiplatform).

```
cd kmp
./gradlew :desktopApp:run                 # masaüstü uygulamasını çalıştır
./gradlew :desktopApp:createDistributable # masaüstü paketi
./gradlew :androidApp:assembleRelease     # Android APK
./gradlew :shared:allTests                # testler
```

Belgeler `docs/_kaynak/tr/` altındaki parçalardan üretilir:

```
python3 docs/_araclar/uret.py     # sayfaları üret
python3 docs/_araclar/denetle.py  # iç bağlantıları ve görselleri denetle
```

## Güvenlik ve gizlilik

Uygulama kişisel veri toplamaz; ayrıntı [gizlilik sayfasındadır](docs/tr/gizlilik.html).
Başkasından gelen `.tdp` dosyası güvenilmez veri olarak işlenir. Güvenlik
açığı bildirimi için `SECURITY.md` dosyasına bakın.
