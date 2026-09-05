"""Guncelleme denetimi: surum karsilastirma, yayin ayristirma, ozet dogrulama."""

import hashlib

import pytest

from src.core import updater
from src.core.updater import UpdateInfo, is_newer, parse_release, parse_version


class TestSurum:

    def test_parse(self):
        assert parse_version("v0.10.1") == (0, 10, 1)
        assert parse_version("0.9.0") == (0, 9, 0)
        assert parse_version("1.2.3-beta") == (1, 2, 3)
        assert parse_version("") == ()

    def test_karsilastirma(self):
        assert is_newer("0.10.0", "0.9.0") is True
        assert is_newer("0.9.0", "0.9.0") is False
        assert is_newer("0.8.3", "0.9.0") is False
        assert is_newer("sacma", "0.9.0") is False


def yayin(tag="v9.9.9", assets=None, **extra):
    data = {"tag_name": tag, "html_url": "https://github.com/x/y/releases/tag/" + tag,
            "assets": assets if assets is not None else [
                {"name": "TefsirDefteri-9.9.9-Kurulum.exe", "size": 5,
                 "browser_download_url": "https://github.com/x/y/releases/download/v9.9.9/TefsirDefteri-9.9.9-Kurulum.exe"},
                {"name": "TefsirDefteri-9.9.9-Kurulum.exe.sha256",
                 "browser_download_url": "https://github.com/x/y/releases/download/v9.9.9/TefsirDefteri-9.9.9-Kurulum.exe.sha256"},
            ]}
    data.update(extra)
    return data


class TestYayin:

    def test_yeni_surum_bulunur(self):
        info = parse_release(yayin(), current="0.9.0")
        assert info.version == "9.9.9"
        assert info.installer_url.endswith("Kurulum.exe")
        assert info.checksum_url.endswith(".sha256")
        assert info.size == 5

    def test_eski_surum_none(self):
        assert parse_release(yayin(tag="v0.1.0"), current="0.9.0") is None

    def test_on_surum_ve_taslak_atlanir(self):
        assert parse_release(yayin(prerelease=True), current="0.9.0") is None
        assert parse_release(yayin(draft=True), current="0.9.0") is None

    def test_kurulum_dosyasi_yoksa_none(self):
        assert parse_release(yayin(assets=[]), current="0.9.0") is None

    def test_ozet_yoksa_url_bos(self):
        info = parse_release(yayin(assets=[
            {"name": "TefsirDefteri-9.9.9-Kurulum.exe",
             "browser_download_url": "https://github.com/x/y/a.exe"}]),
            current="0.9.0")
        assert info.checksum_url is None


class TestIndirme:

    def test_ozet_uyusmazsa_dosya_silinir(self, tmp_path, monkeypatch):
        class Yanit:
            text = "0" * 64

        monkeypatch.setattr(updater, "safe_get", lambda *a, **k: (Yanit(), ""))

        def sahte_akit(session, url, dest, progress=None, cancel_check=None):
            dest.write_bytes(b"veri")

        monkeypatch.setattr(updater, "_stream_to_file", sahte_akit)
        info = UpdateInfo("9.9.9", "https://github.com/x", "https://github.com/x.sha256", "")
        with pytest.raises(RuntimeError):
            updater.download_installer(info, dest_dir=tmp_path)
        assert not list((tmp_path / "tefsir-defteri-guncelleme").glob("*.exe"))

    def test_ozet_uyusursa_yol_doner(self, tmp_path, monkeypatch):
        class Yanit:
            text = hashlib.sha256(b"veri").hexdigest() + "  dosya.exe\n"

        monkeypatch.setattr(updater, "safe_get", lambda *a, **k: (Yanit(), ""))
        monkeypatch.setattr(updater, "_stream_to_file",
                            lambda s, u, dest, progress=None, cancel_check=None:
                            dest.write_bytes(b"veri"))
        info = UpdateInfo("9.9.9", "https://github.com/x", "https://github.com/x.sha256", "")
        yol = updater.download_installer(info, dest_dir=tmp_path)
        assert yol.exists() and yol.name == "TefsirDefteri-9.9.9-Kurulum.exe"

    def test_ozet_yoksa_kurulmaz(self, tmp_path):
        info = UpdateInfo("9.9.9", "https://github.com/x", None, "")
        with pytest.raises(RuntimeError):
            updater.download_installer(info, dest_dir=tmp_path)


def test_paket_disinda_kapali(monkeypatch):
    monkeypatch.delattr(updater.sys, "frozen", raising=False)
    assert updater.is_windows_bundle() is False
