"""Yeni kaynaklar (008, 009, 010), dil suzgeci ve sagdan sola dil destegi.

Kapsam:
- Yapilandirma butunlugu: her tefsirin kaynagi tanimli, kimlikler
  kaynak numarasiyla uyumlu, yeni kaynaklarin gerekli alanlari var.
- Yalniz meal iceren sayfa (tefsirkutuphanesi.net) "tefsir yok" sayilir.
- Kaynak yapilandirmasindaki not_found_markers hem indirme aninda hem
  onbellekten okurken isaretciye cevrilir (tafsir.app, altafsir).
- Altafsir temizleyici yalniz 005'e degil content_cleaner alani olan
  her kaynaga (010 Ingilizce) uygulanir.
- Disa aktarmada Urduca gibi sagdan sola dillerde bolum kabina
  dir="rtl" verilir; Turkce'de hicbir sey eklenmez.
- Tefsir listesi dil suzgeci secimi dusurmez.
- CLI `tafsirs --language` yalniz o dili listeler.
"""

import json
from pathlib import Path

import pytest

from src.core.cache import CacheManager, NOT_FOUND_MARKER
from src.core.downloader import DownloadManager
from src.utils.text_utils import (
    is_rtl_language, lang_label, section_lang_attrs
)


CONFIG = Path(__file__).parent.parent / "config"


@pytest.fixture(scope="module")
def sources():
    return json.loads((CONFIG / "kaynaklar.json").read_text(encoding="utf-8"))


@pytest.fixture(scope="module")
def tefsirs():
    return json.loads((CONFIG / "tefsirler.json").read_text(encoding="utf-8"))


class TestYapilandirmaButunlugu:

    def test_her_tefsirin_kaynagi_var(self, sources, tefsirs):
        for tid, info in tefsirs.items():
            assert info["source_id"] in sources, tid
            assert tid.startswith(info["source_id"] + "-"), tid
            assert info["id"] == tid

    def test_kimlik_ve_kaynak_tefsir_no_tekil(self, tefsirs):
        pairs = [(i["source_id"], i["source_tefsir_id"]) for i in tefsirs.values()]
        assert len(pairs) == len(set(pairs))

    def test_yeni_kaynaklar_tanimli(self, sources):
        assert sources["008"]["meal_only_is_empty"] is True
        assert "{tefsir_no:02d}" in sources["008"]["url_pattern"]
        assert sources["009"]["content_selector"] == "div#preloaded-text"
        assert sources["009"]["not_found_markers"]
        assert sources["010"]["content_cleaner"] == "altafsir"
        assert "LanguageID=2" in sources["010"]["url_pattern"]
        assert "LanguageID=1" in sources["005"]["url_pattern"]

    def test_dil_kodlari_bilinen_kumede(self, tefsirs):
        for info in tefsirs.values():
            assert lang_label(info["language"]) != info["language"], info["id"]

    def test_nisaburi_kaydi_duzeltildi(self, tefsirs):
        kayit = tefsirs["005-016"]
        assert kayit["source_tefsir_id"] == "22"
        assert "Nisaburi" in kayit["name"]
        assert "Teymiyye" not in kayit["name"]
        assert kayit["itikad"] == "Eş'ari"

    def test_tafsir_app_slug_kimlikleri(self, tefsirs):
        slugs = {
            i["source_tefsir_id"] for i in tefsirs.values()
            if i["source_id"] == "009"
        }
        assert "alaloosi" in slugs
        assert "aljasas" in slugs
        assert all(not s.isdigit() for s in slugs)


class TestMealOnly:

    def test_tek_satir_meal(self):
        assert DownloadManager.is_meal_only(
            "2- Hikmetli Kur'an'a andolsun. ·        "
        ) is True

    def test_paragraf_sonrasi_bos(self):
        html = "4\xa0— Ve: Allah çocuk edindi, diyenleri uyarmak\niçin.</p>\n\n<p>"
        assert DownloadManager.is_meal_only(html) is True

    def test_uzun_meal_yine_bos(self):
        # Uzun ayette meal 700 bayti gecebilir; olcut boyut degil yapi
        html = "34 — " + "uzun meal " * 80 + "</p>\n<p>&nbsp;</p>"
        assert DownloadManager.is_meal_only(html) is True

    def test_tefsir_varsa_dolu(self):
        html = "5 — meal.</p>\n<p>&nbsp;</p>\nHamd Olsun<p>Bu tefsirin başında"
        assert DownloadManager.is_meal_only(html) is False

    def test_indirmede_isaretciye_cevrilir(self, tmp_path, monkeypatch):
        cache = CacheManager(tmp_path)
        config = {"008": {
            "id": "008",
            "url_pattern": "https://ornek.test/{tefsir_no:02d}/{sure_no:03d}/{ayet_no:03d}.htm",
            "encoding": "utf-8", "meal_only_is_empty": True,
        }}
        dm = DownloadManager(cache, config)
        monkeypatch.setattr(
            dm, "_download_raw",
            lambda url, **kw: ("2- Hikmetli Kur'an'a andolsun. ·".encode(), False)
        )
        assert dm.download_ayah("008", "16", 36, 2) == NOT_FOUND_MARKER
        assert cache.is_not_found_file("008", 36, "16", 2)


class TestNotFoundMarkers:

    def test_yapilandirmadan_kayit(self):
        CacheManager.register_source_markers(
            {"009": {"not_found_markers": ["content=\"tanıtım"]}}
        )
        assert "content=\"tanıtım" in CacheManager.not_found_markers("009")
        assert CacheManager.is_invalid_content(
            "009", "<meta content=\"tanıtım · site\">"
        ) is True

    def test_altafsir_sabit_isaret_korunur(self):
        CacheManager.register_source_markers({"005": {}})
        assert CacheManager.not_found_markers("005")

    def test_indirmede_isaretciye_cevrilir(self, tmp_path, monkeypatch):
        cache = CacheManager(tmp_path)
        config = {"009": {
            "id": "009",
            "url_pattern": "https://tafsir.app/{tefsir_no}/{sure_no}/{ayet_no}",
            "encoding": "utf-8", "content_selector": "div#preloaded-text",
            "not_found_markers": ["content=\"تفسير · قراءات"],
        }}
        dm = DownloadManager(cache, config)
        sayfa = ('<html><head><meta name="description" '
                 'content="تفسير · قراءات · مصاحف"></head><body></body></html>')
        monkeypatch.setattr(
            dm, "_download_raw", lambda url, **kw: (sayfa.encode(), False)
        )
        assert dm.download_ayah("009", "aljasas", 112, 1) == NOT_FOUND_MARKER

    def test_slug_ile_adres_ve_icerik(self, tmp_path, monkeypatch):
        cache = CacheManager(tmp_path)
        config = {"009": {
            "id": "009",
            "url_pattern": "https://tafsir.app/{tefsir_no}/{sure_no}/{ayet_no}",
            "encoding": "utf-8", "content_selector": "div#preloaded-text",
            "not_found_markers": ["content=\"تفسير · قراءات"],
        }}
        dm = DownloadManager(cache, config)
        gorulen = {}

        def sahte(url, **kw):
            gorulen["url"] = url
            return (b'<html><meta name="description" content="metin">'
                    b'<div id="preloaded-text"><p>tefsir</p></div></html>', False)

        monkeypatch.setattr(dm, "_download_raw", sahte)
        icerik = dm.download_ayah("009", "alaloosi", 2, 255)
        assert gorulen["url"] == "https://tafsir.app/alaloosi/2/255"
        assert icerik == "<p>tefsir</p>"
        assert cache.get_cached_content("009", 2, "alaloosi", 255) == "<p>tefsir</p>"


class TestAltafsirTemizleyici:

    def test_ingilizce_kaynakta_da_temizlenir(self, tmp_path):
        cache = CacheManager(tmp_path)
        config = {"010": {"id": "010", "content_cleaner": "altafsir"}}
        dm = DownloadManager(cache, config)
        html = ('<div id="SearchResults"><h2 id="AyahMenu">menü</h2>'
                '<h2 id="AyahText">ayet</h2><p>tafsir text</p></div>')
        cikan = dm._extract_content_by_selector(
            html, "div#SearchResults", source_id="010"
        )
        assert "menü" not in cikan
        assert "tafsir text" in cikan

    def test_005_sabit_kalir(self, tmp_path):
        dm = DownloadManager(CacheManager(tmp_path), {})
        assert dm._uses_altafsir_cleaner("005") is True
        assert dm._uses_altafsir_cleaner("001") is False


class TestSagdanSola:

    def test_dil_yonu(self):
        assert is_rtl_language("ur") is True
        assert is_rtl_language("ar") is True
        assert is_rtl_language("bn") is False

    def test_bolum_oznitelikleri(self):
        assert section_lang_attrs("ur") == ' lang="ur" dir="rtl"'
        assert section_lang_attrs("bn") == ' lang="bn"'
        assert section_lang_attrs("tr") == ""
        assert section_lang_attrs("") == ""

    def test_html_disa_aktarmada_yon(self, tmp_path):
        from src.exporters.html_exporter import HtmlExporter
        from src.core.project import Project

        proje = Project()
        proje.create("Deneme", "", tmp_path / "p")
        exporter = HtmlExporter()
        content_list = [{
            "surah": 2, "surah_name": "Bakara", "ayah": 255,
            "tafsir_id": "006-010", "tafsir_name": "Urduca",
            "language": "ur", "content": "<p>متن</p>",
        }]
        cikti = tmp_path / "c.html"
        exporter.export(proje, cikti, content_list=content_list)
        html = cikti.read_text(encoding="utf-8")
        assert 'lang="ur" dir="rtl"' in html


class TestCliDilSuzgeci:

    def test_language_secenegi(self, capsys):
        from src.cli import create_parser, cmd_tafsirs
        args = create_parser().parse_args(["tafsirs", "--language", "ur", "--json"])
        cmd_tafsirs(args)
        veri = json.loads(capsys.readouterr().out)
        assert veri
        assert all(v["language"] == "ur" for v in veri.values())


class TestDilSuzgeciBileseni:

    @pytest.fixture
    def qt_app(self):
        import os
        os.environ.setdefault("QT_QPA_PLATFORM", "offscreen")
        from PyQt6.QtWidgets import QApplication
        return QApplication.instance() or QApplication(["tefsir-defteri-test"])

    def test_suzgec_secimi_dusurmez(self, qt_app):
        from src.gui.widgets.tafsir_pin_list import TafsirPinListWidget
        sources = {"001": {"name": "A", "enabled": True},
                   "006": {"name": "B", "enabled": True}}
        tefsirs = {
            "001-001": {"id": "001-001", "source_id": "001", "name": "Tr",
                        "author": "", "itikad": "", "amel": "", "language": "tr"},
            "006-010": {"id": "006-010", "source_id": "006", "name": "Ur",
                        "author": "", "itikad": "", "amel": "", "language": "ur"},
        }
        w = TafsirPinListWidget(tefsirs, sources, current_selected={"001-001", "006-010"})
        assert set(w.get_selected_ordered()) == {"001-001", "006-010"}

        ur_index = w.lang_combo.findData("ur")
        assert ur_index > 0
        w.lang_combo.setCurrentIndex(ur_index)
        # Listede yalniz Urduca var ama Turkce secim korunur
        gorunen = [
            w.list_widget.item(i).data(0x0100)
            for i in range(w.list_widget.count())
        ]
        assert "001-001" not in gorunen
        assert set(w.get_selected_ordered()) == {"001-001", "006-010"}

        w.lang_combo.setCurrentIndex(0)
        assert set(w.get_selected_ordered()) == {"001-001", "006-010"}


class TestKaynaktaYokAyrimi:

    def _dm(self, tmp_path, config):
        return DownloadManager(CacheManager(tmp_path), config)

    def test_json_api_bos_metin_kaynakta_yok(self, tmp_path, monkeypatch):
        dm = self._dm(tmp_path, {"006": {
            "id": "006", "source_type": "json_api",
            "url_pattern": "https://api.test/{tefsir_no}/{sure_no}:{ayet_no}",
            "json_content_path": "tafsir.text",
        }})
        monkeypatch.setattr(
            dm, "_download_raw",
            lambda url, **kw: (b'{"tafsir": {"text": ""}}', False)
        )
        assert dm.download_ayah("006", "381", 4, 34) == NOT_FOUND_MARKER
        assert dm.cache.is_not_found_file("006", 4, "381", 34)

    def test_json_api_bozuk_yanit_hata(self, tmp_path, monkeypatch):
        dm = self._dm(tmp_path, {"006": {
            "id": "006", "source_type": "json_api",
            "url_pattern": "https://api.test/{tefsir_no}/{sure_no}:{ayet_no}",
            "json_content_path": "tafsir.text",
        }})
        monkeypatch.setattr(
            dm, "_download_raw", lambda url, **kw: (b'<html>hata', False)
        )
        assert dm.download_ayah("006", "381", 4, 34, max_retries=1) is None

    def test_kap_yoksa_kaynakta_yok(self, tmp_path, monkeypatch):
        dm = self._dm(tmp_path, {"010": {
            "id": "010", "encoding": "utf-8",
            "url_pattern": "https://a.test/{tefsir_no}/{sure_no}/{ayet_no}",
            "content_selector": "div#SearchResults",
            "content_cleaner": "altafsir",
            "missing_selector_is_not_found": True,
        }})
        monkeypatch.setattr(
            dm, "_download_raw",
            lambda url, **kw: (b"<html><body>kabuk sayfa</body></html>", False)
        )
        assert dm.download_ayah("010", "107", 4, 34) == NOT_FOUND_MARKER

    def test_kap_yoksa_varsayilan_hata(self, tmp_path, monkeypatch):
        dm = self._dm(tmp_path, {"007": {
            "id": "007", "encoding": "utf-8",
            "url_pattern": "https://a.test/{tefsir_no}/{sure_no}/{ayet_no}",
            "content_selector": "div.icerik",
        }})
        monkeypatch.setattr(
            dm, "_download_raw",
            lambda url, **kw: (b"<html><body>kabuk sayfa</body></html>", False)
        )
        assert dm.download_ayah("007", "x", 4, 34, max_retries=1) is None
