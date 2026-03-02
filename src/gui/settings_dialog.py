"""Uygulama ayarlari dialogu."""

from pathlib import Path

from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QHBoxLayout, QLabel,
    QLineEdit, QPushButton, QComboBox, QFileDialog,
    QGroupBox, QMessageBox, QSpinBox
)

from src.i18n import tr
from src.utils.file_utils import load_settings, save_settings


class SettingsDialog(QDialog):
    """Uygulama ayarlari dialogu."""

    def __init__(self, parent=None):
        super().__init__(parent)
        self.setWindowTitle(tr.SETTINGS_TITLE)
        self.setMinimumWidth(500)

        self._settings = load_settings()

        layout = QVBoxLayout(self)

        # Tema
        theme_layout = QHBoxLayout()
        theme_layout.addWidget(QLabel(tr.SETTINGS_THEME))
        self.theme_combo = QComboBox()
        self.theme_combo.addItem(tr.SETTINGS_THEME_DARK, "dark")
        self.theme_combo.addItem(tr.SETTINGS_THEME_LIGHT, "light")
        current_theme = self._settings.get("theme", "dark")
        idx = 0 if current_theme == "dark" else 1
        self.theme_combo.setCurrentIndex(idx)
        theme_layout.addWidget(self.theme_combo)
        layout.addLayout(theme_layout)

        # Panel Ayarlari
        panel_group = QGroupBox(tr.SETTINGS_PANEL_GROUP)
        panel_layout = QVBoxLayout()

        # Panel sayisi
        panel_count_layout = QHBoxLayout()
        panel_count_layout.addWidget(QLabel(tr.SETTINGS_PANEL_COUNT))
        self.panel_count_spin = QSpinBox()
        self.panel_count_spin.setMinimum(1)
        self.panel_count_spin.setMaximum(3)
        self.panel_count_spin.setValue(
            self._settings.get("panel_count", 1)
        )
        panel_count_layout.addWidget(self.panel_count_spin)
        panel_count_layout.addStretch()
        panel_layout.addLayout(panel_count_layout)

        # Bolme yonu
        panel_orient_layout = QHBoxLayout()
        panel_orient_layout.addWidget(QLabel(tr.SETTINGS_PANEL_ORIENTATION))
        self.panel_orient_combo = QComboBox()
        self.panel_orient_combo.addItem(
            tr.MENU_ORIENTATION_HORIZONTAL, "horizontal"
        )
        self.panel_orient_combo.addItem(
            tr.MENU_ORIENTATION_VERTICAL, "vertical"
        )
        current_orient = self._settings.get("panel_orientation", "horizontal")
        orient_idx = 0 if current_orient == "horizontal" else 1
        self.panel_orient_combo.setCurrentIndex(orient_idx)
        panel_orient_layout.addWidget(self.panel_orient_combo)
        panel_orient_layout.addStretch()
        panel_layout.addLayout(panel_orient_layout)

        panel_group.setLayout(panel_layout)
        layout.addWidget(panel_group)

        # Onbellek dizini
        cache_group = QGroupBox(tr.SETTINGS_CACHE_GROUP)
        cache_layout = QVBoxLayout()

        cache_path_layout = QHBoxLayout()
        cache_path_layout.addWidget(QLabel(tr.SETTINGS_CACHE_DIR))
        self.cache_edit = QLineEdit(
            self._settings.get("cache_dir", "")
        )
        cache_path_layout.addWidget(self.cache_edit)
        cache_browse = QPushButton(tr.BTN_BROWSE)
        cache_browse.clicked.connect(self._browse_cache)
        cache_path_layout.addWidget(cache_browse)
        cache_layout.addLayout(cache_path_layout)

        cache_btn_layout = QHBoxLayout()
        delete_cache_btn = QPushButton(tr.SETTINGS_DELETE_CACHE)
        delete_cache_btn.clicked.connect(self._delete_cache)
        cache_btn_layout.addWidget(delete_cache_btn)

        download_all_btn = QPushButton(tr.SETTINGS_DOWNLOAD_ALL)
        download_all_btn.clicked.connect(self._download_all)
        cache_btn_layout.addWidget(download_all_btn)
        cache_btn_layout.addStretch()
        cache_layout.addLayout(cache_btn_layout)

        cache_group.setLayout(cache_layout)
        layout.addWidget(cache_group)

        # Varsayilan proje dizini
        project_layout = QHBoxLayout()
        project_layout.addWidget(QLabel(tr.SETTINGS_PROJECT_DIR))
        self.project_dir_edit = QLineEdit(
            self._settings.get("default_project_dir", "")
        )
        project_layout.addWidget(self.project_dir_edit)
        project_browse = QPushButton(tr.BTN_BROWSE)
        project_browse.clicked.connect(self._browse_project_dir)
        project_layout.addWidget(project_browse)
        layout.addLayout(project_layout)

        layout.addStretch()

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

    def _browse_cache(self):
        path = QFileDialog.getExistingDirectory(
            self, tr.SETTINGS_CACHE_DIR, self.cache_edit.text()
        )
        if path:
            self.cache_edit.setText(path)

    def _browse_project_dir(self):
        path = QFileDialog.getExistingDirectory(
            self, tr.SETTINGS_PROJECT_DIR,
            self.project_dir_edit.text()
        )
        if path:
            self.project_dir_edit.setText(path)

    def _delete_cache(self):
        """Onbellegi sil."""
        from src.core.cache import CacheManager
        cache = CacheManager(Path(self.cache_edit.text()))
        cache.clear_cache()

    def _download_all(self):
        """Tum tefsirleri indir."""
        # Bu islem main_window tarafindan ele alinacak
        pass

    def _save_and_close(self):
        """Ayarlari kaydet ve kapat."""
        self._settings["theme"] = self.theme_combo.currentData()
        self._settings["cache_dir"] = self.cache_edit.text()
        self._settings["default_project_dir"] = (
            self.project_dir_edit.text()
        )
        self._settings["panel_count"] = self.panel_count_spin.value()
        self._settings["panel_orientation"] = (
            self.panel_orient_combo.currentData()
        )
        save_settings(self._settings)
        self.accept()

    def get_settings(self) -> dict:
        return self._settings
