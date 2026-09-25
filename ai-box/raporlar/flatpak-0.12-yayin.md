# Flatpak deposunun 0.12.0 ile guncellenmesi

Tarih: 25 Eylul 2026

## Durum

Flatpak deposu 0.8.2 surumunde kalmisti. GitHub'daki son surum v0.12.0
(22 Eylul 2026) idi ve o surumde yalnizca Windows kurulum dosyasi
yayinlanmisti.

## Neden Flatpak yayini olmadi

Kok neden tek bir satirdi ve 0.10.0'dan beri her yayini dusuruyordu.

Flatpak manifesti `packaging/flatpak/io.github.vktx71.TefsirDefteri.yml`
icinde kaynak agaci kopyalanirken bir atlama listesi var. Bu listede
`docs` girdisi Flatpak paketinin ilk yazildigi gunden beri duruyordu,
yani `docs/` dizini derleme agacina hic kopyalanmiyordu.

0.10.0 surumunde komut satiri kilavuzu eklendi: `src/cli.py` icindeki
`manual_path = get_resource_path("docs/cli-manual.md")` satiri bu
dosyayi calisma aninda okuyor. Bunun icin manifestin derleme
komutlarina `docs` da eklendi:

    cp -r src config resources docs ${FLATPAK_DEST}/share/tefsir-defteri/

Boylece manifest, atlama listesi yuzunden var olmayan bir dizini
kopyalamaya calisir hale geldi. Derleme her koside ayni yerde durdu:

    cp: cannot stat 'docs': No such file or directory
    Error: module tefsir-defteri: Child process exited with code 1

Bu hata Actions kosularinda dogrulandi: v0.10.1 (33958338435),
v0.11.0 (35789772182) ve v0.12.0 (35789772455) kosularinin ucunde de
duser adim "Depoyu uret" ve hata satiri aynidir. Testler ve surum
denetimi yapan `dogrula` isi her seferinde basariyla gecmisti; sorun
yalnizca paketleme adimindaydi.

Yanilticis bir ayrinti: kosu gunluklerinde `FLATPAK_GPG_ANAHTARI sirri
tanimli degil` ve `Sirdaki anahtar beklenen ... degil` satirlari
goruluyor. Bunlar gercek hata degil, adimin kendi betik metninin
gunluge basilmis halidir. Imza anahtari ve dagitim anahtari sirlari
sorunsuzdu; imza adimi her kosuda basariyla gecti.

## Yapilanlar

Iki dosya degistirildi.

Birincisi manifest. Atlama listesinden `docs` cikarildi ve neden
cikarilmamasi gerektigi dosyaya yorum olarak yazildi, ayni hata tekrar
edilmesin diye.

Ikincisi yayin akisi `.github/workflows/flatpak-yayin.yml`. Buradaki
sorun sudur: v0.12.0 etiketi bozuk manifeste isaret ediyor ve etiket
degismezdir. Etiketi kaydirmak gecmisi yeniden yazmak olurdu, yeni
etiket atmak ise surum numarasini gereksiz yere yukseltirdi. Akisin
elle tetikleme yolu ise yalnizca etiket kabul ediyordu, cunku etiket
adi ile koddaki surumun birebir esit olmasi sart kosuluyordu.

Akis, etiketten sonra paketlemede cikan bir hatanin dal uzerinden
giderilebilmesi icin su hale getirildi:

- Elle tetiklemede `etiket` girdisi artik zorunlu degil; etiket ya da
  dal adi verilebilir, bos birakilirsa akisin baslatildigi dal derlenir.
- Surum denetimi yalnizca `v` ile baslayan etiketlerde birebir esitlik
  arar. Dal derlemesinde yayinin surumu `src/__init__.py` icindeki
  `__version__` degerinden okunur.
- Derlenecek ref ile yayinin surum etiketi birbirinden ayrildi.
  `dogrula` isi artik `ref` ciktisini da veriyor; `yayinla` isi bu ref'i
  checkout ediyor, yayin etiketi olarak ise koddan gelen surumu
  kullaniyor.

Boylece yeni etiket atmadan, zorla push yapmadan ve gecmisi yeniden
yazmadan main dalindan 0.12.0 yayinlanabiliyor.

## Sonuc

(Yayin kosusunun sonucu asagiya eklenecek.)
