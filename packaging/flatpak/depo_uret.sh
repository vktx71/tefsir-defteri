#!/usr/bin/env bash
#
# Tefsir Defteri - Flatpak deposu uretir.
#
# Paketi derler, GPG ile imzalar ve dagitima hazir bir OSTree deposu
# olusturur. Depo statik dosyalardan olusur; GitHub Pages gibi duz bir
# dosya sunucusundan yayinlanabilir.
#
# Kullanim:
#   ./packaging/flatpak/depo_uret.sh                Depoyu uret
#   ./packaging/flatpak/depo_uret.sh --anahtar KEY  Baska GPG anahtari kullan
#   ./packaging/flatpak/depo_uret.sh --temiz        Uretim dizinlerini sil
#
# Depo, kendine ait bir GPG anahtariyla imzalanir; bu anahtar asagida
# sabittir. Kisisel commit imzalama anahtari BILEREK kullanilmaz:
# imzalayan anahtar degisirse depoyu ekleyen kullanicilarin
# guncellemeleri imza dogrulamasinda kalir.
#
# Anahtar sirasi: --anahtar > TD_IMZA_ANAHTARI > asagidaki sabit.
set -euo pipefail

UYGULAMA_KIMLIGI="io.github.vktx71.TefsirDefteri"
DEPO_ADI="tefsir-defteri"
DEPO_BASLIGI="Tefsir Defteri"
# Paket, kod deposundan ayri bir depoda yayinlanir. Boylece kodu
# klonlayanlar yuz megabaytlik paket verisini indirmek zorunda kalmaz.
YAYIN_ADRESI="https://vktx71.github.io/tefsir-defteri-depo"
# Deponun imza anahtari. Parmak izi gizli bilgi degildir; gizli olan
# yalnizca anahtarin kendisidir. Bu deger degistirilirse eski
# kullanicilar guncelleme alamaz.
VARSAYILAN_ANAHTAR="BB470DC19243F9A163D4AC9696C8ECE6E12D017D"

BURASI="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# TD_MANIFEST: yayinlanacak manifest (CI, KMP surumunu kmp/packaging/flatpak/yayin_hazirla.sh ile uretip verir)
MANIFEST="${TD_MANIFEST:-${BURASI}/${UYGULAMA_KIMLIGI}.yml}"
DEPO_DIZINI="${BURASI}/.depo"
DERLEME_DIZINI="${BURASI}/.derleme"
DURUM_DIZINI="${BURASI}/.durum"
FLATPAKREPO="${BURASI}/.depo-yayin/${DEPO_ADI}.flatpakrepo"

say()  { printf '%s\n' "$*"; }
info() { printf '[bilgi] %s\n' "$*"; }
ok()   { printf '[tamam] %s\n' "$*"; }
err()  { printf '[hata] %s\n' "$*" >&2; }

# ---------------------------------------------------------------------
# Secenekler
# ---------------------------------------------------------------------
ANAHTAR=""
while [ $# -gt 0 ]; do
  case "$1" in
    --temiz)
      rm -rf "${DEPO_DIZINI}" "${DERLEME_DIZINI}" "${DURUM_DIZINI}" \
             "${BURASI}/.depo-yayin"
      ok "Uretim dizinleri silindi."
      exit 0
      ;;
    --anahtar)
      ANAHTAR="${2:-}"
      shift 2
      ;;
    *)
      err "Bilinmeyen secenek: $1"
      exit 1
      ;;
  esac
done

# ---------------------------------------------------------------------
# Denetimler
# ---------------------------------------------------------------------
for arac in flatpak flatpak-builder gpg; do
  command -v "${arac}" >/dev/null 2>&1 || {
    err "Gerekli arac bulunamadi: ${arac}"
    exit 1
  }
done

if [ -z "${ANAHTAR}" ]; then
  ANAHTAR="${TD_IMZA_ANAHTARI:-${VARSAYILAN_ANAHTAR}}"
fi

if ! gpg --list-secret-keys "${ANAHTAR}" >/dev/null 2>&1; then
  err "GPG gizli anahtari bulunamadi: ${ANAHTAR}"
  say ""
  if [ "${ANAHTAR}" = "${VARSAYILAN_ANAHTAR}" ]; then
    say "Bu, deponun kendi imza anahtaridir. Yedekten alip ice aktarin:"
    say "  gpg --import flatpak-imza-gizli.asc"
    say ""
    say "Baska bir anahtarla imzalamayin: imza degisirse depoyu daha once"
    say "ekleyen kullanicilar guncelleme alamaz."
  fi
  exit 1
fi

info "Imza anahtari: ${ANAHTAR}"

# ---------------------------------------------------------------------
# Derleme ve depoya aktarma
# ---------------------------------------------------------------------
# Depo her uretimde sifirdan yazilir. Boyle olmazsa onceki surumlerin
# nesneleri birikir ve yayin dizini surekli buyur; OSTree icerik
# adresli calistigi icin kullanicilar yine yalnizca degisen dosyalari
# indirir, gecmis commit tutmaya gerek yoktur.
info "Onceki depo temizleniyor..."
rm -rf "${DEPO_DIZINI}" "${BURASI}/.depo-yayin"

info "Paket derleniyor ve depoya aktariliyor..."
flatpak-builder \
  --force-clean \
  --state-dir "${DURUM_DIZINI}" \
  --repo "${DEPO_DIZINI}" \
  --gpg-sign "${ANAHTAR}" \
  "${DERLEME_DIZINI}" \
  "${MANIFEST}"

# Hata ayiklama sembolleri dagitilmaz; kullanici indirmese de depoda
# yer kaplarlar. Gerekirse yerel derlemeden elde edilebilirler.
if command -v ostree >/dev/null 2>&1; then
  ostree --repo="${DEPO_DIZINI}" refs --delete \
    "runtime/${UYGULAMA_KIMLIGI}.Debug/x86_64/master" 2>/dev/null \
    && info "Hata ayiklama katmani depodan cikarildi." || true
fi

info "Depo ozeti guncelleniyor..."
# Statik deltalar guncellemeleri kucultur; budama artik nesneleri siler.
flatpak build-update-repo \
  --generate-static-deltas \
  --prune \
  --prune-depth=0 \
  --gpg-sign "${ANAHTAR}" \
  "${DEPO_DIZINI}"

# ---------------------------------------------------------------------
# Yayin dizini: depo + .flatpakrepo tanimi + kurulum sayfasi
# ---------------------------------------------------------------------
YAYIN_DIZINI="${BURASI}/.depo-yayin"
info "Yayin dizini hazirlaniyor: ${YAYIN_DIZINI}"
rm -rf "${YAYIN_DIZINI}"
mkdir -p "${YAYIN_DIZINI}"
cp -a "${DEPO_DIZINI}" "${YAYIN_DIZINI}/repo"

# Depo tanimi. GPGKey alani, ortak anahtarin tek satirlik base64
# karsiligidir; flatpak depoyu bununla dogrular.
ORTAK_ANAHTAR="$(gpg --export "${ANAHTAR}" | base64 -w 0)"

cat > "${FLATPAKREPO}" <<EOF
[Flatpak Repo]
Title=${DEPO_BASLIGI}
Url=${YAYIN_ADRESI}/repo/
Homepage=https://github.com/vktx71/tefsir-defteri
Comment=Kur'an tefsirlerini e-kitaba donusturen masaustu uygulamasi
Description=Tefsir Defteri uygulamasinin resmi Flatpak deposu
Icon=${YAYIN_ADRESI}/simge.svg
GPGKey=${ORTAK_ANAHTAR}
EOF

cp -a "${BURASI}/../../resources/${UYGULAMA_KIMLIGI}.svg" \
      "${YAYIN_DIZINI}/simge.svg"

# GitHub Pages, alt cizgi ile baslayan dizinleri Jekyll sandigi icin
# atlar; OSTree deposunda boyle adlar olabilir.
touch "${YAYIN_DIZINI}/.nojekyll"

# Kurulum sayfasi
KURULUM_KOMUTU="flatpak remote-add --if-not-exists ${DEPO_ADI} ${YAYIN_ADRESI}/${DEPO_ADI}.flatpakrepo"
cat > "${YAYIN_DIZINI}/index.html" <<EOF
<!doctype html>
<html lang="tr">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Tefsir Defteri - Flatpak deposu</title>
<style>
  :root { color-scheme: light dark; }
  body {
    font-family: system-ui, sans-serif; line-height: 1.6;
    max-width: 46rem; margin: 0 auto; padding: 2rem 1.25rem;
  }
  h1 { display: flex; align-items: center; gap: .75rem; font-size: 1.6rem; }
  h1 img { width: 2.5rem; height: 2.5rem; }
  pre {
    background: rgba(127,127,127,.14); padding: .9rem 1rem;
    border-radius: .5rem; overflow-x: auto;
  }
  code { font-family: ui-monospace, monospace; }
  footer { margin-top: 3rem; font-size: .9rem; opacity: .75; }
</style>
</head>
<body>
<h1><img src="simge.svg" alt=""> Tefsir Defteri</h1>

<p>
  Kur'an-i Kerim tefsirlerini cesitli kaynaklardan indirip duzenleyen ve
  EPUB, PDF veya HTML e-kitap olarak disa aktaran masaustu uygulamasi.
</p>

<h2>Kurulum</h2>
<p>Depoyu ekleyin:</p>
<pre><code>${KURULUM_KOMUTU}</code></pre>

<p>Uygulamayi kurun:</p>
<pre><code>flatpak install ${DEPO_ADI} ${UYGULAMA_KIMLIGI}</code></pre>

<p>Calistirin:</p>
<pre><code>flatpak run ${UYGULAMA_KIMLIGI}</code></pre>

<h2>Guncelleme</h2>
<pre><code>flatpak update ${UYGULAMA_KIMLIGI}</code></pre>

<h2>Kaldirma</h2>
<pre><code>flatpak uninstall ${UYGULAMA_KIMLIGI}
flatpak remote-delete ${DEPO_ADI}</code></pre>

<footer>
  Kaynak kodu ve sorun bildirimi:
  <a href="https://github.com/vktx71/tefsir-defteri">github.com/vktx71/tefsir-defteri</a><br>
  Lisans: GPL-3.0-only
</footer>
</body>
</html>
EOF

# ---------------------------------------------------------------------
# Ozet
# ---------------------------------------------------------------------
BOYUT="$(du -sh "${YAYIN_DIZINI}" 2>/dev/null | cut -f1)"
say ""
ok "Depo hazir."
say ""
say "  yayin dizini : ${YAYIN_DIZINI}  [${BOYUT}]"
say "  depo adresi  : ${YAYIN_ADRESI}/repo/"
say "  depo tanimi  : ${YAYIN_ADRESI}/${DEPO_ADI}.flatpakrepo"
say ""
say "Yayinlamak icin:"
say "  ./packaging/flatpak/depo_yayinla.sh"
