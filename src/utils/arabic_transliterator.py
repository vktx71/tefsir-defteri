"""Arapça metin transliterasyonu (TTS uyumluluğu için).

Harekeli Arapça → akademik Latin transliterasyon
Harekesiz Arapça → Türkçe harf isimleri
"""

import re

from bs4 import BeautifulSoup, NavigableString


# Arapça karakter aralığı (harfler + harekeler + özel karakterler)
ARABIC_PATTERN = re.compile(
    r'[\u0600-\u06FF\u0750-\u077F\uFB50-\uFDFF\uFE70-\uFEFF]+'
)

# Hareke Unicode kodları
HAREKE_CHARS = set(
    '\u064B\u064C\u064D\u064E\u064F\u0650\u0651\u0652'
    '\u0653\u0654\u0655\u0656\u0657\u0658\u0659\u065A'
    '\u065B\u065C\u065D\u065E\u065F'
)

FATHA = '\u064E'
KASRA = '\u0650'
DAMMA = '\u064F'
SUKUN = '\u0652'
SHADDA = '\u0651'
FATHATAYN = '\u064B'
KASRATAYN = '\u064D'
DAMMATAYN = '\u064C'

# Hareke → ünlü
VOWEL_MAP = {
    FATHA: 'a',
    KASRA: 'i',
    DAMMA: 'u',
    SUKUN: '',
    FATHATAYN: 'an',
    KASRATAYN: 'in',
    DAMMATAYN: 'un',
}

# Ünsüz harf → akademik Latin (ISO 233 benzeri)
CONSONANT_MAP = {
    '\u0627': 'a',    # ا elif
    '\u0623': 'ʾ',   # أ hemzeli elif
    '\u0625': 'ʾi',  # إ alt hemzeli elif
    '\u0622': 'ʾā',  # آ medli elif
    '\u0628': 'b',    # ب be
    '\u0629': 'h',    # ة ta marbuta
    '\u062A': 't',    # ت te
    '\u062B': 'ṯ',    # ث se
    '\u062C': 'ǧ',    # ج cim
    '\u062D': 'ḥ',    # ح ha
    '\u062E': 'ḫ',    # خ hi
    '\u062F': 'd',    # د dal
    '\u0630': 'ḏ',    # ذ zel
    '\u0631': 'r',    # ر ra
    '\u0632': 'z',    # ز ze
    '\u0633': 's',    # س sin
    '\u0634': 'š',    # ش sin
    '\u0635': 'ṣ',    # ص sad
    '\u0636': 'ḍ',    # ض dad
    '\u0637': 'ṭ',    # ط ti
    '\u0638': 'ẓ',    # ظ zi
    '\u0639': 'ʿ',    # ع ayin
    '\u063A': 'ġ',    # غ gayin
    '\u0641': 'f',    # ف fe
    '\u0642': 'q',    # ق kaf
    '\u0643': 'k',    # ك kef
    '\u0644': 'l',    # ل lam
    '\u0645': 'm',    # م mim
    '\u0646': 'n',    # ن nun
    '\u0647': 'h',    # ه he
    '\u0648': 'w',    # و vav
    '\u064A': 'y',    # ي ye
    '\u0649': 'ā',    # ى elif maksure
    '\u0621': 'ʾ',    # ء hemze
    # Lam-elif birleşimleri
    '\uFEFB': 'lā',   # ﻻ
    '\uFEFC': 'lā',   # ﻼ
    '\uFEF5': 'lā',   # ﻵ
    '\uFEF6': 'lā',   # ﻶ
    '\uFEF7': 'lā',   # ﻷ
    '\uFEF8': 'lā',   # ﻸ
    '\uFEF9': 'lā',   # ﻹ
    '\uFEFA': 'lā',   # ﻺ
}

# Türkçe harf isimleri (harekesiz Arapça için)
LETTER_NAMES = {
    '\u0627': 'elif',    # ا
    '\u0623': 'elif',    # أ
    '\u0625': 'elif',    # إ
    '\u0622': 'elif',    # آ
    '\u0628': 'be',      # ب
    '\u0629': 'te',      # ة
    '\u062A': 'te',      # ت
    '\u062B': 'se',      # ث
    '\u062C': 'cim',     # ج
    '\u062D': 'ha',      # ح
    '\u062E': 'hı',      # خ
    '\u062F': 'dal',     # د
    '\u0630': 'zel',     # ذ
    '\u0631': 'ra',      # ر
    '\u0632': 'ze',      # ز
    '\u0633': 'sin',     # س
    '\u0634': 'şın',     # ش
    '\u0635': 'sad',     # ص
    '\u0636': 'dad',     # ض
    '\u0637': 'tı',      # ط
    '\u0638': 'zı',      # ظ
    '\u0639': 'ayın',    # ع
    '\u063A': 'gayın',   # غ
    '\u0641': 'fe',      # ف
    '\u0642': 'kaf',     # ق
    '\u0643': 'kef',     # ك
    '\u0644': 'lam',     # ل
    '\u0645': 'mim',     # م
    '\u0646': 'nun',     # ن
    '\u0647': 'he',      # ه
    '\u0648': 'vav',     # و
    '\u064A': 'ye',      # ي
    '\u0649': 'elif',    # ى elif maksure
    '\u0621': 'hemze',   # ء
}


def _has_hareke(text: str) -> bool:
    """Metinde hareke karakteri var mi?"""
    return any(ch in HAREKE_CHARS for ch in text)


def _transliterate_vowelized(text: str) -> str:
    """Harekeli Arapça metni akademik Latin transliterasyonuna çevir."""
    result = []
    i = 0
    last_consonant = ""

    while i < len(text):
        ch = text[i]

        if ch in VOWEL_MAP:
            # Ünlü+shadda sırası: önce shadda (harf tekrarı), sonra ünlü
            if i + 1 < len(text) and text[i + 1] == SHADDA:
                result.append(last_consonant)
                result.append(VOWEL_MAP[ch])
                i += 2
            else:
                result.append(VOWEL_MAP[ch])
                i += 1
        elif ch == SHADDA:
            # Shadda tek başına (shadda+ünlü sırası)
            result.append(last_consonant)
            i += 1
        elif ch in CONSONANT_MAP:
            last_consonant = CONSONANT_MAP[ch]
            result.append(last_consonant)
            i += 1
        elif ch == ' ':
            result.append(' ')
            i += 1
        elif ch in HAREKE_CHARS:
            # Diğer hareke karakterleri (nadir)
            i += 1
        else:
            # Bilinmeyen karakter (özel işaretler vb.) → atla
            i += 1

    output = "".join(result).strip()

    # Üçlü veya daha fazla aynı harf tekrarını ikiye indir
    output = re.sub(r'(.)\1{2,}', r'\1\1', output)

    return output


def _spell_letter_names(text: str) -> str:
    """Harekesiz Arapça metni Türkçe harf isimleriyle yaz."""
    names = []
    for ch in text:
        if ch in LETTER_NAMES:
            names.append(LETTER_NAMES[ch])
        elif ch == ' ':
            # Boşluk → virgül zaten ayırıcı
            continue
    return ", ".join(names)


def _transliterate_segment(text: str) -> str:
    """Tek bir Arapça parçayı translitere et."""
    # Sadece harekelerden veya boşluktan oluşuyorsa atla
    letters_only = [ch for ch in text if ch not in HAREKE_CHARS and ch != ' ']
    if not letters_only:
        return ""

    if _has_hareke(text):
        return _transliterate_vowelized(text)
    else:
        return _spell_letter_names(text)


def _arabic_ratio(html_content: str) -> float:
    """HTML içeriğindeki Arapça karakter oranını hesapla.

    Boşluk ve HTML etiketleri hariç, sadece metin karakterlerini
    sayar. Arapça karakter sayısı / toplam karakter sayısı döner.
    """
    soup = BeautifulSoup(html_content, "lxml")
    text = soup.get_text()

    # Boşluk ve noktalama hariç harf karakterlerini say
    total = 0
    arabic = 0
    for ch in text:
        if ch.isspace():
            continue
        total += 1
        if ARABIC_PATTERN.match(ch):
            arabic += 1

    if total == 0:
        return 0.0
    return arabic / total


def transliterate_arabic(html_content: str,
                         threshold: float = 0.9) -> str:
    """HTML içeriğindeki Arapça metinlere transliterasyon ekle.

    Her Arapça parçadan sonra parantez içinde Latin
    transliterasyonunu ekler. TTS uyumluluğu için.

    İçeriğin Arapça karakter oranı threshold'u aşarsa
    (varsayılan %90) transliterasyon uygulanmaz. Latin harfli
    metinlerde gömülü Arapça için tasarlanmıştır.
    """
    if not html_content:
        return ""

    # Arapça oran kontrolü: metin ağırlıklı Arapça ise transliterasyon yapma
    if _arabic_ratio(html_content) >= threshold:
        return html_content

    soup = BeautifulSoup(html_content, "lxml")

    for text_node in list(soup.find_all(string=True)):
        if not isinstance(text_node, NavigableString):
            continue

        parent = text_node.parent
        if parent and parent.name in ("script", "style"):
            continue

        text = str(text_node)
        if not ARABIC_PATTERN.search(text):
            continue

        # Arapça parçaları bul ve translitere et
        parts = []
        last_end = 0

        for match in ARABIC_PATTERN.finditer(text):
            start, end = match.span()

            if start > last_end:
                parts.append(text[last_end:start])

            arabic_text = match.group()
            transliteration = _transliterate_segment(arabic_text)

            parts.append(arabic_text)
            if transliteration:
                parts.append(f" ({transliteration})")

            last_end = end

        if last_end < len(text):
            parts.append(text[last_end:])

        if parts:
            new_content = "".join(parts)
            text_node.replace_with(NavigableString(new_content))

    body = soup.find("body")
    if body:
        return "".join(str(c) for c in body.children)
    return str(soup)
