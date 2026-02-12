"""Sekmeli okuma paneli widget'i."""

from PyQt6.QtCore import Qt, pyqtSignal
from PyQt6.QtWidgets import QTabWidget, QTabBar


class ClosableTabWidget(QTabWidget):
    """Kapatilabilir ve suruklenebilir sekmeler icin tab widget."""

    tab_closed = pyqtSignal(int)
    all_tabs_closed = pyqtSignal()

    def __init__(self, parent=None):
        super().__init__(parent)
        self.setTabsClosable(True)
        self.setMovable(True)
        self.setDocumentMode(True)

        self.tabCloseRequested.connect(self._close_tab)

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
