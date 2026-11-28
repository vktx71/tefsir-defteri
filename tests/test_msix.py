"""Windows paket kimliği, güncelleyici sınırları ve mağaza manifesti."""

import ctypes
from pathlib import Path
import runpy
from types import SimpleNamespace
import xml.etree.ElementTree as ET

from PIL import Image
import pytest

from src.core import updater
from src.utils import windows_package

ROOT = Path(__file__).resolve().parents[1]
MSIX = ROOT / 'packaging/windows/msix'
render_manifest = runpy.run_path(str(MSIX / 'manifest_hazirla.py'))['render_manifest']


@pytest.mark.parametrize('status,expected', [(122, True), (0, True), (15700, False), (5, False)])
def test_windows_paket_api(monkeypatch, status, expected):
    calls = []

    def get_name(length, buffer):
        assert ctypes.cast(length, ctypes.POINTER(ctypes.c_uint32)).contents.value == 0
        assert buffer is None
        calls.append(True)
        return status

    monkeypatch.setattr(windows_package.platform, 'system', lambda: 'Windows')
    monkeypatch.setattr(ctypes, 'WinDLL', lambda *a, **k: SimpleNamespace(
        GetCurrentPackageFullName=get_name), raising=False)
    assert windows_package.is_msix_package() is expected
    assert calls == [True]
    assert get_name.restype is ctypes.c_int32
    assert get_name.argtypes == [ctypes.POINTER(ctypes.c_uint32), ctypes.c_wchar_p]


@pytest.mark.parametrize('error', [AttributeError, OSError])
def test_api_yoksa_klasik_windows(monkeypatch, error):
    monkeypatch.setattr(windows_package.platform, 'system', lambda: 'Windows')

    def unavailable(*a, **k):
        raise error('API yok')

    monkeypatch.setattr(ctypes, 'WinDLL', unavailable, raising=False)
    assert windows_package.is_msix_package() is False


def test_windows_disinda_api_cagrilmaz(monkeypatch):
    monkeypatch.setattr(windows_package.platform, 'system', lambda: 'Linux')
    monkeypatch.setattr(ctypes, 'WinDLL', lambda *a, **k: pytest.fail('Windows API'), raising=False)
    assert windows_package.is_msix_package() is False


@pytest.mark.parametrize('frozen,system,msix,expected', [
    (True, 'Windows', False, True), (True, 'Windows', True, False),
    (False, 'Windows', False, False), (True, 'Linux', False, False),
])
def test_guncelleyici_yalniz_klasik_pakette(monkeypatch, frozen, system, msix, expected):
    monkeypatch.setattr(updater.sys, 'frozen', frozen, raising=False)
    monkeypatch.setattr(updater.platform, 'system', lambda: system)
    monkeypatch.setattr(updater, 'is_msix_package', lambda: msix)
    assert updater.is_windows_bundle() is expected


def test_msix_ag_dosya_ve_kurulum_baslatmaz(monkeypatch, tmp_path):
    monkeypatch.setattr(updater, 'is_msix_package', lambda: True)

    def forbidden(*a, **k):
        pytest.fail('MSIX içinde ağ, tarayıcı veya kurulum başlatıldı')

    import webbrowser
    monkeypatch.setattr(updater.requests, 'Session', forbidden)
    monkeypatch.setattr(updater.subprocess, 'Popen', forbidden)
    monkeypatch.setattr(webbrowser, 'open', forbidden)
    assert updater.fetch_latest_release() is None
    info = updater.UpdateInfo('9.0.0', 'https://github.com/a.exe', None, '')
    with pytest.raises(RuntimeError, match='Microsoft Store'):
        updater.download_installer(info, tmp_path)
    with pytest.raises(RuntimeError, match='Microsoft Store'):
        updater.launch_installer(tmp_path / 'setup.exe')
    updater.open_release_page()
    assert list(tmp_path.iterdir()) == []


def test_klasik_windows_kurulumu_baslatir(monkeypatch, tmp_path):
    monkeypatch.setattr(updater, 'is_msix_package', lambda: False)
    monkeypatch.setattr(updater.platform, 'system', lambda: 'Windows')
    calls = []
    monkeypatch.setattr(updater.subprocess, 'Popen', lambda *a, **k: calls.append((a, k)))
    installer = tmp_path / 'setup.exe'
    updater.launch_installer(installer)
    assert calls[0][0][0][0] == str(installer)
    assert '/SILENT' in calls[0][0][0]


@pytest.mark.parametrize('version,expected', [('0.14.3', '1.14.3.0'), ('1.0.0', '2.0.0.0'), ('1.2.3.0', '2.2.3.0')])
def test_manifest_kimlik_ve_surumu(tmp_path, version, expected):
    dest = tmp_path / 'AppxManifest.xml'
    publisher = 'CN=Test & Company'
    render_manifest(MSIX / 'AppxManifest.xml', dest, '12345.TefsirDefteri', publisher, version)
    root = ET.parse(dest).getroot()
    ns = {'m': 'http://schemas.microsoft.com/appx/manifest/foundation/windows10'}
    assert root.find('m:Identity', ns).attrib == {
        'Name': '12345.TefsirDefteri', 'Publisher': publisher,
        'Version': expected, 'ProcessorArchitecture': 'x64'}
    assert root.find('m:Properties/m:PublisherDisplayName', ns).text == 'Veysel Karani Tekgöz'
    assert root.find('m:Applications/m:Application', ns).get('Executable') == 'TefsirDefteri.exe'
    assert '__' not in dest.read_text()


@pytest.mark.parametrize('name,publisher,version', [
    ('', 'CN=Test', '0.14.3'), ('__PACKAGE_IDENTITY_NAME__', 'CN=Test', '0.14.3'),
    ('Test.App', '', '0.14.3'), ('Test.App', '__PUBLISHER_IDENTITY__', '0.14.3'),
    ('Test.App', 'CN=Test', '0.14.3.1'), ('Test.App', 'CN=Test', '0.14'),
    ('Test.App', 'CN=Test', '0.65536.0'), ('Test.App', 'CN=Test', '65535.0.0'),
])
def test_gecersiz_manifest_yazilmaz(tmp_path, name, publisher, version):
    dest = tmp_path / 'AppxManifest.xml'
    with pytest.raises(ValueError):
        render_manifest(MSIX / 'AppxManifest.xml', dest, name, publisher, version)
    assert not dest.exists()


def test_manifest_ikonlari():
    root = ET.parse(MSIX / 'AppxManifest.xml').getroot()
    foundation = '{http://schemas.microsoft.com/appx/manifest/foundation/windows10}'
    uap = '{http://schemas.microsoft.com/appx/manifest/uap/windows10}'
    properties = root.find(f'{foundation}Properties')
    visuals = root.find(f'{foundation}Applications/{foundation}Application/{uap}VisualElements')
    for name, size in [(properties.find(f'{foundation}Logo').text, 50),
                       (visuals.get('Square44x44Logo'), 44),
                       (visuals.get('Square150x150Logo'), 150)]:
        with Image.open(MSIX / name.replace('\\', '/')) as icon:
            assert icon.size == (size, size)
            assert icon.format == 'PNG'
