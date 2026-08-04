"""Dosya işlemleri yardımcı fonksiyonları."""

import json
import platform
import shutil
import subprocess
from pathlib import Path
from typing import Optional

# Uygulamanın oluşturduğu proje dizinlerini işaretleyen dosya adı
PROJECT_DIR_MARKER = ".tefsir-dizini-projesi"

# Proje dizininde uygulamanın kendi ürettiği girdiler
_APP_ENTRIES = {
    "exports", PROJECT_DIR_MARKER,
    "auto_cover.png", "custom_cover.png", "custom_cover.jpg",
}


def write_project_marker(project_dir: Path, tdp_name: str):
    """Proje dizinine sahiplik işaretçisini yaz.

    İşaretçi hangi TDP için oluşturulduğunu kaydeder; silme işlemi
    bu kaydı TDP dosyasıyla karşılaştırır.
    """
    from datetime import datetime, timezone

    marker = Path(project_dir) / PROJECT_DIR_MARKER
    payload = {
        "tdp": str(tdp_name),
        "created_at": datetime.now(timezone.utc).isoformat(),
    }
    with open(marker, "w", encoding="utf-8") as f:
        json.dump(payload, f, ensure_ascii=False, indent=2)


def _marker_tdp_name(marker: Path) -> Optional[str]:
    """İşaretçide kayıtlı TDP dosya adını oku.

    Eski sürümlerin boş işaretçisi ya da bozuk içerik için None döner.
    """
    try:
        with open(marker, "r", encoding="utf-8") as f:
            data = json.load(f)
    except (OSError, json.JSONDecodeError, UnicodeDecodeError):
        return None
    if isinstance(data, dict) and isinstance(data.get("tdp"), str):
        return data["tdp"]
    return None


def is_owned_project_dir(tdp_path: Path) -> bool:
    """TDP'nin bulunduğu dizinin uygulamaya ait olduğunu doğrula.

    Proje silme işlemi dizinin tamamını kaldırdığı için ev dizini
    gibi ortak klasörlerin yanlışlıkla silinmesini önler. İşaretçinin
    varlığı tek başına yeterli sayılmaz; dizinin gerçekten bu TDP için
    oluşturulduğu da doğrulanır.
    """
    tdp_path = Path(tdp_path).resolve()
    project_dir = tdp_path.parent

    if project_dir == Path.home().resolve():
        return False
    if project_dir == Path(project_dir.anchor):
        return False

    marker = project_dir / PROJECT_DIR_MARKER
    if marker.is_file():
        recorded = _marker_tdp_name(marker)
        if recorded is not None:
            return recorded == tdp_path.name
        # Eski sürümlerin boş işaretçisi: aşağıdaki kimlik denetimine düş

    # İşaretçisi olmayan ya da içeriksiz eski projeler: dizin adı TDP
    # adıyla eşleşmeli ve dizinde yalnızca uygulamanın ürettiği
    # girdiler bulunmalı
    if project_dir.name != tdp_path.stem:
        return False
    allowed = {tdp_path.name} | _APP_ENTRIES
    return all(entry.name in allowed for entry in project_dir.iterdir())


def delete_project(tdp_path: Path) -> tuple:
    """Projeyi güvenle sil.

    Dizin uygulamaya ait doğrulanırsa dizinin tamamı, aksi halde
    yalnızca TDP dosyası silinir.

    Returns: (silinen yol, dizin_silindi)
    """
    tdp_path = Path(tdp_path).resolve()
    remove_recent_project(str(tdp_path))
    if is_owned_project_dir(tdp_path):
        project_dir = tdp_path.parent
        shutil.rmtree(project_dir)
        return project_dir, True
    tdp_path.unlink()
    return tdp_path, False


def load_json(file_path: Path) -> dict:
    """JSON dosyası yükle."""
    with open(file_path, "r", encoding="utf-8") as f:
        return json.load(f)


def save_json(file_path: Path, data, indent: int = 2):
    """JSON dosyasi kaydet."""
    file_path.parent.mkdir(parents=True, exist_ok=True)
    with open(file_path, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=indent)


def get_config_dir() -> Path:
    """Uygulama ayar dizinini getir."""
    config_dir = Path.home() / ".config" / "tefsir-dizini"
    config_dir.mkdir(parents=True, exist_ok=True)
    return config_dir


def get_default_project_dir() -> Path:
    """Varsayılan proje dizinini getir."""
    docs_dir = Path.home() / "Belgeler" / "Tefsir Dizini Projeleri"
    docs_dir.mkdir(parents=True, exist_ok=True)
    return docs_dir


def load_settings() -> dict:
    """Uygulama ayarlarını yükle."""
    settings_path = get_config_dir() / "settings.json"
    if settings_path.exists():
        return load_json(settings_path)

    return {
        "theme": "dark",
        "language": "tr",
        "default_project_dir": str(get_default_project_dir()),
        "cache_dir": str(Path.home() / ".cache" / "tefsir-dizini"),
        "window_geometry": {
            "x": 100, "y": 100,
            "width": 1200, "height": 800,
            "maximized": False
        }
    }


def save_settings(settings: dict):
    """Uygulama ayarlarını kaydet."""
    settings_path = get_config_dir() / "settings.json"
    save_json(settings_path, settings)


def load_recent_projects() -> dict:
    """Son projeleri yükle.

    Diskte artık bulunmayan projeler listeye alınmaz.
    """
    recent_path = get_config_dir() / "recent_projects.json"
    if recent_path.exists():
        data = load_json(recent_path)
        data["projects"] = [
            p for p in data.get("projects", [])
            if p.get("path") and Path(p["path"]).exists()
        ]
        return data

    return {"projects": [], "max_recent": 10}


def save_recent_projects(data: dict):
    """Son projeleri kaydet."""
    recent_path = get_config_dir() / "recent_projects.json"
    save_json(recent_path, data)


def add_recent_project(name: str, path: str):
    """Son projeler listesine ekle."""
    from datetime import datetime, timezone

    data = load_recent_projects()
    max_recent = data.get("max_recent", 10)

    # Aynı yolu çıkar
    data["projects"] = [
        p for p in data["projects"] if p["path"] != path
    ]

    # Başa ekle
    data["projects"].insert(0, {
        "path": path,
        "name": name,
        "last_opened": datetime.now(timezone.utc).isoformat()
    })

    # Sınırı aşanları çıkar
    data["projects"] = data["projects"][:max_recent]

    save_recent_projects(data)


def remove_recent_project(path: str):
    """Son projeler listesinden kaldır."""
    target = Path(path).expanduser().resolve()
    data = load_recent_projects()
    data["projects"] = [
        p for p in data["projects"]
        if Path(p["path"]).expanduser().resolve() != target
    ]
    save_recent_projects(data)


_PINNED_KEY = "pinned_tafsirs"


def load_pinned() -> set:
    """Sabitlenmiş tefsir ID'lerini ayarlardan yükle."""
    return set(load_settings().get(_PINNED_KEY, []))


def save_pinned(pinned: set):
    """Sabitlenmiş tefsir ID'lerini ayarlara kaydet."""
    s = load_settings()
    s[_PINNED_KEY] = sorted(pinned)
    save_settings(s)


def open_file_manager(path: Path):
    """Dosya gezginini aç."""
    system = platform.system()
    path = Path(path)

    if path.is_file():
        path = path.parent

    try:
        if system == "Linux":
            subprocess.Popen(["xdg-open", str(path)])
        elif system == "Windows":
            subprocess.Popen(["explorer", str(path)])
        elif system == "Darwin":
            subprocess.Popen(["open", str(path)])
    except OSError:
        pass


def get_resource_path(relative_path: str) -> Path:
    """Kaynak dosya yolunu getir."""
    base_path = Path(__file__).parent.parent.parent
    return base_path / relative_path
