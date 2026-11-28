"""0.13.1: Windows paketi _ctypes/libffi-8.dll yüzünden çöküyordu."""

import builtins
import os
import re
from pathlib import Path

import src.main as m

KOK = Path(__file__).resolve().parents[1]


def _spec_listesi():
    spec = (KOK / "packaging" / "windows" / "tefsir-defteri.spec").read_text()
    blok = re.search(r"KOKTEN_ATILACAK_DLL = \{(.*?)\}", spec, re.S).group(1)
    return spec, set(re.findall(r'"([^"]+)"', blok))


def test_spec_yalniz_acik_listeyi_atar():
    spec, liste = _spec_listesi()
    assert "libfontconfig-1.dll" in liste
    assert "gtk_dll" not in spec
    for dll in ("libffi-8.dll", "zlib1.dll", "libbz2-1.dll", "liblzma-5.dll",
                "libexpat-1.dll", "libgcc_s_seh-1.dll",
                "libwinpthread-1.dll", "libstdc++-6.dll"):
        assert dll not in liste
    for ad in liste:
        assert re.match(r"lib(fontconfig|pango|cairo|harfbuzz|freetype)", ad)


def test_ctypes_yoksa_set_native_env_cokmez(monkeypatch):
    gercek = builtins.__import__

    def sahte(ad, *a, **k):
        if ad == "ctypes":
            raise ImportError("DLL load failed while importing _ctypes")
        return gercek(ad, *a, **k)

    monkeypatch.setattr(m.sys, "platform", "win32")
    monkeypatch.setattr(builtins, "__import__", sahte)
    monkeypatch.setenv("TD_DENEME", "")
    assert m._set_native_env("TD_DENEME", "x") == []
    assert os.environ["TD_DENEME"] == "x"


def test_dll_dizini_ortam_ayarindan_once_eklenir(tmp_path, monkeypatch):
    fonts = tmp_path / "gtk" / "etc" / "fonts"
    fonts.mkdir(parents=True)
    (tmp_path / "gtk" / "bin").mkdir()
    (fonts / "fonts.conf").write_text("<fontconfig/>")
    sira = []
    monkeypatch.setenv("WEASYPRINT_DLL_DIRECTORIES", "")
    monkeypatch.setattr(m.sys, "_MEIPASS", str(tmp_path), raising=False)
    monkeypatch.setattr(os, "add_dll_directory",
                        lambda p: sira.append("dll"), raising=False)
    monkeypatch.setattr(m, "_set_native_env",
                        lambda n, v: sira.append(n), raising=True)
    m._prepare_frozen_environment()
    assert sira[0] == "dll" and "FONTCONFIG_PATH" in sira


def test_pdf_sinamasi_duman_testinden_sonra():
    yml = (KOK / ".github" / "workflows" / "windows-yayin.yml").read_text()
    assert yml.index("Paket duman testi") < yml.index("pdf_sinama.sh")


def test_flatpak_apt_yeniden_dener():
    yml = (KOK / ".github" / "workflows" / "flatpak-yayin.yml").read_text()
    satirlar = [s for s in yml.splitlines() if "apt-get" in s and
                ("update" in s or "install" in s)]
    assert satirlar and all("Acquire::Retries" in s for s in satirlar)
