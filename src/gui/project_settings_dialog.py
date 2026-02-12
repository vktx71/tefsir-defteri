"""Proje ayarlari dialogu (Dosya > Proje Ayarlari)."""

from PyQt6.QtCore import Qt
from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QHBoxLayout, QTabWidget,
    QWidget, QLabel, QLineEdit, QTextEdit,
    QRadioButton, QGroupBox, QButtonGroup,
    QPushButton, QCheckBox, QSpinBox
)

from src.i18n import tr


class ProjectSettingsDialog(QDialog):
    """Proje ayarlari dialogu - sekmeli."""

    def __init__(self, project_data: dict, parent=None):
        super().__init__(parent)
        self.setWindowTitle(tr.PROJECT_SETTINGS_TITLE)
        self.setMinimumSize(600, 500)

        self._data = dict(project_data)

        layout = QVBoxLayout(self)

        # Sekmeler
        tabs = QTabWidget()

        # Genel sekmesi
        tabs.addTab(self._create_general_tab(), tr.PROJECT_SETTINGS_GENERAL)
        tabs.addTab(self._create_pdf_tab(), tr.PROJECT_SETTINGS_PDF)
        tabs.addTab(self._create_epub_tab(), tr.PROJECT_SETTINGS_EPUB)
        tabs.addTab(self._create_html_tab(), tr.PROJECT_SETTINGS_HTML)

        layout.addWidget(tabs)

        # Butonlar
        btn_layout = QHBoxLayout()
        btn_layout.addStretch()
        ok_btn = QPushButton(tr.BTN_OK)
        ok_btn.clicked.connect(self._save_and_close)
        cancel_btn = QPushButton(tr.BTN_CANCEL)
        cancel_btn.clicked.connect(self.reject)
        btn_layout.addWidget(ok_btn)
        btn_layout.addWidget(cancel_btn)
        layout.addLayout(btn_layout)

    def _create_general_tab(self) -> QWidget:
        """Genel sekmesi."""
        widget = QWidget()
        layout = QVBoxLayout(widget)

        # Proje adi
        layout.addWidget(QLabel(tr.WIZARD_PROJECT_NAME))
        self.name_edit = QLineEdit(self._data.get("name", ""))
        layout.addWidget(self.name_edit)

        # Aciklama
        layout.addWidget(QLabel(tr.WIZARD_PROJECT_DESC))
        self.desc_edit = QTextEdit()
        self.desc_edit.setPlainText(self._data.get("description", ""))
        self.desc_edit.setMaximumHeight(80)
        layout.addWidget(self.desc_edit)

        # Gruplama modu
        grouping_group = QGroupBox(tr.WIZARD_GROUPING_MODE)
        grouping_layout = QVBoxLayout()

        self._grouping_buttons = QButtonGroup(self)
        self.radio_tafsir = QRadioButton(tr.WIZARD_GROUPING_TAFSIR)
        self.radio_ayah = QRadioButton(tr.WIZARD_GROUPING_AYAH)
        self._grouping_buttons.addButton(self.radio_tafsir)
        self._grouping_buttons.addButton(self.radio_ayah)

        if self._data.get("grouping_mode") == "ayah_based":
            self.radio_ayah.setChecked(True)
        else:
            self.radio_tafsir.setChecked(True)

        grouping_layout.addWidget(self.radio_tafsir)
        grouping_layout.addWidget(self.radio_ayah)
        grouping_group.setLayout(grouping_layout)
        layout.addWidget(grouping_group)

        # Kapak
        cover_group = QGroupBox(tr.WIZARD_COVER_SETTING)
        cover_layout = QVBoxLayout()

        self._cover_buttons = QButtonGroup(self)
        self.radio_auto = QRadioButton(tr.WIZARD_COVER_AUTO)
        self.radio_custom = QRadioButton(tr.WIZARD_COVER_CUSTOM)
        self._cover_buttons.addButton(self.radio_auto)
        self._cover_buttons.addButton(self.radio_custom)

        cover_settings = self._data.get("cover_settings", {})
        if cover_settings.get("type") == "custom":
            self.radio_custom.setChecked(True)
        else:
            self.radio_auto.setChecked(True)

        cover_layout.addWidget(self.radio_auto)
        cover_layout.addWidget(self.radio_custom)
        cover_group.setLayout(cover_layout)
        layout.addWidget(cover_group)

        layout.addStretch()
        return widget

    def _create_pdf_tab(self) -> QWidget:
        """PDF sekmesi."""
        widget = QWidget()
        layout = QVBoxLayout(widget)

        pdf = self._data.get("export_settings", {}).get("pdf", {})

        self.pdf_cover = QCheckBox(tr.EXPORT_INCLUDE_COVER)
        self.pdf_cover.setChecked(pdf.get("include_cover", True))
        layout.addWidget(self.pdf_cover)

        self.pdf_toc = QCheckBox(tr.EXPORT_INCLUDE_TOC)
        self.pdf_toc.setChecked(pdf.get("include_toc", True))
        layout.addWidget(self.pdf_toc)

        font_layout = QHBoxLayout()
        font_layout.addWidget(QLabel(tr.EXPORT_FONT_SIZE))
        self.pdf_font_size = QSpinBox()
        self.pdf_font_size.setRange(8, 24)
        self.pdf_font_size.setValue(pdf.get("font_size", 12))
        font_layout.addWidget(self.pdf_font_size)
        font_layout.addStretch()
        layout.addLayout(font_layout)

        layout.addStretch()
        return widget

    def _create_epub_tab(self) -> QWidget:
        """EPUB sekmesi."""
        widget = QWidget()
        layout = QVBoxLayout(widget)

        epub = self._data.get("export_settings", {}).get("epub", {})

        self.epub_cover = QCheckBox(tr.EXPORT_INCLUDE_COVER)
        self.epub_cover.setChecked(epub.get("include_cover", True))
        layout.addWidget(self.epub_cover)

        layout.addStretch()
        return widget

    def _create_html_tab(self) -> QWidget:
        """HTML sekmesi."""
        widget = QWidget()
        layout = QVBoxLayout(widget)

        html = self._data.get("export_settings", {}).get("html", {})

        self.html_toc = QCheckBox(tr.EXPORT_INCLUDE_TOC)
        self.html_toc.setChecked(html.get("include_toc", True))
        layout.addWidget(self.html_toc)

        layout.addStretch()
        return widget

    def _save_and_close(self):
        """Ayarlari uygula."""
        self._data["name"] = self.name_edit.text()
        self._data["description"] = self.desc_edit.toPlainText()
        self._data["grouping_mode"] = (
            "tafsir_based"
            if self.radio_tafsir.isChecked()
            else "ayah_based"
        )
        self._data["cover_settings"]["type"] = (
            "auto" if self.radio_auto.isChecked() else "custom"
        )

        export = self._data.setdefault("export_settings", {})
        export["pdf"] = {
            "include_cover": self.pdf_cover.isChecked(),
            "include_toc": self.pdf_toc.isChecked(),
            "font_size": self.pdf_font_size.value()
        }
        export["epub"] = {
            "include_cover": self.epub_cover.isChecked()
        }
        export["html"] = {
            "include_toc": self.html_toc.isChecked()
        }

        self.accept()

    def get_data(self) -> dict:
        return self._data
