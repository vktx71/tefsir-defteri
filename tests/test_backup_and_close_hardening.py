"""Yedekleme ve kapanis yasam dongusu testleri (codex v0.6.1-dev-03).

Kapsam: rapor 03'teki 3, 4, 5, 6, 10 ve 13 numarali bulgular. Yedek
dosyasinin symlink hedefini ezmemesi, bozuk ana dosyanin saglam yedegin
ustune yazilmamasi, yedege de boyut sinirinin uygulanmasi, cikti adi
sinirinin sessizce ezmemesi, kaydetme hatasinda projenin kapatilmamasi,
bekleme basarisizken yoneticinin degistirilmemesi ve eksik biten isin
nihai durumunun yayilmasi sinanir.
"""

import json
import tempfile
from pathlib import Path

import pytest

from src.core.project import BACKUP_SUFFIX, MAX_TDP_BYTES, Project
from src.utils.path_utils import unique_output_path


@pytest.fixture
def temp_dir():
    with tempfile.TemporaryDirectory() as d:
        yield Path(d)


@pytest.fixture(autouse=True)
def isolated_home(tmp_path, monkeypatch):
    """Ayar dizinini (ve sahiplik kaydini) gecici bir eve tasi."""
    home = tmp_path / "home"
    home.mkdir()
    monkeypatch.setenv("HOME", str(home))
    monkeypatch.setattr(Path, "home", classmethod(lambda cls: home))
    return home


def _yeni_proje(temp_dir: Path) -> Project:
    project = Project()
    project.create(
        name="Yedek Testi",
        description="aciklama",
        project_dir=temp_dir / "proje",
        grouping_mode="tafsir_based",
        cover_type="auto",
        ayahs=[{"surah": 1, "ayah": 1}],
        tafsirs=["001-001"],
    )
    return project


# ---------------------------------------------------------------------
# Bulgu 13: yedek yazimi symlink izlemez
# ---------------------------------------------------------------------

class TestYedekSymlink:

    def test_yedek_symlink_hedefi_ezilmez(self, temp_dir):
        project = _yeni_proje(temp_dir)
        kurban = temp_dir / "victim.txt"
        kurban.write_text("dokunulmadi", encoding="utf-8")

        backup = Path(str(project.path) + BACKUP_SUFFIX)
        if backup.exists():
            backup.unlink()
        backup.symlink_to(kurban)

        project.data["description"] = "degisti"
        project.save()

        assert kurban.read_text(encoding="utf-8") == "dokunulmadi"
        assert not backup.is_symlink()
        assert json.loads(backup.read_text(encoding="utf-8"))["name"] == (
            "Yedek Testi"
        )


# ---------------------------------------------------------------------
# Bulgu 13: bozuk ana dosya saglam yedegin ustune yazilmaz
# ---------------------------------------------------------------------

class TestYedekBozulmasi:

    def test_bozuk_ana_dosya_yedegi_ezmez(self, temp_dir):
        project = _yeni_proje(temp_dir)
        project.data["description"] = "ikinci surum"
        project.save()

        backup = Path(str(project.path) + BACKUP_SUFFIX)
        saglam = backup.read_text(encoding="utf-8")

        # Ana dosya yarim yazma sonrasi bozuldu
        project.path.write_text("{bozuk", encoding="utf-8")

        project.data["description"] = "ucuncu surum"
        project.save()

        # Yedek hala saglam ilk surumu tutuyor olmali
        assert backup.read_text(encoding="utf-8") == saglam
        json.loads(backup.read_text(encoding="utf-8"))

    def test_bozuk_ana_dosya_yedekten_acilir(self, temp_dir):
        project = _yeni_proje(temp_dir)
        project.data["description"] = "yedeklenecek"
        project.save()
        tdp_path = project.path

        tdp_path.write_text("{bozuk", encoding="utf-8")

        yeniden = Project()
        yeniden.open(tdp_path)
        assert yeniden.data["name"] == "Yedek Testi"

    def test_buyuk_yedek_reddedilir(self, temp_dir):
        project = _yeni_proje(temp_dir)
        project.save()
        tdp_path = project.path
        backup = Path(str(tdp_path) + BACKUP_SUFFIX)

        # Sinirin uzerinde ama gecerli JSON olan bir yedek
        sisirilmis = dict(project.data)
        sisirilmis["description"] = "x" * (MAX_TDP_BYTES + 1024)
        backup.write_text(
            json.dumps(sisirilmis, ensure_ascii=False), encoding="utf-8"
        )
        assert backup.stat().st_size > MAX_TDP_BYTES

        tdp_path.write_text("{bozuk", encoding="utf-8")

        yeniden = Project()
        with pytest.raises(RuntimeError):
            yeniden.open(tdp_path)

    def test_symlink_yedek_okunmaz(self, temp_dir):
        project = _yeni_proje(temp_dir)
        project.save()
        tdp_path = project.path

        disari = temp_dir / "disaridaki.json"
        disari.write_text(
            json.dumps({"name": "sahte", "version": "1.0"}),
            encoding="utf-8",
        )
        backup = Path(str(tdp_path) + BACKUP_SUFFIX)
        if backup.exists():
            backup.unlink()
        backup.symlink_to(disari)

        tdp_path.write_text("{bozuk", encoding="utf-8")

        yeniden = Project()
        with pytest.raises(RuntimeError):
            yeniden.open(tdp_path)


# ---------------------------------------------------------------------
# Bulgu 10: cikti adi siniri dolunca mevcut dosya dondurulmez
# ---------------------------------------------------------------------

class TestCiktiAdiSiniri:

    def test_sinir_dolunca_mevcut_yol_dondurulmez(self, temp_dir):
        hedef = temp_dir / "belge.epub"
        hedef.write_text("mevcut", encoding="utf-8")
        for i in range(1, 4):
            (temp_dir / f"belge-{i}.epub").write_text("dolu", encoding="utf-8")

        sonuc = unique_output_path(hedef, limit=3)

        assert sonuc != hedef
        assert not sonuc.exists()
        assert hedef.read_text(encoding="utf-8") == "mevcut"

    def test_hicbir_aday_bos_degilse_hata(self, temp_dir, monkeypatch):
        hedef = temp_dir / "belge.epub"
        hedef.write_text("mevcut", encoding="utf-8")
        (temp_dir / "belge-1.epub").write_text("dolu", encoding="utf-8")

        # Rastgele son ek de dolu sayilsin
        monkeypatch.setattr(Path, "exists", lambda self: True)

        with pytest.raises(FileExistsError):
            unique_output_path(hedef, limit=1)


# ---------------------------------------------------------------------
# Bulgu 6: kaydetme hatasinda proje kapatilmaz
# ---------------------------------------------------------------------

class _SahteProje:
    """save() hata veren, kapatilip kapatilmadigi izlenen proje."""

    def __init__(self, hata=True):
        self.is_open = True
        self.modified = True
        self.closed = False
        self._hata = hata

    def save(self):
        if self._hata:
            raise RuntimeError("disk dolu")
        self.modified = False

    def close(self):
        self.closed = True


class TestProjeKapatma:

    def _pencere_modulu(self, monkeypatch):
        # Ana pencere modulu WebEngine'e baglidir; calisma zamani yoksa
        # test atlanir, boylece ortam eksikligi derlemeyi kirmaz
        mw = pytest.importorskip(
            "src.gui.main_window",
            reason="PyQt6 WebEngine calisma zamani bu ortamda yok",
            exc_type=ImportError,
        )
        monkeypatch.setattr(mw.msgbox, "warning", lambda *a, **k: None)
        return mw

    def test_kaydetme_hatasinda_kapatilmaz(self, monkeypatch):
        mw = self._pencere_modulu(monkeypatch)

        sahte = type("Pencere", (), {})()
        sahte._project = _SahteProje(hata=True)
        sahte._save_ui_state = lambda: None
        sahte._try_save_project = (
            lambda closing=False:
            mw.MainWindow._try_save_project(sahte, closing)
        )

        sonuc = mw.MainWindow._close_active_project(sahte)

        assert sonuc is False
        assert sahte._project.closed is False

    def test_kaydetme_basarilisa_kapatilir(self, monkeypatch):
        mw = self._pencere_modulu(monkeypatch)

        sahte = type("Pencere", (), {})()
        sahte._project = _SahteProje(hata=False)
        sahte._save_ui_state = lambda: None
        sahte._reset_crossref_state = lambda: None
        sahte._try_save_project = (
            lambda closing=False:
            mw.MainWindow._try_save_project(sahte, closing)
        )

        sonuc = mw.MainWindow._close_active_project(sahte)

        assert sonuc is True
        assert sahte._project.closed is True


# ---------------------------------------------------------------------
# Bulgu 3 ve 4: bekleme basarisizligi ve nihai durum yayini
# ---------------------------------------------------------------------

class _SahteWorker:
    """Iptali dikkate almayan, hep calisan worker taklidi."""

    def __init__(self, biter=False):
        self._biter = biter
        self.cancelled = False

    def isRunning(self):
        return not (self._biter and self.cancelled)

    def cancel(self):
        self.cancelled = True

    def wait(self, msecs=None):
        return bool(self._biter)


@pytest.fixture
def yonetici():
    pytest.importorskip(
        "PyQt6.QtCore",
        reason="PyQt6 bu ortamda yok",
        exc_type=ImportError,
    )
    from src.gui.background_download_manager import BackgroundDownloadManager

    return BackgroundDownloadManager(object())


class TestBeklemeBasarisizligi:

    def test_bekleme_basarisizsa_false_doner(self, yonetici):
        yonetici._worker = _SahteWorker(biter=False)
        assert yonetici.cancel_and_wait(10) is False
        assert yonetici.is_worker_running() is True

    def test_bekleme_basarisizsa_yonetici_degismez(self, yonetici):
        eski = yonetici._download_manager
        worker = _SahteWorker(biter=False)
        yonetici._worker = worker

        assert yonetici.set_download_manager(object()) is False
        assert yonetici._download_manager is eski
        assert yonetici._worker is worker

    def test_bekleme_basariliysa_yonetici_degisir(self, yonetici):
        yonetici._worker = _SahteWorker(biter=True)
        yeni = object()

        assert yonetici.set_download_manager(yeni) is True
        assert yonetici._download_manager is yeni
        assert yonetici._worker is None


class TestNihaiDurumYayini:

    def test_hatali_bitis_yayilir(self, yonetici):
        gorulen = []
        yonetici.status_changed.connect(gorulen.append)
        yonetici._status = "downloading"

        yonetici._on_finished({
            "cached": 0, "downloaded": 1, "errors": 2, "cancelled": False
        })

        assert "completed_with_errors" in gorulen
        assert yonetici.get_status() == "completed_with_errors"

    def test_iptal_bitisi_yayilir(self, yonetici):
        gorulen = []
        yonetici.status_changed.connect(gorulen.append)
        yonetici._status = "downloading"

        yonetici._on_finished({
            "cached": 0, "downloaded": 0, "errors": 0, "cancelled": True
        })

        assert "cancelled" in gorulen
        assert yonetici.get_status() == "cancelled"

    def test_eksiksiz_bitis_tekrar_yayilmaz(self, yonetici):
        gorulen = []
        yonetici._status = "completed"
        yonetici.status_changed.connect(gorulen.append)

        yonetici._on_finished({
            "cached": 3, "downloaded": 1, "errors": 0, "cancelled": False
        })

        assert gorulen == []
        assert yonetici.get_status() == "completed"
