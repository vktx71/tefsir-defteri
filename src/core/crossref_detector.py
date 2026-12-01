"""Capraz referans tespit modulu."""

import re
from dataclasses import dataclass
from html import unescape
from typing import Callable, Optional

from bs4 import BeautifulSoup

from src.core.cache import CacheManager, NOT_FOUND_MARKER
from src.core.project import is_valid_ayah

# HTML etiketlerini temizlemek icin
_TAG_RE = re.compile(r"<[^>]+>")
_MULTI_SPACE_RE = re.compile(r"\s+")

# Kose cift parantez icindeki dipnotlar: kaynak metinlerde cogu zaman
# kitap kunyesi tasirlar. Taramadan CIKARILMAZ; icine dusen eslesmeler
# yalnizca supheli diye isaretlenir, son karari kullanici verir.
_FOOTNOTE_RE = re.compile(r"\[\[.*?\]\]", re.DOTALL)

# Kitap adini saran tirnak ve ayrac isaretleri (duz, egik ve Arapca)
_QUOTE_CHARS = "\"'«»“”‘’‹›"

# Sayidan sonra gelen cilt/sayfa ayraci: "2/ 257", "4 / 41"
_VOLUME_TAIL_RE = re.compile(r"\s*/")

# Karar verirken kullaniciya gosterilecek baglamin bir yandaki uzunlugu.
# Kitap kunyesi ile ayet atfi cogu zaman ancak cumlenin tamamindan
# ayirt edilir; kisa parca yetmez.
CONTEXT_CHARS = 300

# Supheli isaretleme sebepleri (JSON ciktisinda ve arayuzde kullanilir)
SUSPECT_FOOTNOTE = "dipnot"
SUSPECT_BOOK_TITLE = "kitap_adi"
SUSPECT_VOLUME_PAGE = "cilt_sayfa"


def footnote_spans(text: str) -> list:
    """Metindeki [[...]] dipnot bloklarinin (baslangic, bitis) araligi.

    Vahidi'nin et-Tefsiru'l-Basit gibi tahkikli metinlerinde dipnotlar
    [[...]] icinde verilir ve cogunlukla kitap kunyesinden olusur. Blok
    metinden atilmaz; bu araliga dusen eslesme supheli sayilir.
    """
    return [m.span() for m in _FOOTNOTE_RE.finditer(text)]


def in_spans(pos: int, spans: list) -> bool:
    """Verilen konum araliklardan birinin icinde mi?"""
    return any(start <= pos < end for start, end in spans)


def book_citation_reason(mid_text: str, tail_text: str) -> str:
    """Eslesme kitap kunyesine benziyorsa sebebini dondur, yoksa bos.

    mid_text: anahtar kelime ile sayi arasinda kalan metin
    tail_text: sayidan hemen sonra gelen metin

    Kitap kunyesi iki isaretten taninir: anahtar kelime ile sayi arasinda
    tirnakli bir kitap adi bulunmasi (anahtar 'انظر "الدر المنثور" 2') ya
    da sayinin cilt/sayfa ayraci ile surmesi ('2/ 257'). Ikisi de kesin
    degildir; bu yuzden atfi elemez, yalnizca supheli isaretler.
    """
    if any(ch in mid_text for ch in _QUOTE_CHARS):
        return SUSPECT_BOOK_TITLE
    if _VOLUME_TAIL_RE.match(tail_text):
        return SUSPECT_VOLUME_PAGE
    return ""


def make_ref_id(tafsir_id: str, surah: int, ayah: int, ref_ayah: int,
                nth: int) -> str:
    """Atif icin kararli kimlik uret.

    Kimlik yalnizca atfin kendi bilgilerinden kurulur; listeye baska
    atiflar eklense ya da tarama tekrarlansa da degismez. Ayni ayette
    ayni hedefe birden cok atif varsa '#nth' ile ayrilir.
    """
    return f"{tafsir_id}/{surah}:{ayah}->{ref_ayah}#{nth}"


def _excerpt(content: str, start: int, end: int, margin: int) -> str:
    """Eslesmenin iki yanindan margin kadar karakter alip parca dondur."""
    left = max(0, start - margin)
    right = min(len(content), end + margin)
    text = content[left:right].strip()
    if left > 0:
        text = "..." + text
    if right < len(content):
        text = text + "..."
    return text


def _html_to_text(html: str) -> str:
    """HTML'i duz metne cevir.

    Sadece body icerigini alir, title/head/meta gibi unsurlari haric tutar.
    """
    try:
        soup = BeautifulSoup(html, "lxml")

        # Body icerigini al, yoksa tum metni al
        body = soup.find("body")
        if body:
            text = body.get_text(separator=" ", strip=True)
        else:
            # Body yoksa direkt text al (basit HTML/fragment durumu)
            text = soup.get_text(separator=" ", strip=True)

        # Fazla bosluklari temizle
        text = _MULTI_SPACE_RE.sub(" ", text)
        return text.strip()
    except Exception:
        # Parse hatasi durumunda eski yonteme don
        text = _TAG_RE.sub(" ", html)
        text = unescape(text)
        text = _MULTI_SPACE_RE.sub(" ", text)
        return text.strip()


@dataclass
class CrossRef:
    """Tespit edilen capraz referans."""
    source_id: str
    tafsir_id: str       # global tefsir ID (ornek: "001-001")
    tafsir_name: str
    surah: int
    ayah: int            # referansin bulundugu ayet
    ref_ayah: int        # yonlendirilen ayet
    in_project: bool     # projede mevcut mu
    snippet: str = ""    # eslesmenin bulundugu kisa metin parcasi
    context: str = ""    # karar icin genis baglam (iki yandan CONTEXT_CHARS)
    ref_id: str = ""     # kararli kimlik: "001-001/4:28->2#1"
    index: int = 0       # tarama sirasindaki 1 tabanli sira numarasi
    suspicious: bool = False     # sezgisel eleme supheli buldu mu
    suspicion_reason: str = ""   # supheliyse sebep kodu


MAX_KEYWORD_LENGTH = 200


def parse_keywords(text) -> list:
    """Virgulle ayrilmis arama kelimelerini listeye cevir.

    Bos parcalar ve tekrarlar atilir; sira korunur.
    """
    if not isinstance(text, str):
        return []
    result = []
    for part in text.split(","):
        part = part.strip()
        if part and part.lower() not in (r.lower() for r in result):
            result.append(part)
    return result


class CrossRefDetector:
    """Tefsir metinlerindeki capraz referanslari tespit eder.

    Arama kelimesi onceligi: proje ayari (keyword_overrides) > uygulama
    ayari (app_keywords) > kaynak config varsayilani.
    """

    def __init__(self, cache: CacheManager, tefsirs_config: dict,
                 sources_config: dict, app_keywords: dict = None):
        self._cache = cache
        self._tefsirs_config = tefsirs_config
        self._sources_config = sources_config
        self._app_keywords = dict(app_keywords or {})

    def scan(self, ayahs: list, tafsirs: list,
             keyword_overrides: dict = None,
             ignored_checker: Callable = None,
             progress_callback: Callable = None,
             extended_scan: bool = True,
             max_content_length: int = 40) -> list:
        """Projedeki tum ayet tefsirlerini tarayip capraz referanslari bul.

        ayahs: [{"surah": 1, "ayah": 1}, ...]
        tafsirs: ["001-001", "001-002", ...]
        keyword_overrides: {source_id: keyword} - kullanici degisiklikleri
        ignored_checker: fn(tafsir_id, surah, ayah) -> bool
        progress_callback: fn(scanned, total)
        extended_scan: True ise tum ayetleri tara, False ise sadece kisa
                       icerikleri tara (baska ayete yonlendirme yapan ayetler)
        max_content_length: Genisletilmemis aramada maksimum icerik uzunlugu

        Returns: CrossRef listesi
        """
        results = []
        project_ayahs = {(a["surah"], a["ayah"]) for a in ayahs}

        # Taranacak ogeleri hazirla
        items = []
        for tafsir_id in tafsirs:
            tafsir_info = self._tefsirs_config.get(tafsir_id)
            if not tafsir_info:
                continue
            source_id = tafsir_info["source_id"]
            source_tefsir_id = tafsir_info["source_tefsir_id"]
            tafsir_name = tafsir_info.get("name", tafsir_id)

            for ayah in ayahs:
                items.append({
                    "tafsir_id": tafsir_id,
                    "source_id": source_id,
                    "source_tefsir_id": source_tefsir_id,
                    "tafsir_name": tafsir_name,
                    "surah": ayah["surah"],
                    "ayah": ayah["ayah"],
                })

        total = len(items)
        for idx, item in enumerate(items):
            if progress_callback:
                progress_callback(idx, total)

            # Yoksayilmis ayetleri atla
            if ignored_checker and ignored_checker(
                item["tafsir_id"], item["surah"], item["ayah"]
            ):
                continue

            source_id = item["source_id"]

            # Anahtar kelimeyi belirle
            keywords = parse_keywords(
                self._get_keyword(source_id, keyword_overrides)
            )
            if not keywords:
                continue

            # Onbellekten oku
            content = self._cache.get_cached_content(
                source_id, item["surah"],
                item["source_tefsir_id"], item["ayah"]
            )
            if not content or content.strip() == NOT_FOUND_MARKER:
                continue

            # HTML'i duz metne cevir. Dipnotlar metinden atilmaz;
            # icine dusen eslesmeler asagida supheli isaretlenir.
            plain = _html_to_text(content)

            # Genisletilmemis aramada: sadece kisa icerikleri VEYA
            # icerik uzun ama keyword iceriyorsa tara
            if not extended_scan:
                # Icerik cok uzunsa ve keyword yoksa atla
                low = plain.lower()
                if len(plain) > max_content_length and not any(
                    kw.lower() in low for kw in keywords
                ):
                    continue

            # Referanslari bul; ayni konumu iki kelime yakalarsa bir kez
            refs = []
            seen_pos = set()
            for kw in keywords:
                for ref in self._find_refs(plain, kw):
                    if ref["pos"] in seen_pos:
                        continue
                    seen_pos.add(ref["pos"])
                    refs.append(ref)
            refs.sort(key=lambda r: r["pos"])
            # Ayni ayet icinde ayni hedefe birden cok atif olabilir;
            # kimligin kararli olmasi icin tekrar sayaci tutulur.
            occurrence = {}
            for ref in refs:
                ref_ayah = ref["ref_ayah"]
                if ref_ayah == item["ayah"]:
                    continue  # Kendine referans, atla
                if not is_valid_ayah(item["surah"], ref_ayah):
                    continue  # Surede olmayan ayet numarası ("bkz: 0")
                nth = occurrence.get(ref_ayah, 0) + 1
                occurrence[ref_ayah] = nth
                in_project = (item["surah"], ref_ayah) in project_ayahs
                results.append(CrossRef(
                    source_id=source_id,
                    tafsir_id=item["tafsir_id"],
                    tafsir_name=item["tafsir_name"],
                    surah=item["surah"],
                    ayah=item["ayah"],
                    ref_ayah=ref_ayah,
                    in_project=in_project,
                    snippet=ref["snippet"],
                    context=ref["context"],
                    ref_id=make_ref_id(
                        item["tafsir_id"], item["surah"], item["ayah"],
                        ref_ayah, nth
                    ),
                    suspicious=bool(ref["suspicion_reason"]),
                    suspicion_reason=ref["suspicion_reason"],
                ))

        # Sira numarasi: tarama sirasi ayet ve tefsir listesine bagli
        # oldugundan ayni proje icin her kosuda aynidir.
        for no, ref in enumerate(results, start=1):
            ref.index = no

        if progress_callback:
            progress_callback(total, total)

        return results

    def _get_keyword(self, source_id: str,
                     overrides: Optional[dict]) -> str:
        """Kaynak icin (virgullu) arama kelimesi metnini getir."""
        if overrides and source_id in overrides:
            return overrides[source_id] or ""
        return self.default_keyword(source_id)

    def default_keyword(self, source_id: str) -> str:
        """Proje ayari yokken gecerli kelime: uygulama ayari > config."""
        if source_id in self._app_keywords:
            return self._app_keywords[source_id] or ""
        source_config = self._sources_config.get(source_id, {})
        return source_config.get("cross_ref_keyword", "") or ""

    def _find_refs(self, content: str, keyword: str) -> list:
        """Icerik icinde anahtar kelimeyi arayip ayet numaralarini dondur.

        Keyword ile sayi arasinda ek kelimeler (ornek: 'Ayet:', 'ayet')
        olabilir. Ayrica keyword sonundaki noktalama (: veya .) esnek
        sekilde eslenir.

        Sezgisel eleme hicbir atfi dusurmez: kitap kunyesine ya da dipnota
        benzeyen eslesmeler yalnizca supheli isaretlenir, son karari
        kullanici baglama bakarak verir.

        Returns: [{"ref_ayah", "snippet", "context", "suspicion_reason"}, ...]
        """
        # Keyword sonundaki noktalama isaretini esneklestir
        # Arada en fazla 2 ek kelimeye izin ver (ornek: "Ayet:" veya "Ayet: ")
        kw = keyword.strip()
        # Ara kelime: sadece harflerden olusan kelime + opsiyonel noktalama
        mid = r"(?:[^\d\s]+[.:]?\s*)"
        # Yalnız boşluk/noktalamadan oluşan anahtar kelime her sayıyı
        # atıf sanardı
        if not kw.rstrip(".:").strip():
            return []
        if kw and kw[-1] in (":", "."):
            kw_base = re.escape(kw[:-1])
            pattern = kw_base + r"[.:]?\s*(" + mid + r"{0,2})(\d+)"
        else:
            pattern = re.escape(kw) + r"\s*(" + mid + r"{0,2})(\d+)"

        notes = footnote_spans(content)

        results = []
        for match in re.finditer(pattern, content, re.IGNORECASE):
            # Kitap kunyesi ve dipnot: elenmez, supheli isaretlenir
            reason = book_citation_reason(
                match.group(1), content[match.end():match.end() + 8]
            )
            if not reason and in_spans(match.start(), notes):
                reason = SUSPECT_FOOTNOTE
            ayah_no = int(match.group(2))
            results.append({
                "pos": match.end(),
                "ref_ayah": ayah_no,
                "snippet": _excerpt(content, match.start(), match.end(), 40),
                "context": _excerpt(
                    content, match.start(), match.end(), CONTEXT_CHARS
                ),
                "suspicion_reason": reason,
            })
        return results

    def get_source_keywords(self, tafsirs: list,
                            overrides: dict = None) -> dict:
        """Projedeki tefsirlerin kaynaklarinin gecerli kelimelerini getir.

        "default" proje ayari olmasaydi gecerli olacak kelimedir.

        Returns: {source_id: {"name": str, "keyword": str}}
        """
        result = {}
        for tafsir_id in tafsirs:
            tafsir_info = self._tefsirs_config.get(tafsir_id)
            if not tafsir_info:
                continue
            source_id = tafsir_info["source_id"]
            if source_id in result:
                continue
            source_config = self._sources_config.get(source_id, {})
            result[source_id] = {
                "name": source_config.get("name", source_id),
                "keyword": self._get_keyword(source_id, overrides),
                "default": self.default_keyword(source_id),
            }
        return result
