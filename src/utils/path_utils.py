"""Dosya yolu güvenliği yardımcıları.

Görünen proje adı ile dosya sistemi kimliğini ayırır ve paylaşılan
TDP dosyalarının hedef dizinin dışına çıkmasını engeller.
"""

import re
import unicodedata
import uuid
from pathlib import Path
from typing import Optional

# Windows'ta ayrılmış aygıt adları
_RESERVED_NAMES = {
    "CON", "PRN", "AUX", "NUL",
    *(f"COM{i}" for i in range(1, 10)),
    *(f"LPT{i}" for i in range(1, 10)),
}

_TURKISH_MAP = str.maketrans({
    "ş": "s", "Ş": "S", "ğ": "g", "Ğ": "G", "ı": "i", "İ": "I",
    "ö": "o", "Ö": "O", "ü": "u", "Ü": "U", "ç": "c", "Ç": "C",
})

_UNSAFE = re.compile(r'[^A-Za-z0-9._ -]')
_DOTS = re.compile(r'\.{2,}')

MAX_NAME_LENGTH = 80


def safe_filename(name: str, fallback: str = "proje") -> str:
    """Görünen addan güvenli bir dosya/dizin adı üret.

    Yol ayıraçlarını, üst dizine çıkan parçaları ve platforma özel
    tehlikeli adları temizler. Sonuç her zaman tek bir yol parçasıdır.
    """
    if not isinstance(name, str):
        return fallback

    text = unicodedata.normalize("NFC", name).translate(_TURKISH_MAP)
    # Şapkalı ve aksanlı harfler (â, î, û, é) alt çizgiye dönmesin:
    # ayrıştırıp birleşik işaretleri at, kalan güvensizleri sonra temizle.
    text = "".join(
        ch for ch in unicodedata.normalize("NFKD", text)
        if not unicodedata.combining(ch)
    )
    # Kesme işareti ("Kur'an", "Âyetü'l-Kürsî") alt çizgiye dönmesin, atılsın.
    text = re.sub(r"['\u2018\u2019\u02bc\u02bf\u02be`´]", "", text)
    text = _UNSAFE.sub("_", text)
    text = _DOTS.sub(".", text)
    text = text.strip(" .")
    text = re.sub(r"[_ ]{2,}", " ", text).strip()

    if not text:
        return fallback
    # Windows "CON .txt" adını da aygıt sayar: nokta öncesi boşluk atılır
    if text.split(".")[0].rstrip(" ").upper() in _RESERVED_NAMES:
        text = f"_{text}"

    return text[:MAX_NAME_LENGTH].strip(" .") or fallback


def is_within(base: Path, target: Path) -> bool:
    """target yolunun base dizini içinde kaldığını doğrula."""
    try:
        base_resolved = Path(base).resolve()
        target_resolved = Path(target).resolve()
    except (OSError, RuntimeError):
        return False
    return (
        target_resolved == base_resolved
        or base_resolved in target_resolved.parents
    )


def resolve_within(base: Path, relative: str) -> Optional[Path]:
    """base içindeki göreli yolu çöz; dışarı çıkıyorsa None döndür.

    Mutlak yollar ve `..` içeren yollar reddedilir.
    """
    if not relative or not isinstance(relative, str):
        return None
    candidate = Path(relative)
    if candidate.is_absolute():
        return None
    resolved = (Path(base) / candidate)
    if not is_within(base, resolved):
        return None
    return resolved


def project_slug(base_dir: Path, name: str) -> str:
    """Proje dizini adı. Ad Latin harfe çevrilemiyorsa (Arapça, Kiril)
    "proje", "proje-2"... gibi boş bir ad seçilir; böylece ikinci Arapça
    adlı proje "dizin zaten var" hatası almaz."""
    slug = safe_filename(name, "")
    if slug:
        return slug
    base_dir = Path(base_dir)
    n = 1
    while True:
        aday = "proje" if n == 1 else f"proje-{n}"
        yol = base_dir / aday
        if not yol.exists() or (yol.is_dir() and not any(yol.iterdir())):
            return aday
        n += 1


def project_exports_dir(project_dir: Path) -> Path:
    """Projenin exports dizini; proje dışına çıkıyorsa hata yükselt.

    exports bir sembolik bağlantıysa ya da çözümlenmiş yolu proje
    dizininin dışındaysa olağan dışa aktarma kullanıcının proje dışındaki
    bir dosyasını değiştirebilir; bu durumda yazılmaz.
    """
    project_dir = Path(project_dir)
    exports = project_dir / "exports"
    if exports.is_symlink() or not is_within(project_dir, exports):
        raise RuntimeError(
            f"Dışa aktarma dizini proje klasörünün dışını gösteriyor: {exports}"
        )
    exports.mkdir(parents=True, exist_ok=True)
    return exports


def safe_output_path(base_dir: Path, name: str, extension: str,
                     fallback: str = "disa-aktarim") -> Path:
    """Dışa aktarım için base_dir içinde kalan güvenli çıktı yolu üret.

    Ad Latin harfe çevrilemiyorsa (Arapça adlı proje) `fallback`
    kullanılır; proje dışa aktarmalarında bu proje klasörünün adıdır.
    """
    fallback = safe_filename(fallback, "disa-aktarim") if fallback else "disa-aktarim"
    filename = f"{safe_filename(name, fallback)}{extension}"
    return Path(base_dir) / filename


def unique_output_path(path: Path, limit: int = 999) -> Path:
    """Var olan bir dosyanın üzerine yazmayan bir yol üret.

    Aynı adlı dosya varsa ada `-1`, `-2` gibi bir sıra eklenir. Sıra
    sınırı da doluysa rastgele bir son ek denenir. Var olan bir yol
    hiçbir durumda geri döndürülmez; hiç boş aday bulunamazsa
    FileExistsError yükseltilir.
    """
    path = Path(path)
    if not path.exists():
        return path

    stem, suffix = path.stem, path.suffix
    for index in range(1, limit + 1):
        candidate = path.with_name(f"{stem}-{index}{suffix}")
        if not candidate.exists():
            return candidate

    for _ in range(8):
        candidate = path.with_name(
            f"{stem}-{uuid.uuid4().hex[:8]}{suffix}"
        )
        if not candidate.exists():
            return candidate

    raise FileExistsError(
        f"Cakismayan bir cikti adi uretilemedi: {path}"
    )


def is_web_url(url: str) -> bool:
    """Adres yalnız http/https şemalı ve ana bilgisayar adlı mı?"""
    from urllib.parse import urlparse
    try:
        parsed = urlparse(str(url).strip())
    except ValueError:
        return False
    return parsed.scheme.lower() in ("http", "https") and bool(parsed.netloc)
