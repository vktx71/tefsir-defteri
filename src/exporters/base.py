"""Export abstract base class."""

from abc import ABC, abstractmethod
from pathlib import Path


class BaseExporter(ABC):
    """Tum export formatlari icin abstract base class."""

    @property
    @abstractmethod
    def format_name(self) -> str:
        """Format adi (epub, pdf, html)."""
        pass

    @property
    @abstractmethod
    def file_extension(self) -> str:
        """Dosya uzantisi (.epub, .pdf, .html)."""
        pass

    @abstractmethod
    def export(self, project, output_path: Path, **options) -> bool:
        """Projeyi disa aktar.

        Args:
            project: Project nesnesi
            output_path: Cikti dosya yolu
            **options: Ek secenekler

        Returns:
            Basarili ise True
        """
        pass
