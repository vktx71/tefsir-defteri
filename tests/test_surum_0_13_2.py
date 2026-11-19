"""0.13.2: kesme işareti, Diyanet harita nedenleri, kart erişilebilirliği, yazı tipi gömme ayarı."""
import os
from types import SimpleNamespace

import pytest

from src.utils.path_utils import safe_filename


@pytest.mark.parametrize("ad, beklenen", [
    ("Âyetü'l-Kürsî Sınama", "Ayetul-Kursi Sinama"),
    ("Âyetü’l-Kürsî Sınama", "Ayetul-Kursi Sinama"),
    ("Kur'an Notları", "Kuran Notlari"),
    ("Kur‘an", "Kuran"),
])
def test_kesme_isareti_atilir(ad, beklenen):
    assert safe_filename(ad) == beklenen


def test_yalniz_kesme_isareti_yedek_ad():
    assert safe_filename("'’") == "proje"


def _dm(tmp_path, monkeypatch, durum, icerik=b""):
    from src.core import downloader
    from src.core.cache import CacheManager

    dm = downloader.DownloadManager(CacheManager(tmp_path), {"003": {}})
    istekler = []

    def sahte_get(session, url, hosts, **kw):
        istekler.append(url)
        return SimpleNamespace(status_code=durum, content=icerik), url

    monkeypatch.setattr(downloader, "safe_get", sahte_get)
    return dm, istekler


def test_diyanet_403_nedeni_yazilir(tmp_path, monkeypatch):
    dm, istekler = _dm(tmp_path, monkeypatch, 403)
    for ayet in (1, 2):
        assert dm._download_diyanet({}, 1, ayet) is None
        assert dm.take_last_error() == (
            "Sure listesi indirilemedi: Sunucu 403 yanıtı verdi"
        )
    assert len(istekler) == 1


def test_diyanet_bos_sayfa_nedeni_yazilir(tmp_path, monkeypatch):
    dm, istekler = _dm(
        tmp_path, monkeypatch, 200, b"<html><body>Engellendi</body></html>"
    )
    for ayet in (255, 256):
        assert dm._download_diyanet({}, 2, ayet) is None
        assert dm.take_last_error().startswith("Sure listesi boş geldi")
    assert len(istekler) == 1
    # Boş harita önbelleğe yazılmaz
    assert not (tmp_path / "sources" / "003" / "_ayah_maps" / "002.json").exists()


@pytest.fixture(scope="module")
def qt_app():
    pytest.importorskip("PyQt6.QtWebEngineWidgets", exc_type=ImportError)
    os.environ.setdefault("QT_QPA_PLATFORM", "offscreen")
    from PyQt6.QtWidgets import QApplication

    yield QApplication.instance() or QApplication(["tefsir-defteri-test"])


def test_proje_karti_dugme_ve_press_eylemi(qt_app, tmp_path):
    from PyQt6.QtWidgets import QAbstractButton

    from src.gui.welcome_widget import ProjectCard

    yol = str(tmp_path / "p.tdp")
    kart = ProjectCard({"path": yol, "name": "Fâtiha"})
    # Qt düğme tabanlı widget için Role.Button ve "press" eylemi sunar
    assert isinstance(kart, QAbstractButton)
    acilan = []
    kart.open_requested.connect(acilan.append)
    kart.click()  # erişilebilirlik press eylemi de click() çağırır
    assert acilan == [yol]
    # Menü düğmesi kartı açmaz
    kart._menu_btn.clicked.disconnect()
    kart._menu_btn.click()
    assert acilan == [yol]


class _Proje:
    is_open = True
    name = "Deneme"

    def __init__(self, html_ayari):
        self.data = {"description": ""}
        self._html = html_ayari

    def get_export_settings(self, fmt):
        return self._html if fmt == "html" else {}


@pytest.mark.parametrize("ayar, secenek, gomulu", [
    ({}, {}, True),                                  # varsayılan açık
    ({"embed_font": False}, {}, False),              # proje ayarı
    ({"embed_font": True}, {"embed_font": False}, False),  # CLI ezer
])
def test_html_yazi_tipi_gomme_ayari(tmp_path, ayar, secenek, gomulu):
    from src.exporters.html_exporter import HtmlExporter

    cikti = tmp_path / "c.html"
    assert HtmlExporter().export(_Proje(ayar), cikti, [], **secenek)
    metin = cikti.read_text(encoding="utf-8")
    assert ("font/ttf;base64" in metin or "base64," in metin) is gomulu
    # Yazı tipi zinciri her durumda kalır
    assert '"Amiri", "Scheherazade New"' in metin


def test_cli_no_embed_font_bayragi():
    from src.cli import create_parser

    args = create_parser().parse_args(
        ["export", "--project", "p.tdp", "--format", "html",
         "--no-embed-font"])
    assert args.no_embed_font is True


def test_tdp_dogrulama_embed_font_korur():
    from src.core.project import validate_tdp

    assert validate_tdp({})["export_settings"]["html"]["embed_font"] is True
    veri = validate_tdp({"export_settings": {"html": {"embed_font": False}}})
    assert veri["export_settings"]["html"]["embed_font"] is False
