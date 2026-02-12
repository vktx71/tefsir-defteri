"""Ana pencere."""

import json
from pathlib import Path

from PyQt6.QtCore import Qt, QSize
from PyQt6.QtWidgets import (
    QMainWindow, QSplitter, QMenuBar, QMenu,
    QStatusBar, QFileDialog, QMessageBox, QStackedWidget
)
from PyQt6.QtGui import QAction, QKeySequence

from src.i18n import tr
from src.core.project import Project
from src.core.cache import CacheManager
from src.core.downloader import DownloadManager
from src.core.exporter import ExportManager
from src.exporters.epub_exporter import EpubExporter
from src.exporters.pdf_exporter import PdfExporter
from src.exporters.html_exporter import HtmlExporter
from src.gui.themes import get_theme_stylesheet
from src.gui.welcome_widget import WelcomeWidget
from src.gui.tree_view import TreeViewPanel
from src.gui.reader_panel import SplittableReaderArea
from src.gui.project_wizard import ProjectWizard
from src.gui.settings_dialog import SettingsDialog
from src.gui.project_settings_dialog import ProjectSettingsDialog
from src.gui.download_dialog import DownloadDialog
from src.gui.export_dialog import ExportDialog
from src.gui.tafsir_manager_dialog import TafsirManagerDialog
from src.gui.ayah_manager_dialog import AyahManagerDialog
from src.utils.file_utils import (
    load_json, load_settings, save_settings,
    load_recent_projects, add_recent_project,
    get_resource_path, open_file_manager
)
from src.utils.cover_generator import generate_cover


class MainWindow(QMainWindow):
    """Tefsir Dizini ana penceresi."""

    def __init__(self):
        super().__init__()

        # Yapilandirma dosyalarini yukle
        self._load_configs()

        # Ayarlar
        self._settings = load_settings()
        self._theme = self._settings.get("theme", "dark")

        # Proje
        self._project = Project()

        # Onbellek ve indirme
        cache_dir = Path(self._settings.get(
            "cache_dir",
            str(Path.home() / ".cache" / "tefsir-dizini")
        ))
        self._cache = CacheManager(cache_dir)
        self._download_manager = DownloadManager(
            self._cache, self._sources_config
        )

        # Export
        self._export_manager = ExportManager(self._project, self._cache)
        self._export_manager.register_exporter(EpubExporter())
        self._export_manager.register_exporter(PdfExporter())
        self._export_manager.register_exporter(HtmlExporter())

        # UI
        self.setWindowTitle(tr.APP_NAME)
        self._apply_geometry()
        self._setup_ui()
        self._setup_menus()
        self._apply_theme()

        # Karsilama ekraniyla basla
        self._show_welcome_screen()

    def _load_configs(self):
        """Yapilandirma dosyalarini yukle."""
        config_dir = get_resource_path("config")
        self._sources_config = load_json(config_dir / "kaynaklar.json")
        self._tefsirs_config = load_json(config_dir / "tefsirler.json")
        self._surahs_config = load_json(config_dir / "sureler.json")

    def _apply_geometry(self):
        """Pencere boyutlarini uygula."""
        geo = self._settings.get("window_geometry", {})
        self.setGeometry(
            geo.get("x", 100), geo.get("y", 100),
            geo.get("width", 1200), geo.get("height", 800)
        )
        if geo.get("maximized", False):
            self.showMaximized()

    def _setup_ui(self):
        """Arayuz bilesenleri."""
        # QStackedWidget: Sayfa 0 = Karsilama, Sayfa 1 = Proje
        self._stacked = QStackedWidget()
        self.setCentralWidget(self._stacked)

        # Sayfa 0: Karsilama ekrani
        self._welcome_widget = WelcomeWidget(self._theme)
        self._welcome_widget.new_project_requested.connect(
            self._new_project
        )
        self._welcome_widget.open_project_requested.connect(
            self._open_project
        )
        self._welcome_widget.recent_project_selected.connect(
            self._open_project_file
        )
        self._stacked.addWidget(self._welcome_widget)

        # Sayfa 1: Proje calisma alani
        self._workspace = self._create_project_workspace()
        self._stacked.addWidget(self._workspace)

    def _create_project_workspace(self) -> QSplitter:
        """Proje calisma alanini olustur (agac + okuma paneli)."""
        splitter = QSplitter(Qt.Orientation.Horizontal)

        # Sol panel: Treeview
        self._tree_panel = TreeViewPanel()
        self._tree_panel.set_config(
            self._tefsirs_config, self._surahs_config
        )
        self._tree_panel.item_double_clicked.connect(
            self._on_tree_item_clicked
        )
        self._tree_panel.grouping_mode_changed.connect(
            self._on_grouping_changed
        )
        self._tree_panel.add_tafsir_requested.connect(
            self._show_tafsir_manager
        )
        self._tree_panel.add_ayah_requested.connect(
            self._show_ayah_manager
        )
        self._tree_panel.remove_tafsir_requested.connect(
            self._remove_tafsir
        )
        self._tree_panel.ignore_surah_requested.connect(
            self._ignore_surah
        )
        self._tree_panel.ignore_ayah_requested.connect(
            self._ignore_ayah
        )

        splitter.addWidget(self._tree_panel)

        # Sag panel: Okuma alani
        self._reader_area = SplittableReaderArea(self._theme)
        self._reader_area.panel_state_changed.connect(
            self._save_ui_state
        )
        splitter.addWidget(self._reader_area)

        # Splitter oranlari
        splitter.setSizes([250, 950])

        return splitter

    def _setup_menus(self):
        """Menu yapisi."""
        menubar = self.menuBar()

        # Dosya menusu
        file_menu = menubar.addMenu(tr.MENU_FILE)

        new_action = file_menu.addAction(tr.MENU_NEW_PROJECT)
        new_action.setShortcut(QKeySequence.StandardKey.New)
        new_action.triggered.connect(self._new_project)

        open_action = file_menu.addAction(tr.MENU_OPEN_PROJECT)
        open_action.setShortcut(QKeySequence.StandardKey.Open)
        open_action.triggered.connect(self._open_project)

        self._recent_menu = file_menu.addMenu(tr.MENU_RECENT_PROJECTS)
        self._update_recent_menu()

        file_menu.addSeparator()

        # Proje gerektiren aksiyonlar (gizlenebilir)
        self._save_action = file_menu.addAction(tr.MENU_SAVE)
        self._save_action.setShortcut(QKeySequence.StandardKey.Save)
        self._save_action.triggered.connect(self._save_project)

        file_menu.addSeparator()

        self._project_settings_action = file_menu.addAction(
            tr.MENU_PROJECT_SETTINGS
        )
        self._project_settings_action.triggered.connect(
            self._show_project_settings
        )

        file_menu.addSeparator()

        self._close_action = file_menu.addAction(tr.MENU_CLOSE)
        self._close_action.triggered.connect(self._close_project)

        exit_action = file_menu.addAction(tr.MENU_EXIT)
        exit_action.setShortcut(QKeySequence("Ctrl+Q"))
        exit_action.triggered.connect(self.close)

        # Duzenle menusu (proje gerektiren)
        self._edit_menu = menubar.addMenu(tr.MENU_EDIT)

        ayah_action = self._edit_menu.addAction(tr.MENU_ADD_REMOVE_AYAH)
        ayah_action.triggered.connect(self._show_ayah_manager)

        tafsir_action = self._edit_menu.addAction(
            tr.MENU_ADD_REMOVE_TAFSIR
        )
        tafsir_action.triggered.connect(self._show_tafsir_manager)

        # Gorunum menusu (proje gerektiren)
        self._view_menu = menubar.addMenu(tr.MENU_VIEW)

        split_menu = self._view_menu.addMenu(tr.MENU_SPLIT_PANEL)
        h_split = split_menu.addAction(tr.MENU_SPLIT_HORIZONTAL)
        h_split.triggered.connect(self._reader_area.split_horizontal)
        v_split = split_menu.addAction(tr.MENU_SPLIT_VERTICAL)
        v_split.triggered.connect(self._reader_area.split_vertical)

        close_panel = self._view_menu.addAction(tr.MENU_CLOSE_PANEL)
        close_panel.triggered.connect(
            self._reader_area.close_active_panel
        )

        self._view_menu.addSeparator()

        theme_menu = self._view_menu.addMenu(tr.MENU_THEME)
        light_theme = theme_menu.addAction(tr.MENU_THEME_LIGHT)
        light_theme.triggered.connect(lambda: self._set_theme("light"))
        dark_theme = theme_menu.addAction(tr.MENU_THEME_DARK)
        dark_theme.triggered.connect(lambda: self._set_theme("dark"))

        # Araclar menusu (proje gerektiren)
        self._tools_menu = menubar.addMenu(tr.MENU_TOOLS)

        cache_action = self._tools_menu.addAction(tr.MENU_CACHE_TAFSIRS)
        cache_action.triggered.connect(self._cache_tafsirs)

        self._tools_menu.addSeparator()

        epub_action = self._tools_menu.addAction(tr.MENU_EXPORT_EPUB)
        epub_action.triggered.connect(lambda: self._export("epub"))

        pdf_action = self._tools_menu.addAction(tr.MENU_EXPORT_PDF)
        pdf_action.triggered.connect(lambda: self._export("pdf"))

        html_action = self._tools_menu.addAction(tr.MENU_EXPORT_HTML)
        html_action.triggered.connect(lambda: self._export("html"))

        self._tools_menu.addSeparator()

        app_settings = self._tools_menu.addAction(tr.MENU_APP_SETTINGS)
        app_settings.triggered.connect(self._show_settings)

        # Yardim menusu
        help_menu = menubar.addMenu(tr.MENU_HELP)
        about_action = help_menu.addAction(tr.MENU_ABOUT)
        about_action.triggered.connect(self._show_about)

    # --- Ekran gecisleri ---

    def _show_welcome_screen(self):
        """Karsilama ekranina gec."""
        self._stacked.setCurrentIndex(0)
        self._welcome_widget.refresh_recent_projects()
        self._hide_project_menus()
        self.setWindowTitle(tr.APP_NAME)
        self.statusBar().showMessage(tr.STATUS_READY)

    def _show_project_workspace(self):
        """Proje calisma alanina gec."""
        self._stacked.setCurrentIndex(1)
        self._show_project_menus()

    def _hide_project_menus(self):
        """Proje gerektiren menuleri gizle."""
        self._save_action.setVisible(False)
        self._project_settings_action.setVisible(False)
        self._close_action.setVisible(False)
        self._edit_menu.menuAction().setVisible(False)
        self._view_menu.menuAction().setVisible(False)
        self._tools_menu.menuAction().setVisible(False)

    def _show_project_menus(self):
        """Proje menulerini goster."""
        self._save_action.setVisible(True)
        self._project_settings_action.setVisible(True)
        self._close_action.setVisible(True)
        self._edit_menu.menuAction().setVisible(True)
        self._view_menu.menuAction().setVisible(True)
        self._tools_menu.menuAction().setVisible(True)

    def _apply_theme(self):
        """Temayi uygula."""
        self.setStyleSheet(get_theme_stylesheet(self._theme))

    def _set_theme(self, theme: str):
        """Temayi degistir."""
        self._theme = theme
        self._apply_theme()
        self._welcome_widget.set_theme(theme)
        self._reader_area.set_theme(theme)
        self._settings["theme"] = theme
        save_settings(self._settings)

    def _update_recent_menu(self):
        """Son projeler menusunu guncelle."""
        self._recent_menu.clear()
        recent = load_recent_projects()

        for proj in recent.get("projects", []):
            action = self._recent_menu.addAction(proj["name"])
            path = proj["path"]
            action.triggered.connect(
                lambda checked, p=path: self._open_project_file(p)
            )

    # --- Proje islemleri ---

    def _new_project(self):
        """Yeni proje olustur."""
        wizard = ProjectWizard(
            self._surahs_config, self._tefsirs_config,
            self._download_manager, self
        )

        if wizard.exec() == ProjectWizard.DialogCode.Accepted:
            settings = wizard.get_project_settings()

            tdp_path = self._project.create(
                name=settings["name"],
                description=settings["description"],
                project_dir=Path(settings["path"]),
                grouping_mode=settings["grouping_mode"],
                cover_type=settings["cover_type"],
                ayahs=settings["ayahs"],
                tafsirs=settings["tafsirs"]
            )

            # Kapak olustur
            if settings["cover_type"] == "auto":
                try:
                    cover_template = get_resource_path(
                        "resources/cover.png"
                    )
                    auto_cover = (
                        self._project.project_dir / "auto_cover.png"
                    )
                    generate_cover(
                        cover_template, auto_cover,
                        settings["name"], settings["description"],
                        self._project.project_dir
                    )
                except Exception:
                    pass

            # Son projelere ekle
            add_recent_project(settings["name"], str(tdp_path))
            self._update_recent_menu()

            # Proje calisma alanina gec
            self._tree_panel.update_tree(self._project.data)
            cover_path = self._get_cover_path()
            self._reader_area.show_welcome(settings["name"], cover_path)
            self._show_project_workspace()

            self.setWindowTitle(
                f"{tr.APP_NAME} - {settings['name']}"
            )
            self.statusBar().showMessage(tr.STATUS_READY)

    def _open_project(self):
        """Proje dosyasi ac."""
        path, _ = QFileDialog.getOpenFileName(
            self, tr.MENU_OPEN_PROJECT,
            str(Path.home()),
            "Tefsir Dizini Projesi (*.tdp)"
        )
        if path:
            self._open_project_file(path)

    def _open_project_file(self, path: str):
        """Belirtilen proje dosyasini ac."""
        try:
            self._project.open(Path(path))
            add_recent_project(self._project.name, path)
            self._update_recent_menu()
            self._tree_panel.update_tree(self._project.data)
            self._ensure_cover_exists()
            cover_path = self._get_cover_path()
            self._reader_area.show_welcome(self._project.name, cover_path)
            self._show_project_workspace()
            self.setWindowTitle(
                f"{tr.APP_NAME} - {self._project.name}"
            )
            self.statusBar().showMessage(tr.STATUS_READY)
        except Exception as e:
            QMessageBox.warning(
                self, tr.APP_NAME,
                tr.ERR_PROJECT_LOAD.format(str(e))
            )

    def _save_project(self):
        """Projeyi kaydet."""
        if self._project.is_open:
            self._save_ui_state()
            self._project.save()
            self.statusBar().showMessage(tr.STATUS_READY)

    def _close_project(self):
        """Projeyi kapat."""
        if self._project.is_open and self._project.modified:
            self._project.save()
        self._project.close()
        self._tree_panel.update_tree({})
        self._show_welcome_screen()

    # --- Icerik islemleri ---

    def _on_tree_item_clicked(self, surah: int, ayah: int,
                              tafsir_id: str):
        """Agac elemanina tiklandiginda icerik goster."""
        tafsir_info = self._tefsirs_config.get(tafsir_id, {})
        source_id = tafsir_info.get("source_id", "")
        source_tefsir_id = tafsir_info.get("source_tefsir_id", "")
        tafsir_name = tafsir_info.get("name", tafsir_id)
        surah_name = ""
        for s in self._surahs_config:
            if s["no"] == surah:
                surah_name = s["name"]
                break

        title = f"{surah_name} {ayah} - {tafsir_name}"

        # Onbellekten oku
        content = self._cache.get_cached_content(
            source_id, surah, source_tefsir_id, ayah
        )

        panel = self._reader_area.get_active_panel()
        panel.open_content(surah, ayah, tafsir_id, title, content)

    def _on_grouping_changed(self, mode: str):
        """Gruplama modu degistiginde."""
        if self._project.is_open:
            self._project.set_grouping_mode(mode)

    def _save_ui_state(self):
        """Panel durumunu TDP'ye kaydet."""
        if self._project.is_open:
            panels = self._reader_area.get_all_panel_states()
            self._project.update_ui_state(panels)

    # --- Dialog islemleri ---

    def _show_tafsir_manager(self):
        """Tefsir ekle/cikar dialogunu goster."""
        if not self._project.is_open:
            QMessageBox.warning(self, tr.APP_NAME, tr.ERR_NO_PROJECT)
            return

        dialog = TafsirManagerDialog(
            self._tefsirs_config,
            self._project.data.get("tafsirs", []),
            self
        )

        if dialog.exec() == TafsirManagerDialog.DialogCode.Accepted:
            added = dialog.get_added()
            removed = dialog.get_removed()

            if added:
                self._project.add_tafsirs(added)
            if removed:
                self._project.remove_tafsirs(removed)

            self._tree_panel.update_tree(self._project.data)

    def _show_ayah_manager(self):
        """Ayet ekle/cikar dialogunu goster."""
        if not self._project.is_open:
            QMessageBox.warning(self, tr.APP_NAME, tr.ERR_NO_PROJECT)
            return

        dialog = AyahManagerDialog(
            self._surahs_config,
            self._project.data.get("ayahs", []),
            self._project.data.get("ignores", {}),
            self._tefsirs_config,
            self
        )

        if dialog.exec() == AyahManagerDialog.DialogCode.Accepted:
            selected = dialog.get_selected_ayahs()
            self._project.data["ayahs"] = selected
            self._project.modified = True
            self._tree_panel.update_tree(self._project.data)

    def _show_project_settings(self):
        """Proje ayarlari dialogunu goster."""
        if not self._project.is_open:
            QMessageBox.warning(self, tr.APP_NAME, tr.ERR_NO_PROJECT)
            return

        dialog = ProjectSettingsDialog(
            self._project.data, self._project.project_dir, self
        )

        if dialog.exec() == ProjectSettingsDialog.DialogCode.Accepted:
            new_data = dialog.get_data()
            self._project.data.update(new_data)
            self._project.modified = True

            # Kapak degistiyse yeniden olustur
            if (dialog.cover_changed
                    and new_data.get("cover_settings", {}).get("type")
                    == "auto"):
                cover_template = get_resource_path("resources/cover.png")
                auto_cover = (
                    self._project.project_dir / "auto_cover.png"
                )
                generate_cover(
                    cover_template, auto_cover,
                    new_data["name"],
                    new_data.get("description", ""),
                    self._project.project_dir
                )

            self._tree_panel.update_tree(self._project.data)
            self.setWindowTitle(
                f"{tr.APP_NAME} - {self._project.name}"
            )

    def _show_settings(self):
        """Uygulama ayarlari dialogunu goster."""
        dialog = SettingsDialog(self)

        if dialog.exec() == SettingsDialog.DialogCode.Accepted:
            self._settings = dialog.get_settings()
            self._set_theme(self._settings.get("theme", "dark"))

    def _show_about(self):
        """Hakkinda dialogunu goster."""
        QMessageBox.about(
            self, tr.ABOUT_TITLE,
            tr.ABOUT_TEXT.format(tr.APP_VERSION)
        )

    # --- Tefsir/Ayet islemleri ---

    def _remove_tafsir(self, tafsir_id: str):
        """Tefsiri projeden cikar."""
        if self._project.is_open:
            self._project.remove_tafsirs([tafsir_id])
            self._tree_panel.update_tree(self._project.data)

    def _ignore_surah(self, tafsir_id: str, surah: int):
        """Sureyi yoksay."""
        if self._project.is_open:
            self._project.set_ignore(tafsir_id, surah, whole_surah=True)
            self._tree_panel.update_tree(self._project.data)

    def _ignore_ayah(self, tafsir_id: str, surah: int, ayah: int):
        """Ayeti yoksay."""
        if self._project.is_open:
            self._project.set_ignore(tafsir_id, surah, ayahs=[ayah])
            self._tree_panel.update_tree(self._project.data)

    def _ensure_cover_exists(self):
        """Kapak dosyasi yoksa otomatik olustur."""
        if not self._project.is_open or not self._project.project_dir:
            return

        cover_settings = self._project.data.get("cover_settings", {})
        cover_type = cover_settings.get("type", "auto")

        if cover_type == "custom":
            custom_path = cover_settings.get("custom_path")
            if custom_path:
                cp = self._project.project_dir / custom_path
                if cp.exists():
                    return

        auto_cover = self._project.project_dir / "auto_cover.png"
        if not auto_cover.exists():
            try:
                cover_template = get_resource_path("resources/cover.png")
                generate_cover(
                    cover_template, auto_cover,
                    self._project.name,
                    self._project.data.get("description", ""),
                    self._project.project_dir
                )
            except Exception:
                pass

    def _get_cover_path(self) -> str:
        """Projenin kapak resim yolunu dondur."""
        if not self._project.is_open or not self._project.project_dir:
            return ""

        cover_settings = self._project.data.get("cover_settings", {})
        cover_type = cover_settings.get("type", "auto")

        if cover_type == "custom":
            custom_path = cover_settings.get("custom_path")
            if custom_path:
                cp = self._project.project_dir / custom_path
                if cp.exists():
                    return str(cp)

        auto_cover = self._project.project_dir / "auto_cover.png"
        if auto_cover.exists():
            return str(auto_cover)

        # Fallback: sablon kapak
        template = get_resource_path("resources/cover.png")
        if template.exists():
            return str(template)

        return ""

    # --- Cache ve export ---

    def _cache_tafsirs(self):
        """Tefsirleri onbellege al."""
        if not self._project.is_open:
            QMessageBox.warning(self, tr.APP_NAME, tr.ERR_NO_PROJECT)
            return

        items = self._download_manager.prepare_download_list(
            self._project.data.get("ayahs", []),
            self._project.data.get("tafsirs", []),
            self._tefsirs_config
        )

        if items:
            dialog = DownloadDialog(self._download_manager, items, self)
            dialog.exec()

    def _export(self, format_name: str):
        """Disa aktar."""
        if not self._project.is_open:
            QMessageBox.warning(self, tr.APP_NAME, tr.ERR_NO_PROJECT)
            return

        dialog = ExportDialog(
            self._project, self._export_manager, self
        )
        dialog.exec()

    # --- Pencere olaylari ---

    def closeEvent(self, event):
        """Pencere kapanirken ayarlari kaydet."""
        # Pencere boyutlarini kaydet
        if not self.isMaximized():
            geo = self.geometry()
            self._settings["window_geometry"] = {
                "x": geo.x(), "y": geo.y(),
                "width": geo.width(), "height": geo.height(),
                "maximized": False
            }
        else:
            self._settings["window_geometry"]["maximized"] = True

        save_settings(self._settings)

        # Projeyi kaydet
        if self._project.is_open:
            self._save_ui_state()
            if self._project.modified:
                self._project.save()

        event.accept()
