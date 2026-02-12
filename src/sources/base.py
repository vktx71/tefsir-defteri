"""Tefsir kaynagi abstract base class."""

from abc import ABC, abstractmethod
from dataclasses import dataclass, field
from typing import Optional, List, Dict


@dataclass
class TafsirContent:
    """Tek bir ayet tefsir icerigi."""
    surah: int
    ayah: int
    tafsir_id: str
    html_content: str
    exists: bool = True
    error: Optional[str] = None


class BaseSource(ABC):
    """Tum tefsir kaynaklari icin abstract base class."""

    @property
    @abstractmethod
    def source_id(self) -> str:
        """Kaynak kimlik numarasi."""
        pass

    @property
    @abstractmethod
    def name(self) -> str:
        """Kaynak adi."""
        pass

    @property
    @abstractmethod
    def language(self) -> str:
        """Kaynak dili."""
        pass

    @abstractmethod
    def get_available_tafsirs(self) -> List[Dict]:
        """Mevcut tefsirleri listele."""
        pass

    @abstractmethod
    def download_ayah(self, surah: int, ayah: int,
                      tafsir_id: str) -> TafsirContent:
        """Bir ayetin tefsirini indir."""
        pass

    @abstractmethod
    def check_ayah_exists(self, surah: int, ayah: int,
                          tafsir_id: str) -> bool:
        """Bir ayet tefsirinin mevcut olup olmadigini kontrol et."""
        pass
