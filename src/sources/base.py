"""Tefsir kaynağı abstract base class.

Not: Uygulamadaki tek indirme uygulaması `src.core.downloader`dır ve
tüm istekleri `src.core.net_guard.safe_get()` üzerinden geçirir. Bu
arayüzü uygulayan yeni bir kaynak yazılırsa istekler doğrudan
`requests` ile değil, aynı merkezi güvenli istemciyle yapılmalıdır;
aksi halde alan adı, yönlendirme ve yanıt boyutu korumaları atlanır.
"""

from abc import ABC, abstractmethod
from dataclasses import dataclass, field
from typing import Optional, List, Dict


@dataclass
class TafsirContent:
    """Tek bir ayet tefsir içeriği."""
    surah: int
    ayah: int
    tafsir_id: str
    html_content: str
    exists: bool = True
    error: Optional[str] = None


class BaseSource(ABC):
    """Tüm tefsir kaynakları için abstract base class."""

    @property
    @abstractmethod
    def source_id(self) -> str:
        """Kaynak kimlik numarası."""
        pass

    @property
    @abstractmethod
    def name(self) -> str:
        """Kaynak adı."""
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
        """Bir ayet tefsirinin mevcut olup olmadığını kontrol et."""
        pass
