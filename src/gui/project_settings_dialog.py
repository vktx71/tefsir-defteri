"""Proje ayarlari dialogu (Dosya > Proje Ayarlari)."""

import tempfile
from pathlib import Path

from PyQt6.QtCore import Qt, QTimer
from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QHBoxLayout, QTabWidget,
    QWidget, QLabel, QLineEdit, QTextEdit,
    QRadioButton, QGroupBox, QButtonGroup,
    QPushButton, QCheckBox, QSpinBox
)
from PyQt6.QtGui import QPixmap

from src.i18n import tr
from src.gui.a11y import buddy_label, accessible_text
from src.utils.file_utils import get_resource_path
from src.utils.cover_generator import generate_cover



def _cap_description(edit):
    """Açıklama kutusunu kayıt sınırında tut; sınır ilk kayıttan önce
    uygulanır, yeniden açılışta metin kısalmaz."""
    from src.core.project import MAX_DESCRIPTION_LENGTH
    text = edit.toPlainText()
    if len(text) <= MAX_DESCRIPTION_LENGTH:
        return
    edit.blockSignals(True)
    edit.setPlainText(text[:MAX_DESCRIPTION_LENGTH])
    cursor = edit.textCursor()
    cursor.movePosition(cursor.MoveOperation.End)
    edit.setTextCursor(cursor)
    edit.blockSignals(False)

class ProjectSettingsDialog(QDialog):
    """Proje ayarlari dialogu - sekmeli."""

    def __init__(self, project_data: dict, project_dir: Path = None,
                 parent=None):
        super().__init__(parent)
        self.setWindowTitle(tr.PROJECT_SETTINGS_TITLE)
        self.setMinimumSize(700, 550)

        self._data = dict(project_data)
        self._project_dir = project_dir
        self._cover_changed = False

        # Kapak onizleme zamanlayicisi
        # Ebeveyn: pencere kapanınca zamanlayıcı da silinir, kapanmış
        # widget üzerinde önizleme üretilmez
        self._cover_timer = QTimer(self)
        self._cover_timer.setSingleShot(True)
        self._cover_timer.setInterval(3000)
        self._cover_timer.timeout.connect(self._generate_cover_preview)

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
        """Genel sekmesi - sihirbazin ilk adimi gibi."""
        widget = QWidget()
        layout = QHBoxLayout(widget)

        # Sol: Form alanlari
        form_widget = QWidget()
        form_layout = QVBoxLayout(form_widget)

        # Proje adi
        self.name_edit = QLineEdit(self._data.get("name", ""))
        form_layout.addWidget(buddy_label(tr.WIZARD_PROJECT_NAME, self.name_edit))
        self.name_edit.textChanged.connect(self._on_text_changed)
        form_layout.addWidget(self.name_edit)

        # Aciklama
        self.desc_edit = QTextEdit()
        form_layout.addWidget(buddy_label(tr.WIZARD_PROJECT_DESC, self.desc_edit))
        self.desc_edit.setPlainText(self._data.get("description", ""))
        self.desc_edit.setMaximumHeight(80)
        self.desc_edit.textChanged.connect(
            lambda: _cap_description(self.desc_edit)
        )
        self.desc_edit.textChanged.connect(self._on_text_changed)
        form_layout.addWidget(self.desc_edit)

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
        form_layout.addWidget(grouping_group)

        # Kapak
        cover_group = QGroupBox(tr.WIZARD_COVER_SETTING)
        cover_layout = QVBoxLayout()

        self._cover_buttons = QButtonGroup(self)
        self.radio_auto = QRadioButton(tr.WIZARD_COVER_AUTO)
        self.radio_custom = QRadioButton(tr.WIZARD_COVER_CUSTOM)
        self.radio_none = QRadioButton(tr.WIZARD_COVER_NONE)
        self._cover_buttons.addButton(self.radio_auto)
        self._cover_buttons.addButton(self.radio_custom)
        self._cover_buttons.addButton(self.radio_none)

        cover_settings = self._data.get("cover_settings") or {}
        cover_type = cover_settings.get("type")
        if cover_type == "custom":
            self.radio_custom.setChecked(True)
        elif cover_type == "none":
            self.radio_none.setChecked(True)
        else:
            self.radio_auto.setChecked(True)

        cover_layout.addWidget(self.radio_auto)
        cover_layout.addWidget(self.radio_custom)
        cover_layout.addWidget(self.radio_none)
        cover_group.setLayout(cover_layout)
        form_layout.addWidget(cover_group)

        form_layout.addStretch()
        layout.addWidget(form_widget, 2)

        # Sag: Kapak onizleme
        preview_widget = QWidget()
        preview_layout = QVBoxLayout(preview_widget)
        preview_layout.addWidget(QLabel(tr.COVER_PREVIEW))
        self.cover_label = QLabel()
        self.cover_label.setAlignment(Qt.AlignmentFlag.AlignCenter)
        self.cover_label.setScaledContents(True)
        preview_w = 220
        preview_h = int(preview_w / 0.671)
        self.cover_label.setFixedSize(preview_w, preview_h)
        self.cover_label.setAccessibleName(accessible_text(tr.COVER_PREVIEW))
        preview_layout.addWidget(self.cover_label)
        preview_layout.addStretch()
        layout.addWidget(preview_widget, 1)

        # Mevcut kapagi goster
        self._show_current_cover()
        self._cover_buttons.buttonToggled.connect(self._on_cover_type_toggled)

        return widget

    def _on_cover_type_toggled(self, button, checked):
        """Kapak turu degisince onizlemeyi guncelle."""
        if checked:
            self._cover_timer.stop()
            self._show_current_cover()

    def _show_current_cover(self):
        """Mevcut kapak resmini goster."""
        if self.radio_none.isChecked():
            self.cover_label.clear()
            self.cover_label.setText(tr.COVER_PREVIEW_NONE)
            return
        if self._project_dir:
            auto_cover = self._project_dir / "auto_cover.png"
            if auto_cover.exists():
                pixmap = QPixmap(str(auto_cover))
                self.cover_label.setPixmap(pixmap)
                return

        # Kapak yoksa bos sablonu goster
        template_path = get_resource_path("resources/cover.png")
        if template_path.exists():
            pixmap = QPixmap(str(template_path))
            self.cover_label.setPixmap(pixmap)

    def _on_text_changed(self):
        """Metin degistiginde kapak onizleme zamanlayicisini baslat."""
        if self.radio_auto.isChecked():
            self._cover_timer.start()

    def _generate_cover_preview(self):
        """Kapak onizlemesi olustur."""
        name = self.name_edit.text().strip()
        if not name:
            self._show_current_cover()
            return

        description = self.desc_edit.toPlainText().strip()
        template_path = get_resource_path("resources/cover.png")

        temp_dir = Path(tempfile.gettempdir()) / "tefsir-defteri-preview"
        temp_dir.mkdir(parents=True, exist_ok=True)
        preview_path = temp_dir / "settings_preview.png"

        try:
            generate_cover(
                template_path, preview_path,
                name, description, self._project_dir
            )
            if preview_path.exists():
                pixmap = QPixmap(str(preview_path))
                self.cover_label.setPixmap(pixmap)
                self._cover_changed = True
        except Exception:
            pass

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
        self.pdf_font_size = QSpinBox()
        font_layout.addWidget(buddy_label(tr.EXPORT_FONT_SIZE, self.pdf_font_size))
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

        self.html_embed_font = QCheckBox(tr.EXPORT_EMBED_FONT)
        self.html_embed_font.setChecked(html.get("embed_font", True))
        self.html_embed_font.setAccessibleName(tr.EXPORT_EMBED_FONT)
        self.html_embed_font.setAccessibleDescription(tr.EXPORT_EMBED_FONT_TIP)
        self.html_embed_font.setToolTip(tr.EXPORT_EMBED_FONT_TIP)
        layout.addWidget(self.html_embed_font)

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
        if self.radio_none.isChecked():
            cover_type = "none"
        elif self.radio_custom.isChecked():
            cover_type = "custom"
        else:
            cover_type = "auto"
        cover = dict(self._data.get("cover_settings") or {})
        cover["type"] = cover_type
        self._data["cover_settings"] = cover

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
            "include_toc": self.html_toc.isChecked(),
            "embed_font": self.html_embed_font.isChecked()
        }

        self.accept()

    @property
    def cover_changed(self) -> bool:
        return self._cover_changed

    def get_data(self) -> dict:
        return self._data
