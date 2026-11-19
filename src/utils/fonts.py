"""Pakete gömülü Arapça yazı tipi (Amiri, SIL OFL).

Amiri Windows'ta ve birçok Linux'ta kurulu değildir; PDF, EPUB, HTML ve
önizleme aynı dosyaları `resources/fonts/` altından kullanır.
"""

import base64
from pathlib import Path
from typing import Callable, List, Tuple

from src.utils.file_utils import get_resource_path

FONT_FAMILY = "Amiri"
# (dosya adı, font-weight) — EPUB boyutu için yalnız normal ve kalın
FONT_FILES: List[Tuple[str, str]] = [
    ("Amiri-Regular.ttf", "normal"),
    ("Amiri-Bold.ttf", "bold"),
]
FONT_MIME = "font/ttf"


def fonts_dir() -> Path:
    return get_resource_path("resources/fonts")


def font_paths() -> List[Path]:
    """Var olan gömülü yazı tipi dosyaları."""
    return [fonts_dir() / ad for ad, _ in FONT_FILES
            if (fonts_dir() / ad).is_file()]


def font_face_css(url_for: Callable[[Path], str]) -> str:
    """Her kesit için @font-face kuralı; url_for dosya yolundan URL üretir.

    `local()` önce gelir: sistemde Amiri kuruluysa onu kullanır.
    """
    kurallar = []
    for ad, agirlik in FONT_FILES:
        yol = fonts_dir() / ad
        if not yol.is_file():
            continue
        kurallar.append(
            "@font-face {\n"
            f'    font-family: "{FONT_FAMILY}";\n'
            "    font-style: normal;\n"
            f"    font-weight: {agirlik};\n"
            f'    src: url("{url_for(yol)}") format("truetype");\n'
            "}\n"
        )
    return "".join(kurallar)


def data_uri(path: Path) -> str:
    veri = base64.b64encode(Path(path).read_bytes()).decode("ascii")
    return f"data:{FONT_MIME};base64,{veri}"


def register_qt_fonts() -> int:
    """Yazı tiplerini Qt'ye tanıt (QFontDatabase); eklenen sayıyı döndür."""
    try:
        from PyQt6.QtGui import QFontDatabase
    except ImportError:
        return 0
    eklenen = 0
    for yol in font_paths():
        if QFontDatabase.addApplicationFont(str(yol)) != -1:
            eklenen += 1
    return eklenen


# --- Önizleme (QtWebEngine) ---
# Okuyucu panelinde file:// erişimi güvenlik için kapalıdır; yazı tipleri
# yalnız bu dizinden dosya sunan özel bir şemayla verilir.
FONT_SCHEME = b"tdfont"
_handlers = {}


def scheme_url(path: Path) -> str:
    return f"{FONT_SCHEME.decode()}:{Path(path).name}"


def register_font_scheme():
    """Şemayı tanıt; QApplication kurulmadan önce çağrılmalı."""
    try:
        from PyQt6.QtWebEngineCore import QWebEngineUrlScheme
    except ImportError:
        return
    if QWebEngineUrlScheme.schemeByName(FONT_SCHEME).name() == FONT_SCHEME:
        return
    sema = QWebEngineUrlScheme(FONT_SCHEME)
    sema.setSyntax(QWebEngineUrlScheme.Syntax.Path)
    sema.setFlags(
        QWebEngineUrlScheme.Flag.SecureScheme
        | QWebEngineUrlScheme.Flag.LocalAccessAllowed
        | QWebEngineUrlScheme.Flag.CorsEnabled
    )
    QWebEngineUrlScheme.registerScheme(sema)


def resolve_scheme_path(name: str):
    """Şema yolundan yazı tipi dosyası; yalnız FONT_FILES adları geçer."""
    izinli = {ad for ad, _ in FONT_FILES}
    ad = (name or "").lstrip("/")
    if ad not in izinli:
        return None
    yol = fonts_dir() / ad
    return yol if yol.is_file() else None


def install_font_scheme_handler(profile) -> bool:
    """Profile şema işleyicisini bir kez kur."""
    try:
        from PyQt6.QtCore import QBuffer, QByteArray, QIODevice
        from PyQt6.QtWebEngineCore import (
            QWebEngineUrlRequestJob, QWebEngineUrlSchemeHandler
        )
    except ImportError:
        return False
    if profile is None or id(profile) in _handlers:
        return id(profile) in _handlers
    if profile.urlSchemeHandler(FONT_SCHEME) is not None:
        return True

    class _FontHandler(QWebEngineUrlSchemeHandler):
        def requestStarted(self, job):
            yol = resolve_scheme_path(job.requestUrl().path())
            if yol is None:
                job.fail(QWebEngineUrlRequestJob.Error.UrlNotFound)
                return
            buf = QBuffer(job)
            buf.setData(QByteArray(yol.read_bytes()))
            buf.open(QIODevice.OpenModeFlag.ReadOnly)
            job.reply(FONT_MIME.encode(), buf)

    handler = _FontHandler(profile)
    profile.installUrlSchemeHandler(FONT_SCHEME, handler)
    _handlers[id(profile)] = handler
    return True
