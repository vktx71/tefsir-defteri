"""Arka plan indirme yasam dongusu Qt testleri (codex v0.6.1-dev-05).

Kapsam: rapor 05'teki 3, 4 ve 15 numarali bulgular.

- Durdurulamayan bir worker varken yeni indirme baslatilmamali ve
  mevcut worker referansi dusurulmemeli (bulgu 3).
- Artik yonetilmeyen bir worker'dan gec gelen sinyaller yeni isin
  durumunu degistirmemeli (bulgu 3).
- Eksik biten isten sonra ayrinti penceresi acik kalmali, yalniz
  eksiksiz bitiste kapanmali (bulgu 4).
- Kapanis beklemesi basarisizken pencere yok edilmemeli; zamanlayici
  worker bitince kapanisi kendisi tamamlamali (bulgu 5'in kalici
  test karsiligi, bulgu 15).
"""

import os
import threading

import pytest

os.environ.setdefault("QT_QPA_PLATFORM", "offscreen")

pytest.importorskip(
    "PyQt6.QtWidgets",
    reason="PyQt6 bu ortamda yok",
    exc_type=ImportError,
)


@pytest.fixture(scope="module")
def qt_app():
    from PyQt6.QtWidgets import QApplication

    # argv bos birakilirsa bazi Qt eklentileri baslatilirken duser;
    # program adi zorunlu
    return QApplication.instance() or QApplication(["tefsir-dizini-test"])


def _ogeler(adet=1):
    return [
        {"source_id": "001", "tefsir_id": "1", "surah": 1, "ayah": n,
         "tafsir_name": "Test Tefsiri"}
        for n in range(1, adet + 1)
    ]


# ---------------------------------------------------------------------
# Bulgu 3: durdurulamayan worker degistirilmez
# ---------------------------------------------------------------------

class _BosOnbellek:
    def is_cached(self, *args, **kwargs):
        return False


class _BloklayanIndirici:
    """Serbest birakilana kadar indirmeyi bitirmeyen sahte yonetici."""

    def __init__(self, engel: threading.Event):
        self.cache = _BosOnbellek()
        self._engel = engel
        self.basladi = threading.Event()

    def get_source_delay(self, source_id):
        return (0, 0)

    def download_ayah(self, *args, **kwargs):
        self.basladi.set()
        # Iptal bayragini bilerek dikkate almiyoruz: ag isteginin
        # ortasinda takilan gercek bir indirmeyi taklit eder
        self._engel.wait(30)
        return None


class _InatciWorker:
    """Iptal edilse de bitmeyen worker taklidi."""

    def __init__(self):
        self.cancelled = False

    def isRunning(self):
        return True

    def cancel(self):
        self.cancelled = True

    def wait(self, msecs=None):
        return False


class TestWorkerGecisi:

    def _yonetici(self, indirici=None):
        from src.gui.background_download_manager import (
            BackgroundDownloadManager
        )
        return BackgroundDownloadManager(indirici or object())

    def test_durdurulamayan_worker_referansi_korunur(self, qt_app):
        """Bekleme basarisizsa yeni worker olusturulmaz."""
        yonetici = self._yonetici()
        inatci = _InatciWorker()
        yonetici._worker = inatci
        yonetici._status = "cancelled"

        assert yonetici.start_download(_ogeler()) is False
        assert yonetici._worker is inatci
        assert inatci.cancelled is True

    def test_zaman_asimindan_sonra_yeni_is_baslamaz(self, qt_app):
        """Gercek QThread ile: iptal zaman asimi, ardindan yeni is."""
        from src.gui.background_download_manager import (
            BackgroundDownloadManager
        )

        engel = threading.Event()
        indirici = _BloklayanIndirici(engel)
        yonetici = BackgroundDownloadManager(indirici)
        # Testi 15 saniye bekletmemek icin durdurma siniri kisaltilir
        yonetici.STOP_WAIT_MSECS = 200

        try:
            assert yonetici.start_download(_ogeler()) is True
            ilk = yonetici._worker
            assert indirici.basladi.wait(10) is True

            # Worker takildi: iptal beklemesi zaman asimina ugrar
            assert yonetici.cancel_and_wait(100) is False
            # Eski hatanin giris yolu: durum "cancelled", is_active False
            assert yonetici.get_status() == "cancelled"
            assert yonetici.is_active() is False
            # ...ama thread gercekte halen calisiyor
            assert yonetici.is_worker_running() is True

            # Bu durumda yeni is baslatilmamali, referans korunmali
            assert yonetici.start_download(_ogeler(2)) is False
            assert yonetici._worker is ilk
            assert yonetici.is_worker_running() is True
        finally:
            engel.set()
            worker = yonetici._worker
            if worker is not None:
                worker.cancel()
                worker.wait(10000)

    def test_bayat_worker_sinyalleri_yok_sayilir(self, qt_app):
        """Artik yonetilmeyen worker yeni isin durumunu bozamaz."""
        from src.gui.background_download_manager import (
            BackgroundDownloadWorker
        )

        yonetici = self._yonetici()
        eski = BackgroundDownloadWorker(object(), [])
        yeni = BackgroundDownloadWorker(object(), [])

        yonetici._attach_worker(eski)
        yonetici._attach_worker(yeni)
        yonetici._worker = yeni
        yonetici._status = "downloading"

        gorulen = []
        yonetici.status_changed.connect(gorulen.append)

        eski.status_changed.emit("cancelled")
        assert gorulen == []
        assert yonetici.get_status() == "downloading"

        eski.finished.emit({
            "cached": 0, "downloaded": 0, "errors": 5, "cancelled": True
        })
        assert yonetici.get_status() == "downloading"
        assert yonetici.get_last_stats() == {}

        # Denetim: guncel worker'in sinyali islenir
        yeni.status_changed.emit("completed")
        assert gorulen == ["completed"]
        assert yonetici.get_status() == "completed"

    def test_baglantisi_kesilen_worker_sinyal_yaymaz(self, qt_app):
        """_detach_worker sonrasi sinyal yoneticiye hic ulasmaz."""
        from src.gui.background_download_manager import (
            BackgroundDownloadWorker
        )

        yonetici = self._yonetici()
        worker = BackgroundDownloadWorker(object(), [])
        yonetici._attach_worker(worker)
        yonetici._worker = worker
        yonetici._status = "downloading"

        yonetici._detach_worker(worker)
        yonetici._worker = None

        gorulen = []
        yonetici.status_changed.connect(gorulen.append)
        worker.status_changed.emit("completed")

        assert gorulen == []
        assert yonetici.get_status() == "downloading"


# ---------------------------------------------------------------------
# Bulgu 4: eksik biten iste ayrinti penceresi acik kalir
# ---------------------------------------------------------------------

def _sahte_yonetici_sinifi():
    from PyQt6.QtCore import QObject, pyqtSignal

    class _SahteYonetici(QObject):
        item_downloaded = pyqtSignal(str)

        def __init__(self, durum, stats=None):
            super().__init__()
            self._durum = durum
            self._stats = stats or {}

        def is_active(self):
            return self._durum in ("scanning", "downloading")

        def get_status(self):
            return self._durum

        def get_progress(self):
            return {"cached": 0, "downloaded": 0, "remaining": 0}

        def get_last_stats(self):
            return dict(self._stats)

    return _SahteYonetici


class TestAyrintiPenceresi:

    def _pencere(self, durum, stats=None):
        from src.gui.background_download_detail_dialog import (
            BackgroundDownloadDetailDialog
        )

        sahte = _sahte_yonetici_sinifi()(durum, stats)
        pencere = BackgroundDownloadDetailDialog(sahte)
        # Referans tutulmazsa sahte yonetici toplanabilir
        pencere._test_yonetici = sahte
        return pencere

    def _kapat(self, pencere):
        pencere._timer.stop()
        pencere.close()
        pencere.deleteLater()

    def test_hatali_bitiste_acik_kalir(self, qt_app):
        pencere = self._pencere(
            "completed_with_errors",
            {"cached": 1, "downloaded": 2, "errors": 3, "cancelled": False},
        )
        try:
            pencere.show()
            assert pencere.isVisible() is True

            pencere._update_progress()

            assert pencere.isVisible() is True
            assert "3" in pencere.info_label.text()
            assert pencere.status_label.text() != ""
            # Sayaclar dondugu icin yoklama da durur
            assert pencere._timer.isActive() is False
        finally:
            self._kapat(pencere)

    def test_iptalde_acik_kalir(self, qt_app):
        pencere = self._pencere(
            "cancelled",
            {"cached": 0, "downloaded": 1, "errors": 0, "cancelled": True},
        )
        try:
            pencere.show()
            pencere._update_progress()
            assert pencere.isVisible() is True
        finally:
            self._kapat(pencere)

    def test_eksiksiz_bitiste_kapanir(self, qt_app):
        pencere = self._pencere(
            "completed",
            {"cached": 4, "downloaded": 4, "errors": 0, "cancelled": False},
        )
        try:
            pencere.show()
            assert pencere.isVisible() is True

            pencere._update_progress()

            assert pencere.isVisible() is False
        finally:
            self._kapat(pencere)


# ---------------------------------------------------------------------
# Bulgu 5/15: kapanis worker bitmeden tamamlanmaz
# ---------------------------------------------------------------------

class _SahteDurumCubugu:
    def __init__(self):
        self.mesajlar = []

    def showMessage(self, mesaj):
        self.mesajlar.append(mesaj)


class _SahteZamanlayici:
    def __init__(self):
        self.durduruldu = False
        self.silindi = False

    def stop(self):
        self.durduruldu = True

    def deleteLater(self):
        self.silindi = True


class _SahteOlay:
    def __init__(self):
        self.kabul = False
        self.red = False

    def accept(self):
        self.kabul = True

    def ignore(self):
        self.red = True


class _SahteBgYonetici:
    def __init__(self, calisiyor, bekleme_sonucu=False):
        self._calisiyor = calisiyor
        self._bekleme_sonucu = bekleme_sonucu
        self.iptal_sayisi = 0

    def is_worker_running(self):
        return self._calisiyor

    def cancel(self):
        self.iptal_sayisi += 1

    def cancel_and_wait(self, msecs=15000):
        return self._bekleme_sonucu


class TestErtelenmisKapanis:

    def _pencere_modulu(self, monkeypatch):
        mw = pytest.importorskip(
            "src.gui.main_window",
            reason="PyQt6 WebEngine calisma zamani bu ortamda yok",
            exc_type=ImportError,
        )
        monkeypatch.setattr(mw.msgbox, "warning", lambda *a, **k: None)
        return mw

    def test_bekleme_basarisizsa_kapanis_ertelenir(self, qt_app,
                                                  monkeypatch):
        mw = self._pencere_modulu(monkeypatch)

        sahte = type("Pencere", (), {})()
        sahte._bg_download_manager = _SahteBgYonetici(
            calisiyor=True, bekleme_sonucu=False
        )
        sahte.statusBar = lambda: _SahteDurumCubugu()
        sahte.CLOSE_WAIT_MSECS = 10
        kurulan = []
        sahte._start_close_wait_timer = lambda: kurulan.append(True)

        sonuc = mw.MainWindow._stop_background_download(sahte)

        assert sonuc is False
        assert kurulan == [True]

    def test_worker_bittiyse_kapanis_kabul_edilir(self, qt_app,
                                                  monkeypatch):
        mw = self._pencere_modulu(monkeypatch)

        sahte = type("Pencere", (), {})()
        sahte._bg_download_manager = _SahteBgYonetici(calisiyor=False)
        sahte.statusBar = lambda: _SahteDurumCubugu()
        sahte.CLOSE_WAIT_MSECS = 10
        sahte._start_close_wait_timer = lambda: pytest.fail(
            "worker bitmisken zamanlayici kurulmamali"
        )

        assert mw.MainWindow._stop_background_download(sahte) is True

    def test_zamanlayici_worker_calisirken_kapatmaz(self, monkeypatch):
        mw = self._pencere_modulu(monkeypatch)

        sahte = type("Pencere", (), {})()
        yonetici = _SahteBgYonetici(calisiyor=True)
        sahte._bg_download_manager = yonetici
        zamanlayici = _SahteZamanlayici()
        sahte._close_wait_timer = zamanlayici
        sahte.close = lambda: pytest.fail(
            "worker calisirken pencere kapatilmamali"
        )

        mw.MainWindow._poll_close_wait(sahte)

        assert sahte._close_wait_timer is zamanlayici
        assert zamanlayici.durduruldu is False
        assert yonetici.iptal_sayisi == 1

    def test_zamanlayici_worker_bitince_kapatir(self, monkeypatch):
        mw = self._pencere_modulu(monkeypatch)

        sahte = type("Pencere", (), {})()
        sahte._bg_download_manager = _SahteBgYonetici(calisiyor=False)
        zamanlayici = _SahteZamanlayici()
        sahte._close_wait_timer = zamanlayici
        kapandi = []
        sahte.close = lambda: kapandi.append(True)

        mw.MainWindow._poll_close_wait(sahte)

        assert kapandi == [True]
        assert sahte._close_wait_timer is None
        assert zamanlayici.durduruldu is True
        assert zamanlayici.silindi is True

    def test_kapanis_olayi_reddedilir(self, monkeypatch):
        mw = self._pencere_modulu(monkeypatch)

        sahte = type("Pencere", (), {})()
        sahte._stop_background_download = lambda: False
        sahte.isMaximized = lambda: pytest.fail(
            "kapanis reddedilince ayar kaydina gecilmemeli"
        )
        olay = _SahteOlay()

        mw.MainWindow.closeEvent(sahte, olay)

        assert olay.red is True
        assert olay.kabul is False
