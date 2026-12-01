"""0.16.0: yonlendirme penceresinde sonuc listesi sikismasin."""
import os
from types import SimpleNamespace
from unittest import mock

import pytest

from src.core.project import Project

os.environ.setdefault("QT_QPA_PLATFORM", "offscreen")


@pytest.fixture(scope="module")
def qt_app():
    pytest.importorskip("PyQt6.QtWidgets", exc_type=ImportError)
    import PyQt6.QtWebEngineWidgets  # noqa: F401  (QApplication oncesi)
    from PyQt6.QtWidgets import QApplication
    return QApplication.instance() or QApplication(["tefsir-defteri-test"])


def _dialog(tmp_path, n_sources=1, n_results=10, size=None):
    from src.core.crossref_detector import CrossRefDetector
    from src.gui.crossref_dialog import CrossRefDialog
    tafsirs = {f"{i:03d}-001": {"source_id": f"{i:03d}",
                                "source_tefsir_id": "001", "name": f"T{i}"}
               for i in range(1, n_sources + 1)}
    sources = {f"{i:03d}": {"name": f"Kaynak {i}", "cross_ref_keyword": "bkz:"}
               for i in range(1, n_sources + 1)}
    det = CrossRefDetector(mock.Mock(), tafsirs, sources, {})
    p = Project()
    p.create(name="PB", description="", project_dir=tmp_path,
             ayahs=[{"surah": 2, "ayah": 1}], tafsirs=list(tafsirs))
    refs = [SimpleNamespace(
        surah=2, ayah=1, ref_ayah=i + 2, tafsir_name="Uzun Tefsir Adı",
        ref_id=f"r{i}", suspicious=False, suspicion_reason="",
        snippet="bkz:", tafsir_id="001-001")
        for i in range(n_results)]
    d = CrossRefDialog(p, det, [{"no": 2, "name": "Bakara"}],
                       initial_results=refs)
    if size:
        d.resize(*size)
    d.show()
    from PyQt6.QtWidgets import QApplication
    QApplication.processEvents()
    return d


def _min_beklenen(d):
    tree = d._result_tree
    return tree.header().height() + 3 * d._row_height()


@pytest.mark.parametrize("n_sources", [1, 6])
def test_liste_acilista_birkac_satir_gosterir(qt_app, tmp_path, n_sources):
    d = _dialog(tmp_path, n_sources=n_sources)
    assert d._result_tree.height() > _min_beklenen(d)
    d.close()


def test_en_kucuk_boyutta_da_liste_sikismaz(qt_app, tmp_path):
    d = _dialog(tmp_path, n_sources=6, size=(650, 500))
    assert d._result_tree.height() > _min_beklenen(d)
    d.close()


def test_liste_buyuyen_alandir(qt_app, tmp_path):
    d = _dialog(tmp_path)
    once = d._result_tree.height()
    kelime = d._keyword_scroll.height()
    d.resize(d.width(), d.height() + 200)
    from PyQt6.QtWidgets import QApplication
    QApplication.processEvents()
    assert d._result_tree.height() >= once + 150
    assert d._keyword_scroll.height() == kelime
    d.close()


def test_dugme_sutunu_kesilmez(qt_app, tmp_path):
    d = _dialog(tmp_path, size=(650, 500))
    tree = d._result_tree
    item = tree.topLevelItem(0)
    for col in (3, 4):
        btn = tree.itemWidget(item, col)
        assert tree.columnWidth(col) >= btn.sizeHint().width()
    assert not tree.horizontalScrollBar().isVisible()
    d.close()
