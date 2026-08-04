#!/usr/bin/env python3
"""Linux icin hash'li kurulum kilidi uretir.

`constraints.txt` yalnizca surum kilididir; ayni surum numarasiyla
farkli baytlar servis eden bir depo ya da aynaya karsi koruma saglamaz.
Bu betik pip'in cozumleme raporunu kullanarak paket listesini belirler,
ardindan PyPI'nin JSON ucundan o surumun Linux'ta kullanilabilecek tum
dagitimlarinin sha256 ozetlerini toplar ve `--require-hashes` ile
kullanilabilecek kilit dosyalarini yazar.

Ayni surumun birden fazla dagitimi (farkli manylinux/musllinux etiketi,
farkli mimari, sdist) kilide birlikte yazilir; pip indirdigi artefaktin
ozetinin listedekilerden biriyle eslesmesini arar. Boylece kilit hem
x86_64 hem aarch64 makinede calisir, ama yayimlanmis surumun disindaki
hicbir bayt kabul edilmez.

Kullanim (proje kokunde, sanal ortam etkinken):

    python packaging/hash_kilidi_uret.py

Uretilen dosyalar:

    requirements-lock-linux.txt        uygulama bagimliliklari
    requirements-lock-tools-linux.txt  pip, wheel, setuptools

Kilit yenilemesi surum yukseltmesiyle birlikte, kontrollu bicimde
yapilir: once constraints.txt guncellenir, testler kosar, sonra bu
betik calistirilir.
"""

from __future__ import annotations

import json
import subprocess
import sys
import tempfile
import urllib.request
from pathlib import Path

KOK = Path(__file__).resolve().parent.parent
CONSTRAINTS = KOK / "constraints.txt"

# install.sh icindeki PY_PACKAGES ile ayni liste
UYGULAMA_PAKETLERI = [
    "PyQt6", "PyQt6-WebEngine", "beautifulsoup4", "lxml",
    "ebooklib", "weasyprint", "requests", "Pillow",
]
ARAC_PAKETLERI = ["pip", "wheel", "setuptools"]

# Linux kurulumunda kullanilabilecek dagitim adlari
LINUX_ETIKETLERI = ("manylinux", "musllinux", "linux_")


def _rapor(paketler: list[str]) -> list[tuple[str, str]]:
    """pip cozumleme raporundan (ad, surum) ciftlerini al."""
    with tempfile.NamedTemporaryFile(suffix=".json") as tmp:
        subprocess.run(
            [sys.executable, "-m", "pip", "install", "--dry-run",
             "--ignore-installed", "--quiet", "--report", tmp.name,
             "-c", str(CONSTRAINTS), *paketler],
            check=True,
        )
        rapor = json.load(open(tmp.name, encoding="utf-8"))

    return [
        (girdi["metadata"]["name"], girdi["metadata"]["version"])
        for girdi in rapor["install"]
    ]


def _linux_ozetleri(ad: str, surum: str) -> list[str]:
    """Surumun Linux'ta kullanilabilir dagitimlarinin sha256'lari."""
    url = f"https://pypi.org/pypi/{ad}/{surum}/json"
    with urllib.request.urlopen(url, timeout=60) as yanit:
        veri = json.load(yanit)

    ozetler = []
    for dosya in veri.get("urls", []):
        dosya_adi = dosya.get("filename", "")
        tur = dosya.get("packagetype")
        if tur == "sdist":
            uygun = True
        elif dosya_adi.endswith("-none-any.whl"):
            uygun = True
        else:
            uygun = any(e in dosya_adi for e in LINUX_ETIKETLERI)
        if not uygun:
            continue
        ozet = (dosya.get("digests") or {}).get("sha256")
        if ozet:
            ozetler.append(ozet)

    if not ozetler:
        raise RuntimeError(f"{ad}=={surum} icin Linux dagitimi bulunamadi")
    return sorted(set(ozetler))


def _yaz(hedef: Path, baslik: str, kayitlar: list[tuple[str, str]]) -> None:
    satirlar = [baslik, ""]
    for ad, surum in kayitlar:
        ozetler = _linux_ozetleri(ad, surum)
        satirlar.append(f"{ad}=={surum} \\")
        for i, ozet in enumerate(ozetler):
            son = i == len(ozetler) - 1
            satirlar.append(
                f"    --hash=sha256:{ozet}" + ("" if son else " \\")
            )
        satirlar.append("")

    hedef.write_text("\n".join(satirlar), encoding="utf-8")
    print(f"yazildi: {hedef.name} ({len(kayitlar)} paket)")


def main() -> int:
    uygulama_basligi = (
        "# Linux icin hash'li kurulum kilidi (uygulama bagimliliklari)\n"
        "#\n"
        "# Bu dosya elle duzenlenmez; `python packaging/hash_kilidi_uret.py`\n"
        "# ile uretilir. Surum kilidi constraints.txt'dedir, artefakt\n"
        "# butunlugu buradadir.\n"
        "#\n"
        "# Kullanim:\n"
        "#   pip install --require-hashes -r requirements-lock-linux.txt\n"
        "#\n"
        "# Ayni surumun birden cok Linux dagitiminin ozeti birlikte\n"
        "# listelenir (farkli manylinux/musllinux etiketi, mimari, sdist);\n"
        "# pip indirdigi artefaktin listede olmasini arar."
    )
    arac_basligi = (
        "# Linux icin hash'li kurulum kilidi (kurulum araclari)\n"
        "#\n"
        "# Bu dosya elle duzenlenmez; `python packaging/hash_kilidi_uret.py`\n"
        "# ile uretilir.\n"
        "#\n"
        "# Kullanim:\n"
        "#   pip install --require-hashes -r "
        "requirements-lock-tools-linux.txt"
    )

    _yaz(
        KOK / "requirements-lock-tools-linux.txt",
        arac_basligi,
        _rapor(ARAC_PAKETLERI),
    )
    _yaz(
        KOK / "requirements-lock-linux.txt",
        uygulama_basligi,
        _rapor(UYGULAMA_PAKETLERI),
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
