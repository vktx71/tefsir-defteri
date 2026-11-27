"""Sure bazlı indirilen HTML içeriğini ayet bölümlerine ayırma.

Bazı kaynaklar (örn. tahavi.com — Ömer Nasuhi Bilmen Tefsiri) her sayfada
surenin tamamını verir. Bu modül, "N. Ayet" biçimindeki başlıkları bularak
içeriği ayet bazında bölümlere ayırır. Böylece her ayetin önbelleğinde ve
çıktılarda yalnızca o ayete ait tefsir bulunur.

Bölme, kaynaklar.json'da "split_by_ayah": true olan kaynaklar için yapılır.
İsteğe bağlı "ayah_heading_pattern" alanı ile başlık deseni özelleştirilebilir
(desen, 1. grupta ayet numarasını, isteğe bağlı 2. grupta aralık sonunu
yakalamalıdır).
"""

import json
import re
from pathlib import Path
from typing import Dict, Optional

from src.utils.file_utils import get_resource_path

# PyInstaller paketinde config/ sys._MEIPASS altındadır
_CONFIG_PATH = get_resource_path("config/kaynaklar.json")

# "7. Ayet", "7-9. Ayet", "7 . âyet" gibi başlıkları yakalar
DEFAULT_HEADING_PATTERN = (
    r"(\d+)(?:\s*[-–]\s*(\d+))?\s*\.?\s*[AaÂâ]yet"
)

# <h1>..<h4> başlık etiketleri
_HEADING_TAG_RE = re.compile(
    r"<h([1-4])[^>]*>(.*?)</h\1>", re.IGNORECASE | re.DOTALL
)
_TAG_STRIP_RE = re.compile(r"<[^>]+>")

# Yedek strateji: "N. ..." veya "N-M. ..." ile başlayan meal paragrafları.
# Etiket adı tam olarak "p" olmalı (<path>, <pre> gibi etiketler hariç)
_PARA_TAG_RE = re.compile(
    r"<p(?:\s[^>]*)?>(.*?)</p>", re.IGNORECASE | re.DOTALL
)
# Ayraç olarak "." yanında "," ve ";" de kabul edilir (kaynak yazım
# hataları, örn. tahavi.com Bakara 263 "263," yazılmış); (?!\d) ondalık
# sayıları ("263,5" gibi) dışarıda tutar
_PARA_NUM_RE = re.compile(
    r"^\s*(\d+)(?:\s*[-–]\s*(\d+))?\s*[.\),;](?!\d)"
)

# Bölünmüş bölümlerin başına eklenen işaret: bölüm içeriği tekrar
# bölme denemelerinde (önbellek okuma yolu) olduğu gibi korunur
SECTION_MARKER = "<!-- tefsir-ayet-bolumu -->"

# Paragraf zinciri için asgari uzunluk: giriş bölümündeki kısa
# "1. ... 2. ... 3. ..." özet maddelerinin ayet sanılmasını önler
_MIN_PARAGRAPH_CHAIN = 4

# Kaynak ID -> başlık deseni (split_by_ayah=true olanlar); lazy yüklenir
_split_patterns: Optional[Dict[str, str]] = None


def _load_split_patterns() -> Dict[str, str]:
    """kaynaklar.json'dan bölme yapılacak kaynakları yükle."""
    global _split_patterns
    if _split_patterns is not None:
        return _split_patterns

    patterns = {}
    try:
        with open(_CONFIG_PATH, encoding="utf-8") as f:
            sources = json.load(f)
        for sid, cfg in sources.items():
            if isinstance(cfg, dict) and cfg.get("split_by_ayah"):
                patterns[sid] = cfg.get(
                    "ayah_heading_pattern", DEFAULT_HEADING_PATTERN
                )
    except (OSError, json.JSONDecodeError):
        pass

    _split_patterns = patterns
    return patterns


def get_split_pattern(source_id: str) -> Optional[str]:
    """Kaynak için ayet bölme deseni; bölme kapalıysa None."""
    return _load_split_patterns().get(source_id)


def reset_pattern_cache():
    """Desen önbelleğini sıfırla (testler için)."""
    global _split_patterns
    _split_patterns = None


def _heading_marks(html: str, heading_pattern: str) -> list:
    """Başlık etiketlerindeki (h1-h4) ayet numarası işaretlerini topla.

    Returns: [(pozisyon, başlangıç_no, bitiş_no), ...]
    """
    pat = re.compile(heading_pattern)
    marks = []
    for m in _HEADING_TAG_RE.finditer(html):
        text = _TAG_STRIP_RE.sub(" ", m.group(2))
        pm = pat.search(text)
        if not pm:
            continue
        start_no = int(pm.group(1))
        end_group = pm.group(2) if pm.lastindex and pm.lastindex >= 2 else None
        end_no = int(end_group) if end_group else start_no
        if end_no < start_no:
            end_no = start_no
        marks.append((m.start(), start_no, end_no))
    return marks


def _numeric_candidates(html: str, tag_re) -> list:
    """Verilen etiketlerde "N." veya "N-M." ile başlayan metinleri topla."""
    candidates = []
    for m in tag_re.finditer(html):
        group = m.group(2) if tag_re is _HEADING_TAG_RE else m.group(1)
        text = _TAG_STRIP_RE.sub(" ", group).strip()
        pm = _PARA_NUM_RE.match(text)
        if not pm:
            continue
        start_no = int(pm.group(1))
        end_no = int(pm.group(2)) if pm.group(2) else start_no
        if end_no < start_no:
            end_no = start_no
        candidates.append((m.start(), start_no, end_no))
    return candidates


def _select_chain(candidates: list) -> list:
    """1'den başlayıp kesintisiz artan en uzun numara zincirini seç.

    Giriş bölümündeki "1. ... 2. ..." gibi özet maddelerini elemek için
    eşit uzunlukta en geç başlayan zincir tercih edilir (özet maddeleri
    sureden önce gelir ve zinciri daha erken başlatır).
    """
    best: list = []
    for idx, (pos, start_no, end_no) in enumerate(candidates):
        if start_no != 1:
            continue
        chain = [(pos, start_no, end_no)]
        expected = end_no + 1
        for pos2, s2, e2 in candidates[idx + 1:]:
            if s2 == expected:
                chain.append((pos2, s2, e2))
                expected = e2 + 1
            elif s2 == expected + 1:
                # Tek numara atlama toleransı: kaynakta numarası hatalı
                # yazılmış/eksik ayet zinciri bütünüyle koparmasın
                chain.append((pos2, s2, e2))
                expected = e2 + 1
        if len(chain) >= len(best):
            best = chain
    return best


def _numeric_heading_marks(html: str) -> list:
    """Numaralı başlıklardan (h1-h4) ayet sınırlarını tespit et.

    Bazı sayfalarda (örn. tahavi.com Bakara) meal metinleri "Ayet"
    kelimesi olmadan "N. meal" biçiminde başlıklara yazılmıştır.

    Returns: [(pozisyon, başlangıç_no, bitiş_no), ...]
    """
    chain = _select_chain(_numeric_candidates(html, _HEADING_TAG_RE))
    return chain if len(chain) >= 2 else []


def _paragraph_marks(html: str) -> list:
    """Numaralı meal paragraflarından ayet sınırlarını tespit et.

    Eski şablonlu sayfalarda (örn. tahavi.com Taha) ayet başlığı yoktur;
    her ayet "N. meal" paragrafı ile başlar. Kısa yanlış zincirlerin
    (giriş özetleri) ayet sanılmaması için asgari zincir uzunluğu aranır.

    Returns: [(pozisyon, başlangıç_no, bitiş_no), ...]
    """
    chain = _select_chain(_numeric_candidates(html, _PARA_TAG_RE))
    # Zincir 1'den başladığı için son bitiş numarası kapsanan ayet sayısıdır
    if chain and chain[-1][2] >= _MIN_PARAGRAPH_CHAIN:
        return chain
    return []


def split_surah_html(html: str,
                     heading_pattern: str = DEFAULT_HEADING_PATTERN
                     ) -> Optional[Dict[int, str]]:
    """Tüm sureyi içeren HTML'i ayet bölümlerine ayır.

    Başlık etiketlerinde (h1-h4) ayet numarası aranır; her bölüm, kendi
    başlığından bir sonraki ayet başlığına kadar sürer. Başlık bulunamazsa
    numaralı meal paragraflarından ayet sınırları tespit edilir. Başlıktan
    önce kalan giriş metni ilk bölüme eklenir.

    Kaynaktaki başlık yazım hataları (örn. 8. ayet için "81. Ayet")
    bölüm metninin başındaki numara ile doğrulanarak düzeltilir.

    Returns
    -------
    {ayet_no: bölüm_html} sözlüğü; en az 2 ayet başlığı bulunamazsa None
    (içerik zaten tek ayete ait demektir).
    """
    if not html:
        return None

    # Daha önce bölünmüş bir bölüm tekrar bölünmez (önbellek okuma yolu)
    if SECTION_MARKER in html[:len(SECTION_MARKER) + 32]:
        return None

    # Strateji sırası: 1) "N. Ayet" başlıkları, 2) numaralı başlıklar,
    # 3) numaralı meal paragrafları (eski şablonlu sureler)
    marks = _heading_marks(html, heading_pattern)
    if len(marks) < 2:
        marks = _numeric_heading_marks(html)
    if len(marks) < 2:
        marks = _paragraph_marks(html)

    if len(marks) < 2:
        return None

    sections: Dict[int, str] = {}
    prev_no = 0
    last_keys = []

    for i, (pos, start_no, end_no) in enumerate(marks):
        sec_end = marks[i + 1][0] if i + 1 < len(marks) else len(html)
        sec_html = html[pos:sec_end]

        # İlk bölüme, başlıklardan önceki giriş metnini ekle
        if i == 0 and marks[0][0] > 0:
            sec_html = html[:marks[0][0]] + sec_html

        expected = prev_no + 1
        if start_no != expected:
            # Başlık numarası sıra dışı: bölüm metninin başındaki
            # numaralarla doğrula (kaynak yazım hatası olabilir)
            lead = _TAG_STRIP_RE.sub(" ", sec_html[:800])
            nums = [int(n) for n in re.findall(r"(\d+)\s*[.\)]", lead)]
            if expected in nums:
                # Yazım hatası düzeltildi; aralık bilgisi de güvenilmezdir
                start_no = expected
                end_no = expected

        if start_no <= prev_no:
            # Monotonluk bozuldu: bölümü bir önceki ayete ekle
            for k in last_keys:
                sections[k] += sec_html
            continue

        keys = list(range(start_no, end_no + 1))
        for n in keys:
            # İşaret, bölümün tekrar bölünmesini engeller
            sections[n] = SECTION_MARKER + sec_html
        last_keys = keys
        prev_no = end_no

    return sections if sections else None


def split_for_source(source_id: str,
                     html: str) -> Optional[Dict[int, str]]:
    """Kaynak bölme destekliyorsa içeriği ayet bölümlerine ayır.

    Returns
    -------
    Bölümler sözlüğü ({ayet_no: html}); kaynak için bölme kapalıysa veya
    içerik zaten tek ayete aitse None.
    """
    pattern = get_split_pattern(source_id)
    if not pattern:
        return None
    return split_surah_html(html, pattern)
