"""HTML temizleme ve Arapça etiketleme işlemleri."""

import re
from typing import List

from bs4 import BeautifulSoup, NavigableString


# Arapça Unicode aralığı
ARABIC_PATTERN = re.compile(r'[\u0600-\u06FF\u0750-\u077F\uFB50-\uFDFF\uFE70-\uFEFF]+')

# EPUB'da tamamen kaldırılacak etiketler (içeriğiyle birlikte)
DECOMPOSE_TAGS = {
    "script", "noscript", "style",
    "iframe",
    "svg", "math",
    "form", "select", "option", "optgroup", "input", "button", "textarea",
    "fieldset", "legend", "label",
    "audio", "video", "source", "canvas",
    "map", "area",
    "nav",
    "object", "embed",
}

# EPUB'da sarmalayıcısı kaldırılacak etiketler (içerik korunur)
UNWRAP_TAGS = {"font", "center", "marquee", "blink"}

# EPUB'da yasaklı özellikler
FORBIDDEN_ATTRS = {
    "align", "bgcolor", "border", "face", "size", "color",
    "width", "height", "valign", "background",
    # EPUBCheck ek yasaklar
    "bordercolor", "cellpadding", "cellspacing",
    "frameborder", "marginheight", "marginwidth", "scrolling", "target",
    "language",
    # Tarayıcı uzantıları tarafından eklenen özellikler
    "_lpchecked",
}


# Etkin içerik taşıyabilen etiketler (okuyucu ve çıktılar için)
UNSAFE_TAGS = {
    "script", "noscript", "iframe", "frame", "frameset",
    "object", "embed", "applet", "form", "input", "button",
    "textarea", "select", "option", "base", "meta", "link",
    "audio", "video", "source", "track", "canvas", "portal",
    # Stil blokları @import ve url() ile uzak istek başlatabilir;
    # satır içi style özelliği ayrıca denetlenir
    "style",
}

# Uzak kaynak çeken veya gezinme başlatan özellikler
_URL_ATTRS = ("href", "src", "srcset", "action", "formaction",
              "data", "poster", "background", "xlink:href")

_UNSAFE_URL_RE = re.compile(
    r'^\s*(?:javascript|vbscript|data|file|about|blob)\s*:',
    re.IGNORECASE
)

_CSS_URL_RE = re.compile(r'url\s*\(', re.IGNORECASE)
_CSS_EXPR_RE = re.compile(r'(expression|javascript:|@import)', re.IGNORECASE)

# Uzak sunucuya giden mutlak adresler ve protokolsüz (//host) adresler
_REMOTE_URL_RE = re.compile(
    r'^\s*(?:[a-z][a-z0-9+.-]*:)?//', re.IGNORECASE
)


def sanitize_html_for_display(html_content: str,
                              allow_remote_images: bool = False) -> str:
    """Kaynaktan gelen HTML'i etkin içerikten arındır.

    Okuyucu panelinde, HTML çıktısında ve PDF hazırlamada ortak
    kullanılır. Script, iframe, olay işleyicileri, tehlikeli URL
    şemaları ve stil içindeki uzak kaynak çağrıları kaldırılır.

    allow_remote_images False iken uzak sunucuya istek attıran
    img etiketleri de temizlenir.
    """
    if not html_content:
        return ""

    soup = BeautifulSoup(html_content, "lxml")

    for tag in soup.find_all(lambda t: t.name in UNSAFE_TAGS):
        tag.decompose()

    for tag in soup.find_all(True):
        for attr in list(tag.attrs):
            attr_lower = attr.lower()

            # Olay işleyicileri
            if attr_lower.startswith("on"):
                del tag[attr]
                continue

            # Tehlikeli URL şemaları ve uzak kaynaklar
            if attr_lower in _URL_ATTRS:
                value = tag.get(attr)
                if isinstance(value, list):
                    value = " ".join(value)
                if isinstance(value, str):
                    # Gömülü görseller için data: URI'lerine izin ver
                    is_inline_image = (
                        attr_lower == "src"
                        and tag.name == "img"
                        and value.lower().startswith("data:image/")
                    )
                    if _UNSAFE_URL_RE.match(value) and not is_inline_image:
                        del tag[attr]
                        continue
                    # srcset uzak adres listesi taşır; görüntüleme
                    # bağlamında hiç tutulmaz
                    if attr_lower == "srcset":
                        del tag[attr]
                        continue
                    # Uzak adresler istek ya da dış gezinme başlatır;
                    # metin korunur, adres düşer
                    if (_REMOTE_URL_RE.match(value)
                            and not (allow_remote_images
                                     and attr_lower == "src"
                                     and tag.name == "img")):
                        del tag[attr]
                        continue

            # Stil içindeki uzak kaynak ve ifade çağrıları
            if attr_lower == "style":
                style = tag.get(attr, "")
                if _CSS_URL_RE.search(style) or _CSS_EXPR_RE.search(style):
                    del tag[attr]

    if not allow_remote_images:
        for img in soup.find_all("img"):
            src = img.get("src", "")
            if not (isinstance(src, str)
                    and src.lower().startswith("data:image/")):
                img.decompose()

    body = soup.find("body")
    if body:
        return "".join(str(c) for c in body.children)
    return str(soup)


def clean_ayah_markers(html_content: str) -> str:
    """Export için ayet numarası işaretlerini temizle.

    Kaynak HTML'lerde bulunan:
    1. Baştaki <h3> içindeki ayet numarası
    2. Sondaki süslü parantez (ornamental brackets) içindeki ayet numarası
    """
    if not html_content:
        return ""

    soup = BeautifulSoup(html_content, "lxml")

    # 1) Baştaki ayet numarası: ilk <h3> etiketi, içinde sadece sayı varsa
    first_h3 = soup.find("h3")
    if first_h3:
        text = first_h3.get_text(strip=True)
        if re.match(r"^\d+$", text):
            first_h3.decompose()

    # 2) Sondaki süslü parantez: U+FD3E ve U+FD3F içeren <p> etiketi
    for p_tag in soup.find_all("p"):
        p_text = p_tag.get_text()
        if "\uFD3E" in p_text or "\uFD3F" in p_text:
            p_tag.decompose()

    body = soup.find("body")
    if body:
        return "".join(str(c) for c in body.children)
    return str(soup)


def wrap_arabic_text(html_content: str) -> str:
    """Arapça metinleri <span lang='ar' dir='rtl'> ile sar.

    TTS uyumluluğu için kritik.
    Unicode aralığı: U+0600 - U+06FF (ve ek bloklar)
    """
    soup = BeautifulSoup(html_content, "lxml")

    for text_node in soup.find_all(string=True):
        if not isinstance(text_node, NavigableString):
            continue

        parent = text_node.parent
        if parent and parent.name in ("script", "style"):
            continue

        # Zaten ar olarak işaretlenmiş mi?
        if parent and parent.get("lang") == "ar":
            continue

        text = str(text_node)
        if not ARABIC_PATTERN.search(text):
            continue

        # Arapça parçaları sar
        parts = []
        last_end = 0

        for match in ARABIC_PATTERN.finditer(text):
            start, end = match.span()

            if start > last_end:
                parts.append(text[last_end:start])

            arabic_text = match.group()
            parts.append(
                f'<span lang="ar" dir="rtl">{arabic_text}</span>'
            )
            last_end = end

        if last_end < len(text):
            parts.append(text[last_end:])

        if parts:
            new_content = "".join(parts)
            new_soup = BeautifulSoup(new_content, "lxml")
            text_node.replace_with(new_soup)

    # lxml body etiketini ekler, sadece body içeriğini al
    body = soup.find("body")
    if body:
        return "".join(str(c) for c in body.children)
    return str(soup)


def fix_encoding_artifacts(html_content: str) -> str:
    """Kaynak HTML'deki yanlış kodlanmış karakterleri düzelt.

    tefsirsitesi.com (kaynak 001) gibi kaynaklarda bazı Türkçe karakterler
    Unicode bidireksiyonel kontrol karakterleriyle veya Arapça karakterlerle
    yer değiştirir. Windows-1254 → Windows-1256 yanlış kod çözümünden kaynaklı.

    Koşulsuz değiştirmeler:
      U+200E (LRM)      → ı  (ince i)
      U+200F (RLM)      → ş  (s ile cedilla)
      U+FEFF (BOM)      → kaldır

    Bağlama duyarlı değiştirmeler (sadece Latin/Türkçe harf önünde):
      U+0650 (kasra)    → ö   (örn. gِre → göre)
      U+064B (fathatan) → ğ   (örn. deًildir → değildir)
      U+0641 (fa)       → İ   (örn. فnsan → İnsan)
      U+0627 (alif)     → ç   (örn. اünkü → çünkü)
      U+0622 (alif+med) → Â   (örn. آyetteki → Âyetteki)
      U+0642 (qaf)      → Ş   (örn. قeytan → Şeytan)
      U+0640 (tatweel)  → ü   (örn. ـçüncüsü → üçüncüsü)
      U+0636 (dad)      → Ö   (örn. ضzellikle → Özellikle)
    """
    if not html_content:
        return html_content

    # Koşulsuz değiştirmeler
    html_content = html_content.replace('\u200e', 'ı')
    html_content = html_content.replace('\u200f', 'ş')
    html_content = html_content.replace('\ufeff', '')

    # Bağlama duyarlı değiştirmeler: sadece Latin/Türkçe harf önünde
    _LATIN = r'(?=[a-zA-ZğüşıöçĞÜŞİÖÇâîûÂÎÛ])'

    # Önce hareke/diyakritikler (kasra, fathatan) — ardışık artifact'larda
    # önce bunların çözülmesi gerekiyor (örn. قِyle → Şöyle)
    html_content = re.sub(r'\u0650' + _LATIN, 'ö', html_content)
    html_content = re.sub(r'\u064b' + _LATIN, 'ğ', html_content)

    # Sonra harf artifact'ları
    html_content = re.sub(r'\u0641' + _LATIN, 'İ', html_content)
    html_content = re.sub(r'\u0627' + _LATIN, 'ç', html_content)
    html_content = re.sub(r'\u0622' + _LATIN, 'Â', html_content)
    html_content = re.sub(r'\u0642' + _LATIN, 'Ş', html_content)
    html_content = re.sub(r'\u0640' + _LATIN, 'ü', html_content)
    html_content = re.sub(r'\u0636' + _LATIN, 'Ö', html_content)

    return html_content


def sanitize_html_for_epub(html_content: str) -> str:
    """EPUB validasyonu için HTML temizle.

    - Tehlikeli etiketler: script, form, svg, audio vb. → tamamen kaldır
    - Sunum etiketleri: font, center → sarmalayıcıyı kaldır, içeriği koru
    - Yasaklı özellikler: align, bgcolor, on*, language vb. → kaldır
    - Tüm id özelliklerini kaldır
    - Linkleri unwrap et
    - İçerikteki img etiketlerini kaldır (EPUB'a dahil edilmezler)
    """
    if not html_content:
        return ""

    soup = BeautifulSoup(html_content, "lxml")

    # Tamamen kaldırılacak etiketler (içeriğiyle birlikte)
    for tag in soup.find_all(DECOMPOSE_TAGS):
        tag.decompose()

    # Sarmalayıcısı kaldırılacak etiketler (içerik korunur)
    for tag_name in UNWRAP_TAGS:
        for tag in soup.find_all(tag_name):
            tag.unwrap()

    # Linkleri unwrap et
    for link in soup.find_all("a"):
        link.unwrap()

    # İçerikteki tüm img etiketlerini kaldır
    # (EPUB exporter kaynak içeriklerindeki görselleri dahil etmez,
    # bu yüzden img etiketleri her zaman kırık referans olur)
    for img in soup.find_all("img"):
        img.decompose()

    # ul/ol içindeki geçersiz çocuk elementleri temizle
    # (XHTML'de ul/ol içinde sadece li olabilir)
    for list_tag in soup.find_all(["ul", "ol"]):
        for child in list(list_tag.children):
            if hasattr(child, "name") and child.name and child.name != "li":
                child.decompose()
            elif isinstance(child, NavigableString) and child.strip():
                child.extract()

    # Yasaklı ve event handler özelliklerini kaldır
    for tag in soup.find_all(True):
        attrs_to_remove = []
        for attr in tag.attrs:
            attr_lower = attr.lower()
            if (attr_lower in FORBIDDEN_ATTRS
                    or attr == "id"
                    or attr_lower.startswith("_")
                    or attr_lower.startswith("on")):
                attrs_to_remove.append(attr)
        for attr in attrs_to_remove:
            del tag[attr]

    # style özelliğindeki background-image url() referanslarını temizle
    # (EPUB'da dahil edilmeyen görsellere kırık referans oluşturur)
    _BG_URL_RE = re.compile(
        r'background(?:-image)?\s*:\s*url\([^)]*\)\s*;?\s*',
        re.IGNORECASE
    )
    for tag in soup.find_all(True, style=True):
        style = tag.get("style", "")
        if "url(" in style.lower():
            style = _BG_URL_RE.sub("", style)
            if style.strip():
                tag["style"] = style.strip()
            else:
                del tag["style"]

    body = soup.find("body")
    if body:
        return "".join(str(c) for c in body.children)
    return str(soup)


def split_large_html(html_content: str,
                     max_chars: int = 69300,
                     min_chars: int = 1000) -> List[str]:
    """Büyük HTML'leri mobil cihazlar için parçala.

    max_chars = A5 sayfa karakter tahmini (yaklaşık 2 sayfa)
    min_chars = Minimum parça boyutu (daha küçük parçalar öncekiyle birleşir)
    Bölme noktası: <p> elementleri.
    """
    if not html_content or len(html_content) <= max_chars:
        return [html_content] if html_content else [""]

    soup = BeautifulSoup(html_content, "lxml")
    body = soup.find("body")
    container = body if body else soup

    # Sadece üst seviye blok elementleri al (recursive=False)
    block_tags = {"p", "div", "blockquote", "table", "ul", "ol"}
    block_elements = [
        c for c in container.children
        if hasattr(c, "name") and c.name in block_tags
    ]

    # Eğer hiç blok element yoksa, bölme yapma
    if not block_elements:
        return [html_content]

    def _flatten_element(elem):
        """Büyük elementi iç bloklarına ayır, küçükse olduğu gibi döndür."""
        elem_str = str(elem)
        if len(elem_str) <= max_chars or elem.name == "p":
            return [elem_str]
        # İç blokları bul
        inner = [
            c for c in elem.children
            if hasattr(c, "name") and c.name in block_tags
        ]
        if not inner:
            inner = elem.find_all("p")
        if inner:
            return [str(p) for p in inner]
        return [elem_str]

    # Paragraf bazlı bölme
    parts = []
    current_part = []
    current_size = 0

    for elem in block_elements:
        pieces = _flatten_element(elem)
        for piece in pieces:
            piece_len = len(piece)
            if current_size + piece_len > max_chars and current_part:
                parts.append("".join(current_part))
                current_part = []
                current_size = 0
            current_part.append(piece)
            current_size += piece_len

    if current_part:
        parts.append("".join(current_part))

    # Çok küçük parçaları öncekiyle birleştir
    if len(parts) > 1:
        merged = [parts[0]]
        for part in parts[1:]:
            if len(part) < min_chars:
                merged[-1] += part
            else:
                merged.append(part)
        parts = merged

    # Boş parçaları filtrele
    parts = [p for p in parts if p.strip()]

    return parts if parts else [html_content]
