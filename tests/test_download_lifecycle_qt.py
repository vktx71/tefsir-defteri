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
- Kapatilan ayrinti pencereleri sinyal tuketmemeli ve yok edilmeli;
  yeni is eski ilerleme cubugu ile gunlugunu tasimamali (bulgu 22/23).
"""

import importlib
import os
import threading

import pytest

os.environ.setdefault("QT_QPA_PLATFORM", "offscreen")

pytest.importorskip(
    "PyQt6.QtWidgets",
    reason="PyQt6 bu ortamda yok",
    exc_type=ImportError,
)

# Qt WebEngine, herhangi bir QCoreApplication olusturulmadan ONCE ice
# aktarilmak zorundadir. Bu dosyanin ayrinti penceresi testleri modul
# kapsaminda bir QApplication olusturur; main_window o noktadan sonra
# yuklenmeye calisilirsa WebEngine calisir durumdayken bile ImportError
# alinir. Genis kapsamli bir importorskip bunu "ortam eksik" sanip bes
# kapanis testini sessizce atlar. Bu yuzden modul, hicbir Qt uygulamasi
# yokken (toplama asamasinda) burada yuklenir.
try:
    importlib.import_module("PyQt6.QtWebEngineWidgets")
except ImportError as _hata:  # WebEngine gercekten yok
    WEBENGINE_HATASI = _hata
    MAIN_WINDOW = None
    MAIN_WINDOW_HATASI = None
else:
    WEBENGINE_HATASI = None
    MAIN_WINDOW_HATASI = None
    try:
        MAIN_WINDOW = importlib.import_module("src.gui.main_window")
    except ImportError as _hata:  # beklenmeyen: test dusmeli, atlanmamali
        MAIN_WINDOW = None
        MAIN_WINDOW_HATASI = _hata


@pytest.fixture(scope="module")
def qt_app():
    from PyQt6.QtWidgets import QApplication

    # argv bos birakilirsa bazi Qt eklentileri baslatilirken duser;
    # program adi zorunlu
    return QApplication.instance() or QApplication(["tefsir-defteri-test"])


def test_kapanis_testleri_sessizce_atlanmaz():
    """Test kapisi: WebEngine varken kapanis testleri atlanmamali.

    Bu dosya tek basina calistirildiginda da main_window yuklenebilmeli;
    aksi halde bes kapanis testi ortam eksigi sanilarak kapsam disi
    kalir (bulgu 15).
    """
    if WEBENGINE_HATASI is not None:
        pytest.skip("PyQt6 WebEngine calisma zamani bu ortamda yok")
    assert MAIN_WINDOW is not None, (
        "WebEngine var ama src.gui.main_window yuklenemedi: "
        f"{MAIN_WINDOW_HATASI}"
    )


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

    def download_ayah_detailed(self, *args, **kwargs):
        from src.core import downloader

        icerik = self.download_ayah(*args, **kwargs)
        if icerik is None:
            return downloader.RESULT_ERROR, None, "sahte hata"
        return downloader.RESULT_DOWNLOADED, icerik, ""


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
            # Is bitmedigi icin durum ara durumda kalir; nihai
            # "cancelled" ancak worker sonucunu bildirince verilir
            assert yonetici.get_status() == "cancelling"
            assert yonetici.has_final_stats() is False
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
        item_missing = pyqtSignal(str)
        item_failed = pyqtSignal(str)

        def __init__(self, durum, stats=None, nihai=True):
            super().__init__()
            self._durum = durum
            self._stats = stats or {}
            self._nihai = nihai

        def is_active(self):
            return self._durum in ("scanning", "downloading")

        def get_status(self):
            return self._durum

        def get_progress(self):
            return {"cached": 0, "downloaded": 0, "remaining": 0}

        def get_last_stats(self):
            return dict(self._stats)

        def has_final_stats(self):
            return self._nihai

    return _SahteYonetici


class TestAyrintiPenceresi:

    def _pencere(self, durum, stats=None, nihai=True):
        from src.gui.background_download_detail_dialog import (
            BackgroundDownloadDetailDialog
        )

        sahte = _sahte_yonetici_sinifi()(durum, stats, nihai)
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
            # Yeni isi fark edebilmek icin yoklama seyrek olarak surer
            assert pencere._timer.isActive() is True
            assert pencere._timer.interval() == 1000
        finally:
            self._kapat(pencere)

    def test_iptalde_acik_kalir(self, qt_app):
        from src.i18n import tr

        pencere = self._pencere(
            "cancelled",
            {"cached": 0, "downloaded": 1, "errors": 2, "cancelled": True},
        )
        try:
            pencere.show()
            pencere._update_progress()

            assert pencere.isVisible() is True
            # Nihai sayaclar gosterilmeli, yoklama seyrek olarak surmeli
            assert pencere.info_label.text() == \
                tr.DOWNLOAD_SUMMARY.format(0, 1, 0, 2)
            assert pencere._timer.isActive() is True
            assert pencere._timer.interval() == 1000
        finally:
            self._kapat(pencere)

    def test_iptal_beklerken_dondurulmaz(self, qt_app):
        """Sayaclar nihai degilken pencere nihai duruma gecmemeli.

        `cancelled` durumu worker'in bittigini kanitlamaz; sonuc
        yazilmadan pencere dondurulursa kullanici bos ya da onceki ise
        ait sayaclari nihai sonuc sanir (bulgu 4).
        """
        pencere = self._pencere("cancelled", {}, nihai=False)
        try:
            pencere.show()
            pencere._update_progress()

            assert pencere.isVisible() is True
            assert pencere._timer.isActive() is True
        finally:
            self._kapat(pencere)

    def test_iptal_beklerken_kapanmaz(self, qt_app):
        """Nihai sonuc yokken `completed` durumu pencereyi kapatmamali."""
        pencere = self._pencere("completed", {}, nihai=False)
        try:
            pencere.show()
            pencere._update_progress()

            assert pencere.isVisible() is True
            assert pencere._timer.isActive() is True
        finally:
            self._kapat(pencere)

    def test_iptal_asamasinda_canli_sayaclar_gosterilir(self, qt_app):
        """`cancelling` durumunda yoklama surer ve durum bildirilir."""
        from src.i18n import tr

        pencere = self._pencere("cancelling", {})
        try:
            pencere.show()
            pencere._update_progress()

            assert pencere.isVisible() is True
            assert pencere._timer.isActive() is True
            assert pencere.status_label.text() == tr.DOWNLOAD_CANCELLING
            # Canli gorunum kalan sayacini tasir, nihai gorunum tasimaz
            assert pencere.info_label.text().endswith(
                tr.DOWNLOAD_REMAINING.format(0)
            )
        finally:
            self._kapat(pencere)

    def test_gercek_iptalde_nihai_sayaclar_beklenir(self, qt_app):
        """Gercek QThread: iptal sonrasi pencere worker'i bekler.

        Worker calisirken yoklama surmeli; ancak worker bitip sonucunu
        bildirdikten sonra nihai sayaclar gosterilip yoklama yavaslamali.
        """
        from src.gui.background_download_detail_dialog import (
            BackgroundDownloadDetailDialog
        )
        from src.gui.background_download_manager import (
            BackgroundDownloadManager
        )
        from src.i18n import tr

        engel = threading.Event()
        indirici = _BloklayanIndirici(engel)
        yonetici = BackgroundDownloadManager(indirici)
        pencere = None

        try:
            assert yonetici.start_download(_ogeler()) is True
            assert indirici.basladi.wait(10) is True

            pencere = BackgroundDownloadDetailDialog(yonetici)
            pencere.show()

            yonetici.cancel()

            # Iptal bayragi kondu ama worker bloke istegin ortasinda
            assert yonetici.is_worker_running() is True
            assert yonetici.get_status() == "cancelling"
            assert yonetici.has_final_stats() is False

            pencere._update_progress()
            assert pencere._timer.isActive() is True
            assert pencere.info_label.text().endswith(
                tr.DOWNLOAD_REMAINING.format(1)
            )

            # Worker serbest kalir ve sonucunu bildirir
            engel.set()
            worker = yonetici._worker
            assert worker.wait(10000) is True
            qt_app.processEvents()

            assert yonetici.has_final_stats() is True
            assert yonetici.get_status() == "cancelled"
            assert yonetici.get_last_stats().get("errors") == 1

            pencere._update_progress()
            assert pencere.isVisible() is True
            assert pencere._timer.isActive() is True
            assert pencere._timer.interval() == 1000
            assert pencere.info_label.text() == \
                tr.DOWNLOAD_SUMMARY.format(0, 0, 0, 1)
        finally:
            engel.set()
            worker = yonetici._worker
            if worker is not None:
                worker.cancel()
                worker.wait(10000)
            if pencere is not None:
                self._kapat(pencere)

    def test_yeni_is_onceki_sayaclari_tasimaz(self, qt_app):
        """Yeni is baslarken onceki isin nihai sayaclari silinmeli."""
        from src.gui.background_download_manager import (
            BackgroundDownloadManager
        )

        engel = threading.Event()
        indirici = _BloklayanIndirici(engel)
        yonetici = BackgroundDownloadManager(indirici)

        try:
            # Onceki isin sonucu
            yonetici._last_stats = {
                "cached": 9, "downloaded": 9, "errors": 9, "cancelled": True
            }
            yonetici._stats_final = True

            assert yonetici.start_download(_ogeler()) is True

            assert yonetici.get_last_stats() == {}
            assert yonetici.has_final_stats() is False
        finally:
            engel.set()
            worker = yonetici._worker
            if worker is not None:
                worker.cancel()
                worker.wait(10000)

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

    def test_kapatilan_pencere_yeniden_acilir(self, qt_app):
        """Kapat dugmesi referansi temizler; sonraki istekte yeni dialog acilir."""
        if MAIN_WINDOW is None:
            pytest.skip(
                "src.gui.main_window kullanilamiyor: "
                f"{WEBENGINE_HATASI or MAIN_WINDOW_HATASI}"
            )

        from PyQt6.QtWidgets import QMainWindow

        yonetici = _sahte_yonetici_sinifi()("downloading")
        ana_pencere = QMainWindow()
        ana_pencere._bg_download_manager = yonetici
        ana_pencere._download_detail_dialog = None

        try:
            MAIN_WINDOW.MainWindow._show_download_detail_dialog(ana_pencere)
            ilk = ana_pencere._download_detail_dialog
            qt_app.processEvents()
            assert ilk.isVisible() is True

            ilk.close_btn.click()
            qt_app.processEvents()
            assert ana_pencere._download_detail_dialog is None

            MAIN_WINDOW.MainWindow._show_download_detail_dialog(ana_pencere)
            ikinci = ana_pencere._download_detail_dialog
            qt_app.processEvents()
            assert ikinci is not ilk
            assert ikinci.isVisible() is True
        finally:
            if ana_pencere._download_detail_dialog is not None:
                self._kapat(ana_pencere._download_detail_dialog)
            ana_pencere.close()

    @pytest.mark.parametrize("bitirme_yolu", ["close", "accept"])
    def test_kapatilan_pencere_sinyal_tuketmez_ve_yok_edilir(
        self, qt_app, bitirme_yolu
    ):
        """Biten dialog gizli log biriktirmemeli ve Qt nesnesi kalmamali."""
        from PyQt6 import sip
        from PyQt6.QtCore import QCoreApplication, QEvent
        from PyQt6.QtWidgets import QMainWindow
        from src.gui.background_download_detail_dialog import (
            BackgroundDownloadDetailDialog
        )

        yonetici = _sahte_yonetici_sinifi()("downloading")
        ana_pencere = QMainWindow()
        pencere = BackgroundDownloadDetailDialog(yonetici, ana_pencere)

        pencere.show()
        getattr(pencere, bitirme_yolu)()

        # deleteLater islenmeden once bile sinyal baglantisi kesilmis olmali.
        yonetici.item_downloaded.emit("kapatildiktan sonra")
        assert pencere.log_tabs.done_list.count() == 0

        QCoreApplication.sendPostedEvents(
            None, QEvent.Type.DeferredDelete
        )
        qt_app.processEvents()
        assert sip.isdeleted(pencere) is True
        ana_pencere.close()

    def test_nihai_durumdan_sonra_yeni_is_canli_gosterilir(self, qt_app):
        """Nihai gorunumdeki dialog yeni is baslayinca tekrar canlanir."""
        from src.i18n import tr

        pencere = self._pencere(
            "cancelled",
            {"cached": 0, "downloaded": 0, "errors": 1, "cancelled": True},
        )
        yonetici = pencere._test_yonetici
        try:
            pencere.show()
            pencere._update_progress()
            assert pencere.info_label.text() == \
                tr.DOWNLOAD_SUMMARY.format(0, 0, 0, 1)
            assert pencere._timer.isActive() is True

            yonetici._durum = "downloading"
            yonetici._nihai = False
            pencere._timer.timeout.emit()

            assert pencere.status_label.text() == tr.DOWNLOAD_DL_PHASE
            assert pencere.info_label.text().endswith(
                tr.DOWNLOAD_REMAINING.format(0)
            )
            assert pencere._timer.interval() == 100
        finally:
            self._kapat(pencere)

    def test_yeni_is_onceki_cubugu_ve_gunlugu_temizler(self, qt_app):
        """Nihai gorunumden canli duruma geciste eski is gorunmemeli."""
        pencere = self._pencere(
            "cancelled",
            {"cached": 98, "downloaded": 0, "errors": 2,
             "cancelled": True},
        )
        yonetici = pencere._test_yonetici
        try:
            pencere.show()
            pencere._update_progress()
            yonetici.item_downloaded.emit("onceki is")

            # Nihai gorunumde cubuk dolu: 98 onbellek + 2 hata = 100
            assert pencere.progress_bar.value() == 100
            assert pencere.log_tabs.done_list.count() == 1

            yonetici._durum = "scanning"
            yonetici._nihai = False
            pencere._update_progress()

            assert pencere.progress_bar.value() == 0
            assert pencere.progress_bar.maximum() == 0
            assert pencere.log_tabs.done_list.count() == 0
        finally:
            self._kapat(pencere)

    def test_yeni_is_ilk_gunluk_satirlarini_korur(self, qt_app):
        """Ilk canli yoklamadan once gelen yeni is satirlari silinmemeli."""
        pencere = self._pencere(
            "cancelled",
            {"cached": 0, "downloaded": 0, "errors": 1,
             "cancelled": True},
        )
        yonetici = pencere._test_yonetici
        try:
            pencere.show()
            pencere._update_progress()
            yonetici.item_downloaded.emit("onceki is")

            yonetici._durum = "downloading"
            yonetici._nihai = False
            for sira in range(3):
                yonetici.item_downloaded.emit(f"yeni is {sira}")

            pencere._update_progress()

            assert pencere.progress_bar.value() == 0
            assert pencere.progress_bar.maximum() == 0
            assert pencere.log_tabs.done_list.count() == 3
            assert [
                pencere.log_tabs.done_list.item(sira).text()
                for sira in range(pencere.log_tabs.done_list.count())
            ] == [f"yeni is {sira}" for sira in range(3)]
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
        """main_window modulunu ver; yalniz gercek ortam eksiginde atla.

        WebEngine paketi hic yoksa test atlanir. Paket varken modul
        yuklenemiyorsa bu gercek bir hatadir; atlanmaz, test duser.
        """
        if WEBENGINE_HATASI is not None:
            pytest.skip(
                "PyQt6 WebEngine calisma zamani bu ortamda yok: "
                f"{WEBENGINE_HATASI}"
            )
        if MAIN_WINDOW is None:
            pytest.fail(
                "src.gui.main_window ice aktarilamadi: "
                f"{MAIN_WINDOW_HATASI}"
            )
        monkeypatch.setattr(
            MAIN_WINDOW.msgbox, "warning", lambda *a, **k: None
        )
        return MAIN_WINDOW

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
