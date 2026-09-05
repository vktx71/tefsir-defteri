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

    @staticmethod
    def ayah_label(item: dict) -> str:
        """Bolum basligindaki ayet kismi: "Ayet 5" ya da "Ayet 38-40"."""
        start = item["ayah"]
        end = item.get("ayah_end", start)
        if end != start:
            return f"Ayet {start}-{end}"
        return f"Ayet {start}"

    @staticmethod
    def resolve_option(options: dict, key: str, project_value,
                       default=None):
        """Cagri secenegine proje ayarindan yuksek oncelik ver.

        CLI ya da dialog acikca bir secenek gonderdiyse (`--no-toc`
        gibi) proje ayari onu ezmemelidir.
        """
        value = options.get(key)
        if value is None:
            return project_value if project_value is not None else default
        return value
