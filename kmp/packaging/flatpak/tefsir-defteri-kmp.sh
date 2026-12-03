#!/bin/sh
#
# Tefsir Defteri KMP - Flatpak başlatıcı
#
# Ayar ve önbellek XDG klasörlerindedir; Flatpak bunları
# ~/.var/app/io.github.vktx71.TefsirDefteri.Kmp altına yönlendirir.
# Defterler ve dışa aktarılan belgeler (her defterin "exports" klasörü)
# kullanıcının görebileceği Belgeler/Tefsir Defteri klasöründe durur.
# Eski kurulumda sandbox içinde defter varsa yeri değiştirilmez.
set -eu
cd "${HOME:-/}" 2>/dev/null || cd /

if [ -z "${TEFSIR_DEFTERI_VERI:-}" ]; then
    ESKI="${XDG_DATA_HOME:-$HOME/.local/share}/tefsir-defteri-kmp/Defterler"
    if [ -d "$ESKI" ] && [ -n "$(ls -A "$ESKI" 2>/dev/null)" ]; then
        :
    else
        BELGELER=$(xdg-user-dir DOCUMENTS 2>/dev/null || true)
        if [ -z "$BELGELER" ] || [ "$BELGELER" = "$HOME" ]; then
            BELGELER="$HOME/Documents"
        fi
        export TEFSIR_DEFTERI_VERI="$BELGELER/Tefsir Defteri"
    fi
fi
exec /app/lib/tefsir-defteri/bin/tefsir-defteri "$@"
