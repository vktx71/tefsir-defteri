"""Proje yönetimi - oluştur, aç, kaydet."""

import hashlib
import json
from datetime import datetime, timezone
from pathlib import Path
from typing import Optional

from src.i18n import tr
from src.utils.file_utils import (
    atomic_write_bytes, atomic_write_json, get_resource_path, load_json,
    write_project_marker
)
from src.utils.path_utils import (
    safe_filename, is_within, resolve_within, project_slug,
)


DEFAULT_TDP = {
    "version": "1.0",
    "name": "",
    "description": "",
    "created_at": "",
    "updated_at": "",
    "grouping_mode": "tafsir_based",
    "cover_settings": {
        "type": "auto",
        "custom_path": None
    },
    "ayahs": [],
    "tafsirs": [],
    "tafsir_order": [],
    "ignores": {},
    "crossref_ignored": [],
    "crossref_keywords": {},
    "ui_state": {
        "panels": [],
        "expanded_nodes": []
    },
    "export_settings": {
        "pdf": {
            "include_cover": True,
            "include_toc": True,
            "font_size": 12
        },
        "epub": {
            "include_cover": True
        },
        "html": {
            "include_toc": True,
            "embed_font": True
        },
        "last_format": "epub"
    }
}


# Paylaşılan TDP dosyaları için kaynak tüketim sınırları
MAX_TDP_BYTES = 8 * 1024 * 1024
MAX_COVER_BYTES = 20 * 1024 * 1024
MAX_TEXT_LENGTH = 500
MAX_DESCRIPTION_LENGTH = 2000
MAX_CROSSREF_IGNORED = 20000  # yok sayilan capraz referans ust siniri
MAX_AYAHS = 6236          # Kur'an'daki toplam ayet sayısı
MAX_TAFSIRS = 200
SURAH_COUNT = 114
MAX_PANELS = 8
MAX_TABS_PER_PANEL = 100
MAX_EXPANDED_NODES = 2000
GROUPING_MODES = ("tafsir_based", "ayah_based")
COVER_TYPES = ("auto", "custom", "none")
ORIENTATIONS = ("horizontal", "vertical")

# TDP dosyası bozulursa yanına bırakılan son sağlam kopyanın uzantısı
BACKUP_SUFFIX = ".bak"

_SURAH_AYAH_COUNTS = None


def surah_ayah_counts() -> dict:
    """Sure numarası -> ayet sayısı eşlemesini getir (bir kez okunur).

    Yapılandırma okunamazsa boş sözlük döner; bu durumda doğrulama
    yalnızca yapısal sınırları uygular.
    """
    global _SURAH_AYAH_COUNTS
    if _SURAH_AYAH_COUNTS is None:
        counts = {}
        try:
            data = load_json(get_resource_path("config/sureler.json"))
            for item in data:
                no = item.get("no")
                count = item.get("ayah_count")
                if isinstance(no, int) and isinstance(count, int):
                    counts[no] = count
        except (OSError, ValueError, TypeError, AttributeError):
            counts = {}
        _SURAH_AYAH_COUNTS = counts
    return _SURAH_AYAH_COUNTS


def is_valid_ayah(surah, ayah) -> bool:
    """Sure/ayet çiftinin gerçekten var olduğunu doğrula."""
    if not isinstance(surah, int) or isinstance(surah, bool):
        return False
    if not isinstance(ayah, int) or isinstance(ayah, bool):
        return False
    if not (1 <= surah <= SURAH_COUNT) or ayah < 1:
        return False
    limit = surah_ayah_counts().get(surah)
    return limit is None or ayah <= limit


def _as_ayah_number(value):
    """Ayet numarasını kanonik türe (int) çevir.

    Eski projeler ayet numaralarını metin olarak saklamış olabilir;
    her iki biçim de kabul edilir, sonuç her zaman int'tir.
    """
    if isinstance(value, bool):
        return None
    if isinstance(value, int):
        return value if value >= 1 else None
    if isinstance(value, str) and value.strip().isdigit():
        number = int(value.strip())
        return number if number >= 1 else None
    return None


def normalize_ayah_numbers(values, surah: int = None) -> list:
    """Ayet numarası listesini kanonik hale getir: benzersiz, sıralı int."""
    if not isinstance(values, (list, tuple, set)):
        return []
    numbers = set()
    for value in values:
        number = _as_ayah_number(value)
        if number is None:
            continue
        if surah is not None and not is_valid_ayah(surah, number):
            continue
        numbers.add(number)
    return sorted(numbers)


def _clean_text(value, limit: int, default: str = "") -> str:
    """Metin alanını türe ve uzunluğa göre güvenli hale getir."""
    if not isinstance(value, str):
        return default
    # Denetim karakterleri ve satır sonları tek boşluğa indirilir
    text = "".join(
        " " if ch in "\r\n\t" else ch
        for ch in value
        if ch == " " or ch.isprintable()
    )
    return text.strip()[:limit]


def clean_description(value, limit: int = None) -> str:
    """Proje açıklamasını temizle; satır sonları korunur.

    Arayüz çok satırlı açıklamaya izin verir. Satır sonları tek boşluğa
    indirilirse açıklama yeniden açılışta sessizce değişir.
    """
    if limit is None:
        limit = MAX_DESCRIPTION_LENGTH
    if not isinstance(value, str):
        return ""
    value = value.replace("\r\n", "\n").replace("\r", "\n")
    text = "".join(
        " " if ch == "\t" else ch
        for ch in value
        if ch in " \n\t" or ch.isprintable()
    )
    return text.strip()[:limit]


def _validate_ui_state(value) -> dict:
    """Panel, sekme ve ağaç durumunu iç içe şemaya göre doğrula.

    Bozuk bir eleman yalnızca kendisi elenir; proje açılışını
    yarıda bırakmaz.
    """
    state = {"panels": [], "expanded_nodes": []}
    if not isinstance(value, dict):
        return state

    raw_panels = value.get("panels")
    if isinstance(raw_panels, list):
        panels = []
        for raw_panel in raw_panels[:MAX_PANELS]:
            if not isinstance(raw_panel, dict):
                continue
            orientation = raw_panel.get("orientation")
            panel = {
                "id": (
                    _clean_text(raw_panel.get("id"), 32)
                    or f"panel-{len(panels) + 1}"
                ),
                "orientation": (
                    orientation if orientation in ORIENTATIONS
                    else "horizontal"
                ),
                "tabs": [],
            }
            raw_tabs = raw_panel.get("tabs")
            if isinstance(raw_tabs, list):
                for raw_tab in raw_tabs[:MAX_TABS_PER_PANEL]:
                    if not isinstance(raw_tab, dict):
                        continue
                    surah = raw_tab.get("surah")
                    ayah = raw_tab.get("ayah")
                    tafsir_id = _clean_text(raw_tab.get("tafsir_id"), 64)
                    if not tafsir_id or not is_valid_ayah(surah, ayah):
                        continue
                    panel["tabs"].append({
                        "surah": surah,
                        "ayah": ayah,
                        "tafsir_id": tafsir_id,
                        "active": bool(raw_tab.get("active")),
                    })
            panels.append(panel)
        state["panels"] = panels

    raw_nodes = value.get("expanded_nodes")
    if isinstance(raw_nodes, list):
        nodes = []
        for node in raw_nodes[:MAX_EXPANDED_NODES]:
            node = _clean_text(node, 128)
            if node and node not in nodes:
                nodes.append(node)
        state["expanded_nodes"] = nodes

    return state


def validate_tdp(data) -> dict:
    """Güvenilmez TDP verisini şemaya göre doğrula ve normalize et.

    Bilinmeyen alanlar atılır, yanlış türler varsayılana döner,
    aşırı uzun metinler ve listeler kırpılır. Geçerli olmayan
    ayet/tefsir girdileri sessizce elenir.
    """
    if not isinstance(data, dict):
        raise RuntimeError(tr.ERR_PROJECT_INVALID)

    clean = json.loads(json.dumps(DEFAULT_TDP))  # derin kopya

    clean["version"] = _clean_text(
        data.get("version"), 20, DEFAULT_TDP["version"]
    ) or DEFAULT_TDP["version"]
    clean["name"] = _clean_text(data.get("name"), MAX_TEXT_LENGTH)
    clean["description"] = clean_description(data.get("description"))
    clean["created_at"] = _clean_text(data.get("created_at"), 40)
    clean["updated_at"] = _clean_text(data.get("updated_at"), 40)

    mode = data.get("grouping_mode")
    clean["grouping_mode"] = (
        mode if mode in GROUPING_MODES else DEFAULT_TDP["grouping_mode"]
    )

    cover = data.get("cover_settings")
    if isinstance(cover, dict):
        ctype = cover.get("type")
        clean["cover_settings"] = {
            "type": ctype if ctype in COVER_TYPES else "auto",
            # Yol değil, yalnızca proje dizini içindeki dosya adı saklanır
            "custom_path": _clean_text(cover.get("custom_path"), 255) or None,
        }

    ayahs, seen = [], set()
    raw_ayahs = data.get("ayahs")
    if isinstance(raw_ayahs, list):
        for item in raw_ayahs[:MAX_AYAHS]:
            if not isinstance(item, dict):
                continue
            surah, ayah = item.get("surah"), item.get("ayah")
            if not is_valid_ayah(surah, ayah):
                continue
            key = (surah, ayah)
            if key in seen:
                continue
            seen.add(key)
            ayahs.append({"surah": surah, "ayah": ayah})
    clean["ayahs"] = ayahs

    tafsirs = []
    raw_tafsirs = data.get("tafsirs")
    if isinstance(raw_tafsirs, list):
        for tid in raw_tafsirs[:MAX_TAFSIRS]:
            tid = _clean_text(tid, 64)
            if tid and tid not in tafsirs:
                tafsirs.append(tid)
    clean["tafsirs"] = tafsirs

    order = []
    raw_order = data.get("tafsir_order")
    if isinstance(raw_order, list):
        for tid in raw_order[:MAX_TAFSIRS]:
            tid = _clean_text(tid, 64)
            if tid in tafsirs and tid not in order:
                order.append(tid)
    for tid in tafsirs:
        if tid not in order:
            order.append(tid)
    clean["tafsir_order"] = order

    ignores = {}
    raw_ignores = data.get("ignores")
    if isinstance(raw_ignores, dict):
        for tid, surah_map in list(raw_ignores.items())[:MAX_TAFSIRS]:
            tid = _clean_text(tid, 64)
            if not tid or not isinstance(surah_map, dict):
                continue
            entry = {}
            for surah_key, value in list(surah_map.items())[:SURAH_COUNT]:
                surah_key = _clean_text(surah_key, 8)
                if not surah_key.isdigit():
                    continue
                if not 1 <= int(surah_key) <= SURAH_COUNT:
                    continue
                if value == "*":
                    entry[surah_key] = "*"
                elif isinstance(value, list):
                    # Eski projelerin metin biçimi de kabul edilir,
                    # kanonik tür int'tir
                    nums = normalize_ayah_numbers(
                        value[:MAX_AYAHS], int(surah_key)
                    )
                    if nums:
                        entry[surah_key] = nums
            if entry:
                ignores[tid] = entry
    clean["ignores"] = ignores

    # Elle yok sayilan capraz referanslarin kararli kimlikleri
    crossref_ignored = []
    raw_cri = data.get("crossref_ignored")
    if isinstance(raw_cri, list):
        for ref_id in raw_cri[:MAX_CROSSREF_IGNORED]:
            ref_id = _clean_text(ref_id, 128)
            if ref_id and ref_id not in crossref_ignored:
                crossref_ignored.append(ref_id)
    clean["crossref_ignored"] = crossref_ignored

    # Kaynak basina projeye kaydedilmis yonlendirme arama kelimesi;
    # bos metin o kaynagin taranmayacagini soyler
    crossref_keywords = {}
    raw_ckw = data.get("crossref_keywords")
    if isinstance(raw_ckw, dict):
        for sid, kw in list(raw_ckw.items())[:MAX_TAFSIRS]:
            sid = _clean_text(sid, 64)
            if sid and isinstance(kw, str):
                crossref_keywords[sid] = _clean_text(kw, 200)
    clean["crossref_keywords"] = crossref_keywords

    clean["ui_state"] = _validate_ui_state(data.get("ui_state"))

    raw_export = data.get("export_settings")
    if isinstance(raw_export, dict):
        for fmt, defaults in DEFAULT_TDP["export_settings"].items():
            if not isinstance(defaults, dict):
                continue
            given = raw_export.get(fmt)
            if not isinstance(given, dict):
                continue
            for key, default_value in defaults.items():
                value = given.get(key)
                if isinstance(default_value, bool):
                    if isinstance(value, bool):
                        clean["export_settings"][fmt][key] = value
                elif isinstance(default_value, int):
                    if (isinstance(value, int) and not isinstance(value, bool)
                            and 6 <= value <= 72):
                        clean["export_settings"][fmt][key] = value
        last = raw_export.get("last_format")
        if last in ("epub", "pdf", "html"):
            clean["export_settings"]["last_format"] = last

    return clean


def _schema_tuple(text) -> tuple:
    parts = []
    for piece in str(text or "").split("."):
        if not piece.isdigit():
            break
        parts.append(int(piece))
    return tuple(parts)


def is_newer_schema(version) -> bool:
    """TDP dosyası bu uygulamanın bildiğinden yeni bir şemayla mı yazılmış."""
    return _schema_tuple(version) > _schema_tuple(DEFAULT_TDP["version"])


class ProjectConflictError(RuntimeError):
    """Proje dosyası açıldıktan sonra başka bir yerden değiştirildi."""


def _file_digest(path: Path) -> Optional[str]:
    """Dosyanın SHA-256 özeti; dosya yoksa ya da okunamıyorsa None."""
    try:
        return hashlib.sha256(Path(path).read_bytes()).hexdigest()
    except OSError:
        return None


class Project:
    """TDP proje dosyası yönetimi."""

    def __init__(self):
        self.data = None
        self.path = None
        self.modified = False
        # Son açılış ya da kayıtta diskte görülen dosyanın özeti. Kayıt
        # öncesinde disk bu özetten farklıysa dosyayı başka bir pencere
        # ya da program değiştirmiştir; üzerine yazılmaz.
        self._disk_digest: Optional[str] = None
        self.read_only = False

    def adopt(self, other: "Project"):
        """Başka bir Project nesnesinin açık projesini devral."""
        self.data = other.data
        self.path = other.path
        self.modified = other.modified
        self._disk_digest = other._disk_digest
        self.read_only = getattr(other, "read_only", False)

    @property
    def is_open(self) -> bool:
        return self.data is not None

    @property
    def name(self) -> str:
        if self.data:
            return self.data.get("name", "")
        return ""

    @property
    def project_dir(self) -> Optional[Path]:
        if self.path:
            return self.path.parent
        return None

    def _safe_cover(self, filename: str) -> Optional[Path]:
        """Proje dizinindeki kapak adayını doğrula.

        Yol proje dizinine kapsamlanır, symlink reddedilir, boyut
        sınırlanır ve dosyanın gerçekten bir resim olduğu denetlenir.
        Böylece hazırlanmış bir proje klasörü makinedeki başka bir
        dosyayı okuyucuya ya da çıktıya taşıyamaz.
        """
        resolved = resolve_within(self.project_dir, filename)
        if resolved is None:
            return None
        try:
            if resolved.is_symlink() or not resolved.is_file():
                return None
            if resolved.stat().st_size > MAX_COVER_BYTES:
                return None
        except OSError:
            return None

        try:
            from PIL import Image

            with Image.open(resolved) as img:
                fmt = (img.format or "").upper()
                img.verify()
        except Exception:
            return None

        return resolved if fmt in ("PNG", "JPEG") else None

    def cover_path(self) -> Optional[Path]:
        """Geçerli kapak dosyasını proje dizini içinde çöz."""
        if not self.is_open or not self.project_dir:
            return None

        settings = self.data.get("cover_settings") or {}
        ctype = settings.get("type", "auto")

        if ctype == "none":
            return None

        if ctype == "custom":
            custom = settings.get("custom_path")
            if custom:
                # Eski projeler mutlak yol saklamış olabilir; yalnızca
                # dosya adı proje dizini içinde aranır
                return self._safe_cover(Path(custom).name)
            return None

        return self._safe_cover("auto_cover.png")

    def set_custom_cover(self, source: Path) -> Path:
        """Özel kapağı proje dizinine kopyala ve TDP'ye dosya adını yaz."""
        source = Path(source).expanduser().resolve()
        if not source.is_file():
            raise FileNotFoundError(
                tr.ERR_COVER_NOT_FOUND.format(str(source))
            )

        if source.stat().st_size > MAX_COVER_BYTES:
            raise RuntimeError(
                tr.ERR_COVER_TOO_LARGE.format(MAX_COVER_BYTES // (1024 * 1024))
            )

        # Uzantıya değil, dosyanın gerçek türüne bak
        try:
            from PIL import Image

            with Image.open(source) as img:
                img.verify()
                fmt = (img.format or "").upper()
        except Exception as e:
            raise RuntimeError(tr.ERR_COVER_FORMAT) from e

        if fmt not in ("PNG", "JPEG"):
            raise RuntimeError(tr.ERR_COVER_FORMAT)

        suffix = ".png" if fmt == "PNG" else ".jpg"
        dest = self.project_dir / f"custom_cover{suffix}"
        if not (dest.exists() and not dest.is_symlink()
                and source == dest.resolve()):
            # Atomik değiştirme hedefteki sembolik bağlantıyı izlemez;
            # proje dışındaki bir dosya ezilmez
            atomic_write_bytes(dest, source.read_bytes())

        self.data["cover_settings"] = {
            "type": "custom", "custom_path": dest.name
        }
        self.modified = True
        return dest

    def create(self, name: str, description: str, project_dir: Path,
               grouping_mode: str = "tafsir_based",
               cover_type: str = "auto",
               ayahs: list = None,
               tafsirs: list = None) -> Path:
        """Yeni proje oluştur ve TDP dosyasını kaydet.

        Görünen ad TDP içinde korunur; dizin ve dosya adı için
        güvenli bir karşılığı kullanılır.
        """
        base_dir = Path(project_dir)
        slug = project_slug(base_dir, name)
        project_dir = base_dir / slug
        if not is_within(base_dir, project_dir):
            raise RuntimeError(tr.ERR_PROJECT_INVALID_NAME)

        # Var olan dolu bir dizin sahiplenilirse proje silme işlemi
        # kullanıcının yabancı dosyalarını da götürür. Proje yalnızca
        # yeni ya da boş bir dizinde oluşturulabilir.
        if project_dir.exists():
            if not project_dir.is_dir() or any(project_dir.iterdir()):
                raise RuntimeError(
                    tr.ERR_PROJECT_DIR_EXISTS.format(str(project_dir))
                )

        project_dir.mkdir(parents=True, exist_ok=True)
        write_project_marker(project_dir, f"{slug}.tdp")

        exports_dir = project_dir / "exports"
        exports_dir.mkdir(exist_ok=True)

        now = datetime.now(timezone.utc).isoformat()

        # Derin kopya: iç içe varsayılan sözlükler paylaşılmamalı
        self.data = json.loads(json.dumps(DEFAULT_TDP))
        self.data["name"] = name
        self.data["description"] = description
        self.data["created_at"] = now
        self.data["updated_at"] = now
        self.data["grouping_mode"] = grouping_mode
        self.data["cover_settings"] = {
            "type": cover_type,
            "custom_path": None
        }
        self.data["ayahs"] = ayahs or []
        self.data["tafsirs"] = tafsirs or []
        self.data["tafsir_order"] = list(tafsirs) if tafsirs else []
        self.data["ignores"] = {}
        self.data["crossref_ignored"] = []
        self.data["crossref_keywords"] = {}
        self.data["ui_state"] = {"panels": [], "expanded_nodes": []}

        tdp_path = project_dir / f"{slug}.tdp"
        self.path = tdp_path
        self.save()
        self.modified = False

        return tdp_path

    def open(self, tdp_path: Path):
        """Mevcut projeyi aç.

        Paylaşılan TDP dosyaları güvenilmez kabul edilir; boyut ve
        şema doğrulamasından geçirilir.
        """
        tdp_path = Path(tdp_path)
        if not tdp_path.exists():
            raise FileNotFoundError(
                tr.ERR_PROJECT_NOT_FOUND.format(str(tdp_path))
            )

        try:
            size = tdp_path.stat().st_size
        except OSError as e:
            raise RuntimeError(tr.ERR_PROJECT_LOAD.format(str(e))) from e
        if size > MAX_TDP_BYTES:
            raise RuntimeError(
                tr.ERR_PROJECT_TOO_LARGE.format(
                    size // 1024, MAX_TDP_BYTES // 1024
                )
            )

        raw = None
        try:
            raw = tdp_path.read_bytes()
            data = json.loads(raw.decode("utf-8"))
        except (json.JSONDecodeError, OSError, UnicodeDecodeError) as e:
            # Yarım kalmış yazma sonrası dosya bozulmuş olabilir;
            # yanındaki son sağlam kopya varsa ondan aç
            data = self._load_backup(tdp_path)
            if data is None:
                raise RuntimeError(
                    tr.ERR_PROJECT_LOAD.format(str(e))
                ) from e
            raw = None

        # Geçerli JSON ama şemaya uymayan ana dosya (ör. `[]`) için de
        # sağlam yedek denenir
        if not isinstance(data, dict):
            backup = self._load_backup(tdp_path)
            if isinstance(backup, dict):
                data = backup
                raw = None

        # Daha yeni bir sürümün yazdığı proje salt okunur açılır: bu
        # sürüm yalnız bildiği alanları tutar, kaydetmek tanınmayan
        # alanları dosyadan silerdi
        self.read_only = isinstance(data, dict) and is_newer_schema(
            data.get("version")
        )
        self.data = validate_tdp(data)
        self.path = tdp_path
        self.modified = False
        self._disk_digest = (
            hashlib.sha256(raw).hexdigest() if raw is not None else None
        )

    @staticmethod
    def _backup_path(tdp_path: Path) -> Path:
        return Path(str(tdp_path) + BACKUP_SUFFIX)

    @staticmethod
    def _read_sound_tdp(path: Path) -> Optional[bytes]:
        """Boyut, JSON ve şema denetiminden geçen ham içeriği döndür.

        Denetimlerden biri bile geçmezse None döner; çağıran bu
        içeriği sağlam bir sürüm olarak kullanmamalıdır.
        """
        path = Path(path)
        try:
            if not path.is_file() or path.stat().st_size > MAX_TDP_BYTES:
                return None
            raw = path.read_bytes()
            data = json.loads(raw.decode("utf-8"))
        except (OSError, ValueError, UnicodeDecodeError):
            return None
        if not isinstance(data, dict):
            return None
        try:
            validate_tdp(data)
        except Exception:  # noqa: BLE001 - şemaya uymayan içerik
            return None
        return raw

    @classmethod
    def _load_backup(cls, tdp_path: Path):
        """Yedek TDP dosyasını oku; okunamıyorsa None döner.

        Yedek de paylaşılan bir dizinde durur; ana dosyayla aynı boyut
        sınırına tabidir ve sembolik bağlantı kabul edilmez.
        """
        backup = cls._backup_path(tdp_path)
        if not backup.is_file() or backup.is_symlink():
            return None
        try:
            if backup.stat().st_size > MAX_TDP_BYTES:
                return None
            with open(backup, "r", encoding="utf-8") as f:
                return json.load(f)
        except (json.JSONDecodeError, OSError, UnicodeDecodeError):
            return None

    def _write_backup(self):
        """Diskteki son sağlam sürümü `.tdp.bak` olarak sakla.

        Yalnızca mevcut ana dosya boyut, JSON ve şema denetiminden
        geçerse yedek yenilenir. Bozuk bir ana dosya, sağlam yedeğin
        üstüne yazılmaz; böylece yedekten açılıp yeniden kaydedilen
        bir projede iki kopya birden kaybolmaz. Yazma atomiktir ve
        sembolik bağlantıyı izlemez.
        """
        raw = self._read_sound_tdp(self.path)
        if raw is None:
            return
        try:
            atomic_write_bytes(self._backup_path(self.path), raw)
        except OSError:
            # Yedek alınamazsa kaydetmeyi engelleme
            pass

    def has_disk_conflict(self) -> bool:
        """Dosya açıldıktan ya da son kayıttan sonra değişti mi."""
        if not self.path or self._disk_digest is None:
            return False
        # Diskteki dosya bozuk ya da yoksa korunacak bir surum yoktur;
        # bellekteki proje onu onarir
        raw = self._read_sound_tdp(self.path)
        if raw is None:
            return False
        return hashlib.sha256(raw).hexdigest() != self._disk_digest

    def save(self, force: bool = False):
        """Projeyi kaydet.

        Yazma atomiktir; ayrıca bir önceki sağlam sürüm `.tdp.bak`
        olarak saklanır, böylece yarım yazma kullanıcı verisini
        götürmez.

        Dosya bu nesne açtıktan sonra başka bir pencere ya da komut
        satırı tarafından değiştirildiyse kayıt yapılmaz ve
        ProjectConflictError yükseltilir; böylece ikinci pencere
        birincinin kaydını sessizce geri almaz. force=True bu denetimi
        atlar.
        """
        if not self.is_open or not self.path:
            raise RuntimeError(tr.ERR_NO_PROJECT)

        if getattr(self, "read_only", False):
            raise RuntimeError(tr.ERR_PROJECT_NEWER_SCHEMA)

        if not force and self.has_disk_conflict():
            raise ProjectConflictError(
                tr.ERR_PROJECT_CONFLICT.format(str(self.path))
            )

        self.data["updated_at"] = datetime.now(timezone.utc).isoformat()

        try:
            self._write_backup()
            atomic_write_json(self.path, self.data)
        except OSError as e:
            raise RuntimeError(
                tr.ERR_PROJECT_SAVE.format(str(e))
            ) from e

        self._disk_digest = _file_digest(self.path)
        self.modified = False

    def close(self):
        """Projeyi kapat."""
        self.data = None
        self.path = None
        self.modified = False
        self._disk_digest = None
        self.read_only = False

    def add_ayahs(self, ayahs: list):
        """Projeye ayet ekle."""
        if not self.is_open:
            return

        existing = {(a["surah"], a["ayah"]) for a in self.data["ayahs"]}
        for ayah in ayahs:
            key = (ayah["surah"], ayah["ayah"])
            # Var olmayan ayet (ör. çapraz atıftan gelen "bkz: 0") eklenmez;
            # açılışta validate_tdp zaten eleyecekti
            if not is_valid_ayah(*key):
                continue
            if key not in existing:
                self.data["ayahs"].append(ayah)
                existing.add(key)

        self.data["ayahs"].sort(key=lambda a: (a["surah"], a["ayah"]))
        self.modified = True

    def remove_ayahs(self, ayahs: list):
        """Projeden ayet çıkar."""
        if not self.is_open:
            return

        to_remove = {(a["surah"], a["ayah"]) for a in ayahs}
        self.data["ayahs"] = [
            a for a in self.data["ayahs"]
            if (a["surah"], a["ayah"]) not in to_remove
        ]
        self.modified = True

    def add_tafsirs(self, tafsir_ids: list):
        """Projeye tefsir ekle."""
        if not self.is_open:
            return

        for tid in tafsir_ids:
            if tid not in self.data["tafsirs"]:
                self.data["tafsirs"].append(tid)
                self.data["tafsir_order"].append(tid)

        self.modified = True

    def remove_tafsirs(self, tafsir_ids: list):
        """Projeden tefsir çıkar."""
        if not self.is_open:
            return

        to_remove = set(tafsir_ids)
        self.data["tafsirs"] = [
            t for t in self.data["tafsirs"] if t not in to_remove
        ]
        self.data["tafsir_order"] = [
            t for t in self.data["tafsir_order"] if t not in to_remove
        ]
        # Yoksayma kayıtlarını da temizle
        for tid in tafsir_ids:
            self.data["ignores"].pop(tid, None)

        self.modified = True

    def set_ignore(self, tafsir_id: str, surah: int,
                   ayahs: list = None, whole_surah: bool = False):
        """Belirli bir tefsir için ayet/süre yoksay.

        Ayet numaraları TDP'de kanonik olarak int saklanır.
        """
        if not self.is_open:
            return

        if tafsir_id not in self.data["ignores"]:
            self.data["ignores"][tafsir_id] = {}

        surah_key = str(surah)
        if whole_surah:
            self.data["ignores"][tafsir_id][surah_key] = "*"
        elif ayahs:
            existing = self.data["ignores"][tafsir_id].get(surah_key, [])
            if existing == "*":
                return
            if isinstance(existing, list):
                merged = list(existing) + list(ayahs)
                self.data["ignores"][tafsir_id][surah_key] = (
                    normalize_ayah_numbers(merged)
                )

        self.modified = True

    def remove_ignore(self, tafsir_id: str, surah: int,
                      ayahs: list = None):
        """Yoksaymayı geri al."""
        if not self.is_open:
            return

        if tafsir_id not in self.data["ignores"]:
            return

        surah_key = str(surah)
        if surah_key not in self.data["ignores"][tafsir_id]:
            return

        if ayahs is None:
            del self.data["ignores"][tafsir_id][surah_key]
        else:
            existing = self.data["ignores"][tafsir_id].get(surah_key, [])
            if existing == "*":
                # Tüm sure yoksayılmışken tek tek ayet geri alınırsa
                # kalan ayetler açık liste olarak tutulur
                count = surah_ayah_counts().get(surah)
                existing = list(range(1, count + 1)) if count else []
            if isinstance(existing, list):
                to_remove = set(normalize_ayah_numbers(ayahs))
                remaining = [
                    a for a in normalize_ayah_numbers(existing)
                    if a not in to_remove
                ]
                if remaining:
                    self.data["ignores"][tafsir_id][surah_key] = remaining
                else:
                    del self.data["ignores"][tafsir_id][surah_key]

        # Boş tefsir ignores kaydını temizle
        if not self.data["ignores"].get(tafsir_id):
            self.data["ignores"].pop(tafsir_id, None)

        self.modified = True

    def is_ignored(self, tafsir_id: str, surah: int, ayah: int) -> bool:
        """Belirli bir ayet yoksayılmış mı kontrol et."""
        if not self.is_open:
            return False

        ignores = self.data.get("ignores", {}).get(tafsir_id, {})
        surah_key = str(surah)

        if surah_key not in ignores:
            return False

        value = ignores[surah_key]
        if value == "*":
            return True
        if isinstance(value, list):
            # Kanonik tür int; eski projelerin metin kayıtları da okunur
            return _as_ayah_number(ayah) in normalize_ayah_numbers(value)

        return False

    # --- Capraz referans yok sayma ---

    def crossref_ignored_ids(self) -> set:
        """Elle yok sayilan capraz referans kimlikleri."""
        if not self.is_open:
            return set()
        return set(self.data.get("crossref_ignored", []))

    def is_crossref_ignored(self, ref_id: str) -> bool:
        return ref_id in self.crossref_ignored_ids()

    def set_crossref_ignored(self, ref_id: str, ignored: bool = True):
        """Capraz referansi yok say ya da yok saymayi geri al."""
        if not self.is_open or not ref_id:
            return
        lst = self.data.setdefault("crossref_ignored", [])
        if ignored and ref_id not in lst:
            lst.append(ref_id)
            self.modified = True
        elif not ignored and ref_id in lst:
            lst.remove(ref_id)
            self.modified = True

    def crossref_keywords(self) -> dict:
        """Projeye kaydedilmis kaynak basina arama kelimeleri."""
        if not self.is_open:
            return {}
        return dict(self.data.get("crossref_keywords", {}))

    def set_crossref_keyword(self, source_id: str, keyword):
        """Kaynagin proje arama kelimesini kaydet; None kaydi siler.

        Degisiklik olduysa True dondurur.
        """
        if not self.is_open or not source_id:
            return False
        d = self.data.setdefault("crossref_keywords", {})
        if keyword is None:
            if source_id not in d:
                return False
            del d[source_id]
        else:
            keyword = keyword.strip()
            if d.get(source_id) == keyword:
                return False
            d[source_id] = keyword
        self.modified = True
        return True

    def unresolved_crossref_count(self, refs: list) -> int:
        """Projede ayet olarak bulunmayan ve yok sayilmamis atif sayisi."""
        if not self.is_open:
            return 0
        ayahs = {(a["surah"], a["ayah"]) for a in self.data.get("ayahs", [])}
        ignored = self.crossref_ignored_ids()
        return sum(
            1 for r in refs
            if (r.surah, r.ref_ayah) not in ayahs and r.ref_id not in ignored
        )

    def update_ui_state(self, panels: list):
        """Panel/sekme durumunu güncelle."""
        if not self.is_open:
            return

        self.data["ui_state"]["panels"] = panels
        self.modified = True

    def set_grouping_mode(self, mode: str):
        """Gruplama modunu değiştir."""
        if not self.is_open:
            return

        if mode in ("tafsir_based", "ayah_based"):
            self.data["grouping_mode"] = mode
            self.modified = True

    def set_tafsir_order(self, order: list):
        """Tefsir sıralamasını değiştir."""
        if not self.is_open:
            return

        self.data["tafsir_order"] = order
        self.modified = True

    def get_export_settings(self, format_name: str) -> dict:
        """Export ayarlarını getir."""
        if not self.is_open:
            return {}

        return self.data.get("export_settings", {}).get(format_name, {})

    def set_export_settings(self, format_name: str, settings: dict):
        """Export ayarlarını güncelle."""
        if not self.is_open:
            return

        if "export_settings" not in self.data:
            self.data["export_settings"] = {}

        self.data["export_settings"][format_name] = settings
        self.modified = True
