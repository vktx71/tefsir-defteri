"""Indirme dialogu."""

import random
import threading
import time

from PyQt6.QtCore import Qt, QThread, QTimer, pyqtSignal
from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QLabel, QProgressBar,
    QListWidget, QPushButton, QHBoxLayout
)

from src.i18n import tr


class DownloadWorker(QThread):
    """Arka planda indirme yapan is parcacigi."""

    finished = pyqtSignal(dict)

    def __init__(self, download_manager, items):
        super().__init__()
        self._manager = download_manager
        self._items = items
        self._cancelled = False

        # Paylasilan durum (thread-safe erisim icin lock)
        self.lock = threading.Lock()
        self.phase = "scan"  # "scan" veya "download"
        self.cached = 0
        self.downloaded = 0
        self.errors = 0
        self.scanned = 0
        self.scan_total = len(items)
        self.remaining = 0  # indirilecek kalan
        self.log_queue = []

    def run(self):
        manager = self._manager
        items = self._items

        # Faz 1: Onbellek tarama
        uncached = []
        for item in items:
            if self._cancelled:
                break

            is_cached = manager.cache.is_cached(
                item["source_id"], item["surah"],
                item["tefsir_id"], item["ayah"]
            )

            with self.lock:
                self.scanned += 1
                if is_cached:
                    self.cached += 1
                else:
                    uncached.append(item)

        if self._cancelled:
            self.finished.emit({
                "cached": self.cached,
                "downloaded": self.downloaded,
                "errors": self.errors
            })
            return

        # Faz 2: Indirme
        with self.lock:
            self.phase = "download"
            self.remaining = len(uncached)

        for i, item in enumerate(uncached):
            if self._cancelled:
                break

            content = manager.download_ayah(
                item["source_id"], item["tefsir_id"],
                item["surah"], item["ayah"],
                cancel_check=lambda: self._cancelled
            )

            with self.lock:
                if content is not None:
                    self.downloaded += 1
                    # Sadece basarili indirmeleri logla
                    if item.get("tafsir_name"):
                        self.log_queue.append(
                            f"  {item['tafsir_name']} - "
                            f"Sure {item.get('surah', '')}, "
                            f"Ayet {item.get('ayah', '')}"
                        )
                else:
                    self.errors += 1
                self.remaining = len(uncached) - (i + 1)

            # Rate limiting (sadece basarili indirmede)
            if (content is not None
                    and i < len(uncached) - 1
                    and not self._cancelled):
                delay = random.uniform(*manager.delay_range)
                # Kisa araliklarla iptal kontrolu
                elapsed = 0.0
                while elapsed < delay and not self._cancelled:
                    step = min(0.25, delay - elapsed)
                    time.sleep(step)
                    elapsed += step

        self.finished.emit({
            "cached": self.cached,
            "downloaded": self.downloaded,
            "errors": self.errors
        })

    def cancel(self):
        self._cancelled = True


class DownloadDialog(QDialog):
    """Tefsir indirme dialogu."""

    def __init__(self, download_manager, items: list, parent=None):
        super().__init__(parent)
        self.setWindowTitle(tr.DOWNLOAD_TITLE)
        self.setMinimumSize(500, 400)

        self._total = len(items)
        self._worker = None
        self._finished = False
        self._cancelling = False

        layout = QVBoxLayout(self)

        # Durum etiketi (faz bilgisi)
        self.status_label = QLabel("")
        layout.addWidget(self.status_label)

        # Bilgi
        self.info_label = QLabel("")
        layout.addWidget(self.info_label)

        # Progress
        self.progress_bar = QProgressBar()
        self.progress_bar.setMinimum(0)
        self.progress_bar.setMaximum(self._total)
        layout.addWidget(self.progress_bar)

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

        # Worker baslat
        self._worker = DownloadWorker(download_manager, items)
        self._worker.finished.connect(self._on_finished)
        self._worker.start()

        # UI guncelleme timer'i (100ms aralik)
        self._timer = QTimer(self)
        self._timer.timeout.connect(self._poll_progress)
        self._timer.start(100)

    def _poll_progress(self):
        """Worker durumunu oku ve UI'yi guncelle."""
        if not self._worker:
            return

        with self._worker.lock:
            phase = self._worker.phase
            cached = self._worker.cached
            downloaded = self._worker.downloaded
            errors = self._worker.errors
            remaining = self._worker.remaining
            scanned = self._worker.scanned
            scan_total = self._worker.scan_total
            # Poll basina en fazla 50 log girdisi al
            if len(self._worker.log_queue) <= 50:
                new_logs = self._worker.log_queue[:]
                self._worker.log_queue.clear()
            else:
                new_logs = self._worker.log_queue[-50:]
                self._worker.log_queue.clear()

        if phase == "scan":
            # Onbellek tarama fazı
            self.status_label.setText(tr.DOWNLOAD_SCAN_PHASE)
            self.progress_bar.setMaximum(scan_total)
            self.progress_bar.setValue(scanned)
            self.info_label.setText(
                f"{tr.DOWNLOAD_SCANNED.format(scanned, scan_total)} / "
                f"{tr.DOWNLOAD_CACHED.format(cached)}"
            )
        else:
            # Indirme fazi
            self.status_label.setText(tr.DOWNLOAD_DL_PHASE)
            total_to_dl = downloaded + errors + remaining
            self.progress_bar.setMaximum(total_to_dl if total_to_dl > 0 else 1)
            self.progress_bar.setValue(downloaded + errors)
            self.info_label.setText(
                f"{tr.DOWNLOAD_CACHED.format(cached)} / "
                f"{tr.DOWNLOAD_DOWNLOADED.format(downloaded)} / "
                f"{tr.DOWNLOAD_REMAINING.format(remaining)}"
            )

        for log_line in new_logs:
            self.download_list.addItem(log_line)

        if new_logs:
            self.download_list.scrollToBottom()

    def _on_finished(self, stats):
        self._timer.stop()
        self._poll_progress()  # son durumu goster
        self._finished = True
        if self._cancelling:
            # Iptal istenmisti; thread bittigine gore artik kapanabiliriz
            super().reject()
        else:
            self.status_label.setText(tr.DOWNLOAD_COMPLETE)
            self.accept()

    def _cancel(self):
        self.reject()

    def reject(self):
        """Iptal/Escape: thread calisiyorsa once iptal iste, bitince kapan.

        QThread calisirken dialogu kapatmak (ve dolayisiyla thread nesnesini
        yok etmek) uygulamayi cokertir. Bu yuzden dialog, worker'in
        finished sinyalini bekler; kapanma _on_finished icinde olur.
        """
        if self._worker and self._worker.isRunning():
            if not self._cancelling:
                self._cancelling = True
                self._worker.cancel()
                self.cancel_btn.setEnabled(False)
                self.status_label.setText(tr.DOWNLOAD_CANCELLING)
            return
        self._timer.stop()
        super().reject()

    def closeEvent(self, event):
        if self._worker and self._worker.isRunning():
            # X'e basildi: iptal surecini baslat, pencereyi acik tut
            self.reject()
            event.ignore()
            return
        self._timer.stop()
        super().closeEvent(event)
