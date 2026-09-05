"""Uygulama ayarlari dialogu."""

import json
import shutil
from pathlib import Path

from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QHBoxLayout, QLabel,
    QLineEdit, QPushButton, QComboBox, QFileDialog,
    QGroupBox, QMessageBox, QCheckBox
)

from src.i18n import tr
from src.gui import msgbox
from src.gui.cache_move_dialog import CacheMoveDialog
from src.gui.cache_move_progress_dialog import CacheMoveProgressDialog
from src.utils.file_utils import load_settings, save_settings, get_cache_dir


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

        # Guncelleme denetimi
        self.update_check = QCheckBox(tr.SETTINGS_CHECK_UPDATES)
        self.update_check.setChecked(
            bool(self._settings.get("check_updates", True))
        )
        layout.addWidget(self.update_check)

        # Onbellek dizini
        cache_group = QGroupBox(tr.SETTINGS_CACHE_GROUP)
        cache_layout = QVBoxLayout()

        cache_path_layout = QHBoxLayout()
        cache_path_layout.addWidget(QLabel(tr.SETTINGS_CACHE_DIR))
        # Ayarda yol yazmiyorsa kullanicinin karsisina bos bir kutu
        # cikmasin: uygulamanin gercekte kullandigi varsayilan gosterilir.
        self.cache_edit = QLineEdit(
            self._settings.get("cache_dir") or str(get_cache_dir())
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
        """Onbellegi sil (onay ile)."""
        if msgbox.question(
            self, tr.SETTINGS_DELETE_CACHE, tr.CACHE_DELETE_CONFIRM
        ):
            from src.core.cache import CacheManager
            cache = CacheManager(Path(self.cache_edit.text()))
            cache.clear_cache()

    def _download_all(self):
        """Topluca tefsir indirme secim penceresi ac."""
        from src.gui.bulk_download_dialog import BulkDownloadDialog
        from src.gui.download_dialog import DownloadDialog
        from src.core.cache import CacheManager
        from src.core.downloader import DownloadManager

        # Tefsir config'i yukle
        config_path = Path(__file__).parent.parent.parent / "config"
        tefsirs_path = config_path / "tefsirler.json"
        surahs_path = config_path / "sureler.json"
        sources_path = config_path / "kaynaklar.json"

        with open(tefsirs_path, encoding="utf-8") as f:
            tefsirs_config = json.load(f)
        with open(surahs_path, encoding="utf-8") as f:
            surahs_config = json.load(f)
        with open(sources_path, encoding="utf-8") as f:
            sources_config = json.load(f)

        # Tefsir secim dialogu (sabitliler ustte, kaynak gruplari altta)
        bulk_dialog = BulkDownloadDialog(tefsirs_config, sources_config, self)
        if bulk_dialog.exec() != BulkDownloadDialog.DialogCode.Accepted:
            return

        selected_ids = bulk_dialog.get_selected_ids()
        if not selected_ids:
            msgbox.information(
                self, tr.BULK_DOWNLOAD_TITLE,
                tr.BULK_DOWNLOAD_NO_SELECTION
            )
            return

        # Tum ayetler listesini olustur (114 sure)
        all_ayahs = []
        for surah in surahs_config:
            for ayah_no in range(1, surah["ayah_count"] + 1):
                all_ayahs.append({
                    "surah": surah["no"],
                    "ayah": ayah_no
                })

        # Indirme listesini hazirla
        cache = CacheManager(Path(self.cache_edit.text()))
        dl_manager = DownloadManager(cache, sources_config)
        items = dl_manager.prepare_download_list(
            all_ayahs, selected_ids, tefsirs_config
        )

        if items:
            dl_dialog = DownloadDialog(dl_manager, items, self)
            dl_dialog.exec()

    def _save_and_close(self):
        """Ayarlari kaydet ve kapat."""
        old_cache_dir = self._settings.get("cache_dir") or str(get_cache_dir())
        # Kutu bos birakilirsa yol olarak "" kaydedilip onbellek
        # calisma dizinine dusmesin; varsayilana geri donulur.
        new_cache_dir = self.cache_edit.text().strip() or str(get_cache_dir())

        # Onbellek dizini degistiyse kullaniciya sor
        if old_cache_dir and new_cache_dir and old_cache_dir != new_cache_dir:
            old_sources = Path(old_cache_dir) / "sources"
            if old_sources.exists():
                # Tasima sirasinda arka plan indirmesi eski dizine
                # yazmaya devam ederse yaris durumu olusur; once durdur
                # Durdurulamazsa tasima ya da silme yapilmaz; calisan
                # worker eski dizini yeniden olusturup oraya yazmayi
                # surdurur, tasinan dosyalarla yaris olusur
                main_win = self.parent()
                if main_win is not None and hasattr(
                    main_win, "_bg_download_manager"
                ):
                    if not main_win._bg_download_manager.cancel_and_wait():
                        msgbox.warning(
                            self, tr.CACHE_CHECK_TITLE, tr.CACHE_BUSY_ERROR
                        )
                        return

                # Kullaniciya ne yapmak istedigini sor
                move_dialog = CacheMoveDialog(self)
                if move_dialog.exec() == QDialog.DialogCode.Accepted:
                    option = move_dialog.get_selected_option()

                    if option == CacheMoveDialog.MOVE:
                        # Tasi
                        new_path = Path(new_cache_dir)
                        new_sources = new_path / "sources"

                        progress_dialog = CacheMoveProgressDialog(
                            old_sources, new_sources, self
                        )
                        progress_dialog.start_move()
                        progress_dialog.exec()

                        success, error_msg = progress_dialog.get_result()
                        if success:
                            msgbox.information(
                                self, tr.CACHE_CHECK_TITLE,
                                tr.CACHE_MOVE_SUCCESS
                            )
                        else:
                            msgbox.warning(
                                self, tr.CACHE_CHECK_TITLE,
                                tr.CACHE_MOVE_ERROR.format(error_msg)
                            )
                            return  # Hata olduysa dialog'u kapatma

                    elif option == CacheMoveDialog.DELETE:
                        # Eski cache'i sil
                        try:
                            shutil.rmtree(old_sources)
                            msgbox.information(
                                self, tr.CACHE_CHECK_TITLE,
                                tr.CACHE_DELETE_SUCCESS
                            )
                        except Exception as e:
                            msgbox.warning(
                                self, tr.CACHE_CHECK_TITLE,
                                tr.CACHE_MOVE_ERROR.format(str(e))
                            )
                            return

                    # option == CacheMoveDialog.KEEP durumunda hiçbir şey yapma
                else:
                    # Kullanıcı iptal etti, dialog'u kapatma
                    return

        self._settings["theme"] = self.theme_combo.currentData()
        self._settings["check_updates"] = self.update_check.isChecked()
        self._settings["cache_dir"] = new_cache_dir
        self._settings["default_project_dir"] = (
            self.project_dir_edit.text()
        )
        save_settings(self._settings)
        self.accept()

    def get_settings(self) -> dict:
        return self._settings
