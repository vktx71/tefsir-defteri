#!/usr/bin/env bash
#
# Tefsir Defteri - Flatpak paketini yerelde derler ve kurar.
#
# Kullanim:
#   ./packaging/flatpak/kur.sh              Derle ve kur
#   ./packaging/flatpak/kur.sh --calistir   Derle, kur ve baslat
#   ./packaging/flatpak/kur.sh --temiz      Derleme dizinlerini sil
#   ./packaging/flatpak/kur.sh --kaldir     Paketi kaldir
#
# Kurulum kullanici duzeyindedir (--user); yonetici yetkisi istemez.
set -euo pipefail

UYGULAMA_KIMLIGI="io.github.vktx71.TefsirDefteri"
BURASI="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
MANIFEST="${BURASI}/${UYGULAMA_KIMLIGI}.yml"
DERLEME_DIZINI="${BURASI}/.derleme"
DURUM_DIZINI="${BURASI}/.durum"

KDE_SURUMU="6.11"

say()  { printf '%s\n' "$*"; }
info() { printf '[bilgi] %s\n' "$*"; }
ok()   { printf '[tamam] %s\n' "$*"; }
err()  { printf '[hata] %s\n' "$*" >&2; }

araclari_denetle() {
  local eksik=()
  command -v flatpak >/dev/null 2>&1 || eksik+=("flatpak")
  command -v flatpak-builder >/dev/null 2>&1 || eksik+=("flatpak-builder")
  if [ ${#eksik[@]} -gt 0 ]; then
    err "Su araclar gerekli ama bulunamadi: ${eksik[*]}"
    say "Arch tabanli sistemlerde:  sudo pacman -S flatpak flatpak-builder"
    exit 1
  fi
}

bagimliliklari_kur() {
  info "Flathub deposu ekleniyor (zaten varsa dokunulmaz)..."
  flatpak remote-add --if-not-exists --user \
    flathub https://dl.flathub.org/repo/flathub.flatpakrepo

  info "Calisma zamani ve SDK denetleniyor..."
  flatpak install --user --noninteractive --or-update flathub \
    "org.kde.Platform//${KDE_SURUMU}" \
    "org.kde.Sdk//${KDE_SURUMU}" \
    "com.riverbankcomputing.PyQt.BaseApp//${KDE_SURUMU}"
}

derle_ve_kur() {
  info "Paket derleniyor. Ilk derleme uzun surer."
  flatpak-builder \
    --user \
    --install \
    --force-clean \
    --state-dir "${DURUM_DIZINI}" \
    "${DERLEME_DIZINI}" \
    "${MANIFEST}"
  ok "Kuruldu: ${UYGULAMA_KIMLIGI}"
  say "Baslatmak icin:  flatpak run ${UYGULAMA_KIMLIGI}"
}

temizle() {
  rm -rf "${DERLEME_DIZINI}" "${DURUM_DIZINI}"
  ok "Derleme dizinleri silindi."
}

kaldir() {
  flatpak uninstall --user --noninteractive "${UYGULAMA_KIMLIGI}" || true
  ok "Paket kaldirildi."
}

main() {
  case "${1:-}" in
    --temiz)  temizle; exit 0 ;;
    --kaldir) kaldir;  exit 0 ;;
  esac

  araclari_denetle
  bagimliliklari_kur
  derle_ve_kur

  if [ "${1:-}" = "--calistir" ]; then
    info "Uygulama baslatiliyor..."
    flatpak run "${UYGULAMA_KIMLIGI}"
  fi
}

main "$@"
