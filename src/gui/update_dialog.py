"""Guncelleme denetimi ve kurulum penceresi."""

from PyQt6.QtCore import QThread, pyqtSignal
from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QHBoxLayout, QLabel, QProgressBar, QPushButton,
)

from src.core import updater
from src.gui import msgbox
from src.i18n import tr


class UpdateCheckWorker(QThread):
    """Son surumu arka planda sorar; arayuzu bekletmez."""

    finished_check = pyqtSignal(object)   # UpdateInfo ya da None
    failed = pyqtSignal(str)

    def run(self):
        try:
            self.finished_check.emit(updater.fetch_latest_release())
        except Exception as e:  # ag, engel, bicim: hepsi kullaniciya ayni
            self.failed.emit(str(e))


class UpdateDownloadWorker(QThread):
    """Kurulum dosyasini indirir ve dogrular."""

    progress = pyqtSignal(int, int)
    done = pyqtSignal(object)  # Path
    failed = pyqtSignal(str)

    def __init__(self, info, parent=None):
        super().__init__(parent)
        self._info = info
        self._cancelled = False

    def cancel(self):
        self._cancelled = True

    def run(self):
        try:
            path = updater.download_installer(
                self._info,
                progress=lambda d, t: self.progress.emit(d, t),
                cancel_check=lambda: self._cancelled,
            )
            self.done.emit(path)
        except InterruptedError:
            pass
        except Exception as e:
            self.failed.emit(str(e))


class UpdateDownloadDialog(QDialog):
    """Indirme ilerlemesini gosterir; bitince kurulumu baslatir."""

    def __init__(self, info, parent=None):
        super().__init__(parent)
        self._info = info
        self.installer_path = None
        self.setWindowTitle(tr.UPDATE_TITLE)
        self.setMinimumWidth(420)

        layout = QVBoxLayout(self)
        layout.addWidget(QLabel(tr.UPDATE_DOWNLOADING.format(info.version)))
        self.progress_bar = QProgressBar()
        self.progress_bar.setRange(0, 0)
        layout.addWidget(self.progress_bar)
        self.status_label = QLabel("")
        layout.addWidget(self.status_label)

        btn_layout = QHBoxLayout()
        btn_layout.addStretch()
        self.cancel_btn = QPushButton(tr.BTN_CANCEL)
        self.cancel_btn.clicked.connect(self.reject)
        btn_layout.addWidget(self.cancel_btn)
        layout.addLayout(btn_layout)

        self._worker = UpdateDownloadWorker(info, self)
        self._worker.progress.connect(self._on_progress)
        self._worker.done.connect(self._on_done)
        self._worker.failed.connect(self._on_failed)
        self._worker.start()

    def _on_progress(self, done: int, total: int):
        if total:
            self.progress_bar.setRange(0, 100)
            self.progress_bar.setValue(int(done * 100 / total))
        self.status_label.setText(
            tr.UPDATE_PROGRESS.format(done // (1024 * 1024),
                                      total // (1024 * 1024))
        )

    def _on_done(self, path):
        self.installer_path = path
        self.accept()

    def _on_failed(self, message: str):
        msgbox.warning(self, tr.UPDATE_TITLE, tr.UPDATE_ERROR.format(message))
        self.reject()

    def reject(self):
        """Iptal: is parcacigi bitmeden pencere kapatilmaz.

        Ag okumasi 60 saniyeye kadar surebilir; bes saniyede bitmezse
        pencere acik kalir ve is parcacigi bittiginde kapanir. Calisan
        bir QThread'in sahibi yok edilirse uygulama coker.
        """
        if self._worker.isRunning():
            self._worker.cancel()
            if not self._worker.wait(5000):
                if not getattr(self, "_closing_after_worker", False):
                    self._closing_after_worker = True
                    self.status_label.setText(tr.DOWNLOAD_CANCELLING)
                    self._worker.finished.connect(self._finish_reject)
                return
        super().reject()

    def _finish_reject(self):
        QDialog.reject(self)


def run_update_flow(parent, info, silent: bool = False):
    """Yeni surumu sor, evet denirse indir ve kurulumu baslat.

    Kurulum baslatilirsa uygulamayi kapatmak icin True doner.
    """
    if updater.is_msix_package():
        return False
    if info is None:
        if not silent:
            msgbox.information(parent, tr.UPDATE_TITLE, tr.UPDATE_UP_TO_DATE)
        return False

    if not updater.is_windows_bundle():
        # Flatpak ya da kaynaktan kurulum: kurulum dosyasi ise yaramaz,
        # kullanici yayin sayfasina yonlendirilir
        if msgbox.question(
            parent, tr.UPDATE_TITLE,
            tr.UPDATE_AVAILABLE_MANUAL.format(info.version)
        ):
            updater.open_release_page()
        return False

    if not msgbox.question(
        parent, tr.UPDATE_TITLE, tr.UPDATE_AVAILABLE.format(info.version)
    ):
        return False

    dialog = UpdateDownloadDialog(info, parent)
    if dialog.exec() != QDialog.DialogCode.Accepted or not dialog.installer_path:
        return False

    try:
        updater.launch_installer(dialog.installer_path)
    except OSError as e:
        msgbox.warning(parent, tr.UPDATE_TITLE, tr.UPDATE_ERROR.format(e))
        return False
    return True
