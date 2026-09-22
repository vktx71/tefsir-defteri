"""Yerel kaynak: kullanicinin diskindeki tefsir deposu.

Kapsam:
- Kunye dogrulama: eksik dosya, bos liste, depo disina cikan dizin.
- Kayit defteri: ekleme kimlik verir (100'den), ayni yol iki kez eklenmez,
  silme dosyalara dokunmaz.
- Yapilandirma birlestirme: yerel kaynak ve tefsirleri paket listesine
  eklenir; erisilemeyen depo devre disi kaynak ve uyari olarak doner.
- Onbellek yoneticisi yerel kaynagi depodan okur, oraya hicbir sey
  yazmaz, isaretci birakmaz, kaynak temizleme depoyu silmez.
- Indirici yerel kaynakta ag kullanmaz; dosya yoksa "kaynakta yok".
- Disa aktarma yerel icerigi okur.
- CLI kaynak listele / ekle / sil.
"""

import json
from pathlib import Path

import pytest

from src.core import local_sources
from src.core.cache import CacheManager, NOT_FOUND_MARKER
from src.core.downloader import DownloadManager, RESULT_NOT_FOUND
from src.utils import file_utils


@pytest.fixture
def depo(tmp_path):
    """Kunyeli ornek depo: iki tefsir, birkac ayet dosyasi."""
    kok = tmp_path / "tefsir-deposu"
    (kok / "safvet" / "002").mkdir(parents=True)
    (kok / "safvet" / "002" / "255.htm").write_text(
        "<p>Ayetel Kürsi tefsiri</p>", encoding="utf-8"
    )
    (kok / "safvet" / "001").mkdir()
    (kok / "safvet" / "001" / "001.htm").write_text(
        "<p>Besmele</p><script>alert(1)</script>", encoding="utf-8"
    )
    (kok / "ikinci").mkdir()
    (kok / local_sources.KUNYE_DOSYASI).write_text(json.dumps({
        "kaynak_adi": "Deneme Kitaplığı",
        "tefsirler": [
            {"dizin": "safvet", "ad": "Safvetü't-tefâsîr",
             "yazar": "Sâbûnî", "itikad": "Eş'ari", "amel": "Şafii",
             "dil": "tr", "tam": True},
            {"dizin": "ikinci", "ad": "Eksik Eser", "tam": False},
        ],
    }, ensure_ascii=False), encoding="utf-8")
    return kok


@pytest.fixture(autouse=True)
def temiz_kayit():
    """Sinif duzeyindeki yerel kaynak kaydi testler arasinda sizmasin."""
    CacheManager.register_local_sources({})
    yield
    CacheManager.register_local_sources({})


class TestKunye:

    def test_gecerli(self, depo):
        k = local_sources.read_kunye(depo)
        assert k["kaynak_adi"] == "Deneme Kitaplığı"
        assert len(k["tefsirler"]) == 2

    def test_dizin_yok(self, tmp_path):
        with pytest.raises(local_sources.LocalSourceError):
            local_sources.read_kunye(tmp_path / "yok")

    def test_kunye_yok(self, tmp_path):
        with pytest.raises(local_sources.LocalSourceError, match="tefsir-kunye"):
            local_sources.read_kunye(tmp_path)

    def test_bos_liste(self, tmp_path):
        (tmp_path / local_sources.KUNYE_DOSYASI).write_text(
            '{"tefsirler": []}', encoding="utf-8"
        )
        with pytest.raises(local_sources.LocalSourceError, match="boş"):
            local_sources.read_kunye(tmp_path)

    def test_depo_disina_cikan_dizin(self, tmp_path):
        (tmp_path / local_sources.KUNYE_DOSYASI).write_text(
            '{"tefsirler": [{"dizin": "../baska", "ad": "x"}]}', encoding="utf-8"
        )
        with pytest.raises(local_sources.LocalSourceError, match="depo içinde"):
            local_sources.read_kunye(tmp_path)


class TestKayitDefteri:

    def test_ekle_kimlik_verir(self, depo):
        sid, kunye = local_sources.add_local_source(depo)
        assert sid == "100"
        assert local_sources.load_registry()[sid]["base_path"] == str(depo.resolve())

    def test_ayni_yol_tekrar_eklenmez(self, depo):
        sid1, _ = local_sources.add_local_source(depo)
        sid2, _ = local_sources.add_local_source(depo)
        assert sid1 == sid2
        assert len(local_sources.load_registry()) == 1

    def test_ikinci_depo_sonraki_kimlik(self, depo, tmp_path):
        ikinci = tmp_path / "d2"
        ikinci.mkdir()
        (ikinci / local_sources.KUNYE_DOSYASI).write_text(
            '{"tefsirler": [{"dizin": "a", "ad": "A"}]}', encoding="utf-8"
        )
        local_sources.add_local_source(depo)
        sid, _ = local_sources.add_local_source(ikinci)
        assert sid == "101"

    def test_sil_dosyalara_dokunmaz(self, depo):
        sid, _ = local_sources.add_local_source(depo)
        assert local_sources.remove_local_source(sid) is True
        assert local_sources.remove_local_source(sid) is False
        assert (depo / "safvet" / "002" / "255.htm").exists()
        assert local_sources.load_registry() == {}


class TestYapilandirmaBirlestirme:

    def test_yerel_kaynak_ve_tefsirler_eklenir(self, depo):
        local_sources.add_local_source(depo)
        sources, tefsirs, surahs, warnings = local_sources.load_all_configs(
            file_utils.get_resource_path("config")
        )
        assert warnings == []
        assert sources["100"]["source_type"] == "local"
        assert sources["100"]["name"] == "Deneme Kitaplığı"
        assert sources["100"]["request_delay"] == [0, 0]
        assert tefsirs["100-001"]["source_tefsir_id"] == "safvet"
        assert tefsirs["100-001"]["language"] == "tr"
        assert tefsirs["100-002"]["complete"] is False
        # Paket kaynaklari yerinde
        assert "001-001" in tefsirs and "009" in sources
        assert CacheManager.is_local_source("100")

    def test_erisilemeyen_depo_uyari_ve_devre_disi(self, depo):
        import shutil
        sid, _ = local_sources.add_local_source(depo)
        shutil.rmtree(depo)
        sources, tefsirs, _, warnings = local_sources.load_all_configs(
            file_utils.get_resource_path("config")
        )
        assert len(warnings) == 1 and sid in warnings[0]
        assert sources[sid]["enabled"] is False
        assert not [t for t in tefsirs.values() if t["source_id"] == sid]


class TestOnbellekYonlendirme:

    def _kur(self, depo, tmp_path):
        sid, _ = local_sources.add_local_source(depo)
        sources, *_ = local_sources.load_all_configs(
            file_utils.get_resource_path("config")
        )
        return sid, sources, CacheManager(tmp_path / "onbellek")

    def test_depodan_okur(self, depo, tmp_path):
        sid, _, cache = self._kur(depo, tmp_path)
        assert cache.is_cached(sid, 2, "safvet", 255)
        assert cache.get_cached_content(sid, 2, "safvet", 255) == "<p>Ayetel Kürsi tefsiri</p>"
        assert cache.get_cached_content(sid, 2, "safvet", 256) is None
        assert cache.is_cached(sid, 2, "safvet", 256) is False

    def test_depoya_yazmaz(self, depo, tmp_path):
        sid, _, cache = self._kur(depo, tmp_path)
        cache.save_to_cache(sid, 3, "safvet", 1, "<p>x</p>")
        cache.save_not_found(sid, 3, "safvet", 2)
        assert not (depo / "safvet" / "003").exists()
        assert not list((tmp_path / "onbellek").rglob("*.htm*"))
        assert cache.delete_cached(sid, 2, "safvet", 255) is False
        assert (depo / "safvet" / "002" / "255.htm").exists()

    def test_kaynak_temizleme_depoyu_silmez(self, depo, tmp_path):
        sid, _, cache = self._kur(depo, tmp_path)
        cache.clear_source_cache(sid)
        cache.clear_cache()
        assert (depo / "safvet" / "002" / "255.htm").exists()

    def test_depo_disi_yol_reddedilir(self, depo, tmp_path):
        sid, _, cache = self._kur(depo, tmp_path)
        assert CacheManager.local_source_path(sid, 2, "../../etc", 255) is None

    def test_kunye_kodlamasi(self, tmp_path):
        kok = tmp_path / "d"
        (kok / "e" / "001").mkdir(parents=True)
        (kok / "e" / "001" / "001.htm").write_bytes("<p>şğı</p>".encode("windows-1254"))
        (kok / local_sources.KUNYE_DOSYASI).write_text(json.dumps({
            "kodlama": "windows-1254",
            "tefsirler": [{"dizin": "e", "ad": "E"}],
        }), encoding="utf-8")
        sid, _ = local_sources.add_local_source(kok)
        local_sources.load_all_configs(file_utils.get_resource_path("config"))
        cache = CacheManager(tmp_path / "c")
        assert cache.get_cached_content(sid, 1, "e", 1) == "<p>şğı</p>"


class TestIndirici:

    def test_ag_kullanmaz_dosya_yoksa_kaynakta_yok(self, depo, tmp_path, monkeypatch):
        sid, _ = local_sources.add_local_source(depo)
        sources, tefsirs, *_ = local_sources.load_all_configs(
            file_utils.get_resource_path("config")
        )
        cache = CacheManager(tmp_path / "c")
        dm = DownloadManager(cache, sources)

        def patlat(*a, **k):
            raise AssertionError("yerel kaynak ağa çıkmamalı")
        monkeypatch.setattr(dm, "_download_raw", patlat)

        assert dm.download_ayah(sid, "safvet", 2, 255) == "<p>Ayetel Kürsi tefsiri</p>"
        assert dm.download_ayah(sid, "safvet", 2, 256) == NOT_FOUND_MARKER
        assert not (depo / "safvet" / "002" / "256.htm").exists()

        items = dm.prepare_download_list(
            [{"surah": 2, "ayah": 255}, {"surah": 2, "ayah": 256}],
            ["100-001"], tefsirs
        )
        sonuclar = []
        stats = dm.download_with_progress(
            items, item_callback=lambda r, i, s: sonuclar.append(r)
        )
        assert stats["cached"] == 1
        assert stats["not_found"] == 1
        assert stats["errors"] == 0
        assert sonuclar == [RESULT_NOT_FOUND]

    def test_depo_guncellenince_hemen_gorunur(self, depo, tmp_path):
        sid, _ = local_sources.add_local_source(depo)
        sources, *_ = local_sources.load_all_configs(
            file_utils.get_resource_path("config")
        )
        dm = DownloadManager(CacheManager(tmp_path / "c"), sources)
        assert dm.download_ayah(sid, "safvet", 2, 255) == "<p>Ayetel Kürsi tefsiri</p>"
        (depo / "safvet" / "002" / "255.htm").write_text("<p>yeni</p>", encoding="utf-8")
        assert dm.download_ayah(sid, "safvet", 2, 255) == "<p>yeni</p>"


class TestDisaAktarma:

    def test_html_disa_aktarma_yerel_icerigi_temizleyip_yazar(self, depo, tmp_path):
        from src.core.exporter import ExportManager
        from src.core.project import Project
        from src.exporters.html_exporter import HtmlExporter

        sid, _ = local_sources.add_local_source(depo)
        sources, tefsirs, surahs, _ = local_sources.load_all_configs(
            file_utils.get_resource_path("config")
        )
        proje = Project()
        proje.create("Yerel", "", tmp_path / "p", ayahs=[{"surah": 1, "ayah": 1}],
                     tafsirs=["100-001"])
        cache = CacheManager(tmp_path / "c")
        em = ExportManager(proje, cache)
        icerik = em.build_ordered_content(tefsirs, surahs)
        assert icerik[0]["content"] == "<p>Besmele</p><script>alert(1)</script>"
        cikti = tmp_path / "c.html"
        HtmlExporter().export(proje, cikti, content_list=icerik)
        html = cikti.read_text(encoding="utf-8")
        assert "Besmele" in html
        assert "<script" not in html


class TestCli:

    def test_listele_ekle_sil(self, depo, capsys):
        from src.cli import create_parser, cmd_kaynak
        parser = create_parser()

        cmd_kaynak(parser.parse_args(["kaynak", "listele"]))
        assert "Kayıtlı yerel kaynak yok" in capsys.readouterr().out

        cmd_kaynak(parser.parse_args(["kaynak", "ekle", "--yerel", str(depo)]))
        assert "100" in capsys.readouterr().out

        cmd_kaynak(parser.parse_args(["kaynak", "listele", "--json"]))
        veri = json.loads(capsys.readouterr().out)
        assert veri["100"]["tefsirs"] == ["100-001", "100-002"]
        assert veri["100"]["enabled"] is True

        from src.cli import cmd_tafsirs
        cmd_tafsirs(parser.parse_args(["tafsirs", "--source", "100", "--json"]))
        assert "100-001" in json.loads(capsys.readouterr().out)

        cmd_kaynak(parser.parse_args(["kaynak", "sil", "100"]))
        assert "çıkarıldı" in capsys.readouterr().out
        assert local_sources.load_registry() == {}

    def test_ekle_kunyesiz_hata(self, tmp_path):
        from src.cli import create_parser, cmd_kaynak
        with pytest.raises(SystemExit):
            cmd_kaynak(create_parser().parse_args(
                ["kaynak", "ekle", "--yerel", str(tmp_path)]
            ))


class TestAyarlarPenceresi:

    @pytest.fixture
    def qt_app(self):
        import os
        os.environ.setdefault("QT_QPA_PLATFORM", "offscreen")
        from PyQt6.QtWidgets import QApplication
        return QApplication.instance() or QApplication(["tefsir-defteri-test"])

    def test_yerel_liste_ve_kaldirma(self, qt_app, depo, monkeypatch):
        from src.gui import msgbox
        from src.gui.settings_dialog import SettingsDialog

        local_sources.add_local_source(depo)
        dialog = SettingsDialog()
        assert dialog.local_list.count() == 1
        assert "Deneme Kitaplığı" in dialog.local_list.item(0).text()
        assert dialog.local_sources_changed is False

        monkeypatch.setattr(msgbox, "question", lambda *a, **k: True)
        dialog.local_list.setCurrentRow(0)
        dialog._remove_local_source()
        assert dialog.local_list.count() == 0
        assert dialog.local_sources_changed is True
        assert local_sources.load_registry() == {}

    def test_ekle_kunyesiz_klasor_uyari(self, qt_app, tmp_path, monkeypatch):
        from PyQt6.QtWidgets import QFileDialog
        from src.gui import msgbox
        from src.gui.settings_dialog import SettingsDialog

        uyarilar = []
        monkeypatch.setattr(
            QFileDialog, "getExistingDirectory", lambda *a, **k: str(tmp_path)
        )
        monkeypatch.setattr(
            msgbox, "warning", lambda p, t, m: uyarilar.append(m)
        )
        dialog = SettingsDialog()
        dialog._add_local_source()
        assert uyarilar and "tefsir-kunye" in uyarilar[0]
        assert dialog.local_sources_changed is False
