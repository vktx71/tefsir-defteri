#!/bin/sh
#
# Tefsir Defteri KMP masaüstü sürümünü yerelde derleyip Flatpak olarak
# kurar. Python sürümünün kurulumuna dokunmaz (ayrı uygulama kimliği).
set -eu

BURASI=$(cd "$(dirname "$0")" && pwd)
KMP=$(cd "$BURASI/../.." && pwd)
DAGITIM="$KMP/desktopApp/build/compose/binaries/main-release/app/tefsir-defteri"

hata() { echo "HATA: $*" >&2; exit 1; }

# 0) Ön koşullar
command -v flatpak >/dev/null 2>&1 || hata "flatpak kurulu değil."
command -v flatpak-builder >/dev/null 2>&1 || hata "flatpak-builder kurulu değil (Arch: pacman -S flatpak-builder)."
command -v unzip >/dev/null 2>&1 || hata "unzip kurulu değil (dağıtım denetimi için gerekir)."
if ! flatpak remotes --user --columns=name 2>/dev/null | grep -qx flathub; then
    echo "Flathub deposu kullanıcı düzeyinde ekleniyor..."
    flatpak remote-add --user --if-not-exists flathub https://dl.flathub.org/repo/flathub.flatpakrepo
fi

# 1) Compose Desktop dağıtımı (jar'lar ve küçültülmüş Java çalışma ortamı)
( cd "$KMP" && ./gradlew :desktopApp:createReleaseDistributable )

# 1b) Duman testi: bozuk (sınıfsız) bir dağıtım sessizce pakete girmesin
[ -x "$DAGITIM/bin/tefsir-defteri" ] || hata "Dağıtım bulunamadı: $DAGITIM"
"$KMP/packaging/dagitim_denetle.sh" "$DAGITIM" || hata "Dağıtım denetimi geçmedi. Aynı anda başka bir Gradle derlemesi çalışmadığından emin olup yeniden deneyin."

# 2) Flatpak derlemesi ve kullanıcı kurulumu
flatpak install --user -y flathub org.freedesktop.Platform//25.08 org.freedesktop.Sdk//25.08
flatpak-builder --user --install --force-clean \
    "$BURASI/.derleme" "$BURASI/io.github.vktx71.TefsirDefteri.Kmp.yml"

echo "Kuruldu. Çalıştırmak için: flatpak run io.github.vktx71.TefsirDefteri.Kmp"
