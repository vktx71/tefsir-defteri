"""MSIX menüsü, ayarlar ve güncelleme zamanlayıcısı gerçek Qt ile sınanır."""
import os
from types import SimpleNamespace

import pytest

os.environ.setdefault('QT_QPA_PLATFORM', 'offscreen')
pytest.importorskip('PyQt6.QtWebEngineWidgets', exc_type=ImportError)
from PyQt6.QtWidgets import QApplication
from src.gui import main_window, settings_dialog, update_dialog
from src.utils import windows_package
from src.core import updater
from src.i18n import tr


@pytest.fixture(scope='module')
def app():
    return QApplication.instance() or QApplication(['msix-test'])


@pytest.mark.parametrize('msix', [True, False])
def test_menu_ve_ayar(monkeypatch, app, msix):
    monkeypatch.setattr(windows_package, 'is_msix_package', lambda: msix)
    monkeypatch.setattr(main_window.MainWindow, '_schedule_update_check', lambda self: None)
    window = main_window.MainWindow()
    dialog = settings_dialog.SettingsDialog()
    try:
        actions = [action for menu in window.menuBar().actions() if menu.menu()
                   for action in menu.menu().actions() if action.text() == tr.MENU_CHECK_UPDATES]
        assert len(actions) == 1
        assert actions[0].isVisible() is (not msix)
        assert dialog.update_check.isEnabled() is (not msix)
    finally:
        dialog.deleteLater()
        window.deleteLater()


@pytest.mark.parametrize('msix,enabled,scheduled', [(True, True, False), (False, True, True), (False, False, False)])
def test_otomatik_kontrol(monkeypatch, msix, enabled, scheduled):
    monkeypatch.setattr(updater.sys, 'frozen', True, raising=False)
    monkeypatch.setattr(updater.platform, 'system', lambda: 'Windows')
    monkeypatch.setattr(updater, 'is_msix_package', lambda: msix)
    calls = []
    monkeypatch.setattr(main_window.QTimer, 'singleShot', lambda *a: calls.append(a))
    main_window.MainWindow._schedule_update_check(SimpleNamespace(_settings={'check_updates': enabled}))
    assert bool(calls) is scheduled
    if scheduled:
        assert calls[0][0] == 4000


def test_msix_elle_kontrol_ve_diyalog_yok(monkeypatch):
    monkeypatch.setattr(windows_package, 'is_msix_package', lambda: True)
    monkeypatch.setattr(updater, 'is_msix_package', lambda: True)
    monkeypatch.setattr(update_dialog, 'UpdateCheckWorker', lambda *a: pytest.fail('worker'))
    monkeypatch.setattr(update_dialog.msgbox, 'information', lambda *a: pytest.fail('dialog'))
    monkeypatch.setattr(update_dialog.msgbox, 'question', lambda *a: pytest.fail('dialog'))
    main_window.MainWindow._check_updates(SimpleNamespace())
    assert update_dialog.run_update_flow(None, None) is False
    assert update_dialog.run_update_flow(None, updater.UpdateInfo('9.0.0', '', '', '')) is False
