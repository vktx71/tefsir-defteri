"""Testler için ortak yardımcılar."""

from pathlib import Path


def write_png(path: Path, size: tuple = (4, 4)) -> Path:
    """Gerçek bir PNG dosyası üret (kapak doğrulaması için)."""
    from PIL import Image

    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    Image.new("RGB", size, (10, 20, 30)).save(path, format="PNG")
    return path


def weasyprint_gerekli():
    """WeasyPrint ve çizim kütüphaneleri (Pango/GTK) yoksa testi atla.

    Windows CI makinesinde Pango kurulu değildir; WeasyPrint içe
    aktarılırken libgobject yüklenemez ve OSError düşer.
    """
    import pytest

    try:
        import weasyprint  # noqa: F401
    except (ImportError, OSError) as hata:
        pytest.skip(f"WeasyPrint çizim kütüphaneleri yüklenemedi: {hata}")
