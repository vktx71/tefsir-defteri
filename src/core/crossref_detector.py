"""Capraz referans tespit modulu."""

import re
from dataclasses import dataclass
from html import unescape
from typing import Callable, Optional

from bs4 import BeautifulSoup

from src.core.cache import CacheManager, NOT_FOUND_MARKER

# HTML etiketlerini temizlemek icin
_TAG_RE = re.compile(r"<[^>]+>")
_MULTI_SPACE_RE = re.compile(r"\s+")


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
    snippet: str = ""    # eslesmenin bulundugu metin parcasi


class CrossRefDetector:
    """Tefsir metinlerindeki capraz referanslari tespit eder."""

    def __init__(self, cache: CacheManager, tefsirs_config: dict,
                 sources_config: dict):
        self._cache = cache
        self._tefsirs_config = tefsirs_config
        self._sources_config = sources_config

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
            keyword = self._get_keyword(source_id, keyword_overrides)
            if not keyword:
                continue

            # Onbellekten oku
            content = self._cache.get_cached_content(
                source_id, item["surah"],
                item["source_tefsir_id"], item["ayah"]
            )
            if not content or content.strip() == NOT_FOUND_MARKER:
                continue

            # HTML'i duz metne cevir
            plain = _html_to_text(content)

            # Genisletilmemis aramada: sadece kisa icerikleri VEYA
            # icerik uzun ama keyword iceriyorsa tara
            if not extended_scan:
                # Icerik cok uzunsa ve keyword yoksa atla
                if len(plain) > max_content_length and keyword.lower() not in plain.lower():
                    continue

            # Referanslari bul
            refs = self._find_refs(plain, keyword)
            for ref_ayah, snippet in refs:
                if ref_ayah == item["ayah"]:
                    continue  # Kendine referans, atla
                in_project = (item["surah"], ref_ayah) in project_ayahs
                results.append(CrossRef(
                    source_id=source_id,
                    tafsir_id=item["tafsir_id"],
                    tafsir_name=item["tafsir_name"],
                    surah=item["surah"],
                    ayah=item["ayah"],
                    ref_ayah=ref_ayah,
                    in_project=in_project,
                    snippet=snippet,
                ))

        if progress_callback:
            progress_callback(total, total)

        return results

    def _get_keyword(self, source_id: str,
                     overrides: Optional[dict]) -> str:
        """Kaynak icin anahtar kelimeyi getir."""
        if overrides and source_id in overrides:
            return overrides[source_id]
        source_config = self._sources_config.get(source_id, {})
        return source_config.get("cross_ref_keyword", "")

    def _find_refs(self, content: str, keyword: str) -> list:
        """Icerik icinde anahtar kelimeyi arayip ayet numaralarini dondur.

        Keyword ile sayi arasinda ek kelimeler (ornek: 'Ayet:', 'ayet')
        olabilir. Ayrica keyword sonundaki noktalama (: veya .) esnek
        sekilde eslenir.

        Returns: [(ayah_no, snippet), ...]
        """
        # Keyword sonundaki noktalama isaretini esneklestir
        # Arada en fazla 2 ek kelimeye izin ver (ornek: "Ayet:" veya "Ayet: ")
        kw = keyword.strip()
        # Ara kelime: sadece harflerden olusan kelime + opsiyonel noktalama
        mid = r"(?:[^\d\s]+[.:]?\s*)"
        if kw and kw[-1] in (":", "."):
            kw_base = re.escape(kw[:-1])
            pattern = kw_base + r"[.:]?\s*" + mid + r"{0,2}(\d+)"
        else:
            pattern = re.escape(kw) + r"\s*" + mid + r"{0,2}(\d+)"

        results = []
        for match in re.finditer(pattern, content, re.IGNORECASE):
            ayah_no = int(match.group(1))
            # Eslesme etrafinda snippet olustur
            start = max(0, match.start() - 40)
            end = min(len(content), match.end() + 40)
            snippet = content[start:end].strip()
            if start > 0:
                snippet = "..." + snippet
            if end < len(content):
                snippet = snippet + "..."
            results.append((ayah_no, snippet))
        return results

    def get_source_keywords(self, tafsirs: list) -> dict:
        """Projedeki tefsirlerin kaynaklarinin anahtar kelimelerini getir.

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
                "keyword": source_config.get("cross_ref_keyword", ""),
            }
        return result
