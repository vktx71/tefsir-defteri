#!/usr/bin/env bash
#
# Paketlenmis CLI ile cevrimdisi PDF disa aktarimi sinamasi.
# Kullanim: CLI=./dist/TefsirDefteri/tefsir-defteri-cli.exe \
#             bash packaging/windows/pdf_sinama.sh
#
# Yerel bir tefsir deposu (Arapca, Turkce, Ingilizce metin) kurar, proje
# acar, PDF'e aktarir. stderr'de "Fontconfig error" gecerse ya da PDF'te
# CJK yazi tipi varsa / Amiri yoksa basarisiz olur. Ayar dizini gecici
# bir dizine yonlendirilir; kullanicinin ayarlarina dokunulmaz.
set -euo pipefail

CLI="${CLI:-tefsir-defteri}"
PY="${PY:-python}"
BURASI="$(cd "$(dirname "$0")" && pwd)"
GECICI="$(mktemp -d)"
trap 'rm -rf "$GECICI"' EXIT

yerel() {  # Windows'ta exe'ye yerel yol ver
  if command -v cygpath >/dev/null 2>&1; then cygpath -w "$1"; else echo "$1"; fi
}

export APPDATA="$(yerel "$GECICI/appdata")"
export LOCALAPPDATA="$(yerel "$GECICI/localappdata")"
export XDG_CONFIG_HOME="$GECICI/config"
export XDG_DATA_HOME="$GECICI/data"
export XDG_CACHE_HOME="$GECICI/cache"
mkdir -p "$GECICI/appdata" "$GECICI/localappdata"

DEPO="$GECICI/depo"
mkdir -p "$DEPO/sinama/001"
cat > "$DEPO/tefsir-kunye.json" <<'J'
{
  "kaynak_adi": "Sinama Deposu",
  "kodlama": "utf-8",
  "tefsirler": [
    {"dizin": "sinama", "ad": "Sınama Tefsiri", "dil": "tr", "tam": true}
  ]
}
J
cat > "$DEPO/sinama/001/001.htm" <<'H'
<p>Rahmân ve Rahîm olan Allah'ın adıyla. Şükür, ğ ı İ ö ç â î û.</p>
<p lang="ar" dir="rtl">بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ</p>
<p lang="en">In the name of Allah, the Most Gracious, the Most Merciful.</p>
H

"$CLI" kaynak ekle --yerel "$(yerel "$DEPO")"
kimlik="100-001"  # yerel kaynak kimlikleri 100den baslar
"$CLI" new --name "Fâtiha Sınama" --ayahs "1:1" --tafsirs "$kimlik" \
  --path "$(yerel "$GECICI/projeler")" --cover yok --no-download

PROJE="$(ls -d "$GECICI"/projeler/*/ | head -n 1)"
CIKTI="$GECICI/sinama.pdf"
"$CLI" export --format pdf --project "$(yerel "$PROJE")" \
  --output "$(yerel "$CIKTI")" 2> "$GECICI/stderr.txt" || {
    cat "$GECICI/stderr.txt"; exit 1; }
cat "$GECICI/stderr.txt"

if grep -q "Fontconfig error" "$GECICI/stderr.txt"; then
  echo "HATA: fontconfig ayar dosyasi yuklenmedi"
  exit 1
fi
"$PY" "$BURASI/pdf_yazi_tipi_denetle.py" "$(yerel "$CIKTI")" --amiri-sart
echo "PDF sinamasi gecti."
