"""Koyu tema için HTML içeriğindeki renkleri ayarla.

Strateji: HSL renk uzayında lightness (parlaklık) değerini
özelliğin türüne göre iki yönde sıkıştır:

- Yazı renkleri (color, border-color vb.):
  [MIN_L, 1.0] aralığına AÇIKLAŞTIRILIR.
  Formül: new_L = MIN_L + old_L * (1.0 - MIN_L)
  Örnek (MIN_L=0.65): siyah → açık gri, beyaz → beyaz.

- Arka plan renkleri (background, background-color, bgcolor):
  [0.0, MAX_BG_L] aralığına KOYULAŞTIRILIR.
  Formül: new_L = old_L * MAX_BG_L
  Örnek (MAX_BG_L=0.30): beyaz → koyu gri, siyah → siyah.

Böylece koyu temada hem koyu yazılar görünür hale gelir hem de
kaynaktan gelen açık zeminler, açıklaştırılmış yazıları yutmaz.
Renk ayarı yalnızca gerçekten bir renk değiştiğinde uygulanır;
renk içermeyen CSS bildirimleri olduğu gibi bırakılır.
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

# CSS isimli renklerin RGB karşılıkları (147 standart renk + yaygın kullanılanlar)
_CSS_NAMED_COLORS: dict[str, tuple[int, int, int]] = {
    "aliceblue": (240, 248, 255), "antiquewhite": (250, 235, 215),
    "aqua": (0, 255, 255), "aquamarine": (127, 255, 212),
    "azure": (240, 255, 255), "beige": (245, 245, 220),
    "bisque": (255, 228, 196), "black": (0, 0, 0),
    "blanchedalmond": (255, 235, 205), "blue": (0, 0, 255),
    "blueviolet": (138, 43, 226), "brown": (165, 42, 42),
    "burlywood": (222, 184, 135), "cadetblue": (95, 158, 160),
    "chartreuse": (127, 255, 0), "chocolate": (210, 105, 30),
    "coral": (255, 127, 80), "cornflowerblue": (100, 149, 237),
    "cornsilk": (255, 248, 220), "crimson": (220, 20, 60),
    "cyan": (0, 255, 255), "darkblue": (0, 0, 139),
    "darkcyan": (0, 139, 139), "darkgoldenrod": (184, 134, 11),
    "darkgray": (169, 169, 169), "darkgrey": (169, 169, 169),
    "darkgreen": (0, 100, 0), "darkkhaki": (189, 183, 107),
    "darkmagenta": (139, 0, 139), "darkolivegreen": (85, 107, 47),
    "darkorange": (255, 140, 0), "darkorchid": (153, 50, 204),
    "darkred": (139, 0, 0), "darksalmon": (233, 150, 122),
    "darkseagreen": (143, 188, 143), "darkslateblue": (72, 61, 139),
    "darkslategray": (47, 79, 79), "darkslategrey": (47, 79, 79),
    "darkturquoise": (0, 206, 209), "darkviolet": (148, 0, 211),
    "deeppink": (255, 20, 147), "deepskyblue": (0, 191, 255),
    "dimgray": (105, 105, 105), "dimgrey": (105, 105, 105),
    "dodgerblue": (30, 144, 255), "firebrick": (178, 34, 34),
    "floralwhite": (255, 250, 240), "forestgreen": (34, 139, 34),
    "fuchsia": (255, 0, 255), "gainsboro": (220, 220, 220),
    "ghostwhite": (248, 248, 255), "gold": (255, 215, 0),
    "goldenrod": (218, 165, 32), "gray": (128, 128, 128),
    "grey": (128, 128, 128), "green": (0, 128, 0),
    "greenyellow": (173, 255, 47), "honeydew": (240, 255, 240),
    "hotpink": (255, 105, 180), "indianred": (205, 92, 92),
    "indigo": (75, 0, 130), "ivory": (255, 255, 240),
    "khaki": (240, 230, 140), "lavender": (230, 230, 250),
    "lavenderblush": (255, 240, 245), "lawngreen": (124, 252, 0),
    "lemonchiffon": (255, 250, 205), "lightblue": (173, 216, 230),
    "lightcoral": (240, 128, 128), "lightcyan": (224, 255, 255),
    "lightgoldenrodyellow": (250, 250, 210), "lightgray": (211, 211, 211),
    "lightgrey": (211, 211, 211), "lightgreen": (144, 238, 144),
    "lightpink": (255, 182, 193), "lightsalmon": (255, 160, 122),
    "lightseagreen": (32, 178, 170), "lightskyblue": (135, 206, 250),
    "lightslategray": (119, 136, 153), "lightslategrey": (119, 136, 153),
    "lightsteelblue": (176, 196, 222), "lightyellow": (255, 255, 224),
    "lime": (0, 255, 0), "limegreen": (50, 205, 50),
    "linen": (250, 240, 230), "magenta": (255, 0, 255),
    "maroon": (128, 0, 0), "mediumaquamarine": (102, 205, 170),
    "mediumblue": (0, 0, 205), "mediumorchid": (186, 85, 211),
    "mediumpurple": (147, 112, 219), "mediumseagreen": (60, 179, 113),
    "mediumslateblue": (123, 104, 238), "mediumspringgreen": (0, 250, 154),
    "mediumturquoise": (72, 209, 204), "mediumvioletred": (199, 21, 133),
    "midnightblue": (25, 25, 112), "mintcream": (245, 255, 250),
    "mistyrose": (255, 228, 225), "moccasin": (255, 228, 181),
    "navajowhite": (255, 222, 173), "navy": (0, 0, 128),
    "oldlace": (253, 245, 230), "olive": (128, 128, 0),
    "olivedrab": (107, 142, 35), "orange": (255, 165, 0),
    "orangered": (255, 69, 0), "orchid": (218, 112, 214),
    "palegoldenrod": (238, 232, 170), "palegreen": (152, 251, 152),
    "paleturquoise": (175, 238, 238), "palevioletred": (219, 112, 147),
    "papayawhip": (255, 239, 213), "peachpuff": (255, 218, 185),
    "peru": (205, 133, 63), "pink": (255, 192, 203),
    "plum": (221, 160, 221), "powderblue": (176, 224, 230),
    "purple": (128, 0, 128), "rebeccapurple": (102, 51, 153),
    "red": (255, 0, 0), "rosybrown": (188, 143, 143),
    "royalblue": (65, 105, 225), "saddlebrown": (139, 69, 19),
    "salmon": (250, 128, 114), "sandybrown": (244, 164, 96),
    "seagreen": (46, 139, 87), "seashell": (255, 245, 238),
    "sienna": (160, 82, 45), "silver": (192, 192, 192),
    "skyblue": (135, 206, 235), "slateblue": (106, 90, 205),
    "slategray": (112, 128, 144), "slategrey": (112, 128, 144),
    "snow": (255, 250, 250), "springgreen": (0, 255, 127),
    "steelblue": (70, 130, 180), "tan": (210, 180, 140),
    "teal": (0, 128, 128), "thistle": (216, 191, 216),
    "tomato": (255, 99, 71), "turquoise": (64, 224, 208),
    "violet": (238, 130, 238), "wheat": (245, 222, 179),
    "white": (255, 255, 255), "whitesmoke": (245, 245, 245),
    "yellow": (255, 255, 0), "yellowgreen": (154, 205, 50),
}


def _remap_fg(lightness: float, min_l: float) -> float:
    """Yazı rengi: lightness'ı [min_l, 1.0] aralığına sıkıştır."""
    return min_l + lightness * (1.0 - min_l)


def _remap_bg(lightness: float, max_l: float) -> float:
    """Arka plan rengi: lightness'ı [0.0, max_l] aralığına sıkıştır."""
    return lightness * max_l


def _adjust_rgb(r: int, g: int, b: int, alpha: str | None,
                limit: float, is_bg: bool) -> str:
    """RGB değerlerini ayarlayıp CSS rengi olarak döndür."""
    h, l, s = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
    new_l = _remap_bg(l, limit) if is_bg else _remap_fg(l, limit)
    nr, ng, nb = colorsys.hls_to_rgb(h, new_l, s)
    rr = round(nr * 255)
    gg = round(ng * 255)
    bb = round(nb * 255)
    if alpha is not None:
        return f'rgba({rr},{gg},{bb},{alpha})'
    return f'#{rr:02x}{gg:02x}{bb:02x}'


# CSS bildirimi: "özellik: değer" (değer ; veya blok sınırına kadar)
_DECL_RE = re.compile(r'([-a-zA-Z]+)(\s*:\s*)([^;{}]+)')

# Değer içindeki isimli renk adayları (yalnızca sözlükte olanlar değişir)
_WORD_RE = re.compile(r'\b[a-zA-Z]+\b')


def _adjust_color_value(value: str, limit: float, is_bg: bool) -> str:
    """Bir CSS değeri içindeki hex/rgb ve isimli renkleri ayarla."""
    def replacer(m: re.Match) -> str:
        if m.group(1) is not None:
            r, g, b = int(m.group(1)), int(m.group(2)), int(m.group(3))
            alpha = m.group(4)
            return _adjust_rgb(r, g, b, alpha, limit, is_bg)
        hex_str = m.group(5)
        if len(hex_str) == 3:
            hex_str = ''.join(c * 2 for c in hex_str)
        r = int(hex_str[0:2], 16)
        g = int(hex_str[2:4], 16)
        b = int(hex_str[4:6], 16)
        return _adjust_rgb(r, g, b, None, limit, is_bg)

    result = _COLOR_RE.sub(replacer, value)

    def named_replacer(m: re.Match) -> str:
        rgb = _CSS_NAMED_COLORS.get(m.group(0).lower())
        if rgb is None:
            return m.group(0)  # Renk adı değil (solid, url vb.), dokunma
        return _adjust_rgb(rgb[0], rgb[1], rgb[2], None, limit, is_bg)

    return _WORD_RE.sub(named_replacer, result)


def _adjust_css_text(css: str, min_l: float, max_bg_l: float) -> str:
    """CSS metnindeki renkleri özellik türüne göre ayarla.

    Arka plan özellikleri (background*) koyulaştırılır,
    diğer renk taşıyan özellikler açıklaştırılır.
    Renk içermeyen bildirimler (ve a:hover gibi seçiciler)
    olduğu gibi bırakılır.
    """
    def decl_replacer(m: re.Match) -> str:
        prop = m.group(1).lower()
        value = m.group(3)
        is_bg = prop.startswith('background')
        is_fg = (prop == 'color'
                 or prop.startswith(('border', 'outline', 'text-decoration',
                                     'column-rule'))
                 or prop in ('caret-color', 'text-shadow', 'box-shadow'))
        if not is_bg and not is_fg:
            return m.group(0)  # Renk taşımayan özellik (font-family vb.)
        limit = max_bg_l if is_bg else min_l
        new_value = _adjust_color_value(value, limit, is_bg)
        if new_value == value:
            return m.group(0)  # Renk yok, hiç dokunma
        return m.group(1) + m.group(2) + new_value

    return _DECL_RE.sub(decl_replacer, css)


def adjust_html_colors(html: str, min_lightness: float = 0.20,
                       max_bg_lightness: float = 0.30) -> str:
    """HTML içindeki inline style ve <style> bloklarındaki renkleri ayarla.

    Args:
        html: İşlenecek HTML string (tam sayfa veya parça olabilir).
        min_lightness: Yazı renkleri için izin verilen minimum lightness
                       (0.0-1.0). Varsayılan 0.20 → koyu arka planda
                       metin görünür olur.
        max_bg_lightness: Arka plan renkleri için izin verilen maksimum
                          lightness. Varsayılan 0.30 → açık zeminler
                          koyulaştırılır, açık yazılar zeminde kaybolmaz.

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
                _adjust_css_text(style_tag.string,
                                 min_lightness, max_bg_lightness)
            )

    # 2) Inline style özelliklerini işle
    for tag in soup.find_all(style=True):
        original = tag['style']
        adjusted = _adjust_css_text(original, min_lightness, max_bg_lightness)
        if adjusted != original:
            tag['style'] = adjusted

    # 3) Eski usul color= ve bgcolor= özelliklerini işle (HTML4 attribute)
    for attr, is_bg in (('color', False), ('bgcolor', True)):
        limit = max_bg_lightness if is_bg else min_lightness
        for tag in soup.find_all(**{attr: True}):
            color_val = tag[attr].strip()
            # İsimli renk (örn. "black", "Forestgreen") ise önce hex'e çevir
            named = _CSS_NAMED_COLORS.get(color_val.lower())
            if named:
                color_val = '#{:02x}{:02x}{:02x}'.format(*named)
            adjusted = _adjust_color_value(color_val, limit, is_bg)
            tag[attr] = adjusted.strip()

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
        final = ''.join(result_parts)
    else:
        final = str(soup)

    return final
