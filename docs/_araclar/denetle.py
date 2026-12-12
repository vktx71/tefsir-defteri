#!/usr/bin/env python3
"""docs/ altındaki HTML sayfalarının iç bağlantılarını denetler.

Denetlenenler: göreli href ve src hedefi var mı, #çapa hedef sayfada var mı,
her <img> anlamlı bir alt metne sahip mi, img/ altında kullanılmayan görsel
var mı. Dış bağlantılar (http, https, mailto) denetlenmez.

Kullanım: python3 docs/_araclar/denetle.py   (sorun yoksa 0 ile çıkar)
"""
from __future__ import annotations

import sys
from html.parser import HTMLParser
from pathlib import Path
from urllib.parse import unquote, urlsplit

DOCS = Path(__file__).resolve().parent.parent
ATLA = {"_kaynak", "_araclar"}


class Ayristirici(HTMLParser):
    def __init__(self) -> None:
        super().__init__(convert_charrefs=True)
        self.baglantilar: list[tuple[str, str]] = []
        self.kimlikler: set[str] = set()
        self.alt_sorunlari: list[str] = []

    def handle_starttag(self, tag, attrs):
        a = dict(attrs)
        if "id" in a:
            self.kimlikler.add(a["id"])
        if tag == "a" and "name" in a:
            self.kimlikler.add(a["name"])
        for ozellik in ("href", "src"):
            if ozellik in a and a[ozellik] is not None:
                self.baglantilar.append((tag, a[ozellik]))
        if tag == "meta" and (a.get("http-equiv") or "").lower() == "refresh":
            icerik = a.get("content") or ""
            if "url=" in icerik:
                self.baglantilar.append(("meta", icerik.split("url=", 1)[1].strip()))
        if tag == "img":
            alt = (a.get("alt") or "").strip()
            if len(alt) < 10:
                self.alt_sorunlari.append(a.get("src") or "?")


def sayfalar() -> list[Path]:
    return sorted(
        p for p in DOCS.rglob("*.html")
        if not (set(p.relative_to(DOCS).parts) & ATLA)
    )


def main() -> int:
    ayristirilmis: dict[Path, Ayristirici] = {}
    for p in sayfalar():
        a = Ayristirici()
        a.feed(p.read_text(encoding="utf-8"))
        ayristirilmis[p.resolve()] = a

    sorunlar: list[str] = []
    kullanilan_gorseller: set[Path] = set()
    for sayfa, a in ayristirilmis.items():
        goreli_ad = sayfa.relative_to(DOCS)
        for etiket, adres in a.baglantilar:
            parca = urlsplit(adres)
            if parca.scheme in ("http", "https", "mailto", "data") or adres.startswith("//"):
                continue
            yol = unquote(parca.path)
            hedef = (sayfa.parent / yol).resolve() if yol else sayfa
            if yol.endswith("/"):
                hedef = hedef / "index.html"
            if not hedef.exists():
                sorunlar.append(f"{goreli_ad}: kırık bağlantı -> {adres}")
                continue
            if hedef.suffix.lower() in (".png", ".jpg", ".jpeg", ".svg", ".webp"):
                kullanilan_gorseller.add(hedef)
            if parca.fragment and hedef.suffix == ".html":
                hedef_ayr = ayristirilmis.get(hedef)
                if hedef_ayr is not None and unquote(parca.fragment) not in hedef_ayr.kimlikler:
                    sorunlar.append(f"{goreli_ad}: çapa yok -> {adres}")
        for src in a.alt_sorunlari:
            sorunlar.append(f"{goreli_ad}: alt metni eksik ya da çok kısa -> {src}")

    for gorsel in sorted((DOCS / "img").rglob("*")):
        if gorsel.is_file() and gorsel.resolve() not in kullanilan_gorseller:
            sorunlar.append(f"kullanılmayan görsel: {gorsel.relative_to(DOCS)}")

    print(f"{len(ayristirilmis)} sayfa denetlendi, {len(kullanilan_gorseller)} görsel kullanılıyor.")
    for s in sorunlar:
        print("SORUN:", s)
    if not sorunlar:
        print("Kırık bağlantı, eksik çapa, eksik görsel ya da eksik alt metin yok.")
    return 1 if sorunlar else 0


if __name__ == "__main__":
    sys.exit(main())
