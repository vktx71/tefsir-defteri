"""0.14.0: sürüm tutarlılığı, sihirbazda kapak dosyası denetimi, dışa aktarmada üzerine yazma sorusu."""
import os
import re
from pathlib import Path
from unittest import mock

import pytest

os.environ.setdefault("QT_QPA_PLATFORM", "offscreen")
pytest.importorskip("PyQt6.QtWidgets", exc_type=ImportError)

from src import __version__  # noqa: E402
from src.i18n import tr  # noqa: E402

KOK = Path(__file__).resolve().parent.parent


@pytest.fixture(scope="module")
def qt_app():
    from PyQt6.QtWidgets import QApplication
    return QApplication.instance() or QApplication(["tefsir-defteri-test"])


# --- Sürüm ---------------------------------------------------------------

def test_surum_her_yerde_ayni():
    assert __version__ == "0.14.0"
    py = (KOK / "pyproject.toml").read_text(encoding="utf-8")
    assert re.search(r'^version = "0\.14\.0"', py, re.M)
    assert "Sürüm: 0.14.0" in (KOK / "README.md").read_text(encoding="utf-8")
    meta = (KOK / "packaging/flatpak/"
            "io.github.vktx71.TefsirDefteri.metainfo.xml").read_text(
                encoding="utf-8")
    ilk = re.search(r'<release version="([^"]+)"', meta).group(1)
    assert ilk == "0.14.0"


# --- Sihirbaz kapak denetimi ---------------------------------------------

def _sayfa():
    from src.gui.project_wizard import SettingsPage
    return SettingsPage([])


def test_ozel_kapak_dosyasiz_ilerlemez(qt_app):
    p = _sayfa()
    p.radio_custom.setChecked(True)
    with mock.patch("src.gui.msgbox.warning") as uyari:
        assert p.validatePage() is False
    uyari.assert_called_once()
    assert uyari.call_args.args[2] == "Kapak dosyası seçmediniz."


def test_ozel_kapak_dosyayla_ilerler(qt_app, tmp_path):
    p = _sayfa()
    p.radio_custom.setChecked(True)
    p.cover_file_edit.setText(str(tmp_path / "k.png"))
    with mock.patch("src.gui.msgbox.warning") as uyari:
        assert p.validatePage() is True
    uyari.assert_not_called()
    assert p.get_settings()["custom_cover_path"] == str(tmp_path / "k.png")
    assert p.get_settings()["cover_type"] == "custom"


def test_otomatik_kapakta_degisiklik_yok(qt_app):
    p = _sayfa()
    assert p.radio_auto.isChecked()
    assert not p.cover_file_btn.isEnabled()
    with mock.patch("src.gui.msgbox.warning") as uyari:
        assert p.validatePage() is True
    uyari.assert_not_called()
    assert p.get_settings()["custom_cover_path"] == ""


def test_kapak_dosyasi_secimi_erisilebilir(qt_app):
    p = _sayfa()
    p.radio_custom.setChecked(True)
    assert p.cover_file_btn.isEnabled()
    assert p.cover_file_edit.accessibleName() == "Kapak dosyası"
    assert p.cover_file_btn.accessibleName()


def test_uyari_ekran_okuyucuya_adli(qt_app):
    from PyQt6.QtWidgets import QMessageBox
    from src.gui import msgbox
    yakalanan = {}

    def sahte_exec(self):
        yakalanan["ad"] = self.accessibleName()
        yakalanan["aciklama"] = self.accessibleDescription()
        return 0

    with mock.patch.object(QMessageBox, "exec", sahte_exec):
        msgbox.warning(None, tr.WARNING, tr.WIZARD_COVER_FILE_MISSING)
    assert yakalanan["aciklama"] == "Kapak dosyası seçmediniz."
    assert yakalanan["ad"] == tr.WARNING


# --- Soru penceresi klavye ------------------------------------------------

def test_soru_penceresi_klavye(qt_app):
    from PyQt6.QtWidgets import QMessageBox
    from src.gui import msgbox
    yakalanan = {}

    def sahte_exec(self):
        yakalanan["varsayilan"] = self.defaultButton().text()
        yakalanan["kacis"] = self.escapeButton().text()
        yakalanan["aciklama"] = self.accessibleDescription()
        return 0

    with mock.patch.object(QMessageBox, "exec", sahte_exec):
        msgbox.question(None, "Dosya var", "soru", default_no=True)
    assert yakalanan["varsayilan"] == tr.BTN_NO
    assert yakalanan["kacis"] == tr.BTN_NO
    assert yakalanan["aciklama"] == "soru"


# --- Dışa aktarmada üzerine yazma ------------------------------------------

def _start_export(tmp_path, dosya_var, cevap):
    from src.gui import export_dialog as ed
    exports = tmp_path / "exports"
    exports.mkdir()
    hedef = exports / "Deneme.epub"
    if dosya_var:
        hedef.write_bytes(b"eski")
    self = mock.MagicMock()
    self._check_missing_before_export.return_value = True
    self._project.project_dir = tmp_path
    self._project.name = "Deneme"
    exporter = mock.MagicMock(file_extension=".epub")
    self._export_manager.get_exporter.return_value = exporter
    with mock.patch.object(ed, "project_exports_dir", return_value=exports), \
            mock.patch.object(ed.msgbox, "question",
                              return_value=cevap) as soru, \
            mock.patch.object(ed, "ExportWorker") as worker:
        ed.ExportDialog._start_export(self)
    return soru, worker, hedef


def test_dosya_varsa_hayir_vazgecer(tmp_path):
    soru, worker, hedef = _start_export(tmp_path, True, False)
    soru.assert_called_once()
    assert "üzerine yazılsın mı?" in soru.call_args.args[2]
    worker.assert_not_called()
    assert hedef.read_bytes() == b"eski"


def test_dosya_varsa_evet_yazar(tmp_path):
    soru, worker, hedef = _start_export(tmp_path, True, True)
    soru.assert_called_once()
    worker.assert_called_once()
    assert worker.call_args.args[2] == hedef


def test_dosya_yoksa_sormaz(tmp_path):
    soru, worker, _ = _start_export(tmp_path, False, False)
    soru.assert_not_called()
    worker.assert_called_once()


# --- Sihirbazda "Kapak yok" ----------------------------------------------

def test_sihirbaz_kapak_yok_secenegi(qt_app):
    p = _sayfa()
    assert p.radio_none.text() == tr.WIZARD_COVER_NONE
    assert p.radio_none.accessibleName() == "Kapak Yok"
    p.radio_none.setChecked(True)
    assert not p.cover_file_btn.isEnabled()
    assert p.cover_label.text() == tr.COVER_PREVIEW_NONE
    with mock.patch("src.gui.msgbox.warning") as uyari:
        assert p.validatePage() is True
    uyari.assert_not_called()
    ayar = p.get_settings()
    assert ayar["cover_type"] == "none"
    assert ayar["custom_cover_path"] == ""
    p.radio_auto.setChecked(True)
    assert p.cover_label.text() == ""
    assert p.get_settings()["cover_type"] == "auto"


def test_kapak_yok_proje_kapaksiz_olusur(tmp_path):
    from src.core.project import Project
    pr = Project()
    pr.create(name="Kapaksız", description="", project_dir=tmp_path / "k",
              grouping_mode="tafsir_based", cover_type="none",
              ayahs=[], tafsirs=[])
    assert pr.data["cover_settings"]["type"] == "none"
    assert not (pr.project_dir / "auto_cover.png").exists()
