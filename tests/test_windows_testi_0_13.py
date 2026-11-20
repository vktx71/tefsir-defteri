"""0.13.0: Windows testinden çıkan istekler.

Windows'a özgü iki istekte (fontconfig, Arapça yazı tipi) gerçek Windows
yok; burada Linux'ta bozulmadığı ve gömmenin platformdan bağımsız
çalıştığı sınanır. Windows'taki asıl sınama CI'daki
packaging/windows/pdf_sinama.sh adımıdır.
"""

import io
import os
import zipfile
from datetime import datetime, timezone
from pathlib import Path

import pytest

from src.utils.path_utils import safe_filename


# --- Proje klasör adı ---------------------------------------------------

@pytest.mark.parametrize("ad, beklenen", [
    ("Fâtiha Çalışması", "Fatiha Calismasi"),
    ("Âl-i İmrân", "Al-i Imran"),
    ("Dînî Notlar û", "Dini Notlar u"),
    ("Café Şerh", "Cafe Serh"),
    ("ığüşöç", "igusoc"),
    ("../gizli", "_gizli"),
])
def test_sapkali_harf_duz_harfe_doner(ad, beklenen):
    assert safe_filename(ad) == beklenen


def _recent_kaydi(tmp_path, ad="Fâtiha Çalışması"):
    from src.utils.file_utils import add_recent_project

    klasor = tmp_path / safe_filename(ad)
    klasor.mkdir()
    tdp = klasor / f"{safe_filename(ad)}.tdp"
    tdp.write_text("{}", encoding="utf-8")
    add_recent_project(ad, str(tdp))
    return tdp


def test_proje_gorunen_adla_bulunur(tmp_path):
    from src.utils.file_utils import find_recent_project_by_name

    tdp = _recent_kaydi(tmp_path)
    assert find_recent_project_by_name("Fâtiha Çalışması") == str(tdp)
    assert find_recent_project_by_name("fâtiha çalışması") == str(tdp)
    assert find_recent_project_by_name("Fatiha Calismasi") == str(tdp)
    assert find_recent_project_by_name("Başka") is None


def test_cli_project_gorunen_ad_yoluyla_acilir(tmp_path, monkeypatch):
    import src.cli as cli

    tdp = _recent_kaydi(tmp_path)
    acilan = []

    class SahteProje:
        def open(self, yol):
            acilan.append(Path(yol))

    monkeypatch.setattr(cli, "Project", SahteProje)
    cli.open_project(str(tmp_path / "yok" / "Fâtiha Çalışması"))
    assert acilan == [tdp]


def test_cli_project_bulunamayinca_hata(tmp_path):
    import src.cli as cli

    with pytest.raises(SystemExit):
        cli.open_project(str(tmp_path / "Hiç Olmayan"))


# --- Son açılma saati ---------------------------------------------------

@pytest.fixture
def istanbul_saati(monkeypatch):
    if not hasattr(__import__("time"), "tzset"):
        pytest.skip("tzset yok")
    import time

    monkeypatch.setenv("TZ", "Europe/Istanbul")
    time.tzset()
    yield
    monkeypatch.undo()
    time.tzset()


def test_son_acilma_yerel_saatle(istanbul_saati):
    from src.utils.file_utils import recent_opened_local

    utc = datetime(2026, 11, 19, 11, 23, tzinfo=timezone.utc).isoformat()
    assert recent_opened_local(utc) == "19.11.2026 14:23"
    assert recent_opened_local(utc, "%Y-%m-%d") == "2026-11-19"


def test_son_acilma_eski_ve_bozuk_kayit():
    from src.utils.file_utils import recent_opened_local

    assert recent_opened_local("2026-01-02T03:04:05") == "02.01.2026 03:04"
    assert recent_opened_local("bozuk") == "bozuk"
    assert recent_opened_local("") == ""


# --- Pencere geometrisi -------------------------------------------------

def _fit(*args, **kw):
    pytest.importorskip("PyQt6.QtWidgets", exc_type=ImportError)
    os.environ.setdefault("QT_QPA_PLATFORM", "offscreen")
    from src.gui.main_window import fit_window_geometry

    return fit_window_geometry(*args, **kw)


EKRAN_720 = (0, 0, 1280, 680)  # görev çubuğu düşülmüş


def test_varsayilan_boyut_kucuk_ekrana_sigar():
    x, y, w, h = _fit((100, 100, 1200, 800), [EKRAN_720])
    assert (w, h) == (1200, 680)
    assert x + w <= 1280 and y + h <= 680 and x >= 0 and y >= 0


def test_sagdan_tasan_pencere_kaydirilir():
    assert _fit((500, 50, 1000, 600), [EKRAN_720]) == (280, 50, 1000, 600)


def test_ekran_disindaki_kayit_sifirlanir():
    # Eskiden bağlı ikinci ekranda kalmış konum
    x, y, w, h = _fit((3000, 200, 900, 600), [EKRAN_720])
    assert (w, h) == (1200, 680)
    assert (x, y) == (40, 0)


def test_ikinci_ekrandaki_pencere_orada_kalir():
    ekranlar = [EKRAN_720, (1280, 0, 1920, 1040)]
    assert _fit((1400, 100, 1200, 800), ekranlar) == (1400, 100, 1200, 800)


def test_ekran_bilgisi_yoksa_dokunulmaz():
    assert _fit((1, 2, 3, 4), []) == (1, 2, 3, 4)


# --- Diyanet sure haritası ----------------------------------------------

def test_diyanet_harita_hatasi_butun_ayetlere_tasinir(tmp_path):
    from src.core.cache import CacheManager
    from src.core.downloader import DownloadManager

    dm = DownloadManager(CacheManager(tmp_path), {"003": {}})
    istekler = []

    def sahte_indir(url, *a, **kw):
        istekler.append(url)
        dm._set_error("Ağ hatası (ConnectionError)")
        return None, False

    dm._download_raw = sahte_indir

    for ayet in (1, 2, 3):
        dm._set_error("")
        assert dm._download_diyanet({}, 1, ayet) is None
        neden = dm.take_last_error()
        assert neden == (
            "Sure listesi indirilemedi: Ağ hatası (ConnectionError)"
        ), ayet

    # Harita aynı koşuda yalnız bir kez istendi
    assert len(istekler) == 1

    # Başka sure ayrı istenir
    dm._download_diyanet({}, 2, 1)
    assert len(istekler) == 2


# --- Kapak boyutu -------------------------------------------------------

def _buyuk_kapak(yol: Path) -> Path:
    from PIL import Image

    img = Image.effect_noise((1696, 2528), 80).convert("RGBA")
    img.putpixel((0, 0), (0, 0, 0, 0))
    img.save(yol)
    return yol


def test_kapak_kucultulup_jpeg_olur(tmp_path):
    from PIL import Image

    from src.exporters.base import prepare_cover_image

    kapak = _buyuk_kapak(tmp_path / "auto_cover.png")
    once = kapak.read_bytes()
    veri, uzanti, mime = prepare_cover_image(kapak)

    assert (uzanti, mime) == (".jpg", "image/jpeg")
    assert len(veri) < len(once) / 3
    with Image.open(io.BytesIO(veri)) as img:
        assert img.format == "JPEG"
        assert img.mode == "RGB"
        assert img.height == 1600
        assert img.width == round(1696 * 1600 / 2528)
    # Özgün PNG yerinde
    assert kapak.read_bytes() == once


def test_kucuk_kapak_buyumez(tmp_path):
    from PIL import Image

    from src.exporters.base import prepare_cover_image

    yol = tmp_path / "k.png"
    Image.new("RGB", (10, 10), "white").save(yol)
    veri, uzanti, mime = prepare_cover_image(yol)
    assert veri == yol.read_bytes() and uzanti == ".png"


def test_bozuk_kapak_oldugu_gibi(tmp_path):
    from src.exporters.base import prepare_cover_image

    yol = tmp_path / "k.png"
    yol.write_bytes(b"png degil")
    assert prepare_cover_image(yol) == (b"png degil", ".png", "image/png")


# --- Gömülü Arapça yazı tipi --------------------------------------------

def test_yazi_tipi_dosyalari_pakette():
    from src.utils.fonts import FONT_FILES, font_paths, fonts_dir

    assert len(font_paths()) == len(FONT_FILES) == 2
    assert (fonts_dir() / "OFL.txt").is_file()


def test_sema_yalniz_izinli_dosyayi_verir():
    from src.utils.fonts import resolve_scheme_path, scheme_url

    assert resolve_scheme_path("/Amiri-Regular.ttf") is not None
    assert resolve_scheme_path("../OFL.txt") is None
    assert resolve_scheme_path("OFL.txt") is None
    assert resolve_scheme_path("/etc/passwd") is None
    assert scheme_url(Path("x/Amiri-Bold.ttf")) == "tdfont:Amiri-Bold.ttf"


class _Proje:
    name = "Fâtiha Sınama"
    description = "Deneme"
    project_dir = None
    export_settings = {}
    language = "tr"

    def __getattr__(self, ad):
        return None


def _icerik():
    return [{
        "tafsir_name": "Sınama", "tafsir_id": "100-001",
        "surah": 1, "ayah": 1, "surah_name": "Fâtiha",
        "content": '<p lang="ar" dir="rtl">بِسْمِ اللَّهِ الرَّحْمَٰنِ'
                   ' الرَّحِيمِ</p><p>Rahmân ve Rahîm.</p>',
    }]


def _cli_ile_proje(tmp_path):
    """Yerel kaynaklı gerçek proje; dışa aktarıcılar bunu kullanır."""
    import json
    import subprocess
    import sys

    depo = tmp_path / "depo"
    (depo / "sinama" / "001").mkdir(parents=True)
    (depo / "tefsir-kunye.json").write_text(json.dumps({
        "kaynak_adi": "Sınama", "kodlama": "utf-8",
        "tefsirler": [{"dizin": "sinama", "ad": "Sınama", "dil": "tr",
                       "tam": True}],
    }), encoding="utf-8")
    (depo / "sinama" / "001" / "001.htm").write_text(
        _icerik()[0]["content"], encoding="utf-8")
    kok = Path(__file__).resolve().parents[1]
    env = dict(os.environ)

    def cli(*args):
        return subprocess.run(
            [sys.executable, "-m", "src.main", *args], cwd=kok, env=env,
            capture_output=True, text=True, check=True)

    cli("kaynak", "ekle", "--yerel", str(depo))
    cli("new", "--name", "Fâtiha Sınama", "--ayahs", "1:1",
        "--tafsirs", "100-001", "--path", str(tmp_path / "projeler"),
        "--cover", "yok", "--no-download")
    proje = tmp_path / "projeler" / "Fatiha Sinama"
    assert (proje / "Fatiha Sinama.tdp").is_file()
    return cli, proje


def _pdf_acik_bayt(yol: Path) -> bytes:
    """PDF baytları ve açılmış FlateDecode akışları (yazı tipi adları için)."""
    import re
    import zlib

    ham = yol.read_bytes()
    parcalar = [ham]
    for m in re.finditer(rb"stream\r?\n", ham):
        try:
            parcalar.append(zlib.decompressobj().decompress(ham[m.end():]))
        except zlib.error:
            pass
    return b"".join(parcalar)


def test_epub_html_pdf_amiri_gomer(tmp_path):
    from tests.helpers import weasyprint_gerekli

    weasyprint_gerekli()
    cli, proje = _cli_ile_proje(tmp_path)
    kapak = _buyuk_kapak(tmp_path / "kapak.png")
    cli("cover", "--project", str(proje), "--image", str(kapak))

    epub = tmp_path / "c.epub"
    cli("export", "--format", "epub", "--project", str(proje),
        "--output", str(epub))
    with zipfile.ZipFile(epub) as z:
        adlar = z.namelist()
        assert any(a.endswith("fonts/Amiri-Regular.ttf") for a in adlar)
        assert any(a.endswith("fonts/Amiri-Bold.ttf") for a in adlar)
        assert any(a.endswith("cover.jpg") for a in adlar)
        assert not any(a.endswith("cover.png") for a in adlar)
        opf = next(z.read(a).decode() for a in adlar if a.endswith(".opf"))
        assert "fonts/Amiri-Regular.ttf" in opf
        css = next(z.read(a).decode() for a in adlar
                   if a.endswith("default.css"))
        assert "@font-face" in css and "../fonts/Amiri-Regular.ttf" in css
    assert epub.stat().st_size < 3_000_000

    html_cikti = tmp_path / "c.html"
    cli("export", "--format", "html", "--project", str(proje),
        "--output", str(html_cikti))
    metin = html_cikti.read_text(encoding="utf-8")
    assert "@font-face" in metin and "data:font/ttf;base64," in metin

    pdf = tmp_path / "c.pdf"
    sonuc = cli("export", "--format", "pdf", "--project", str(proje),
                "--output", str(pdf))
    assert "Fontconfig error" not in sonuc.stderr
    assert b"Amiri" in _pdf_acik_bayt(pdf)
    assert pdf.stat().st_size < 3_000_000


# --- Fontconfig ortamı ---------------------------------------------------

def test_native_env_linuxta_yalniz_os_environ(monkeypatch):
    import src.main as main

    monkeypatch.delenv("TD_SINAMA", raising=False)
    yazilan = main._set_native_env("TD_SINAMA", "deger")
    assert os.environ["TD_SINAMA"] == "deger"
    if os.name != "nt":
        assert yazilan == []


def test_frozen_ortam_fontconfig_yolunu_atar(tmp_path, monkeypatch):
    import sys

    import src.main as main

    fonts = tmp_path / "gtk" / "etc" / "fonts"
    fonts.mkdir(parents=True)
    (fonts / "fonts.conf").write_text("<fontconfig/>")
    (tmp_path / "gtk" / "bin").mkdir()
    monkeypatch.setattr(sys, "_MEIPASS", str(tmp_path), raising=False)
    for ad in ("FONTCONFIG_PATH", "FONTCONFIG_FILE",
               "WEASYPRINT_DLL_DIRECTORIES"):
        monkeypatch.delenv(ad, raising=False)
    cagrilar = []
    monkeypatch.setattr(main, "_set_native_env",
                        lambda a, d: cagrilar.append((a, d)) or [])
    if hasattr(os, "add_dll_directory"):
        monkeypatch.setattr(os, "add_dll_directory", lambda p: None)

    main._prepare_frozen_environment()

    assert ("FONTCONFIG_PATH", str(fonts)) in cagrilar
    assert ("FONTCONFIG_FILE", str(fonts / "fonts.conf")) in cagrilar


def test_spec_kok_dll_kopyasini_ayiklar():
    spec = (Path(__file__).resolve().parents[1]
            / "packaging" / "windows" / "tefsir-defteri.spec").read_text()
    assert "a.binaries = [" in spec and "KOKTEN_ATILACAK_DLL" in spec


# --- Erişilebilirlik ----------------------------------------------------

@pytest.fixture(scope="module")
def qt_app():
    pytest.importorskip("PyQt6.QtWebEngineWidgets", exc_type=ImportError)
    os.environ.setdefault("QT_QPA_PLATFORM", "offscreen")
    from PyQt6.QtWidgets import QApplication

    yield QApplication.instance() or QApplication(["tefsir-defteri-test"])


def test_agac_simge_dugmelerinin_adi_var(qt_app):
    from PyQt6.QtWidgets import QToolButton

    from src.gui.tree_view import TreeViewPanel

    agac = TreeViewPanel()
    adlar = [b.accessibleName() for b in agac.findChildren(QToolButton)]
    for beklenen in ("Tefsir bazlı gruplama", "Ayet bazlı gruplama",
                     "Ayet ekle/çıkar", "Tefsir ekle/çıkar"):
        assert beklenen in adlar
    assert all(a.strip() for a in adlar)


def test_proje_karti_klavyeyle_acilir(qt_app, tmp_path):
    from PyQt6.QtCore import Qt
    from PyQt6.QtGui import QKeyEvent
    from PyQt6.QtCore import QEvent

    from src.gui.welcome_widget import ProjectCard

    kart = ProjectCard({"path": str(tmp_path / "p.tdp"), "name": "Fâtiha",
                        "last_opened": "2026-11-19T11:23:00+00:00"})
    assert kart.focusPolicy() == Qt.FocusPolicy.StrongFocus
    assert kart.accessibleName() == "Projeyi aç: Fâtiha"
    assert kart._menu_btn.accessibleName() == "Proje menüsü"

    acilan = []
    kart.open_requested.connect(acilan.append)
    kart.keyPressEvent(QKeyEvent(QEvent.Type.KeyPress, Qt.Key.Key_Return,
                                 Qt.KeyboardModifier.NoModifier))
    assert acilan == [str(tmp_path / "p.tdp")]


def test_durum_cubugu_metni_simgesiz(qt_app):
    from src.gui.download_status_widget import DownloadStatusWidget

    w = DownloadStatusWidget()
    w.update_status("downloading")
    assert w._label.text() == "İndiriliyor..."
