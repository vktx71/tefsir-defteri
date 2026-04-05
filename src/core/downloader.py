"""İndirme yöneticisi."""

import json
import random
import re
import time
from pathlib import Path
from typing import Callable, List, Optional
from urllib.parse import urljoin, urlparse

import requests
from bs4 import BeautifulSoup

from src.core.cache import CacheManager, NOT_FOUND_MARKER
from src.i18n import tr


ENCODINGS_TO_TRY = ["utf-8", "windows-1256", "windows-1254", "iso-8859-9", "latin-1"]
TURKISH_CHARS = set("sgiouccSGIOUCC")


def detect_encoding(raw_bytes: bytes) -> str:
    """Karakter kodlamasını tespit et.

    Sırasıyla utf-8, windows-1254, iso-8859-9, latin-1 dener.
    Türkçe karakter doğrulaması yapar.
    """
    for encoding in ENCODINGS_TO_TRY:
        try:
            text = raw_bytes.decode(encoding)
            # Türkçe karakter doğrulaması
            if any(c in text for c in TURKISH_CHARS):
                return encoding
        except (UnicodeDecodeError, LookupError):
            continue

    return "utf-8"


class DownloadManager:
    """Tefsir indirme yöneticisi."""

    def __init__(self, cache: CacheManager, sources_config: dict = None,
                 sureler_config: list = None):
        self.cache = cache
        self.delay_range = (2.25, 5.25)
        self.sources_config = sources_config or {}
        self._detected_encoding = {}
        self._session = requests.Session()
        self._session.headers.update({
            "User-Agent": "TefsirDizini/1.0"
        })
        # Sayfa tabanlı kaynaklar için sure slug haritası
        self._surah_slug_map: dict = {}
        if sureler_config:
            for s in sureler_config:
                self._surah_slug_map[s['no']] = self._make_slug(s['name'])

    @staticmethod
    def _make_slug(name: str) -> str:
        """Sure adını URL slug'ına çevir (tahavi.com formatı)."""
        s = name.lower().replace("'", "").replace("\u2019", "")
        s = s.replace(" ", "-")
        s = re.sub(r'[^a-z0-9-]', '', s)
        return s

    @staticmethod
    def make_slug_for_surah(surah_no: int, surahs_config: list) -> str:
        """Sure numarasından URL slug döndür. GUI kodu da kullanabilir."""
        for s in surahs_config:
            if s.get('no') == surah_no:
                return DownloadManager._make_slug(s['name'])
        return ""

    def _build_url(self, source_config: dict, tefsir_no: str,
                   surah: int, ayah: int) -> str:
        """İndirme URL'si oluştur."""
        pattern = source_config["url_pattern"]
        # String slug'lar (örn. alim.org) için int dönüşümü denenip geri düşülür
        try:
            tefsir_no_val = int(tefsir_no)
        except (ValueError, TypeError):
            tefsir_no_val = tefsir_no
        return pattern.format(
            tefsir_no=tefsir_no_val,
            sure_no=surah,
            ayet_no=ayah
        )

    def _download_raw(self, url: str, verify_ssl: bool = True) -> tuple:
        """URL'den raw bytes olarak indir.

        Returns: (content_bytes veya None, is_not_found)
        """
        try:
            response = self._session.get(
                url, timeout=30, verify=verify_ssl
            )
            if response.status_code == 200:
                return response.content, False
            elif response.status_code == 404:
                return None, True
            else:
                return None, False
        except requests.RequestException:
            return None, False

    def _extract_json_content(self, raw_bytes: bytes,
                              source_config: dict) -> Optional[str]:
        """JSON API yanıtından HTML içeriğini çıkart.

        json_content_path örneği: "verse.tafsirs.0.text"
        """
        import json as _json
        try:
            data = _json.loads(raw_bytes.decode("utf-8"))
        except (ValueError, UnicodeDecodeError):
            return None

        key_path = source_config.get("json_content_path", "")
        if not key_path:
            return None

        # Nokta ile ayrılmış yolu gez; sayı ise list index kullan
        parts = key_path.split(".")
        obj = data
        try:
            for part in parts:
                if part.isdigit():
                    obj = obj[int(part)]
                else:
                    obj = obj[part]
        except (KeyError, IndexError, TypeError):
            return None

        content = str(obj) if obj else None
        return content if content else None

    def _extract_iframe_content(self, html: str,
                                source_config: dict) -> str:
        """Sayfadaki iframe içeriğini HTTP ile çekip döndür.

        iframe bulunamazsa veya indirme başarısız olursa orijinal html döner.
        """
        soup = BeautifulSoup(html, "lxml")

        iframe_name = source_config.get("iframe_name")
        iframe = (
            soup.find("iframe", {"name": iframe_name})
            if iframe_name
            else soup.find("iframe")
        )

        if not iframe or not iframe.get("src"):
            return html

        src = iframe["src"]
        if not src.startswith("http"):
            pattern = source_config.get("url_pattern", "")
            if pattern:
                parsed = urlparse(pattern)
                base = f"{parsed.scheme}://{parsed.netloc}"
            else:
                return html
            src = urljoin(base + "/", src.lstrip("/"))

        verify_ssl = source_config.get("verify_ssl", True)
        try:
            response = self._session.get(src, timeout=30, verify=verify_ssl)
            if response.status_code == 200:
                return self._decode_content(
                    response.content, source_config["id"]
                )
        except requests.RequestException:
            pass

        return html

    def _extract_content_by_selector(self, html: str,
                                     selector: str) -> Optional[str]:
        """CSS benzeri seçiciyle içerik bloğunu çıkart.

        Desteklenen format: "tag.class1.class2" veya "tag#id"
        Eşleşme bulunamazsa None döner.
        """
        soup = BeautifulSoup(html, "lxml")

        # "tag.class" ya da "tag#id" ayrıştır
        tag_name = None
        css_class = None
        css_id = None

        if "#" in selector:
            parts = selector.split("#", 1)
            tag_name = parts[0] or None
            css_id = parts[1]
        elif "." in selector:
            parts = selector.split(".", 1)
            tag_name = parts[0] or None
            css_class = parts[1].replace(".", " ")

        kwargs = {}
        if css_class:
            kwargs["class_"] = css_class
        if css_id:
            kwargs["id"] = css_id

        el = soup.find(tag_name, **kwargs) if kwargs else soup.find(tag_name)
        if el is None:
            return None

        return "".join(str(c) for c in el.children)

    def _download_page_based(self, source_config: dict,
                             surah: int) -> Optional[str]:
        """Sayfa tabanlı kaynaktan sure sayfasını indir (tahavi.com vb.)."""
        url_template = source_config.get("url_template", "")
        if not url_template:
            return None

        slug = self._surah_slug_map.get(surah)
        if not slug:
            return None

        url = url_template.format(slug=slug)
        verify_ssl = source_config.get("verify_ssl", True)

        raw, is_not_found = self._download_raw(url, verify_ssl=verify_ssl)
        if is_not_found:
            return NOT_FOUND_MARKER
        if raw is None:
            return None

        content = self._decode_content(raw, source_config["id"])
        if content is None:
            return None

        # İçerik seçicisi varsa menü/header/footer'ı ayıkla
        selector = source_config.get("content_selector", "")
        if selector:
            extracted = self._extract_content_by_selector(content, selector)
            if extracted:
                return extracted

        return content

    def _decode_content(self, raw_bytes: bytes,
                        source_id: str) -> Optional[str]:
        """İçerik kodlamasını çözümle."""
        # Kaynakta sabit kodlama tanımlanmışsa doğrudan kullan
        source_config = self.sources_config.get(source_id, {})
        forced_encoding = source_config.get("encoding")
        if forced_encoding:
            return raw_bytes.decode(forced_encoding, errors="replace")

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

        Önbellekte varsa oradan döndürür. Yoksa indirir ve kaydeder.
        İndirme sonrası dosyanın diske yazıldığını doğrular.
        Başarısız olursa max_retries kadar yeniden dener.
        """
        # Önbellek kontrolü
        cached = self.cache.get_cached_content(
            source_id, surah, tefsir_id, ayah
        )
        if cached is not None:
            return cached

        # URL oluştur
        source_config = self.sources_config.get(source_id)
        if not source_config:
            return None

        source_type = source_config.get("source_type", "html")

        # Henüz desteklenmeyen kaynak tipleri
        if source_type in ("diyanet", "sure_based"):
            return None

        # Sayfa tabanlı kaynak (tahavi.com vb.): slug ile indir
        if source_type == "page_based":
            content = self._download_page_based(source_config, surah)
            if content is None:
                return None
            if content == NOT_FOUND_MARKER:
                self.cache.save_not_found(source_id, surah, tefsir_id, ayah)
                return NOT_FOUND_MARKER
            self.cache.save_to_cache(
                source_id, surah, tefsir_id, ayah, content
            )
            return (
                content
                if self.cache.is_cached(source_id, surah, tefsir_id, ayah)
                else None
            )

        if not source_config.get("url_pattern"):
            return None

        verify_ssl = source_config.get("verify_ssl", True)
        requires_iframe = source_config.get("requires_iframe_extraction", False)
        url = self._build_url(source_config, tefsir_id, surah, ayah)

        for attempt in range(max_retries):
            # Indir
            raw, is_not_found = self._download_raw(url, verify_ssl=verify_ssl)
            if is_not_found:
                self.cache.save_not_found(
                    source_id, surah, tefsir_id, ayah
                )
                return NOT_FOUND_MARKER
            if raw is None:
                if attempt < max_retries - 1:
                    time.sleep(1)
                continue

            # İçerik tipine göre işle
            if source_type == "json_api":
                content = self._extract_json_content(raw, source_config)
            else:
                content = self._decode_content(raw, source_id)
                if content and requires_iframe:
                    content = self._extract_iframe_content(
                        content, source_config
                    )
                elif content:
                    selector = source_config.get("content_selector", "")
                    if selector:
                        extracted = self._extract_content_by_selector(
                            content, selector
                        )
                        if extracted:
                            content = extracted

            if content is None:
                if attempt < max_retries - 1:
                    time.sleep(1)
                continue

            # Önbelleğe kaydet
            self.cache.save_to_cache(
                source_id, surah, tefsir_id, ayah, content
            )

            # Dosyanın yazıldığını doğrula
            if self.cache.is_cached(source_id, surah, tefsir_id, ayah):
                return content

            # Doğrulama başarısız, tekrar dene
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

        # Önce cached olanları say, her 50 dosyada bir UI güncelle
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
