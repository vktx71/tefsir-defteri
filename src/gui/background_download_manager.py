"""Arka plan indirme yöneticisi."""

import random
import threading
import time
from typing import Optional, Callable

from PyQt6.QtCore import QObject, QThread, pyqtSignal

from src.core import downloader
from src.i18n import tr


class BackgroundDownloadWorker(QThread):
    """Arka planda indirme yapan worker thread."""

    # Sinyaller
    progress_updated = pyqtSignal(int, int, int)  # cached, downloaded, remaining
    status_changed = pyqtSignal(str)  # "scanning", "downloading", "completed", "error", "cancelled"
    item_downloaded = pyqtSignal(str)  # log mesaji
    item_missing = pyqtSignal(str)  # kaynakta bulunamayan oge
    item_failed = pyqtSignal(str)  # indirilemeyen oge (sebebiyle)
    finished = pyqtSignal(dict)  # stats

    def __init__(self, download_manager, items):
        super().__init__()
        self._manager = download_manager
        self._items = items
        self._cancelled = False
        self._paused = False
        self._uncached = []  # İndirilecek öğeler listesi (tarama fazı)
        self._scanning_done = False  # Tarama tamamlandı mı
        # Kaynak bazında paralel indirme: her kaynak kendi kuyruğunu
        # kendi bekleme süresiyle işler, kaynaklar birbirini beklemez
        self._queues = {}      # source_id -> [item, ...]
        self._queue_pos = {}   # source_id -> işlenecek sıradaki indeks
        self._source_threads = {}  # source_id -> threading.Thread

        # Paylaşılan durum
        self.lock = threading.Lock()
        self.cached = 0
        self.downloaded = 0
        self.not_found = 0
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
            # Onbellekteki "tefsir yok" isaretcisi bulunamayan sayilir
            is_missing = is_cached and manager.cache.is_not_found_file(
                item["source_id"], item["surah"],
                item["tefsir_id"], item["ayah"]
            )

            with self.lock:
                self.scanned += 1
                if is_missing:
                    self.not_found += 1
                elif is_cached:
                    self.cached += 1
                else:
                    self._uncached.append(item)

            if is_missing:
                self.item_missing.emit(
                    downloader.failure_entry(
                        item, tr.DL_REASON_NOT_FOUND
                    )["label"]
                )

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
                "not_found": self.not_found,
                "errors": self.errors,
                "cancelled": True
            })
            return

        # Eğer indirilecek bir şey yoksa, hemen bitir
        if not self._uncached:
            self.status_changed.emit("all_cached")
            self.finished.emit({
                "cached": self.cached,
                "downloaded": 0,
                "not_found": self.not_found,
                "errors": 0,
                "cancelled": False
            })
            return

        # Faz 2: İndirme - kaynak başına bir thread, her kaynak kendi
        # kuyruğunu kendi bekleme süresiyle sıralı işler
        self.status_changed.emit("downloading")
        with self.lock:
            self.remaining = len(self._uncached)
            for item in self._uncached:
                self._queues.setdefault(item["source_id"], []).append(item)

        # Süpervizör döngüsü: bekleyen işi olan kaynaklara thread açar,
        # add_items ile sonradan gelen yeni kaynakları da yakalar
        while not self._cancelled:
            with self.lock:
                pending = [
                    sid for sid, queue in self._queues.items()
                    if self._queue_pos.get(sid, 0) < len(queue)
                ]
            for sid in pending:
                thread = self._source_threads.get(sid)
                if thread is None or not thread.is_alive():
                    thread = threading.Thread(
                        target=self._source_loop, args=(sid,),
                        daemon=True
                    )
                    self._source_threads[sid] = thread
                    thread.start()

            alive = any(
                t.is_alive() for t in self._source_threads.values()
            )
            if not pending and not alive:
                break
            time.sleep(0.2)

        for thread in self._source_threads.values():
            thread.join()

        # Nihai durum tek noktada hesaplanir: hata sayaci sifirdan
        # buyukse is "tamamlandi" degildir
        if self._cancelled:
            self.status_changed.emit("cancelled")
        elif self.errors:
            self.status_changed.emit("completed_with_errors")
        else:
            self.status_changed.emit("completed")

        self.finished.emit({
            "cached": self.cached,
            "downloaded": self.downloaded,
            "not_found": self.not_found,
            "errors": self.errors,
            "cancelled": self._cancelled
        })

    def _source_loop(self, source_id: str):
        """Tek kaynağın kuyruğunu sıralı işle (kendi thread'inde)."""
        manager = self._manager
        delay_range = manager.get_source_delay(source_id)
        queue = self._queues[source_id]

        while not self._cancelled:
            # Duraklat kontrolü
            while self._paused and not self._cancelled:
                time.sleep(0.1)
            if self._cancelled:
                break

            with self.lock:
                pos = self._queue_pos.get(source_id, 0)
                if pos >= len(queue):
                    break
                item = queue[pos]
                self._queue_pos[source_id] = pos + 1

            # Her öğe kendi hata sınırı içinde işlenir; beklenmeyen bir
            # istisna thread'i öldürüp sayaçları donduramaz
            result, _content, reason = manager.download_ayah_detailed(
                item["source_id"], item["tefsir_id"],
                item["surah"], item["ayah"],
                cancel_check=lambda: self._cancelled
            )

            with self.lock:
                if result == downloader.RESULT_DOWNLOADED:
                    self.downloaded += 1
                elif result == downloader.RESULT_NOT_FOUND:
                    self.not_found += 1
                elif result == downloader.RESULT_ERROR:
                    self.errors += 1
                self.remaining -= 1
                more = self._queue_pos[source_id] < len(queue)

            # Sinyaller kilit disinda yayilir: dinleyici yavassa
            # diger kaynak thread'leri sayac kilidinde beklemesin
            if result == downloader.RESULT_DOWNLOADED:
                self.item_downloaded.emit(downloader.item_label(item))
            elif result == downloader.RESULT_NOT_FOUND:
                self.item_missing.emit(
                    downloader.failure_entry(item, reason)["label"]
                )
            elif result == downloader.RESULT_ERROR:
                self.item_failed.emit(
                    downloader.failure_entry(item, reason)["label"]
                )

            self.progress_updated.emit(
                self.cached, self.downloaded, self.remaining
            )

            # Rate limiting: yalnızca bu kaynağın kuyruğunu bekletir.
            # Hata durumunda sunucuyu rahatlatmak için daha uzun bekle
            if more and not self._cancelled:
                delay = random.uniform(*delay_range)
                if result == downloader.RESULT_ERROR:
                    delay *= 2
                elapsed = 0.0
                while (elapsed < delay and not self._cancelled
                        and not self._paused):
                    step = min(0.25, delay - elapsed)
                    time.sleep(step)
                    elapsed += step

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

                if is_cached and self._manager.cache.is_not_found_file(
                    item["source_id"], item["surah"],
                    item["tefsir_id"], item["ayah"]
                ):
                    self.not_found += 1
                elif is_cached:
                    self.cached += 1
                elif self._scanning_done:
                    # İndirme fazı: doğrudan kaynak kuyruğuna ekle,
                    # süpervizör gerekirse yeni thread açar
                    self._queues.setdefault(
                        item["source_id"], []
                    ).append(item)
                    self.remaining += 1
                else:
                    # Tarama fazı: uncached listesine ekle
                    self._uncached.append(item)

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
    item_missing = pyqtSignal(str)  # kaynakta bulunamayan oge
    item_failed = pyqtSignal(str)  # indirilemeyen oge
    download_completed = pyqtSignal()  # indirme tamamlandı
    # Kuyruktaki çıktı iptal ya da hata yüzünden otomatik başlatılmadı;
    # (iptal_edildi, hata_sayisi)
    queued_export_blocked = pyqtSignal(bool, int)

    # Yeni is baslatilirken eski worker icin beklenecek en uzun sure
    STOP_WAIT_MSECS = 15000

    def __init__(self, download_manager, parent=None):
        super().__init__(parent)
        self._download_manager = download_manager
        self._worker: Optional[BackgroundDownloadWorker] = None
        # idle, scanning, downloading, cancelling, completed,
        # completed_with_errors, error, cancelled
        # "cancelling": iptal istendi ama worker henuz bitmedi; sayaclar
        # nihai degildir. Nihai "cancelled" yalnizca _on_finished'da verilir.
        self._status = "idle"
        self._queued_export = None  # Export kuyruğu
        self._last_stats = {}
        # Nihai sayaclar yazildi mi (worker bitti mi)
        self._stats_final = False

    def start_download(self, items: list) -> bool:
        """Indirme baslat; is gercekten baslatildiysa True dondur.

        Calisan bir worker varsa once gercekten durmus olmasi gerekir.
        Bildirilen durum ("cancelled") thread'in bittigini gostermez;
        yalnizca `isRunning()` gosterir. Durdurulamayan bir worker'in
        referansi birakilirsa gec gelen sinyaller yeni isin durumunu
        bozar ve QThread sahibiyle birlikte yok edilirse surec coker.
        Bu yuzden bekleme basarisizsa yeni worker olusturulmaz ve
        mevcut referans korunur.
        """
        eski = self._worker
        if eski is not None:
            if eski.isRunning():
                eski.cancel()
                # Worker bitene kadar durum ara duruma alinir; "cancelled"
                # nihai sayaclarla birlikte _on_finished'da verilir
                self._status = "cancelling"
                if not eski.wait(self.STOP_WAIT_MSECS):
                    return False
            # Bitmis worker'dan sirada kalmis sinyaller yeni isi
            # etkilemesin
            self._detach_worker(eski)
            self._worker = None

        if not items:
            self._status = "idle"
            return False

        # Yeni is basliyor: onceki isin sayaclari nihai sonuc gibi
        # gorunmesin
        self._last_stats = {}
        self._stats_final = False

        self._worker = BackgroundDownloadWorker(
            self._download_manager, items
        )
        self._attach_worker(self._worker)
        self._worker.start()
        self._status = "scanning"
        return True

    def _attach_worker(self, worker) -> None:
        """Worker sinyallerini yoneticinin yuvalarina bagla."""
        worker.progress_updated.connect(self._on_progress_updated)
        worker.status_changed.connect(self._on_status_changed)
        worker.item_downloaded.connect(self._on_item_downloaded)
        worker.item_missing.connect(self._on_item_missing)
        worker.item_failed.connect(self._on_item_failed)
        worker.finished.connect(self._on_finished)

    def _detach_worker(self, worker) -> None:
        """Artik yonetilmeyen worker'in sinyal baglantilarini kes."""
        if worker is None:
            return
        for ad in ("progress_updated", "status_changed",
                   "item_downloaded", "item_missing", "item_failed",
                   "finished"):
            sinyal = getattr(worker, ad, None)
            if sinyal is None:
                continue
            try:
                sinyal.disconnect()
            except (TypeError, RuntimeError):
                # Zaten bagli degil ya da nesne yok edilmis
                pass

    def _is_stale_sender(self) -> bool:
        """Sinyal artik yonetilmeyen bir worker'dan mi geldi?

        Baglanti kesilse bile kuyruga alinmis sinyaller ulasabilir.
        Dogrudan cagrilarda (test ve ic kullanim) `sender()` None olur;
        bu durumda sinyal bayat sayilmaz.
        """
        gonderen = self.sender()
        return gonderen is not None and gonderen is not self._worker

    def _on_progress_updated(self, cached: int, downloaded: int,
                             remaining: int):
        """Worker ilerlemesini disariya aktar."""
        if self._is_stale_sender():
            return
        self.progress_updated.emit(cached, downloaded, remaining)

    def _on_item_downloaded(self, log_msg: str):
        """Indirilen oge gunlugunu disariya aktar."""
        if self._is_stale_sender():
            return
        self.item_downloaded.emit(log_msg)

    def _on_item_missing(self, log_msg: str):
        """Kaynakta bulunamayan ogeyi disariya aktar."""
        if self._is_stale_sender():
            return
        self.item_missing.emit(log_msg)

    def _on_item_failed(self, log_msg: str):
        """Indirilemeyen ogeyi disariya aktar."""
        if self._is_stale_sender():
            return
        self.item_failed.emit(log_msg)

    def _on_status_changed(self, status: str):
        """Durum değişikliğini yönet."""
        if self._is_stale_sender():
            return
        self._status = status
        self.status_changed.emit(status)

    def _on_finished(self, stats: dict):
        """Worker bitti; gerçek sonuca göre durumu belirle.

        İptal edilmiş ya da bazı öğeleri indirememiş bir iş
        "tamamlandı" sayılmaz. Kuyruktaki dışa aktarım yalnızca iş
        eksiksiz bittiğinde kendiliğinden başlar; aksi halde kuyrukta
        bekletilir ve arayüze bildirilir.
        """
        if self._is_stale_sender():
            return

        self._last_stats = dict(stats or {})
        self._stats_final = True
        cancelled = bool(self._last_stats.get("cancelled"))
        try:
            errors = int(self._last_stats.get("errors") or 0)
        except (TypeError, ValueError):
            errors = 0

        if cancelled:
            final_status = "cancelled"
        elif errors:
            final_status = "completed_with_errors"
        else:
            final_status = "completed"

        # Worker kendi sayaclarina gore zaten dogru durumu yayar; yine
        # de nihai karar burada verilir ve dinleyiciler bu durumu
        # gormeden birakilmaz
        if self._status != final_status:
            self._status = final_status
            self.status_changed.emit(final_status)

        self.download_completed.emit()

        if not self._queued_export:
            return

        if cancelled or errors:
            self.queued_export_blocked.emit(cancelled, errors)
            return

        self.run_queued_export()

    def run_queued_export(self):
        """Kuyruktaki dışa aktarımı çalıştır."""
        callback = self._queued_export
        self._queued_export = None
        if callback:
            callback()

    def clear_queued_export(self):
        """Kuyruktaki dışa aktarımı iptal et."""
        self._queued_export = None

    def get_last_stats(self) -> dict:
        """Son biten işin sonuç sayaçlarını döndür."""
        return dict(self._last_stats)

    def has_final_stats(self) -> bool:
        """Sayaclar nihai mi (worker bitip sonucunu bildirdi mi)?

        Iptal istegi worker'i aninda durdurmaz. Durum bilgisi tek basina
        isin bittigini kanitlamaz; arayuz nihai sonucu ancak bu bayrak
        True iken gostermelidir.
        """
        return self._stats_final

    def set_download_manager(self, download_manager) -> bool:
        """Indirme yoneticisini degistir (onbellek dizini degisimi).

        Calisan bir worker eski yoneticiyi tutmaya devam edecegi icin
        once isin durdurulmus olmasi gerekir. Bekleme basarisiz olursa
        hicbir sey degistirilmez: calisan bir QThread'in referansi
        dusurulurse nesne yok edilirken surec cokebilir.

        Returns: yonetici gercekten degistiyse True
        """
        if self._worker is not None and self._worker.isRunning():
            if not self.cancel_and_wait():
                return False
        self._detach_worker(self._worker)
        self._download_manager = download_manager
        self._worker = None
        self._status = "idle"
        # Eski yoneticiye ait sonuc yeni baglamda nihai sayilmaz
        self._last_stats = {}
        self._stats_final = False
        return True

    def is_worker_running(self) -> bool:
        """Worker thread halen calisiyor mu (bildirilen durumdan bagimsiz)."""
        return self._worker is not None and self._worker.isRunning()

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
            return {
                "cached": 0, "downloaded": 0,
                "not_found": 0, "errors": 0, "remaining": 0
            }

        with self._worker.lock:
            return {
                "cached": self._worker.cached,
                "downloaded": self._worker.downloaded,
                "not_found": self._worker.not_found,
                "errors": self._worker.errors,
                "remaining": self._worker.remaining
            }

    def cancel(self):
        """İndirmeyi iptal et.

        Iptal bayragi worker'i aninda bitirmez; devam eden istek
        tamamlanana kadar sayaclar degismeye devam eder. Bu yuzden
        durum ara "cancelling" degerine alinir; nihai "cancelled"
        sayaclarla birlikte `_on_finished` icinde verilir.
        """
        if self._worker:
            self._worker.cancel()
            self._status = (
                "cancelling" if self._worker.isRunning() else "cancelled"
            )

    def cancel_and_wait(self, msecs: int = 15000) -> bool:
        """İndirmeyi iptal et ve worker gerçekten bitene kadar bekle.

        Pencere kapanışında çağrılır: çalışan bir QThread sahibiyle
        birlikte yok edilirse Qt süreci düşürür.

        Returns: worker temiz biçimde bittiyse True
        """
        self.clear_queued_export()
        worker = self._worker
        if worker is None:
            return True

        worker.cancel()
        if not worker.isRunning():
            self._status = "cancelled"
            return True

        self._status = "cancelling"
        return bool(worker.wait(msecs))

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
