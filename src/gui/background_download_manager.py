"""Arka plan indirme yöneticisi."""

import random
import threading
import time
from typing import Optional, Callable

from PyQt6.QtCore import QObject, QThread, pyqtSignal


class BackgroundDownloadWorker(QThread):
    """Arka planda indirme yapan worker thread."""

    # Sinyaller
    progress_updated = pyqtSignal(int, int, int)  # cached, downloaded, remaining
    status_changed = pyqtSignal(str)  # "scanning", "downloading", "completed", "error", "cancelled"
    item_downloaded = pyqtSignal(str)  # log mesaji
    finished = pyqtSignal(dict)  # stats

    def __init__(self, download_manager, items):
        super().__init__()
        self._manager = download_manager
        self._items = items
        self._cancelled = False
        self._paused = False
        self._uncached = []  # İndirilecek öğeler listesi
        self._scanning_done = False  # Tarama tamamlandı mı

        # Paylaşılan durum
        self.lock = threading.Lock()
        self.cached = 0
        self.downloaded = 0
        self.errors = 0
        self.remaining = 0
        self.scanned = 0
        self.scan_total = len(items)

    def run(self):
        """İndirme işlemini başlat."""
        manager = self._manager
        items = self._items

        # Faz 1: Önbellek tarama
        self.status_changed.emit("scanning")

        for item in items:
            if self._cancelled:
                break

            # Duraklat kontrolü
            while self._paused and not self._cancelled:
                time.sleep(0.1)

            is_cached = manager.cache.is_cached(
                item["source_id"], item["surah"],
                item["tefsir_id"], item["ayah"]
            )

            with self.lock:
                self.scanned += 1
                if is_cached:
                    self.cached += 1
                else:
                    self._uncached.append(item)

            self.progress_updated.emit(
                self.cached, self.downloaded, len(self._uncached)
            )

        with self.lock:
            self._scanning_done = True

        if self._cancelled:
            self.status_changed.emit("cancelled")
            self.finished.emit({
                "cached": self.cached,
                "downloaded": self.downloaded,
                "errors": self.errors
            })
            return

        # Eğer indirilecek bir şey yoksa, hemen bitir
        if not self._uncached:
            self.status_changed.emit("all_cached")
            self.finished.emit({
                "cached": self.cached,
                "downloaded": 0,
                "errors": 0
            })
            return

        # Faz 2: İndirme
        self.status_changed.emit("downloading")
        with self.lock:
            self.remaining = len(self._uncached)

        # Index tabanlı iterasyon (dinamik liste büyümesi için)
        i = 0
        while i < len(self._uncached):
            if self._cancelled:
                break

            # Duraklat kontrolü
            while self._paused and not self._cancelled:
                time.sleep(0.1)

            item = self._uncached[i]
            content = manager.download_ayah(
                item["source_id"], item["tefsir_id"],
                item["surah"], item["ayah"],
                cancel_check=lambda: self._cancelled
            )

            with self.lock:
                if content is not None:
                    self.downloaded += 1
                    # Log mesajı
                    if item.get("tafsir_name"):
                        log_msg = (
                            f"{item['tafsir_name']} - "
                            f"Sure {item.get('surah', '')}, "
                            f"Ayet {item.get('ayah', '')}"
                        )
                        self.item_downloaded.emit(log_msg)
                else:
                    self.errors += 1
                self.remaining = len(self._uncached) - (i + 1)

            self.progress_updated.emit(
                self.cached, self.downloaded, self.remaining
            )

            # Rate limiting
            if (content is not None
                    and i < len(self._uncached) - 1
                    and not self._cancelled):
                delay = random.uniform(*manager.delay_range)
                elapsed = 0.0
                while elapsed < delay and not self._cancelled and not self._paused:
                    step = min(0.25, delay - elapsed)
                    time.sleep(step)
                    elapsed += step

            i += 1

        if self._cancelled:
            self.status_changed.emit("cancelled")
        else:
            self.status_changed.emit("completed")

        self.finished.emit({
            "cached": self.cached,
            "downloaded": self.downloaded,
            "errors": self.errors
        })

    def cancel(self):
        """İndirmeyi iptal et."""
        self._cancelled = True

    def pause(self):
        """İndirmeyi duraklat."""
        self._paused = True

    def resume(self):
        """İndirmeyi devam ettir."""
        self._paused = False

    def add_items(self, new_items: list):
        """Çalışan indirmeye yeni öğeler ekle.

        Args:
            new_items: Eklenecek yeni öğeler listesi
        """
        with self.lock:
            for item in new_items:
                # Cache kontrolü
                is_cached = self._manager.cache.is_cached(
                    item["source_id"], item["surah"],
                    item["tefsir_id"], item["ayah"]
                )

                if is_cached:
                    self.cached += 1
                else:
                    # Uncached listesine ekle
                    self._uncached.append(item)
                    if self._scanning_done:
                        # Tarama tamamlandıysa remaining'i artır
                        self.remaining += 1

        # Progress güncelle
        self.progress_updated.emit(
            self.cached, self.downloaded, self.remaining
        )


class BackgroundDownloadManager(QObject):
    """Arka plan indirme yöneticisi - singleton."""

    # Sinyaller
    progress_updated = pyqtSignal(int, int, int)  # cached, downloaded, remaining
    status_changed = pyqtSignal(str)  # durum
    item_downloaded = pyqtSignal(str)  # log
    download_completed = pyqtSignal()  # indirme tamamlandı

    def __init__(self, download_manager, parent=None):
        super().__init__(parent)
        self._download_manager = download_manager
        self._worker: Optional[BackgroundDownloadWorker] = None
        self._status = "idle"  # idle, scanning, downloading, completed, error, cancelled
        self._queued_export = None  # Export kuyruğu

    def start_download(self, items: list):
        """İndirme başlat."""
        if self.is_active():
            # Zaten çalışıyor, iptal et ve yeniden başlat
            self.cancel()
            if self._worker:
                self._worker.wait()

        if not items:
            self._status = "idle"
            return

        self._worker = BackgroundDownloadWorker(
            self._download_manager, items
        )
        self._worker.progress_updated.connect(self.progress_updated)
        self._worker.status_changed.connect(self._on_status_changed)
        self._worker.item_downloaded.connect(self.item_downloaded)
        self._worker.finished.connect(self._on_finished)
        self._worker.start()
        self._status = "scanning"

    def _on_status_changed(self, status: str):
        """Durum değişikliğini yönet."""
        self._status = status
        self.status_changed.emit(status)

    def _on_finished(self, stats: dict):
        """İndirme tamamlandı."""
        self._status = "completed"
        self.download_completed.emit()

        # Kuyrukta export varsa başlat
        if self._queued_export:
            callback = self._queued_export
            self._queued_export = None
            callback()

    def is_active(self) -> bool:
        """İndirme aktif mi?"""
        return (self._worker is not None
                and self._worker.isRunning()
                and self._status in ["scanning", "downloading"])

    def is_downloading(self) -> bool:
        """İndirme devam ediyor mu?"""
        return self._status == "downloading"

    def get_status(self) -> str:
        """Mevcut durumu döndür."""
        return self._status

    def get_progress(self) -> dict:
        """İlerleme bilgisini döndür."""
        if not self._worker:
            return {"cached": 0, "downloaded": 0, "remaining": 0}

        with self._worker.lock:
            return {
                "cached": self._worker.cached,
                "downloaded": self._worker.downloaded,
                "remaining": self._worker.remaining
            }

    def cancel(self):
        """İndirmeyi iptal et."""
        if self._worker:
            self._worker.cancel()
            self._status = "cancelled"

    def pause(self):
        """İndirmeyi duraklat."""
        if self._worker:
            self._worker.pause()

    def resume(self):
        """İndirmeyi devam ettir."""
        if self._worker:
            self._worker.resume()

    def queue_export(self, callback: Callable):
        """Export işlemini kuyruğa al - indirme bitince çağrılacak."""
        self._queued_export = callback

    def has_queued_export(self) -> bool:
        """Kuyrukta export var mı?"""
        return self._queued_export is not None

    def add_to_queue(self, items: list):
        """Çalışan indirmeye yeni öğeler ekle.

        Args:
            items: Eklenecek öğeler listesi
        """
        if self._worker and self._worker.isRunning():
            self._worker.add_items(items)
