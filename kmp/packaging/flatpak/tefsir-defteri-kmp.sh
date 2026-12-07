#!/bin/sh
#
# Tefsir Defteri KMP - Flatpak başlatıcı
#
# Ayar ve önbellek XDG klasörlerindedir; Flatpak bunları
# ~/.var/app/<uygulama kimliği> altına yönlendirir. Defterler ve dışa
# aktarılan belgeler (her defterin "exports" klasörü) kullanıcının
# görebileceği Belgeler/Tefsir Defteri klasöründe durur. Eski kurulumda
# sandbox içinde defter varsa yeri değiştirilmez.
#
# Komut satırı: "flatpak run <kimlik> --cli <komut> ..." paketteki
# konsol başlatıcısını (tefsir-defteri-cli) çalıştırır; göreli yollar
# çağrıldığı klasöre göre çözülür.
set -eu

UYG=/app/lib/tefsir-defteri

# Belgeler klasörü: xdg-user-dir, ev dizinindeki user-dirs.dirs, sonra
# var olan Belgeler ya da Documents. Yazılamayan yer seçilmez (Türkçe
# sistemde ~/Documents kum havuzunda izinli değildir).
belgeler_bul() {
    for aday in \
        "$(xdg-user-dir DOCUMENTS 2>/dev/null || true)" \
        "$(sed -n 's/^XDG_DOCUMENTS_DIR="\(.*\)"$/\1/p' "$HOME/.config/user-dirs.dirs" 2>/dev/null | sed "s|\$HOME|$HOME|" | head -n 1)" \
        "$HOME/Belgeler" \
        "$HOME/Documents"; do
        [ -n "$aday" ] || continue
        [ "$aday" = "$HOME" ] && continue
        if [ -d "$aday" ] && [ -w "$aday" ]; then
            printf '%s\n' "$aday"
            return 0
        fi
    done
    return 1
}

if [ -z "${TEFSIR_DEFTERI_VERI:-}" ]; then
    ESKI="${XDG_DATA_HOME:-$HOME/.local/share}/tefsir-defteri-kmp/Defterler"
    if [ -d "$ESKI" ] && [ -n "$(ls -A "$ESKI" 2>/dev/null)" ]; then
        :
    elif BELGELER=$(belgeler_bul); then
        export TEFSIR_DEFTERI_VERI="$BELGELER/Tefsir Defteri"
    fi
    # Belgeler bulunamazsa değişken verilmez; uygulama kendi klasörünü kullanır
fi

if [ "${1:-}" = "--cli" ]; then
    shift
    exec "$UYG/lib/app/resources/tefsir-defteri-cli" "$@"
fi

# Arayüz açılışında çalışma klasörü ev dizinidir (sandbox kökü değil);
# argümanla çağrıldığında göreli yollar bozulmasın diye klasör değişmez
if [ "$#" -eq 0 ]; then
    cd "${HOME:-/}" 2>/dev/null || cd /
fi
exec "$UYG/bin/tefsir-defteri" "$@"
