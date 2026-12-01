"""0.17.0: panel klavye gecisi, CLI yok sayma, PDF koyu tema."""
import json
import os
from pathlib import Path

import pytest

os.environ.setdefault("QT_QPA_PLATFORM", "offscreen")

from src.core.crossref_detector import CrossRef, make_ref_id  # noqa: E402
from src.core.project import Project  # noqa: E402
from src.utils import file_utils  # noqa: E402

KOK = Path(__file__).resolve().parent.parent


@pytest.fixture
def isolated_config(tmp_path, monkeypatch):
    config_dir = tmp_path / "config"
    config_dir.mkdir()
    monkeypatch.setattr(file_utils, "get_config_dir", lambda: config_dir)
    return config_dir


@pytest.fixture
def project(tmp_path):
    p = Project()
    p.create(name="CR", description="", project_dir=tmp_path / "proje",
             ayahs=[{"surah": 2, "ayah": 1}], tafsirs=["001-001"])
    p.save()
    return p


def _ref(index, ref_ayah):
    return CrossRef(
        source_id="s", tafsir_id="001-001", tafsir_name="T", surah=2,
        ayah=1, ref_ayah=ref_ayah, in_project=False, snippet="x",
        ref_id=make_ref_id("001-001", 2, 1, ref_ayah, 1), index=index,
    )


# --- 2. CLI yok sayma ------------------------------------------------------

@pytest.fixture
def sahte_tarama(monkeypatch):
    refs = [_ref(1, 5), _ref(2, 7)]
    from src import cli
    monkeypatch.setattr(cli.CrossRefDetector, "scan",
                        lambda self, *a, **k: list(refs))
    return refs


def run_cli(argv):
    import sys
    from unittest import mock
    from src import cli
    with mock.patch.object(sys, "argv", ["tefsir-defteri", *argv]):
        cli.run_cli()


def _json(capsys):
    return json.loads(capsys.readouterr().out)


def test_cli_ignore_unignore_kaydeder(isolated_config, project, capsys):
    rid = make_ref_id("001-001", 2, 1, 5, 1)
    run_cli(["crossref", "--project", str(project.path),
             "--ignore", rid, "--json"])
    assert _json(capsys) == [{"ref_id": rid, "ignored": True}]
    q = Project()
    q.open(project.path)
    assert q.is_crossref_ignored(rid)

    run_cli(["crossref", "--project", str(project.path),
             "--unignore", rid])
    assert "geri alındı" in capsys.readouterr().out
    q = Project()
    q.open(project.path)
    assert not q.is_crossref_ignored(rid)


def test_cli_yok_sayilan_suzulur(isolated_config, project, sahte_tarama,
                                 capsys):
    project.set_crossref_ignored(sahte_tarama[0].ref_id)
    project.save()
    run_cli(["crossref", "--project", str(project.path), "--json"])
    veri = _json(capsys)
    assert [d["ref_id"] for d in veri] == [sahte_tarama[1].ref_id]
    assert veri[0]["ignored"] is False

    run_cli(["crossref", "--project", str(project.path), "--json",
             "--include-ignored"])
    veri = _json(capsys)
    assert {d["ref_id"]: d["ignored"] for d in veri} == {
        sahte_tarama[0].ref_id: True, sahte_tarama[1].ref_id: False}

    run_cli(["crossref", "--project", str(project.path)])
    cikti = capsys.readouterr().out
    assert "1 yok sayılmış referans gizlendi" in cikti
    assert "Ayet 5" not in cikti


def test_cli_apply_yok_sayilani_eklemez(isolated_config, project,
                                        sahte_tarama, capsys):
    project.set_crossref_ignored(sahte_tarama[0].ref_id)
    project.save()
    run_cli(["crossref", "--project", str(project.path), "--apply",
             "--no-download"])
    q = Project()
    q.open(project.path)
    ayetler = {(a["surah"], a["ayah"]) for a in q.data["ayahs"]}
    assert (2, 7) in ayetler and (2, 5) not in ayetler


def test_cli_belgeleri_guncel():
    man = (KOK / "docs/cli-manual.md").read_text(encoding="utf-8")
    skill = (KOK / "docs/ajanlar/SKILL.md").read_text(encoding="utf-8")
    for bayrak in ("--include-ignored", "--ignore", "--unignore"):
        assert bayrak in man and bayrak in skill
    assert "--pdf-tema" in man


# --- 3. PDF koyu tema -------------------------------------------------------

def test_pdf_tema_yollari(tmp_path):
    from src.exporters.pdf_exporter import pdf_theme_outputs
    yol = tmp_path / "Kitap.pdf"
    koyu = tmp_path / "Kitap-koyu.pdf"
    assert pdf_theme_outputs(yol, "light") == [(yol, "light")]
    assert pdf_theme_outputs(yol, "dark") == [(koyu, "dark")]
    assert pdf_theme_outputs(yol, "both") == [(yol, "light"), (koyu, "dark")]
    assert pdf_theme_outputs(yol, "saçma") == [(yol, "light")]


def test_varsayilan_pdf_temasi_ayardan(isolated_config):
    from src.exporters.pdf_exporter import default_pdf_theme
    assert default_pdf_theme() == "light"
    ayar = file_utils.load_settings()
    ayar["pdf_theme"] = "both"
    file_utils.save_settings(ayar)
    assert default_pdf_theme() == "both"


def _kontrast(a, b):
    def lum(h):
        h = h.lstrip("#")
        c = [int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)]
        c = [x / 12.92 if x <= 0.03928 else ((x + 0.055) / 1.055) ** 2.4
             for x in c]
        return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]
    la, lb = sorted((lum(a), lum(b)), reverse=True)
    return (la + 0.05) / (lb + 0.05)


def test_koyu_renkler_wcag_aa():
    from src.exporters.pdf_exporter import DARK_PDF_COLORS as c
    assert c["background"] != "#000000"
    for anahtar in ("text", "heading_rule", "link", "accent"):
        assert _kontrast(c[anahtar], c["background"]) >= 4.5, anahtar


def test_koyu_basliga_css_girer():
    from src.exporters.pdf_exporter import PdfExporter, DARK_PDF_COLORS
    e = PdfExporter()
    assert DARK_PDF_COLORS["background"] in e._get_html_header("x", 12, "dark")
    assert DARK_PDF_COLORS["background"] not in e._get_html_header("x", 12)


def test_pdf_ikisi_birden_iki_dosya(tmp_path, isolated_config):
    from tests.helpers import weasyprint_gerekli
    weasyprint_gerekli()
    from src.exporters.pdf_exporter import PdfExporter
    p = Project()
    p.create(name="Kitap", description="", project_dir=tmp_path / "p")
    icerik = [{"surah_name": "Bakara", "ayah": 1, "tafsir_name": "T",
               "content": '<p style="color:#000">metin</p>',
               "language": "tr"}]
    hedef = tmp_path / "out" / "Kitap.pdf"
    assert PdfExporter().export(p, hedef, content_list=icerik,
                                pdf_theme="both")
    assert hedef.exists() and (tmp_path / "out" / "Kitap-koyu.pdf").exists()


def test_ayar_ve_disa_aktar_penceresi(qt_app, isolated_config):
    from src.gui.settings_dialog import SettingsDialog
    d = SettingsDialog()
    assert d.pdf_theme_combo.count() == 3
    ayar = file_utils.load_settings()
    ayar["pdf_theme"] = "dark"
    file_utils.save_settings(ayar)
    from src.gui.export_dialog import ExportDialog
    p = Project()
    p.create(name="K", description="", project_dir=isolated_config / "p")
    e = ExportDialog(p, None, {}, [], initial_format="pdf")
    assert e.pdf_theme_combo.currentData() == "dark"
    assert not e._pdf_theme_row.isHidden()
    e.format_combo.setCurrentIndex(e.format_combo.findData("epub"))
    assert e._pdf_theme_row.isHidden()


def test_e_kitap_belgesi():
    s = (KOK / "docs/nasil/e-kitap.html").read_text(encoding="utf-8")
    assert "PDF teması" in s and "-koyu" in s


# --- 1. Panel klavye gecisi -------------------------------------------------

@pytest.fixture(scope="module")
def qt_app():
    pytest.importorskip("PyQt6.QtWebEngineWidgets", exc_type=ImportError)
    from PyQt6.QtWidgets import QApplication
    return QApplication.instance() or QApplication(["tefsir-defteri-test"])


def _alan(n=3):
    from src.gui.reader_panel import SplittableReaderArea
    alan = SplittableReaderArea("dark", panel_count=n)
    alan.set_panel_count(n)
    for i, p in enumerate(alan.get_all_panels()):
        p.open_content(2, i + 1, "t", f"Bakara {i + 1} - T", "<p>x</p>")
    return alan


def test_f6_ileri_geri_doner(qt_app):
    alan = _alan(3)
    paneller = alan.get_all_panels()
    alan._on_panel_activated(paneller[0])
    duyurular = []
    alan.panel_switched.connect(duyurular.append)
    assert alan.cycle_active_panel(1) == "Panel 2: Bakara 2 - T"
    assert alan.get_active_panel() is paneller[1]
    alan.cycle_active_panel(1)
    alan.cycle_active_panel(1)
    assert alan.get_active_panel() is paneller[0]
    alan.cycle_active_panel(-1)
    assert alan.get_active_panel() is paneller[2]
    assert duyurular[-1] == "Panel 3: Bakara 3 - T"
    assert "etkin" in paneller[2].accessibleName()
    assert "etkin" not in paneller[0].accessibleName()


def test_odak_girince_panel_etkin(qt_app):
    alan = _alan(2)
    p1, p2 = alan.get_all_panels()
    alan._on_panel_activated(p1)
    icerik = p2._tab_widget.currentWidget()
    alan._on_focus_changed(None, icerik)
    assert alan.get_active_panel() is p2
    # Panel disi odak etkin paneli degistirmez
    from PyQt6.QtWidgets import QLineEdit
    alan._on_focus_changed(None, QLineEdit())
    assert alan.get_active_panel() is p2


def test_menude_f6_kisayollari(qt_app, isolated_config):
    from PyQt6.QtGui import QKeySequence
    from src.gui.main_window import MainWindow
    w = MainWindow()
    try:
        assert w._next_panel_action.shortcut() == QKeySequence("F6")
        assert w._prev_panel_action.shortcut() == QKeySequence("Shift+F6")
        assert w._next_panel_action in w._view_menu.actions()
    finally:
        w.close()


def test_okuma_paneli_belgesi():
    s = (KOK / "docs/nasil/okuma-paneli.html").read_text(encoding="utf-8")
    assert "<kbd>F6</kbd>" in s and "henüz yoktur" not in s
