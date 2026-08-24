#!/usr/bin/env bash
#
# Tefsir Defteri - uretilen Flatpak deposunu yayina alir.
#
# depo_uret.sh ile hazirlanan yayin dizinini, kod deposundan ayri bir
# GitHub deposuna iter. Ayri depo kullanilmasinin nedeni boyut: paket
# verisi yuz megabaytlar tutar ve kod deposunu klonlayan herkesin bunu
# indirmesi anlamsiz olurdu.
#
# Yayin dizini her seferinde tek commit olarak yazilir; gecmis
# tutulmaz, boylece uzak depo surekli buyumez.
#
# Kullanim:
#   ./packaging/flatpak/depo_yayinla.sh          Onay isteyerek yayinla
#   ./packaging/flatpak/depo_yayinla.sh --onayla Soru sormadan yayinla
#
# Ortam degiskenleri (surekli tumlestirme icin):
#   TD_UZAK_DEPO   Hedef depo adresi (ornegin SSH adresi)
#   TD_SURUM       Commit mesajinda yazacak surum; verilmezse git
#                  describe kullanilir
set -euo pipefail

UZAK_DEPO="${TD_UZAK_DEPO:-https://github.com/vktx71/tefsir-defteri-depo.git}"
DAL="main"

BURASI="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
YAYIN_DIZINI="${BURASI}/.depo-yayin"

say()  { printf '%s\n' "$*"; }
info() { printf '[bilgi] %s\n' "$*"; }
ok()   { printf '[tamam] %s\n' "$*"; }
err()  { printf '[hata] %s\n' "$*" >&2; }

# ---------------------------------------------------------------------
# Denetimler
# ---------------------------------------------------------------------
if [ ! -d "${YAYIN_DIZINI}/repo" ]; then
  err "Yayinlanacak depo bulunamadi: ${YAYIN_DIZINI}"
  say "Once uretin:  ./packaging/flatpak/depo_uret.sh"
  exit 1
fi

info "Uzak depo denetleniyor..."
if ! git ls-remote "${UZAK_DEPO}" >/dev/null 2>&1; then
  err "Uzak depoya erisilemedi: ${UZAK_DEPO}"
  say ""
  say "Depo henuz yoksa olusturun:"
  say "  gh repo create tefsir-defteri-depo --public \\"
  say "      --description 'Tefsir Defteri Flatpak deposu'"
  say ""
  say "gh yoksa github.com uzerinden 'tefsir-defteri-depo' adiyla"
  say "bos ve genel bir depo acin, sonra bu betigi yeniden calistirin."
  exit 1
fi

BOYUT="$(du -sh "${YAYIN_DIZINI}" 2>/dev/null | cut -f1)"
SURUM="${TD_SURUM:-$(git -C "${BURASI}" describe --tags --always \
    2>/dev/null || echo bilinmiyor)}"

say "==============================================="
say " Flatpak deposu yayinlanacak"
say "==============================================="
say "  kaynak : ${YAYIN_DIZINI}  [${BOYUT}]"
say "  hedef  : ${UZAK_DEPO}  (${DAL} dali, tek commit)"
say "  surum  : ${SURUM}"
say ""

if [ "${1:-}" != "--onayla" ]; then
  printf 'Devam edilsin mi? [e/H] '
  read -r yanit
  case "${yanit}" in
    e|E|evet|Evet) ;;
    *) say "Vazgecildi."; exit 0 ;;
  esac
  say ""
fi

# ---------------------------------------------------------------------
# Yayin
# ---------------------------------------------------------------------
# Yayin dizini her uretimde sifirdan olustugu icin git deposu da her
# seferinde bastan kurulur; tek commit itilir.
rm -rf "${YAYIN_DIZINI}/.git"

info "Gecici git deposu hazirlaniyor..."
git -C "${YAYIN_DIZINI}" init -q -b "${DAL}"

# Surekli tumlestirme kosucusunda genel git kimligi olmayabilir; bu
# depo yalnizca veri tasidigi icin kimlik yereldir ve onemsizdir.
if ! git config --get user.email >/dev/null 2>&1; then
  git -C "${YAYIN_DIZINI}" config user.email "bot@tefsir-defteri.invalid"
  git -C "${YAYIN_DIZINI}" config user.name "Tefsir Defteri yayin botu"
fi

git -C "${YAYIN_DIZINI}" add -A

info "Commit ediliyor..."
# Bu depo veri tasir, kod degil; commit imzasi aranmaz. Paketin
# butunlugu zaten OSTree'nin GPG imzasiyla dogrulanir.
git -C "${YAYIN_DIZINI}" \
  -c commit.gpgsign=false \
  commit -q -m "Tefsir Defteri Flatpak deposu: ${SURUM}"

info "Uzak depoya itiliyor. Boyut nedeniyle bir sure surebilir..."
git -C "${YAYIN_DIZINI}" push --force "${UZAK_DEPO}" "${DAL}"

say ""
ok "Yayinlandi."
say ""
say "Ilk yayinda bir kez yapilmasi gereken ayar:"
say "  ${UZAK_DEPO%.git} deposunda"
say "  Settings > Pages > Source: Deploy from a branch, ${DAL} / (root)"
say ""
say "Kullanicilar su komutlarla kurar:"
say "  flatpak remote-add --if-not-exists tefsir-defteri \\"
say "      https://vktx71.github.io/tefsir-defteri-depo/tefsir-defteri.flatpakrepo"
say "  flatpak install tefsir-defteri io.github.vktx71.TefsirDefteri"
