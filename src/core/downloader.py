"""İndirme yöneticisi."""

import json
import random
import re
import threading
import time
from pathlib import Path
from typing import Callable, List, Optional
from urllib.parse import urljoin, urlparse

import requests
from bs4 import BeautifulSoup

from src.core.cache import CacheManager, NOT_FOUND_MARKER
from src.core.net_guard import (
    BlockedRequestError, allowed_hosts_from_pattern, safe_get
)
from src.utils.ayah_splitter import split_for_source
from src.i18n import tr


ENCODINGS_TO_TRY = ["utf-8", "windows-1254", "iso-8859-9", "windows-1256", "latin-1"]
TURKISH_CHARS = set("şğıöüçŞĞİÖÜÇ")


def detect_encoding(raw_bytes: bytes) -> str:
    """Karakter kodlamasını tespit et.

    Sırasıyla utf-8, windows-1254, iso-8859-9, windows-1256, latin-1 dener.
    Türkçeye özgü karakter içeren ilk kodlamayı döndürür. Metin katı
    UTF-8 olarak çözülebiliyorsa UTF-8 döner: tek baytlık Türkçe kodlamalar
    neredeyse hiçbir zaman geçerli UTF-8 üretmez, oysa emoji, Kiril ya da
    Çince içeren UTF-8 sayfa windows-1254 ile de "çözülebilir".
    """
    try:
        raw_bytes.decode("utf-8")
        return "utf-8"
    except UnicodeDecodeError:
        pass
    for encoding in ENCODINGS_TO_TRY:
        try:
            text = raw_bytes.decode(encoding)
            # Türkçe karakter doğrulaması
            if any(c in text for c in TURKISH_CHARS):
                return encoding
        except (UnicodeDecodeError, LookupError):
            continue

    return "utf-8"


# Tek bir ayet tefsiri indirmesinin sonucu
# Diyanet sure haritasi alinamadiginda ayni sure icin bu kadar saniye
# yeniden denenmez
DIYANET_MAP_FAILURE_TTL = 120

_SLUG_MAP_LOCK = threading.Lock()

RESULT_DOWNLOADED = "downloaded"
RESULT_NOT_FOUND = "not_found"
RESULT_ERROR = "error"
RESULT_CANCELLED = "cancelled"


def item_label(item: dict) -> str:
    """Indirme ogesini insan okunur tek satira cevir."""
    return tr.DOWNLOAD_ITEM_LINE.format(
        item.get("tafsir_name") or item.get("tefsir_id", ""),
        item.get("surah", ""),
        item.get("ayah", ""),
    )


def failure_entry(item: dict, reason: str) -> dict:
    """Basarisiz ogeyi sebebi ve gosterim satiriyla birlikte kaydet."""
    entry = dict(item)
    entry["reason"] = reason
    entry["label"] = tr.DOWNLOAD_ITEM_LINE_REASON.format(
        item.get("tafsir_name") or item.get("tefsir_id", ""),
        item.get("surah", ""),
        item.get("ayah", ""),
        reason,
    )
    return entry


class DownloadManager:
    """Tefsir indirme yöneticisi."""

    def __init__(self, cache: CacheManager, sources_config: dict = None,
                 sureler_config: list = None):
        self.cache = cache
        self.delay_range = (2.25, 5.25)
        self.sources_config = sources_config or {}
        CacheManager.register_source_markers(self.sources_config)
        if any(
            c.get("source_type") == "local"
            for c in self.sources_config.values()
        ):
            CacheManager.register_local_sources(self.sources_config)
        self._detected_encoding = {}
        # Kaynak bazında paralel indirme için thread'e özel session
        self._thread_local = threading.local()
        # Diyanet sure haritası bu koşuda inemediyse nedeni sure başına
        # saklanır; sonraki ayetler haritayı yeniden istemez, aynı nedeni alır.
        self._diyanet_map_failures = {}
        self._diyanet_map_lock = threading.Lock()
        # Sayfa tabanlı kaynaklar için sure slug haritası
        self._surah_slug_map: dict = {}
        self._ayah_counts: dict = {}
        # Bolumlu JSON kaynaklari (Tefsir Kutuphanesi): sure dosyasi bir
        # kez indirilir, surenin diger ayetleri bellekten cozulur
        self._section_json_cache: dict = {}
        self._section_json_lock = threading.Lock()
        self._slug_map_loaded = False
        if sureler_config:
            self._fill_slug_map(sureler_config)
            self._slug_map_loaded = True

    def _fill_slug_map(self, sureler_config: list):
        """Sure listesinden slug haritasını doldur."""
        for s in sureler_config:
            self._surah_slug_map[s['no']] = self._make_slug(s['name'])
            if s.get('ayah_count'):
                self._ayah_counts[s['no']] = int(s['ayah_count'])

    def _next_verse(self, surah: int, ayah: int) -> Optional[tuple]:
        """(sure, ayet) ciftinden sonra gelen ayet; Mushaf sonundaysa None."""
        self._get_surah_slug(surah)  # sure listesi yuklu degilse yukle
        count = self._ayah_counts.get(surah)
        if not count:
            return None
        if ayah < count:
            return surah, ayah + 1
        if surah < 114:
            return surah + 1, 1
        return None

    def _get_surah_slug(self, surah: int) -> str:
        """Sure numarası için URL slug'ı döndür.

        Sure listesi kurucuya verilmediyse (CLI ve ayarlar penceresi gibi
        çağrılar) paketle gelen sureler.json bir kez okunup harita kurulur.
        Aksi halde sayfa tabanlı kaynaklar sessizce indirilemez olur.
        """
        slug = self._surah_slug_map.get(surah)
        if slug:
            return slug
        # Paralel kaynak thread'leri aynı anda girebilir; harita
        # doldurulmadan "yüklendi" görülüp boş okunmamalı
        with _SLUG_MAP_LOCK:
            if not self._slug_map_loaded:
                try:
                    from src.utils.file_utils import (
                        get_resource_path, load_json
                    )
                    self._fill_slug_map(
                        load_json(get_resource_path("config/sureler.json"))
                    )
                except (OSError, ValueError, KeyError, TypeError):
                    return ""
                finally:
                    self._slug_map_loaded = True
            slug = self._surah_slug_map.get(surah)
        return slug or ""

    def _set_error(self, reason: str):
        """Son basarisizligin sebebini bu thread icin sakla.

        Kaynaklar paralel indirildigi icin sebep thread'e ozel tutulur;
        aksi halde bir kaynagin hatasi digerinin raporuna karisir.
        """
        self._thread_local.last_error = reason

    def take_last_error(self) -> str:
        """Saklanan hata sebebini al ve temizle."""
        reason = getattr(self._thread_local, "last_error", "")
        self._thread_local.last_error = ""
        return reason

    @property
    def _session(self) -> requests.Session:
        """Her thread kendi session'ını kullanır (paralel indirme)."""
        session = getattr(self._thread_local, "session", None)
        if session is None:
            session = requests.Session()
            session.headers.update({
                "User-Agent": (
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
                    "AppleWebKit/537.36 (KHTML, like Gecko) "
                    "Chrome/120.0.0.0 Safari/537.36"
                )
            })
            self._thread_local.session = session
        return session

    def get_source_delay(self, source_id: str) -> tuple:
        """Kaynağa özgü istek arası bekleme aralığını döndür."""
        source_config = self.sources_config.get(source_id, {})
        delay = source_config.get("request_delay", self.delay_range)
        return tuple(delay)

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

    def _download_raw(self, url: str, verify_ssl: bool = True,
                      check_redirect: bool = False,
                      max_retries: int = 1,
                      cancel_check: Optional[Callable] = None,
                      allowed_hosts=None) -> tuple:
        """URL'den raw bytes olarak indir.

        İstek ve her yönlendirme adımı alan adı, port ve IP açısından
        doğrulanır; yanıt boyutu sınırlanır.

        check_redirect=True ise istek hedef URL'den farklı bir yere yönlendiyse
        is_not_found=True döner (örn. tahavi.com olmayan sure sayfası → anasayfa).

        Geçici hatalarda (403/429/5xx, ağ hatası) artan bekleme ile
        max_retries denemeye kadar yeniden dener. 404 ve yönlendirme
        kalıcı sayılır, yeniden denenmez.

        Returns: (content_bytes veya None, is_not_found)
        """
        if allowed_hosts is None:
            allowed_hosts = allowed_hosts_from_pattern(url)

        for attempt in range(max_retries):
            try:
                response, final_url = safe_get(
                    self._session, url, allowed_hosts,
                    verify_ssl=verify_ssl, cancel_check=cancel_check
                )
                if response.status_code == 200:
                    if (check_redirect
                            and final_url.rstrip("/") != url.rstrip("/")):
                        return None, True
                    return response.content, False
                if response.status_code == 404:
                    return None, True
                self._set_error(
                    tr.DL_REASON_HTTP.format(response.status_code)
                )
            except BlockedRequestError:
                # Güvenlik denetiminden geçmeyen adres yeniden denenmez
                self._set_error(tr.DL_REASON_BLOCKED)
                return None, False
            except requests.RequestException as exc:
                self._set_error(
                    tr.DL_REASON_NETWORK.format(type(exc).__name__)
                )

            # Geçici hata: artan bekleme ile yeniden dene
            if attempt < max_retries - 1:
                if not self._interruptible_sleep(
                    3.0 * (attempt + 1), cancel_check
                ):
                    break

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

        # Yol cozuldu ama metin bos: kaynak bu ayet icin tefsir vermiyor
        # (quran.com bazi kitaplarda "text": "" dondurur). Bu bir hata
        # degil, "kaynakta yok" durumudur.
        content = str(obj) if obj else ""
        return content if content.strip() else NOT_FOUND_MARKER

    @staticmethod
    def _json_verse_keys(raw_bytes: bytes, path: str) -> list:
        """JSON yanitindaki ayet anahtarlarini [(sure, ayet), ...] dondur.

        path ornegi: "tafsir.verses" (quran.com: {"112:1": {...}, ...}).
        Anahtar yoksa ya da cozulemiyorsa bos liste doner.
        """
        try:
            obj = json.loads(raw_bytes.decode("utf-8"))
            for part in path.split("."):
                obj = obj[part]
        except (ValueError, UnicodeDecodeError, KeyError, TypeError):
            return []
        keys = obj.keys() if isinstance(obj, dict) else obj
        verses = []
        for key in keys or ():
            try:
                surah, ayah = str(key).split(":", 1)
                verses.append((int(surah), int(ayah)))
            except ValueError:
                continue
        return sorted(verses)

    def _is_shifted_group(self, verses: list) -> bool:
        """Grup bir ayet kaymis mi.

        Kayik verinin imzasi: ilk anahtar bir surenin son ayeti, kalan
        anahtarlarin hepsi sonraki surede (['111:5', '112:1', ...]).
        Sure siniri asan ama bir surenin basindan baslayan grup (Felak ile
        Nas'i birlikte aciklayan eserler gibi) gercek birlesik serhtir.
        """
        first_surah, first_ayah = verses[0]
        rest = verses[1:]
        if not rest or any(s != first_surah + 1 for s, _ in rest):
            return False
        self._get_surah_slug(first_surah)  # ayet sayilarini yukle
        return self._ayah_counts.get(first_surah) == first_ayah

    def _align_json_content(self, source_config: dict, tefsir_id: str,
                            surah: int, ayah: int, raw: bytes,
                            content: Optional[str], verify_ssl: bool,
                            cancel_check: Optional[Callable] = None) -> tuple:
        """quran.com gibi ayet gruplu JSON yanitinin hizasini denetle.

        Bazi quran.com tefsirlerinde gruplar bir ayet kayiktir: 112:1
        istendiginde anahtarlari ['111:5', '112:1', '112:2', '112:3'] olan
        ve Tebbet suresinin tefsirini tasiyan grup doner. Bu veride metin,
        ilk anahtarla BITEN gercek gruba aittir; istenen ayetin metni ise
        son anahtardan sonraki ayetle baslayan yanittadir. O yanit da ayni
        kayik imzayi tasimiyorsa metin dogrulanamaz, hizasiz sayilir.

        Kayiklik yalniz grubun sure sinirindaki imzasindan anlasilir
        (_is_shifted_group). Sure ici kayiklik anahtarlardan anlasilamaz.
        Istenen ayet anahtarlarda hic yoksa metin dogrulanamaz, hizasiz
        sayilir.

        Returns: ("ok", icerik) | ("misaligned", None) | ("retry", None)
        """
        path = source_config.get("json_verses_path")
        if not path:
            return "ok", content
        verses = self._json_verse_keys(raw, path)
        if not verses:
            return "ok", content
        wanted = (surah, ayah)
        if wanted not in verses:
            return "misaligned", None
        if verses[0] == wanted or not self._is_shifted_group(verses):
            return "ok", content

        # Kayik grup: istenen ayetin metni, son anahtardan sonraki ayetle
        # baslayan grupta olmali
        nxt = self._next_verse(*verses[-1])
        if nxt is None:
            return "misaligned", None
        url = self._build_url(source_config, tefsir_id, nxt[0], nxt[1])
        raw2, not_found = self._download_raw(
            url, verify_ssl=verify_ssl, cancel_check=cancel_check
        )
        if not_found:
            return "misaligned", None
        if raw2 is None:
            return "retry", None
        verses2 = self._json_verse_keys(raw2, path)
        # Kayma sonraki grupta da surmeli; surmuyorsa (eser yalniz ilk
        # anahtarin ayetini aciklamis olabilir) metin dogrulanamaz
        if (not verses2 or verses2[0] != nxt
                or not self._is_shifted_group(verses2)):
            return "misaligned", None
        return "ok", self._extract_json_content(raw2, source_config)

    def _extract_iframe_content(self, html: str,
                                source_config: dict) -> str:
        """Sayfadaki iframe içeriğini HTTP ile çekip döndür.

        iframe bulunamazsa orijinal html döner; iframe var ama içeriği
        indirilemezse None döner (çağıran yeniden dener).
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
        pattern = source_config.get("url_pattern", "")
        if not src.startswith("http"):
            if pattern:
                parsed = urlparse(pattern)
                base = f"{parsed.scheme}://{parsed.netloc}"
            else:
                return html
            src = urljoin(base + "/", src.lstrip("/"))

        # iframe hedefi kaynağın kendi alan adıyla sınırlanır; aksi
        # halde kaynak içeriği yerel ağa istek attırabilir
        allowed_hosts = allowed_hosts_from_pattern(pattern)
        if not allowed_hosts:
            return html

        verify_ssl = source_config.get("verify_ssl", True)
        try:
            response, _ = safe_get(
                self._session, src, allowed_hosts, verify_ssl=verify_ssl
            )
            if response.status_code == 200:
                return self._decode_content(
                    response.content, source_config["id"]
                )
            self._set_error(f"HTTP {response.status_code}")
        except (BlockedRequestError, requests.RequestException) as exc:
            self._set_error(str(exc))

        # iframe vardı ama içeriği alınamadı: dıştaki sarmalayıcı sayfa
        # tefsir değildir; önbelleğe yazılmasın, yeniden denensin
        return None

    def _extract_content_by_selector(self, html: str,
                                     selector: str,
                                     source_id: str = None) -> Optional[str]:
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

        # Altafsir: menü, ayet başlığı ve sayfalama elementlerini kaldır
        if self._uses_altafsir_cleaner(source_id):
            return self._clean_altafsir_content(el)

        return "".join(str(c) for c in el.children)

    def _uses_altafsir_cleaner(self, source_id: Optional[str]) -> bool:
        """Kaynak altafsir.com sayfa duzenini mi kullaniyor.

        Ayni site Arapca (005) ve Ingilizce (010) tefsirleri ayri
        LanguageID ile sunar; ikisi de ayni temizlik adimlarini ister.
        """
        if not source_id:
            return False
        config = self.sources_config.get(source_id, {})
        return (
            config.get("content_cleaner") == "altafsir"
            or source_id == "005"
        )

    def _matches_not_found(self, source_id: str, content: str) -> bool:
        """Sayfa, kaynagin "bu ayette tefsir yok" isaretini tasiyor mu."""
        return any(
            marker in content
            for marker in CacheManager.not_found_markers(source_id)
        )

    @staticmethod
    def is_meal_only(html: str) -> bool:
        """Sayfada ayet mealinden baska bir sey yok mu.

        tefsirkutuphanesi.net gibi siteler ayet obeklerini birlikte
        aciklar; obegin son ayetine tam metin, kalanlara yalniz meal
        satiri yazilir. Boyle bir sayfa "bu ayet icin mustakil aciklama
        yok" sayilir ki kitaba yalniz meal satiri girmesin.

        Kural: ilk paragraf kapanisindan (</p>) sonra gorunur metin
        kalmiyorsa sayfa yalniz mealdir. Paragraf etiketi hic yoksa
        kisa tek satirlik icerik de meal sayilir.
        """
        if not html:
            return True
        lowered = html.lower()
        idx = lowered.find("</p>")
        if idx == -1:
            text = BeautifulSoup(html, "lxml").get_text(" ", strip=True)
            return len(text.replace("\xa0", " ").strip(" ·")) < 400
        rest = html[idx + 4:]
        text = BeautifulSoup(rest, "lxml").get_text(" ", strip=True)
        return not text.replace("\xa0", " ").strip(" ·")

    @staticmethod
    def _clean_altafsir_content(container) -> Optional[str]:
        """Altafsir.com SearchResults div'inden sadece tefsir metnini çıkart.

        Menü (h2#AyahMenu), navigasyon tablosu, ayet başlığı (h2#AyahText),
        sayfalama ve label elementlerini kaldırır.
        """
        # Kaldırılacak elementler
        for sel in [
            ("h2", {"id": "AyahMenu"}),
            ("h2", {"id": "AyahText"}),
            ("label", {}),
            ("center", {}),
        ]:
            for tag in container.find_all(sel[0], sel[1]):
                tag.decompose()

        # Navigasyon tablosu (ilk tablo, class=TextArabic, link içeren)
        for table in container.find_all("table", class_="TextArabic"):
            if table.find("a", href=True):
                table.decompose()

        result = "".join(str(c) for c in container.children)
        return result.strip() if result.strip() else None

    def _clean_stale_altafsir_cache(self, html: str) -> Optional[str]:
        """Eski önbellekteki temizlenmemiş altafsir içeriğini temizle."""
        soup = BeautifulSoup(
            f"<div>{html}</div>", "lxml"
        )
        container = soup.find("div")
        if container is None:
            return None
        return self._clean_altafsir_content(container)

    def _get_diyanet_ayah_map(self, surah: int) -> dict:
        """Diyanet sure sayfasından ayet-tefsir ID haritasını al.

        Haritayı cache dizininde saklar, tekrar çekmez. İndirme başarısız
        olursa neden o surenin bütün ayetlerine taşınır ve aynı koşuda
        harita yeniden istenmez.
        Returns: {ayet_no: tefsir_id, ...}
        """
        with self._diyanet_map_lock:
            return self._get_diyanet_ayah_map_locked(surah)

    def _get_diyanet_ayah_map_locked(self, surah: int) -> dict:
        # Basarisizlik yalniz kisa bir sure hatirlanir: ayni toplu
        # indirmede ayni sure icin harita tekrar tekrar istenmez, ama ag
        # geri geldiginde uygulamayi yeniden baslatmak gerekmez
        kayit = self._diyanet_map_failures.get(surah)
        if kayit:
            onceki_hata, zaman = kayit
            if time.monotonic() - zaman < DIYANET_MAP_FAILURE_TTL:
                self._set_error(onceki_hata)
                return {}
            self._diyanet_map_failures.pop(surah, None)

        # Onbellekte var mı kontrol et
        map_dir = self.cache.cache_dir / "sources" / "003" / "_ayah_maps"
        map_file = map_dir / f"{surah:03d}.json"
        if map_file.exists():
            # Bozuk önbellek metaverisi indirmeyi düşürmemeli;
            # dosya yok sayılır ve yeniden üretilir
            try:
                with open(map_file, "r", encoding="utf-8") as f:
                    data = json.load(f)
                if isinstance(data, dict):
                    return data
            except (OSError, json.JSONDecodeError, UnicodeDecodeError):
                pass

        # Sure sayfasını indir
        url = f"https://kuran.diyanet.gov.tr/tefsir/sure/{surah}"
        raw, _ = self._download_raw(url)
        if raw is None:
            neden = tr.DL_REASON_SURAH_MAP.format(
                self.take_last_error() or tr.DL_REASON_UNKNOWN
            )
            self._diyanet_map_failures[surah] = (neden, time.monotonic())
            self._set_error(neden)
            return {}

        html = raw.decode("utf-8", errors="replace")
        soup = BeautifulSoup(html, "lxml")

        ayah_map = {}
        for a in soup.find_all("a", href=True):
            href = a["href"]
            if "ayet-tefsiri" not in href:
                continue
            match = re.search(
                r'/tefsir/([^/]+)/(\d+)/(\d+)(?:-(\d+))?-ayet-tefsiri',
                href
            )
            if not match:
                continue
            sure_slug = match.group(1)
            tefsir_id = match.group(2)
            start = int(match.group(3))
            end = int(match.group(4)) if match.group(4) else start
            for ayah_no in range(start, end + 1):
                ayah_map[str(ayah_no)] = {
                    "tefsir_id": tefsir_id,
                    "slug": sure_slug
                }

        if not ayah_map:
            # Engel ya da boş sayfa: nedeni yaz, aynı koşuda yeniden isteme
            neden = tr.DL_REASON_SURAH_MAP_EMPTY
            self._diyanet_map_failures[surah] = (neden, time.monotonic())
            self._set_error(neden)
            return {}

        # Haritayı cache'e kaydet
        if ayah_map:
            map_dir.mkdir(parents=True, exist_ok=True)
            with open(map_file, "w", encoding="utf-8") as f:
                json.dump(ayah_map, f, ensure_ascii=False)

        return ayah_map

    def _download_diyanet(self, source_config: dict,
                          surah: int, ayah: int) -> Optional[str]:
        """Diyanet Kur'an Yolu tefsirini indir."""
        ayah_map = self._get_diyanet_ayah_map(surah)
        if not ayah_map:
            return None

        ayah_info = ayah_map.get(str(ayah))
        if not ayah_info:
            return NOT_FOUND_MARKER

        tefsir_id = ayah_info["tefsir_id"]
        sure_slug = ayah_info["slug"]
        url = (
            f"https://kuran.diyanet.gov.tr/tefsir/"
            f"{sure_slug}/{tefsir_id}/{ayah}-ayet-tefsiri"
        )

        raw, is_not_found = self._download_raw(url)
        if is_not_found:
            return NOT_FOUND_MARKER
        if raw is None:
            return None

        content = raw.decode("utf-8", errors="replace")

        selector = source_config.get("content_selector", "")
        if selector:
            extracted = self._extract_content_by_selector(
                content, selector, source_id=source_config.get("id")
            )
            if extracted:
                return extracted

        return content

    def _fetch_page_content(self, url: str, source_config: dict,
                            max_retries: int = 3,
                            cancel_check: Optional[Callable] = None
                            ) -> Optional[str]:
        """Tek bir URL'den içeriği indir ve content_selector ile ayıkla.

        Yönlendirme veya 404 durumunda NOT_FOUND_MARKER döner. Geçici
        hatalarda (403/429 vb.) artan bekleme ile yeniden dener.
        """
        verify_ssl = source_config.get("verify_ssl", True)
        raw, is_not_found = self._download_raw(
            url, verify_ssl=verify_ssl, check_redirect=True,
            max_retries=max_retries, cancel_check=cancel_check
        )
        if is_not_found:
            return NOT_FOUND_MARKER
        if raw is None:
            return None

        content = self._decode_content(raw, source_config["id"])
        if content is None:
            return None

        selector = source_config.get("content_selector", "")
        if selector:
            extracted = self._extract_content_by_selector(
                content, selector, source_id=source_config.get("id")
            )
            if extracted:
                return extracted
            return NOT_FOUND_MARKER

        return content

    @staticmethod
    def _interruptible_sleep(seconds: float,
                             cancel_check: Optional[Callable] = None) -> bool:
        """Kısa adımlarla uyu; iptal edilirse False döndür."""
        elapsed = 0.0
        while elapsed < seconds:
            if cancel_check and cancel_check():
                return False
            step = min(0.25, seconds - elapsed)
            time.sleep(step)
            elapsed += step
        return True

    def _download_page_based(self, source_config: dict, surah: int,
                             cancel_check: Optional[Callable] = None,
                             max_retries: int = 3
                             ) -> Optional[str]:
        """Sayfa tabanlı kaynaktan sure içeriğini indir (tahavi.com vb.).

        paginated=true ise /2/, /3/, ... alt sayfaları da indirir ve
        tüm bölüm içeriklerini birleştirir. cancel_check True dönerse
        işlem yarıda kesilir ve None döner (eksik içerik kaydedilmez).
        Ara sayfalardan biri geçici hatayla inemezse (yeniden denemelere
        rağmen) indirme bütünüyle başarısız sayılır; kısmi içerik
        önbelleğe yazılmaz.
        """
        overrides = source_config.get("surah_url_overrides", {})
        base_url = overrides.get(str(surah))

        if not base_url:
            url_template = source_config.get("url_template", "")
            if not url_template:
                self._set_error(tr.DL_REASON_NO_SOURCE)
                return None
            slug = self._get_surah_slug(surah)
            if not slug:
                self._set_error(tr.DL_REASON_NO_SURAH_URL)
                return None
            base_url = url_template.format(slug=slug)

        # İlk sayfayı indir
        first = self._fetch_page_content(
            base_url, source_config,
            max_retries=max_retries, cancel_check=cancel_check
        )
        if first is None or first == NOT_FOUND_MARKER:
            return first

        # Sayfalama desteği yoksa tek sayfayı döndür
        if not source_config.get("paginated"):
            return first

        # Tüm bölümleri birleştir: /2/, /3/, ...
        parts = [first]
        page_num = 2
        base = base_url.rstrip("/")
        delay_range = source_config.get("request_delay", self.delay_range)
        while page_num <= 50:  # Güvenlik sınırı
            if not self._interruptible_sleep(
                random.uniform(*delay_range), cancel_check
            ):
                # İptal edildi: eksik birleştirilmiş içerik döndürme
                return None
            page_url = f"{base}/{page_num}/"
            page_content = self._fetch_page_content(
                page_url, source_config,
                max_retries=max_retries, cancel_check=cancel_check
            )
            if page_content == NOT_FOUND_MARKER:
                # Sayfalama sonu: /N/ yok, birleştirilen içerik tamam
                break
            if page_content is None:
                # Ara sayfa geçici hatayla inemedi: kısmi içeriği
                # başarı sayma, tüm indirmeyi hata olarak bildir
                return None
            parts.append(page_content)
            page_num += 1

        return "\n".join(parts)

    def _fetch_section_json(self, url: str, verify_ssl: bool,
                            max_retries: int,
                            cancel_check: Optional[Callable] = None):
        """Bolumlu JSON dosyasini indir; ayni kosuda bellekten ver.

        Returns: cozulmus JSON, NOT_FOUND_MARKER (404) ya da None (hata).
        """
        with self._section_json_lock:
            if url in self._section_json_cache:
                return self._section_json_cache[url]
        raw, not_found = self._download_raw(
            url, verify_ssl=verify_ssl, max_retries=max_retries,
            cancel_check=cancel_check
        )
        if not_found:
            return NOT_FOUND_MARKER
        if raw is None:
            return None
        try:
            data = json.loads(raw.decode("utf-8"))
        except (ValueError, UnicodeDecodeError):
            self._set_error(tr.DL_REASON_NO_CONTENT)
            return None
        with self._section_json_lock:
            # Bellek sinirsiz buyumesin: toplu indirmede sure sure ilerlenir
            if len(self._section_json_cache) >= 32:
                self._section_json_cache.clear()
            self._section_json_cache[url] = data
        return data

    @staticmethod
    def _is_plain_meal(content: str) -> bool:
        """Bolum yalniz ayet meali mi (etiketsiz, kisa tek satir)."""
        text = (content or "").strip()
        if not text:
            return True
        if "<" in text:
            return False
        return len(text) < 400 and "\n" not in text

    def _download_section_json(self, source_config: dict, tefsir_id: str,
                               surah: int, ayah: int,
                               cancel_check: Optional[Callable] = None,
                               max_retries: int = 3) -> Optional[str]:
        """Tefsir Kutuphanesi (tefsir.tevessum.com) gibi bolumlu JSON kaynak.

        Her kitap icin sure basina bir dosya vardir:
        /data/<kitap>/<sure:03d>.json -> {"sections": [{"ayah_start",
        "ayah_end", "content" | "part"}, ...]}. Buyuk surelerde metin
        <sure>.p<part>.json dosyasinda "<bas>" ya da "<bas>-<son>"
        anahtariyla durur.

        Eser ayet obeklerini birlikte aciklar; metin obegin son ayetine
        yazilir, obegin diger ayetleri ve yalniz meal iceren bolumler
        "kaynakta yok" sayilir (eski sitedeki meal_only_is_empty kurali).
        """
        slug = (source_config.get("book_slugs") or {}).get(
            str(tefsir_id), str(tefsir_id)
        )
        url = source_config["url_pattern"].format(
            tefsir_no=slug, sure_no=surah, ayet_no=ayah
        )
        verify_ssl = source_config.get("verify_ssl", True)
        data = self._fetch_section_json(
            url, verify_ssl, max_retries, cancel_check
        )
        if data is None or data == NOT_FOUND_MARKER:
            return data

        sections = data.get("sections") if isinstance(data, dict) else None
        if not isinstance(sections, list):
            self._set_error(tr.DL_REASON_NO_CONTENT)
            return None
        section = None
        for sec in sections:
            try:
                start = int(sec["ayah_start"])
                end = int(sec.get("ayah_end") or start)
            except (KeyError, TypeError, ValueError):
                continue
            if start <= ayah <= end:
                section = (start, end, sec)
                break
        if section is None:
            return NOT_FOUND_MARKER
        start, end, sec = section
        if ayah != end:
            return NOT_FOUND_MARKER

        content = sec.get("content")
        if content is None and sec.get("part") is not None:
            part_url = re.sub(r"\.json$", f".p{int(sec['part'])}.json", url)
            part = self._fetch_section_json(
                part_url, verify_ssl, max_retries, cancel_check
            )
            if part is None:
                return None
            key = str(start) if start == end else f"{start}-{end}"
            content = part.get(key) if isinstance(part, dict) else None
            if content is None:
                self._set_error(tr.DL_REASON_NO_CONTENT)
                return None
        if self._is_plain_meal(content):
            return NOT_FOUND_MARKER
        return content

    def _download_sure_based(self, source_config: dict,
                             surah: int) -> Optional[str]:
        """Sure bazlı kaynaktan tüm sure sayfasını indir (englishtafsir.com vb.).

        Tüm ayetler aynı sayfayı paylaşır; URL'de {sure_no} kullanılır.
        """
        url_template = source_config.get("url_template", "")
        if not url_template:
            return None
        url = url_template.format(sure_no=surah)
        return self._fetch_page_content(url, source_config)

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
                      max_retries: int = 3,
                      cancel_check: Optional[Callable] = None
                      ) -> Optional[str]:
        """Tek bir ayet tefsirini indir.

        Önbellekte varsa oradan döndürür. Yoksa indirir ve kaydeder.
        İndirme sonrası dosyanın diske yazıldığını doğrular.
        Başarısız olursa max_retries kadar yeniden dener.
        cancel_check verilirse ve True dönerse indirme kesilir (None).
        """
        if cancel_check and cancel_check():
            return None
        # Önbellek kontrolü
        cached = self.cache.get_cached_content(
            source_id, surah, tefsir_id, ayah
        )
        if cached is not None:
            # Altafsir: eski önbellekte temizlenmemiş içerik olabilir
            if (self._uses_altafsir_cleaner(source_id)
                    and "AyahMenu" in cached):
                cleaned = self._clean_stale_altafsir_cache(cached)
                if cleaned:
                    self.cache.save_to_cache(
                        source_id, surah, tefsir_id, ayah, cleaned
                    )
                    return cleaned
            return cached

        # URL oluştur
        source_config = self.sources_config.get(source_id)
        if not source_config:
            self._set_error(tr.DL_REASON_NO_SOURCE)
            return None

        source_type = source_config.get("source_type", "html")

        # Yerel kaynak: dosya depoda ya var ya yok; indirme ve onbellek
        # yok. Onbellek kontrolu yukarida depodan okudu; buraya dustuyse
        # dosya yok demektir, isaretci de yazilmaz.
        if source_type == "local":
            return NOT_FOUND_MARKER

        # Sure bazlı kaynak (englishtafsir.com vb.)
        if source_type == "sure_based":
            content = self._download_sure_based(source_config, surah)
            if content is None:
                return None
            if content == NOT_FOUND_MARKER:
                self.cache.save_not_found(source_id, surah, tefsir_id, ayah)
                return NOT_FOUND_MARKER
            self.cache.save_to_cache(
                source_id, surah, tefsir_id, ayah, content
            )
            return self._verify_cached(
                source_id, surah, tefsir_id, ayah, content
            )

        # Diyanet kaynağı
        if source_type == "diyanet":
            content = self._download_diyanet(source_config, surah, ayah)
            if content is None:
                return None
            if content == NOT_FOUND_MARKER:
                self.cache.save_not_found(source_id, surah, tefsir_id, ayah)
                return NOT_FOUND_MARKER
            self.cache.save_to_cache(
                source_id, surah, tefsir_id, ayah, content
            )
            return self._verify_cached(
                source_id, surah, tefsir_id, ayah, content
            )

        # Bolumlu JSON kaynak (Tefsir Kutuphanesi): sure dosyasindan coz
        if source_type == "section_json":
            content = self._download_section_json(
                source_config, tefsir_id, surah, ayah,
                cancel_check, max_retries=max_retries
            )
            if content is None:
                return None
            if content == NOT_FOUND_MARKER:
                self.cache.save_not_found(source_id, surah, tefsir_id, ayah)
                return NOT_FOUND_MARKER
            self.cache.save_to_cache(
                source_id, surah, tefsir_id, ayah, content
            )
            return self._verify_cached(
                source_id, surah, tefsir_id, ayah, content
            )

        # Sayfa tabanlı kaynak (tahavi.com vb.): slug ile indir
        if source_type == "page_based":
            content = self._download_page_based(
                source_config, surah, cancel_check,
                max_retries=max_retries
            )
            if content is None:
                return None
            if content == NOT_FOUND_MARKER:
                self.cache.save_not_found(source_id, surah, tefsir_id, ayah)
                return NOT_FOUND_MARKER

            # split_by_ayah: sure sayfası ayet bölümlerine ayrılır, her
            # ayet kendi bölümüyle önbelleğe yazılır. Böylece hem her ayet
            # yalnızca kendi tefsirini içerir hem de surenin diğer ayetleri
            # için yeniden indirme gerekmez.
            sections = split_for_source(source_id, content)
            if sections:
                for sec_ayah, sec_html in sections.items():
                    self.cache.save_to_cache(
                        source_id, surah, tefsir_id, sec_ayah, sec_html
                    )
                content = sections.get(ayah, content)

            if ayah not in (sections or {}):
                self.cache.save_to_cache(
                    source_id, surah, tefsir_id, ayah, content
                )
            return self._verify_cached(
                source_id, surah, tefsir_id, ayah, content
            )

        if not source_config.get("url_pattern"):
            self._set_error(tr.DL_REASON_NO_SOURCE)
            return None

        verify_ssl = source_config.get("verify_ssl", True)
        requires_iframe = source_config.get("requires_iframe_extraction", False)
        url = self._build_url(source_config, tefsir_id, surah, ayah)

        for attempt in range(max_retries):
            if cancel_check and cancel_check():
                return None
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
                if content is not None:
                    status, content = self._align_json_content(
                        source_config, tefsir_id, surah, ayah, raw,
                        content, verify_ssl, cancel_check
                    )
                    if status == "misaligned":
                        # Yanlis metin kaydedilmez; kaynak duzelince
                        # sonraki indirme dogru metni alir
                        self._set_error(tr.DL_REASON_MISALIGNED)
                        return None
                    if status == "retry":
                        if attempt < max_retries - 1:
                            time.sleep(1)
                        continue
                if content == NOT_FOUND_MARKER:
                    self.cache.save_not_found(
                        source_id, surah, tefsir_id, ayah
                    )
                    return NOT_FOUND_MARKER
            else:
                content = self._decode_content(raw, source_id)
                if content and requires_iframe:
                    content = self._extract_iframe_content(
                        content, source_config
                    )
                elif content:
                    if self._matches_not_found(source_id, content):
                        self.cache.save_not_found(
                            source_id, surah, tefsir_id, ayah
                        )
                        return NOT_FOUND_MARKER
                    selector = source_config.get("content_selector", "")
                    if selector:
                        # Desen tutmadiysa ham sayfa (menu, CSS, betik)
                        # icerik sayilmaz; bos donup yeniden denenir
                        content = self._extract_content_by_selector(
                            content, selector,
                            source_id=source_id
                        )
                        # Bazi siteler (altafsir Ingilizce) tefsiri olmayan
                        # ayette icerik kabini hic basmaz; yapilandirma
                        # bunu soyluyorsa "kaynakta yok" sayilir
                        if (content is None and source_config.get(
                                "missing_selector_is_not_found")):
                            self.cache.save_not_found(
                                source_id, surah, tefsir_id, ayah
                            )
                            return NOT_FOUND_MARKER
                    if (content
                            and source_config.get("meal_only_is_empty")
                            and self.is_meal_only(content)):
                        self.cache.save_not_found(
                            source_id, surah, tefsir_id, ayah
                        )
                        return NOT_FOUND_MARKER

            if content is None:
                self._set_error(tr.DL_REASON_NO_CONTENT)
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
            self._set_error(tr.DL_REASON_CACHE_WRITE)
            if attempt < max_retries - 1:
                time.sleep(1)

        return None

    def _verify_cached(self, source_id: str, surah: int, tefsir_id: str,
                       ayah: int, content: str) -> Optional[str]:
        """Icerik gercekten diske yazildiysa dondur, yazilmadiysa None."""
        if self.cache.is_cached(source_id, surah, tefsir_id, ayah):
            return content
        self._set_error(tr.DL_REASON_CACHE_WRITE)
        return None

    def download_ayah_detailed(self, source_id: str, tefsir_id: str,
                               surah: int, ayah: int,
                               max_retries: int = 3,
                               cancel_check: Optional[Callable] = None
                               ) -> tuple:
        """download_ayah'i sonucu siniflandirarak calistir.

        download_ayah tek basina "indirilemedi" ile "kaynakta yok"
        arasindaki farki cagirana anlatamiyor: ikisi de icerik disi bir
        deger donduruyor. Bu sarmalayici sonucu ayirir ki arayuz ve CLI
        kullaniciya hangisi oldugunu soyleyebilsin.

        Returns: (sonuc, icerik, sebep)
          sonuc: RESULT_DOWNLOADED | RESULT_NOT_FOUND | RESULT_ERROR
                 | RESULT_CANCELLED
        """
        self._set_error("")
        try:
            content = self.download_ayah(
                source_id, tefsir_id, surah, ayah,
                max_retries=max_retries, cancel_check=cancel_check
            )
        except Exception as exc:  # noqa: BLE001
            return (
                RESULT_ERROR, None,
                tr.DL_REASON_EXCEPTION.format(exc)
            )

        if content == NOT_FOUND_MARKER:
            return RESULT_NOT_FOUND, content, tr.DL_REASON_NOT_FOUND
        if content is not None:
            return RESULT_DOWNLOADED, content, ""
        if cancel_check and cancel_check():
            return RESULT_CANCELLED, None, tr.DL_REASON_CANCELLED
        return (
            RESULT_ERROR, None,
            self.take_last_error() or tr.DL_REASON_UNKNOWN
        )

    def cached_entries(self, source_id: str, tefsir_ids=None) -> list:
        """Onbellekte metni olan (isaretci olmayan) kayitlar.

        tefsir_ids verilirse yalniz o kaynak tefsir numaralari.
        Returns: [(tefsir_id, sure, ayet), ...]
        """
        root = self.cache.cache_dir / "sources" / source_id / "tefsirs"
        wanted = {str(t) for t in tefsir_ids} if tefsir_ids else None
        entries = []
        if not root.is_dir():
            return entries
        for surah_dir in sorted(root.iterdir()):
            if not (surah_dir.is_dir() and surah_dir.name.isdigit()):
                continue
            for tafsir_dir in sorted(surah_dir.iterdir()):
                if not tafsir_dir.is_dir():
                    continue
                if wanted is not None and tafsir_dir.name not in wanted:
                    continue
                ayahs = {
                    int(f.stem) for f in tafsir_dir.iterdir()
                    if f.suffix in (".html", ".htm") and f.stem.isdigit()
                }
                for ayah in sorted(ayahs):
                    surah = int(surah_dir.name)
                    content = self.cache.get_cached_content(
                        source_id, surah, tafsir_dir.name, ayah
                    )
                    if (content is None
                            or CacheManager.is_not_found_content(content)):
                        continue
                    entries.append((tafsir_dir.name, surah, ayah))
        return entries

    def audit_alignment(self, source_id: str = "006", tefsir_ids=None,
                        progress_callback: Callable = None,
                        cancel_check: Callable = None,
                        delay: bool = True) -> dict:
        """Onbellekteki ayet gruplu JSON kayitlarinin hizasini denetle.

        Hiza denetimi eklenmeden once indirilen quran.com kayitlari kayik
        grubun yanlis metnini tasiyabilir. Her kayit yeniden sorgulanir:
        - yeni metin farkliysa yeni metin yazilir (duzeltildi),
        - kaynak hizasizsa eski metin silinir (kaldirildi),
        - ag hatasinda eski metin geri konur (hata).
        progress_callback(sira, toplam, (tefsir, sure, ayet)) cagrilir.
        """
        entries = self.cached_entries(source_id, tefsir_ids)
        stats = {"checked": 0, "unchanged": 0, "fixed": 0,
                 "removed": 0, "errors": 0, "removed_items": [],
                 "fixed_items": []}
        min_d, max_d = self.get_source_delay(source_id)
        for index, (tafsir_no, surah, ayah) in enumerate(entries, 1):
            if cancel_check and cancel_check():
                break
            if progress_callback:
                progress_callback(index, len(entries),
                                  (tafsir_no, surah, ayah))
            old = self.cache.get_cached_content(
                source_id, surah, tafsir_no, ayah
            )
            pairs = self.cache.stash_cached(
                source_id, surah, tafsir_no, ayah
            )
            result, content, reason = self.download_ayah_detailed(
                source_id, tafsir_no, surah, ayah,
                cancel_check=cancel_check
            )
            stats["checked"] += 1
            ref = (tafsir_no, surah, ayah)
            if result == RESULT_ERROR and reason == tr.DL_REASON_MISALIGNED:
                for _orig, stash in pairs:
                    Path(stash).unlink(missing_ok=True)
                stats["removed"] += 1
                stats["removed_items"].append(ref)
            elif result in (RESULT_DOWNLOADED, RESULT_NOT_FOUND):
                CacheManager.restore_stashed(pairs)
                if content == old:
                    stats["unchanged"] += 1
                else:
                    stats["fixed"] += 1
                    stats["fixed_items"].append(ref)
            else:
                CacheManager.restore_stashed(pairs)
                stats["errors"] += 1
            if delay and index < len(entries):
                if not self._interruptible_sleep(
                    random.uniform(min_d, max_d), cancel_check
                ):
                    break
        return stats

    def download_with_progress(self, items: list,
                               progress_callback: Callable = None,
                               cancel_check: Callable = None,
                               item_callback: Callable = None) -> dict:
        """Birden fazla ayeti ilerleme bildirimi ile indir.

        Kaynaklar paralel çalışır: her kaynak kendi kuyruğunu kendi
        bekleme aralığıyla sıralı indirir, kaynaklar birbirini beklemez.

        items: [{"source_id", "tefsir_id", "surah", "ayah"}, ...]
        progress_callback: fn(cached, downloaded, remaining, current_item)
        cancel_check: fn() -> bool (iptal kontrolu)
        item_callback: fn(sonuc, item, sebep) - her oge bitince cagrilir,
            canli kutuk basmak icin. Isci thread'inden cagrilir.

        Returns:
            {"cached", "downloaded", "not_found", "errors",
             "not_found_items", "error_items"}
            Son iki alan basarisiz ogelerin "reason" ve "label" eklenmis
            kopyalarini tutar.
        """
        stats = {
            "cached": 0,
            "downloaded": 0,
            "not_found": 0,
            "errors": 0,
            "not_found_items": [],
            "error_items": [],
        }
        total = len(items)

        # Önce cached olanları say, her 50 dosyada bir UI güncelle.
        # Onbellekteki "tefsir yok" isaretcileri de bulunamayan sayilir;
        # aksi halde ikinci kosuda liste bos gorunur ve kullanici eksik
        # ayetlerin neden bos oldugunu ogrenemez.
        uncached = []
        for i, item in enumerate(items):
            if cancel_check and cancel_check():
                return stats
            if self.cache.is_cached(
                item["source_id"], item["surah"],
                item["tefsir_id"], item["ayah"]
            ):
                if self.cache.is_not_found_file(
                    item["source_id"], item["surah"],
                    item["tefsir_id"], item["ayah"]
                ):
                    stats["not_found"] += 1
                    stats["not_found_items"].append(
                        failure_entry(item, tr.DL_REASON_NOT_FOUND)
                    )
                    if item_callback:
                        item_callback(
                            RESULT_NOT_FOUND, item, tr.DL_REASON_NOT_FOUND
                        )
                else:
                    stats["cached"] += 1
                if progress_callback and (i + 1) % 50 == 0:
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

        # Kaynak bazında grupla: her kaynak kendi thread'inde sıralı iner
        queues = {}
        for item in uncached:
            queues.setdefault(item["source_id"], []).append(item)

        lock = threading.Lock()
        remaining = {"count": len(uncached)}

        def source_worker(source_id: str, queue: list):
            delay_range = self.get_source_delay(source_id)
            for i, item in enumerate(queue):
                if cancel_check and cancel_check():
                    return

                # Sayfa tabanlı (split_by_ayah) kaynakta önceki indirme
                # surenin bütün ayetlerini yazmış olabilir; önbellekten
                # dönen öğe için siteye istek gitmez, bekleme de gerekmez
                was_cached = self.cache.is_cached(
                    item["source_id"], item["surah"],
                    item["tefsir_id"], item["ayah"]
                )

                # Beklenmeyen bir istisna thread'i öldürürse sayaçlar
                # güncellenmez ve eksik indirme başarılı görünür;
                # download_ayah_detailed her öğeyi kendi hata sınırı
                # içinde işler
                result, _content, reason = self.download_ayah_detailed(
                    item["source_id"], item["tefsir_id"],
                    item["surah"], item["ayah"],
                    cancel_check=cancel_check
                )

                with lock:
                    if result == RESULT_DOWNLOADED:
                        stats["downloaded"] += 1
                    elif result == RESULT_NOT_FOUND:
                        stats["not_found"] += 1
                        stats["not_found_items"].append(
                            failure_entry(item, reason)
                        )
                    elif result == RESULT_ERROR:
                        stats["errors"] += 1
                        stats["error_items"].append(
                            failure_entry(item, reason)
                        )
                    remaining["count"] -= 1
                    if progress_callback:
                        progress_callback(
                            stats["cached"], stats["downloaded"],
                            remaining["count"], item
                        )

                if item_callback and result != RESULT_CANCELLED:
                    item_callback(result, item, reason)

                # Rate limiting: yalnızca kendi kaynağını bekletir.
                # Hata durumunda sunucuyu rahatlatmak için daha uzun bekle.
                # Kaynakta olmayan tefsir hata sayilmaz, bekleme uzamaz.
                if i < len(queue) - 1 and not was_cached:
                    delay = random.uniform(*delay_range)
                    if result == RESULT_ERROR:
                        delay *= 2
                    if not self._interruptible_sleep(delay, cancel_check):
                        return

        threads = [
            threading.Thread(
                target=source_worker, args=(sid, q), daemon=True
            )
            for sid, q in queues.items()
        ]
        for t in threads:
            t.start()
        for t in threads:
            t.join()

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
