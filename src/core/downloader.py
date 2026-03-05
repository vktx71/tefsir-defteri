"""Indirme yoneticisi."""

import json
import random
import time
from pathlib import Path
from typing import Callable, Optional

import requests

from src.core.cache import CacheManager, NOT_FOUND_MARKER
from src.i18n import tr


ENCODINGS_TO_TRY = ["utf-8", "windows-1254", "iso-8859-9", "latin-1"]
TURKISH_CHARS = set("sgiouccSGIOUCC")


def detect_encoding(raw_bytes: bytes) -> str:
    """Karakter kodlamasini tespit et.

    Sirasyla utf-8, windows-1254, iso-8859-9, latin-1 dener.
    Turkce karakter dogrulamasi yapar.
    """
    for encoding in ENCODINGS_TO_TRY:
        try:
            text = raw_bytes.decode(encoding)
            # Turkce karakter dogrulamasi
            if any(c in text for c in TURKISH_CHARS):
                return encoding
        except (UnicodeDecodeError, LookupError):
            continue

    return "utf-8"


class DownloadManager:
    """Tefsir indirme yoneticisi."""

    def __init__(self, cache: CacheManager, sources_config: dict = None):
        self.cache = cache
        self.delay_range = (2.25, 5.25)
        self.sources_config = sources_config or {}
        self._detected_encoding = {}
        self._session = requests.Session()
        self._session.headers.update({
            "User-Agent": "TefsirDizini/1.0"
        })

    def _build_url(self, source_config: dict, tefsir_no: str,
                   surah: int, ayah: int) -> str:
        """Indirme URL'si olustur."""
        pattern = source_config["url_pattern"]
        return pattern.format(
            tefsir_no=int(tefsir_no),
            sure_no=surah,
            ayet_no=ayah
        )

    def _download_raw(self, url: str) -> tuple:
        """URL'den raw bytes olarak indir.

        Returns: (content_bytes veya None, is_not_found)
        """
        try:
            response = self._session.get(url, timeout=30)
            if response.status_code == 200:
                return response.content, False
            elif response.status_code == 404:
                return None, True
            else:
                return None, False
        except requests.RequestException:
            return None, False

    def _decode_content(self, raw_bytes: bytes,
                        source_id: str) -> Optional[str]:
        """Icerik kodlamasini cozumle."""
        if source_id in self._detected_encoding:
            encoding = self._detected_encoding[source_id]
            try:
                return raw_bytes.decode(encoding)
            except UnicodeDecodeError:
                pass

        encoding = detect_encoding(raw_bytes)
        self._detected_encoding[source_id] = encoding
        return raw_bytes.decode(encoding, errors="replace")

    def download_ayah(self, source_id: str, tefsir_id: str,
                      surah: int, ayah: int,
                      max_retries: int = 3) -> Optional[str]:
        """Tek bir ayet tefsirini indir.

        Onbellekte varsa oradan dondurur. Yoksa indirir ve kaydeder.
        Indirme sonrasi dosyanin diske yazildigini dogrular.
        Basarisiz olursa max_retries kadar yeniden dener.
        """
        # Onbellek kontrolu
        cached = self.cache.get_cached_content(
            source_id, surah, tefsir_id, ayah
        )
        if cached is not None:
            return cached

        # URL olustur
        source_config = self.sources_config.get(source_id)
        if not source_config:
            return None

        url = self._build_url(source_config, tefsir_id, surah, ayah)

        for attempt in range(max_retries):
            # Indir
            raw, is_not_found = self._download_raw(url)
            if is_not_found:
                self.cache.save_not_found(
                    source_id, surah, tefsir_id, ayah
                )
                return NOT_FOUND_MARKER
            if raw is None:
                if attempt < max_retries - 1:
                    time.sleep(1)
                continue

            # Kodlama cozumle
            content = self._decode_content(raw, source_id)
            if content is None:
                if attempt < max_retries - 1:
                    time.sleep(1)
                continue

            # Onbellege kaydet
            self.cache.save_to_cache(
                source_id, surah, tefsir_id, ayah, content
            )

            # Dosyanin yazildigini dogrula
            if self.cache.is_cached(source_id, surah, tefsir_id, ayah):
                return content

            # Dogrulama basarisiz, tekrar dene
            if attempt < max_retries - 1:
                time.sleep(1)

        return None

    def download_with_progress(self, items: list,
                               progress_callback: Callable = None,
                               cancel_check: Callable = None) -> dict:
        """Birden fazla ayeti ilerleme bildirimi ile indir.

        items: [{"source_id", "tefsir_id", "surah", "ayah"}, ...]
        progress_callback: fn(cached, downloaded, remaining, current_item)
        cancel_check: fn() -> bool (iptal kontrolu)

        Returns: {"cached": int, "downloaded": int, "errors": int}
        """
        stats = {"cached": 0, "downloaded": 0, "errors": 0}
        total = len(items)

        # Once cached olanlari say, her 50 dosyada bir UI guncelle
        uncached = []
        for i, item in enumerate(items):
            if cancel_check and cancel_check():
                return stats
            if self.cache.is_cached(
                item["source_id"], item["surah"],
                item["tefsir_id"], item["ayah"]
            ):
                stats["cached"] += 1
                if progress_callback and stats["cached"] % 50 == 0:
                    progress_callback(
                        stats["cached"], 0,
                        total - (i + 1), None
                    )
            else:
                uncached.append(item)

        # Cache tarama bitti, son durumu bildir
        if progress_callback:
            progress_callback(
                stats["cached"], 0, len(uncached), None
            )

        # Sadece indirilmesi gereken dosyalari isle
        for i, item in enumerate(uncached):
            if cancel_check and cancel_check():
                break

            content = self.download_ayah(
                item["source_id"], item["tefsir_id"],
                item["surah"], item["ayah"]
            )

            if content is not None:
                stats["downloaded"] += 1
            else:
                stats["errors"] += 1

            remaining = len(uncached) - (i + 1)
            if progress_callback:
                progress_callback(
                    stats["cached"], stats["downloaded"],
                    remaining, item
                )

            # Rate limiting
            if remaining > 0 and content is not None:
                delay = random.uniform(*self.delay_range)
                time.sleep(delay)

        return stats

    def prepare_download_list(self, ayahs: list, tafsirs: list,
                              tefsirs_config: dict) -> list:
        """Indirme listesini hazirla.

        ayahs: [{"surah": 1, "ayah": 1}, ...]
        tafsirs: ["001-001", "001-002", ...]
        tefsirs_config: tefsirler.json icerigi

        Returns: [{"source_id", "tefsir_id", "surah", "ayah"}, ...]
        """
        items = []
        for tafsir_id in tafsirs:
            tafsir_info = tefsirs_config.get(tafsir_id)
            if not tafsir_info:
                continue

            source_id = tafsir_info["source_id"]
            source_tefsir_id = tafsir_info["source_tefsir_id"]

            for ayah in ayahs:
                items.append({
                    "source_id": source_id,
                    "tefsir_id": source_tefsir_id,
                    "surah": ayah["surah"],
                    "ayah": ayah["ayah"],
                    "tafsir_name": tafsir_info["name"]
                })

        return items
