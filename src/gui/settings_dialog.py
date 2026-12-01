"""Uygulama ayarlari dialogu."""

from pathlib import Path

from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QHBoxLayout, QLabel,
    QLineEdit, QPushButton, QComboBox, QFileDialog,
    QGroupBox, QMessageBox, QCheckBox, QListWidget, QListWidgetItem,
    QFormLayout
)

from src.i18n import tr
from src.gui.a11y import buddy_label, accessible_text
from src.gui import msgbox
from src.gui.cache_move_dialog import CacheMoveDialog
from src.gui.cache_move_progress_dialog import CacheMoveProgressDialog
from src.utils.file_utils import (
    load_settings, save_settings, get_cache_dir, get_resource_path
)
from src.core import local_sources


def load_all_sources() -> dict:
    """Paket ve yerel kaynak tanımlarını birlikte döndür."""
    sources, _, _, _ = local_sources.load_all_configs(
        get_resource_path("config")
    )
    return sources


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
        self.theme_combo = QComboBox()
        theme_layout.addWidget(buddy_label(tr.SETTINGS_THEME, self.theme_combo))
        self.theme_combo.addItem(tr.SETTINGS_THEME_DARK, "dark")
        self.theme_combo.addItem(tr.SETTINGS_THEME_LIGHT, "light")
        current_theme = self._settings.get("theme", "dark")
        idx = 0 if current_theme == "dark" else 1
        self.theme_combo.setCurrentIndex(idx)
        theme_layout.addWidget(self.theme_combo)
        layout.addLayout(theme_layout)

        # Varsayilan PDF temasi
        from src.exporters.pdf_exporter import normalize_pdf_theme
        pdf_layout = QHBoxLayout()
        self.pdf_theme_combo = QComboBox()
        pdf_layout.addWidget(
            buddy_label(tr.SETTINGS_PDF_THEME, self.pdf_theme_combo))
        self.pdf_theme_combo.addItem(tr.PDF_THEME_LIGHT, "light")
        self.pdf_theme_combo.addItem(tr.PDF_THEME_DARK, "dark")
        self.pdf_theme_combo.addItem(tr.PDF_THEME_BOTH, "both")
        self.pdf_theme_combo.setCurrentIndex(max(0, self.pdf_theme_combo.findData(
            normalize_pdf_theme(self._settings.get("pdf_theme")))))
        pdf_layout.addWidget(self.pdf_theme_combo)
        layout.addLayout(pdf_layout)

        # Guncelleme denetimi
        self.update_check = QCheckBox(tr.SETTINGS_CHECK_UPDATES)
        from src.utils.windows_package import is_msix_package
        self.update_check.setEnabled(not is_msix_package())
        self.update_check.setChecked(
            bool(self._settings.get("check_updates", True))
        )
        layout.addWidget(self.update_check)

        # Onbellek dizini
        cache_group = QGroupBox(tr.SETTINGS_CACHE_GROUP)
        cache_layout = QVBoxLayout()

        cache_path_layout = QHBoxLayout()
        # Ayarda yol yazmiyorsa kullanicinin karsisina bos bir kutu
        # cikmasin: uygulamanin gercekte kullandigi varsayilan gosterilir.
        self.cache_edit = QLineEdit(
            self._settings.get("cache_dir") or str(get_cache_dir())
        )
        cache_path_layout.addWidget(buddy_label(tr.SETTINGS_CACHE_DIR, self.cache_edit))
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

        # Yerel kaynaklar
        self.local_sources_changed = False
        local_group = QGroupBox(tr.SETTINGS_LOCAL_GROUP)
        local_layout = QVBoxLayout()
        hint = QLabel(tr.SETTINGS_LOCAL_HINT)
        hint.setWordWrap(True)
        local_layout.addWidget(hint)
        self.local_list = QListWidget()
        self.local_list.setAccessibleName(tr.SETTINGS_LOCAL_GROUP)
        local_layout.addWidget(self.local_list)
        local_btn_layout = QHBoxLayout()
        add_local_btn = QPushButton(tr.SETTINGS_LOCAL_ADD)
        add_local_btn.clicked.connect(self._add_local_source)
        local_btn_layout.addWidget(add_local_btn)
        self.remove_local_btn = QPushButton(tr.SETTINGS_LOCAL_REMOVE)
        self.remove_local_btn.clicked.connect(self._remove_local_source)
        local_btn_layout.addWidget(self.remove_local_btn)
        local_btn_layout.addStretch()
        local_layout.addLayout(local_btn_layout)
        local_group.setLayout(local_layout)
        layout.addWidget(local_group)
        self._refresh_local_list()

        # Kaynak basina varsayilan yonlendirme arama kelimesi
        self.crossref_keywords_changed = False
        self._crossref_inputs = {}
        self._crossref_config = {}
        saved_kw = self._settings.get("crossref_keywords")
        saved_kw = saved_kw if isinstance(saved_kw, dict) else {}
        kw_group = QGroupBox(tr.SETTINGS_CROSSREF_GROUP)
        kw_layout = QFormLayout()
        kw_hint = QLabel(tr.SETTINGS_CROSSREF_HINT)
        kw_hint.setWordWrap(True)
        kw_layout.addRow(kw_hint)
        try:
            all_sources = load_all_sources()
        except Exception:
            all_sources = {}
        for source_id, info in all_sources.items():
            if not isinstance(info, dict):
                continue
            config_kw = info.get("cross_ref_keyword", "") or ""
            self._crossref_config[source_id] = config_kw
            edit = QLineEdit(saved_kw.get(source_id, config_kw))
            edit.setPlaceholderText(tr.CROSSREF_KEYWORD_PLACEHOLDER)
            label = tr.CROSSREF_KEYWORD_LABEL.format(
                info.get("name", source_id)
            )
            edit.setAccessibleName(accessible_text(label))
            kw_layout.addRow(label, edit)
            self._crossref_inputs[source_id] = edit
        kw_group.setLayout(kw_layout)
        layout.addWidget(kw_group)

        # Varsayilan proje dizini
        project_layout = QHBoxLayout()
        self.project_dir_edit = QLineEdit(
            self._settings.get("default_project_dir", "")
        )
        project_layout.addWidget(buddy_label(tr.SETTINGS_PROJECT_DIR, self.project_dir_edit))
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

    def _refresh_local_list(self):
        """Kayıtlı yerel depoları listele; erişilemeyenler işaretlenir."""
        self.local_list.clear()
        sources, tefsirs, warnings = local_sources.load_local_configs()
        for sid, info in sorted(sources.items()):
            adet = sum(1 for t in tefsirs.values() if t["source_id"] == sid)
            if info.get("enabled"):
                metin = f"{sid}  {info['name']}  ({adet} tefsir)  {info['base_path']}"
            else:
                metin = f"{sid}  {info['name']}  {info['base_path']}"
            item = QListWidgetItem(metin)
            item.setData(0x0100, sid)
            self.local_list.addItem(item)
        self.remove_local_btn.setEnabled(self.local_list.count() > 0)

    def _add_local_source(self):
        """Klasör seçtir, künyeyi oku, kayda ekle."""
        path = QFileDialog.getExistingDirectory(
            self, tr.SETTINGS_LOCAL_ADD, str(Path.home())
        )
        if not path:
            return
        try:
            sources = load_all_sources()
            sid, kunye = local_sources.add_local_source(path, sources)
        except local_sources.LocalSourceError as exc:
            msgbox.warning(self, tr.LOCAL_SOURCE_TITLE, str(exc))
            return
        self.local_sources_changed = True
        self._refresh_local_list()
        msgbox.information(
            self, tr.LOCAL_SOURCE_TITLE,
            tr.LOCAL_SOURCE_ADDED.format(
                kunye.get("kaynak_adi") or sid, len(kunye.get("tefsirler", []))
            )
        )

    def _remove_local_source(self):
        """Seçili yerel depoyu kayıttan çıkar; dosyalara dokunma."""
        item = self.local_list.currentItem()
        if item is None and self.local_list.count() == 1:
            item = self.local_list.item(0)
        if item is None:
            return
        sid = item.data(0x0100)
        if not msgbox.question(
            self, tr.LOCAL_SOURCE_TITLE,
            tr.LOCAL_SOURCE_REMOVE_CONFIRM.format(item.text())
        ):
            return
        if local_sources.remove_local_source(sid):
            self.local_sources_changed = True
            self._refresh_local_list()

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

    def _active_cache_dir(self) -> Path:
        """Gercekte kullanilan onbellek dizini.

        Kutudaki metin henuz kaydedilmemis olabilir; silme ve indirme
        islemleri kayitli (ana pencerenin kullandigi) dizinde yapilir.
        """
        main_win = self.parent()
        cache = getattr(main_win, "_cache", None)
        cache_dir = getattr(cache, "cache_dir", None)
        if cache_dir:
            return Path(cache_dir)
        return Path(self._settings.get("cache_dir") or str(get_cache_dir()))

    def _stop_background_downloads(self) -> bool:
        main_win = self.parent()
        manager = getattr(main_win, "_bg_download_manager", None)
        if manager is None:
            return True
        if manager.cancel_and_wait():
            return True
        msgbox.warning(self, tr.CACHE_CHECK_TITLE, tr.CACHE_BUSY_ERROR)
        return False

    def _delete_cache(self):
        """Onbellegi sil (onay ile)."""
        cache_dir = self._active_cache_dir()
        if not msgbox.question(
            self, tr.SETTINGS_DELETE_CACHE,
            tr.CACHE_DELETE_CONFIRM_PATH.format(cache_dir / "sources")
        ):
            return
        if not self._stop_background_downloads():
            return
        from src.core.cache import CacheManager
        try:
            CacheManager(cache_dir).clear_cache()
        except OSError as e:
            msgbox.warning(
                self, tr.SETTINGS_DELETE_CACHE,
                tr.CACHE_MOVE_ERROR.format(str(e))
            )

    def _download_all(self):
        """Topluca tefsir indirme secim penceresi ac."""
        from src.gui.bulk_download_dialog import BulkDownloadDialog
        from src.gui.download_dialog import DownloadDialog
        from src.core.cache import CacheManager
        from src.core.downloader import DownloadManager

        # Tefsir config'i yukle (yerel kaynaklar dahil)
        sources_config, tefsirs_config, surahs_config, _ = (
            local_sources.load_all_configs(get_resource_path("config"))
        )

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
        cache = CacheManager(self._active_cache_dir())
        dl_manager = DownloadManager(cache, sources_config, surahs_config)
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
                            # Yalniz uygulamanin dosyalari silinir
                            from src.core.cache import remove_cache_files
                            remove_cache_files(old_sources)
                            try:
                                old_sources.rmdir()
                            except OSError:
                                pass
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
        self._settings["pdf_theme"] = self.pdf_theme_combo.currentData()
        self._settings["cache_dir"] = new_cache_dir
        self._settings["default_project_dir"] = (
            self.project_dir_edit.text()
        )
        # Config varsayilanindan farkli kelimeler saklanir; esit olan
        # kayit tutulmaz ki config guncellenince o izlensin
        old_kw = self._settings.get("crossref_keywords")
        old_kw = old_kw if isinstance(old_kw, dict) else {}
        new_kw = {}
        for source_id, edit in self._crossref_inputs.items():
            text = edit.text().strip()
            if text != self._crossref_config.get(source_id, "").strip():
                new_kw[source_id] = text
        # Listede olmayan (ornegin silinmis yerel) kaynaklarin kaydi korunur
        for source_id, kw in old_kw.items():
            if source_id not in self._crossref_inputs:
                new_kw[source_id] = kw
        self.crossref_keywords_changed = new_kw != old_kw
        self._settings["crossref_keywords"] = new_kw
        # Diskteki guncel ayarlara yalniz bu pencerenin anahtarlari
        # yazilir; pencere acikken kaydedilen sabit tefsirler korunur
        fresh = load_settings()
        for key in ("theme", "check_updates", "pdf_theme", "cache_dir",
                    "default_project_dir", "crossref_keywords"):
            fresh[key] = self._settings[key]
        self._settings = fresh
        try:
            save_settings(self._settings)
        except OSError as e:
            msgbox.warning(
                self, tr.SETTINGS_TITLE, tr.SETTINGS_SAVE_ERROR.format(e)
            )
            return
        self.accept()

    def get_settings(self) -> dict:
        return self._settings
