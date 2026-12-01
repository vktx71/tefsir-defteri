"""0.16.0: yonlendirme penceresinde kelime grubu temaya uysun, ozet
listeyle tutarli olsun."""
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


@pytest.fixture
def tema(qt_app):
    """Uygulama stilini test icin ayarla, sonra eski haline dondur."""
    from src.gui.themes import get_theme_stylesheet
    eski = qt_app.styleSheet()

    def uygula(ad):
        qt_app.setStyleSheet(get_theme_stylesheet(ad))
    yield uygula
    qt_app.setStyleSheet(eski)


def _proc():
    from PyQt6.QtWidgets import QApplication
    QApplication.processEvents()


def _dialog(tmp_path, n_sources=1, pairs=((7, 15), (8, 15), (9, 15), (9, 10)),
            ignored=((9, 10),)):
    from src.core.crossref_detector import CrossRefDetector
    from src.gui.crossref_dialog import CrossRefDialog
    tafsirs = {f"001-{i:03d}": {"source_id": f"{i:03d}",
                                "source_tefsir_id": f"{i:03d}",
                                "name": f"Alt Tefsir {i}"}
               for i in range(1, n_sources + 1)}
    sources = {f"{i:03d}": {"name": f"Kaynak {i}", "cross_ref_keyword": "bkz:"}
               for i in range(1, n_sources + 1)}
    det = CrossRefDetector(mock.Mock(), tafsirs, sources, {})
    p = Project()
    p.create(name="Sems", description="", project_dir=tmp_path,
             ayahs=[{"surah": 91, "ayah": a} for a in (7, 8, 9, 15)],
             tafsirs=list(tafsirs))
    refs = [SimpleNamespace(
        surah=91, ayah=a, ref_ayah=r, tafsir_name="Tefsir Sitesi",
        ref_id=f"001-001/91:{a}->{r}#1", suspicious=False,
        suspicion_reason="", snippet="bkz:", tafsir_id="001-001")
        for a, r in pairs]
    for a, r in ignored:
        p.set_crossref_ignored(f"001-001/91:{a}->{r}#1", True)
    d = CrossRefDialog(p, det, [{"no": 91, "name": "Şems"}],
                       initial_results=refs)
    d.resize(900, 720)
    d.show()
    _proc()
    return d


def _zemin(d):
    """Kelime alaninin bos bir noktasindaki piksel rengi."""
    scroll = d._keyword_scroll
    img = d.grab().toImage()
    g = scroll.geometry()
    return img.pixelColor(g.right() - 5, g.top() + 3).name()


@pytest.mark.parametrize("ad,zemin", [("dark", "#1e1e2e"),
                                      ("light", "#eff1f5")])
def test_kelime_alani_tema_zeminini_alir(tema, tmp_path, ad, zemin):
    tema(ad)
    d = _dialog(tmp_path)
    assert _zemin(d) == zemin
    d.close()


@pytest.mark.parametrize("ad", ["dark", "light"])
def test_kelime_etiketi_tema_metin_rengini_alir(tema, tmp_path, ad):
    from PyQt6.QtGui import QPalette
    from PyQt6.QtWidgets import QLabel
    tema(ad)
    d = _dialog(tmp_path)
    beklenen = {"dark": "#cdd6f4", "light": "#4c4f69"}[ad]
    etiketler = d._keyword_group.findChildren(QLabel)
    assert etiketler
    for lbl in etiketler:
        renk = lbl.palette().color(QPalette.ColorRole.WindowText).name()
        assert renk == beklenen
    d.close()


@pytest.mark.parametrize("ad", ["dark", "light"])
@pytest.mark.parametrize("n", [1, 3, 6])
def test_kelime_alani_tam_satir_gosterir(tema, tmp_path, ad, n):
    tema(ad)
    d = _dialog(tmp_path, n_sources=n)
    scroll = d._keyword_scroll
    view = scroll.viewport()
    gorunen = min(n, d.KEYWORD_VISIBLE_ROWS)
    edits = list(d._keyword_inputs.values())
    # Gorunmesi gereken her satir tamamen gorunur
    for e in edits[:gorunen]:
        alt = e.mapTo(view, e.rect().bottomLeft()).y()
        assert alt < view.height(), (n, alt, view.height())
    # Fazlasi kaydirilir, ama sonraki satir pencereye yarim sizmaz
    if n > gorunen:
        e = edits[gorunen]
        ust = e.mapTo(view, e.rect().topLeft()).y()
        assert ust >= view.height() - 12
    else:
        assert not scroll.verticalScrollBar().isVisible()
    d.close()


def _gorunen_satirlar(d):
    tree = d._result_tree
    return [tree.topLevelItem(i) for i in range(tree.topLevelItemCount())
            if not tree.topLevelItem(i).isHidden()]


def test_ozet_yok_sayilani_ayrica_belirtir(qt_app, tmp_path):
    d = _dialog(tmp_path)
    satirlar = _gorunen_satirlar(d)
    assert [s.text(0).split("Ayet ")[-1] + "->" + s.text(1)
            for s in satirlar] == ["7->Ayet 15", "8->Ayet 15", "9->Ayet 15"]
    metin = d._status_label.text()
    assert "4 yönlendirme" in metin
    assert "3 tanesi listede" in metin
    assert "1 tanesi yok sayıldı" in metin
    # Gorunen satirlar gercekten agacin gorunur alaninda
    tree = d._result_tree
    for s in satirlar:
        r = tree.visualItemRect(s)
        assert r.isValid() and r.bottom() <= tree.viewport().height()
    d.close()


def test_yok_sayma_ozeti_gunceller(qt_app, tmp_path):
    d = _dialog(tmp_path, ignored=())
    assert "yok sayıldı" not in d._status_label.text()
    assert len(_gorunen_satirlar(d)) == 4
    ref = d._result_tree.topLevelItem(0).data(
        0, __import__("PyQt6.QtCore").QtCore.Qt.ItemDataRole.UserRole)
    d._toggle_ignore(ref)
    assert len(_gorunen_satirlar(d)) == 3
    assert "3 tanesi listede, 1 tanesi yok sayıldı" in d._status_label.text()
    d._show_ignored_cb.setChecked(True)
    assert len(_gorunen_satirlar(d)) == 4
    d.close()
