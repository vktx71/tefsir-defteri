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


# Ehl-i Sünnet itikadı sayılan çizgiler; bunların dışındaki itikadlar
# (Selefi, Mutezile, Şii vb.) etikette açıkça işaretlenir
EHLI_SUNNET_ITIKAD = {"Maturidi", "Eş'ari", "Eseri", "Ehl-i Sünnet"}


def mezhep_label(tafsir_info: dict) -> str:
    """Tefsirin mezhep etiketi (boş alanlar atlanır).

    tefsirler.json'daki 'itikad' (itikadi mezhep) ve 'amel' (ameli mezhep)
    alanlarından oluşturulur. İkisi de boşsa boş string döner.

    İtikadı Ehl-i Sünnet çizgisinde olanlar sade gösterilir:
    'Maturidi, Hanefi'. İtikadı Ehl-i Sünnet dışında olanlar açıkça
    belirtilir: 'itikadda Selefi - Ehl-i Sünnet dışı, amelde Hanbeli'.
    """
    itikad = (tafsir_info.get("itikad") or "").strip()
    amel = (tafsir_info.get("amel") or "").strip()

    if itikad and itikad not in EHLI_SUNNET_ITIKAD:
        parts = [f"itikadda {itikad} - Ehl-i Sünnet dışı"]
        if amel:
            parts.append(f"amelde {amel}")
        return ", ".join(parts)

    parts = [p for p in (itikad, amel) if p]
    return ", ".join(parts)
