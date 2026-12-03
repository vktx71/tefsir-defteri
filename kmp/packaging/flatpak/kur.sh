#!/bin/sh
#
# Tefsir Defteri KMP masaüstü sürümünü yerelde derleyip Flatpak olarak
# kurar. Python sürümünün kurulumuna dokunmaz (ayrı uygulama kimliği).
set -eu

BURASI=$(cd "$(dirname "$0")" && pwd)
KMP=$(cd "$BURASI/../.." && pwd)

# 1) Compose Desktop dağıtımı (jar'lar ve küçültülmüş Java çalışma ortamı)
( cd "$KMP" && ./gradlew :desktopApp:createReleaseDistributable )

# 2) Flatpak derlemesi ve kullanıcı kurulumu
flatpak install --user -y flathub org.freedesktop.Platform//25.08 org.freedesktop.Sdk//25.08
flatpak-builder --user --install --force-clean \
    "$BURASI/.derleme" "$BURASI/io.github.vktx71.TefsirDefteri.Kmp.yml"

echo "Kuruldu. Çalıştırmak için: flatpak run io.github.vktx71.TefsirDefteri.Kmp"
