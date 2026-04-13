"""Koyu tema için HTML içeriğindeki renkleri ayarla.

Strateji: HSL renk uzayında lightness (parlaklık) değerini
[MIN_L, 1.0] aralığına sıkıştır.

Formül: new_L = MIN_L + old_L * (1.0 - MIN_L)

Örnek (MIN_L=0.20):
  - Siyah (L=0.00) → L=0.20  (koyu gri, görünür)
  - Orta  (L=0.50) → L=0.60  (açık gri)
  - Beyaz (L=1.00) → L=1.00  (değişmez)

Bu sayede koyu temadaki koyu arka plan üzerinde hiçbir renk
MIN_L değerinin altına düşmez.
"""

import re
import colorsys
from bs4 import BeautifulSoup


# Tek geçişte hem hex hem rgb/rgba eşleştirmek için birleşik pattern
_COLOR_RE = re.compile(
    r'rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*(?:,\s*([\d.]+)\s*)?\)'
    r'|#([0-9a-fA-F]{6}|[0-9a-fA-F]{3})\b',
    re.IGNORECASE
)


def _remap(lightness: float, min_l: float) -> float:
    """Lightness değerini [min_l, 1.0] aralığına sıkıştır."""
    return min_l + lightness * (1.0 - min_l)


def _adjust_rgb(r: int, g: int, b: int, alpha: str | None, min_l: float) -> str:
    """RGB değerlerini ayarlayıp CSS rengi olarak döndür."""
    h, l, s = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
    new_l = _remap(l, min_l)
    nr, ng, nb = colorsys.hls_to_rgb(h, new_l, s)
    rr = round(nr * 255)
    gg = round(ng * 255)
    bb = round(nb * 255)
    if alpha is not None:
        return f'rgba({rr},{gg},{bb},{alpha})'
    return f'#{rr:02x}{gg:02x}{bb:02x}'


def _adjust_css_text(css: str, min_l: float) -> str:
    """CSS metni içindeki tüm renkleri tek geçişte ayarla."""
    def replacer(m: re.Match) -> str:
        if m.group(1) is not None:
            # rgb / rgba
            r, g, b = int(m.group(1)), int(m.group(2)), int(m.group(3))
            alpha = m.group(4)
            return _adjust_rgb(r, g, b, alpha, min_l)
        else:
            # hex #RGB veya #RRGGBB
            hex_str = m.group(5)
            if len(hex_str) == 3:
                hex_str = ''.join(c * 2 for c in hex_str)
            r = int(hex_str[0:2], 16)
            g = int(hex_str[2:4], 16)
            b = int(hex_str[4:6], 16)
            return _adjust_rgb(r, g, b, None, min_l)

    return _COLOR_RE.sub(replacer, css)


def adjust_html_colors(html: str, min_lightness: float = 0.20) -> str:
    """HTML içindeki inline style ve <style> bloklarındaki renkleri ayarla.

    Args:
        html: İşlenecek HTML string (tam sayfa veya parça olabilir).
        min_lightness: İzin verilen minimum lightness değeri (0.0-1.0).
                       Varsayılan 0.20 → koyu arka planda metin görünür olur.

    Returns:
        Renkleri ayarlanmış HTML string.
    """
    if not html or min_lightness <= 0:
        return html

    soup = BeautifulSoup(html, 'lxml')

    # 1) <style> bloklarını işle
    for style_tag in soup.find_all('style'):
        if style_tag.string:
            style_tag.string.replace_with(
                _adjust_css_text(style_tag.string, min_lightness)
            )

    # 2) Inline style özelliklerini işle
    for tag in soup.find_all(style=True):
        original = tag['style']
        adjusted = _adjust_css_text(original, min_lightness)
        if adjusted != original:
            tag['style'] = adjusted

    # 3) Eski usul color= özelliklerini işle (HTML4 attribute)
    for tag in soup.find_all(color=True):
        color_val = tag['color']
        temp = f'color:{color_val}'
        adjusted = _adjust_css_text(temp, min_lightness)
        new_val = adjusted.replace('color:', '', 1).strip()
        tag['color'] = new_val

    # Girdi genellikle tam sayfa değil HTML parçasıdır;
    # body varsa içeriğini, yoksa tümünü döndür
    body = soup.find('body')
    if body:
        # <style> etiketleri head'e taşınmış olabilir, geri al
        head = soup.find('head')
        result_parts = []
        if head:
            for style_tag in head.find_all('style'):
                result_parts.append(str(style_tag))
        result_parts.append(''.join(str(c) for c in body.children))
        return ''.join(result_parts)
    return str(soup)
