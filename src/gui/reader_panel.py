"""Sekmeli, bolunebilir okuma paneli."""

import base64
import io
from pathlib import Path

from PIL import Image

from PyQt6.QtCore import Qt, pyqtSignal
from PyQt6.QtWidgets import (
    QWidget, QVBoxLayout, QSplitter, QPushButton, QHBoxLayout
)
from PyQt6.QtWebEngineWidgets import QWebEngineView

from src.gui.widgets.tab_widget import ClosableTabWidget
from src.gui.themes import get_webview_css
from src.i18n import tr
from src.utils.html_processor import wrap_arabic_text


class WebReaderWidget(QWidget):
    """Tek bir tefsir icerigini gosteren web goruntuleme widget'i."""

    def __init__(self, parent=None):
        super().__init__(parent)
        self.tab_data = {}

        layout = QVBoxLayout(self)
        layout.setContentsMargins(0, 0, 0, 0)

        self._web_view = QWebEngineView()
        layout.addWidget(self._web_view)

    def set_content(self, html_content: str, theme: str = "dark"):
        """HTML icerigini goster."""
        css = get_webview_css(theme)

        # Arapca metinleri etiketle
        processed = wrap_arabic_text(html_content) if html_content else ""

        full_html = f"""<!DOCTYPE html>
<html lang="tr">
<head>
<meta charset="utf-8">
<style>{css}</style>
</head>
<body>{processed}</body>
</html>"""

        self._web_view.setHtml(full_html)

    def set_welcome(self, project_name: str = "",
                    cover_path: str = "", theme: str = "dark"):
        """Karsilama mesajini goster."""
        css = get_webview_css(theme)

        cover_html = ""
        if cover_path and Path(cover_path).exists():
            try:
                img = Image.open(cover_path)
                # Minimal ama anlasilir thumbnail olustur
                max_h = 240
                if img.height > max_h:
                    ratio = max_h / img.height
                    new_w = int(img.width * ratio)
                    img = img.resize((new_w, max_h), Image.LANCZOS)
                buf = io.BytesIO()
                img.save(buf, format="JPEG", quality=85)
                b64 = base64.b64encode(buf.getvalue()).decode("ascii")
                cover_html = (
                    f'<img src="data:image/jpeg;base64,{b64}" '
                    f'style="max-height: 200px; border-radius: 4px; '
                    f'box-shadow: 0 2px 8px rgba(0,0,0,0.3); '
                    f'margin-bottom: 0.8em;" />'
                )
            except Exception:
                pass

        name_html = ""
        if project_name:
            name_html = f"<h2>{project_name}</h2>"

        full_html = f"""<!DOCTYPE html>
<html lang="tr">
<head>
<meta charset="utf-8">
<style>
{css}
body {{
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    min-height: 80vh;
    text-align: center;
}}
h2 {{ font-size: 1.3em; margin-bottom: 0.4em; }}
p {{ opacity: 0.7; font-size: 0.95em; }}
</style>
</head>
<body>
{cover_html}
{name_html}
<p>{tr.READER_WELCOME_MSG}</p>
</body>
</html>"""

        self._web_view.setHtml(full_html)


class ReaderPanel(QWidget):
    """Sekmeli okuma paneli. Bolunebilir."""

    panel_empty = pyqtSignal(object)
    tab_activated = pyqtSignal(object)

    def __init__(self, theme: str = "dark", parent=None):
        super().__init__(parent)
        self._theme = theme

        layout = QVBoxLayout(self)
        layout.setContentsMargins(0, 0, 0, 0)

        self._tab_widget = ClosableTabWidget()
        self._tab_widget.all_tabs_closed.connect(
            lambda: self.panel_empty.emit(self)
        )
        self._tab_widget.currentChanged.connect(
            lambda: self.tab_activated.emit(self)
        )
        layout.addWidget(self._tab_widget)

    def open_content(self, surah: int, ayah: int, tafsir_id: str,
                     title: str, html_content: str):
        """Tefsir icerigini yeni sekmede veya mevcut sekmede ac."""
        # Ayni icerikteki sekmeyi bul
        existing = self._tab_widget.find_tab_by_data(
            surah, ayah, tafsir_id
        )
        if existing >= 0:
            self._tab_widget.setCurrentIndex(existing)
            return

        # Yeni sekme olustur
        reader = WebReaderWidget()
        reader.tab_data = {
            "surah": surah,
            "ayah": ayah,
            "tafsir_id": tafsir_id
        }

        if html_content:
            reader.set_content(html_content, self._theme)
        else:
            reader.set_content(
                f"<p>{tr.READER_NO_CONTENT}</p>", self._theme
            )

        self._tab_widget.add_reader_tab(reader, title)

    def show_welcome(self, project_name: str = "",
                     cover_path: str = ""):
        """Karsilama mesajini goster."""
        reader = WebReaderWidget()
        reader.set_welcome(project_name, cover_path, self._theme)
        self._tab_widget.add_reader_tab(reader, tr.READER_WELCOME)

    def set_theme(self, theme: str):
        """Temayi degistir."""
        self._theme = theme

    def get_tab_states(self) -> list:
        """Sekme durumlarini getir (TDP kaydi icin)."""
        tabs = []
        for i in range(self._tab_widget.count()):
            widget = self._tab_widget.widget(i)
            if hasattr(widget, "tab_data") and widget.tab_data:
                tab_info = dict(widget.tab_data)
                tab_info["active"] = (i == self._tab_widget.currentIndex())
                tabs.append(tab_info)
        return tabs

    @property
    def tab_count(self) -> int:
        return self._tab_widget.count()


class SplittableReaderArea(QWidget):
    """Bolunebilir okuma alani. Birden fazla ReaderPanel icerebilir."""

    panel_state_changed = pyqtSignal()

    def __init__(self, theme: str = "dark", parent=None):
        super().__init__(parent)
        self._theme = theme
        self._panels = []
        self._active_panel = None

        self._layout = QVBoxLayout(self)
        self._layout.setContentsMargins(0, 0, 0, 0)

        self._splitter = QSplitter(Qt.Orientation.Horizontal)
        self._layout.addWidget(self._splitter)

        # Ilk panel
        self._add_panel()

    def _add_panel(self) -> ReaderPanel:
        """Yeni panel ekle."""
        panel = ReaderPanel(self._theme)
        panel.panel_empty.connect(self._on_panel_empty)
        panel.tab_activated.connect(self._on_panel_activated)
        self._panels.append(panel)
        self._splitter.addWidget(panel)

        if self._active_panel is None:
            self._active_panel = panel

        return panel

    def get_active_panel(self) -> ReaderPanel:
        """Aktif paneli getir."""
        if self._active_panel and self._active_panel in self._panels:
            return self._active_panel
        if self._panels:
            self._active_panel = self._panels[0]
            return self._active_panel
        return self._add_panel()

    def split_horizontal(self):
        """Yatay bol."""
        self._splitter.setOrientation(Qt.Orientation.Horizontal)
        self._add_panel()
        self.panel_state_changed.emit()

    def split_vertical(self):
        """Dikey bol."""
        self._splitter.setOrientation(Qt.Orientation.Vertical)
        self._add_panel()
        self.panel_state_changed.emit()

    def close_active_panel(self):
        """Aktif paneli kapat."""
        if len(self._panels) <= 1:
            return

        panel = self.get_active_panel()
        if panel in self._panels:
            self._panels.remove(panel)
            panel.setParent(None)
            panel.deleteLater()

            if self._panels:
                self._active_panel = self._panels[0]

        self.panel_state_changed.emit()

    def _on_panel_empty(self, panel):
        """Panel bos kaldiginda."""
        # Son panel degilse kapat
        if len(self._panels) > 1:
            if panel in self._panels:
                self._panels.remove(panel)
                panel.setParent(None)
                panel.deleteLater()
                if self._panels:
                    self._active_panel = self._panels[0]
                self.panel_state_changed.emit()

    def _on_panel_activated(self, panel):
        """Panel aktif olduğunda."""
        self._active_panel = panel

    def set_theme(self, theme: str):
        """Tum panellerin temasini degistir."""
        self._theme = theme
        for panel in self._panels:
            panel.set_theme(theme)

    def show_welcome(self, project_name: str = "",
                     cover_path: str = ""):
        """Karsilama mesajini goster."""
        panel = self.get_active_panel()
        panel.show_welcome(project_name, cover_path)

    def get_all_panel_states(self) -> list:
        """Tum panel durumlarini getir."""
        states = []
        for i, panel in enumerate(self._panels):
            states.append({
                "id": f"panel-{i + 1}",
                "orientation": (
                    "horizontal"
                    if self._splitter.orientation()
                    == Qt.Orientation.Horizontal
                    else "vertical"
                ),
                "tabs": panel.get_tab_states()
            })
        return states
