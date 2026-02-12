"""HTML temizleme ve Arapca etiketleme islemleri."""

import re
from typing import List

from bs4 import BeautifulSoup, NavigableString


# Arapca Unicode araligi
ARABIC_PATTERN = re.compile(r'[\u0600-\u06FF\u0750-\u077F\uFB50-\uFDFF\uFE70-\uFEFF]+')

# EPUB'da yasakli etiketler
FORBIDDEN_TAGS = {"font", "center", "marquee", "blink"}

# EPUB'da yasakli ozellikler
FORBIDDEN_ATTRS = {
    "align", "bgcolor", "border", "face", "size", "color",
    "width", "height", "valign"
}


def wrap_arabic_text(html_content: str) -> str:
    """Arapca metinleri <span lang='ar' dir='rtl'> ile sar.

    TTS uyumlulugu icin kritik.
    Unicode araligi: U+0600 - U+06FF (ve ek bloklar)
    """
    soup = BeautifulSoup(html_content, "lxml")

    for text_node in soup.find_all(string=True):
        if not isinstance(text_node, NavigableString):
            continue

        parent = text_node.parent
        if parent and parent.name in ("script", "style"):
            continue

        # Zaten ar olarak isaretlenmis mi?
        if parent and parent.get("lang") == "ar":
            continue

        text = str(text_node)
        if not ARABIC_PATTERN.search(text):
            continue

        # Arapca parcalari sar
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

    # lxml body etiketini ekler, sadece body icerigini al
    body = soup.find("body")
    if body:
        return "".join(str(c) for c in body.children)
    return str(soup)


def sanitize_html_for_epub(html_content: str) -> str:
    """EPUB validasyonu icin HTML temizle.

    - Yasakli etiketler: font, center -> kaldir (icerik korunur)
    - Yasakli ozellikler: align, bgcolor, border, face, size, color
    - Tum id ozelliklerini kaldir
    - Linkleri unwrap et
    """
    if not html_content:
        return ""

    soup = BeautifulSoup(html_content, "lxml")

    # Yasakli etiketleri unwrap et (icerigi koru)
    for tag_name in FORBIDDEN_TAGS:
        for tag in soup.find_all(tag_name):
            tag.unwrap()

    # Linkleri unwrap et
    for link in soup.find_all("a"):
        link.unwrap()

    # Yasakli ozellikleri kaldir
    for tag in soup.find_all(True):
        attrs_to_remove = []
        for attr in tag.attrs:
            if attr.lower() in FORBIDDEN_ATTRS or attr == "id":
                attrs_to_remove.append(attr)
        for attr in attrs_to_remove:
            del tag[attr]

    body = soup.find("body")
    if body:
        return "".join(str(c) for c in body.children)
    return str(soup)


def split_large_html(html_content: str,
                     max_chars: int = 43758) -> List[str]:
    """Buyuk HTML'leri mobil cihazlar icin parcala.

    max_chars = A5 sayfa karakter tahmini x 15
    Bolme noktasi: <p>, <div> gibi blok element sinirlari.
    Bir elementi ortadan bolme, her zaman etiket kapanisindan sonra bol.
    """
    if not html_content or len(html_content) <= max_chars:
        return [html_content] if html_content else [""]

    soup = BeautifulSoup(html_content, "lxml")
    body = soup.find("body")
    if not body:
        body = soup

    parts = []
    current_part = []
    current_size = 0

    for child in body.children:
        child_str = str(child)
        child_len = len(child_str)

        if current_size + child_len > max_chars and current_part:
            parts.append("".join(current_part))
            current_part = []
            current_size = 0

        current_part.append(child_str)
        current_size += child_len

    if current_part:
        parts.append("".join(current_part))

    return parts if parts else [""]
