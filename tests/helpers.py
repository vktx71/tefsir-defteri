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

    Pango kurulu olmayan Windows makinesinde WeasyPrint içe aktarılırken
    libgobject yüklenemez ve OSError düşer.

    Windows yayın işinde (CI) Pango testlerden önce kurulur ve
    TEFSIR_PDF_TESTLERI_ZORUNLU=1 verilir; o zaman atlamak yerine test
    düşer, PDF sınaması sessizce kaybolmaz.
    """
    import os

    import pytest

    try:
        import weasyprint  # noqa: F401
    except (ImportError, OSError) as hata:
        ileti = f"WeasyPrint çizim kütüphaneleri yüklenemedi: {hata}"
        if os.environ.get("TEFSIR_PDF_TESTLERI_ZORUNLU") == "1":
            pytest.fail(ileti + " (TEFSIR_PDF_TESTLERI_ZORUNLU=1)")
        pytest.skip(ileti)
