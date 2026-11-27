"""Karsilama ekrani - uygulama acildiginda gosterilir."""

import json
from pathlib import Path

from PyQt6.QtCore import Qt, pyqtSignal, QSize
from PyQt6.QtWidgets import (
    QWidget, QVBoxLayout, QHBoxLayout, QLabel,
    QPushButton, QScrollArea, QFrame, QMenu, QSizePolicy
)
from PyQt6.QtGui import QPixmap, QFont, QAction

from src.i18n import tr
from src.utils.file_utils import (
    load_recent_projects, get_resource_path, recent_opened_local
)
from src.utils.path_utils import resolve_within
from src.core.project import MAX_COVER_BYTES, MAX_TDP_BYTES


def _safe_project_file(project_dir: Path, name: str):
    """Kapak adını proje dizini içinde çöz; dışarı çıkan yol None.

    Paylaşılan .tdp'deki `../` ya da `\\\\sunucu\\pay` yolu başka bir
    dosyayı okutamaz (Windows'ta SMB/NTLM sızıntısı da önlenir).
    """
    # Eski projeler mutlak yol saklamış olabilir; yalnız dosya adı alınır
    filename = name.replace("\\", "/").rsplit("/", 1)[-1]
    if not filename:
        return None
    resolved = resolve_within(project_dir, filename)
    if resolved is None:
        return None
    try:
        if resolved.is_symlink() or not resolved.is_file():
            return None
        if resolved.stat().st_size > MAX_COVER_BYTES:
            return None
    except OSError:
        return None
    return resolved


# Tema renkleri
_THEME_COLORS = {
    "dark": {
        "card_bg": "#181825",
        "card_border": "#313244",
        "card_hover_bg": "#28283d",
        "card_hover_border": "#45475a",
        "text": "#cdd6f4",
        "muted": "#a6adc8",
        "accent": "#89b4fa",
        "btn_primary_bg": "#89b4fa",
        "btn_primary_text": "#1e1e2e",
    },
    "light": {
        "card_bg": "#e6e9ef",
        "card_border": "#ccd0da",
        "card_hover_bg": "#dce0e8",
        "card_hover_border": "#bcc0cc",
        "text": "#4c4f69",
        "muted": "#6c6f85",
        "accent": "#1e66f5",
        "btn_primary_bg": "#1e66f5",
        "btn_primary_text": "#eff1f5",
    },
}

# Kapak thumbnail boyutu
THUMB_W = 80
THUMB_H = 120


class ProjectCard(QPushButton):
    """Son proje karti.

    Düğme tabanlıdır: ekran okuyucular (UI Automation Invoke, NVDA
    "etkinleştir") kartı düğme olarak görür ve varsayılan eylem projeyi
    açar. Açma isteği ``open_requested`` sinyaliyle bildirilir.
    """

    open_requested = pyqtSignal(str)
    delete_requested = pyqtSignal(str)
    remove_from_recent_requested = pyqtSignal(str)
    export_requested = pyqtSignal(str, str)  # path, format

    def __init__(self, project_info: dict, theme: str = "dark",
                 parent=None):
        super().__init__(parent)
        self._path = project_info["path"]
        self._name = project_info["name"]
        self._theme = theme

        self.setCursor(Qt.CursorShape.PointingHandCursor)
        self.setFixedHeight(THUMB_H + 24)
        self.setSizePolicy(QSizePolicy.Policy.Expanding,
                           QSizePolicy.Policy.Fixed)
        self.setAutoDefault(False)
        # Fare, Boşluk ve erişilebilirlik "press" eylemi buradan geçer
        super().clicked.connect(lambda _=False: self.open_requested.emit(
            self._path))
        # Klavye ve ekran okuyucu: kart odak alır, Enter/Boşluk ile açılır
        self.setFocusPolicy(Qt.FocusPolicy.StrongFocus)
        self.setAccessibleName(tr.A11Y_PROJECT_CARD.format(self._name))
        self.setAccessibleDescription(tr.A11Y_PROJECT_CARD_DESC)
        self.setToolTip(tr.A11Y_PROJECT_CARD.format(self._name))

        layout = QHBoxLayout(self)
        layout.setContentsMargins(12, 12, 12, 12)
        layout.setSpacing(16)

        # Kapak thumbnail
        self._cover_label = QLabel()
        self._cover_label.setFixedSize(THUMB_W, THUMB_H)
        self._cover_label.setAlignment(Qt.AlignmentFlag.AlignCenter)
        self._cover_label.setScaledContents(True)
        self._load_cover(project_info["path"])
        layout.addWidget(self._cover_label)

        # Bilgi alani
        info_layout = QVBoxLayout()
        info_layout.setSpacing(4)

        name_label = QLabel(project_info["name"])
        name_font = QFont()
        name_font.setPointSize(14)
        name_font.setBold(True)
        name_label.setFont(name_font)
        info_layout.addWidget(name_label)

        # Son acilma tarihi
        last_opened = project_info.get("last_opened", "")
        if last_opened:
            date_str = recent_opened_local(last_opened)
            date_label = QLabel(tr.WELCOME_LAST_OPENED.format(date_str))
            date_label.setObjectName("muted_label")
            info_layout.addWidget(date_label)

        info_layout.addStretch()
        layout.addLayout(info_layout, 1)

        # 3 nokta menü butonu
        self._menu_btn = QPushButton("⋮")
        self._menu_btn.setObjectName("menu_btn")
        self._menu_btn.setFixedSize(32, 32)
        self._menu_btn.setCursor(Qt.CursorShape.PointingHandCursor)
        self._menu_btn.setAccessibleName(tr.A11Y_PROJECT_MENU)
        self._menu_btn.setToolTip(tr.A11Y_PROJECT_MENU)
        self._menu_btn.clicked.connect(self._show_menu)
        layout.addWidget(self._menu_btn, alignment=Qt.AlignmentFlag.AlignTop)

        self._apply_style()

    def _load_cover(self, project_path: str):
        """Proje kapak resmini yukle."""
        pixmap = None

        try:
            tdp_path = Path(project_path)
            if tdp_path.exists():
                project_dir = tdp_path.parent

                # TDP'den cover_settings oku
                if tdp_path.stat().st_size > MAX_TDP_BYTES:
                    raise ValueError("tdp too large")
                with open(tdp_path, "r", encoding="utf-8") as f:
                    data = json.load(f)
                if not isinstance(data, dict):
                    raise ValueError("tdp invalid")

                cover_settings = data.get("cover_settings", {})
                cover_type = cover_settings.get("type", "auto")

                if cover_type == "custom":
                    custom_path = cover_settings.get("custom_path")
                    if custom_path:
                        # Project.cover_path ile aynı kural: yalnız dosya
                        # adı, proje dizini içinde (../ ve UNC yolu yok)
                        cp = _safe_project_file(
                            project_dir, str(custom_path)
                        )
                        if cp is not None:
                            pixmap = QPixmap(str(cp))

                if pixmap is None:
                    auto_cover = project_dir / "auto_cover.png"
                    if auto_cover.exists():
                        pixmap = QPixmap(str(auto_cover))
        except Exception:
            pass

        # Fallback: sablon kapak
        if pixmap is None or pixmap.isNull():
            template = get_resource_path("resources/cover.png")
            if template.exists():
                pixmap = QPixmap(str(template))

        if pixmap and not pixmap.isNull():
            scaled = pixmap.scaled(
                QSize(THUMB_W, THUMB_H),
                Qt.AspectRatioMode.KeepAspectRatio,
                Qt.TransformationMode.SmoothTransformation
            )
            self._cover_label.setPixmap(scaled)

    def _apply_style(self):
        """Tema stilini uygula."""
        c = _THEME_COLORS.get(self._theme, _THEME_COLORS["dark"])
        self.setStyleSheet(f"""
            ProjectCard {{
                background-color: {c["card_bg"]};
                border: 1px solid {c["card_border"]};
                border-radius: 8px;
            }}
            ProjectCard:focus {{
                border: 2px solid {c["accent"]};
            }}
            ProjectCard:hover {{
                background-color: {c["card_hover_bg"]};
                border: 1px solid {c["card_hover_border"]};
            }}
            QLabel {{
                color: {c["text"]};
                background: transparent;
                border: none;
            }}
            QLabel#muted_label {{
                color: {c["muted"]};
                font-size: 12px;
            }}
            QPushButton#menu_btn {{
                background: transparent;
                border: none;
                color: {c["text"]};
                font-size: 20px;
                font-weight: bold;
                border-radius: 4px;
            }}
            QPushButton#menu_btn:hover {{
                background-color: {c["card_hover_border"]};
            }}
        """)

    def set_theme(self, theme: str):
        """Temayi degistir."""
        self._theme = theme
        self._apply_style()

    def _show_menu(self):
        """3 nokta menüyü göster."""
        menu = QMenu(self)

        # Projeyi sil
        delete_action = QAction(tr.PROJECT_MENU_DELETE, self)
        delete_action.triggered.connect(
            lambda: self.delete_requested.emit(self._path)
        )
        menu.addAction(delete_action)

        # Son projelerden kaldır
        remove_action = QAction(tr.PROJECT_MENU_REMOVE_FROM_RECENT, self)
        remove_action.triggered.connect(
            lambda: self.remove_from_recent_requested.emit(self._path)
        )
        menu.addAction(remove_action)

        menu.addSeparator()

        # EPUB çıktı
        epub_action = QAction(tr.PROJECT_MENU_EXPORT_EPUB, self)
        epub_action.triggered.connect(
            lambda: self.export_requested.emit(self._path, "epub")
        )
        menu.addAction(epub_action)

        # PDF çıktı
        pdf_action = QAction(tr.PROJECT_MENU_EXPORT_PDF, self)
        pdf_action.triggered.connect(
            lambda: self.export_requested.emit(self._path, "pdf")
        )
        menu.addAction(pdf_action)

        # HTML çıktı
        html_action = QAction(tr.PROJECT_MENU_EXPORT_HTML, self)
        html_action.triggered.connect(
            lambda: self.export_requested.emit(self._path, "html")
        )
        menu.addAction(html_action)

        # Menüyü buton altında göster
        menu.exec(self._menu_btn.mapToGlobal(
            self._menu_btn.rect().bottomLeft()
        ))

    def keyPressEvent(self, event):
        if event.key() in (Qt.Key.Key_Return, Qt.Key.Key_Enter):
            self.click()
            event.accept()
            return
        if event.key() == Qt.Key.Key_Menu:
            self._show_menu()
            event.accept()
            return
        super().keyPressEvent(event)



class WelcomeWidget(QWidget):
    """Uygulama karsilama ekrani."""

    new_project_requested = pyqtSignal()
    open_project_requested = pyqtSignal()
    quick_doc_requested = pyqtSignal()
    recent_project_selected = pyqtSignal(str)
    project_delete_requested = pyqtSignal(str)
    project_remove_from_recent_requested = pyqtSignal(str)
    project_export_requested = pyqtSignal(str, str)  # path, format

    def __init__(self, theme: str = "dark", parent=None):
        super().__init__(parent)
        self._theme = theme
        self._cards = []

        self._setup_ui()
        self.refresh_recent_projects()

    def _setup_ui(self):
        """Arayuzu olustur."""
        outer_layout = QVBoxLayout(self)
        outer_layout.setContentsMargins(0, 0, 0, 0)

        # Icerik ortalamak icin ic widget
        content = QWidget()
        content_layout = QVBoxLayout(content)
        content_layout.setContentsMargins(60, 40, 60, 40)
        content_layout.setSpacing(8)

        # Baslik
        title_label = QLabel(tr.WELCOME_TITLE)
        title_font = QFont()
        title_font.setPointSize(22)
        title_font.setBold(True)
        title_label.setFont(title_font)
        content_layout.addWidget(title_label)

        # Alt baslik
        subtitle_label = QLabel(tr.WELCOME_SUBTITLE)
        subtitle_label.setObjectName("subtitle")
        content_layout.addWidget(subtitle_label)

        content_layout.addSpacing(20)

        # Butonlar
        btn_layout = QHBoxLayout()
        btn_layout.setSpacing(12)

        self._new_btn = QPushButton(tr.WELCOME_NEW_PROJECT)
        self._new_btn.setObjectName("primary_btn")
        self._new_btn.setMinimumHeight(44)
        self._new_btn.setCursor(Qt.CursorShape.PointingHandCursor)
        self._new_btn.clicked.connect(self.new_project_requested.emit)
        btn_layout.addWidget(self._new_btn)

        self._open_btn = QPushButton(tr.WELCOME_OPEN_PROJECT)
        self._open_btn.setMinimumHeight(44)
        self._open_btn.setCursor(Qt.CursorShape.PointingHandCursor)
        self._open_btn.clicked.connect(self.open_project_requested.emit)
        btn_layout.addWidget(self._open_btn)

        self._quick_doc_btn = QPushButton(tr.WELCOME_QUICK_DOC)
        self._quick_doc_btn.setMinimumHeight(44)
        self._quick_doc_btn.setCursor(Qt.CursorShape.PointingHandCursor)
        self._quick_doc_btn.clicked.connect(self.quick_doc_requested.emit)
        btn_layout.addWidget(self._quick_doc_btn)

        btn_layout.addStretch()
        content_layout.addLayout(btn_layout)

        content_layout.addSpacing(24)

        # Son projeler basligi
        recent_label = QLabel(tr.WELCOME_RECENT_PROJECTS)
        recent_font = QFont()
        recent_font.setPointSize(14)
        recent_font.setBold(True)
        recent_label.setFont(recent_font)
        content_layout.addWidget(recent_label)

        content_layout.addSpacing(8)

        # Son projeler scroll alani
        self._scroll_area = QScrollArea()
        self._scroll_area.setWidgetResizable(True)
        self._scroll_area.setFrameShape(QFrame.Shape.NoFrame)
        self._scroll_area.setHorizontalScrollBarPolicy(
            Qt.ScrollBarPolicy.ScrollBarAlwaysOff
        )

        self._scroll_content = QWidget()
        self._scroll_layout = QVBoxLayout(self._scroll_content)
        self._scroll_layout.setContentsMargins(0, 0, 0, 0)
        self._scroll_layout.setSpacing(8)
        self._scroll_layout.addStretch()

        self._scroll_area.setWidget(self._scroll_content)
        content_layout.addWidget(self._scroll_area, 1)

        # Bos durum mesaji
        self._empty_label = QLabel(tr.WELCOME_NO_RECENT)
        self._empty_label.setObjectName("subtitle")
        self._empty_label.setAlignment(Qt.AlignmentFlag.AlignCenter)
        content_layout.addWidget(self._empty_label)

        outer_layout.addWidget(content)

        self._apply_style()

    def refresh_recent_projects(self):
        """Son projeler listesini guncelle."""
        # Eski kartlari temizle
        for card in self._cards:
            self._scroll_layout.removeWidget(card)
            card.deleteLater()
        self._cards.clear()

        recent = load_recent_projects()
        projects = recent.get("projects", [])

        if not projects:
            self._empty_label.setVisible(True)
            self._scroll_area.setVisible(False)
            return

        self._empty_label.setVisible(False)
        self._scroll_area.setVisible(True)

        # Stretch'i kaldir, kartlari ekle, sonra stretch ekle
        stretch_item = self._scroll_layout.takeAt(
            self._scroll_layout.count() - 1
        )

        for proj in projects:
            card = ProjectCard(proj, self._theme)
            card.open_requested.connect(self.recent_project_selected.emit)
            card.delete_requested.connect(self.project_delete_requested.emit)
            card.remove_from_recent_requested.connect(
                self.project_remove_from_recent_requested.emit
            )
            card.export_requested.connect(self.project_export_requested.emit)
            self._scroll_layout.addWidget(card)
            self._cards.append(card)

        self._scroll_layout.addStretch()

    def set_theme(self, theme: str):
        """Temayi degistir."""
        self._theme = theme
        for card in self._cards:
            card.set_theme(theme)
        self._apply_style()

    def _apply_style(self):
        """Tema stilini uygula."""
        c = _THEME_COLORS.get(self._theme, _THEME_COLORS["dark"])
        self.setStyleSheet(f"""
            QLabel#subtitle {{
                color: {c["muted"]};
                font-size: 13px;
            }}
            QPushButton#primary_btn {{
                background-color: {c["btn_primary_bg"]};
                color: {c["btn_primary_text"]};
                border: none;
                padding: 8px 24px;
                border-radius: 6px;
                font-size: 14px;
                font-weight: bold;
            }}
            QPushButton#primary_btn:hover {{
                opacity: 0.9;
            }}
            QScrollArea {{
                background: transparent;
                border: none;
            }}
        """)
