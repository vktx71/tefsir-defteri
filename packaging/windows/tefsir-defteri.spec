# -*- mode: python ; coding: utf-8 -*-
# PyInstaller tarifi. Depo kokunden kosulur:
#   pyinstaller packaging/windows/tefsir-defteri.spec
#
# Iki calistirilabilir ayni dizini paylasir:
#   TefsirDefteri.exe       pencereli, konsol acmaz (menu kisayolu bunu acar)
#   tefsir-defteri-cli.exe  konsollu, komut satiri kullanimi icin
#
# "gtk" dizini varsa (MSYS2'den toplanan Pango kutuphaneleri) pakete
# eklenir; yoksa PDF disa aktarimi Windows'ta calismaz, digerleri calisir.

from pathlib import Path

from PyInstaller.utils.hooks import collect_data_files

ROOT = Path(SPECPATH).resolve().parents[1]

datas = [
    (str(ROOT / "config"), "config"),
    (str(ROOT / "resources"), "resources"),
    (str(ROOT / "docs"), "docs"),
]
for paket in ("weasyprint", "pyphen", "tinycss2", "cssselect2", "ebooklib"):
    datas += collect_data_files(paket)

gtk = ROOT / "build" / "gtk"
if gtk.is_dir():
    datas.append((str(gtk), "gtk"))

a = Analysis(
    [str(ROOT / "src" / "main.py")],
    pathex=[str(ROOT)],
    binaries=[],
    datas=datas,
    hiddenimports=[
        "PyQt6.QtWebEngineWidgets", "PyQt6.QtWebEngineCore",
        "PyQt6.QtWebChannel", "PyQt6.QtPrintSupport",
        "weasyprint", "ebooklib.epub", "lxml._elementpath", "PIL.ImageFont",
        "src.exporters.epub_exporter", "src.exporters.pdf_exporter",
        "src.exporters.html_exporter",
    ],
    hookspath=[],
    runtime_hooks=[],
    excludes=["tkinter", "pytest"],
    noarchive=False,
)
# Fontconfig/Pango ailesinin kok kopyasi paket kokune girmesin.
# PyInstaller bagimlilik taramasi (WeasyPrint/cffi uzerinden) ornegin
# libfontconfig-1.dll'i _internal kokune de koyabiliyor; kok kopya once
# yuklenirse fontconfig ayarini "..\etc\fonts" altinda, yani yanlis
# yerde arar. Yalniz bu acik liste atilir. libffi, zlib, bz2, lzma,
# expat, gcc, winpthread, stdc++ gibi Python eklentilerinin (_ctypes.pyd
# vb.) kendi dizininde aradigi DLL'ler KOKTE KALMALIDIR (0.13.0 coktu).
KOKTEN_ATILACAK_DLL = {
    "libfontconfig-1.dll",
    "libpango-1.0-0.dll", "libpangoft2-1.0-0.dll",
    "libpangowin32-1.0-0.dll", "libpangocairo-1.0-0.dll",
    "libcairo-2.dll", "libharfbuzz-0.dll", "libfreetype-6.dll",
}
if gtk.is_dir():
    a.binaries = [
        b for b in a.binaries
        if not (Path(b[0]).name.lower() in KOKTEN_ATILACAK_DLL
                and Path(b[0]).parent == Path("."))
    ]

pyz = PYZ(a.pure)

icon = str(ROOT / "resources" / "tefsir-defteri.ico")

exe_gui = EXE(
    pyz, a.scripts, [],
    exclude_binaries=True,
    name="TefsirDefteri",
    console=False,
    icon=icon,
)
exe_cli = EXE(
    pyz, a.scripts, [],
    exclude_binaries=True,
    name="tefsir-defteri-cli",
    console=True,
    icon=icon,
)
coll = COLLECT(
    exe_gui, exe_cli, a.binaries, a.datas,
    strip=False, upx=False,
    name="TefsirDefteri",
)
