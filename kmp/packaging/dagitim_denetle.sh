#!/bin/sh
#
# Compose Desktop dağıtımının (createReleaseDistributable) duman denetimi;
# CI yayın iş akışları ve flatpak/kur.sh kullanır.
#   - ana sınıf jar'larda olmalı (bozuk, sınıfsız dağıtım pakete girmesin)
#   - jlink çalışma ortamında jdk.localedata olmalı (Türkçe tarih biçimi)
#   - aynı adlı birden çok jar varsa (JetBrains ve AndroidX KMP grupları)
#     yalnız biri sınıf içermeli; ötekiler boş yönlendirme jar'larıdır.
#     İki kopyada da sınıf varsa sınıf yolu sırası (cli "$UYG/*") sürüme
#     göre değişebilir; bu durumda yayın durur.
# Kullanım: dagitim_denetle.sh <dağıtım kökü: .../main-release/app/tefsir-defteri>
set -eu

KOK=${1:?dağıtım kökü verilmeli}
hata() { echo "HATA: $*" >&2; exit 1; }
command -v unzip >/dev/null 2>&1 || hata "unzip gerekli"

# Linux: lib/app ve lib/runtime; Windows: app ve runtime
if [ -d "$KOK/lib/app" ]; then UYG="$KOK/lib/app"; CALISMA="$KOK/lib/runtime"; else UYG="$KOK/app"; CALISMA="$KOK/runtime"; fi
[ -d "$UYG" ] || hata "uygulama klasörü yok: $UYG"

ANA_SINIF="com/vktx71/tefsirdefteri/masaustu/AnaKt.class"
BULUNDU=0
for j in "$UYG"/*.jar; do
    if unzip -l "$j" 2>/dev/null | grep -q "$ANA_SINIF"; then BULUNDU=1; break; fi
done
[ "$BULUNDU" = 1 ] || hata "ana sınıf ($ANA_SINIF) jar'larda yok; dağıtım bozuk"
grep -q "jdk.localedata" "$CALISMA/release" || hata "çalışma ortamında jdk.localedata yok"

GECICI=$(mktemp)
trap 'rm -f "$GECICI"' EXIT
for j in "$UYG"/*.jar; do
    ad=$(basename "$j" | sed -E 's/-[0-9a-f]{24,40}\.jar$//; s/\.jar$//; s/-[0-9][^-]*$//')
    sinif=$(unzip -l "$j" 2>/dev/null | grep -c '\.class$' || true)
    printf '%s %s %s\n' "$ad" "$sinif" "$(basename "$j")" >> "$GECICI"
done
CAKISMA=$(awk '$2 > 0 { n[$1]++; d[$1] = d[$1] " " $3 } END { for (a in n) if (n[a] > 1) print a ":" d[a] }' "$GECICI")
if [ -n "$CAKISMA" ]; then
    echo "$CAKISMA" >&2
    hata "aynı adlı birden çok jar sınıf içeriyor; sınıf yolu sırası belirsiz"
fi
echo "Dağıtım denetimi geçti: $UYG"
