#!/usr/bin/env bash
#
# MSYS2 (MINGW64 kabugu) icinde kosulur. WeasyPrint'in Windows'ta
# ihtiyac duydugu Pango, Cairo, HarfBuzz, Fontconfig ve GdkPixbuf
# kutuphanelerini bagimliliklariyla birlikte build/gtk altina toplar.
#
# Kullanim (depo kokunden):  bash packaging/windows/pango_topla.sh
#
# Cikti duzeni MSYS2 ile aynidir, cunku fontconfig ayar dosyalarini
# kutuphane konumuna gore (../etc/fonts) arar:
#   build/gtk/bin/*.dll
#   build/gtk/etc/fonts/
#   build/gtk/lib/gdk-pixbuf-2.0/
set -euo pipefail

HEDEF="build/gtk"
KAYNAK="/mingw64"
rm -rf "$HEDEF"
mkdir -p "$HEDEF/bin" "$HEDEF/etc" "$HEDEF/lib"

# WeasyPrint'in ctypes ile dogrudan actigi kutuphaneler
KOKLER=(
  libgobject-2.0-0.dll libpango-1.0-0.dll libpangoft2-1.0-0.dll
  libpangocairo-1.0-0.dll libharfbuzz-0.dll libfontconfig-1.dll
  libcairo-2.dll libgdk_pixbuf-2.0-0.dll libglib-2.0-0.dll
)

# Bagimlilik kapanisi: ldd her DLL'in kendi bagimliliklarini verir;
# yalnizca /mingw64 altindakiler alinir, Windows sistem DLL'leri alinmaz
declare -A gorulen
kuyruk=("${KOKLER[@]}")
while ((${#kuyruk[@]})); do
  ad="${kuyruk[0]}"; kuyruk=("${kuyruk[@]:1}")
  [[ -n "${gorulen[$ad]:-}" ]] && continue
  gorulen[$ad]=1
  yol="$KAYNAK/bin/$ad"
  if [[ ! -f "$yol" ]]; then
    echo "UYARI: $ad bulunamadi" >&2
    continue
  fi
  cp "$yol" "$HEDEF/bin/"
  while read -r bag; do
    kuyruk+=("$bag")
  done < <(ldd "$yol" | awk '/mingw64\/bin/ {print $1}')
done

cp -r "$KAYNAK/etc/fonts" "$HEDEF/etc/"
if [[ -d "$KAYNAK/lib/gdk-pixbuf-2.0" ]]; then
  cp -r "$KAYNAK/lib/gdk-pixbuf-2.0" "$HEDEF/lib/"
fi

echo "Toplanan DLL sayisi: $(ls "$HEDEF/bin" | wc -l)"
du -sh "$HEDEF"
