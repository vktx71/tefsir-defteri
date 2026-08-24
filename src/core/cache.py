"""Önbellek yönetimi."""

from pathlib import Path
from typing import Optional

from src.utils.file_utils import get_cache_dir, get_data_dir


DEFAULT_CACHE_DIR = get_cache_dir()

NOT_FOUND_MARKER = "<!-- TEFSIR_NOT_FOUND -->"

# Isaretci dosyasi bu boyutu asamaz; buyuk dosyalar okunmadan elenir
_NOT_FOUND_PROBE_LIMIT = 256


class CacheManager:
    """İndirilmiş tefsir dosyalarının önbellek yönetimi."""

    def __init__(self, cache_dir: Path = None):
        self.cache_dir = Path(cache_dir) if cache_dir else DEFAULT_CACHE_DIR
        self._ensure_dirs()

    def _ensure_dirs(self):
        """Önbellek dizin yapısını oluştur.

        Belgeler dizinine yazilamiyorsa (erisim kisitlanmis olabilir)
        uygulama acilamaz hale gelmesin diye veri dizinine dusulur.
        """
        try:
            (self.cache_dir / "sources").mkdir(parents=True, exist_ok=True)
        except OSError:
            self.cache_dir = get_data_dir() / "kaynaklar"
            (self.cache_dir / "sources").mkdir(parents=True, exist_ok=True)

    def get_cache_path(self, source_id: str, surah: int,
                       tefsir_id: str, ayah: int) -> Path:
        """Önbellek dosya yolunu oluştur."""
        return (
            self.cache_dir / "sources" / source_id / "tefsirs"
            / f"{surah:03d}" / f"{tefsir_id}" / f"{ayah:03d}.html"
        )

    def is_cached(self, source_id: str, surah: int,
                  tefsir_id: str, ayah: int) -> bool:
        """Dosyanın önbellekte olup olmadığını kontrol et."""
        path = self.get_cache_path(source_id, surah, tefsir_id, ayah)
        if path.exists():
            return True

        # .htm uzantısını da dene
        htm_path = path.with_suffix(".htm")
        return htm_path.exists()

    def get_cached_content(self, source_id: str, surah: int,
                           tefsir_id: str, ayah: int) -> Optional[str]:
        """Önbellekteki dosya içeriğini oku."""
        path = self.get_cache_path(source_id, surah, tefsir_id, ayah)

        if not path.exists():
            path = path.with_suffix(".htm")

        if not path.exists():
            return None

        with open(path, "r", encoding="utf-8") as f:
            content = f.read()

        return self._maybe_resplit(source_id, surah, tefsir_id, ayah, content)

    def _maybe_resplit(self, source_id: str, surah: int, tefsir_id: str,
                       ayah: int, content: str) -> str:
        """Eski önbellekteki çok ayetli içeriği ayet bölümlerine ayır.

        split_by_ayah özelliği eklenmeden önce indirilen sayfa tabanlı
        kaynaklarda (örn. tahavi.com) her ayet dosyası surenin tamamını
        içerir. Böyle bir içerik tespit edilirse bölünür, tüm ayetler
        önbelleğe yeniden yazılır ve istenen ayetin bölümü döndürülür.
        """
        from src.utils.ayah_splitter import split_for_source

        sections = split_for_source(source_id, content)
        if not sections or ayah not in sections:
            return content

        for sec_ayah, sec_html in sections.items():
            self.save_to_cache(source_id, surah, tefsir_id, sec_ayah, sec_html)
        return sections[ayah]

    def save_to_cache(self, source_id: str, surah: int,
                      tefsir_id: str, ayah: int, content: str):
        """İçeriği önbelleğe kaydet."""
        path = self.get_cache_path(source_id, surah, tefsir_id, ayah)
        path.parent.mkdir(parents=True, exist_ok=True)

        with open(path, "w", encoding="utf-8") as f:
            f.write(content)

    def get_cache_size(self) -> int:
        """Önbellek boyutunu byte olarak hesapla."""
        total = 0
        for f in self.cache_dir.rglob("*"):
            if f.is_file():
                total += f.stat().st_size
        return total

    def get_cached_count(self) -> int:
        """Önbellekteki dosya sayısını getir."""
        count = 0
        for f in self.cache_dir.rglob("*"):
            if f.is_file() and f.suffix in (".html", ".htm"):
                count += 1
        return count

    def clear_cache(self):
        """Tum onbellegi temizle."""
        import shutil
        sources_dir = self.cache_dir / "sources"
        if sources_dir.exists():
            shutil.rmtree(sources_dir)
        self._ensure_dirs()

    def save_not_found(self, source_id: str, surah: int,
                       tefsir_id: str, ayah: int):
        """Tefsirin bu ayet icin mevcut olmadigini isaretci dosya ile kaydet."""
        self.save_to_cache(source_id, surah, tefsir_id, ayah, NOT_FOUND_MARKER)

    def is_not_found(self, source_id: str, surah: int,
                     tefsir_id: str, ayah: int) -> bool:
        """Dosyanin 'tefsir yok' isaretcisi olup olmadigini kontrol et."""
        content = self.get_cached_content(source_id, surah, tefsir_id, ayah)
        return content is not None and content.strip() == NOT_FOUND_MARKER

    def is_not_found_file(self, source_id: str, surah: int,
                          tefsir_id: str, ayah: int) -> bool:
        """Onbellek dosyasi 'tefsir yok' isaretcisi mi.

        is_not_found ile ayni sonucu verir, ama dosyayi yalnizca isaretci
        boyutundaysa okur. Binlerce dosyalik onbellek taramasinda tum
        icerigi okumak ve yeniden bolmek pahaliya mal olur.
        """
        path = self.get_cache_path(source_id, surah, tefsir_id, ayah)
        if not path.exists():
            path = path.with_suffix(".htm")
            if not path.exists():
                return False
        try:
            if path.stat().st_size > _NOT_FOUND_PROBE_LIMIT:
                return False
            with open(path, "r", encoding="utf-8") as f:
                return f.read().strip() == NOT_FOUND_MARKER
        except (OSError, UnicodeDecodeError):
            return False

    @staticmethod
    def is_not_found_content(content: Optional[str]) -> bool:
        """Verilen icerigin 'tefsir yok' isaretcisi olup olmadigini kontrol et."""
        return content is not None and content.strip() == NOT_FOUND_MARKER

    def delete_cached(self, source_id: str, surah: int,
                      tefsir_id: str, ayah: int) -> bool:
        """Tek bir ayet tefsirinin onbellek dosyasini sil.

        Hem .html hem .htm uzantisini kontrol eder.
        Returns: Dosya silindiyse True.
        """
        path = self.get_cache_path(source_id, surah, tefsir_id, ayah)
        deleted = False
        if path.exists():
            path.unlink()
            deleted = True
        htm_path = path.with_suffix(".htm")
        if htm_path.exists():
            htm_path.unlink()
            deleted = True
        return deleted

    def clear_source_cache(self, source_id: str):
        """Belirli bir kaynağin onbellegini temizle."""
        import shutil
        source_dir = self.cache_dir / "sources" / source_id
        if source_dir.exists():
            shutil.rmtree(source_dir)
