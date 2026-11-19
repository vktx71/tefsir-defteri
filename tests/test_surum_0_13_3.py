"""0.13.3: Proje Ayarları'nda 'Kapak yok' seçeneği ve kutuların erişilebilir adları."""
import os

import pytest

os.environ.setdefault("QT_QPA_PLATFORM", "offscreen")
pytest.importorskip("PyQt6.QtWidgets", exc_type=ImportError)

from src.i18n import tr  # noqa: E402


@pytest.fixture(scope="module")
def qt_app():
    from PyQt6.QtWidgets import QApplication
    return QApplication.instance() or QApplication(["tefsir-defteri-test"])


def _veri(tur):
    return {
        "name": "Deneme", "description": "Açıklama",
        "grouping_mode": "tafsir_based",
        "cover_settings": {"type": tur, "custom_path": None},
    }


def _dialog(tur, tmp_path):
    from src.gui.project_settings_dialog import ProjectSettingsDialog
    return ProjectSettingsDialog(_veri(tur), tmp_path)


@pytest.mark.parametrize("tur, radyo", [
    ("auto", "radio_auto"), ("custom", "radio_custom"), ("none", "radio_none"),
])
def test_kapak_turu_acilista_secilir(qt_app, tmp_path, tur, radyo):
    d = _dialog(tur, tmp_path)
    assert getattr(d, radyo).isChecked()


@pytest.mark.parametrize("tur", ["auto", "custom", "none"])
def test_kapak_turu_kaydedince_korunur(qt_app, tmp_path, tur):
    d = _dialog(tur, tmp_path)
    d.name_edit.setText("Yeni ad")
    d._save_and_close()
    assert d.get_data()["cover_settings"]["type"] == tur
    assert d.get_data()["name"] == "Yeni ad"


def test_kapak_yok_onizleme_bos(qt_app, tmp_path):
    d = _dialog("none", tmp_path)
    assert d.cover_label.pixmap() is None or d.cover_label.pixmap().isNull()
    assert d.cover_label.text() == tr.COVER_PREVIEW_NONE
    d.radio_auto.setChecked(True)
    assert d.cover_label.text() == ""
    d.radio_none.setChecked(True)
    d._save_and_close()
    assert d.get_data()["cover_settings"]["type"] == "none"


def test_ayarlar_kutularinin_adi(qt_app, tmp_path):
    d = _dialog("auto", tmp_path)
    assert d.name_edit.accessibleName() == "Proje Adı"
    assert d.desc_edit.accessibleName() == "Proje Açıklaması"
    assert d.pdf_font_size.accessibleName() == "Yazı boyutu"


def test_etiketler_kutulara_bagli(qt_app, tmp_path):
    from PyQt6.QtWidgets import QLabel
    d = _dialog("auto", tmp_path)
    bagli = {l.buddy() for l in d.findChildren(QLabel) if l.buddy()}
    assert {d.name_edit, d.desc_edit, d.pdf_font_size} <= bagli


def test_sihirbaz_kutularinin_adi(qt_app):
    from src.gui.project_wizard import SettingsPage
    p = SettingsPage([])
    assert p.name_edit.accessibleName() == "Proje Adı"
    assert p.desc_edit.accessibleName() == "Proje Açıklaması"
    assert p.path_edit.accessibleName() == "Proje Yolu"


def test_ayarlar_penceresi_kutularinin_adi(qt_app):
    from src.gui.settings_dialog import SettingsDialog
    d = SettingsDialog()
    assert d.theme_combo.accessibleName() == "Uygulama Teması"
    assert d.cache_edit.accessibleName() == "Önbellek Dizini"
    assert d.project_dir_edit.accessibleName() == "Varsayılan Proje Dizini"
