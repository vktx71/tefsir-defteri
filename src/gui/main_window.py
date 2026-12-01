"""Ana pencere."""

import json
from pathlib import Path

from PyQt6.QtCore import Qt, QSize, QTimer, QPoint
from PyQt6.QtWidgets import (
    QMainWindow, QSplitter, QMenuBar, QMenu,
    QStatusBar, QFileDialog, QMessageBox, QStackedWidget, QToolBar, QLabel
)
from PyQt6.QtGui import QAction, QKeySequence, QActionGroup, QShortcut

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
from src.gui.project_wizard import ProjectWizard, QuickDocWizard
from src.gui.settings_dialog import SettingsDialog
from src.gui.project_settings_dialog import ProjectSettingsDialog
from src.gui.cache_check_dialog import CacheCheckDialog
from src.gui.download_dialog import DownloadDialog
from src.gui.export_dialog import ExportDialog
from src.gui import msgbox
from src.gui.crossref_dialog import CrossRefDialog, CrossRefWorker
from src.gui.widgets.crossref_status_button import CrossRefStatusButton
from src.core.crossref_detector import CrossRefDetector
from src.gui.tafsir_manager_dialog import TafsirManagerDialog
from src.gui.ayah_manager_dialog import AyahManagerDialog
from src.gui.background_download_manager import BackgroundDownloadManager
from src.gui.download_status_widget import DownloadStatusWidget
from src.gui.background_download_detail_dialog import (
    BackgroundDownloadDetailDialog
)
from src.utils.file_utils import (
    load_settings, save_settings,
    load_recent_projects, add_recent_project,
    get_resource_path, open_file_manager, get_cache_dir,
    OutputFileLockedError,
)
from src.utils.cover_generator import generate_cover
from src.utils.path_utils import (
    is_web_url, project_exports_dir, safe_output_path, unique_output_path
)


# Bu esigin uzerindeki otomatik indirme isleri kullaniciya kapsam
# gosterilerek onaylatilir
AUTO_DOWNLOAD_CONFIRM_LIMIT = 2000


def fit_window_geometry(rect, screens, default_size=(1200, 800)):
    """Pencere dikdörtgenini (x, y, w, h) ekranların kullanılabilir alanına sığdır.

    screens: (x, y, w, h) kullanılabilir alanlar, ilki birincil ekran.
    Kayıtlı dikdörtgenin ortası hiçbir ekranda değilse geometri sıfırlanır:
    varsayılan boyut birincil ekrana sığdırılıp ortalanır. Boyut ekranı
    aşıyorsa küçültülür, taşan kenar ekrana kaydırılır.
    """
    if not screens:
        return tuple(rect)
    x, y, w, h = (int(v) for v in rect)
    if w <= 0 or h <= 0:
        w, h = default_size
    cx, cy = x + w // 2, y + h // 2
    hedef = None
    for ekran in screens:
        sx, sy, sw, sh = ekran
        if sx <= cx < sx + sw and sy <= cy < sy + sh:
            hedef = ekran
            break
    sifirla = hedef is None
    if sifirla:
        hedef = screens[0]
        w, h = default_size
    sx, sy, sw, sh = hedef
    w, h = min(w, sw), min(h, sh)
    if sifirla:
        x, y = sx + (sw - w) // 2, sy + (sh - h) // 2
    else:
        x = min(max(x, sx), sx + sw - w)
        y = min(max(y, sy), sy + sh - h)
    return (x, y, w, h)


class MainWindow(QMainWindow):
    """Tefsir Defteri ana penceresi."""

    # Kapanista arka plan worker'inin bitmesi icin ilk bekleme suresi.
    # Dolarsa pencere kapanisi kabul edilmez, asagidaki araliklarla
    # beklemeye devam edilir (bkz. _stop_background_download).
    CLOSE_WAIT_MSECS = 5000
    CLOSE_POLL_MSECS = 250

    def __init__(self):
        super().__init__()

        # Yapılandırma dosyalarını yükle
        self._load_configs()

        # Ayarlar
        self._settings = load_settings()
        self._theme = self._settings.get("theme", "dark")

        # Proje
        self._project = Project()
        self._restoring_state = False
        self._reader_fullscreen = False

        # Önbellek ve indirme
        # Ayarda yol yoksa ya da bos birakilmissa varsayilan kullanilir
        cache_dir = Path(self._settings.get("cache_dir") or get_cache_dir())
        self._cache = CacheManager(cache_dir)
        self._download_manager = DownloadManager(
            self._cache, self._sources_config, self._surahs_config
        )

        # Export
        self._export_manager = ExportManager(self._project, self._cache)
        self._export_manager.register_exporter(EpubExporter())
        self._export_manager.register_exporter(PdfExporter())
        self._export_manager.register_exporter(HtmlExporter())

        # Arka plan indirme
        self._bg_download_manager = BackgroundDownloadManager(
            self._download_manager, self
        )
        self._download_status_widget = None  # Status bar'da oluşturulacak
        self._download_detail_dialog = None  # Detaylı indirme penceresi
        self._first_download_tooltip_shown = False  # İlk tooltip gösterildi mi
        self._close_wait_timer = None  # Kapanış worker beklemesi

        # UI
        self.setWindowTitle(tr.APP_NAME)
        self._apply_geometry()
        self._setup_ui()
        self._setup_menus()
        self._setup_toolbar()
        self._setup_status_bar()  # Status bar'ı ayarla
        self._apply_theme()

        # Karşılama ekranıyla başla
        self._show_welcome_screen()

        self._schedule_update_check()
        QTimer.singleShot(0, self._show_config_warnings)

    def _load_configs(self):
        """Yapılandırma dosyalarını yükle (yerel kaynaklar dahil).

        Erişilemeyen yerel depo uygulamayı düşürmez; uyarı metni
        saklanır ve pencere kurulunca kullanıcıya gösterilir.
        """
        from src.core.local_sources import load_all_configs
        (self._sources_config, self._tefsirs_config,
         self._surahs_config, self._config_warnings) = load_all_configs(
            get_resource_path("config")
        )

    def _show_config_warnings(self):
        """Yerel kaynak uyarılarını bir kez göster."""
        warnings = getattr(self, "_config_warnings", [])
        if not warnings:
            return
        self._config_warnings = []
        msgbox.warning(
            self, tr.LOCAL_SOURCE_TITLE,
            tr.LOCAL_SOURCE_UNREACHABLE + "\n\n" + "\n".join(warnings)
        )

    def _apply_geometry(self):
        """Pencere boyutlarını uygula; ekranın kullanılabilir alanına sığdır."""
        from PyQt6.QtGui import QGuiApplication

        geo = self._settings.get("window_geometry", {})
        istenen = (
            geo.get("x", 100), geo.get("y", 100),
            geo.get("width", 1200), geo.get("height", 800)
        )
        ekranlar = []
        birincil = QGuiApplication.primaryScreen()
        if birincil is not None:
            ekranlar.append(birincil.availableGeometry())
        for ekran in QGuiApplication.screens():
            alan = ekran.availableGeometry()
            if alan not in ekranlar:
                ekranlar.append(alan)
        alanlar = [(a.x(), a.y(), a.width(), a.height()) for a in ekranlar]
        self.setGeometry(*fit_window_geometry(istenen, alanlar))
        if geo.get("maximized", False):
            self.showMaximized()

    def _setup_ui(self):
        """Arayüz bileşenleri."""
        # QStackedWidget: Sayfa 0 = Karşılama, Sayfa 1 = Proje
        self._stacked = QStackedWidget()
        self.setCentralWidget(self._stacked)

        # Sayfa 0: Karşılama ekranı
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
        self._welcome_widget.project_delete_requested.connect(
            self._delete_project
        )
        self._welcome_widget.project_remove_from_recent_requested.connect(
            self._remove_project_from_recent
        )
        self._welcome_widget.project_export_requested.connect(
            self._export_project_quick
        )
        self._welcome_widget.quick_doc_requested.connect(
            self._quick_doc
        )
        self._stacked.addWidget(self._welcome_widget)

        # Sayfa 1: Proje çalışma alanı
        self._workspace = self._create_project_workspace()
        self._stacked.addWidget(self._workspace)

    def _create_project_workspace(self) -> QSplitter:
        """Proje çalışma alanını oluştur (ağaç + okuma paneli)."""
        splitter = QSplitter(Qt.Orientation.Horizontal)

        # Sol panel: Treeview
        self._tree_panel = TreeViewPanel()
        self._tree_panel.set_config(
            self._tefsirs_config, self._surahs_config, self._sources_config
        )
        self._tree_panel.set_not_found_checker(
            self._is_tafsir_not_found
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
        self._tree_panel.open_in_new_tab_requested.connect(
            self._on_open_in_new_tab
        )
        self._tree_panel.remove_ayah_requested.connect(
            self._remove_ayah
        )
        self._tree_panel.remove_surah_requested.connect(
            self._remove_surah
        )
        self._tree_panel.ignore_ayah_except_requested.connect(
            self._ignore_ayah_except
        )
        self._tree_panel.view_source_requested.connect(
            self._view_source_page
        )
        self._tree_panel.redownload_requested.connect(
            self._redownload_ayah
        )

        splitter.addWidget(self._tree_panel)

        # Sağ panel: Okuma alanı (1 panel ile başlar, proje açılınca ayarlanır)
        self._reader_area = SplittableReaderArea(
            self._theme, parent=None
        )
        self._reader_area.panel_state_changed.connect(
            self._save_ui_state
        )
        self._reader_area.tree_item_dropped.connect(
            self._on_tree_item_dropped
        )
        self._reader_area.panel_switched.connect(
            self._announce_panel
        )
        splitter.addWidget(self._reader_area)

        # Splitter oranları
        splitter.setSizes([250, 950])

        return splitter

    def _setup_status_bar(self):
        """Status bar'ı ayarla ve download status widget ekle."""
        status_bar = self.statusBar()

        # Download status widget oluştur
        self._download_status_widget = DownloadStatusWidget(self)
        self._download_status_widget.clicked.connect(
            self._show_download_detail_dialog
        )

        # Status bar'a ekle (sağ tarafa)
        status_bar.addPermanentWidget(self._download_status_widget)

        # Cozulmemis capraz referans sayaci (kalici simge + sayi)
        self._crossref_worker = None
        self._crossref_results = []
        self._crossref_generation = 0
        self._crossref_rescan_pending = False
        self._crossref_button = CrossRefStatusButton(self)
        self._crossref_button.clicked.connect(self._detect_crossrefs)
        self._crossref_button.setVisible(False)
        status_bar.addPermanentWidget(self._crossref_button)

        # Arka plan indirme sinyallerini bağla
        self._bg_download_manager.progress_updated.connect(
            self._on_download_progress
        )
        self._bg_download_manager.status_changed.connect(
            self._on_download_status_changed
        )
        self._bg_download_manager.status_changed.connect(
            self._restore_pending_stashes
        )
        self._bg_download_manager.download_completed.connect(
            self._on_download_completed
        )
        self._bg_download_manager.queued_export_blocked.connect(
            self._on_queued_export_blocked
        )

    def _setup_menus(self):
        """Menü yapısı."""
        menubar = self.menuBar()

        # Dosya menüsü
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

        app_settings_file = file_menu.addAction(tr.MENU_APP_SETTINGS)
        app_settings_file.triggered.connect(self._show_settings)

        file_menu.addSeparator()

        self._close_action = file_menu.addAction(tr.MENU_CLOSE)
        self._close_action.triggered.connect(self._close_project)

        exit_action = file_menu.addAction(tr.MENU_EXIT)
        exit_action.setShortcut(QKeySequence("Ctrl+Q"))
        exit_action.triggered.connect(self.close)

        # Düzenle menüsü (proje gerektiren)
        self._edit_menu = menubar.addMenu(tr.MENU_EDIT)

        ayah_action = self._edit_menu.addAction(tr.MENU_ADD_REMOVE_AYAH)
        ayah_action.triggered.connect(self._show_ayah_manager)

        tafsir_action = self._edit_menu.addAction(
            tr.MENU_ADD_REMOVE_TAFSIR
        )
        tafsir_action.triggered.connect(self._show_tafsir_manager)

        # Görünüm menüsü (proje gerektiren)
        self._view_menu = menubar.addMenu(tr.MENU_VIEW)

        # Panel sayısı
        panel_count_menu = self._view_menu.addMenu(tr.MENU_PANEL_COUNT)
        self._panel_count_group = QActionGroup(self)
        self._panel_count_actions = {}

        for count in [1, 2, 3]:
            label = getattr(tr, f"MENU_PANEL_COUNT_{count}")
            action = panel_count_menu.addAction(label)
            action.setCheckable(True)
            action.triggered.connect(
                lambda checked, c=count: self._set_panel_count(c)
            )
            self._panel_count_group.addAction(action)
            self._panel_count_actions[count] = action

        # Başlangıçta 1 panel (proje açılınca güncellenir)
        self._panel_count_actions[1].setChecked(True)

        # Bölme yönü
        orient_menu = self._view_menu.addMenu(tr.MENU_PANEL_ORIENTATION)
        self._orient_group = QActionGroup(self)

        self._h_orient_action = orient_menu.addAction(
            tr.MENU_ORIENTATION_HORIZONTAL
        )
        self._h_orient_action.setCheckable(True)
        self._h_orient_action.triggered.connect(
            lambda: self._set_panel_orientation("horizontal")
        )
        self._orient_group.addAction(self._h_orient_action)

        self._v_orient_action = orient_menu.addAction(
            tr.MENU_ORIENTATION_VERTICAL
        )
        self._v_orient_action.setCheckable(True)
        self._v_orient_action.triggered.connect(
            lambda: self._set_panel_orientation("vertical")
        )
        self._orient_group.addAction(self._v_orient_action)

        # Başlangıçta yatay (proje açılınca güncellenir)
        self._h_orient_action.setChecked(True)

        self._view_menu.addSeparator()

        # Tema
        theme_menu = self._view_menu.addMenu(tr.MENU_THEME)
        self._theme_group = QActionGroup(self)

        self._light_theme_action = theme_menu.addAction(tr.MENU_THEME_LIGHT)
        self._light_theme_action.setCheckable(True)
        self._light_theme_action.triggered.connect(
            lambda: self._set_theme("light")
        )
        self._theme_group.addAction(self._light_theme_action)

        self._dark_theme_action = theme_menu.addAction(tr.MENU_THEME_DARK)
        self._dark_theme_action.setCheckable(True)
        self._dark_theme_action.triggered.connect(
            lambda: self._set_theme("dark")
        )
        self._theme_group.addAction(self._dark_theme_action)

        # Mevcut temayı işaretle
        if self._theme == "dark":
            self._dark_theme_action.setChecked(True)
        else:
            self._light_theme_action.setChecked(True)

        self._view_menu.addSeparator()

        # Tam ekran okuma modu
        self._fullscreen_action = self._view_menu.addAction(
            tr.MENU_READER_FULLSCREEN
        )
        self._fullscreen_action.setShortcut(QKeySequence("F11"))
        self._fullscreen_action.setCheckable(True)
        self._fullscreen_action.triggered.connect(
            self._toggle_reader_fullscreen
        )

        # Paneller arasi klavyeyle gecis (F6 / Shift+F6)
        self._next_panel_action = self._view_menu.addAction(
            tr.MENU_NEXT_PANEL
        )
        self._next_panel_action.setShortcut(QKeySequence("F6"))
        self._next_panel_action.triggered.connect(
            lambda: self._cycle_reader_panel(1)
        )
        self._prev_panel_action = self._view_menu.addAction(
            tr.MENU_PREV_PANEL
        )
        self._prev_panel_action.setShortcut(QKeySequence("Shift+F6"))
        self._prev_panel_action.triggered.connect(
            lambda: self._cycle_reader_panel(-1)
        )

        # Araçlar menüsü (proje gerektiren)
        self._tools_menu = menubar.addMenu(tr.MENU_TOOLS)

        crossref_action = self._tools_menu.addAction(
            tr.MENU_DETECT_CROSSREFS
        )
        crossref_action.triggered.connect(self._detect_crossrefs)

        redownload_all_action = self._tools_menu.addAction(
            tr.MENU_REDOWNLOAD_ALL
        )
        redownload_all_action.triggered.connect(self._redownload_all_project)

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

        # Yardım menüsü
        help_menu = menubar.addMenu(tr.MENU_HELP)
        update_action = help_menu.addAction(tr.MENU_CHECK_UPDATES)
        from src.utils.windows_package import is_msix_package
        update_action.setVisible(not is_msix_package())
        update_action.triggered.connect(
            lambda: self._check_updates(silent=False)
        )
        about_action = help_menu.addAction(tr.MENU_ABOUT)
        about_action.triggered.connect(self._show_about)

    # --- Ekran geçişleri ---

    def _show_welcome_screen(self):
        """Karşılama ekranına geç."""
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
        # Tam ekran modundaysa önce normal moda dön
        if self._reader_fullscreen:
            self._reader_fullscreen = False
            self._tree_panel.setVisible(True)
            self.statusBar().setVisible(True)
            self._fullscreen_action.setChecked(False)
            self._fullscreen_action.setText(tr.MENU_READER_FULLSCREEN)
            if hasattr(self, "_esc_shortcut"):
                self._esc_shortcut.setEnabled(False)
            if hasattr(self, "_toast_label"):
                self._toast_label.hide()

        self._save_action.setVisible(False)
        self._project_settings_action.setVisible(False)
        self._close_action.setVisible(False)
        self._edit_menu.menuAction().setVisible(False)
        self._view_menu.menuAction().setVisible(False)
        self._tools_menu.menuAction().setVisible(False)
        self._toolbar.setVisible(False)

    def _show_project_menus(self):
        """Proje menulerini goster."""
        self._save_action.setVisible(True)
        self._project_settings_action.setVisible(True)
        self._close_action.setVisible(True)
        self._edit_menu.menuAction().setVisible(True)
        self._view_menu.menuAction().setVisible(True)
        self._tools_menu.menuAction().setVisible(True)
        self._toolbar.setVisible(True)

    def _setup_toolbar(self):
        """Ana araç çubuğunu oluştur."""
        self._toolbar = QToolBar(tr.TOOLBAR_MAIN)
        self._toolbar.setMovable(False)
        self.addToolBar(self._toolbar)

        # E-Kitap Oluştur
        self._tb_epub_action = self._toolbar.addAction(tr.TOOLBAR_EXPORT_EPUB)
        self._tb_epub_action.triggered.connect(lambda: self._export("epub"))

        # PDF Oluştur
        self._tb_pdf_action = self._toolbar.addAction(tr.TOOLBAR_EXPORT_PDF)
        self._tb_pdf_action.triggered.connect(lambda: self._export("pdf"))

        # HTML Dışa Aktar
        self._tb_html_action = self._toolbar.addAction(tr.TOOLBAR_EXPORT_HTML)
        self._tb_html_action.triggered.connect(lambda: self._export("html"))

        self._toolbar.addSeparator()

        # Tam Ekran Toggle
        self._tb_fullscreen_action = self._toolbar.addAction(
            tr.TOOLBAR_READER_FULLSCREEN
        )
        self._tb_fullscreen_action.triggered.connect(
            self._toggle_reader_fullscreen
        )

        # Başlangıçta gizli (proje açılınca görünür)
        self._toolbar.setVisible(False)

    def _toggle_reader_fullscreen(self):
        """Tam ekran okuma modunu aç/kapat."""
        self._reader_fullscreen = not self._reader_fullscreen

        if self._reader_fullscreen:
            # Tam ekran moduna gir
            self._tree_panel.setVisible(False)
            self.statusBar().setVisible(False)
            self._toolbar.setVisible(False)
            self._fullscreen_action.setChecked(True)
            self._fullscreen_action.setText(tr.MENU_EXIT_READER_FULLSCREEN)
            # ESC ile çıkış kısayolu
            if not hasattr(self, "_esc_shortcut"):
                self._esc_shortcut = QShortcut(
                    QKeySequence("Escape"), self
                )
                self._esc_shortcut.activated.connect(
                    self._exit_reader_fullscreen
                )
            self._esc_shortcut.setEnabled(True)
            # Toast bildirimi göster
            self._show_fullscreen_toast()
        else:
            # Normal moda dön
            self._tree_panel.setVisible(True)
            self.statusBar().setVisible(True)
            self._toolbar.setVisible(True)
            self._fullscreen_action.setChecked(False)
            self._fullscreen_action.setText(tr.MENU_READER_FULLSCREEN)
            if hasattr(self, "_esc_shortcut"):
                self._esc_shortcut.setEnabled(False)

    def _exit_reader_fullscreen(self):
        """Tam ekran modundan çık (ESC ile)."""
        if self._reader_fullscreen:
            self._toggle_reader_fullscreen()

    def _show_fullscreen_toast(self):
        """Tam ekran moduna girildiğinde bildirim göster."""
        if not hasattr(self, "_toast_label"):
            self._toast_label = QLabel(self)
            self._toast_label.setAlignment(Qt.AlignmentFlag.AlignCenter)
            self._toast_label.setAttribute(
                Qt.WidgetAttribute.WA_TransparentForMouseEvents
            )
            self._toast_label.setStyleSheet(
                "background-color: rgba(0,0,0,180);"
                "color: white;"
                "border-radius: 8px;"
                "padding: 10px 20px;"
                "font-size: 14px;"
            )
            self._toast_timer = QTimer(self)
            self._toast_timer.setSingleShot(True)
            self._toast_timer.timeout.connect(self._toast_label.hide)

        self._toast_label.setText(tr.TOAST_FULLSCREEN_HINT)
        self._toast_label.adjustSize()

        # Pencerenin ortasına, alt kısmına yerleştir
        w = self._toast_label.width()
        h = self._toast_label.height()
        pw = self.width()
        ph = self.height()
        self._toast_label.move((pw - w) // 2, ph - h - 60)
        self._toast_label.raise_()
        self._toast_label.show()

        self._toast_timer.start(3000)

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
        # Yalniz tema anahtari yazilir; acilista okunan eski sozluk
        # diskteki guncel ayarlarin (sabit tefsirler gibi) uzerine yazilmaz
        try:
            s = load_settings()
            s["theme"] = theme
            save_settings(s)
        except (OSError, TypeError, ValueError) as e:
            self.statusBar().showMessage(tr.SETTINGS_SAVE_ERROR.format(e))
        self._update_theme_menu(theme)

    def _update_theme_menu(self, theme: str):
        """Tema menu isaretini guncelle."""
        if theme == "dark":
            self._dark_theme_action.setChecked(True)
        else:
            self._light_theme_action.setChecked(True)

    def _update_panel_menus(self, panel_count: int, orientation: str):
        """Panel menu isaretlerini guncelle."""
        # Panel sayisi
        if panel_count in self._panel_count_actions:
            self._panel_count_actions[panel_count].setChecked(True)

        # Yon
        if orientation == "horizontal":
            self._h_orient_action.setChecked(True)
        else:
            self._v_orient_action.setChecked(True)

    def _set_panel_count(self, count: int):
        """Panel sayisini degistir (proje bazli ayar, TDP'ye kaydedilir)."""
        self._reader_area.set_panel_count(count)

        # Bos panellere hosgeldin sekmesi goster
        cover_path = self._get_cover_path() if self._project.is_open else ""
        project_name = self._project.name if self._project.is_open else ""
        for panel in self._reader_area.get_all_panels():
            if panel.tab_count == 0:
                panel.show_welcome(project_name, cover_path)

        # Menu isaretini guncelle
        if count in self._panel_count_actions:
            self._panel_count_actions[count].setChecked(True)

    def _set_panel_orientation(self, orientation: str):
        """Panel bolme yonunu degistir (proje bazli ayar, TDP'ye kaydedilir)."""
        self._reader_area.set_panel_orientation(orientation)

        # Menu isaretini guncelle
        if orientation == "horizontal":
            self._h_orient_action.setChecked(True)
        else:
            self._v_orient_action.setChecked(True)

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

    def _cycle_reader_panel(self, step: int):
        """F6 / Shift+F6: etkin okuma panelini degistir."""
        self._reader_area.cycle_active_panel(step)

    def _announce_panel(self, text: str):
        """Panel gecisini durum cubugunda ve ekran okuyucuda duyur."""
        if not text:
            return
        self.statusBar().showMessage(text, 5000)
        try:
            from PyQt6.QtGui import (
                QAccessible, QAccessibleAnnouncementEvent
            )
            panel = self._reader_area.get_active_panel()
            QAccessible.updateAccessibility(
                QAccessibleAnnouncementEvent(panel, text)
            )
        except (ImportError, AttributeError, TypeError, RuntimeError):
            # Eski Qt: durum cubugu iletisi ve erisilebilir ad yeterli
            pass

    def _close_active_project(self) -> bool:
        """Acik projeyi UI durumuyla birlikte guvenle kapat.

        Kaydetme basarisiz olursa (disk dolu, izin hatasi) proje
        KAPATILMAZ ve False donulur; boylece kaydedilmemis degisiklikler
        yeni bir projeye gecerken sessizce kaybolmaz.

        Returns: proje kapatildiysa True
        """
        if not self._project.is_open:
            return True
        self._save_ui_state()
        if self._project.modified and not self._try_save_project(
            closing=True
        ):
            return False
        self._project.close()
        self._reset_crossref_state()
        return True

    def _try_save_project(self, closing: bool = False) -> bool:
        """Projeyi kaydet; hatayi kullaniciya bildir, istisna sizdirma.

        Kayit hatasi (disk dolu, izin yok) Qt yuvasindan disari cikarsa
        uygulama kapanir ve degisiklikler kaybolur; burada yakalanir.
        Dosya baska bir pencere ya da program tarafindan degistirildiyse
        kullaniciya uzerine yazilip yazilmayacagi sorulur (varsayilan
        Hayir). Kapanista Hayir denirse dosyaya dokunulmadan kapatilir.

        Returns: kaydedildiyse ya da kapanista kaydetmeden gecilecekse True
        """
        from src.core.project import ProjectConflictError
        if getattr(self._project, "read_only", False):
            # Daha yeni surumun projesi: kaydedilmez; kapanista dosyaya
            # dokunmadan gecilir
            if not closing:
                msgbox.warning(self, tr.WARNING, tr.ERR_PROJECT_NEWER_SCHEMA)
            return closing
        try:
            self._project.save()
            return True
        except ProjectConflictError:
            if msgbox.question(
                self, tr.WARNING,
                tr.PROJECT_CONFLICT_OVERWRITE.format(str(self._project.path)),
                default_no=True
            ):
                try:
                    self._project.save(force=True)
                    return True
                except (RuntimeError, OSError) as e:
                    msgbox.warning(self, tr.WARNING, str(e))
                    return False
            return closing
        except (RuntimeError, OSError) as e:
            msgbox.warning(self, tr.WARNING, str(e))
            return False

    def _new_project(self):
        """Yeni proje olustur."""
        wizard = ProjectWizard(
            self._surahs_config, self._tefsirs_config,
            self._cache, self._sources_config,
            self._download_manager, self
        )

        if wizard.exec() == ProjectWizard.DialogCode.Accepted:
            settings = wizard.get_project_settings()

            # Yeni proje once ayri bir nesnede olusturulur; ancak
            # basarili olursa acik proje kaydedilip kapatilir ve etkin
            # proje degistirilir. Boylece kaydedilmemis degisiklikler
            # sessizce kaybolmaz.
            new_project = Project()
            try:
                tdp_path = new_project.create(
                    name=settings["name"],
                    description=settings["description"],
                    project_dir=Path(settings["path"]),
                    grouping_mode=settings["grouping_mode"],
                    cover_type=settings["cover_type"],
                    ayahs=settings["ayahs"],
                    tafsirs=settings["tafsirs"]
                )
            except (RuntimeError, OSError) as e:
                # Dolu bir dizin sahiplenilemez; kullanıcı başka ad seçmeli
                msgbox.warning(self, tr.WARNING, str(e))
                return

            # Acik proje guvenle kaydedilip kapanmadan etkin nesne
            # degistirilmez; yeni TDP diskte olusmus durumdadir ve
            # kullanici sorunu giderdikten sonra acabilir
            if not self._close_active_project():
                msgbox.warning(
                    self, tr.WARNING,
                    tr.NEW_PROJECT_NOT_OPENED.format(str(tdp_path))
                )
                return

            self._project.adopt(new_project)
            self._project.modified = False

            # Referanstan eklenen ayetler için ignores ayarla
            for ayah in settings["ayahs"]:
                show_only_in = ayah.get("show_only_in")
                if show_only_in:
                    # Bu ayeti sadece belirtilen tefsirlerde göster
                    # Diğer tüm tefsirlerde ignore et
                    for tafsir_id in settings["tafsirs"]:
                        if tafsir_id not in show_only_in:
                            self._project.set_ignore(
                                tafsir_id,
                                ayah["surah"],
                                [ayah["ayah"]]
                            )

            # Elle secilen kapagi proje dizinine kopyala
            custom_cover = settings.get("custom_cover_path")
            if settings["cover_type"] == "custom" and custom_cover:
                try:
                    self._project.set_custom_cover(Path(custom_cover))
                except (RuntimeError, OSError) as e:
                    msgbox.warning(self, tr.WARNING, str(e))

            # Ignores varsa kaydet; hata pencereyi kapatmaz, proje
            # degismis olarak kalir ve kullanici yeniden kaydedebilir
            if self._project.modified:
                self._try_save_project()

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

            # Panelleri sifirla ve proje calisma alanina gec
            self._reader_area.clear_all_tabs()
            self._reader_area.apply_settings(1, "horizontal")
            self._update_panel_menus(1, "horizontal")
            self._tree_panel.update_tree(self._project.data)
            cover_path = self._get_cover_path()
            self._reader_area.show_welcome(settings["name"], cover_path)
            self._show_project_workspace()

            self.setWindowTitle(
                f"{tr.APP_NAME} - {settings['name']}"
            )
            self.statusBar().showMessage(tr.STATUS_READY)

            # Arka plan indirme başlat
            self._start_background_download(
                settings["ayahs"], settings["tafsirs"]
            )

    def _quick_doc(self):
        """Proje oluşturmadan hızlı döküman oluştur."""
        wizard = QuickDocWizard(
            self._surahs_config, self._tefsirs_config,
            self._cache, self._sources_config,
            self._download_manager, self
        )

        if wizard.exec() != QuickDocWizard.DialogCode.Accepted:
            return

        settings = wizard.get_quick_doc_settings()
        formats = settings["formats"]
        save_dir = Path(settings["save_dir"])
        doc_name = settings["name"]

        tmp_dir = None
        try:
            import tempfile
            from PyQt6.QtWidgets import QProgressDialog, QApplication
            from src.core.project import Project, DEFAULT_TDP
            from src.core.exporter import ExportManager
            from src.utils.cover_generator import generate_cover

            # Bellekte geçici proje oluştur
            temp_project = Project()
            temp_project.data = json.loads(json.dumps(DEFAULT_TDP))
            temp_project.data["name"] = doc_name
            temp_project.data["description"] = settings["description"]
            temp_project.data["ayahs"] = settings["ayahs"]
            temp_project.data["tafsirs"] = settings["tafsirs"]
            temp_project.data["tafsir_order"] = list(settings["tafsirs"])
            temp_project.data["grouping_mode"] = settings["grouping_mode"]
            temp_project.data["ignores"] = {}

            # Referanstan eklenen ayetler için ignores ayarla
            for ayah in settings["ayahs"]:
                show_only_in = ayah.get("show_only_in")
                if show_only_in:
                    for tafsir_id in settings["tafsirs"]:
                        if tafsir_id not in show_only_in:
                            temp_project.set_ignore(
                                tafsir_id,
                                ayah["surah"],
                                [ayah["ayah"]]
                            )

            # Kapak oluştur (geçici dizine)
            cover_path = None
            try:
                cover_template = get_resource_path("resources/cover.png")
                tmp_dir = Path(tempfile.mkdtemp())
                cover_path = tmp_dir / "cover.png"
                generate_cover(
                    cover_template, cover_path,
                    doc_name, settings["description"]
                )
            except Exception:
                cover_path = None

            # İçerik listesi oluştur (tüm formatlar için ortak)
            export_manager = ExportManager(temp_project, self._cache)
            content_list = export_manager.build_ordered_content(
                self._tefsirs_config, self._surahs_config
            )

            # Progress
            progress = QProgressDialog(
                tr.QUICK_DOC_EXPORTING.format(
                    ", ".join(f.upper() for f in formats)
                ),
                "", 0, 0, self
            )
            progress.setWindowTitle(tr.QUICK_DOC_TITLE)
            progress.setWindowModality(Qt.WindowModality.WindowModal)
            progress.setCancelButton(None)
            progress.setMinimumDuration(0)
            progress.show()
            QApplication.processEvents()

            # Seçilen her format için export yap
            last_output = None
            for fmt in formats:
                if fmt == "epub":
                    from src.exporters.epub_exporter import EpubExporter
                    exporter = EpubExporter()
                elif fmt == "pdf":
                    from src.exporters.pdf_exporter import PdfExporter
                    exporter = PdfExporter()
                elif fmt == "html":
                    from src.exporters.html_exporter import HtmlExporter
                    exporter = HtmlExporter()
                else:
                    continue

                # Serbest doküman adı yol ayıracı ya da ".." içerebilir;
                # hedef her zaman seçilen dizinin içinde kalmalı ve
                # mevcut bir dosyanın üzerine sessizce yazmamalı
                output_file = unique_output_path(
                    safe_output_path(save_dir, doc_name, f".{fmt}")
                )

                progress.setLabelText(
                    tr.QUICK_DOC_EXPORTING.format(fmt.upper())
                )
                QApplication.processEvents()

                success = exporter.export(
                    temp_project, output_file,
                    content_list=content_list,
                    cover_path=cover_path
                )

                if success:
                    last_output = output_file

            progress.close()

            # Dosya yöneticisini aç (son oluşturulan dosyanın dizini)
            if last_output:
                open_file_manager(last_output)

        except OutputFileLockedError as e:
            from src.gui import msgbox
            msgbox.warning(self, tr.EXPORT_TITLE, str(e))
        except Exception as e:
            from src.gui import msgbox
            msgbox.warning(
                self, tr.ERROR,
                tr.QUICK_DOC_ERROR.format(str(e))
            )
        finally:
            # Geçici kapak dizini hata yollarında da temizlenir
            if tmp_dir is not None:
                import shutil
                shutil.rmtree(tmp_dir, ignore_errors=True)

    def _open_project(self):
        """Proje dosyasi ac."""
        path, _ = QFileDialog.getOpenFileName(
            self, tr.MENU_OPEN_PROJECT,
            str(Path.home()),
            "Tefsir Defteri Projesi (*.tdp)"
        )
        if path:
            self._open_project_file(path)

    def _open_project_file(self, path: str):
        """Belirtilen proje dosyasini ac."""
        # Hedef dosya once ayri bir nesnede tamamen dogrulanir; boylece
        # bozuk ya da okunamayan bir TDP yuzunden acik proje kapatilmis
        # olmaz
        candidate = Project()
        try:
            candidate.open(Path(path))
        except Exception as e:
            msgbox.warning(
                self, tr.APP_NAME,
                tr.ERR_PROJECT_LOAD.format(str(e))
            )
            return

        # Acik proje guvenle kaydedilip kapanmadan gecis yapilmaz
        if not self._close_active_project():
            return

        try:
            # Panelleri 1'e sifirla, proje acilinca TDP'den ayarlanacak
            self._reader_area.clear_all_tabs()
            self._reader_area.apply_settings(1, "horizontal")

            self._project.adopt(candidate)
            self._project.modified = False
            add_recent_project(self._project.name, path)
            self._update_recent_menu()
            self._tree_panel.update_tree(self._project.data)
            self._ensure_cover_exists()
            cover_path = self._get_cover_path()

            # Kaydedilmis panel ayarlari ve sekmeleri geri yukle
            self._restore_tabs()

            # Eger restore_tabs hosgeldin gostermediyse, goster
            for panel in self._reader_area.get_all_panels():
                if panel.tab_count == 0:
                    panel.show_welcome(self._project.name, cover_path)

            # Arka plan indirme başlat
            self._start_background_download(
                self._project.data.get("ayahs", []),
                self._project.data.get("tafsirs", [])
            )

            self._show_project_workspace()
            self.setWindowTitle(
                f"{tr.APP_NAME} - {self._project.name}"
            )
            self.statusBar().showMessage(tr.STATUS_READY)
            if getattr(self._project, "read_only", False):
                msgbox.warning(self, tr.WARNING, tr.ERR_PROJECT_NEWER_SCHEMA)
        except Exception as e:
            msgbox.warning(
                self, tr.APP_NAME,
                tr.ERR_PROJECT_LOAD.format(str(e))
            )

    def _save_project(self):
        """Projeyi kaydet."""
        if self._project.is_open:
            self._save_ui_state()
            if self._try_save_project():
                self.statusBar().showMessage(tr.STATUS_READY)

    def _close_project(self):
        """Projeyi kapat.

        Kayit basarisiz olursa proje acik kalir; degisiklikler kaybolmaz.
        """
        if not self._close_active_project():
            return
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

        # Eksikse indir
        if not self._cache.is_cached(
            source_id, surah, source_tefsir_id, ayah
        ):
            from PyQt6.QtWidgets import QApplication
            QApplication.setOverrideCursor(
                Qt.CursorShape.WaitCursor
            )
            try:
                self._download_manager.download_ayah(
                    source_id, source_tefsir_id, surah, ayah
                )
            finally:
                QApplication.restoreOverrideCursor()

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

    def _restore_tabs(self):
        """Kaydedilmis sekmeleri geri yukle.

        Bayrak try/finally ile yonetilir; erken donus ya da istisna
        durumunda _restoring_state takili kalirsa panel durumu bir daha
        hic kaydedilmez.
        """
        self._restoring_state = True
        try:
            self._restore_tabs_inner()
        finally:
            self._restoring_state = False

    def _restore_tabs_inner(self):
        """Sekme geri yukleme govdesi."""
        ui_state = self._project.data.get("ui_state", {})
        saved_panels = ui_state.get("panels", [])

        if not saved_panels:
            return

        # Panel sayisi ve yonu TDP'den alinir (proje bazli ayar)
        panel_count = len(saved_panels)
        orientation = saved_panels[0].get("orientation", "horizontal")
        self._reader_area.apply_settings(panel_count, orientation)
        self._update_panel_menus(panel_count, orientation)

        # Her panel icin sekmeleri yukle
        for panel_idx, saved_panel in enumerate(saved_panels):
            panel = self._reader_area.get_panel(panel_idx)
            if not panel:
                continue

            tabs = saved_panel.get("tabs", [])

            if not tabs:
                continue

            active_idx = 0

            for i, tab in enumerate(tabs):
                surah = tab.get("surah")
                ayah = tab.get("ayah")
                tafsir_id = tab.get("tafsir_id")

                if surah is None or ayah is None or not tafsir_id:
                    continue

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
                content = self._cache.get_cached_content(
                    source_id, surah, source_tefsir_id, ayah
                )

                # Ilk sekme welcome sekmesinin yerini alir,
                # sonrakiler yeni sekme olarak acilir
                panel.open_content(
                    surah, ayah, tafsir_id, title, content,
                    new_tab=(i > 0)
                )

                if tab.get("active", False):
                    active_idx = i

            # Aktif sekmeyi ayarla
            if panel.tab_count > 0:
                panel._tab_widget.setCurrentIndex(
                    min(active_idx, panel.tab_count - 1)
                )

        # Treeview genisletme durumunu geri yukle
        expanded = ui_state.get("expanded_nodes", [])
        if expanded:
            self._tree_panel.restore_expanded_keys(expanded)

    def _save_ui_state(self):
        """Panel durumunu TDP'ye kaydet."""
        if self._project.is_open and not self._restoring_state:
            import json
            before = json.dumps(
                self._project.data.get("ui_state"), sort_keys=True
            )
            was_modified = self._project.modified
            panels = self._reader_area.get_all_panel_states()
            self._project.update_ui_state(panels)
            # Treeview genisletme durumunu kaydet
            self._project.data["ui_state"]["expanded_nodes"] = (
                self._tree_panel.get_expanded_keys()
            )
            # Arayuz durumu degismediyse proje degismis sayilmaz; yoksa
            # yalniz pencereyi kapatmak bile diske yazip baska bir
            # pencerenin kaydini ezebilir
            after = json.dumps(
                self._project.data.get("ui_state"), sort_keys=True
            )
            self._project.modified = was_modified or before != after
            # Menu isaretlerini guncelle
            self._update_panel_menus(
                self._reader_area.panel_count,
                self._reader_area.panel_orientation
            )

    # --- Dialog islemleri ---

    def _show_tafsir_manager(self):
        """Tefsir ekle/cikar dialogunu goster."""
        if not self._project.is_open:
            msgbox.warning(self, tr.APP_NAME, tr.ERR_NO_PROJECT)
            return

        dialog = TafsirManagerDialog(
            self._tefsirs_config,
            self._project.data.get("tafsirs", []),
            self._project.data.get("tafsir_order", []),
            self._sources_config,
            self
        )

        if dialog.exec() == TafsirManagerDialog.DialogCode.Accepted:
            added = dialog.get_added()
            removed = dialog.get_removed()
            new_order = dialog.get_selected()

            if added:
                self._project.add_tafsirs(added)
            if removed:
                self._project.remove_tafsirs(removed)

            # Yeni sirayi kaydet
            self._project.data["tafsir_order"] = new_order
            self._project.modified = True

            self._tree_panel.update_tree(self._project.data)

            # Eklenen tefsirler icin eksik ayetleri indir
            if added:
                self._download_missing_content(
                    ayahs=self._project.data.get("ayahs", []),
                    tafsirs=added
                )

    def _show_ayah_manager(self):
        """Ayet ekle/cikar dialogunu goster."""
        if not self._project.is_open:
            msgbox.warning(self, tr.APP_NAME, tr.ERR_NO_PROJECT)
            return

        dialog = AyahManagerDialog(
            self._surahs_config,
            self._project.data.get("ayahs", []),
            self._project.data.get("ignores", {}),
            self._tefsirs_config,
            self
        )

        if dialog.exec() == AyahManagerDialog.DialogCode.Accepted:
            old_ayahs = self._project.data.get("ayahs", [])
            selected = dialog.get_selected_ayahs()
            self._project.data["ayahs"] = selected
            self._project.modified = True

            # Geri alinan yoksaymalari projeden kaldir
            removed_ignores = dialog.get_removed_ignores()
            if removed_ignores:
                self._remove_ignores(removed_ignores)

            self._tree_panel.update_tree(self._project.data)

            # Yeni eklenen ayetleri bul
            old_set = {(a["surah"], a["ayah"]) for a in old_ayahs}
            new_ayahs = [
                a for a in selected
                if (a["surah"], a["ayah"]) not in old_set
            ]

            # Yeni ayetler icin eksik tefsirleri indir
            if new_ayahs:
                self._download_missing_content(
                    ayahs=new_ayahs,
                    tafsirs=self._project.data.get("tafsirs", [])
                )

    def _show_project_settings(self):
        """Proje ayarlari dialogunu goster."""
        if not self._project.is_open:
            msgbox.warning(self, tr.APP_NAME, tr.ERR_NO_PROJECT)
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

    def _rebind_cache(self, cache_dir: Path) -> bool:
        """Onbellek dizini degistiginde tum tuketicileri yeniden bagla.

        Once calisan arka plan indirmesi durdurulup beklenir; aksi
        halde eski yolu yeniden olusturup oraya yazmayi surdurur.
        Bekleme basarisiz olursa hicbir sey degistirilmez: yarim
        yeniden baglama, eski worker'i eski dizine yazmaya devam
        ettirirken okumayi yeni dizine kaydirir. Bekleme basariliysa
        indirme, arka plan indirme ve disa aktarma ayni CacheManager
        nesnesine baglanir.

        Returns: yeniden baglama yapildiysa True
        """
        if not self._bg_download_manager.cancel_and_wait():
            msgbox.warning(self, tr.WARNING, tr.CACHE_BUSY_ERROR)
            return False

        new_cache = CacheManager(cache_dir)
        new_download_manager = DownloadManager(
            new_cache, self._sources_config, self._surahs_config
        )
        if not self._bg_download_manager.set_download_manager(
            new_download_manager
        ):
            msgbox.warning(self, tr.WARNING, tr.CACHE_BUSY_ERROR)
            return False

        self._cache = new_cache
        self._download_manager = new_download_manager
        self._export_manager.cache = self._cache

        if self._download_status_widget is not None:
            self._download_status_widget.setVisible(False)
        return True

    def _show_settings(self):
        """Uygulama ayarlari dialogunu goster."""
        dialog = SettingsDialog(self)

        if dialog.exec() == SettingsDialog.DialogCode.Accepted:
            self._settings = dialog.get_settings()

            # Yerel kaynak eklendi ya da silindiyse listeler tazelenir
            if dialog.local_sources_changed:
                self._load_configs()
                self._show_config_warnings()

            # Tema
            theme = self._settings.get("theme", "dark")
            self._set_theme(theme)
            self._update_theme_menu(theme)

            # Onbellek dizini degistiyse guncelle
            new_cache_dir = self._settings.get("cache_dir", "")
            if new_cache_dir and str(self._cache.cache_dir) != new_cache_dir:
                if not self._rebind_cache(Path(new_cache_dir)):
                    # Baglama yapilamadi; kayitli ayar ile calisan dizin
                    # ayrismasin diye ayar eski degerine dondurulur
                    old_dir = str(self._cache.cache_dir)
                    self._settings["cache_dir"] = old_dir
                    s = load_settings()
                    s["cache_dir"] = old_dir
                    save_settings(s)

            # Varsayilan arama kelimesi degistiyse acik proje yeniden taranir
            if dialog.crossref_keywords_changed and self._project.is_open:
                self._on_crossref_keywords_changed()

            # Panel ayarlari proje bazli - settings dialog'dan etkilenmez

    # --- Guncelleme ---

    def _schedule_update_check(self):
        """Acilista, yalnizca kendini guncelleyebilen pakette denetle.

        Microsoft Store ve Flatpak kendi guncelleme yoluna sahiptir;
        kaynaktan kurulumda kullanici git ile gunceller. Denetim pencere gorundukten birkac
        saniye sonra baslar ki acilis gecikmesin.
        """
        from src.core.updater import is_windows_bundle
        if not is_windows_bundle():
            return
        if not self._settings.get("check_updates", True):
            return
        QTimer.singleShot(4000, lambda: self._check_updates(silent=True))

    def _check_updates(self, silent: bool = False):
        """Son surumu arka planda sor; sonucu _on_update_checked isler."""
        from src.utils.windows_package import is_msix_package
        if is_msix_package():
            return
        from src.gui.update_dialog import UpdateCheckWorker
        if getattr(self, "_update_worker", None) is not None \
                and self._update_worker.isRunning():
            return
        self._update_worker = UpdateCheckWorker(self)
        self._update_worker.finished_check.connect(
            lambda info: self._on_update_checked(info, silent)
        )
        self._update_worker.failed.connect(
            lambda msg: self._on_update_check_failed(msg, silent)
        )
        self._update_worker.start()

    def _on_update_checked(self, info, silent: bool):
        from src.gui.update_dialog import run_update_flow
        if info is None and silent:
            return
        if run_update_flow(self, info, silent=silent):
            # Kurulum basladi; dosyalari serbest birakmak icin kapan
            self.close()

    def _on_update_check_failed(self, message: str, silent: bool):
        if silent:
            return
        msgbox.warning(
            self, tr.UPDATE_TITLE, tr.UPDATE_CHECK_FAILED.format(message)
        )

    def _show_about(self):
        """Hakkinda dialogunu goster."""
        msgbox.about(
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

    def _ignore_ayah_except(self, tafsir_id: str, surah: int, ayah: int):
        """Ayeti belirtilen tefsir disindaki tum tefsirlerde yoksay."""
        if self._project.is_open:
            for tid in self._project.data.get("tafsir_order", []):
                if tid != tafsir_id:
                    self._project.set_ignore(tid, surah, ayahs=[ayah])
            self._tree_panel.update_tree(self._project.data)

    def _remove_ignores(self, removed_list: list):
        """Yoksaymalari kaldir."""
        ignores = self._project.data.get("ignores", {})

        for item in removed_list:
            tafsir_id = item.get("tafsir_id")
            surah = item.get("surah")
            item_type = item.get("type")

            if not tafsir_id or tafsir_id not in ignores:
                continue

            surah_key = str(surah)
            if surah_key not in ignores[tafsir_id]:
                continue

            if item_type == "whole":
                # Tum sure yoksaymasi kaldirildi
                del ignores[tafsir_id][surah_key]
            elif item_type == "ayah":
                ayah = item.get("ayah")
                ayah_str = str(ayah)
                value = ignores[tafsir_id][surah_key]
                if isinstance(value, list) and ayah_str in value:
                    value.remove(ayah_str)
                    if not value:
                        del ignores[tafsir_id][surah_key]

            # Bos tefsir ignore'unu temizle
            if not ignores[tafsir_id]:
                del ignores[tafsir_id]

        self._project.data["ignores"] = ignores
        self._project.modified = True

    def _on_open_in_new_tab(self, surah: int, ayah: int, tafsir_id: str):
        """Icerigi yeni sekmede ac."""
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
        content = self._cache.get_cached_content(
            source_id, surah, source_tefsir_id, ayah
        )

        panel = self._reader_area.get_active_panel()
        panel.open_content(surah, ayah, tafsir_id, title, content,
                           new_tab=True)

    def _on_tree_item_dropped(self, panel, surah: int, ayah: int,
                              tafsir_id: str):
        """Agactan panele birakildiginda icerik ac."""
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

        # Eksikse indir
        if not self._cache.is_cached(
            source_id, surah, source_tefsir_id, ayah
        ):
            from PyQt6.QtWidgets import QApplication
            QApplication.setOverrideCursor(
                Qt.CursorShape.WaitCursor
            )
            try:
                self._download_manager.download_ayah(
                    source_id, source_tefsir_id, surah, ayah
                )
            finally:
                QApplication.restoreOverrideCursor()

        content = self._cache.get_cached_content(
            source_id, surah, source_tefsir_id, ayah
        )

        panel.open_content(surah, ayah, tafsir_id, title, content,
                           new_tab=True)

    def _download_missing_content(self, ayahs: list, tafsirs: list):
        """Eksik icerikler icin arka plan indirme baslat."""
        items = self._download_manager.prepare_download_list(
            ayahs, tafsirs, self._tefsirs_config
        )

        if not items:
            return

        # Eger aktif bir indirme varsa, kuyruga ekle
        if self._bg_download_manager.is_active():
            self._bg_download_manager.add_to_queue(items)
            # Status bar widget'i goster
            self._download_status_widget.setVisible(True)
        else:
            # Yeni indirme baslat
            self._download_status_widget.setVisible(True)
            if not self._bg_download_manager.start_download(items):
                self._warn_download_not_started()

    def _remove_ayah(self, surah: int, ayah: int):
        """Ayeti projeden cikar."""
        if self._project.is_open:
            ayahs = self._project.data.get("ayahs", [])
            self._project.data["ayahs"] = [
                a for a in ayahs
                if not (a["surah"] == surah and a["ayah"] == ayah)
            ]
            self._project.modified = True
            self._tree_panel.update_tree(self._project.data)

    def _remove_surah(self, surah: int):
        """Sureyi projeden cikar."""
        if self._project.is_open:
            ayahs = self._project.data.get("ayahs", [])
            self._project.data["ayahs"] = [
                a for a in ayahs
                if a["surah"] != surah
            ]
            self._project.modified = True
            self._tree_panel.update_tree(self._project.data)

    def _is_tafsir_not_found(self, tafsir_id: str,
                             surah: int, ayah: int) -> bool:
        """Tefsirin bu ayet icin mevcut olmadigini kontrol et."""
        tafsir_info = self._tefsirs_config.get(tafsir_id, {})
        source_id = tafsir_info.get("source_id")
        source_tefsir_id = tafsir_info.get("source_tefsir_id")
        if not source_id or not source_tefsir_id:
            return False
        return self._cache.is_not_found(
            source_id, surah, source_tefsir_id, ayah
        )

    def _get_source_url(self, surah: int, ayah: int,
                        tafsir_id: str) -> str:
        """Tefsir ID'sinden kaynak URL'sini olustur."""
        tafsir_info = self._tefsirs_config.get(tafsir_id, {})
        if not tafsir_info:
            return ""
        source_id = tafsir_info.get("source_id")
        source_tefsir_id = tafsir_info.get("source_tefsir_id")
        if not source_id or not source_tefsir_id:
            return ""
        source_config = self._sources_config.get(source_id)
        if not source_config:
            return ""

        source_type = source_config.get("source_type", "html")

        # Sayfa tabanlı kaynaklar (tahavi.com vb.): sure slug URL'si
        if source_type == "page_based":
            url_template = source_config.get("url_template", "")
            if url_template:
                slug = DownloadManager.make_slug_for_surah(
                    surah, self._surahs_config
                )
                if slug:
                    return url_template.format(slug=slug)
            return ""

        # Diyanet: sure tefsir sayfasına yönlendir
        if source_type == "diyanet":
            return f"https://kuran.diyanet.gov.tr/tefsir/sure/{surah}"

        # Bolumlu JSON kaynak (Tefsir Kutuphanesi): indirme adresi JSON
        # dosyasidir; okura kitabin sayfasi acilir
        if source_type == "section_json":
            page = source_config.get("page_url_pattern", "")
            slug = (source_config.get("book_slugs") or {}).get(
                str(source_tefsir_id), str(source_tefsir_id)
            )
            return page.format(tefsir_no=slug) if page else ""

        # Standart URL pattern
        pattern = source_config.get("url_pattern", "")
        if not pattern:
            return ""
        try:
            tefsir_no = int(source_tefsir_id)
        except (ValueError, TypeError):
            tefsir_no = source_tefsir_id
        try:
            return pattern.format(
                tefsir_no=tefsir_no,
                sure_no=surah,
                ayet_no=ayah
            )
        except (ValueError, KeyError):
            return ""

    def _view_source_page(self, surah: int, ayah: int, tafsir_id: str):
        """Kaynaktaki sayfayi varsayilan tarayicida ac."""
        import webbrowser
        url = self._get_source_url(surah, ayah, tafsir_id)
        # Windows'ta webbrowser.open os.startfile'a düşebilir; yalnız
        # web adresleri açılır (file:, yerel yol, özel şema açılmaz)
        if url and is_web_url(url):
            webbrowser.open(url)

    def _redownload_ayah(self, surah: int, ayah: int, tafsir_id: str):
        """Onbellekteki dosyayi silip yeniden indir."""
        tafsir_info = self._tefsirs_config.get(tafsir_id, {})
        source_id = tafsir_info.get("source_id")
        source_tefsir_id = tafsir_info.get("source_tefsir_id")
        if not source_id or not source_tefsir_id:
            return

        # Eski kopya silinmez, kenara alinir; yeni metin inmezse
        # (ag hatasi, iptal) geri konur
        stashed = self._cache.stash_cached(
            source_id, surah, source_tefsir_id, ayah
        )

        # Yeniden indir
        items = [{
            "source_id": source_id,
            "tefsir_id": source_tefsir_id,
            "surah": surah,
            "ayah": ayah,
            "tafsir_name": tafsir_info.get("name", tafsir_id)
        }]
        dialog = DownloadDialog(self._download_manager, items, self)
        try:
            dialog.exec()
        finally:
            self._cache.restore_stashed(stashed)

    def _restore_pending_stashes(self, status: str = None):
        """Toplu yeniden indirme bitince inmeyen metinleri geri koy."""
        terminal = {"completed", "completed_with_errors", "error",
                    "cancelled", "all_cached"}
        if status is not None and status not in terminal:
            return
        pending = getattr(self, "_pending_stashes", None)
        if not pending:
            return
        self._pending_stashes = []
        self._cache.restore_stashed(pending)

    def _redownload_all_project(self):
        """Projedeki tüm tefsirlerin önbelleğini silip yeniden indir."""
        if not self._project.is_open:
            return

        ayahs = self._project.data.get("ayahs", [])
        tafsirs = self._project.data.get("tafsirs", [])

        if not ayahs or not tafsirs:
            return

        reply = QMessageBox.question(
            self,
            tr.REDOWNLOAD_ALL_TITLE,
            tr.REDOWNLOAD_ALL_CONFIRM,
            QMessageBox.StandardButton.Yes | QMessageBox.StandardButton.No,
            QMessageBox.StandardButton.No
        )
        if reply != QMessageBox.StandardButton.Yes:
            return

        # Tüm proje önbelleği kenara alınır; indirme bitince inmeyen
        # metinler geri konur (bkz. _restore_pending_stashes)
        self._restore_pending_stashes()
        stashed = []
        for tafsir_id in tafsirs:
            tafsir_info = self._tefsirs_config.get(tafsir_id, {})
            source_id = tafsir_info.get("source_id")
            source_tefsir_id = tafsir_info.get("source_tefsir_id")
            if not source_id or not source_tefsir_id:
                continue
            for ayah in ayahs:
                stashed.extend(self._cache.stash_cached(
                    source_id, ayah["surah"], source_tefsir_id, ayah["ayah"]
                ))
        self._pending_stashes = stashed

        # Arka planda yeniden indir
        self._start_background_download(ayahs, tafsirs)

    def _ensure_cover_exists(self):
        """Kapak dosyasi yoksa otomatik olustur."""
        if not self._project.is_open or not self._project.project_dir:
            return

        cover_settings = self._project.data.get("cover_settings", {})
        if cover_settings.get("type") == "none":
            return
        if cover_settings.get("type") == "custom":
            if self._project.cover_path():
                return

        auto_cover = self._project.project_dir / "auto_cover.png"
        # Gecerli bir kapak yoksa (symlink, bozuk dosya ya da hic yok)
        # yeniden uretilir
        if not self._project.cover_path():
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

        # Proje dizinine kapsamlanmis merkezi cozucu
        cover = self._project.cover_path()
        if cover:
            return str(cover)

        # Fallback: sablon kapak
        template = get_resource_path("resources/cover.png")
        if template.exists():
            return str(template)

        return ""

    # --- Cache ve export ---

    def _get_download_items(self) -> list:
        """Projenin ihtiyac duydugu tum indirme oge listesini dondur."""
        return self._download_manager.prepare_download_list(
            self._project.data.get("ayahs", []),
            self._project.data.get("tafsirs", []),
            self._tefsirs_config
        )

    def _make_crossref_detector(self):
        """Uygulama ayarindaki kaynak kelimeleriyle dedektor kur."""
        app_keywords = self._settings.get("crossref_keywords")
        return CrossRefDetector(
            self._cache, self._tefsirs_config, self._sources_config,
            app_keywords if isinstance(app_keywords, dict) else None,
        )

    def _detect_crossrefs(self):
        """Capraz referans tespit dialogunu ac."""
        if not self._project.is_open:
            msgbox.warning(self, tr.APP_NAME, tr.ERR_NO_PROJECT)
            return

        detector = self._make_crossref_detector()
        dialog = CrossRefDialog(
            self._project, detector, self._surahs_config, self,
            initial_results=self._crossref_results,
        )
        dialog.results_changed.connect(self._on_crossref_results_changed)
        dialog.exec()
        # Kelime degisti ama pencerede yeni kelimeyle taranmadiysa
        if dialog.needs_rescan:
            self._on_crossref_keywords_changed()
        # Ayet ekleme/kaldirma agaci ve sayaci etkiler
        self._tree_panel.update_tree(self._project.data)
        self._update_crossref_count()

    def _export(self, format_name: str):
        """Disa aktar."""
        if not self._project.is_open:
            msgbox.warning(self, tr.APP_NAME, tr.ERR_NO_PROJECT)
            return

        dialog = ExportDialog(
            self._project, self._export_manager,
            self._tefsirs_config, self._surahs_config,
            initial_format=format_name, parent=self
        )
        dialog.exec()

    def _delete_project(self, project_path: str):
        """Projeyi sil."""
        from src.utils.file_utils import (
            is_owned_project_dir, delete_project
        )

        # Onay al
        tdp_path = Path(project_path)
        try:
            with open(tdp_path, "r", encoding="utf-8") as f:
                data = json.load(f)
            project_name = data.get("name", "")
        except Exception:
            project_name = tdp_path.stem

        # Dizin uygulamaya ait değilse yalnızca TDP dosyası silinir
        if is_owned_project_dir(tdp_path):
            target = tdp_path.resolve().parent
        else:
            target = tdp_path.resolve()

        confirm = msgbox.question(
            self, tr.APP_NAME,
            tr.PROJECT_DELETE_CONFIRM.format(
                name=project_name, path=target
            )
        )
        if not confirm:
            return

        try:
            if tdp_path.exists():
                delete_project(tdp_path)

            # Karşılama ekranını güncelle
            self._welcome_widget.refresh_recent_projects()

            msgbox.information(self, tr.APP_NAME, tr.PROJECT_DELETED)
        except Exception as e:
            msgbox.warning(self, tr.ERROR, str(e))

    def _remove_project_from_recent(self, project_path: str):
        """Projeyi son projelerden kaldır (dosyayı silmeden)."""
        from src.utils.file_utils import remove_recent_project

        remove_recent_project(project_path)
        self._welcome_widget.refresh_recent_projects()
        msgbox.information(self, tr.APP_NAME, tr.PROJECT_REMOVED_FROM_RECENT)

    def _export_project_quick(self, project_path: str, format_name: str):
        """Hızlı döküman çıktısı al (projeyi açmadan)."""
        from PyQt6.QtWidgets import QApplication, QProgressDialog
        from PyQt6.QtCore import Qt

        try:
            # Projeyi geçici olarak aç
            temp_project = Project()
            temp_project.open(Path(project_path))

            # Progress dialog oluştur
            progress = QProgressDialog(
                tr.EXPORT_STEP_PROCESSING,
                "",  # İptal butonu yok
                0, 0,  # Belirsiz progress (indeterminate)
                self
            )
            progress.setWindowTitle(tr.EXPORT_TITLE)
            progress.setWindowModality(Qt.WindowModality.WindowModal)
            progress.setCancelButton(None)  # İptal butonu kaldır
            progress.setMinimumDuration(0)  # Hemen göster
            progress.show()
            QApplication.processEvents()

            # Export yap
            try:
                output_dir = project_exports_dir(temp_project.project_dir)

                # Çıktı dosya yolunu oluştur
                project_name = temp_project.data.get("name", "export")
                if format_name == "epub":
                    from src.exporters.epub_exporter import EpubExporter
                    exporter = EpubExporter()
                elif format_name == "pdf":
                    from src.exporters.pdf_exporter import PdfExporter
                    exporter = PdfExporter()
                elif format_name == "html":
                    from src.exporters.html_exporter import HtmlExporter
                    exporter = HtmlExporter()
                else:
                    raise ValueError(f"Bilinmeyen format: {format_name}")

                output_file = safe_output_path(
                    output_dir, project_name, exporter.file_extension,
                    fallback=Path(temp_project.project_dir).name,
                )

                # Kapak yolu (proje dizinine kapsamlanmış)
                cover_path = temp_project.cover_path()

                # İçerik listesini oluştur (ExportDialog gibi)
                export_manager = ExportManager(temp_project, self._cache)
                content_list = export_manager.build_ordered_content(
                    self._tefsirs_config,
                    self._surahs_config
                )

                # Export et (direkt exporter kullan, ExportWorker gibi)
                success = exporter.export(
                    temp_project,
                    output_file,
                    content_list=content_list,
                    cover_path=cover_path
                )

                if success:
                    # Son formatı kaydet
                    temp_project.data.setdefault(
                        "export_settings", {}
                    )["last_format"] = format_name
                    temp_project.save()

                    progress.close()
                    # Dosya yöneticisinde aç
                    open_file_manager(output_file)
                else:
                    progress.close()
                    msgbox.warning(
                        self, tr.ERROR,
                        "Export işlemi başarısız oldu."
                    )
            finally:
                progress.close()

        except OutputFileLockedError as e:
            # Cikti dosyasi baska programda acik: ileti oldugu gibi
            msgbox.warning(self, tr.EXPORT_TITLE, str(e))
        except Exception as e:
            msgbox.warning(self, tr.ERROR, str(e))

    # --- Pencere olaylari ---

    # --- Arka plan indirme metodlari ---

    def _start_background_download(self, ayahs: list, tafsirs: list):
        """Arka plan indirme baslat; ardindan capraz referans taramasi.

        Indirme basladiysa tarama indirme bitene kadar bekler.
        """
        try:
            self._start_background_download_inner(ayahs, tafsirs)
        finally:
            self._request_crossref_scan()

    # --- Arka plan capraz referans taramasi ---

    def _reset_crossref_state(self):
        """Proje kapaninca sayaci sifirla; suren taramanin sonucu atilir."""
        self._crossref_generation += 1
        self._crossref_results = []
        self._crossref_rescan_pending = False
        self._crossref_button.set_count(0)
        self._crossref_button.set_state("idle")
        self._crossref_button.setVisible(False)

    def _request_crossref_scan(self):
        """Taramayi arka planda baslat; indirme ya da tarama suruyorsa ertele."""
        if not self._project.is_open:
            return
        self._crossref_button.setVisible(True)
        if self._bg_download_manager.is_active():
            self._crossref_rescan_pending = True
            self._crossref_button.set_state("waiting")
            return
        if self._crossref_worker is not None and \
                self._crossref_worker.isRunning():
            self._crossref_rescan_pending = True
            return
        self._crossref_rescan_pending = False

        detector = self._make_crossref_detector()
        worker = CrossRefWorker(
            detector,
            [dict(a) for a in self._project.data.get("ayahs", [])],
            list(self._project.data.get("tafsirs", [])),
            self._project.crossref_keywords(),
            ignored_checker=self._project.is_ignored,
            extended_scan=False,
        )
        generation = self._crossref_generation
        worker.finished.connect(
            lambda results, g=generation: self._on_crossref_scan_finished(
                results, g
            )
        )
        self._crossref_worker = worker
        self._crossref_button.set_state("scanning")
        worker.start()

    def _on_crossref_scan_finished(self, results: list, generation: int):
        if generation != self._crossref_generation:
            # Proje degisti; eski sonuc atilir ama bekleyen tarama kosar
            if self._crossref_rescan_pending:
                self._request_crossref_scan()
            return
        self._crossref_results = list(results)
        self._crossref_button.set_state("idle")
        self._update_crossref_count()
        if self._crossref_rescan_pending:
            self._request_crossref_scan()

    def _on_crossref_keywords_changed(self):
        """Arama kelimesi degisti; eski sonuclar gecersiz, yeniden tara."""
        self._crossref_generation += 1
        self._request_crossref_scan()

    def _on_crossref_results_changed(self, results: list):
        """Pencerede yeniden tarama, yok sayma ya da ayet ekleme oldu."""
        self._crossref_results = list(results)
        self._update_crossref_count()

    def _update_crossref_count(self):
        self._crossref_button.set_count(
            self._project.unresolved_crossref_count(self._crossref_results)
        )

    def _start_background_download_inner(self, ayahs: list, tafsirs: list):
        """Arka plan indirme baslat."""
        items = self._download_manager.prepare_download_list(
            ayahs, tafsirs, self._tefsirs_config
        )

        if not items:
            return

        # Paylasilan bir TDP acildiginda indirme kendiliginden basliyor;
        # ayet x tefsir carpimi cok buyukse kapsami gosterip onay al
        if len(items) > AUTO_DOWNLOAD_CONFIRM_LIMIT:
            if not msgbox.question(
                self, tr.BG_DOWNLOAD_LARGE_TITLE,
                tr.BG_DOWNLOAD_LARGE_MESSAGE.format(
                    ayahs=len(ayahs), tafsirs=len(tafsirs),
                    items=len(items)
                )
            ):
                return

        # Widget'ı göster
        self._download_status_widget.setVisible(True)

        # İndirmeyi başlat
        if not self._bg_download_manager.start_download(items):
            self._warn_download_not_started()
            return

        # İlk kez ise tooltip göster
        if not self._first_download_tooltip_shown:
            self._show_first_download_tooltip()
            self._first_download_tooltip_shown = True

    def _warn_download_not_started(self):
        """Onceki worker durdurulamadigi icin yeni is baslatilamadi."""
        if self._bg_download_manager.is_worker_running():
            msgbox.warning(
                self, tr.WARNING, tr.BG_DOWNLOAD_START_BLOCKED
            )

    def _on_download_progress(self, cached: int, downloaded: int,
                              remaining: int):
        """İndirme ilerlemesi güncelle."""
        self._download_status_widget.update_progress(
            cached, downloaded, remaining
        )

    def _on_download_status_changed(self, status: str):
        """İndirme durumu değişti."""
        self._download_status_widget.update_status(status)

    def _on_download_completed(self):
        """İndirme bitti (eksiksiz olmayabilir)."""
        # Inen metinlerle capraz referans taramasini yenile
        self._request_crossref_scan()
        stats = self._bg_download_manager.get_last_stats()
        incomplete = (
            bool(stats.get("cancelled"))
            or bool(stats.get("errors"))
            or bool(stats.get("not_found"))
        )

        # Detaylı dialog yalnızca iş eksiksiz bittiğinde kapatılır;
        # aksi halde kullanıcı hata sayısını göremeden pencere kaybolur.
        # Kaynakta bulunamayan tefsirler hata değildir ama belgede boş
        # görünecekleri için kullanıcının onları da görmesi gerekir.
        if self._download_detail_dialog and not incomplete:
            self._download_detail_dialog.accept()
            self._download_detail_dialog = None

    def _on_queued_export_blocked(self, cancelled: bool, errors: int):
        """İş eksik bittiğinde kuyruktaki çıktıyı kullanıcıya sor."""
        message = (
            tr.EXPORT_QUEUE_BLOCKED_CANCELLED if cancelled
            else tr.EXPORT_QUEUE_BLOCKED_ERRORS.format(errors)
        )
        if msgbox.question(
            self, tr.EXPORT_QUEUE_BLOCKED_TITLE, message
        ):
            self._bg_download_manager.run_queued_export()
        else:
            self._bg_download_manager.clear_queued_export()

    def _show_download_detail_dialog(self):
        """Detaylı indirme dialogunu göster."""
        if self._download_detail_dialog:
            # Zaten açık, öne getir
            self._download_detail_dialog.raise_()
            self._download_detail_dialog.activateWindow()
            return

        # Yeni detay dialogu oluştur
        self._download_detail_dialog = BackgroundDownloadDetailDialog(
            self._bg_download_manager, self
        )

        # Dialog kapatılınca referansı temizle
        self._download_detail_dialog.finished.connect(
            lambda: setattr(self, '_download_detail_dialog', None)
        )

        self._download_detail_dialog.show()

    def _show_first_download_tooltip(self):
        """İlk kez proje açıldığında tooltip göster."""
        from PyQt6.QtWidgets import QToolTip
        from PyQt6.QtCore import QTimer, QPoint

        # Status bar widget'ının global pozisyonunu al
        widget = self._download_status_widget
        pos = widget.mapToGlobal(QPoint(0, -30))

        # Tooltip göster
        QToolTip.showText(pos, tr.BG_DOWNLOAD_FIRST_TIME_TOOLTIP)

        # 5 saniye sonra gizle
        QTimer.singleShot(5000, QToolTip.hideText)

    def _stop_background_download(self) -> bool:
        """Arka plan indirmesini durdur; worker bittiyse True dondur.

        Bekleme suresi dolarsa kapanis ertelenir: bir zamanlayici
        worker'i beklemeyi surdurur ve bitince pencere kendiliginden
        kapanir. Calisan bir QThread sahibiyle birlikte yok edilirse
        Qt sureci SIGABRT ile dusurur; bu yuzden bekleme basarisizken
        kapanis kabul edilmez.
        """
        manager = self._bg_download_manager
        if not manager.is_worker_running():
            return True

        from PyQt6.QtWidgets import QApplication

        self.statusBar().showMessage(tr.BG_DOWNLOAD_CLOSE_WAIT)
        QApplication.setOverrideCursor(Qt.CursorShape.WaitCursor)
        try:
            finished = manager.cancel_and_wait(self.CLOSE_WAIT_MSECS)
        finally:
            QApplication.restoreOverrideCursor()

        if finished:
            return True

        self._start_close_wait_timer()
        return False

    def _start_close_wait_timer(self):
        """Worker bitene kadar bekleyip kapanisi yeniden dene."""
        if self._close_wait_timer is not None:
            return

        from PyQt6.QtCore import QTimer

        self.statusBar().showMessage(tr.BG_DOWNLOAD_CLOSE_WAIT)
        self._close_wait_timer = QTimer(self)
        self._close_wait_timer.setInterval(self.CLOSE_POLL_MSECS)
        self._close_wait_timer.timeout.connect(self._poll_close_wait)
        self._close_wait_timer.start()

    def _poll_close_wait(self):
        """Zamanlayici adimi: worker bittiyse pencereyi kapat."""
        if self._bg_download_manager.is_worker_running():
            # Iptal bayragi zaten kalkti; ag istegi bitene kadar bekle
            self._bg_download_manager.cancel()
            return

        timer = self._close_wait_timer
        self._close_wait_timer = None
        if timer is not None:
            timer.stop()
            timer.deleteLater()
        self.close()

    def closeEvent(self, event):
        """Pencere kapanirken ayarlari kaydet."""
        # Arka plan indirmesi bitmeden pencere yok edilemez
        if not self._stop_background_download():
            event.ignore()
            return
        # Yarida kalan toplu yeniden indirmenin eski metinleri geri konur
        self._restore_pending_stashes()

        # Arka plan capraz referans taramasi bitmeden pencere yok edilemez
        self._crossref_rescan_pending = False
        if self._crossref_worker is not None and \
                self._crossref_worker.isRunning():
            self._crossref_worker.wait()

        # Kuyruktan başlamış dışa aktarma gizli bir ExportDialog'da
        # sürüyor olabilir; QThread çalışırken pencere yok edilirse
        # uygulama çöker. Yerel ve kısa olduğundan bitmesi beklenir.
        for dialog in self.findChildren(ExportDialog):
            worker = getattr(dialog, "_worker", None)
            if worker is not None and worker.isRunning():
                worker.wait()

        # Projeyi once kaydet; kaydedilemiyorsa kullaniciya sormadan
        # cikma. Ayar dosyasinin yazilamamasi proje kurtarma sorusunu
        # engellememeli.
        if self._project.is_open and not getattr(
                self._project, "read_only", False):
            self._save_ui_state()
            if self._project.modified:
                from src.core.project import ProjectConflictError
                try:
                    self._project.save()
                except ProjectConflictError:
                    # Hayir: diskteki (baska pencerenin) surum korunur
                    if msgbox.question(
                        self, tr.WARNING,
                        tr.PROJECT_CONFLICT_OVERWRITE.format(
                            str(self._project.path)
                        ),
                        default_no=True
                    ) and not self._force_save_on_close():
                        event.ignore()
                        return
                except (RuntimeError, OSError) as e:
                    if not msgbox.question(
                        self, tr.WARNING,
                        tr.CLOSE_SAVE_FAILED.format(str(e))
                    ):
                        event.ignore()
                        return

        # Pencere boyutlarini kaydet. Yalniz bu pencerenin degistirdigi
        # anahtarlar diskteki guncel ayarlarin uzerine yazilir; baska bir
        # pencerenin (ayarlar, sabit tefsirler) kaydettigi degerler
        # acilista okunan eski sozlukle ezilmez.
        if not self.isMaximized():
            geo = self.geometry()
            geometry = {
                "x": geo.x(), "y": geo.y(),
                "width": geo.width(), "height": geo.height(),
                "maximized": False
            }
        else:
            geometry = dict(self._settings.get("window_geometry") or {})
            geometry["maximized"] = True
        self._settings["window_geometry"] = geometry

        try:
            s = load_settings()
            s["window_geometry"] = geometry
            save_settings(s)
        except (OSError, TypeError, ValueError):
            # Ayar yazilamamasi kapanisi engellemez
            pass

        # Acilistaki surum sorgusu suruyorsa pencere yok edilmez: is
        # parcacigi sahipsiz kalir ve uygulama coker. Pencere gizlenir,
        # sorgu bitince kapanis yeniden denenir.
        worker = getattr(self, "_update_worker", None)
        if worker is not None and worker.isRunning():
            if not getattr(self, "_close_after_update_check", False):
                self._close_after_update_check = True
                worker.finished.connect(self.close)
            self.hide()
            event.ignore()
            return

        event.accept()

    def _force_save_on_close(self) -> bool:
        """Kapanista celiskili dosyanin uzerine yaz; basarisizsa sor."""
        try:
            self._project.save(force=True)
            return True
        except (RuntimeError, OSError) as e:
            return msgbox.question(
                self, tr.WARNING, tr.CLOSE_SAVE_FAILED.format(str(e))
            )
