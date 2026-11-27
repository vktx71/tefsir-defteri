"""Sekmeli okuma paneli widget'i."""

import json

from PyQt6.QtCore import Qt, pyqtSignal, QMimeData
from PyQt6.QtWidgets import QTabWidget, QTabBar, QApplication
from PyQt6.QtGui import QDrag


class DraggableTabBar(QTabBar):
    """Paneller arasi suruklenebilir sekme cubugu."""

    def __init__(self, parent=None):
        super().__init__(parent)
        self._drag_start_pos = None
        self._dragging_index = -1
        self._external_drag_started = False

    def mousePressEvent(self, event):
        if event.button() == Qt.MouseButton.LeftButton:
            self._drag_start_pos = event.position().toPoint()
            self._dragging_index = self.tabAt(self._drag_start_pos)
            self._external_drag_started = False
        super().mousePressEvent(event)

    def mouseMoveEvent(self, event):
        if (self._drag_start_pos is None
                or self._dragging_index < 0
                or self._external_drag_started):
            super().mouseMoveEvent(event)
            return

        # Tab bar icindeyse Qt dahili suruklemeyi kullansin
        if self.rect().contains(event.position().toPoint()):
            super().mouseMoveEvent(event)
            return

        # Tab bar disinaysa paneller arasi drag baslat
        self._external_drag_started = True

        tab_widget = self.parent()
        drag = QDrag(self)
        mime = QMimeData()
        mime.setData(
            "application/x-tefsir-tab",
            f"{id(tab_widget)}:{self._dragging_index}".encode()
        )
        drag.setMimeData(mime)
        drag.exec(Qt.DropAction.MoveAction)

    def mouseReleaseEvent(self, event):
        self._drag_start_pos = None
        self._dragging_index = -1
        self._external_drag_started = False
        super().mouseReleaseEvent(event)


class ClosableTabWidget(QTabWidget):
    """Kapatilabilir ve suruklenebilir sekmeler icin tab widget."""

    tab_closed = pyqtSignal(int)
    all_tabs_closed = pyqtSignal()
    tree_item_dropped = pyqtSignal(int, int, str)  # surah, ayah, tafsir_id

    # Paneller arasi drag icin instance kaydi
    _instances = {}

    def __init__(self, parent=None):
        super().__init__(parent)

        # Suruklenebilir tab bar (diger ayarlardan once)
        tab_bar = DraggableTabBar(self)
        self.setTabBar(tab_bar)

        self.setTabsClosable(True)
        self.setMovable(True)
        self.setDocumentMode(True)
        self.setAcceptDrops(True)

        self.tabCloseRequested.connect(self._close_tab)

        ClosableTabWidget._instances[id(self)] = self
        # Panel setParent(None) + deleteLater ile kapatıldığında closeEvent
        # gelmez; kayıt C++ nesnesi yok edilirken temizlenir (aksi halde
        # silinmiş nesneye erişim ve sızıntı). Kimlik yakalanır, self değil.
        key = id(self)
        self.destroyed.connect(
            lambda *_: ClosableTabWidget._instances.pop(key, None)
        )

    def _close_tab(self, index: int):
        """Sekmeyi kapat."""
        widget = self.widget(index)
        self.removeTab(index)
        self.tab_closed.emit(index)

        if widget:
            widget.deleteLater()

        if self.count() == 0:
            self.all_tabs_closed.emit()

    def add_reader_tab(self, widget, title: str) -> int:
        """Okuma sekmesi ekle."""
        index = self.addTab(widget, title)
        self.setCurrentIndex(index)
        return index

    def find_tab_by_data(self, surah: int, ayah: int,
                         tafsir_id: str) -> int:
        """Ayni icerikli sekmeyi bul. Yoksa -1 dondur."""
        for i in range(self.count()):
            widget = self.widget(i)
            if hasattr(widget, "tab_data"):
                data = widget.tab_data
                if (data.get("surah") == surah and
                        data.get("ayah") == ayah and
                        data.get("tafsir_id") == tafsir_id):
                    return i
        return -1

    def _accepts_drag(self, event):
        """Kabul edilen MIME formatlarini kontrol et."""
        mime = event.mimeData()
        return (mime.hasFormat("application/x-tefsir-tab")
                or mime.hasFormat("application/x-tefsir-tree-item"))

    def dragEnterEvent(self, event):
        if self._accepts_drag(event):
            event.acceptProposedAction()
        else:
            super().dragEnterEvent(event)

    def dragMoveEvent(self, event):
        if self._accepts_drag(event):
            event.acceptProposedAction()
        else:
            super().dragMoveEvent(event)

    def dropEvent(self, event):
        mime = event.mimeData()

        # Agactan suruklenen oge
        if mime.hasFormat("application/x-tefsir-tree-item"):
            # Sürükle-bırak verisi başka uygulamadan da gelebilir
            try:
                raw = bytes(
                    mime.data("application/x-tefsir-tree-item")
                ).decode()
                data = json.loads(raw)
                surah = int(data["surah"])
                ayah = int(data["ayah"])
                tafsir_id = str(data["tafsir_id"])
            except (ValueError, KeyError, TypeError, UnicodeDecodeError):
                event.ignore()
                return
            self._remove_welcome_tabs()
            self.tree_item_dropped.emit(surah, ayah, tafsir_id)
            event.acceptProposedAction()
            return

        if not mime.hasFormat("application/x-tefsir-tab"):
            super().dropEvent(event)
            return

        try:
            data = bytes(mime.data("application/x-tefsir-tab")).decode()
            source_id_str, tab_index_str = data.split(":")
            source_id = int(source_id_str)
            tab_index = int(tab_index_str)
        except (ValueError, UnicodeDecodeError):
            event.ignore()
            return

        # Kendine drop yapilmaz
        if source_id == id(self):
            event.ignore()
            return

        source = ClosableTabWidget._instances.get(source_id)
        if not source or not 0 <= tab_index < source.count():
            event.ignore()
            return

        # Hedef paneldeki hosgeldin sekmelerini kaldir
        self._remove_welcome_tabs()

        # Widget'i kaynaktan al, hedefe ekle
        widget = source.widget(tab_index)
        title = source.tabText(tab_index)
        source.removeTab(tab_index)

        new_index = self.addTab(widget, title)
        self.setCurrentIndex(new_index)

        if source.count() == 0:
            source.all_tabs_closed.emit()

        event.acceptProposedAction()

    def _remove_welcome_tabs(self):
        """Hosgeldin sekmelerini kaldir."""
        for i in range(self.count() - 1, -1, -1):
            widget = self.widget(i)
            if hasattr(widget, "tab_data") and not widget.tab_data:
                self.removeTab(i)
                widget.deleteLater()

    def hideEvent(self, event):
        """Widget gizlendiginde kaydi temizle."""
        super().hideEvent(event)

    def closeEvent(self, event):
        """Widget kapatildiginda kaydi temizle."""
        ClosableTabWidget._instances.pop(id(self), None)
        super().closeEvent(event)
