#!/bin/sh
#
# Tefsir Defteri KMP - Flatpak başlatıcı
#
# Ayar, önbellek ve defterler XDG klasörlerindedir; Flatpak bunları
# ~/.var/app/io.github.vktx71.TefsirDefteri.Kmp altına yönlendirir.
set -eu
cd "${HOME:-/}" 2>/dev/null || cd /
exec /app/lib/tefsir-defteri/bin/tefsir-defteri "$@"
