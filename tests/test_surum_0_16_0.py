"""0.16.0: capraz referans yok sayma, arka plan taramasi, durum cubugu sayaci."""
import os
from unittest import mock

import pytest

os.environ.setdefault("QT_QPA_PLATFORM", "offscreen")
pytest.importorskip("PyQt6.QtWidgets", exc_type=ImportError)

from PyQt6.QtCore import Qt  # noqa: E402
import PyQt6.QtWebEngineWidgets  # noqa: E402,F401  (QApplication oncesi)

from src.core.crossref_detector import CrossRef, make_ref_id  # noqa: E402
from src.core.project import Project  # noqa: E402
from src.i18n import tr  # noqa: E402


@pytest.fixture(scope="module")
def qt_app():
    from PyQt6.QtWidgets import QApplication
    return QApplication.instance() or QApplication(["tefsir-defteri-test"])


@pytest.fixture
def project(tmp_path):
    p = Project()
    p.create(name="CR", description="", project_dir=tmp_path,
             ayahs=[{"surah": 2, "ayah": 1}, {"surah": 2, "ayah": 2}],
             tafsirs=["001-001"])
    return p


def _ref(ref_ayah, ayah=1, nth=1):
    return CrossRef(
        source_id="s", tafsir_id="001-001", tafsir_name="T", surah=2,
        ayah=ayah, ref_ayah=ref_ayah, in_project=False, snippet="x",
        ref_id=make_ref_id("001-001", 2, ayah, ref_ayah, nth),
    )


# --- Proje dosyasi ---------------------------------------------------------

def test_yok_sayma_kaydedilir_ve_geri_okunur(project):
    r = _ref(8)
    project.set_crossref_ignored(r.ref_id)
    assert project.modified
    project.save()
    q = Project()
    q.open(project.path)
    assert q.is_crossref_ignored(r.ref_id)
    q.set_crossref_ignored(r.ref_id, False)
    assert not q.is_crossref_ignored(r.ref_id)


def test_bozuk_yok_sayma_alani_temizlenir(project):
    import json
    data = json.loads(project.path.read_text(encoding="utf-8"))
    data["crossref_ignored"] = ["a", 5, "", "a", None]
    project.path.write_text(json.dumps(data), encoding="utf-8")
    q = Project()
    q.open(project.path)
    assert q.data["crossref_ignored"] == ["a", "5"] or \
        q.data["crossref_ignored"] == ["a"]


def test_sayac_projedekini_ve_yok_sayilani_saymaz(project):
    refs = [_ref(2), _ref(8), _ref(9), _ref(9, ayah=2)]
    assert project.unresolved_crossref_count(refs) == 3
    project.set_crossref_ignored(refs[1].ref_id)
    assert project.unresolved_crossref_count(refs) == 2
    project.add_ayahs([{"surah": 2, "ayah": 9}])
    assert project.unresolved_crossref_count(refs) == 0


# --- Sihirbaz --------------------------------------------------------------

def test_sihirbazda_tarama_yok():
    from src.gui.project_wizard import TafsirSelectionPage
    assert not hasattr(TafsirSelectionPage, "_check_crossrefs")


# --- Durum cubugu simgesi ---------------------------------------------------

def test_simge_sayi_ipucu_ve_klavye(qt_app):
    from src.gui.widgets.crossref_status_button import CrossRefStatusButton
    b = CrossRefStatusButton()
    assert b.text() == "0"
    assert b.focusPolicy() == Qt.FocusPolicy.StrongFocus
    b.set_count(3)
    assert b.text() == "3"
    assert b.accessibleName() == tr.CROSSREF_STATUS_TOOLTIP.format(3)
    b.set_state("scanning")
    assert "taranıyor" in b.toolTip()
    assert b.accessibleName() == b.toolTip()
    tiklama = mock.Mock()
    b.clicked.connect(tiklama)
    from PyQt6.QtGui import QKeyEvent
    from PyQt6.QtCore import QEvent
    b.keyPressEvent(QKeyEvent(QEvent.Type.KeyPress, Qt.Key.Key_Return,
                              Qt.KeyboardModifier.NoModifier))
    assert tiklama.call_count == 1


# --- Pencere ---------------------------------------------------------------

def _dialog(project, refs):
    from src.gui.crossref_dialog import CrossRefDialog
    detector = mock.Mock()
    detector.get_source_keywords.return_value = {}
    return CrossRefDialog(project, detector, [{"no": 2, "name": "Bakara"}],
                          initial_results=refs)


def test_pencere_yok_say_gizler_ve_geri_alir(qt_app, project):
    refs = [_ref(8), _ref(9)]
    d = _dialog(project, refs)
    tree = d._result_tree
    assert tree.topLevelItemCount() == 2
    yayilan = []
    d.results_changed.connect(yayilan.append)

    tree.itemWidget(tree.topLevelItem(0), 4).click()
    assert project.is_crossref_ignored(refs[0].ref_id)
    assert tree.topLevelItem(0).isHidden()
    assert yayilan and project.unresolved_crossref_count(yayilan[-1]) == 1

    # Diske de yazildi
    q = Project()
    q.open(project.path)
    assert q.is_crossref_ignored(refs[0].ref_id)

    d._show_ignored_cb.setChecked(True)
    item = tree.topLevelItem(0)
    assert not item.isHidden()
    assert item.text(2) == tr.CROSSREF_STATUS_IGNORED
    btn = tree.itemWidget(item, 4)
    assert btn.text() == tr.CROSSREF_UNIGNORE
    btn.click()
    assert not project.is_crossref_ignored(refs[0].ref_id)
    assert btn.text() == tr.CROSSREF_IGNORE


def test_pencere_yok_sayilani_baslangicta_gizler(qt_app, project):
    refs = [_ref(8)]
    project.set_crossref_ignored(refs[0].ref_id)
    d = _dialog(project, refs)
    assert d._result_tree.topLevelItem(0).isHidden()


# --- Ana pencere tarama denetimi ------------------------------------------

class _Sahte:
    """MainWindow'un tarama yontemlerini gercek pencere kurmadan dener."""

    def __init__(self, project, aktif):
        from src.gui.widgets.crossref_status_button import \
            CrossRefStatusButton
        self._project = project
        self._crossref_worker = None
        self._crossref_results = []
        self._crossref_generation = 0
        self._crossref_rescan_pending = False
        self._crossref_button = CrossRefStatusButton()
        self._bg_download_manager = mock.Mock()
        self._bg_download_manager.is_active.return_value = aktif
        self._cache = mock.Mock()
        self._tefsirs_config = {}
        self._sources_config = {}
        self._settings = {}


def _bagla():
    from src.gui.main_window import MainWindow
    for ad in ("_request_crossref_scan", "_on_crossref_scan_finished",
               "_update_crossref_count", "_reset_crossref_state",
               "_on_crossref_results_changed", "_make_crossref_detector"):
        setattr(_Sahte, ad, getattr(MainWindow, ad))


def test_indirme_surerken_tarama_bekler(qt_app, project):
    _bagla()
    w = _Sahte(project, aktif=True)
    with mock.patch("src.gui.main_window.CrossRefWorker") as W:
        w._request_crossref_scan()
        W.assert_not_called()
    assert w._crossref_rescan_pending
    assert w._crossref_button.state == "waiting"


def test_tarama_sonucu_sayaci_gunceller_ve_kapaninca_atilir(qt_app, project):
    _bagla()
    w = _Sahte(project, aktif=False)
    with mock.patch("src.gui.main_window.CrossRefWorker") as W:
        w._request_crossref_scan()
        W.return_value.start.assert_called_once()
    assert w._crossref_button.state == "scanning"
    w._on_crossref_scan_finished([_ref(2), _ref(8)], 0)
    assert w._crossref_button.text() == "1"
    assert w._crossref_button.state == "idle"

    # Proje kapandi: eski neslin sonucu sayaca yazilmaz
    w._reset_crossref_state()
    w._on_crossref_scan_finished([_ref(8)], 0)
    assert w._crossref_button.text() == "0"
