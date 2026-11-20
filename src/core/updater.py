"""Uygulama ici guncelleme denetimi (Windows kurulum paketi icin).

Flatpak ve kaynaktan kurulumlar kendi guncelleme yollarina sahiptir; bu
modul yalnizca PyInstaller ile paketlenmis Windows surumunde etkin olur.
Yeni surum GitHub Releases uzerinden bulunur, kurulum dosyasi indirilip
sha256 ozetiyle dogrulanir ve Inno Setup kurulumu sessiz kipte
baslatilir. Kurulum eski surumun ustune yazar.
"""

import hashlib
import os
import platform
import re
import subprocess
import sys
import tempfile
from pathlib import Path
from typing import Callable, Optional

import requests

from src import __version__
from src.core.net_guard import (
    BlockedRequestError, MAX_REDIRECTS, check_url, safe_get,
)

GITHUB_REPO = "vktx71/tefsir-defteri"
RELEASE_API_URL = f"https://api.github.com/repos/{GITHUB_REPO}/releases/latest"
RELEASE_PAGE_URL = f"https://github.com/{GITHUB_REPO}/releases/latest"

# Surum bilgisi api.github.com'dan gelir; kurulum dosyasi github.com'dan
# objects.githubusercontent.com'a yonlendirilir
ALLOWED_HOSTS = (
    "api.github.com", "github.com", "objects.githubusercontent.com",
    "release-assets.githubusercontent.com",
)

# Kurulum dosyasi adi: TefsirDefteri-0.10.0-Kurulum.exe ve yanindaki .sha256
INSTALLER_PATTERN = re.compile(r"^TefsirDefteri-[\d.]+-Kurulum\.exe$")
MAX_INSTALLER_BYTES = 500 * 1024 * 1024


class UpdateInfo:
    """Bulunan yeni surumun bilgileri."""

    def __init__(self, version: str, installer_url: str,
                 checksum_url: Optional[str], page_url: str,
                 size: int = 0):
        self.version = version
        self.installer_url = installer_url
        self.checksum_url = checksum_url
        self.page_url = page_url
        self.size = size


def is_windows_bundle() -> bool:
    """Guncelleyicinin calisacagi ortam: PyInstaller paketi, Windows."""
    return bool(getattr(sys, "frozen", False)) and platform.system() == "Windows"


def parse_version(text: str) -> tuple:
    """"v0.10.1" gibi bir metni karsilastirilabilir demete cevir."""
    text = (text or "").strip().lstrip("vV")
    parts = []
    for piece in text.split("."):
        digits = re.match(r"\d+", piece)
        if not digits:
            break
        parts.append(int(digits.group()))
    return tuple(parts)


def is_newer(candidate: str, current: str = __version__) -> bool:
    """Aday surum kurulu surumden yeni mi."""
    cand, cur = parse_version(candidate), parse_version(current)
    if not cand:
        return False

    # 0.13 ile 0.13.0 ayni surumdur; sondaki sifirlar karsilastirmayi
    # bozmasin
    def _trim(parts):
        parts = list(parts)
        while parts and parts[-1] == 0:
            parts.pop()
        return tuple(parts)
    return _trim(cand) > _trim(cur)


def fetch_latest_release(session: Optional[requests.Session] = None
                         ) -> Optional[UpdateInfo]:
    """GitHub'daki son surumu getir; kurulu surumden yeni degilse None.

    Ag hatasi ve engellenen istekler cagirana yukselir; kullaniciya
    gosterilip gosterilmeyecegine cagiran karar verir.
    """
    session = session or requests.Session()
    session.headers.setdefault(
        "User-Agent", f"tefsir-defteri/{__version__}"
    )
    response, _ = safe_get(
        session, RELEASE_API_URL, ALLOWED_HOSTS,
        max_bytes=2 * 1024 * 1024,
    )
    data = response.json()
    return parse_release(data)


def parse_release(data: dict, current: str = __version__
                  ) -> Optional[UpdateInfo]:
    """Releases API yanitindan guncelleme bilgisi cikar."""
    if not isinstance(data, dict) or data.get("draft") or data.get("prerelease"):
        return None
    version = str(data.get("tag_name", "")).lstrip("vV")
    # Surum dosya adina girer; yalniz rakam ve noktadan olusmali
    # ("v99.0/../../x" gibi bir etiket kabul edilmez)
    if not re.fullmatch(r"\d+(\.\d+)*", version):
        return None
    if not is_newer(version, current):
        return None

    installer = checksum = None
    size = 0
    for asset in data.get("assets", []) or []:
        name = str(asset.get("name", ""))
        url = asset.get("browser_download_url", "")
        if INSTALLER_PATTERN.match(name):
            installer = url
            size = int(asset.get("size", 0) or 0)
        elif INSTALLER_PATTERN.match(name[:-len(".sha256")]) \
                and name.endswith(".sha256"):
            checksum = url
    if not installer:
        return None
    return UpdateInfo(
        version, installer, checksum,
        data.get("html_url") or RELEASE_PAGE_URL, size,
    )


def _stream_to_file(session: requests.Session, url: str, dest: Path,
                    progress: Optional[Callable[[int, int], None]] = None,
                    cancel_check: Optional[Callable[[], bool]] = None):
    """Buyuk dosyayi yonlendirmeleri dogrulayarak diske akit."""
    current = check_url(url, ALLOWED_HOSTS)
    for _ in range(MAX_REDIRECTS + 1):
        response = session.get(
            current, timeout=(10, 60), allow_redirects=False, stream=True
        )
        if response.is_redirect or response.is_permanent_redirect:
            location = response.headers.get("Location")
            response.close()
            if not location:
                raise BlockedRequestError("Yönlendirme hedefi belirtilmemiş")
            current = check_url(
                requests.compat.urljoin(current, location), ALLOWED_HOSTS
            )
            continue
        response.raise_for_status()
        declared = response.headers.get("Content-Length")
        total = int(declared) if declared and declared.isdigit() else 0
        if total > MAX_INSTALLER_BYTES:
            response.close()
            raise BlockedRequestError(f"Dosya çok büyük: {total} bayt")
        done = 0
        with open(dest, "wb") as f:
            for chunk in response.iter_content(chunk_size=256 * 1024):
                if cancel_check is not None and cancel_check():
                    response.close()
                    raise InterruptedError("İndirme iptal edildi")
                f.write(chunk)
                done += len(chunk)
                if done > MAX_INSTALLER_BYTES:
                    response.close()
                    raise BlockedRequestError("Dosya çok büyük")
                if progress:
                    progress(done, total)
        return
    raise BlockedRequestError("Çok fazla yönlendirme")


def sha256_of(path: Path) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for block in iter(lambda: f.read(1024 * 1024), b""):
            h.update(block)
    return h.hexdigest()


def download_installer(info: UpdateInfo, dest_dir: Optional[Path] = None,
                       progress: Optional[Callable[[int, int], None]] = None,
                       cancel_check: Optional[Callable[[], bool]] = None,
                       session: Optional[requests.Session] = None) -> Path:
    """Kurulum dosyasini indir ve sha256 ile dogrula; dosya yolunu dondur.

    Ozet dosyasi yayinda yoksa dogrulama yapilamaz; boyle bir surum
    kurulmaz, hata yukselir. Yayin akisi ozeti her zaman uretir.
    """
    session = session or requests.Session()
    session.headers.setdefault(
        "User-Agent", f"tefsir-defteri/{__version__}"
    )
    dest_dir = Path(dest_dir or tempfile.gettempdir()) / "tefsir-defteri-guncelleme"
    dest_dir.mkdir(parents=True, exist_ok=True)
    dest = dest_dir / f"TefsirDefteri-{info.version}-Kurulum.exe"

    if not info.checksum_url:
        raise RuntimeError("Yayında sha256 özeti yok; kurulum doğrulanamaz")
    response, _ = safe_get(
        session, info.checksum_url, ALLOWED_HOSTS, max_bytes=4096
    )
    expected = response.text.strip().split()[0].lower()
    if not re.fullmatch(r"[0-9a-f]{64}", expected):
        raise RuntimeError("Özet dosyası okunamadı")

    _stream_to_file(session, info.installer_url, dest, progress, cancel_check)

    actual = sha256_of(dest)
    if actual != expected:
        dest.unlink(missing_ok=True)
        raise RuntimeError(
            "İndirilen dosyanın özeti yayındakiyle uyuşmuyor; kurulum "
            "iptal edildi"
        )
    return dest


def launch_installer(installer: Path) -> None:
    """Inno Setup kurulumunu sessiz kipte baslat.

    /SILENT: yalnizca ilerleme penceresi gosterir, soru sormaz.
    /CLOSEAPPLICATIONS: dosyalari kilitleyen uygulamayi kapatir.
    /RESTARTAPPLICATIONS: kurulum bitince uygulamayi yeniden acar.
    Cagiran, kurulum baslar baslamaz uygulamayi kapatmalidir.
    """
    if platform.system() != "Windows":
        raise RuntimeError("Kurulum yalnızca Windows'ta başlatılabilir")
    flags = 0
    if hasattr(subprocess, "DETACHED_PROCESS"):
        flags = subprocess.DETACHED_PROCESS | subprocess.CREATE_NEW_PROCESS_GROUP
    subprocess.Popen(
        [str(installer), "/SILENT", "/NORESTART", "/CLOSEAPPLICATIONS",
         "/RESTARTAPPLICATIONS", "/SP-"],
        cwd=str(installer.parent), creationflags=flags, close_fds=True,
    )


def open_release_page() -> None:
    """Guncelleyicinin calismadigi ortamda yayin sayfasini tarayicida ac."""
    import webbrowser
    webbrowser.open(RELEASE_PAGE_URL)
