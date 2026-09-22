"""Önbellek yönetimi."""

from pathlib import Path
from typing import Optional

from src.utils.file_utils import get_cache_dir, get_data_dir


DEFAULT_CACHE_DIR = get_cache_dir()

NOT_FOUND_MARKER = "<!-- TEFSIR_NOT_FOUND -->"

# Altafsir.com tefsiri olmayan ayette 200 donup bu cumleyi basar
ALTAFSIR_MISSING_PHRASE = "تفسير هذه الآية غير موجود"

# Ayiklanmis tek ayet tefsiri bu boyutu asiyorsa buyuk olasilikla sitenin
# tum sayfasi (menu, CSS, JavaScript) icerik sanilmistir
SUSPICIOUS_CONTENT_SIZE = 40 * 1024

# Isaretci dosyasi bu boyutu asamaz; buyuk dosyalar okunmadan elenir
_NOT_FOUND_PROBE_LIMIT = 256


class CacheManager:
    """İndirilmiş tefsir dosyalarının önbellek yönetimi."""

    # Kaynak bazinda "bu ayette tefsir yok" isaretleri. Sayfa 200 donup
    # bu metni basiyorsa icerik degil, bos ayet sayfasidir. Kaynak
    # yapilandirmasindaki "not_found_markers" alanindan beslenir;
    # altafsir icin sabit deger eski yapilandirmalarla uyum icindir.
    _source_not_found_markers: dict = {"005": [ALTAFSIR_MISSING_PHRASE]}

    @classmethod
    def register_source_markers(cls, sources_config: dict):
        """kaynaklar.json icindeki not_found_markers alanlarini kaydet."""
        for source_id, config in (sources_config or {}).items():
            markers = list(config.get("not_found_markers") or [])
            if source_id == "005" and ALTAFSIR_MISSING_PHRASE not in markers:
                markers.append(ALTAFSIR_MISSING_PHRASE)
            if markers:
                cls._source_not_found_markers[source_id] = markers

    @classmethod
    def not_found_markers(cls, source_id: str) -> list:
        """Kaynagin bos ayet isaretlerini dondur."""
        return list(cls._source_not_found_markers.get(source_id, []))

    # Yerel kaynaklar: {source_id: {"base_path", "path_pattern", "encoding"}}
    # Bu kaynaklarin dosyalari kullanicinin kendi deposundadir; onbellek
    # yoneticisi oraya hicbir sey yazmaz, yalniz okur.
    _local_sources: dict = {}

    @classmethod
    def register_local_sources(cls, sources_config: dict):
        """kaynaklar icinden source_type=local olanlari tanit."""
        yeni = {}
        for source_id, config in (sources_config or {}).items():
            if config.get("source_type") != "local":
                continue
            if not config.get("base_path"):
                continue
            yeni[source_id] = {
                "base_path": Path(config["base_path"]),
                "path_pattern": config.get(
                    "path_pattern",
                    "{tefsir_dizin}/{sure_no:03d}/{ayet_no:03d}.htm"
                ),
                "encoding": config.get("encoding") or "utf-8",
            }
        cls._local_sources = yeni

    @classmethod
    def is_local_source(cls, source_id: str) -> bool:
        return source_id in cls._local_sources

    @classmethod
    def local_source_path(cls, source_id: str, surah: int,
                          tefsir_id: str, ayah: int) -> Optional[Path]:
        """Yerel kaynaktaki ayet dosyasinin yolu; kaynak yerel degilse None."""
        entry = cls._local_sources.get(source_id)
        if entry is None:
            return None
        try:
            relative = entry["path_pattern"].format(
                tefsir_dizin=tefsir_id, sure_no=int(surah), ayet_no=int(ayah)
            )
        except (KeyError, ValueError, IndexError):
            return None
        path = (entry["base_path"] / relative)
        # Kalip ya da kunye depo disina cikamaz
        try:
            path.resolve().relative_to(entry["base_path"].resolve())
        except ValueError:
            return None
        return path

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
        """Önbellek dosya yolunu oluştur.

        Yerel kaynakta yol kullanicinin deposuna cozulur; onbellek
        dizinine hic girilmez.
        """
        local = self.local_source_path(source_id, surah, tefsir_id, ayah)
        if local is not None:
            return local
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

        encoding = "utf-8"
        if self.is_local_source(source_id):
            encoding = self._local_sources[source_id]["encoding"]
        try:
            with open(path, "r", encoding=encoding, errors="replace") as f:
                content = f.read()
        except OSError:
            return None

        # Eski onbellekte "tefsir yok" sayfasi icerik olarak kaydedilmis
        # olabilir; okunurken isaretciye cevrilir ki kitaba girmesin
        if self.is_invalid_content(source_id, content):
            self.save_not_found(source_id, surah, tefsir_id, ayah)
            return NOT_FOUND_MARKER

        return self._maybe_resplit(source_id, surah, tefsir_id, ayah, content)

    @staticmethod
    def is_invalid_content(source_id: str, content: Optional[str]) -> bool:
        """Kayit gercek tefsir metni degil, sitenin bos ayet sayfasi mi."""
        if not content or content.strip() == NOT_FOUND_MARKER:
            return False
        for marker in CacheManager.not_found_markers(source_id):
            if marker in content:
                return True
        if source_id == "005":
            return len(content.encode("utf-8")) > SUSPICIOUS_CONTENT_SIZE
        return False

    def purge_invalid(self, source_id: str = "005") -> int:
        """Hatali kayitlari isaretciye cevir; cevrilen dosya sayisini dondur."""
        source_dir = self.cache_dir / "sources" / source_id / "tefsirs"
        if not source_dir.is_dir():
            return 0
        fixed = 0
        for path in source_dir.rglob("*.htm*"):
            try:
                content = path.read_text(encoding="utf-8")
            except (OSError, UnicodeDecodeError):
                continue
            if self.is_invalid_content(source_id, content):
                path.write_text(NOT_FOUND_MARKER, encoding="utf-8")
                fixed += 1
        return fixed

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
        """İçeriği önbelleğe kaydet.

        Yerel kaynaga yazilmaz: dosyalar kullanicinin deposudur ve
        "tefsir yok" isaretcisi de oraya birakilmaz.
        """
        if self.is_local_source(source_id):
            return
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
        if self.is_local_source(source_id):
            return False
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
        if self.is_local_source(source_id):
            return
        source_dir = self.cache_dir / "sources" / source_id
        if source_dir.exists():
            shutil.rmtree(source_dir)
