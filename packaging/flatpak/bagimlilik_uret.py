#!/usr/bin/env python3
"""Flatpak Python bagimlilik modulunu uretir.

`python-gereksinimleri.txt` icindeki paketler icin PyPI'daki kaynak
arsivlerini ve sha256 ozetlerini bulup `python-bagimliliklari.json`
dosyasini yeniden yazar. Flatpak derlemesi aginternet erisimi olmadan
calistigi icin her artefaktin adresi ve ozeti manifestte sabit durur.

Kullanim:
    python packaging/flatpak/bagimlilik_uret.py

Betik upstream'deki flatpak-pip-generator aracini gecici bir dizine
indirip calistirir; agi olan bir makinede calistirilmalidir.
"""

import hashlib
import shutil
import subprocess
import sys
import tempfile
import urllib.request
from pathlib import Path

# Uretec gozden gecirilmis bir commit'e ve icerik ozetine sabitlenir;
# degisebilir bir dalin dosyasi denetimsiz calistirilmaz. Uretec
# guncellenecekse yeni commit'in dosyasi okunup ikisi birlikte degistirilir.
URETEC_COMMIT = "9d86d336a39b9af38b86f114b6ce5820fe260f91"
URETEC_SHA256 = (
    "b69db8f3b506ec471274a75aaf3f40989afd8670df132467b1d44d38700dd62f"
)
URETEC_ADRESI = (
    "https://raw.githubusercontent.com/flatpak/flatpak-builder-tools/"
    f"{URETEC_COMMIT}/pip/flatpak-pip-generator.py"
)

BURASI = Path(__file__).resolve().parent
GEREKSINIMLER = BURASI / "python-gereksinimleri.txt"
CIKTI = BURASI / "python-bagimliliklari"


def main() -> int:
    if not GEREKSINIMLER.is_file():
        print(f"[hata] Bulunamadi: {GEREKSINIMLER}", file=sys.stderr)
        return 1

    with tempfile.TemporaryDirectory() as gecici:
        gecici_yol = Path(gecici)
        uretec = gecici_yol / "flatpak-pip-generator.py"

        print("[bilgi] flatpak-pip-generator indiriliyor...")
        try:
            with urllib.request.urlopen(URETEC_ADRESI) as yanit:
                icerik = yanit.read()
        except OSError as hata:
            print(f"[hata] Uretec indirilemedi: {hata}", file=sys.stderr)
            return 1
        if hashlib.sha256(icerik).hexdigest() != URETEC_SHA256:
            print("[hata] Uretec ozeti beklenenle uyusmuyor; calistirilmadi.",
                  file=sys.stderr)
            return 1
        uretec.write_bytes(icerik)

        # Uretec requirements-parser modulune ihtiyac duyar; ana ortami
        # kirletmemek icin kendi sanal ortaminda calistirilir.
        ortam = gecici_yol / "ortam"
        print("[bilgi] Gecici sanal ortam hazirlaniyor...")
        subprocess.run([sys.executable, "-m", "venv", str(ortam)], check=True)
        pip = ortam / "bin" / "pip"
        python = ortam / "bin" / "python"
        subprocess.run(
            [str(pip), "install", "--quiet", "requirements-parser"],
            check=True,
        )

        print("[bilgi] Bagimliliklar cozumleniyor (birkac dakika surebilir)...")
        subprocess.run(
            [
                str(python),
                str(uretec),
                "--requirements-file",
                str(GEREKSINIMLER),
                "--output",
                str(gecici_yol / "cikti"),
                "--checker-data",
            ],
            check=True,
        )

        uretilen = gecici_yol / "cikti.json"
        if not uretilen.is_file():
            print("[hata] Uretec cikti dosyasi olusturmadi.", file=sys.stderr)
            return 1
        shutil.copyfile(uretilen, CIKTI.with_suffix(".json"))

    print(f"[tamam] Yazildi: {CIKTI.with_suffix('.json')}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
