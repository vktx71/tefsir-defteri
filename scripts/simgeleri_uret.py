#!/usr/bin/env python3
"""Tefsir Defteri simgelerini tek kaynaktan üretir.

Kaynak: resources/io.github.vktx71.TefsirDefteri.svg
Gerekenler: rsvg-convert, ImageMagick (magick), DejaVu Sans yazı tipi.

    python3 scripts/simgeleri_uret.py            # bütün çıktılar
    python3 scripts/simgeleri_uret.py --onizleme # ayrıca ai-box/simge-onizleme.png

Çıktılar:
  kmp/desktopApp/simgeler/tefsir-defteri.png (256) ve .ico (16..256)
  packaging/windows/msix/Assets/*.png (Store boyutları)
  kmp/androidApp/src/main/res/drawable/ic_launcher_{foreground,background,monochrome}.xml
  docs/magaza/play/simge-512.png, docs/magaza/play/tanitim-1024x500.png
  docs/magaza/microsoft/simge-300.png
"""
from __future__ import annotations

import argparse
import math
import re
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

KOK = Path(__file__).resolve().parent.parent
KAYNAK = KOK / "resources/io.github.vktx71.TefsirDefteri.svg"
SVG_NS = "http://www.w3.org/2000/svg"
ET.register_namespace("", SVG_NS)

MASAUSTU = KOK / "kmp/desktopApp/simgeler"
MSIX = KOK / "packaging/windows/msix/Assets"
ANDROID_DRAWABLE = KOK / "kmp/androidApp/src/main/res/drawable"
PLAY = KOK / "docs/magaza/play"
MICROSOFT = KOK / "docs/magaza/microsoft"

# Uyarlanabilir simge: 108dp tuval, güvenli alan merkezde 66dp çap (33dp yarıçap).
# İçerik en uzak noktası bu yarıçapın içinde kalacak; küçük pay bırakılır.
ANDROID_GUVENLI_YARICAP = 31.0


def calistir(*komut: str) -> None:
    subprocess.run(komut, check=True)


def kaynak_metin() -> str:
    return KAYNAK.read_text(encoding="utf-8")


# --------------------------------------------------------------------------
# SVG türevleri
# --------------------------------------------------------------------------

ZEMIN_RE = re.compile(r'\s*<rect x="8" y="8" width="112" height="112" rx="26"[^>]*/>')


def tam_kare_svg() -> str:
    """Köşe yuvarlatmasız, kenara kadar yeşil zeminli türev (mağaza simgeleri)."""
    metin = kaynak_metin()
    zeminler = ZEMIN_RE.findall(metin)
    if len(zeminler) != 2:
        raise SystemExit("Kaynak SVG'de beklenen iki zemin dikdörtgeni bulunamadı")
    metin = ZEMIN_RE.sub("", metin)
    metin = metin.replace('viewBox="0 0 128 128"', 'viewBox="8 8 112 112"')
    zemin = '\n  <rect x="0" y="0" width="128" height="128" fill="url(#zemin)"/>'
    return metin.replace("</defs>", "</defs>" + zemin, 1)


def svg_yaz(metin: str, yol: Path) -> Path:
    yol.write_text(metin, encoding="utf-8")
    return yol


def png(svg: Path, cikti: Path, en: int, boy: int | None = None) -> None:
    cikti.parent.mkdir(parents=True, exist_ok=True)
    calistir("rsvg-convert", "-w", str(en), "-h", str(boy or en), "-o", str(cikti), str(svg))


def opak_yap(yol: Path, zemin: str = "#0d3b2c") -> None:
    """Saydamlığı kaldırır; 32 bit (RGBA kanalı tam opak) PNG bırakır."""
    calistir("magick", str(yol), "-background", zemin, "-alpha", "remove",
             "-alpha", "on", "-define", "png:color-type=6", "-strip", str(yol))


def ortala(kaynak: Path, cikti: Path, en: int, boy: int, ic: int) -> None:
    """Simgeyi saydam tuvalin ortasına `ic` piksel boyunda yerleştirir."""
    calistir("magick", "-size", f"{en}x{boy}", "xc:none",
             "(", str(kaynak), "-resize", f"{ic}x{ic}", ")",
             "-gravity", "center", "-composite", "-strip", str(cikti))


# --------------------------------------------------------------------------
# Masaüstü
# --------------------------------------------------------------------------

def masaustu(gecici: Path) -> None:
    png(KAYNAK, MASAUSTU / "tefsir-defteri.png", 256)
    parcalar = []
    for b in (16, 24, 32, 48, 64, 128, 256):
        p = gecici / f"ico-{b}.png"
        png(KAYNAK, p, b)
        parcalar.append(str(p))
    calistir("magick", *parcalar, "-strip", str(MASAUSTU / "tefsir-defteri.ico"))


# --------------------------------------------------------------------------
# Windows MSIX
# --------------------------------------------------------------------------

def msix(gecici: Path) -> None:
    for eski in MSIX.glob("*.png"):
        eski.unlink()
    MSIX.mkdir(parents=True, exist_ok=True)
    olcekler = (100, 125, 150, 200, 400)

    def kare(ad: str, taban: int, kaynak: Path = KAYNAK) -> None:
        png(kaynak, MSIX / f"{ad}.png", taban)  # nitelendirilmemiş (scale-100 karşılığı)
        for o in olcekler:
            png(kaynak, MSIX / f"{ad}.scale-{o}.png", round(taban * o / 100))

    kare("Square44x44Logo", 44)
    kare("Square71x71Logo", 71)
    kare("Square150x150Logo", 150)
    kare("Square310x310Logo", 310)
    kare("StoreLogo", 50)
    # Görev çubuğu / Başlat listesi: hedef boyutlar, plakalı ve plakasız.
    for b in (16, 24, 32, 48, 256):
        png(KAYNAK, MSIX / f"Square44x44Logo.targetsize-{b}.png", b)
        png(KAYNAK, MSIX / f"Square44x44Logo.targetsize-{b}_altform-unplated.png", b)
        png(KAYNAK, MSIX / f"Square44x44Logo.targetsize-{b}_altform-lightunplated.png", b)
    # Geniş döşeme: simge ortada, kenarlar saydam (döşeme rengi görünür).
    buyuk = gecici / "kaynak-1024.png"
    png(KAYNAK, buyuk, 1024)
    ortala(buyuk, MSIX / "Wide310x150Logo.png", 310, 150, 120)
    for o in olcekler:
        en, boy = round(310 * o / 100), round(150 * o / 100)
        ortala(buyuk, MSIX / f"Wide310x150Logo.scale-{o}.png", en, boy, round(120 * o / 100))
    # Microsoft Store sayfası için 300x300 (tam kare, opak).
    tam = svg_yaz(tam_kare_svg(), gecici / "tam-kare.svg")
    png(tam, MICROSOFT / "simge-300.png", 300)
    opak_yap(MICROSOFT / "simge-300.png")


# --------------------------------------------------------------------------
# Google Play
# --------------------------------------------------------------------------

TANITIM_SABLON = """<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink"
     width="1024" height="500" viewBox="0 0 1024 500">
  <defs>
    <linearGradient id="z" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0" stop-color="#1d6b52"/>
      <stop offset="1" stop-color="#0d3b2c"/>
    </linearGradient>
    <radialGradient id="isik" cx="0.24" cy="0.45" r="0.55">
      <stop offset="0" stop-color="#ffffff" stop-opacity="0.10"/>
      <stop offset="1" stop-color="#ffffff" stop-opacity="0"/>
    </radialGradient>
  </defs>
  <rect width="1024" height="500" fill="url(#z)"/>
  <rect width="1024" height="500" fill="url(#isik)"/>
  <image x="70" y="80" width="340" height="340" xlink:href="{simge}"/>
  <text x="452" y="236" font-family="DejaVu Sans" font-weight="bold" font-size="66"
        fill="#fbf6ea">Tefsir Defteri</text>
  <rect x="452" y="266" width="120" height="5" rx="2.5" fill="#f0cd77"/>
  <text x="452" y="328" font-family="DejaVu Sans" font-size="30"
        fill="#efe6d2">Tefsirlerden kendi derlemeni oluştur</text>
</svg>
"""


def play(gecici: Path) -> None:
    tam = svg_yaz(tam_kare_svg(), gecici / "tam-kare.svg")
    png(tam, PLAY / "simge-512.png", 512)
    opak_yap(PLAY / "simge-512.png")
    simge = gecici / "tanitim-simge.png"
    png(KAYNAK, simge, 680)
    sablon = svg_yaz(TANITIM_SABLON.replace("{simge}", simge.as_uri()), gecici / "tanitim.svg")
    png(sablon, PLAY / "tanitim-1024x500.png", 1024, 500)
    opak_yap(PLAY / "tanitim-1024x500.png")


# --------------------------------------------------------------------------
# Android: SVG alt kümesinden vector drawable dönüştürücü
# --------------------------------------------------------------------------

def _ad(el: ET.Element) -> str:
    return el.tag.split("}")[-1]


def _sayi(el: ET.Element, ad: str, vars: float = 0.0) -> float:
    return float(el.get(ad, vars))


def _rect_yolu(x: float, y: float, w: float, h: float, r: float) -> str:
    r = min(r, w / 2, h / 2)
    if r <= 0:
        return f"M{x:g},{y:g}h{w:g}v{h:g}h{-w:g}z"
    return (f"M{x + r:g},{y:g}h{w - 2 * r:g}a{r:g},{r:g} 0 0 1 {r:g},{r:g}"
            f"v{h - 2 * r:g}a{r:g},{r:g} 0 0 1 {-r:g},{r:g}h{-(w - 2 * r):g}"
            f"a{r:g},{r:g} 0 0 1 {-r:g},{-r:g}v{-(h - 2 * r):g}a{r:g},{r:g} 0 0 1 {r:g},{-r:g}z")


def _sinir_kutusu(d: str) -> tuple[float, float, float, float]:
    """Yalnız mutlak komutlu yollar için yaklaşık sınır kutusu (gradyan için yeterli)."""
    sayilar = [float(s) for s in re.findall(r"-?\d*\.?\d+", d)]
    xs, ys = sayilar[0::2], sayilar[1::2]
    return min(xs), min(ys), max(xs), max(ys)


def _renk(deger: str, opaklik: float) -> str:
    deger = deger.lstrip("#")
    a = max(0, min(255, round(opaklik * 255)))
    return f"#{a:02X}{deger.upper()}"


class VectorYazici:
    def __init__(self, gradyanlar: dict[str, ET.Element], tek_renk: bool):
        self.gradyanlar = gradyanlar
        self.tek_renk = tek_renk
        self.satirlar: list[str] = []
        self.en_uzak: list[tuple[float, float]] = []  # dönüşüm öncesi noktalar (güvenli alan denetimi)

    def _gradyan(self, kimlik: str, kutu: tuple[float, float, float, float], girinti: str) -> str:
        g = self.gradyanlar[kimlik]
        x0, y0, x1, y1 = kutu
        sx = x0 + _sayi(g, "x1") * (x1 - x0)
        sy = y0 + _sayi(g, "y1") * (y1 - y0)
        ex = x0 + _sayi(g, "x2", 1) * (x1 - x0)
        ey = y0 + _sayi(g, "y2") * (y1 - y0)
        duraklar = "".join(
            f'\n{girinti}        <item android:offset="{d.get("offset")}" android:color="{_renk(d.get("stop-color"), 1)}"/>'
            for d in g)
        return (f'\n{girinti}    <aapt:attr name="android:fillColor">'
                f'\n{girinti}      <gradient android:type="linear" android:startX="{sx:g}" android:startY="{sy:g}"'
                f' android:endX="{ex:g}" android:endY="{ey:g}">{duraklar}'
                f'\n{girinti}      </gradient>\n{girinti}    </aapt:attr>')

    def yol(self, d: str, stil: dict[str, str], girinti: str, kutu=None) -> None:
        opak = float(stil.get("opacity", 1))
        dolgu = stil.get("fill", "#000000")
        cizgi = stil.get("stroke")
        attr = [f'android:pathData="{d}"']
        icerik = ""
        if self.tek_renk:
            # Temalı simge: yalnız alfa önemlidir. Sayfalar kontur, satırlar ve kalem dolu.
            if cizgi and cizgi != "none" and dolgu in ("none", "#000000"):
                attr += ['android:strokeColor="#FFFFFFFF"',
                         f'android:strokeWidth="{stil.get("stroke-width", "1")}"',
                         'android:strokeLineCap="round"']
            elif stil.get("_sayfa"):
                attr += ['android:strokeColor="#FFFFFFFF"', 'android:strokeWidth="3"',
                         'android:strokeLineJoin="round"']
            elif dolgu != "none" and float(stil.get("fill-opacity", 1)) >= 0.9:
                attr.append('android:fillColor="#FFFFFFFF"')
            else:
                return
        else:
            if dolgu.startswith("url(#"):
                icerik = self._gradyan(dolgu[5:-1], kutu or _sinir_kutusu(d), girinti)
            elif dolgu != "none":
                attr.append(f'android:fillColor="{_renk(dolgu, opak * float(stil.get("fill-opacity", 1)))}"')
            if cizgi and cizgi != "none":
                attr += [f'android:strokeColor="{_renk(cizgi, opak * float(stil.get("stroke-opacity", 1)))}"',
                         f'android:strokeWidth="{stil.get("stroke-width", "1")}"']
                if stil.get("stroke-linecap"):
                    attr.append(f'android:strokeLineCap="{stil["stroke-linecap"]}"')
        bas = f"{girinti}<path"
        ayr = f"\n{girinti}    "
        if icerik:
            self.satirlar.append(f'{bas}{ayr}{ayr.join(attr)}>{icerik}\n{girinti}</path>')
        else:
            self.satirlar.append(f'{bas}{ayr}{ayr.join(attr)} />')

    def dugum(self, el: ET.Element, stil: dict[str, str], girinti: str, donus) -> None:
        ad = _ad(el)
        yeni = dict(stil)
        for k in ("fill", "stroke", "stroke-width", "stroke-linecap", "stroke-opacity", "fill-opacity", "opacity"):
            if el.get(k) is not None:
                yeni[k] = el.get(k)
        if ad == "g":
            t = el.get("transform")
            if t:
                m = re.fullmatch(r"rotate\(([-\d.]+) ([-\d.]+) ([-\d.]+)\)", t.strip())
                if not m:
                    raise SystemExit(f"Desteklenmeyen dönüşüm: {t}")
                a, cx, cy = map(float, m.groups())
                self.satirlar.append(f'{girinti}<group android:rotation="{a:g}" android:pivotX="{cx:g}" android:pivotY="{cy:g}">')
                ic_donus = lambda x, y, a=a, cx=cx, cy=cy: _dondur(x, y, a, cx, cy)
                for c in el:
                    self.dugum(c, yeni, girinti + "    ", ic_donus)
                self.satirlar.append(f"{girinti}</group>")
            else:
                for c in el:
                    self.dugum(c, yeni, girinti, donus)
            return
        if ad == "rect":
            x, y, w, h = (_sayi(el, k) for k in ("x", "y", "width", "height"))
            d = _rect_yolu(x, y, w, h, _sayi(el, "rx"))
            noktalar = [(x, y), (x + w, y), (x, y + h), (x + w, y + h)]
            kutu = (x, y, x + w, y + h)
        elif ad == "line":
            x1, y1, x2, y2 = (_sayi(el, k) for k in ("x1", "y1", "x2", "y2"))
            d = f"M{x1:g},{y1:g} L{x2:g},{y2:g}"
            noktalar = [(x1, y1), (x2, y2)]
            yeni["fill"] = "none"
        elif ad == "path":
            d = el.get("d")
            s = [float(v) for v in re.findall(r"-?\d*\.?\d+", d)]
            noktalar = list(zip(s[0::2], s[1::2]))
            # Sayfa yolları (kapalı, krem dolgulu) temalı simgede kontur olur.
            if (yeni.get("fill") or "").startswith("url(#sayfa"):
                yeni["_sayfa"] = "1"
        else:
            return
        if ad != "rect":
            kutu = None
        self.en_uzak += [donus(*n) for n in noktalar]
        self.yol(d, yeni, girinti, kutu)


def _dondur(x: float, y: float, a: float, cx: float, cy: float) -> tuple[float, float]:
    r = math.radians(a)
    dx, dy = x - cx, y - cy
    return cx + dx * math.cos(r) - dy * math.sin(r), cy + dx * math.sin(r) + dy * math.cos(r)


def android_vektor(tek_renk: bool) -> tuple[str, float]:
    kok = ET.fromstring(kaynak_metin())
    gradyanlar = {g.get("id"): g for g in kok.iter(f"{{{SVG_NS}}}linearGradient")}
    yazici = VectorYazici(gradyanlar, tek_renk)
    girinti = "        "
    for el in kok:
        if _ad(el) in ("title", "defs"):
            continue
        if _ad(el) == "rect" and el.get("width") == "112":  # zemin: ayrı katmanda
            continue
        yazici.dugum(el, {}, girinti, lambda x, y: (x, y))
    # Güvenli alan: içeriğin merkezini 54,54'e getir, en uzak noktayı yarıçapa sığdır.
    xs = [p[0] for p in yazici.en_uzak]
    ys = [p[1] for p in yazici.en_uzak]
    mx, my = (min(xs) + max(xs)) / 2, (min(ys) + max(ys)) / 2
    uzak = max(math.hypot(x - mx, y - my) for x, y in yazici.en_uzak)
    olcek = ANDROID_GUVENLI_YARICAP / uzak
    tx, ty = 54 - mx * olcek, 54 - my * olcek
    govde = "\n".join(yazici.satirlar)
    tur = "temalı simge (Android 13+), yalnız alfa kullanılır" if tek_renk else "ön plan: açık defter ve kamış kalem"
    xml = f"""<?xml version="1.0" encoding="utf-8"?>
<!-- ÜRETİLMİŞ DOSYA: scripts/simgeleri_uret.py, kaynak resources/io.github.vktx71.TefsirDefteri.svg.
     Elle düzenlemeyin. Uyarlanabilir simge {tur}. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <group
        android:translateX="{tx:.3f}"
        android:translateY="{ty:.3f}"
        android:scaleX="{olcek:.4f}"
        android:scaleY="{olcek:.4f}">
{govde}
    </group>
</vector>
"""
    return xml, uzak * olcek


ANDROID_ZEMIN = """<?xml version="1.0" encoding="utf-8"?>
<!-- ÜRETİLMİŞ DOSYA: scripts/simgeleri_uret.py. Kaynak SVG'deki "zemin" geçişi. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient android:type="linear" android:startX="54" android:startY="0"
                android:endX="54" android:endY="108">
{duraklar}
            </gradient>
        </aapt:attr>
    </path>
</vector>
"""


def android() -> None:
    kok = ET.fromstring(kaynak_metin())
    zemin = next(g for g in kok.iter(f"{{{SVG_NS}}}linearGradient") if g.get("id") == "zemin")
    duraklar = "\n".join(
        f'                <item android:offset="{d.get("offset")}" android:color="{_renk(d.get("stop-color"), 1)}"/>'
        for d in zemin)
    (ANDROID_DRAWABLE / "ic_launcher_background.xml").write_text(
        ANDROID_ZEMIN.replace("{duraklar}", duraklar), encoding="utf-8")
    for tek, ad in ((False, "ic_launcher_foreground.xml"), (True, "ic_launcher_monochrome.xml")):
        xml, yaricap = android_vektor(tek)
        if yaricap > 33:
            raise SystemExit(f"{ad}: içerik güvenli alanı aşıyor ({yaricap:.1f}dp)")
        (ANDROID_DRAWABLE / ad).write_text(xml, encoding="utf-8")
    print(f"Android ön plan en uzak nokta yarıçapı: {yaricap:.2f}dp (sınır 33dp)")


# --------------------------------------------------------------------------
# Önizleme: vector drawable'ları SVG'ye geri çevirip maskelerle render eder
# --------------------------------------------------------------------------

def vektor_svg(xml_yol: Path) -> str:
    """Bu betiğin ürettiği vector drawable alt kümesini SVG'ye çevirir (önizleme)."""
    A = "{http://schemas.android.com/apk/res/android}"
    kok = ET.parse(xml_yol).getroot()
    sayac = [0]
    defs: list[str] = []

    def renk(c: str) -> tuple[str, float]:
        c = c.lstrip("#")
        return "#" + c[2:], int(c[:2], 16) / 255

    def gez(el) -> str:
        ad = el.tag
        if ad == "group":
            t = []
            if el.get(A + "translateX"):
                t.append(f"translate({el.get(A + 'translateX')} {el.get(A + 'translateY')})")
            if el.get(A + "scaleX"):
                t.append(f"scale({el.get(A + 'scaleX')} {el.get(A + 'scaleY')})")
            if el.get(A + "rotation"):
                t.append(f"rotate({el.get(A + 'rotation')} {el.get(A + 'pivotX')} {el.get(A + 'pivotY')})")
            return f'<g transform="{" ".join(t)}">' + "".join(gez(c) for c in el) + "</g>"
        if ad == "path":
            a = [f'd="{el.get(A + "pathData")}"']
            dolgu = "none"
            if el.get(A + "fillColor"):
                r, o = renk(el.get(A + "fillColor"))
                dolgu = r
                a.append(f'fill-opacity="{o:.3f}"')
            for c in el.iter("gradient"):
                sayac[0] += 1
                gid = f"g{sayac[0]}"
                st = "".join(f'<stop offset="{i.get(A + "offset")}" stop-color="{renk(i.get(A + "color"))[0]}"/>' for i in c)
                defs.append(f'<linearGradient id="{gid}" gradientUnits="userSpaceOnUse" x1="{c.get(A + "startX")}" '
                            f'y1="{c.get(A + "startY")}" x2="{c.get(A + "endX")}" y2="{c.get(A + "endY")}">{st}</linearGradient>')
                dolgu = f"url(#{gid})"
            a.append(f'fill="{dolgu}"')
            if el.get(A + "strokeColor"):
                r, o = renk(el.get(A + "strokeColor"))
                a += [f'stroke="{r}"', f'stroke-opacity="{o:.3f}"', f'stroke-width="{el.get(A + "strokeWidth")}"',
                      f'stroke-linecap="{el.get(A + "strokeLineCap", "butt")}"',
                      f'stroke-linejoin="{el.get(A + "strokeLineJoin", "miter")}"']
            return "<path " + " ".join(a) + "/>"
        return ""

    govde = "".join(gez(c) for c in kok)
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108"><defs>{"".join(defs)}</defs>{govde}</svg>'


def onizleme(gecici: Path) -> None:
    r = 216  # 108dp x2
    on = svg_yaz(vektor_svg(ANDROID_DRAWABLE / "ic_launcher_foreground.xml"), gecici / "on.svg")
    zm = svg_yaz(vektor_svg(ANDROID_DRAWABLE / "ic_launcher_background.xml"), gecici / "zm.svg")
    mono = svg_yaz(vektor_svg(ANDROID_DRAWABLE / "ic_launcher_monochrome.xml"), gecici / "mono.svg")
    for s, p in ((on, "on.png"), (zm, "zm.png"), (mono, "mono.png")):
        png(s, gecici / p, r)
    katman = gecici / "katman.png"
    calistir("magick", str(gecici / "zm.png"), str(gecici / "on.png"), "-composite", str(katman))
    # Güvenli alan çemberi (66dp) çizili ham katman
    calistir("magick", str(katman), "-fill", "none", "-stroke", "#ff4040", "-strokewidth", "2",
             "-draw", f"circle {r/2},{r/2} {r/2},{r/2 - 66}", str(gecici / "a-guvenli.png"))

    def maskele(cikti: str, cizim: str, girdi: Path = katman) -> None:
        maske = gecici / f"m-{cikti}"
        calistir("magick", "-size", f"{r}x{r}", "xc:black", "-fill", "white", "-draw", cizim, str(maske))
        # Başlatıcılar 108dp tuvalin ortadaki 72dp'sini gösterir.
        calistir("magick", str(girdi), str(maske), "-alpha", "off", "-compose", "CopyOpacity", "-composite",
                 "-gravity", "center", "-crop", "144x144+0+0", "+repage", str(gecici / cikti))

    maskele("a-daire.png", f"circle {r/2},{r/2} {r/2},{r/2 - 72}")
    maskele("a-yuvarlakkare.png", "roundrectangle 36,36 179,179 40,40")
    maskele("a-damla.png", "roundrectangle 36,36 179,179 72,72")
    # Temalı simge: açık zemin üstünde koyu tint
    tema = gecici / "tema.png"
    calistir("magick", "-size", f"{r}x{r}", "xc:#d7e8de", "(", str(gecici / "mono.png"), "-fill", "#1b4d3b",
             "-colorize", "100", ")", "-composite", str(tema))
    maskele("a-tema.png", f"circle {r/2},{r/2} {r/2},{r/2 - 72}", tema)

    parcalar = [
        (KAYNAK, "Kaynak SVG"),
        (MASAUSTU / "tefsir-defteri.png", "Masaüstü PNG 256"),
        (gecici / "a-guvenli.png", "Android katman + 66dp"),
        (gecici / "a-daire.png", "Android daire"),
        (gecici / "a-yuvarlakkare.png", "Android yuvarlak kare"),
        (gecici / "a-damla.png", "Android yumuşak"),
        (gecici / "a-tema.png", "Android temalı"),
        (PLAY / "simge-512.png", "Play 512"),
        (MICROSOFT / "simge-300.png", "Microsoft 300"),
        (MSIX / "Square44x44Logo.targetsize-32_altform-unplated.png", "MSIX 44 ts-32"),
        (MSIX / "Square150x150Logo.scale-200.png", "MSIX 150 s200"),
        (MSIX / "Square310x310Logo.scale-100.png", "MSIX 310"),
    ]
    kareler = []
    for i, (yol, etiket) in enumerate(parcalar):
        k = gecici / f"k{i}.png"
        girdi = str(yol)
        if yol.suffix == ".svg":
            png(yol, gecici / "kaynak-200.png", 200)
            girdi = str(gecici / "kaynak-200.png")
        calistir("magick", "-size", "240x270", "xc:#f4f1ea",
                 "(", girdi, "-resize", "200x200", ")", "-gravity", "north", "-geometry", "+0+12", "-composite",
                 "-font", "DejaVu-Sans", "-pointsize", "15", "-fill", "#222", "-gravity", "south",
                 "-annotate", "+0+14", etiket, str(k))
        kareler.append(str(k))
    satir1 = gecici / "s1.png"
    calistir("magick", "montage", *kareler, "-tile", "6x", "-geometry", "+6+6", "-background", "#ddd8cc", str(satir1))
    genis = gecici / "genis.png"
    calistir("magick", str(MSIX / "Wide310x150Logo.scale-200.png"), "-background", "#0d3b2c", "-flatten",
             "-resize", "400x", str(genis))
    alt = gecici / "s2.png"
    calistir("magick", "(", str(PLAY / "tanitim-1024x500.png"), "-resize", "800x", ")",
             "(", str(genis), ")", "-background", "#ddd8cc", "-gravity", "center", "-splice", "0x0",
             "+append", str(alt))
    hedef = KOK / "ai-box/simge-onizleme.png"
    calistir("magick", str(satir1), str(alt), "-background", "#ddd8cc", "-gravity", "center",
             "-append", "-bordercolor", "#ddd8cc", "-border", "12", str(hedef))
    print(f"Önizleme: {hedef.relative_to(KOK)}")


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--onizleme", action="store_true", help="ai-box/simge-onizleme.png kolajını da üret")
    args = ap.parse_args()
    for arac in ("rsvg-convert", "magick"):
        if not shutil.which(arac):
            print(f"Gerekli araç yok: {arac}", file=sys.stderr)
            return 1
    with tempfile.TemporaryDirectory() as g:
        gecici = Path(g)
        masaustu(gecici)
        msix(gecici)
        play(gecici)
        android()
        if args.onizleme:
            onizleme(gecici)
    return 0


if __name__ == "__main__":
    sys.exit(main())
