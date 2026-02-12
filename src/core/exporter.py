"""Export yoneticisi."""

import json
from pathlib import Path
from typing import Optional

from src.core.cache import CacheManager
from src.core.project import Project


class ExportManager:
    """Export islemlerini yoneten sinif."""

    def __init__(self, project: Project, cache: CacheManager):
        self.project = project
        self.cache = cache
        self._exporters = {}

    def register_exporter(self, exporter):
        """Yeni exporter kaydet."""
        self._exporters[exporter.format_name] = exporter

    def get_exporter(self, format_name: str):
        """Format adina gore exporter getir."""
        return self._exporters.get(format_name)

    def get_available_formats(self) -> list:
        """Mevcut export formatlarini listele."""
        return list(self._exporters.keys())

    def export(self, format_name: str, output_path: Path,
               **options) -> bool:
        """Projeyi belirtilen formatta disa aktar."""
        exporter = self.get_exporter(format_name)
        if not exporter:
            raise ValueError(f"Bilinmeyen format: {format_name}")

        return exporter.export(self.project, output_path, **options)

    def get_content_for_ayah(self, source_id: str, tefsir_id: str,
                             surah: int, ayah: int) -> Optional[str]:
        """Belirli bir ayet icin tefsir icerigini getir."""
        return self.cache.get_cached_content(
            source_id, surah, tefsir_id, ayah
        )

    def build_ordered_content(self, tefsirs_config: dict,
                              surahs_config: list) -> list:
        """Gruplama moduna gore siralanmis icerik listesi olustur.

        Returns: [
            {
                "surah": int, "ayah": int, "tafsir_id": str,
                "tafsir_name": str, "content": str
            }, ...
        ]
        """
        if not self.project.is_open:
            return []

        data = self.project.data
        grouping = data.get("grouping_mode", "tafsir_based")
        ayahs = data.get("ayahs", [])
        tafsir_order = data.get("tafsir_order", [])
        ignores = data.get("ignores", {})

        surah_names = {}
        for s in surahs_config:
            surah_names[s["no"]] = s["name"]

        result = []

        if grouping == "tafsir_based":
            for tafsir_id in tafsir_order:
                tafsir_info = tefsirs_config.get(tafsir_id, {})
                source_id = tafsir_info.get("source_id", "")
                source_tefsir_id = tafsir_info.get("source_tefsir_id", "")

                for ayah_entry in ayahs:
                    surah = ayah_entry["surah"]
                    ayah = ayah_entry["ayah"]

                    if self.project.is_ignored(tafsir_id, surah, ayah):
                        continue

                    content = self.get_content_for_ayah(
                        source_id, source_tefsir_id, surah, ayah
                    )

                    result.append({
                        "surah": surah,
                        "surah_name": surah_names.get(surah, ""),
                        "ayah": ayah,
                        "tafsir_id": tafsir_id,
                        "tafsir_name": tafsir_info.get("name", ""),
                        "content": content or ""
                    })
        else:  # ayah_based
            for ayah_entry in ayahs:
                surah = ayah_entry["surah"]
                ayah = ayah_entry["ayah"]

                for tafsir_id in tafsir_order:
                    if self.project.is_ignored(tafsir_id, surah, ayah):
                        continue

                    tafsir_info = tefsirs_config.get(tafsir_id, {})
                    source_id = tafsir_info.get("source_id", "")
                    source_tefsir_id = tafsir_info.get(
                        "source_tefsir_id", ""
                    )

                    content = self.get_content_for_ayah(
                        source_id, source_tefsir_id, surah, ayah
                    )

                    result.append({
                        "surah": surah,
                        "surah_name": surah_names.get(surah, ""),
                        "ayah": ayah,
                        "tafsir_id": tafsir_id,
                        "tafsir_name": tafsir_info.get("name", ""),
                        "content": content or ""
                    })

        return result
