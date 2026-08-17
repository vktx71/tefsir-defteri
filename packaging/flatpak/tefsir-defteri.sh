#!/bin/sh
#
# Tefsir Defteri - Flatpak baslatici
#
# Uygulama kaynaklari /app/share/tefsir-defteri altinda durur; kod
# kendi veri dosyalarini (config/, resources/) paket kokune gore
# cozdugu icin bu dizin PYTHONPATH'e eklenir. Calisma dizini ev
# dizinidir; boylece dosya secme kutulari makul bir yerde acilir.
set -eu

UYGULAMA_KOKU=/app/share/tefsir-defteri

PYTHONPATH="${UYGULAMA_KOKU}${PYTHONPATH:+:${PYTHONPATH}}"
export PYTHONPATH

cd "${HOME:-/}" 2>/dev/null || cd /

exec python3 -m src.main "$@"
