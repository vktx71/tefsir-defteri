"""Metin yardımcı fonksiyonları."""


def format_surah_ayah(surah_name: str, ayah: int) -> str:
    """Sure ve ayet bilgisini formatla."""
    return f"{surah_name} - Ayet {ayah}"


def format_file_size(size_bytes: int) -> str:
    """Dosya boyutunu okunabilir formata çevir."""
    if size_bytes < 1024:
        return f"{size_bytes} B"
    elif size_bytes < 1024 * 1024:
        return f"{size_bytes / 1024:.1f} KB"
    elif size_bytes < 1024 * 1024 * 1024:
        return f"{size_bytes / (1024 * 1024):.1f} MB"
    else:
        return f"{size_bytes / (1024 * 1024 * 1024):.1f} GB"


def truncate_text(text: str, max_length: int = 50) -> str:
    """Uzun metni kısalt."""
    if len(text) <= max_length:
        return text
    return text[:max_length - 3] + "..."
