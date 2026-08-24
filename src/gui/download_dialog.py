"""Indirme dialogu."""

import random
import threading
import time

from PyQt6.QtCore import QThread, QTimer, pyqtSignal
from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QLabel, QProgressBar,
    QPushButton, QHBoxLayout
)

from src.core import downloader
from src.gui.widgets.download_log_tabs import DownloadLogTabs
from src.i18n import tr


class DownloadWorker(QThread):
    """Arka planda indirme yapan is parcacigi."""

    finished = pyqtSignal(dict)

    def __init__(self, download_manager, items):
        super().__init__()
        self._manager = download_manager
        self._items = items
        self._cancelled = False
        # Kaynak bazinda paralel indirme: her kaynak kendi kuyrugunu
        # kendi bekleme suresiyle isler, kaynaklar birbirini beklemez
        self._queues = {}  # source_id -> [item, ...]

        # Paylasilan durum (thread-safe erisim icin lock)
        self.lock = threading.Lock()
        self.phase = "scan"  # "scan" veya "download"
        self.cached = 0
        self.downloaded = 0
        self.not_found = 0
        self.errors = 0
        self.scanned = 0
        self.scan_total = len(items)
        self.remaining = 0  # indirilecek kalan
        # Sekme basina bekleyen kutuk satirlari
        self.log_queue = []       # indirilenler
        self.missing_queue = []   # kaynakta bulunamayanlar
        self.error_queue = []     # indirilemeyenler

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
            # Onbellekteki "tefsir yok" isaretcisi de bulunamayan
            # sayilir; aksi halde ikinci acilista sekme bos gorunur
            is_missing = is_cached and manager.cache.is_not_found_file(
                item["source_id"], item["surah"],
                item["tefsir_id"], item["ayah"]
            )

            with self.lock:
                self.scanned += 1
                if is_missing:
                    self.not_found += 1
                    self.missing_queue.append(
                        downloader.failure_entry(
                            item, tr.DL_REASON_NOT_FOUND
                        )["label"]
                    )
                elif is_cached:
                    self.cached += 1
                else:
                    uncached.append(item)

        if self._cancelled:
            self.finished.emit(self.stats())
            return

        # Faz 2: Indirme - kaynak basina bir thread, her kaynak kendi
        # kuyrugunu kendi bekleme suresiyle sirali isler
        with self.lock:
            self.phase = "download"
            self.remaining = len(uncached)
            for item in uncached:
                self._queues.setdefault(item["source_id"], []).append(item)

        threads = []
        for source_id in self._queues:
            thread = threading.Thread(
                target=self._source_loop, args=(source_id,), daemon=True
            )
            threads.append(thread)
            thread.start()

        for thread in threads:
            thread.join()

        self.finished.emit(self.stats())

    def _source_loop(self, source_id: str):
        """Tek kaynagin kuyrugunu sirali isle (kendi thread'inde)."""
        manager = self._manager
        delay_range = manager.get_source_delay(source_id)
        queue = self._queues[source_id]

        for i, item in enumerate(queue):
            if self._cancelled:
                break

            # Beklenmeyen istisna bu ogeyi hata sayar, thread'i oldurmez
            result, _content, reason = manager.download_ayah_detailed(
                item["source_id"], item["tefsir_id"],
                item["surah"], item["ayah"],
                cancel_check=lambda: self._cancelled
            )

            with self.lock:
                if result == downloader.RESULT_DOWNLOADED:
                    self.downloaded += 1
                    self.log_queue.append(
                        "  " + downloader.item_label(item)
                    )
                elif result == downloader.RESULT_NOT_FOUND:
                    self.not_found += 1
                    self.missing_queue.append(
                        downloader.failure_entry(item, reason)["label"]
                    )
                elif result == downloader.RESULT_ERROR:
                    self.errors += 1
                    self.error_queue.append(
                        downloader.failure_entry(item, reason)["label"]
                    )
                self.remaining -= 1

            # Rate limiting: yalnizca bu kaynagin kuyrugunu bekletir.
            # Hata durumunda sunucuyu rahatlatmak icin daha uzun bekle
            if i < len(queue) - 1 and not self._cancelled:
                delay = random.uniform(*delay_range)
                if result == downloader.RESULT_ERROR:
                    delay *= 2
                # Kisa araliklarla iptal kontrolu
                elapsed = 0.0
                while elapsed < delay and not self._cancelled:
                    step = min(0.25, delay - elapsed)
                    time.sleep(step)
                    elapsed += step

    def stats(self) -> dict:
        """Bitis istatistikleri."""
        with self.lock:
            return {
                "cached": self.cached,
                "downloaded": self.downloaded,
                "not_found": self.not_found,
                "errors": self.errors,
            }

    def take_state(self) -> dict:
        """Anlik durumu ve bekleyen kutuk satirlarini al.

        Kutuk kuyruklari okundugu anda bosaltilir. Indirilenler cok
        hizli birikebildigi icin poll basina en fazla 50 satir alinir;
        bulunamayan ve hata satirlari ise eksiksiz aktarilir, kullanicinin
        gormesi gereken asil bilgi onlar.
        """
        with self.lock:
            if len(self.log_queue) <= 50:
                done_logs = self.log_queue[:]
            else:
                done_logs = self.log_queue[-50:]
            self.log_queue.clear()

            missing_logs = self.missing_queue[:]
            self.missing_queue.clear()
            error_logs = self.error_queue[:]
            self.error_queue.clear()

            return {
                "phase": self.phase,
                "cached": self.cached,
                "downloaded": self.downloaded,
                "not_found": self.not_found,
                "errors": self.errors,
                "remaining": self.remaining,
                "scanned": self.scanned,
                "scan_total": self.scan_total,
                "done_logs": done_logs,
                "missing_logs": missing_logs,
                "error_logs": error_logs,
            }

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

        # Kutuk sekmeleri: indirilenler / bulunamayanlar / hatalar
        self.log_tabs = DownloadLogTabs()
        layout.addWidget(self.log_tabs)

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

        state = self._worker.take_state()

        if state["phase"] == "scan":
            # Onbellek tarama fazı
            self.status_label.setText(tr.DOWNLOAD_SCAN_PHASE)
            self.progress_bar.setMaximum(state["scan_total"])
            self.progress_bar.setValue(state["scanned"])
            self.info_label.setText(
                f"{tr.DOWNLOAD_SCANNED.format(state['scanned'], state['scan_total'])} / "
                f"{tr.DOWNLOAD_CACHED.format(state['cached'])}"
            )
        else:
            # Indirme fazi
            self.status_label.setText(tr.DOWNLOAD_DL_PHASE)
            islenen = (
                state["downloaded"] + state["not_found"] + state["errors"]
            )
            total_to_dl = islenen + state["remaining"]
            self.progress_bar.setMaximum(total_to_dl if total_to_dl > 0 else 1)
            self.progress_bar.setValue(islenen)
            self.info_label.setText(
                tr.DOWNLOAD_SUMMARY.format(
                    state["cached"], state["downloaded"],
                    state["not_found"], state["errors"]
                )
                + f" / {tr.DOWNLOAD_REMAINING.format(state['remaining'])}"
            )

        self.log_tabs.add_done(state["done_logs"])
        self.log_tabs.add_missing(state["missing_logs"])
        self.log_tabs.add_errors(state["error_logs"])

    def _on_finished(self, stats):
        self._timer.stop()
        self._poll_progress()  # son durumu goster
        self._finished = True
        if self._cancelling:
            # Iptal istenmisti; thread bittigine gore artik kapanabiliriz
            super().reject()
            return

        self.status_label.setText(tr.DOWNLOAD_COMPLETE)

        # Bulunamayan ya da hata varsa pencere kendiliginden kapanmaz:
        # kullanici hangi ayetlerin eksik kaldigini gormeden devam
        # etmesin. Her sey indiyse eski davranis surer.
        if self.log_tabs.problem_count():
            self.log_tabs.show_first_problem()
            self.cancel_btn.setText(tr.DOWNLOAD_BTN_CLOSE)
            self.cancel_btn.setEnabled(True)
            return

        self.accept()

    def _cancel(self):
        """Iptal butonu; is bitmisse ayni buton pencereyi kapatir."""
        if self._finished:
            self.accept()
            return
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
