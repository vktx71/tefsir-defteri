"""0.16.0: yonlendirme taramasinda coklu arama kelimesi, proje ve uygulama ayari."""
import json
import os
from pathlib import Path
from unittest import mock

import pytest

from src.core.crossref_detector import CrossRefDetector, parse_keywords
from src.core.project import Project
from src.i18n import tr

KOK = Path(__file__).resolve().parent.parent

# Kaynak 001'de gorulen iki kisa yonlendirme kalibi
ICIN_BAK = "<html><body>Âyetin tefsiri için bak:10 ﴾ 9 ﴿</body></html>"
BKZ = "<html><body>Bkz. Ayet:8</body></html>"

TEFSIRS = {"001-001": {"source_id": "001", "source_tefsir_id": "001",
                       "name": "T"}}


def _detector(config_kw="bkz:, için bak:", app=None):
    cache = mock.Mock()
    icerik = {9: ICIN_BAK, 7: BKZ}
    cache.get_cached_content.side_effect = (
        lambda sid, surah, tid, ayah: icerik.get(ayah)
    )
    sources = {"001": {"name": "Tefsir Sitesi",
                       "cross_ref_keyword": config_kw}}
    return CrossRefDetector(cache, TEFSIRS, sources, app)


AYAHS = [{"surah": 2, "ayah": 9}, {"surah": 2, "ayah": 7}]


def _hedefler(detector, overrides=None):
    refs = detector.scan(AYAHS, ["001-001"], keyword_overrides=overrides,
                         extended_scan=False)
    return sorted((r.ayah, r.ref_ayah) for r in refs)


def test_kelime_listesi_ayrilir():
    assert parse_keywords("bkz:, için bak: ,,BKZ:") == ["bkz:", "için bak:"]
    assert parse_keywords("") == []
    assert parse_keywords(None) == []


def test_iki_kalip_da_yakalanir():
    assert _hedefler(_detector()) == [(7, 8), (9, 10)]


def test_tek_kelimeyle_icin_bak_kacar():
    assert _hedefler(_detector("bkz:")) == [(7, 8)]


def test_kisa_metin_siniri_her_kelimeye_bakar():
    d = _detector()
    uzun = "x" * 100 + " Âyetin tefsiri için bak:10"
    d._cache.get_cached_content.side_effect = lambda *a: uzun
    refs = d.scan([{"surah": 2, "ayah": 9}], ["001-001"],
                  extended_scan=False)
    assert [r.ref_ayah for r in refs] == [10]


def test_ayni_konum_iki_kelimeyle_bir_kez_sayilir():
    d = _detector("bkz:, bkz")
    assert _hedefler(d) == [(7, 8)]


def test_oncelik_proje_uygulama_config():
    d = _detector("bkz:", app={"001": "için bak:"})
    # Uygulama ayari config'i ezer
    assert _hedefler(d) == [(9, 10)]
    # Proje ayari uygulama ayarini ezer
    assert _hedefler(d, {"001": "bkz:, için bak:"}) == [(7, 8), (9, 10)]
    # Bos proje ayari kaynagi kapatir
    assert _hedefler(d, {"001": ""}) == []
    # Bos uygulama ayari da kapatir
    assert _hedefler(_detector(app={"001": ""})) == []


def test_kaynak_kelimeleri_varsayilani_tasir():
    d = _detector("bkz:", app={"001": "için bak:"})
    info = d.get_source_keywords(["001-001"], {"001": "x"})["001"]
    assert info["keyword"] == "x"
    assert info["default"] == "için bak:"


def test_config_001_varsayilani():
    data = json.loads((KOK / "config" / "kaynaklar.json")
                      .read_text(encoding="utf-8"))
    assert parse_keywords(data["001"]["cross_ref_keyword"]) == \
        ["bkz:", "için bak:"]


def test_gorunen_ad_yonlendirme():
    assert "Yönlendirme" in tr.MENU_DETECT_CROSSREFS
    assert tr.CROSSREF_TITLE == "Yönlendirme Taraması"
    assert tr.CROSSREF_STATUS_TOOLTIP.format(3) == "Çözülmemiş yönlendirme: 3"


# --- Proje dosyasi ---------------------------------------------------------

@pytest.fixture
def project(tmp_path):
    p = Project()
    p.create(name="YK", description="", project_dir=tmp_path,
             ayahs=AYAHS, tafsirs=["001-001"])
    return p


def test_proje_kelimesi_kaydedilir(project):
    assert project.crossref_keywords() == {}
    assert project.set_crossref_keyword("001", " için bak: ")
    assert not project.set_crossref_keyword("001", "için bak:")
    project.set_crossref_keyword("002", "")
    project.save()
    q = Project()
    q.open(project.path)
    assert q.crossref_keywords() == {"001": "için bak:", "002": ""}
    assert q.set_crossref_keyword("001", None)
    assert q.crossref_keywords() == {"002": ""}


def test_bozuk_kelime_alani_temizlenir(project):
    data = json.loads(project.path.read_text(encoding="utf-8"))
    data["crossref_keywords"] = {"001": "bkz:", "002": 5, "": "x"}
    project.path.write_text(json.dumps(data), encoding="utf-8")
    q = Project()
    q.open(project.path)
    assert q.crossref_keywords() == {"001": "bkz:"}


# --- Arayuz ----------------------------------------------------------------

os.environ.setdefault("QT_QPA_PLATFORM", "offscreen")


@pytest.fixture(scope="module")
def qt_app():
    pytest.importorskip("PyQt6.QtWidgets", exc_type=ImportError)
    import PyQt6.QtWebEngineWidgets  # noqa: F401  (QApplication oncesi)
    from PyQt6.QtWidgets import QApplication
    return QApplication.instance() or QApplication(["tefsir-defteri-test"])


def test_pencere_kelimeyi_projeye_yazar(qt_app, project):
    from src.gui.crossref_dialog import CrossRefDialog
    d = CrossRefDialog(project, _detector("bkz:", app={"001": "bkz:"}),
                       [{"no": 2, "name": "Bakara"}])
    edit = d._keyword_inputs["001"]
    assert edit.text() == "bkz:"
    # Varsayilana esit kelime kaydedilmez
    d._store_keywords()
    assert project.crossref_keywords() == {} and not d.needs_rescan
    edit.setText("bkz:, için bak:")
    d._store_keywords()
    assert project.crossref_keywords() == {"001": "bkz:, için bak:"}
    assert d.needs_rescan
    q = Project()
    q.open(project.path)
    assert q.crossref_keywords() == {"001": "bkz:, için bak:"}
    # Bos kutu kaynagi kapatir
    edit.setText("")
    d._store_keywords()
    assert project.crossref_keywords() == {"001": ""}
    # Varsayilana donmek kaydi siler
    edit.setText("bkz:")
    d._store_keywords()
    assert project.crossref_keywords() == {}


def test_arka_plan_taramasi_proje_kelimesini_kullanir(qt_app, project):
    from src.gui.main_window import MainWindow
    from src.gui.widgets.crossref_status_button import CrossRefStatusButton

    class Sahte:
        pass
    for ad in ("_request_crossref_scan", "_make_crossref_detector",
               "_on_crossref_keywords_changed"):
        setattr(Sahte, ad, getattr(MainWindow, ad))
    w = Sahte()
    w._project = project
    w._crossref_worker = None
    w._crossref_generation = 0
    w._crossref_rescan_pending = False
    w._crossref_button = CrossRefStatusButton()
    w._bg_download_manager = mock.Mock()
    w._bg_download_manager.is_active.return_value = False
    w._cache = mock.Mock()
    w._tefsirs_config = TEFSIRS
    w._sources_config = {"001": {"cross_ref_keyword": "bkz:"}}
    w._settings = {"crossref_keywords": {"001": "için bak:"}}
    project.set_crossref_keyword("001", "bkz:, için bak:")

    with mock.patch("src.gui.main_window.CrossRefWorker") as W:
        w._on_crossref_keywords_changed()
    args = W.call_args.args
    assert args[3] == {"001": "bkz:, için bak:"}
    assert args[0].default_keyword("001") == "için bak:"
    assert w._crossref_generation == 1


def test_ayarlar_varsayilan_kelimeyi_kaydeder(qt_app, tmp_path):
    from src.gui import settings_dialog as sd
    kayit = {}
    ayar = {"cache_dir": str(tmp_path), "theme": "dark"}
    kaynaklar = {"001": {"name": "Tefsir Sitesi",
                         "cross_ref_keyword": "bkz:, için bak:"},
                 "002": {"name": "B", "cross_ref_keyword": "bkz:"}}
    with mock.patch.object(sd, "load_settings", lambda: dict(ayar)), \
            mock.patch.object(sd, "save_settings", kayit.update), \
            mock.patch.object(sd, "load_all_sources", lambda: kaynaklar):
        d = sd.SettingsDialog()
        assert d._crossref_inputs["001"].text() == "bkz:, için bak:"
        d._crossref_inputs["002"].setText("bkz:, see")
        d._save_and_close()
    # Config'e esit olan saklanmaz
    assert kayit["crossref_keywords"] == {"002": "bkz:, see"}
    assert d.crossref_keywords_changed
