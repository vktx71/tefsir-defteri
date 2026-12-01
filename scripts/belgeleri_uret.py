#!/usr/bin/env python3
"""Sitedeki üretilen belge sayfalarını yazar.

- docs/tefsirler.html: config/tefsirler.json ve config/kaynaklar.json
  dosyalarından, dile göre bölümlü tefsir kataloğu.
- docs/cli-manual.html: docs/cli-manual.md dosyasının HTML biçimi.

Elle düzenlenmez; config ya da kılavuz değişince yeniden koşturulur:
    python3 scripts/belgeleri_uret.py
Dış kütüphane gerekmez. Markdown dönüştürücüsü yalnız kılavuzda geçen
yapıları (başlık, paragraf, liste, tablo, kod bloğu, çizgi) tanır.
"""

import html
import json
import re
import sys
from pathlib import Path

KOK = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(KOK))

from src.utils.text_utils import LANG_LABELS  # noqa: E402

DOCS = KOK / "docs"
DIL_SIRASI = ["tr", "ar", "en", "ur", "bn", "ru", "ku", "fa", "ps", "id"]

UST = """<!doctype html>
<html lang="tr">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>{baslik} — Tefsir Defteri</title>
  <link rel="stylesheet" href="stil.css">
</head>
<body>
  <a class="atla" href="#icerik">İçeriğe atla</a>
  <header>
    <p class="marka"><a href="index.html">Tefsir Defteri</a></p>
    <nav aria-label="Ana menü">
    <ul>
      <li><a href="index.html">Ana sayfa</a></li>
      <li><a href="nasil/index.html">Nasıl yapılır</a></li>
      <li><a href="sss.html">Sık sorulan sorular</a></li>
      <li><a href="android.html">Android</a></li>
      <li><a href="ajanlar/index.html">Ajanlar için</a></li>
      <li><a href="gizlilik.html">Gizlilik</a></li>
    </ul>
    </nav>
  </header>
  <main id="icerik" tabindex="-1">
<!-- Bu dosya scripts/belgeleri_uret.py ile üretilir; elle düzenlemeyin. -->
"""

ALT = """  </main>
  <footer><p>Tefsir Defteri, GPL-3.0 lisanslı özgür yazılımdır. <a href="https://github.com/vktx71/tefsir-defteri">Kaynak kod</a></p></footer>
</body>
</html>
"""

e = html.escape


def tefsir_katalogu() -> str:
    tefsirler = json.loads((KOK / "config/tefsirler.json").read_text("utf-8"))
    kaynaklar = json.loads((KOK / "config/kaynaklar.json").read_text("utf-8"))

    diller = {}
    for tid, t in sorted(tefsirler.items()):
        kaynak = kaynaklar.get(t["source_id"], {})
        if not kaynak.get("enabled", True):
            continue
        diller.setdefault(t["language"], []).append((tid, t, kaynak))
    sirali = sorted(diller, key=lambda d: (
        DIL_SIRASI.index(d) if d in DIL_SIRASI else 99, d))

    toplam = sum(len(v) for v in diller.values())
    p = [UST.format(baslik="Tefsir kataloğu"), "<h1>Tefsir kataloğu</h1>\n"]
    p.append(
        f"<p>Uygulamada tanımlı {toplam} tefsir, diline göre. Her satırda "
        "tefsirin adı, yazarı, metnin indirildiği kaynak ve komut satırında "
        "kullanılan kimlik (<code>--tafsirs</code>) vardır. Aynı liste "
        "uygulamada tefsir seçme listesinde, komut satırında "
        "<code>tefsir-defteri tafsirs</code> ile görünür.</p>\n")
    p.append('<nav aria-label="Diller"><ul>\n')
    for d in sirali:
        p.append(f'  <li><a href="#{d}">{e(LANG_LABELS.get(d, d))}</a> '
                 f'({len(diller[d])})</li>\n')
    p.append('  <li><a href="#ornek">Örnek: Bakara 255 için üç tefsir</a></li>\n')
    p.append("</ul></nav>\n")

    for d in sirali:
        ad = e(LANG_LABELS.get(d, d))
        p.append(f'<section aria-labelledby="{d}">\n<h2 id="{d}">{ad}</h2>\n')
        p.append(f"<table>\n<caption>{ad} tefsirler</caption>\n<thead><tr>"
                 '<th scope="col">Ad</th><th scope="col">Yazar</th>'
                 '<th scope="col">Kaynak</th><th scope="col">Kimlik</th>'
                 '<th scope="col">Not</th></tr></thead>\n<tbody>\n')
        for tid, t, kaynak in diller[d]:
            notlar = []
            if not t.get("complete", True):
                notlar.append("Eksik: her ayeti kapsamaz.")
            if t.get("note"):
                notlar.append(t["note"])
            p.append(
                f'<tr><th scope="row">{e(t["name"])}</th>'
                f'<td>{e(t.get("author", ""))}</td>'
                f'<td>{e(kaynak.get("name", t["source_id"]))}</td>'
                f'<td><code>{e(tid)}</code></td>'
                f'<td>{e(" ".join(notlar))}</td></tr>\n')
        p.append("</tbody>\n</table>\n</section>\n")

    ornek = [tefsirler[k]["name"] for k in ("001-001", "001-006", "001-011")]
    p.append(f"""<section aria-labelledby="ornek">
<h2 id="ornek">Örnek: Bakara 255 için üç tefsir</h2>
<p>Bakara suresinin 255. ayeti (Âyete'l-Kürsî) için {e(ornek[0])} (<code>001-001</code>),
{e(ornek[1])} (<code>001-006</code>) ve {e(ornek[2])} (<code>001-011</code>) ile proje
kurup EPUB almak. Proje adı "Ayetel Kursi" olsun.</p>
<p>Uygulamada: Dosya menüsünden "Yeni Proje..." seçin. Ayet Seçimi adımında
"Sure:" listesinden Bakara'yı seçip "Ayet no gir" kutusuna <code>255</code> yazın ve
yanındaki ✓ düğmesine basın. Tefsir Seçimi adımında yukarıdaki üç tefsiri işaretleyin.</p>
<p>Linux ya da macOS kabuğunda:</p>
<pre><code>tefsir-defteri new --name "Ayetel Kursi" --ayahs "2:255" \\
    --tafsirs "001-001,001-006,001-011"
tefsir-defteri export --project "Ayetel Kursi" --format epub</code></pre>
<p>Windows komut isteminde (cmd):</p>
<pre><code>set TD="%LOCALAPPDATA%\\Programs\\Tefsir Defteri\\tefsir-defteri-cli.exe"
%TD% new --name "Ayetel Kursi" --ayahs "2:255" --tafsirs "001-001,001-006,001-011"
%TD% export --project "Ayetel Kursi" --format epub</code></pre>
<p>Windows PowerShell'de:</p>
<pre><code>$td = "$env:LOCALAPPDATA\\Programs\\Tefsir Defteri\\tefsir-defteri-cli.exe"
&amp; $td new --name "Ayetel Kursi" --ayahs "2:255" --tafsirs "001-001,001-006,001-011"
&amp; $td export --project "Ayetel Kursi" --format epub</code></pre>
<p>E-kitap proje klasöründeki <code>exports</code> klasörüne yazılır. Ayrıntı:
<a href="cli-manual.html">komut satırı kılavuzu</a>.</p>
</section>
""")
    p.append(ALT)
    return "".join(p)


def _satir_ici(metin: str) -> str:
    parcalar = re.split(r"(`[^`]+`)", metin)
    cikti = []
    for parca in parcalar:
        if len(parca) > 1 and parca.startswith("`") and parca.endswith("`"):
            cikti.append(f"<code>{e(parca[1:-1])}</code>")
        else:
            s = e(parca, quote=False)
            s = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", s)
            s = re.sub(r"\[([^\]]+)\]\(([^)\s]+)\)", r'<a href="\2">\1</a>', s)
            cikti.append(s)
    return "".join(cikti)


def _kimlik(baslik: str, kullanilan: set) -> str:
    tablo = str.maketrans("çğıöşüâîûÇĞİÖŞÜÂÎÛ", "cgiosuaiuCGIOSUAIU")
    k = re.sub(r"[^a-z0-9]+", "-", baslik.translate(tablo).lower()).strip("-")
    k = k or "bolum"
    aday, n = k, 2
    while aday in kullanilan:
        aday, n = f"{k}-{n}", n + 1
    kullanilan.add(aday)
    return aday


def markdown_html(md: str) -> str:
    satirlar = md.splitlines()
    out, i, kimlikler = [], 0, set()
    baslik = "Komut satırı kılavuzu"
    while i < len(satirlar):
        s = satirlar[i]
        if s.startswith("```"):
            i += 1
            blok = []
            while i < len(satirlar) and not satirlar[i].startswith("```"):
                blok.append(satirlar[i])
                i += 1
            i += 1
            out.append(f"<pre><code>{e(chr(10).join(blok))}</code></pre>")
            continue
        m = re.match(r"^(#{1,6})\s+(.*)$", s)
        if m:
            seviye = len(m.group(1))
            if seviye == 1:
                baslik = m.group(2)
            k = _kimlik(m.group(2), kimlikler)
            out.append(f'<h{seviye} id="{k}">{_satir_ici(m.group(2))}</h{seviye}>')
            i += 1
            continue
        if re.match(r"^-{3,}\s*$", s):
            out.append("<hr>")
            i += 1
            continue
        if s.startswith("|"):
            tablo = []
            while i < len(satirlar) and satirlar[i].startswith("|"):
                tablo.append(satirlar[i])
                i += 1
            hucre = lambda r: [c.strip() for c in  # noqa: E731
                               re.split(r"(?<!\\)\|", r.strip().strip("|"))]
            bas = hucre(tablo[0])
            out.append("<table><thead><tr>" + "".join(
                f'<th scope="col">{_satir_ici(c)}</th>' for c in bas)
                + "</tr></thead><tbody>")
            for r in tablo[2:]:
                out.append("<tr>" + "".join(
                    f"<td>{_satir_ici(c.replace(chr(92) + '|', '|'))}</td>"
                    for c in hucre(r)) + "</tr>")
            out.append("</tbody></table>")
            continue
        m = re.match(r"^(-|\d+\.)\s+(.*)$", s)
        if m:
            etiket = "ul" if m.group(1) == "-" else "ol"
            ogeler = []
            while i < len(satirlar):
                m2 = re.match(r"^(-|\d+\.)\s+(.*)$", satirlar[i])
                if m2:
                    ogeler.append(m2.group(2))
                elif satirlar[i].startswith("  ") and satirlar[i].strip() and ogeler:
                    ogeler[-1] += " " + satirlar[i].strip()
                else:
                    break
                i += 1
            out.append(f"<{etiket}>" + "".join(
                f"<li>{_satir_ici(o)}</li>" for o in ogeler) + f"</{etiket}>")
            continue
        if not s.strip():
            i += 1
            continue
        paragraf = []
        while (i < len(satirlar) and satirlar[i].strip()
               and not re.match(r"^(```|#|\||-\s|-{3,}|\d+\.\s)", satirlar[i])):
            paragraf.append(satirlar[i].strip())
            i += 1
        out.append(f"<p>{_satir_ici(' '.join(paragraf))}</p>")
    return (UST.format(baslik=e(baslik))
            + '<p class="not">Bu sayfa <a href="cli-manual.md">cli-manual.md</a> '
            "dosyasından üretilir; aynı metni terminalde "
            "<code>tefsir-defteri manual</code> verir.</p>\n"
            + "\n".join(out) + "\n" + ALT)


def main():
    (DOCS / "tefsirler.html").write_text(tefsir_katalogu(), "utf-8")
    md = (DOCS / "cli-manual.md").read_text("utf-8")
    (DOCS / "cli-manual.html").write_text(markdown_html(md), "utf-8")
    print("Yazıldı: docs/tefsirler.html, docs/cli-manual.html")


if __name__ == "__main__":
    main()
