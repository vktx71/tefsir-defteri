"""Proje yönetimi - oluştur, aç, kaydet."""

import json
from datetime import datetime, timezone
from pathlib import Path
from typing import Optional

from src.i18n import tr
from src.utils.file_utils import PROJECT_DIR_MARKER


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

    def create(self, name: str, description: str, project_dir: Path,
               grouping_mode: str = "tafsir_based",
               cover_type: str = "auto",
               ayahs: list = None,
               tafsirs: list = None) -> Path:
        """Yeni proje oluştur ve TDP dosyasını kaydet."""
        project_dir = Path(project_dir) / name
        project_dir.mkdir(parents=True, exist_ok=True)
        (project_dir / PROJECT_DIR_MARKER).touch()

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

        tdp_path = project_dir / f"{name}.tdp"
        self.path = tdp_path
        self.save()
        self.modified = False

        return tdp_path

    def open(self, tdp_path: Path):
        """Mevcut projeyi aç."""
        tdp_path = Path(tdp_path)
        if not tdp_path.exists():
            raise FileNotFoundError(
                tr.ERR_PROJECT_NOT_FOUND.format(str(tdp_path))
            )

        try:
            with open(tdp_path, "r", encoding="utf-8") as f:
                self.data = json.load(f)
        except (json.JSONDecodeError, OSError) as e:
            raise RuntimeError(
                tr.ERR_PROJECT_LOAD.format(str(e))
            ) from e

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
