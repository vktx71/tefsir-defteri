"""Export abstract base class."""

import io
from abc import ABC, abstractmethod
from pathlib import Path

COVER_MAX_HEIGHT = 1600
COVER_JPEG_QUALITY = 85


def prepare_cover_image(cover_path: Path) -> tuple:
    """Kapağı çıktıya gömmek için küçült: (veri, uzantı, mime).

    Saydamlık beyaz zemine yatırılır, yükseklik COVER_MAX_HEIGHT pikseli
    aşıyorsa oran korunarak küçültülür ve JPEG'e çevrilir. Özgün dosyaya
    dokunulmaz. Görsel açılamazsa ya da JPEG daha büyük çıkarsa özgün
    veri olduğu gibi döner.
    """
    cover_path = Path(cover_path)
    original = cover_path.read_bytes()
    ext = cover_path.suffix.lower()
    orig_mime = "image/png" if ext == ".png" else "image/jpeg"
    orig = (original, ".png" if ext == ".png" else ".jpg", orig_mime)
    try:
        from PIL import Image

        with Image.open(io.BytesIO(original)) as img:
            img.load()
            if img.mode in ("RGBA", "LA", "P"):
                rgba = img.convert("RGBA")
                zemin = Image.new("RGB", rgba.size, (255, 255, 255))
                zemin.paste(rgba, mask=rgba.split()[-1])
                img = zemin
            else:
                img = img.convert("RGB")
            if img.height > COVER_MAX_HEIGHT:
                genislik = max(1, round(img.width * COVER_MAX_HEIGHT / img.height))
                img = img.resize((genislik, COVER_MAX_HEIGHT), Image.LANCZOS)
            out = io.BytesIO()
            img.save(out, "JPEG", quality=COVER_JPEG_QUALITY, optimize=True)
    except Exception:  # noqa: BLE001 - kapak sorunu dışa aktarımı düşürmesin
        return orig
    data = out.getvalue()
    if len(data) >= len(original):
        return orig
    return data, ".jpg", "image/jpeg"


class BaseExporter(ABC):
    """Tum export formatlari icin abstract base class."""

    @property
    @abstractmethod
    def format_name(self) -> str:
        """Format adi (epub, pdf, html)."""
        pass

    @property
    @abstractmethod
    def file_extension(self) -> str:
        """Dosya uzantisi (.epub, .pdf, .html)."""
        pass

    @abstractmethod
    def export(self, project, output_path: Path, **options) -> bool:
        """Projeyi disa aktar.

        Args:
            project: Project nesnesi
            output_path: Cikti dosya yolu
            **options: Ek secenekler

        Returns:
            Basarili ise True
        """
        pass

    @staticmethod
    def ayah_label(item: dict) -> str:
        """Bolum basligindaki ayet kismi: "Ayet 5" ya da "Ayet 38-40"."""
        start = item["ayah"]
        end = item.get("ayah_end", start)
        if end != start:
            return f"Ayet {start}-{end}"
        return f"Ayet {start}"

    @staticmethod
    def resolve_option(options: dict, key: str, project_value,
                       default=None):
        """Cagri secenegine proje ayarindan yuksek oncelik ver.

        CLI ya da dialog acikca bir secenek gonderdiyse (`--no-toc`
        gibi) proje ayari onu ezmemelidir.
        """
        value = options.get(key)
        if value is None:
            return project_value if project_value is not None else default
        return value
