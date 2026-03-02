"""HTML temizleme ve Arapca etiketleme islemleri."""

import re
from typing import List

from bs4 import BeautifulSoup, NavigableString


# Arapca Unicode araligi
ARABIC_PATTERN = re.compile(r'[\u0600-\u06FF\u0750-\u077F\uFB50-\uFDFF\uFE70-\uFEFF]+')

# EPUB'da yasakli etiketler
FORBIDDEN_TAGS = {"font", "center", "marquee", "blink", "iframe"}

# EPUB'da yasakli ozellikler
FORBIDDEN_ATTRS = {
    "align", "bgcolor", "border", "face", "size", "color",
    "width", "height", "valign", "background",
    # EPUBCheck ek yasaklar
    "bordercolor", "cellpadding", "cellspacing",
    "frameborder", "marginheight", "marginwidth", "scrolling", "target"
}


def clean_ayah_markers(html_content: str) -> str:
    """Export icin ayet numarasi isaretlerini temizle.

    Kaynak HTML'lerde bulunan:
    1. Bastaki <h3> icindeki ayet numarasi
    2. Sondaki suslu parantez (ornamental brackets) icindeki ayet numarasi
    """
    if not html_content:
        return ""

    soup = BeautifulSoup(html_content, "lxml")

    # 1) Bastaki ayet numarasi: ilk <h3> etiketi, icinde sadece sayi varsa
    first_h3 = soup.find("h3")
    if first_h3:
        text = first_h3.get_text(strip=True)
        if re.match(r"^\d+$", text):
            first_h3.decompose()

    # 2) Sondaki suslu parantez: U+FD3E ve U+FD3F iceren <p> etiketi
    for p_tag in soup.find_all("p"):
        p_text = p_tag.get_text()
        if "\uFD3E" in p_text or "\uFD3F" in p_text:
            p_tag.decompose()

    body = soup.find("body")
    if body:
        return "".join(str(c) for c in body.children)
    return str(soup)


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

    - Yasakli etiketler: font, center, iframe -> kaldir (icerik korunur)
    - Yasakli ozellikler: align, bgcolor, border, face, size, color vb.
    - Tum id ozelliklerini kaldir
    - Linkleri unwrap et
    - file:// ve disari sizan relative URL'leri temizle
    """
    if not html_content:
        return ""

    soup = BeautifulSoup(html_content, "lxml")

    # Yasakli etiketleri unwrap et (icerigi koru)
    for tag_name in FORBIDDEN_TAGS:
        for tag in soup.find_all(tag_name):
            # iframe tamamen kaldir (decompose), diger etiketler unwrap
            if tag_name == "iframe":
                tag.decompose()
            else:
                tag.unwrap()

    # Linkleri unwrap et
    for link in soup.find_all("a"):
        link.unwrap()

    # Sorunlu URL iceren elementleri temizle (img, object, embed vb.)
    for tag in soup.find_all(True):
        # href ve src kontrolu
        for url_attr in ["href", "src", "data"]:
            url = tag.get(url_attr, "")
            if url:
                # file:// URL'leri
                if url.startswith("file://"):
                    del tag[url_attr]
                # Disari sizan relative URL'ler (../ ile baslayan)
                elif url.startswith("../"):
                    del tag[url_attr]
                # Windows yolu iceren URL'ler
                elif ":\\" in url or ":/" in url:
                    del tag[url_attr]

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
                     max_chars: int = 69300,
                     min_chars: int = 1000) -> List[str]:
    """Buyuk HTML'leri mobil cihazlar icin parcala.

    max_chars = A5 sayfa karakter tahmini (yaklasik 2 sayfa)
    min_chars = Minimum parca boyutu (daha kucuk parcalar oncekiyle birlesir)
    Bolme noktasi: <p> elementleri.
    """
    if not html_content or len(html_content) <= max_chars:
        return [html_content] if html_content else [""]

    soup = BeautifulSoup(html_content, "lxml")

    # Tum paragraf ve blok elementleri bul (recursive)
    block_elements = soup.find_all(["p", "div", "blockquote", "table", "ul", "ol"])

    # Eger hic blok element yoksa, bolme yapma
    if not block_elements:
        return [html_content]

    # Paragraf bazli bolme
    parts = []
    current_part = []
    current_size = 0

    for elem in block_elements:
        elem_str = str(elem)
        elem_len = len(elem_str)

        # Element cok buyukse ve icinde p varsa, icine gir
        if elem_len > max_chars and elem.name != "p":
            inner_ps = elem.find_all("p")
            if inner_ps:
                for p in inner_ps:
                    p_str = str(p)
                    p_len = len(p_str)

                    if current_size + p_len > max_chars and current_part:
                        parts.append("".join(current_part))
                        current_part = []
                        current_size = 0

                    current_part.append(p_str)
                    current_size += p_len
                continue

        if current_size + elem_len > max_chars and current_part:
            parts.append("".join(current_part))
            current_part = []
            current_size = 0

        current_part.append(elem_str)
        current_size += elem_len

    if current_part:
        parts.append("".join(current_part))

    # Cok kucuk parcalari oncekiyle birlestir
    if len(parts) > 1:
        merged = [parts[0]]
        for part in parts[1:]:
            if len(part) < min_chars:
                merged[-1] += part
            else:
                merged.append(part)
        parts = merged

    # Bos parcalari filtrele
    parts = [p for p in parts if p.strip()]

    return parts if parts else [html_content]
