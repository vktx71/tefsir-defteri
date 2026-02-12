"""Indirme dialogu."""

from PyQt6.QtCore import Qt, QThread, pyqtSignal
from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QLabel, QProgressBar,
    QListWidget, QPushButton, QHBoxLayout
)

from src.i18n import tr


class DownloadWorker(QThread):
    """Arka planda indirme yapan is parcacigi."""

    progress = pyqtSignal(int, int, int, dict)
    finished = pyqtSignal(dict)

    def __init__(self, download_manager, items):
        super().__init__()
        self._manager = download_manager
        self._items = items
        self._cancelled = False

    def run(self):
        stats = self._manager.download_with_progress(
            self._items,
            progress_callback=self._on_progress,
            cancel_check=lambda: self._cancelled
        )
        self.finished.emit(stats)

    def _on_progress(self, cached, downloaded, remaining, item):
        self.progress.emit(cached, downloaded, remaining, item or {})

    def cancel(self):
        self._cancelled = True


class DownloadDialog(QDialog):
    """Tefsir indirme dialogu."""

    def __init__(self, download_manager, items: list, parent=None):
        super().__init__(parent)
        self.setWindowTitle("Indirme")
        self.setMinimumSize(500, 400)

        self._worker = None

        layout = QVBoxLayout(self)

        # Bilgi
        self.info_label = QLabel("")
        layout.addWidget(self.info_label)

        # Progress
        self.progress_bar = QProgressBar()
        self.progress_bar.setMinimum(0)
        self.progress_bar.setMaximum(len(items))
        layout.addWidget(self.progress_bar)

        # Durum
        self.status_label = QLabel("")
        layout.addWidget(self.status_label)

        # Liste
        self.download_list = QListWidget()
        layout.addWidget(self.download_list)

        # Butonlar
        btn_layout = QHBoxLayout()
        btn_layout.addStretch()
        self.cancel_btn = QPushButton(tr.BTN_CANCEL)
        self.cancel_btn.clicked.connect(self._cancel)
        btn_layout.addWidget(self.cancel_btn)
        layout.addLayout(btn_layout)

        # Indirmeyi baslat
        self._worker = DownloadWorker(download_manager, items)
        self._worker.progress.connect(self._on_progress)
        self._worker.finished.connect(self._on_finished)
        self._worker.start()

    def _on_progress(self, cached, downloaded, remaining, item):
        self.progress_bar.setValue(cached + downloaded)
        self.info_label.setText(
            f"{tr.DOWNLOAD_CACHED.format(cached)} / "
            f"{tr.DOWNLOAD_DOWNLOADED.format(downloaded)} / "
            f"{tr.DOWNLOAD_REMAINING.format(remaining)}"
        )

        if item:
            self.download_list.addItem(
                f"  {item.get('tafsir_name', '')} - "
                f"Sure {item.get('surah', '')}, "
                f"Ayet {item.get('ayah', '')}"
            )
            self.download_list.scrollToBottom()

    def _on_finished(self, stats):
        self.status_label.setText(tr.DOWNLOAD_COMPLETE)
        self.cancel_btn.setText(tr.BTN_OK)
        self.cancel_btn.clicked.disconnect()
        self.cancel_btn.clicked.connect(self.accept)

    def _cancel(self):
        if self._worker:
            self._worker.cancel()
        self.reject()

    def closeEvent(self, event):
        if self._worker and self._worker.isRunning():
            self._worker.cancel()
            self._worker.wait()
        super().closeEvent(event)
