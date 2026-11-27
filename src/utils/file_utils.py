"""Dosya işlemleri yardımcı fonksiyonları."""

import contextlib
import json
import os
import platform
import re
import sys
import shutil
import stat as _stat
import subprocess
import tempfile
import time
import uuid
from pathlib import Path
from typing import Optional

# Uygulamanın oluşturduğu proje dizinlerini işaretleyen dosya adı
PROJECT_DIR_MARKER = ".tefsir-defteri-projesi"

# Bu kurulumun oluşturduğu proje dizinlerinin kaydı. Sahiplik kararının
# güven kökü proje klasörünün içi değil, ayar dizinindeki bu dosyadır.
OWNED_PROJECTS_FILE = "owned_projects.json"

# Proje dizininde uygulamanın kendi ürettiği girdiler
_APP_ENTRIES = {
    "exports", PROJECT_DIR_MARKER,
    "auto_cover.png", "custom_cover.png", "custom_cover.jpg",
}


def _atomic_write(file_path: Path, mode: str, writer):
    """Geçici dosyaya yazıp `os.replace()` ile yerine koy.

    Aynı dizinde geçici dosyaya yazılır, diske senkronlanır ve
    `os.replace()` ile yerine konur. Böylece çökme, disk dolması ya da
    güç kesintisi hedef dosyayı yarım bırakmaz. `os.replace()` hedefteki
    sembolik bağlantının kendisini değiştirir, bağlantıyı izlemez;
    böylece dizin dışındaki bir dosya ezilemez.
    """
    file_path = Path(file_path)
    file_path.parent.mkdir(parents=True, exist_ok=True)

    tmp_name = None
    try:
        fd, tmp_name = tempfile.mkstemp(
            dir=str(file_path.parent),
            prefix=f".{file_path.name}.",
            suffix=".tmp",
        )
        encoding = "utf-8" if "b" not in mode else None
        with os.fdopen(fd, mode, encoding=encoding) as f:
            writer(f)
            f.flush()
            os.fsync(f.fileno())
        _replace_retry_permission(tmp_name, file_path)
        tmp_name = None
    finally:
        if tmp_name and os.path.exists(tmp_name):
            try:
                os.unlink(tmp_name)
            except OSError:
                pass


def atomic_write_json(file_path: Path, data, indent: int = 2):
    """JSON'u atomik olarak yaz."""
    _atomic_write(
        file_path, "w",
        lambda f: json.dump(data, f, ensure_ascii=False, indent=indent)
    )


def atomic_write_bytes(file_path: Path, payload: bytes):
    """Ham baytları atomik olarak yaz.

    Sembolik bağlantı izlenmez; hedef bir bağlantıysa bağlantının
    kendisi düz dosyayla değiştirilir.
    """
    _atomic_write(file_path, "wb", lambda f: f.write(payload))


# Hedef dosya başka bir programda açıkken (Windows'ta PDF okuyucular
# dosyayı silme paylaşımı vermeden açar) os.replace PermissionError verir.
# Okuyucu kısa süreli bir kilitse birkaç kez yeniden denenir.
_REPLACE_RETRIES = 5
_REPLACE_DELAY = 0.2

# Yarıda öldürülen dışa aktarmadan kalan geçici dosyalar bu yaştan
# eskiyse silinir; daha yenisi o an süren başka bir dışa aktarmanın olabilir.
_STALE_TEMP_AGE = 3600


class OutputFileLockedError(PermissionError):
    """Çıktı dosyası başka bir programda açık olduğu için yazılamadı.

    İleti kullanıcıya olduğu gibi gösterilir; arayüz bunu hata günlüğüne
    yazmadan iletişim penceresiyle bildirir.
    """

    def __init__(self, file_path: Path):
        self.file_path = Path(file_path)
        super().__init__(
            f"{self.file_path.name} başka bir programda açık. "
            "Kapatıp yeniden deneyin."
        )

    def __str__(self) -> str:
        return self.args[0]


def _clean_stale_output_temps(file_path: Path, max_age: float = _STALE_TEMP_AGE):
    """`atomic_output_path` artığı `.<ad>.XXXXXXXX<uzantı>` dosyalarını sil.

    Yalnızca mkstemp'in ürettiği biçimdeki (8 karakterlik rastgele parça),
    sembolik bağlantı olmayan ve `max_age` saniyeden eski düz dosyalar
    silinir. Windows'ta nokta ile başlayan dosya gizli değildir; kalıntı
    kullanıcının gözüne çarpar.
    """
    file_path = Path(file_path)
    pattern = re.compile(
        r"^\." + re.escape(file_path.stem)
        + r"\.[a-z0-9_]{8}" + re.escape(file_path.suffix or ".tmp") + r"$"
    )
    now = time.time()
    try:
        entries = list(file_path.parent.iterdir())
    except OSError:
        return
    for entry in entries:
        if not pattern.match(entry.name):
            continue
        try:
            st = entry.lstat()
            if not _stat.S_ISREG(st.st_mode):
                continue
            if now - st.st_mtime < max_age:
                continue
            entry.unlink()
        except OSError:
            pass


def _replace_retry_permission(src: str, dst: Path):
    """os.replace; Windows'ta Defender/OneDrive kısa süre kilitlerse
    birkaç kez yeniden dener, sonunda özgün PermissionError yükselir."""
    for attempt in range(_REPLACE_RETRIES + 1):
        try:
            os.replace(src, dst)
            return
        except PermissionError:
            if attempt >= _REPLACE_RETRIES:
                raise
            time.sleep(_REPLACE_DELAY)


def _replace_with_retry(src: str, dst: Path):
    """os.replace; hedef kilitliyse birkaç kez bekleyip yeniden dene."""
    for attempt in range(_REPLACE_RETRIES + 1):
        try:
            os.replace(src, dst)
            return
        except PermissionError:
            if attempt >= _REPLACE_RETRIES:
                raise OutputFileLockedError(dst) from None
            time.sleep(_REPLACE_DELAY)


@contextlib.contextmanager
def atomic_output_path(file_path: Path):
    """Çıktıyı geçici dosyaya yazdırıp başarıda hedefin yerine koy.

    Üçüncü taraf yazıcılar (EbookLib, WeasyPrint) dosya yolu ister; bu
    yardımcı aynı dizinde geçici bir yol verir. Blok hatasız biterse
    `os.replace()` ile hedef değiştirilir, hata olursa geçici dosya
    silinir ve önceki sağlam kitap yerinde kalır. Hedef başka bir
    programda açıksa birkaç kez yeniden denenir, olmazsa
    `OutputFileLockedError` yükselir. Başlarken önceki yarıda kalmış
    dışa aktarmaların eski geçici dosyaları temizlenir.
    """
    file_path = Path(file_path)
    file_path.parent.mkdir(parents=True, exist_ok=True)
    _clean_stale_output_temps(file_path)
    fd, tmp_name = tempfile.mkstemp(
        dir=str(file_path.parent),
        prefix=f".{file_path.stem}.",
        suffix=file_path.suffix or ".tmp",
    )
    os.close(fd)
    try:
        yield Path(tmp_name)
        _replace_with_retry(tmp_name, file_path)
        tmp_name = None
    finally:
        if tmp_name and os.path.exists(tmp_name):
            try:
                os.unlink(tmp_name)
            except OSError:
                pass


def _owned_registry_path() -> Path:
    return get_config_dir() / OWNED_PROJECTS_FILE


def _load_owned_registry() -> dict:
    """İşaretçi kimliği -> proje dizini eşlemesini oku."""
    path = _owned_registry_path()
    if not path.exists():
        return {}
    try:
        data = load_json(path)
    except (OSError, json.JSONDecodeError, UnicodeDecodeError):
        return {}
    entries = data.get("projects") if isinstance(data, dict) else None
    if not isinstance(entries, dict):
        return {}
    return {
        k: v for k, v in entries.items()
        if isinstance(k, str) and isinstance(v, str)
    }


def _save_owned_registry(entries: dict):
    try:
        atomic_write_json(_owned_registry_path(), {"projects": entries})
    except OSError:
        # Kayıt tutulamazsa sahiplik doğrulaması eski kimlik denetimine
        # düşer; silme yine güvenli tarafta kalır
        pass


def _register_owned_project(project_dir: Path, marker_id: str):
    entries = _load_owned_registry()
    resolved = str(Path(project_dir).resolve())
    # Aynı dizinin eski kayıtları ve artık var olmayan yollar temizlenir
    entries = {
        k: v for k, v in entries.items()
        if v != resolved and Path(v).is_dir()
    }
    entries[marker_id] = resolved
    _save_owned_registry(entries)


def _forget_owned_project(project_dir: Path):
    entries = _load_owned_registry()
    resolved = str(Path(project_dir).resolve())
    remaining = {k: v for k, v in entries.items() if v != resolved}
    if remaining != entries:
        _save_owned_registry(remaining)


def write_project_marker(project_dir: Path, tdp_name: str) -> str:
    """Proje dizinine sahiplik işaretçisini yaz.

    İşaretçi hangi TDP için oluşturulduğunu ve tek kullanımlık bir
    oluşturma kimliğini kaydeder. Kimlik ayrıca uygulamanın ayar
    dizinindeki kayda yazılır; silme kararı bu kayda bakar, böylece
    kopyalanmış ya da elle yazılmış bir işaretçi dizini sahiplenemez.
    """
    from datetime import datetime, timezone

    project_dir = Path(project_dir)
    marker_id = uuid.uuid4().hex
    payload = {
        "tdp": str(tdp_name),
        "id": marker_id,
        "created_at": datetime.now(timezone.utc).isoformat(),
    }
    atomic_write_json(project_dir / PROJECT_DIR_MARKER, payload)
    _register_owned_project(project_dir, marker_id)
    return marker_id


def _marker_data(marker: Path) -> Optional[dict]:
    """İşaretçi içeriğini oku.

    Eski sürümlerin boş işaretçisi ya da bozuk içerik için None döner.
    """
    try:
        with open(marker, "r", encoding="utf-8") as f:
            data = json.load(f)
    except (OSError, json.JSONDecodeError, UnicodeDecodeError):
        return None
    return data if isinstance(data, dict) else None


def is_owned_project_dir(tdp_path: Path) -> bool:
    """TDP'nin bulunduğu dizinin uygulamaya ait olduğunu doğrula.

    Proje silme işlemi dizinin tamamını kaldırdığı için ev dizini
    gibi ortak klasörlerin yanlışlıkla silinmesini önler. İşaretçi tek
    başına güven kökü sayılmaz: içindeki oluşturma kimliği uygulamanın
    kendi kaydında bulunmalı ve aynı dizini göstermelidir. Aksi halde
    dizin adı ve içerik denetimine düşülür.
    """
    tdp_path = Path(tdp_path).resolve()
    project_dir = tdp_path.parent

    if project_dir == Path.home().resolve():
        return False
    if project_dir == Path(project_dir.anchor):
        return False

    marker = project_dir / PROJECT_DIR_MARKER
    if marker.is_file() and not marker.is_symlink():
        data = _marker_data(marker)
        if data:
            recorded = data.get("tdp")
            marker_id = data.get("id")
            if (isinstance(recorded, str) and recorded == tdp_path.name
                    and isinstance(marker_id, str) and marker_id):
                known = _load_owned_registry().get(marker_id)
                if known and Path(known) == project_dir:
                    return True
        # Kimliksiz, bilinmeyen ya da bozuk işaretçi: aşağıdaki
        # kimlik denetimine düş

    # Bu kurulumun kaydında olmayan projeler: dizin adı TDP adıyla
    # eşleşmeli ve dizinde yalnızca uygulamanın ürettiği girdiler
    # bulunmalı. Yabancı tek bir dosya bile özyinelemeli silmeyi
    # engeller.
    if project_dir.name != tdp_path.stem:
        return False
    allowed = {tdp_path.name, f"{tdp_path.name}.bak"} | _APP_ENTRIES
    try:
        entries = list(project_dir.iterdir())
    except OSError:
        return False
    return all(entry.name in allowed for entry in entries)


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
        _forget_owned_project(project_dir)
        return project_dir, True
    tdp_path.unlink()
    return tdp_path, False


def load_json(file_path: Path) -> dict:
    """JSON dosyası yükle."""
    with open(file_path, "r", encoding="utf-8") as f:
        return json.load(f)


def save_json(file_path: Path, data, indent: int = 2):
    """JSON dosyasi kaydet."""
    atomic_write_json(file_path, data, indent)


def _xdg_dir(env_name: str, fallback: str) -> Path:
    """XDG taban dizinini cozumle.

    Ortam degiskeni tanimliysa (Flatpak gibi sanal ortamlar bunu kendi
    veri dizinine yonlendirir) o kullanilir; yoksa ev dizini altindaki
    klasik varsayilana dusulur.
    """
    value = os.environ.get(env_name, "").strip()
    if value:
        candidate = Path(value)
        if candidate.is_absolute():
            return candidate
    return Path.home() / fallback


def _windows_uygulama_dizini(env_name: str, yedek: str) -> Path:
    """Windows'un uygulama verisi dizinini cozumle.

    Ornek: APPDATA -> C:\\Users\\ad\\AppData\\Roaming
    """
    deger = os.environ.get(env_name, "").strip()
    if deger:
        aday = Path(deger)
        if aday.is_absolute():
            return aday
    return Path.home() / "AppData" / yedek


def get_config_dir() -> Path:
    """Uygulama ayar dizinini getir."""
    if platform.system() == "Windows":
        taban = _windows_uygulama_dizini("APPDATA", "Roaming")
    else:
        taban = _xdg_dir("XDG_CONFIG_HOME", ".config")
    config_dir = taban / "tefsir-defteri"
    config_dir.mkdir(parents=True, exist_ok=True)
    return config_dir


def get_data_dir() -> Path:
    """Uygulama veri dizinini getir.

    Belgeler dizinine yazilamadigi durumlarda yedek saklama yeridir.
    """
    if platform.system() == "Windows":
        return _windows_uygulama_dizini("LOCALAPPDATA", "Local") / "tefsir-defteri"
    return _xdg_dir("XDG_DATA_HOME", ".local/share") / "tefsir-defteri"


def get_cache_dir() -> Path:
    """Indirilen tefsirlerin saklandigi dizini getir.

    Bilerek ~/.cache altinda degildir: orasi sistem temizlik
    araclarinin sildigi bir yerdir ve indirilen tefsirlerin silinmesi
    saatler suren bir yeniden indirme demektir. Bunun yerine icerik,
    kullanicinin belgeler dizininde projelerin yaninda durur; hem
    goze gorunur hem de yedeklemeye dahil olur.

    Ayar dosyasinda "cache_dir" yazan kurulumlar etkilenmez; orada ne
    yaziyorsa o kullanilmaya devam eder.
    """
    return _belgeler_dizini() / "Tefsir Defteri Kaynaklar"


def _windows_belgeler() -> Optional[Path]:
    """Windows'ta belgeler klasorunu kayit defterinden oku.

    Klasor kullanici tarafindan tasinmis ya da OneDrive'a
    yonlendirilmis olabilir; kayit defteri gercek konumu verir.
    """
    try:
        import winreg
    except ImportError:
        return None

    try:
        with winreg.OpenKey(
            winreg.HKEY_CURRENT_USER,
            r"Software\Microsoft\Windows\CurrentVersion"
            r"\Explorer\Shell Folders",
        ) as anahtar:
            deger, _ = winreg.QueryValueEx(anahtar, "Personal")
    except OSError:
        return None

    if not isinstance(deger, str) or not deger.strip():
        return None
    yol = Path(os.path.expandvars(deger))
    return yol if yol.is_absolute() else None


def _belgeler_dizini() -> Path:
    """Kullanicinin belgeler dizinini bul.

    Dizinin adi ve yeri isletim sistemine, dile ve kullanici ayarina
    gore degisir. Sirasiyla: ortam degiskeni, Windows kayit defteri,
    xdg-user-dirs ayari, ev dizininde var olan klasor. Flatpak icinde
    xdg-user-dirs ayari sandbox'a birlikte geldigi icin ayni yol
    bulunur.
    """
    ortam = os.environ.get("XDG_DOCUMENTS_DIR", "").strip()
    if ortam:
        yol = Path(os.path.expandvars(ortam)).expanduser()
        if yol.is_absolute():
            return yol

    if platform.system() == "Windows":
        yol = _windows_belgeler()
        if yol is not None:
            return yol
        return Path.home() / "Documents"

    ayar = _xdg_dir("XDG_CONFIG_HOME", ".config") / "user-dirs.dirs"
    try:
        icerik = ayar.read_text(encoding="utf-8")
    except OSError:
        icerik = ""

    for satir in icerik.splitlines():
        satir = satir.strip()
        if not satir.startswith("XDG_DOCUMENTS_DIR="):
            continue
        deger = satir.split("=", 1)[1].strip().strip('"')
        # Dosyadaki degerler $HOME/... bicimindedir
        deger = deger.replace("$HOME", str(Path.home()))
        yol = Path(deger).expanduser()
        if yol.is_absolute():
            return yol

    # Ayar yoksa ev dizininde hangisi varsa o kullanilir; boylece
    # Ingilizce kurulumlarda ikinci bir klasor olusturulmaz.
    for ad in ("Belgeler", "Documents"):
        aday = Path.home() / ad
        if aday.is_dir():
            return aday

    return Path.home() / "Belgeler"


def get_default_project_dir() -> Path:
    """Varsayılan proje dizinini getir.

    Belgeler dizini olusturulamiyorsa (sanal ortamlarda erisim
    kisitlanmis olabilir) uygulama acilamaz hale gelmesin diye ev
    dizinine dusulur.
    """
    docs_dir = _belgeler_dizini() / "Tefsir Defteri Projeleri"
    try:
        docs_dir.mkdir(parents=True, exist_ok=True)
    except OSError:
        docs_dir = Path.home() / "Tefsir Defteri Projeleri"
        try:
            docs_dir.mkdir(parents=True, exist_ok=True)
        except OSError:
            return Path.home()
    return docs_dir


def _default_settings() -> dict:
    return {
        "theme": "dark",
        "language": "tr",
        "default_project_dir": str(get_default_project_dir()),
        "cache_dir": str(get_cache_dir()),
        "check_updates": True,
        "window_geometry": {
            "x": 100, "y": 100,
            "width": 1200, "height": 800,
            "maximized": False
        }
    }


def load_settings() -> dict:
    """Uygulama ayarlarını yükle.

    Ayar dosyası bozuksa uygulama açılamaz hale gelmesin diye güvenli
    varsayılanlara dönülür.
    """
    settings_path = get_config_dir() / "settings.json"
    if settings_path.exists():
        try:
            data = load_json(settings_path)
        except (OSError, json.JSONDecodeError, UnicodeDecodeError):
            return _default_settings()
        if isinstance(data, dict):
            return data

    return _default_settings()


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
        try:
            data = load_json(recent_path)
        except (OSError, json.JSONDecodeError, UnicodeDecodeError):
            data = None
        if isinstance(data, dict):
            data["projects"] = [
                p for p in data.get("projects", [])
                if isinstance(p, dict) and p.get("path")
                and Path(p["path"]).exists()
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


def recent_opened_local(last_opened: str, fmt: str = "%d.%m.%Y %H:%M") -> str:
    """Son projeler kaydındaki ISO saati yerel saate çevirip biçimle.

    Kayıt UTC yazılır; saat dilimi taşımayan eski kayıtlar olduğu gibi
    yerel kabul edilir. Çözülemeyen değer olduğu gibi döner.
    """
    from datetime import datetime

    if not last_opened:
        return ""
    try:
        dt = datetime.fromisoformat(last_opened)
    except (TypeError, ValueError):
        return str(last_opened)
    if dt.tzinfo is not None:
        dt = dt.astimezone()
    return dt.strftime(fmt)


def find_recent_project_by_name(name: str) -> Optional[str]:
    """Son projeler listesinde görünen ada (ya da klasör adına) göre yol bul.

    Büyük/küçük harf duyarsız eşleşir; yalnız diskte duran ilk kayıt döner.
    """
    if not name:
        return None
    wanted = name.strip().casefold()
    for p in load_recent_projects().get("projects", []):
        path = p.get("path") or ""
        cands = {(p.get("name") or "").strip().casefold()}
        try:
            cands.add(Path(path).stem.casefold())
            cands.add(Path(path).parent.name.casefold())
        except (TypeError, ValueError):
            pass
        if wanted in cands and path and Path(path).expanduser().exists():
            return path
    return None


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
    """Kaynak dosya yolunu getir.

    PyInstaller paketinde kaynaklar (config, docs, resources) acilan
    gecici dizine, sys._MEIPASS altina konur.
    """
    frozen_base = getattr(sys, "_MEIPASS", None)
    if frozen_base:
        return Path(frozen_base) / relative_path
    base_path = Path(__file__).parent.parent.parent
    return base_path / relative_path
