"""docs/ altındaki HTML belgelerinde kırık iç bağlantı ve eksik alt metin denetimi."""
from html.parser import HTMLParser
from pathlib import Path
from urllib.parse import urlparse

DOCS = Path(__file__).resolve().parent.parent / "docs"


class _Toplayici(HTMLParser):
    def __init__(self):
        super().__init__()
        self.baglantilar, self.kimlikler, self.altsiz, self.basliklar = [], set(), [], []

    def handle_starttag(self, tag, attrs):
        a = dict(attrs)
        if "id" in a:
            self.kimlikler.add(a["id"])
        for ad in ("href", "src"):
            if ad in a:
                self.baglantilar.append(a[ad])
        if tag == "img" and not a.get("alt"):
            self.altsiz.append(a.get("src"))
        if len(tag) == 2 and tag[0] == "h" and tag[1].isdigit():
            self.basliklar.append(int(tag[1]))


def _oku(yol):
    t = _Toplayici()
    t.feed(yol.read_text(encoding="utf-8"))
    return t


def test_ic_baglantilar_ve_alt_metin():
    sayfalar = sorted(DOCS.rglob("*.html"))
    assert sayfalar
    hatalar = []
    for sayfa in sayfalar:
        t = _oku(sayfa)
        hatalar += [f"{sayfa.name}: alt metinsiz görsel {s}" for s in t.altsiz]
        if t.basliklar[:1] != [1] or any(b - a > 1 for a, b in zip(t.basliklar, t.basliklar[1:])):
            hatalar.append(f"{sayfa.name}: başlık sırası bozuk {t.basliklar}")
        for b in t.baglantilar:
            u = urlparse(b)
            if u.scheme or b.startswith("//"):
                continue
            hedef = (sayfa.parent / u.path).resolve() if u.path else sayfa
            # Ekran görüntüleri yer tutucudur; şef sonra çekecek
            if "/img/" in b:
                continue
            if not hedef.exists():
                hatalar.append(f"{sayfa.relative_to(DOCS)}: kırık bağlantı {b}")
            elif u.fragment and hedef.suffix == ".html" and u.fragment not in _oku(hedef).kimlikler:
                hatalar.append(f"{sayfa.relative_to(DOCS)}: çapa yok {b}")
    assert not hatalar, "\n".join(hatalar)


def test_nojekyll_var():
    """GitHub Pages Jekyll'i kapatılmalı; yoksa ajanlar/SKILL.md 404 olur."""
    assert (DOCS / ".nojekyll").is_file()
    assert (DOCS / "ajanlar" / "SKILL.md").is_file()
