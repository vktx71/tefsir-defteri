"""Kapak oluşturma modülü (Pillow tabanlı)."""

import os
import textwrap
from pathlib import Path
from typing import Optional, Tuple

from PIL import Image, ImageDraw, ImageFont


# Yazı rengi: Koyu sepya/kahve (mürekkep etkisi)
TEXT_COLOR = (62, 39, 35)

# ROI (Yazı Alanı) oransal koordinatları
ROI_LEFT = 0.30
ROI_RIGHT = 0.70
ROI_TOP = 0.30
ROI_BOTTOM = 0.68

# Font arama sırası
FONT_SEARCH_ORDER = [
    "font.ttf",  # Proje dizininde
    "Amiri-Regular.ttf",
    "Amiri",
    "ScheherazadeNew-Regular.ttf",
    "Scheherazade New",
    "NotoNaskhArabic-Regular.ttf",
    "Noto Naskh Arabic",
    "CrimsonText-Regular.ttf",
    "Crimson Text",
    "DejaVuSerif.ttf",
    "DejaVu Serif",
    "LiberationSerif-Regular.ttf",
    "Liberation Serif",
]

def _font_dizinleri() -> list:
    """Yazi tipi aranacak sistem dizinlerini isletim sistemine gore ver."""
    dizinler = [
        # Linux
        Path("/usr/share/fonts"),
        Path("/usr/local/share/fonts"),
        Path.home() / ".fonts",
        Path.home() / ".local/share/fonts",
        # Flatpak: pakete gomulu yazi tipleri ve ana makineden gelenler
        Path("/app/share/fonts"),
        Path("/run/host/fonts"),
        # macOS
        Path("/Library/Fonts"),
        Path("/System/Library/Fonts"),
        Path.home() / "Library" / "Fonts",
    ]

    # Windows
    windir = os.environ.get("WINDIR", "").strip()
    if windir:
        dizinler.append(Path(windir) / "Fonts")
    yerel = os.environ.get("LOCALAPPDATA", "").strip()
    if yerel:
        dizinler.append(
            Path(yerel) / "Microsoft" / "Windows" / "Fonts"
        )

    return dizinler


# Sistem font dizinleri
FONT_DIRS = _font_dizinleri()


_FONT_EXTS = {".ttf", ".otf", ".ttc"}
_system_font_cache = {}


def _bundled_font() -> Optional[str]:
    """Uygulamayla gelen Amiri yazı tipi (PyInstaller paketinde de)."""
    from src.utils.file_utils import get_resource_path
    path = get_resource_path("resources/fonts/Amiri-Regular.ttf")
    return str(path) if path.is_file() else None


def find_font(project_dir: Path = None) -> Optional[str]:
    """Uygun fontu bul.

    Arama sırası:
    1. Proje dizininde font.ttf
    2. Uygulamayla gelen Amiri (Windows'ta sistemde Amiri yoktur)
    3. Sistemde Amiri, Crimson Text, DejaVu Serif / Liberation Serif

    Sistem taraması pahalıdır (her ad için rglob); sonuç önbelleğe alınır.
    """
    # Proje dizininde font.ttf
    if project_dir:
        local_font = project_dir / "font.ttf"
        if local_font.is_file():
            return str(local_font)

    bundled = _bundled_font()
    if bundled:
        return bundled

    if "system" not in _system_font_cache:
        _system_font_cache["system"] = _find_system_font()
    return _system_font_cache["system"]


def _find_system_font() -> Optional[str]:
    """Sistem font dizinlerinde FONT_SEARCH_ORDER sırasıyla ara."""
    # Dizinleri bir kez tara
    candidates = []
    for font_dir in FONT_DIRS:
        try:
            if not font_dir.is_dir():
                continue
            for font_file in font_dir.rglob("*"):
                if (font_file.suffix.lower() in _FONT_EXTS
                        and font_file.is_file()):
                    candidates.append(font_file)
        except OSError:
            continue

    for font_name in FONT_SEARCH_ORDER[1:]:
        # PIL font adlarıyla dene
        try:
            ImageFont.truetype(font_name, 12)
            return font_name
        except (OSError, IOError):
            pass

        # Dizinlerde ara
        wanted = font_name.lower()
        for font_file in candidates:
            if (font_file.name.lower() == wanted
                    or font_file.stem.lower() == wanted):
                return str(font_file)

    return None


def calculate_font_size(draw: ImageDraw.Draw, text: str,
                        font_path: str,
                        max_width: int, max_height: int,
                        min_size: int = 16,
                        max_size: int = 72) -> Tuple[ImageFont.FreeTypeFont, list]:
    """Metin alana sığacak en büyük font boyutunu hesapla."""
    best_font = None
    best_lines = []

    for size in range(max_size, min_size - 1, -1):
        try:
            font = ImageFont.truetype(font_path, size)
        except (OSError, IOError):
            font = ImageFont.load_default()

        # Satır kaydırma
        wrapped = textwrap.wrap(text, width=max(10, max_width // (size // 2)))
        if not wrapped:
            wrapped = [text]

        # Toplam yükseklik hesapla
        total_height = 0
        fits = True
        for line in wrapped:
            bbox = draw.textbbox((0, 0), line, font=font)
            line_width = bbox[2] - bbox[0]
            line_height = bbox[3] - bbox[1]
            total_height += line_height + 4

            if line_width > max_width:
                fits = False
                break

        if fits and total_height <= max_height:
            best_font = font
            best_lines = wrapped
            break

    if best_font is None:
        try:
            best_font = ImageFont.truetype(font_path, min_size)
        except (OSError, IOError):
            best_font = ImageFont.load_default()
        best_lines = textwrap.wrap(text, width=30) or [text]

    return best_font, best_lines


def generate_cover(template_path: Path, output_path: Path,
                   title: str, description: str = "",
                   project_dir: Path = None) -> bool:
    """Kapak resmi oluştur.

    template_path: Şablon resim yolu (resources/cover.png)
    output_path: Çıktı dosya yolu
    title: Proje adı
    description: Proje açıklaması
    project_dir: Proje dizini (font araması için)
    """
    try:
        img = Image.open(template_path)
    except (OSError, IOError):
        # Şablon yoksa boş bir kapak oluştur
        img = Image.new("RGB", (600, 900), color=(245, 235, 220))

    draw = ImageDraw.Draw(img)
    width, height = img.size

    # ROI hesapla
    roi_left = int(width * ROI_LEFT)
    roi_right = int(width * ROI_RIGHT)
    roi_top = int(height * ROI_TOP)
    roi_bottom = int(height * ROI_BOTTOM)

    max_width = roi_right - roi_left
    max_height = roi_bottom - roi_top

    # Font bul
    font_path = find_font(project_dir)

    # Metin hazırla
    text = title
    if description:
        text = f"{title}\n\n{description}"

    if font_path:
        font, lines = calculate_font_size(
            draw, text, font_path, max_width, max_height
        )
    else:
        font = ImageFont.load_default()
        lines = textwrap.wrap(text, width=30) or [text]

    # Toplam yükseklik hesapla (dikey ortalama için)
    total_height = 0
    line_heights = []
    for line in lines:
        bbox = draw.textbbox((0, 0), line, font=font)
        h = bbox[3] - bbox[1]
        line_heights.append(h)
        total_height += h + 4

    # Dikey ortalama
    y = roi_top + (max_height - total_height) // 2

    # Ciz
    for i, line in enumerate(lines):
        bbox = draw.textbbox((0, 0), line, font=font)
        line_width = bbox[2] - bbox[0]
        x = roi_left + (max_width - line_width) // 2
        draw.text((x, y), line, fill=TEXT_COLOR, font=font)
        y += line_heights[i] + 4

    # Kaydet
    output_path = Path(output_path)
    output_path.parent.mkdir(parents=True, exist_ok=True)
    # Hedef bir symlink ise yazma isteği bağlantının gösterdiği
    # dosyaya gider; hazırlanmış bir proje klasörü bu yolla proje
    # dışındaki bir dosyayı ezebilir
    if output_path.is_symlink():
        output_path.unlink()
    img.save(str(output_path), "PNG")

    return True
