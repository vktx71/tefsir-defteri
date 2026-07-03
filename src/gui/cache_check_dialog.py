"""Onbellek eksik kontrolu penceresi."""

from PyQt6.QtCore import Qt, QThread, pyqtSignal
from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QLabel, QProgressBar
)

from src.i18n import tr


class CacheCheckWorker(QThread):
    """Arkaplanda onbellek kontrolu yapan thread."""

    finished = pyqtSignal(list)  # eksik item listesi

    def __init__(self, items: list, cache, parent=None):
        super().__init__(parent)
        self._items = items
        self._cache = cache

    def run(self):
        missing = []
        for item in self._items:
            if not self._cache.is_cached(
                item["source_id"], item["surah"],
                item["tefsir_id"], item["ayah"]
            ):
                missing.append(item)
        self.finished.emit(missing)


class CacheCheckDialog(QDialog):
    """Onbellek kontrolu sirasinda gosterilen bekleme penceresi."""

    def __init__(self, items: list, cache, parent=None):
        super().__init__(parent)
        self.setWindowTitle(tr.CACHE_CHECK_TITLE)
        self.setFixedSize(350, 100)
        self.setWindowFlags(
            self.windowFlags() & ~Qt.WindowType.WindowCloseButtonHint
        )

        self._missing = []

        layout = QVBoxLayout(self)
        layout.addWidget(QLabel(tr.CACHE_CHECK_MESSAGE))

        progress = QProgressBar()
        progress.setRange(0, 0)  # indefinite
        layout.addWidget(progress)

        self._worker = CacheCheckWorker(items, cache)
        self._worker.finished.connect(self._on_finished)

    def exec(self):
        """Kontrolu baslat ve sonucu dondur."""
        self._worker.start()
        return super().exec()

    def get_missing(self) -> list:
        """Eksik item listesini dondur."""
        return self._missing

    def _on_finished(self, missing: list):
        self._missing = missing
        self.accept()

    def reject(self):
        """Escape ile kapanmayi engelle: tarama bitmeden dialog yok
        edilirse calisan QThread uygulamayi cokertir. Tarama kisa surer,
        bitince _on_finished dialogu kendisi kapatir."""
        if self._worker and self._worker.isRunning():
            return
        super().reject()
