"""Sekmeli, bolunebilir okuma paneli."""

import base64
import html
import io
from pathlib import Path

from PIL import Image

from PyQt6.QtCore import Qt, pyqtSignal
from PyQt6.QtWidgets import (
    QApplication, QWidget, QVBoxLayout, QSplitter, QPushButton, QHBoxLayout
)
from PyQt6.QtWebEngineWidgets import QWebEngineView

from src.core.cache import CacheManager
from src.gui.widgets.tab_widget import ClosableTabWidget
from src.gui.themes import get_webview_css
from src.i18n import tr
from src.utils.arabic_transliterator import transliterate_arabic
from src.utils.html_processor import (
    wrap_arabic_text, sanitize_html_for_display
)
from src.utils.color_adjuster import adjust_html_colors


class WebReaderWidget(QWidget):
    """Tek bir tefsir icerigini gosteren web goruntuleme widget'i."""

    def __init__(self, parent=None):
        super().__init__(parent)
        self.tab_data = {}

        layout = QVBoxLayout(self)
        layout.setContentsMargins(0, 0, 0, 0)

        self._web_view = QWebEngineView()
        # Drag olaylarini yutmamasi icin devre disi birak
        # boylece ustundeki ReaderPanel/ClosableTabWidget yakalar
        self._web_view.setAcceptDrops(False)
        self._harden_web_view()
        # Gömülü Amiri tdfont: şemasıyla sunulur; file:// erişimi kapalı kalır
        from src.utils.fonts import install_font_scheme_handler
        install_font_scheme_handler(self._web_view.page().profile())
        layout.addWidget(self._web_view)

    def _harden_web_view(self):
        """Gomulu tarayicida etkin icerigi ve harici erisimi kapat.

        Paylasilan projelerden ya da ele gecirilmis bir kaynaktan
        gelen HTML'in uygulama baglaminda kod calistirmasini onler.
        """
        try:
            from PyQt6.QtWebEngineCore import QWebEngineSettings

            settings = self._web_view.settings()
            attr = QWebEngineSettings.WebAttribute
            for name in (
                "JavascriptEnabled",
                "LocalContentCanAccessFileUrls",
                "LocalContentCanAccessRemoteUrls",
                "PluginsEnabled",
                "WebGLEnabled",
                "AllowRunningInsecureContent",
                "ScreenCaptureEnabled",
                "FullScreenSupportEnabled",
                "JavascriptCanOpenWindows",
                "JavascriptCanAccessClipboard",
                "LocalStorageEnabled",
            ):
                if hasattr(attr, name):
                    settings.setAttribute(getattr(attr, name), False)
        except Exception:
            # Guvenlik ayarlari uygulanamazsa okuyucu yine calismali
            pass

    def reapply_theme(self, theme: str):
        """Acik icerigi yeni temayla yeniden ciz.

        Tema yalniz ilk gosterimde uygulaniyordu; acik sekmede tema
        degisince eski renkler kaliyordu.
        """
        last = getattr(self, "_last_render", None)
        if last is None:
            return
        kind, args = last
        if kind == "content":
            self.set_content(args[0], theme)
        else:
            self.set_welcome(args[0], args[1], theme)

    def set_content(self, html_content: str, theme: str = "dark"):
        """HTML icerigini goster."""
        self._last_render = ("content", (html_content,))
        css = get_webview_css(theme)

        # Arapca metinleri etiketle ve translitere et
        processed = ""
        if html_content:
            # Kaynaktan gelen HTML guvenilmez; etkin icerik temizlenir
            processed = sanitize_html_for_display(html_content)
            processed = transliterate_arabic(processed)
            processed = wrap_arabic_text(processed)
            # Koyu temada kaynak HTML'deki koyu renkler görünmez olabiliyor;
            # yazı renkleri açıklaştırılır, açık arka planlar koyulaştırılır
            if theme == "dark":
                processed = adjust_html_colors(
                    processed, min_lightness=0.65, max_bg_lightness=0.25)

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
        self._last_render = ("welcome", (project_name, cover_path))
        css = get_webview_css(theme)

        cover_html = ""
        if cover_path and Path(cover_path).exists():
            try:
                # with: Windows'ta dosya kilitli kalmasın
                with Image.open(cover_path) as src_img:
                    img = src_img
                    # Minimal ama anlasilir thumbnail olustur
                    max_h = 240
                    if img.height > max_h:
                        ratio = max_h / img.height
                        new_w = int(img.width * ratio)
                        img = img.resize((new_w, max_h), Image.LANCZOS)
                    # JPEG saydamlık taşımaz: RGBA/P kapak beyaz zemine
                    if img.mode != "RGB":
                        rgba = img.convert("RGBA")
                        img = Image.new("RGB", rgba.size, (255, 255, 255))
                        img.paste(rgba, mask=rgba.split()[-1])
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
            # Proje adi guvenilmez veri; etkin HTML olarak yorumlanmamali
            name_html = f"<h2>{html.escape(project_name)}</h2>"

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
    panel_welcome_closed = pyqtSignal(object)
    tab_activated = pyqtSignal(object)
    tree_item_dropped = pyqtSignal(int, int, str)  # surah, ayah, tafsir_id

    # Tema renkleri
    _BORDER_COLORS = {
        "dark": {"active": "#f38ba8", "inactive": "#313244"},
        "light": {"active": "#d20f39", "inactive": "#ccd0da"},
    }

    def __init__(self, theme: str = "dark", parent=None):
        super().__init__(parent)
        self._theme = theme
        self._showing_welcome = False

        layout = QVBoxLayout(self)
        layout.setContentsMargins(2, 2, 2, 2)

        self._tab_widget = ClosableTabWidget()
        self._tab_widget.all_tabs_closed.connect(
            self._on_all_tabs_closed
        )
        self._tab_widget.currentChanged.connect(
            lambda: self.tab_activated.emit(self)
        )
        # Sekme tiklandiginda da aktif yap (currentChanged tetiklenmese bile)
        self._tab_widget.tabBar().tabBarClicked.connect(
            lambda: self.tab_activated.emit(self)
        )
        self._tab_widget.tree_item_dropped.connect(
            lambda s, a, t: self.tree_item_dropped.emit(s, a, t)
        )
        layout.addWidget(self._tab_widget)

        # Drop kabul et (QWebEngineView drop'u yutmasin)
        self.setAcceptDrops(True)

        # Baslangicta pasif border
        self.setObjectName("readerPanel")
        self.set_active(False)

    def _on_all_tabs_closed(self):
        """Tum sekmeler kapandiginda."""
        if self._showing_welcome:
            # Hosgeldin sekmesi kapatildi -> paneli kapat
            self._showing_welcome = False
            self.panel_welcome_closed.emit(self)
        else:
            # Normal sekmeler kapandi -> hosgeldin goster
            self.panel_empty.emit(self)

    def mousePressEvent(self, event):
        """Panele tiklandiginda aktif panel olarak ayarla."""
        self.tab_activated.emit(self)
        super().mousePressEvent(event)

    def dragEnterEvent(self, event):
        """Drop kabul et."""
        mime = event.mimeData()
        if (mime.hasFormat("application/x-tefsir-tree-item")
                or mime.hasFormat("application/x-tefsir-tab")):
            event.acceptProposedAction()
        else:
            super().dragEnterEvent(event)

    def dragMoveEvent(self, event):
        """Drop hareketini kabul et."""
        mime = event.mimeData()
        if (mime.hasFormat("application/x-tefsir-tree-item")
                or mime.hasFormat("application/x-tefsir-tab")):
            event.acceptProposedAction()
        else:
            super().dragMoveEvent(event)

    def dropEvent(self, event):
        """Drop olayini tab widget'a ilet."""
        self._tab_widget.dropEvent(event)

    def _remove_welcome_tabs(self):
        """Hosgeldin sekmelerini kaldir."""
        self._showing_welcome = False
        for i in range(self._tab_widget.count() - 1, -1, -1):
            widget = self._tab_widget.widget(i)
            if hasattr(widget, "tab_data") and not widget.tab_data:
                self._tab_widget.removeTab(i)
                widget.deleteLater()

    def open_content(self, surah: int, ayah: int, tafsir_id: str,
                     title: str, html_content: str,
                     new_tab: bool = False):
        """Tefsir icerigini sekmede ac.

        new_tab=False ise aktif sekmenin icerigini degistirir.
        new_tab=True ise her zaman yeni sekme olusturur.
        """
        # Ayni icerikteki sekme zaten varsa ona gec
        existing = self._tab_widget.find_tab_by_data(
            surah, ayah, tafsir_id
        )
        if existing >= 0:
            self._tab_widget.setCurrentIndex(existing)
            return

        # Hosgeldin sekmelerini kaldir
        self._remove_welcome_tabs()

        # Aktif sekmenin icerigini degistir (new_tab degilse ve sekme varsa)
        if not new_tab and self._tab_widget.count() > 0:
            current_idx = self._tab_widget.currentIndex()
            current_widget = self._tab_widget.widget(current_idx)

            if current_idx >= 0 and current_widget is not None:
                current_widget.tab_data = {
                    "surah": surah,
                    "ayah": ayah,
                    "tafsir_id": tafsir_id
                }
                if html_content and not CacheManager.is_not_found_content(
                    html_content
                ):
                    current_widget.set_content(html_content, self._theme)
                else:
                    current_widget.set_content(
                        f"<p>{tr.READER_NO_CONTENT}</p>", self._theme
                    )
                self._tab_widget.setTabText(current_idx, title)
                return

        # Yeni sekme olustur
        reader = WebReaderWidget()
        reader.tab_data = {
            "surah": surah,
            "ayah": ayah,
            "tafsir_id": tafsir_id
        }
        if html_content and not CacheManager.is_not_found_content(
            html_content
        ):
            reader.set_content(html_content, self._theme)
        else:
            reader.set_content(
                f"<p>{tr.READER_NO_CONTENT}</p>", self._theme
            )
        self._tab_widget.add_reader_tab(reader, title)

    def show_welcome(self, project_name: str = "",
                     cover_path: str = ""):
        """Karsilama mesajini goster."""
        self._showing_welcome = True
        reader = WebReaderWidget()
        reader.set_welcome(project_name, cover_path, self._theme)
        self._tab_widget.add_reader_tab(reader, tr.READER_WELCOME)

    def set_active(self, active: bool):
        """Aktif/pasif panel vurgusunu ayarla."""
        colors = self._BORDER_COLORS.get(
            self._theme, self._BORDER_COLORS["dark"]
        )
        color = colors["active"] if active else colors["inactive"]
        width = 3 if active else 1
        self.setStyleSheet(
            f"#readerPanel {{"
            f" border: {width}px solid {color};"
            f" border-radius: 4px;"
            f"}}"
        )

    def set_theme(self, theme: str):
        """Temayi degistir; acik sekmeler yeni temayla yeniden cizilir."""
        if theme == self._theme:
            return
        self._theme = theme
        for i in range(self._tab_widget.count()):
            widget = self._tab_widget.widget(i)
            if hasattr(widget, "reapply_theme"):
                widget.reapply_theme(theme)

    def clear_tabs(self):
        """Butun sekmeleri sinyal uretmeden kaldir (proje gecisi)."""
        self._showing_welcome = False
        while self._tab_widget.count():
            widget = self._tab_widget.widget(0)
            self._tab_widget.removeTab(0)
            if widget is not None:
                widget.deleteLater()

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

    def current_title(self) -> str:
        """Etkin sekmenin basligi (yoksa bos)."""
        idx = self._tab_widget.currentIndex()
        if idx < 0:
            return ""
        return self._tab_widget.tabText(idx).replace("&&", "&")

    def focus_content(self):
        """Klavye odagini etkin sekmenin icerigine tasi."""
        widget = self._tab_widget.currentWidget()
        view = getattr(widget, "_web_view", None)
        if view is not None:
            view.setFocus(Qt.FocusReason.ShortcutFocusReason)
        elif widget is not None:
            widget.setFocus(Qt.FocusReason.ShortcutFocusReason)
        else:
            self._tab_widget.setFocus(Qt.FocusReason.ShortcutFocusReason)


class SplittableReaderArea(QWidget):
    """Bolunebilir okuma alani. Birden fazla ReaderPanel icerebilir."""

    panel_state_changed = pyqtSignal()
    tree_item_dropped = pyqtSignal(object, int, int, str)  # panel, surah, ayah, tafsir_id
    # Klavyeyle (F6 / Shift+F6) panel degisti; arg: duyurulacak metin
    panel_switched = pyqtSignal(str)

    def __init__(self, theme: str = "dark", parent=None,
                 panel_count: int = 1,
                 panel_orientation: str = "horizontal"):
        super().__init__(parent)
        self._theme = theme
        self._panels = []
        self._active_panel = None
        self._project_name = ""
        self._cover_path = ""
        self._max_panels = 3
        self._target_panel_count = min(panel_count, self._max_panels)
        self._panel_orientation = panel_orientation

        self._layout = QVBoxLayout(self)
        self._layout.setContentsMargins(0, 0, 0, 0)

        orientation = (
            Qt.Orientation.Horizontal
            if panel_orientation == "horizontal"
            else Qt.Orientation.Vertical
        )
        self._splitter = QSplitter(orientation)
        self._layout.addWidget(self._splitter)

        # Ilk panel
        self._add_panel()

        # Klavye odagi bir panele girince (Tab ile de) o panel etkin olsun
        app = QApplication.instance()
        if app is not None:
            app.focusChanged.connect(self._on_focus_changed)

    def _add_panel(self) -> ReaderPanel:
        """Yeni panel ekle."""
        panel = ReaderPanel(self._theme)
        panel.panel_empty.connect(self._on_panel_empty)
        panel.panel_welcome_closed.connect(self._on_panel_welcome_closed)
        panel.tab_activated.connect(self._on_panel_activated)
        panel.tree_item_dropped.connect(
            lambda s, a, t, p=panel: self._on_tree_drop(p, s, a, t)
        )
        self._panels.append(panel)
        self._splitter.addWidget(panel)

        # Yeni panel aktif panel olsun
        self._active_panel = panel
        self._update_active_highlight()

        return panel

    def get_active_panel(self) -> ReaderPanel:
        """Aktif paneli getir."""
        if self._active_panel and self._active_panel in self._panels:
            return self._active_panel
        if self._panels:
            self._active_panel = self._panels[0]
            return self._active_panel
        return self._add_panel()

    def _equalize_splitter(self):
        """Splitter panellerini esit boyuta getir."""
        n = len(self._panels)
        if n > 1:
            total = (self._splitter.width()
                     if self._splitter.orientation()
                     == Qt.Orientation.Horizontal
                     else self._splitter.height())
            if total <= 0:
                total = 1000
            size = total // n
            self._splitter.setSizes([size] * n)

    def split_horizontal(self):
        """Yatay bol."""
        if len(self._panels) >= self._max_panels:
            return
        self._splitter.setOrientation(Qt.Orientation.Horizontal)
        self._panel_orientation = "horizontal"
        panel = self._add_panel()
        panel.show_welcome(self._project_name, self._cover_path)
        self._equalize_splitter()
        self.panel_state_changed.emit()

    def split_vertical(self):
        """Dikey bol."""
        if len(self._panels) >= self._max_panels:
            return
        self._splitter.setOrientation(Qt.Orientation.Vertical)
        self._panel_orientation = "vertical"
        panel = self._add_panel()
        panel.show_welcome(self._project_name, self._cover_path)
        self._equalize_splitter()
        self.panel_state_changed.emit()

    def set_panel_count(self, count: int):
        """Panel sayisini ayarla (1-3 arasi)."""
        count = max(1, min(count, self._max_panels))
        self._target_panel_count = count

        # Fazla panelleri kapat
        while len(self._panels) > count:
            panel = self._panels[-1]
            self._panels.remove(panel)
            panel.setParent(None)
            panel.deleteLater()

        # Eksik panelleri ekle
        while len(self._panels) < count:
            panel = self._add_panel()
            panel.show_welcome(self._project_name, self._cover_path)

        if self._panels:
            self._active_panel = self._panels[0]

        self._equalize_splitter()
        self._update_active_highlight()
        self.panel_state_changed.emit()

    def set_panel_orientation(self, orientation: str):
        """Panel bolme yonunu ayarla ('horizontal' veya 'vertical')."""
        self._panel_orientation = orientation
        if orientation == "horizontal":
            self._splitter.setOrientation(Qt.Orientation.Horizontal)
        else:
            self._splitter.setOrientation(Qt.Orientation.Vertical)
        self.panel_state_changed.emit()

    def apply_settings(self, panel_count: int, orientation: str):
        """Panel ayarlarini uygula."""
        self.set_panel_orientation(orientation)
        self.set_panel_count(panel_count)

    @property
    def panel_count(self) -> int:
        """Mevcut panel sayisi."""
        return len(self._panels)

    @property
    def panel_orientation(self) -> str:
        """Mevcut panel yonu."""
        return self._panel_orientation

    def get_panel(self, index: int) -> ReaderPanel:
        """Belirtilen indeksteki paneli getir."""
        if 0 <= index < len(self._panels):
            return self._panels[index]
        return None

    def get_all_panels(self) -> list:
        """Tum panelleri getir."""
        return self._panels.copy()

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
        """Panel bos kaldiginda hosgeldin sekmesi goster."""
        panel.show_welcome(self._project_name, self._cover_path)

    def _on_panel_welcome_closed(self, panel):
        """Hosgeldin sekmesi kapatildiginda paneli kapat."""
        if len(self._panels) <= 1:
            # Son panel kapatilamaz, hosgeldin sekmesini tekrar goster
            panel.show_welcome(self._project_name, self._cover_path)
            return

        if panel in self._panels:
            self._panels.remove(panel)
            panel.setParent(None)
            panel.deleteLater()
            if self._panels:
                self._active_panel = self._panels[0]
            self._update_active_highlight()
            self.panel_state_changed.emit()

    def _on_tree_drop(self, panel, surah, ayah, tafsir_id):
        """Agactan panel uzerine birakma."""
        self._active_panel = panel
        self._update_active_highlight()
        self.tree_item_dropped.emit(panel, surah, ayah, tafsir_id)

    def _on_focus_changed(self, _old, new):
        """Odak bir panelin icine girdiyse o paneli etkin yap."""
        if new is None:
            return
        try:
            for panel in self._panels:
                if panel is new or panel.isAncestorOf(new):
                    if panel is not self._active_panel:
                        self._on_panel_activated(panel)
                    return
        except RuntimeError:
            # Silinmis C++ nesnesi (kapanis sirasinda)
            return

    def describe_panel(self, panel) -> str:
        """Ekran okuyucu icin panel tanimi: 'Panel 2: <sekme>'."""
        if panel not in self._panels:
            return ""
        no = self._panels.index(panel) + 1
        title = panel.current_title()
        return (tr.READER_PANEL_ANNOUNCE.format(no, title) if title
                else tr.READER_PANEL_ANNOUNCE_EMPTY.format(no))

    def cycle_active_panel(self, step: int = 1) -> str:
        """Etkin paneli step kadar kaydir, odagi icerige ver.

        Duyuru metnini dondurur ve panel_switched ile yayar.
        """
        if not self._panels:
            return ""
        current = self.get_active_panel()
        idx = self._panels.index(current)
        panel = self._panels[(idx + step) % len(self._panels)]
        self._on_panel_activated(panel)
        panel.focus_content()
        text = self.describe_panel(panel)
        self.panel_switched.emit(text)
        return text

    def _on_panel_activated(self, panel):
        """Panel aktif oldugunda."""
        self._active_panel = panel
        self._update_active_highlight()

    def _update_active_highlight(self):
        """Aktif panel vurgusunu ve erisilebilir adlari guncelle."""
        for panel in self._panels:
            active = panel is self._active_panel
            panel.set_active(active)
            name = self.describe_panel(panel)
            if active:
                name = f"{name} ({tr.READER_PANEL_ACTIVE})"
            panel.setAccessibleName(name)

    def set_theme(self, theme: str):
        """Tum panellerin temasini degistir."""
        self._theme = theme
        for panel in self._panels:
            panel.set_theme(theme)
        self._update_active_highlight()

    def show_welcome(self, project_name: str = "",
                     cover_path: str = ""):
        """Karsilama mesajini goster."""
        self._project_name = project_name
        self._cover_path = cover_path
        panel = self.get_active_panel()
        panel.show_welcome(project_name, cover_path)

    def clear_all_tabs(self):
        """Butun panellerdeki sekmeleri kaldir.

        Proje gecisinde onceki projenin okuma sekmeleri yeni projede
        gorunmesin ve yeni projenin durumuna kaydedilmesin.
        """
        for panel in self._panels:
            panel.clear_tabs()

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
