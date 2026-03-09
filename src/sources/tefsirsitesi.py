"""tefsirsitesi.com kaynağı (ID: 001)."""

import json
from pathlib import Path
from typing import List, Dict, Optional

import requests
from bs4 import BeautifulSoup

from src.sources.base import BaseSource, TafsirContent
from src.core.downloader import detect_encoding


class TefsirSitesiSource(BaseSource):
    """tefsirsitesi.com tefsir kaynağı."""

    URL_PATTERN = (
        "http://www.tefsirsitesi.com/Veri/Tefsir/T{tefsir_no:03d}"
        "/Turkce/{sure_no:03d}/{ayet_no:03d}.htm"
    )

    def __init__(self, config: dict = None, tefsirs_config: dict = None):
        self._config = config or {}
        self._tefsirs_config = tefsirs_config or {}
        self._session = requests.Session()
        self._session.headers.update({
            "User-Agent": "TefsirDizini/1.0"
        })
        self._detected_encoding = None

    @property
    def source_id(self) -> str:
        return "001"

    @property
    def name(self) -> str:
        return "Tefsir Sitesi"

    @property
    def language(self) -> str:
        return "tr"

    def get_available_tafsirs(self) -> List[Dict]:
        """Bu kaynaktaki mevcut tefsirleri listele."""
        result = []
        for tid, info in self._tefsirs_config.items():
            if info.get("source_id") == self.source_id:
                result.append({
                    "id": tid,
                    "name": info["name"],
                    "author": info.get("author", ""),
                    "language": info.get("language", "tr")
                })
        return result

    def _build_url(self, surah: int, ayah: int, tefsir_id: str) -> str:
        """İndirme URL'si oluştur."""
        return self.URL_PATTERN.format(
            tefsir_no=int(tefsir_id),
            sure_no=surah,
            ayet_no=ayah
        )

    def _extract_iframe_content(self, html: str) -> str:
        """Iframe içeriğini çıkart.

        tefsirsitesi.com sayfalarında tefsir içeriği SolTefsir
        isimli iframe içinde olabilir. Bu durumda iframe src'sinden
        içeriği ayrı indirir.
        """
        soup = BeautifulSoup(html, "lxml")

        iframe = soup.find("iframe", {"name": "SolTefsir"})
        if iframe and iframe.get("src"):
            iframe_url = iframe["src"]
            if not iframe_url.startswith("http"):
                iframe_url = (
                    "http://www.tefsirsitesi.com" + iframe_url
                )
            try:
                response = self._session.get(iframe_url, timeout=30)
                if response.status_code == 200:
                    return self._decode(response.content)
            except requests.RequestException:
                pass

        return html

    def _decode(self, raw_bytes: bytes) -> str:
        """İçerik kodlamasını çözümle."""
        if self._detected_encoding:
            try:
                return raw_bytes.decode(self._detected_encoding)
            except UnicodeDecodeError:
                pass

        encoding = detect_encoding(raw_bytes)
        self._detected_encoding = encoding
        return raw_bytes.decode(encoding, errors="replace")

    def download_ayah(self, surah: int, ayah: int,
                      tafsir_id: str) -> TafsirContent:
        """Bir ayetin tefsirini indir."""
        url = self._build_url(surah, ayah, tafsir_id)

        try:
            response = self._session.get(url, timeout=30)

            if response.status_code == 404:
                return TafsirContent(
                    surah=surah, ayah=ayah,
                    tafsir_id=tafsir_id,
                    html_content="",
                    exists=False
                )

            if response.status_code != 200:
                return TafsirContent(
                    surah=surah, ayah=ayah,
                    tafsir_id=tafsir_id,
                    html_content="",
                    exists=False,
                    error=f"HTTP {response.status_code}"
                )

            content = self._decode(response.content)

            # Iframe içeriğini çıkart
            if self._config.get("requires_iframe_extraction", False):
                content = self._extract_iframe_content(content)

            return TafsirContent(
                surah=surah, ayah=ayah,
                tafsir_id=tafsir_id,
                html_content=content,
                exists=True
            )

        except requests.RequestException as e:
            return TafsirContent(
                surah=surah, ayah=ayah,
                tafsir_id=tafsir_id,
                html_content="",
                exists=False,
                error=str(e)
            )

    def check_ayah_exists(self, surah: int, ayah: int,
                          tafsir_id: str) -> bool:
        """Bir ayet tefsirinin mevcut olup olmadığını kontrol et."""
        url = self._build_url(surah, ayah, tafsir_id)
        try:
            response = self._session.head(url, timeout=10)
            return response.status_code == 200
        except requests.RequestException:
            return False
