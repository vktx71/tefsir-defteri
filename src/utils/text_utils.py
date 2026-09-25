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

# Tefsir kayitlarindaki dil kodlarinin Turkce adlari
LANG_LABELS = {
    "tr": "Türkçe",
    "ar": "Arapça",
    "en": "İngilizce",
    "ur": "Urduca",
    "bn": "Bengalce",
    "ru": "Rusça",
    "ku": "Kürtçe",
    "fa": "Farsça",
    "ps": "Peştuca",
    "id": "Endonezce",
}

# Sagdan sola yazilan diller; disa aktarmada bolum yonu buna gore verilir
RTL_LANGUAGES = {"ar", "ur", "fa", "ps", "ckb", "sd", "ug"}


def lang_label(code: str) -> str:
    """Dil kodunun Turkce adi; bilinmiyorsa kodun kendisi."""
    code = (code or "").strip()
    return LANG_LABELS.get(code, code)


def is_rtl_language(code: str) -> bool:
    """Dil sagdan sola mi yazilir."""
    return (code or "").strip().lower() in RTL_LANGUAGES


def section_lang_attrs(language: str) -> str:
    """Disa aktarilan bolum kabina eklenecek lang ve dir oznitelikleri.

    Arapca disindaki sagdan sola dillerde (Urduca, Farsca) icerik yon
    bilgisi tasimaz; kap duzeyinde dir="rtl" verilmezse metin soldan
    hizalanir. Soldan saga dillerde yalniz lang verilir, Turkce ve bos
    dilde hicbir sey eklenmez.
    """
    code = (language or "").strip().lower()
    if not code or code == "tr":
        return ""
    if code in RTL_LANGUAGES:
        return f' lang="{code}" dir="rtl"'
    return f' lang="{code}"'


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


def crossref_status_text(ref, is_added: bool) -> str:
    """Çapraz atıf listesindeki durum kolonunun metnini üret.

    Sezgisel eleme atfı listeden düşürmez; kitap künyesine ya da dipnota
    benzeyen atıf "şüpheli" olarak işaretlenir ve kararı kullanıcı verir.
    Durum kolonu her güncellendiğinde bu işaretin korunması gerekir.
    """
    from src.i18n import tr

    metin = tr.CROSSREF_STATUS_EXISTS if is_added else tr.CROSSREF_STATUS_MISSING
    if getattr(ref, "suspicious", False):
        metin = f"{metin} ({tr.CROSSREF_SUSPECT_MARK})"
    return metin
