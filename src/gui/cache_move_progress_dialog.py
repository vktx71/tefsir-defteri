"""Önbellek taşıma işlemi için progress dialogu."""

import shutil
from pathlib import Path

from PyQt6.QtCore import Qt, QThread, pyqtSignal
from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QLabel, QProgressBar
)

from src.i18n import tr


class CacheMoveWorker(QThread):
    """Önbelleği taşıyan worker thread."""

    finished = pyqtSignal(bool, str)  # success, error_message

    def __init__(self, old_sources: Path, new_sources: Path):
        super().__init__()
        self._old_sources = old_sources
        self._new_sources = new_sources

    def run(self):
        """Taşıma işlemini yap."""
        try:
            # Yeni dizini oluştur
            self._new_sources.parent.mkdir(parents=True, exist_ok=True)

            # Hedefte veri varsa üzerine yazıp silmemek için işlemi durdur
            if self._new_sources.exists():
                self.finished.emit(False, tr.CACHE_MOVE_TARGET_EXISTS)
                return

            # Taşı
            shutil.move(str(self._old_sources), str(self._new_sources))
            self.finished.emit(True, "")
        except Exception as e:
            self.finished.emit(False, str(e))


class CacheMoveProgressDialog(QDialog):
    """Önbellek taşıma işlemi için progress gösterimi."""

    def __init__(self, old_sources: Path, new_sources: Path, parent=None):
        super().__init__(parent)
        self.setWindowTitle(tr.CACHE_MOVE_PROGRESS_TITLE)
        self.setModal(True)
        self.setMinimumWidth(400)

        # Close button'ı devre dışı bırak
        self.setWindowFlags(
            Qt.WindowType.Dialog |
            Qt.WindowType.CustomizeWindowHint |
            Qt.WindowType.WindowTitleHint
        )

        self._old_sources = old_sources
        self._new_sources = new_sources
        self._worker = None
        self._success = False
        self._error_message = ""

        self._setup_ui()

    def _setup_ui(self):
        """UI bileşenlerini oluştur."""
        layout = QVBoxLayout(self)

        # Mesaj
        message_label = QLabel(tr.CACHE_MOVE_PROGRESS_MESSAGE)
        message_label.setWordWrap(True)
        layout.addWidget(message_label)

        layout.addSpacing(10)

        # Progress bar (indeterminate)
        self.progress_bar = QProgressBar()
        self.progress_bar.setMinimum(0)
        self.progress_bar.setMaximum(0)  # Indeterminate
        layout.addWidget(self.progress_bar)

    def start_move(self):
        """Taşıma işlemini başlat."""
        self._worker = CacheMoveWorker(self._old_sources, self._new_sources)
        self._worker.finished.connect(self._on_finished)
        self._worker.start()

    def _on_finished(self, success: bool, error_message: str):
        """Taşıma işlemi tamamlandı."""
        self._success = success
        self._error_message = error_message
        self.accept()

    def get_result(self) -> tuple[bool, str]:
        """Sonucu döndür: (success, error_message)."""
        return self._success, self._error_message

    def reject(self):
        """Escape ile kapanmayı engelle: taşıma bitmeden dialog yok
        edilirse çalışan QThread uygulamayı çökertir; ayrıca taşıma
        yarıda kalır. İşlem bitince _on_finished dialogu kapatır."""
        if self._worker and self._worker.isRunning():
            return
        super().reject()
