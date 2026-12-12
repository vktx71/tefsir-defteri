#!/usr/bin/env python3
"""Tefsir Defteri belgelerini üretir.

Kaynak: docs/_kaynak/<dil>/<sayfa>.html parçaları. Her parçanın ilk satırı
    <!-- baslik: Sayfa başlığı | ozet: Arama motoru özeti -->
biçimindedir; gerisi <main> içine olduğu gibi girer.

Çıktı: docs/<dil>/<sayfa>.html. Sayfa adları bütün dillerde aynıdır.
Ayrıca komut satırı kılavuzu (kmp/cli/src/main/resources/kilavuz.md)
tr/komut-satiri.html sayfasına çevrilir, eski adreslere yönlendirme
sayfaları ve docs/index.html dil yönlendirmesi yazılır.

Kullanım: python3 docs/_araclar/uret.py
Yeni dil eklemek: DILLER ve MENU sözlüğüne dili ekleyin, docs/_kaynak/<dil>/
altına aynı adlı parçaları koyun.
"""
from __future__ import annotations

import html
import re
from pathlib import Path

DOCS = Path(__file__).resolve().parent.parent
KOK = DOCS.parent
KAYNAK = DOCS / "_kaynak"
KILAVUZ = KOK / "kmp" / "cli" / "src" / "main" / "resources" / "kilavuz.md"

# Dil kodu -> (yerel ad, yön). Yalnız kaynağı olan diller üretilir.
DILLER = {
    "tr": ("Türkçe", "ltr"),
    "en": ("English", "ltr"),
    "ar": ("العربية", "rtl"),
}

METIN = {
    "tr": {
        "atla": "İçeriğe atla",
        "dil": "Dil",
        "menu": "Belge menüsü",
        "menu_ac": "Menü",
        "onceki": "Önceki",
        "sonraki": "Sonraki",
        "alt": "Tefsir Defteri belgeleri. Uygulama GPL-3.0 lisanslıdır. "
               '<a href="https://github.com/vktx71/tefsir-defteri">Kaynak kodu</a>',
        "yonlendirme": "Bu sayfa taşındı. Yeni adres:",
    },
}

# Menü: (grup başlığı, [(sayfa, etiket), ...]). Sıra sayfa geçişini de belirler.
MENU = {
    "tr": [
        ("Başlarken", [
            ("index", "Ana sayfa"),
            ("indir", "İndirme ve kurulum"),
            ("ilk-adimlar", "İlk adımlar"),
            ("sihirbaz", "Yeni defter sihirbazı"),
        ]),
        ("Okuma", [
            ("indirme", "İndirme ve durum"),
            ("okuma", "Okuma ekranı"),
            ("coklu-okuma", "Çoklu okuma"),
            ("agac", "Ağaç ve menüler"),
        ]),
        ("Defter", [
            ("tefsirler", "Tefsirler"),
            ("yonlendirme", "Yönlendirmeler"),
            ("disa-aktarma", "Dışa aktarma"),
            ("hizli-belge", "Hızlı Belge"),
        ]),
        ("Uygulama", [
            ("ayarlar", "Ayarlar"),
            ("masaustu", "Masaüstü"),
            ("android", "Android"),
            ("kisayollar", "Klavye kısayolları"),
            ("komut-satiri", "Komut satırı"),
            ("gecis", "Python sürümünden geçiş"),
        ]),
        ("Yardım", [
            ("sss", "Sık sorulan sorular"),
            ("gizlilik", "Gizlilik"),
        ]),
    ],
}

# Eski adres (docs/ altına göre) -> yeni adres (docs/ altına göre).
YONLENDIRMELER = {
    "android.html": "tr/android.html",
    "cli-manual.html": "tr/komut-satiri.html",
    "sss.html": "tr/sss.html",
    "tefsirler.html": "tr/tefsirler.html",
    "ajanlar/index.html": "tr/komut-satiri.html",
    "nasil/index.html": "tr/index.html",
    "nasil/ayarlar.html": "tr/ayarlar.html",
    "nasil/ayet-tefsir.html": "tr/sihirbaz.html",
    "nasil/e-kitap.html": "tr/disa-aktarma.html",
    "nasil/ilk-proje.html": "tr/ilk-adimlar.html",
    "nasil/kapak.html": "tr/disa-aktarma.html#kapak",
    "nasil/kurulum.html": "tr/indir.html",
    "nasil/okuma-paneli.html": "tr/okuma.html",
    "nasil/yedek.html": "tr/sss.html#yedek",
    "nasil/yonlendirmeler.html": "tr/yonlendirme.html",
}

BASLIK_DESENI = re.compile(r"<!--\s*baslik:\s*(.*?)\s*\|\s*ozet:\s*(.*?)\s*-->")


def satir_ici(metin: str) -> str:
    """Markdown satır içi biçimleri: `kod`, **kalın**."""
    parcalar = re.split(r"(`[^`]+`)", metin)
    sonuc = []
    for p in parcalar:
        if p.startswith("`") and p.endswith("`") and len(p) > 1:
            sonuc.append("<code>" + html.escape(p[1:-1], quote=False) + "</code>")
        else:
            p = html.escape(p, quote=False)
            p = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", p)
            sonuc.append(p)
    return "".join(sonuc)


def kimlik(baslik: str) -> str:
    tablo = str.maketrans("çğıöşüâîûÇĞİÖŞÜ", "cgiosuaiuCGIOSU")
    k = baslik.translate(tablo).lower()
    k = re.sub(r"[^a-z0-9]+", "-", k).strip("-")
    return k or "bolum"


def markdown_cevir(md: str) -> tuple[str, list[tuple[str, str]]]:
    """Kılavuzdaki sade Markdown'u HTML'e çevirir; (html, içindekiler)."""
    satirlar = md.splitlines()
    cikti: list[str] = []
    icindekiler: list[tuple[str, str]] = []
    paragraf: list[str] = []
    liste: list[str] = []
    kod: list[str] = []

    def paragrafi_bosalt():
        if paragraf:
            cikti.append("<p>" + satir_ici(" ".join(paragraf)) + "</p>")
            paragraf.clear()

    def listeyi_bosalt():
        if liste:
            cikti.append("<ul>")
            cikti.extend("  <li>" + satir_ici(o) + "</li>" for o in liste)
            cikti.append("</ul>")
            liste.clear()

    def kodu_bosalt():
        if kod:
            while kod and not kod[-1].strip():
                kod.pop()
            cikti.append("<pre><code>" + html.escape("\n".join(kod), quote=False) + "</code></pre>")
            kod.clear()

    for s in satirlar:
        if s.startswith("    ") or (kod and not s.strip()):
            paragrafi_bosalt()
            listeyi_bosalt()
            kod.append(s[4:])
            continue
        kodu_bosalt()
        if not s.strip():
            paragrafi_bosalt()
            listeyi_bosalt()
            continue
        m = re.match(r"^(#{1,3})\s+(.*)$", s)
        if m:
            paragrafi_bosalt()
            listeyi_bosalt()
            seviye = len(m.group(1))
            if seviye == 1:
                continue  # sayfa başlığı ayrıca yazılır
            metin = m.group(2)
            k = kimlik(metin)
            if seviye == 2:
                icindekiler.append((k, metin))
            cikti.append(f'<h{seviye} id="{k}">{satir_ici(metin)}</h{seviye}>')
            continue
        if s.startswith("- "):
            paragrafi_bosalt()
            liste.append(s[2:])
            continue
        if liste and s.startswith("  "):
            liste[-1] += " " + s.strip()
            continue
        listeyi_bosalt()
        paragraf.append(s.strip())
    kodu_bosalt()
    paragrafi_bosalt()
    listeyi_bosalt()
    return "\n".join(cikti), icindekiler


def kilavuz_parcasi() -> str:
    govde, icindekiler = markdown_cevir(KILAVUZ.read_text(encoding="utf-8"))
    on = (KAYNAK / "tr" / "_komut-satiri-giris.html").read_text(encoding="utf-8")
    ic = "\n".join(f'  <li><a href="#{k}">{html.escape(b)}</a></li>' for k, b in icindekiler)
    return (
        on
        + '\n<nav aria-label="Kılavuzun bölümleri"><h2 id="bolumler">Kılavuzun bölümleri</h2>\n<ul>\n'
        + ic
        + "\n</ul></nav>\n"
        + "<!-- Aşağısı kmp/cli/src/main/resources/kilavuz.md dosyasından üretilir. -->\n"
        + govde
    )


def dil_secici(dil: str, sayfa: str) -> str:
    oge = []
    for kod, (ad, _) in DILLER.items():
        if not (KAYNAK / kod).is_dir():
            continue
        if kod == dil:
            oge.append(f'<li><a href="{sayfa}.html" lang="{kod}" aria-current="page">{ad}</a></li>')
        else:
            oge.append(f'<li><a href="../{kod}/{sayfa}.html" lang="{kod}" hreflang="{kod}">{ad}</a></li>')
    m = METIN[dil]
    return f'<nav class="dil-secici" aria-label="{m["dil"]}"><ul>{"".join(oge)}</ul></nav>'


def menu_html(dil: str, sayfa: str) -> str:
    m = METIN[dil]
    parcalar = [f'<nav class="menu" aria-label="{m["menu"]}"><details open><summary>{m["menu_ac"]}</summary>']
    for grup, ogeler in MENU[dil]:
        parcalar.append(f"<h2>{html.escape(grup)}</h2><ul>")
        for ad, etiket in ogeler:
            akim = ' aria-current="page"' if ad == sayfa else ""
            parcalar.append(f'<li><a href="{ad}.html"{akim}>{html.escape(etiket)}</a></li>')
        parcalar.append("</ul>")
    parcalar.append("</details></nav>")
    return "\n".join(parcalar)


def sayfa_gecisi(dil: str, sayfa: str) -> str:
    sira = [ad for _, ogeler in MENU[dil] for ad, _ in ogeler]
    etiket = {ad: e for _, ogeler in MENU[dil] for ad, e in ogeler}
    i = sira.index(sayfa)
    m = METIN[dil]
    sol = f'<a href="{sira[i-1]}.html" rel="prev">{m["onceki"]}: {etiket[sira[i-1]]}</a>' if i > 0 else "<span></span>"
    sag = f'<a href="{sira[i+1]}.html" rel="next">{m["sonraki"]}: {etiket[sira[i+1]]}</a>' if i + 1 < len(sira) else "<span></span>"
    return f'<nav class="sayfa-gecis" aria-label="{m["onceki"]} / {m["sonraki"]}">{sol}{sag}</nav>'


def sayfa_yaz(dil: str, sayfa: str, baslik: str, ozet: str, govde: str) -> None:
    yon = DILLER[dil][1]
    m = METIN[dil]
    tam_baslik = "Tefsir Defteri" if sayfa == "index" else f"{baslik} · Tefsir Defteri"
    alternatifler = "\n".join(
        f'<link rel="alternate" hreflang="{kod}" href="../{kod}/{sayfa}.html">'
        for kod in DILLER if (KAYNAK / kod).is_dir()
    )
    metin = f"""<!doctype html>
<html lang="{dil}" dir="{yon}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{html.escape(tam_baslik)}</title>
<meta name="description" content="{html.escape(ozet)}">
<link rel="stylesheet" href="../assets/stil.css">
{alternatifler}
</head>
<body>
<a class="atla" href="#icerik">{m["atla"]}</a>
<header class="ust"><div class="ust-ic">
<a class="marka" href="index.html">Tefsir Defteri</a>
{dil_secici(dil, sayfa)}
</div></header>
<div class="govde">
{menu_html(dil, sayfa)}
<main id="icerik" tabindex="-1">
<!-- Bu dosya docs/_araclar/uret.py ile üretilir; docs/_kaynak altındaki parçayı düzenleyin. -->
{govde.strip()}
{sayfa_gecisi(dil, sayfa)}
</main>
</div>
<footer class="alt"><p>{m["alt"]}</p></footer>
</body>
</html>
"""
    hedef = DOCS / dil / f"{sayfa}.html"
    hedef.parent.mkdir(parents=True, exist_ok=True)
    hedef.write_text(metin, encoding="utf-8")


def yonlendirme_yaz(eski: str, yeni: str) -> None:
    hedef = DOCS / eski
    derinlik = eski.count("/")
    goreli = "../" * derinlik + yeni
    m = METIN["tr"]
    metin = f"""<!doctype html>
<html lang="tr">
<head>
<meta charset="utf-8">
<title>Taşındı · Tefsir Defteri</title>
<meta http-equiv="refresh" content="0; url={goreli}">
<link rel="canonical" href="{goreli}">
<meta name="robots" content="noindex">
</head>
<body>
<p>{m["yonlendirme"]} <a href="{goreli}">{goreli}</a></p>
</body>
</html>
"""
    hedef.parent.mkdir(parents=True, exist_ok=True)
    hedef.write_text(metin, encoding="utf-8")


def kok_index_yaz() -> None:
    diller = [k for k in DILLER if (KAYNAK / k).is_dir()]
    liste = "\n".join(
        f'<li><a href="{k}/index.html" lang="{k}" hreflang="{k}">{DILLER[k][0]}</a></li>' for k in diller
    )
    js_diller = ", ".join(f'"{k}"' for k in diller)
    metin = f"""<!doctype html>
<html lang="tr">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Tefsir Defteri</title>
<link rel="stylesheet" href="assets/stil.css">
<noscript><meta http-equiv="refresh" content="0; url=tr/index.html"></noscript>
<script>
(function () {{
  var diller = [{js_diller}];
  var tercih = (navigator.languages || [navigator.language || "tr"]);
  for (var i = 0; i < tercih.length; i++) {{
    var kod = String(tercih[i]).slice(0, 2).toLowerCase();
    if (diller.indexOf(kod) >= 0) {{ location.replace(kod + "/index.html"); return; }}
  }}
  location.replace("tr/index.html");
}})();
</script>
</head>
<body>
<main id="icerik" class="govde" style="display:block">
<h1>Tefsir Defteri</h1>
<p>Belge dilini seçin.</p>
<ul>
{liste}
</ul>
</main>
</body>
</html>
"""
    (DOCS / "index.html").write_text(metin, encoding="utf-8")


def main() -> None:
    for dil in DILLER:
        klasor = KAYNAK / dil
        if not klasor.is_dir():
            continue
        for _, ogeler in MENU[dil]:
            for sayfa, _ in ogeler:
                if sayfa == "komut-satiri" and dil == "tr":
                    ham = kilavuz_parcasi()
                else:
                    ham = (klasor / f"{sayfa}.html").read_text(encoding="utf-8")
                m = BASLIK_DESENI.search(ham.splitlines()[0])
                if not m:
                    raise SystemExit(f"{dil}/{sayfa}: ilk satırda baslik/ozet yorumu yok")
                govde = ham.split("\n", 1)[1]
                govde = govde.replace("<!--KATALOG-->", (klasor / "_katalog.html").read_text(encoding="utf-8")) \
                    if "<!--KATALOG-->" in govde else govde
                sayfa_yaz(dil, sayfa, m.group(1), m.group(2), govde)
    for eski, yeni in YONLENDIRMELER.items():
        yonlendirme_yaz(eski, yeni)
    kok_index_yaz()
    print("Belgeler üretildi.")


if __name__ == "__main__":
    main()
