"""Export dialogu."""

from pathlib import Path

from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QHBoxLayout, QLabel,
    QComboBox, QPushButton, QFileDialog, QMessageBox
)

from src.i18n import tr
from src.utils.file_utils import open_file_manager


class ExportDialog(QDialog):
    """Disa aktarma format secim dialogu."""

    def __init__(self, project, export_manager, parent=None):
        super().__init__(parent)
        self.setWindowTitle(tr.EXPORT_TITLE)
        self.setMinimumWidth(400)

        self._project = project
        self._export_manager = export_manager

        layout = QVBoxLayout(self)

        # Format secimi
        format_layout = QHBoxLayout()
        format_layout.addWidget(QLabel(tr.EXPORT_FORMAT))
        self.format_combo = QComboBox()
        self.format_combo.addItem("EPUB", "epub")
        self.format_combo.addItem("PDF", "pdf")
        self.format_combo.addItem("HTML", "html")

        # Son kullanilan format
        last_format = self._project.data.get(
            "export_settings", {}
        ).get("last_format", "epub")
        for i in range(self.format_combo.count()):
            if self.format_combo.itemData(i) == last_format:
                self.format_combo.setCurrentIndex(i)
                break

        format_layout.addWidget(self.format_combo)
        layout.addLayout(format_layout)

        layout.addStretch()

        # Butonlar
        btn_layout = QHBoxLayout()
        btn_layout.addStretch()
        export_btn = QPushButton(tr.EXPORT_TITLE)
        export_btn.clicked.connect(self._do_export)
        cancel_btn = QPushButton(tr.BTN_CANCEL)
        cancel_btn.clicked.connect(self.reject)
        btn_layout.addWidget(export_btn)
        btn_layout.addWidget(cancel_btn)
        layout.addLayout(btn_layout)

    def _do_export(self):
        """Disa aktarma islemini baslat."""
        format_name = self.format_combo.currentData()
        exporter = self._export_manager.get_exporter(format_name)

        if not exporter:
            QMessageBox.warning(
                self, tr.EXPORT_TITLE,
                tr.EXPORT_ERROR.format("Format bulunamadi")
            )
            return

        project_dir = self._project.project_dir
        output_path = (
            project_dir / "exports"
            / f"{self._project.name}{exporter.file_extension}"
        )

        # Kapak yolu
        cover_path = None
        cover_settings = self._project.data.get("cover_settings", {})
        if cover_settings.get("type") == "auto":
            auto_cover = project_dir / "auto_cover.png"
            if auto_cover.exists():
                cover_path = auto_cover
        elif cover_settings.get("type") == "custom":
            custom_path = cover_settings.get("custom_path")
            if custom_path and Path(custom_path).exists():
                cover_path = Path(custom_path)

        try:
            # Icerik listesini olustur
            content_list = self._export_manager.build_ordered_content(
                self._export_manager.cache,  # tefsirs_config
                []  # surahs_config
            )

            success = exporter.export(
                self._project, output_path,
                content_list=content_list,
                cover_path=cover_path
            )

            if success:
                # Son formati kaydet
                self._project.data.setdefault(
                    "export_settings", {}
                )["last_format"] = format_name
                self._project.save()

                # Dosya gezginini ac
                open_file_manager(output_path)
                self.accept()
            else:
                QMessageBox.warning(
                    self, tr.EXPORT_TITLE,
                    tr.EXPORT_ERROR.format("Bilinmeyen hata")
                )

        except Exception as e:
            QMessageBox.warning(
                self, tr.EXPORT_TITLE,
                tr.EXPORT_ERROR.format(str(e))
            )
