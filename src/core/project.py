"""Proje yönetimi - oluştur, aç, kaydet."""

import json
from datetime import datetime, timezone
from pathlib import Path
from typing import Optional

from src.i18n import tr
from src.utils.file_utils import write_project_marker
from src.utils.path_utils import safe_filename, is_within, resolve_within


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
    "ui_state": {
        "panels": []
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
            "include_toc": True
        },
        "last_format": "epub"
    }
}


# Paylaşılan TDP dosyaları için kaynak tüketim sınırları
MAX_TDP_BYTES = 8 * 1024 * 1024
MAX_COVER_BYTES = 20 * 1024 * 1024
MAX_TEXT_LENGTH = 500
MAX_DESCRIPTION_LENGTH = 2000
MAX_AYAHS = 6236          # Kur'an'daki toplam ayet sayısı
MAX_TAFSIRS = 200
SURAH_COUNT = 114
GROUPING_MODES = ("tafsir_based", "ayah_based")
COVER_TYPES = ("auto", "custom", "none")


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
    clean["description"] = _clean_text(
        data.get("description"), MAX_DESCRIPTION_LENGTH
    )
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
            if not isinstance(surah, int) or isinstance(surah, bool):
                continue
            if not isinstance(ayah, int) or isinstance(ayah, bool):
                continue
            if not (1 <= surah <= SURAH_COUNT) or ayah < 1:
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
                    nums = [
                        n for n in value[:MAX_AYAHS]
                        if isinstance(n, int) and not isinstance(n, bool)
                        and n >= 1
                    ]
                    if nums:
                        entry[surah_key] = nums
            if entry:
                ignores[tid] = entry
    clean["ignores"] = ignores

    ui_state = data.get("ui_state")
    if isinstance(ui_state, dict) and isinstance(ui_state.get("panels"), list):
        clean["ui_state"] = {"panels": ui_state["panels"][:MAX_TAFSIRS]}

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


class Project:
    """TDP proje dosyası yönetimi."""

    def __init__(self):
        self.data = None
        self.path = None
        self.modified = False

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

    def cover_path(self) -> Optional[Path]:
        """Geçerli kapak dosyasını proje dizini içinde çöz.

        Paylaşılan TDP'nin makinedeki başka bir dosyayı kapak olarak
        göstermesini engellemek için yol proje dizinine kapsamlanır.
        """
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
                resolved = resolve_within(
                    self.project_dir, Path(custom).name
                )
                if resolved and resolved.is_file():
                    return resolved
            return None

        auto_cover = self.project_dir / "auto_cover.png"
        return auto_cover if auto_cover.is_file() else None

    def set_custom_cover(self, source: Path) -> Path:
        """Özel kapağı proje dizinine kopyala ve TDP'ye dosya adını yaz."""
        import shutil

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
        if not (dest.exists() and source == dest.resolve()):
            shutil.copy2(source, dest)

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
        slug = safe_filename(name)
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

        self.data = dict(DEFAULT_TDP)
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
        self.data["ui_state"] = {"panels": []}
        self.data["export_settings"] = dict(DEFAULT_TDP["export_settings"])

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

        try:
            with open(tdp_path, "r", encoding="utf-8") as f:
                data = json.load(f)
        except (json.JSONDecodeError, OSError, UnicodeDecodeError) as e:
            raise RuntimeError(
                tr.ERR_PROJECT_LOAD.format(str(e))
            ) from e

        self.data = validate_tdp(data)
        self.path = tdp_path
        self.modified = False

    def save(self):
        """Projeyi kaydet."""
        if not self.is_open or not self.path:
            raise RuntimeError(tr.ERR_NO_PROJECT)

        self.data["updated_at"] = datetime.now(timezone.utc).isoformat()

        try:
            with open(self.path, "w", encoding="utf-8") as f:
                json.dump(self.data, f, ensure_ascii=False, indent=2)
        except OSError as e:
            raise RuntimeError(
                tr.ERR_PROJECT_SAVE.format(str(e))
            ) from e

        self.modified = False

    def close(self):
        """Projeyi kapat."""
        self.data = None
        self.path = None
        self.modified = False

    def add_ayahs(self, ayahs: list):
        """Projeye ayet ekle."""
        if not self.is_open:
            return

        existing = {(a["surah"], a["ayah"]) for a in self.data["ayahs"]}
        for ayah in ayahs:
            key = (ayah["surah"], ayah["ayah"])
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
        """Belirli bir tefsir için ayet/süre yoksay."""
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
                ayah_set = set(existing)
                ayah_set.update(str(a) for a in ayahs)
                self.data["ignores"][tafsir_id][surah_key] = sorted(
                    ayah_set, key=int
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
            if isinstance(existing, list):
                to_remove = {str(a) for a in ayahs}
                remaining = [a for a in existing if a not in to_remove]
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
            return str(ayah) in value

        return False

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
