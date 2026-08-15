"""Yasam dongusu ve dayaniklilik testleri (codex v0.6.1-dev raporu).

Kapsam: sahiplik isaretcisi taklidi, yoksayma kayitlarinin kaydet-ac
turu, otomatik kapak symlink'i, UI durumu tur-donusu, atomik yazma,
hizli dokuman yolu, disa aktarma secenekleri ve arka plan indirme
bitis durumu.
"""

import json
import tempfile
from pathlib import Path

import pytest

from src.core.project import Project, validate_tdp
from src.utils.file_utils import (
    PROJECT_DIR_MARKER, delete_project, is_owned_project_dir,
    load_settings, save_json,
)
from src.utils.path_utils import safe_output_path, unique_output_path
from tests.helpers import write_png


@pytest.fixture
def temp_dir():
    with tempfile.TemporaryDirectory() as d:
        yield Path(d)


@pytest.fixture
def isolated_home(tmp_path, monkeypatch):
    """Ayar dizinini (ve sahiplik kaydini) gecici bir eve tasi."""
    home = tmp_path / "home"
    home.mkdir()
    monkeypatch.setenv("HOME", str(home))
    monkeypatch.setattr(Path, "home", classmethod(lambda cls: home))
    return home


# ---------------------------------------------------------------------
# Bulgu 1: sahiplik isaretcisi taklit edilerek yabanci dizin silinemez
# ---------------------------------------------------------------------

class TestOwnershipRootOfTrust:

    def test_taklit_isaretci_dizini_sahiplenemez(self, isolated_home,
                                                 tmp_path):
        """Elle yazilmis isaretci ortak klasoru uygulamaya ait yapmaz."""
        shared = tmp_path / "ortak"
        shared.mkdir()
        (shared / "onemli-belge.txt").write_text("veri", encoding="utf-8")
        tdp = shared / "proje.tdp"
        tdp.write_text(json.dumps({"name": "proje"}), encoding="utf-8")
        (shared / PROJECT_DIR_MARKER).write_text(
            json.dumps({"tdp": "proje.tdp", "id": "sahte-kimlik"}),
            encoding="utf-8",
        )

        assert is_owned_project_dir(tdp) is False

        removed, dir_removed = delete_project(tdp)

        assert dir_removed is False
        assert removed == tdp.resolve()
        assert (shared / "onemli-belge.txt").exists()
        assert shared.exists()

    def test_kopyalanan_isaretci_yeni_yerde_gecersiz(self, isolated_home,
                                                    tmp_path):
        """Baska makinede uretilmis isaretci bu kurulumun kaydinda yok."""
        project = Project()
        tdp = project.create(
            name="proje", description="", project_dir=tmp_path
        )
        marker = tdp.parent / PROJECT_DIR_MARKER

        # Proje paketi baska bir klasore acilmis gibi tasi
        elsewhere = tmp_path / "indirilenler"
        elsewhere.mkdir()
        copied_dir = elsewhere / "baska-ad"
        copied_dir.mkdir()
        (copied_dir / "kullanici-dosyasi.txt").write_text(
            "veri", encoding="utf-8"
        )
        (copied_dir / tdp.name).write_bytes(tdp.read_bytes())
        (copied_dir / PROJECT_DIR_MARKER).write_bytes(marker.read_bytes())

        assert is_owned_project_dir(copied_dir / tdp.name) is False

    def test_uygulamanin_olusturdugu_dizin_silinebilir(self, isolated_home,
                                                      tmp_path):
        project = Project()
        tdp = project.create(
            name="proje", description="", project_dir=tmp_path
        )
        project_dir = tdp.parent

        assert is_owned_project_dir(tdp) is True

        removed, dir_removed = delete_project(tdp)

        assert dir_removed is True
        assert removed == project_dir
        assert not project_dir.exists()


# ---------------------------------------------------------------------
# Bulgu 2: yoksayma kayitlari kaydet-ac turunda korunur
# ---------------------------------------------------------------------

class TestIgnoreRoundTrip:

    def _project(self, tmp_path):
        project = Project()
        project.create(
            name="proje", description="", project_dir=tmp_path,
            ayahs=[{"surah": 2, "ayah": 1}], tafsirs=["001-001"]
        )
        return project

    def test_ayet_bazli_yoksayma_yeniden_acilista_korunur(self,
                                                          isolated_home,
                                                          tmp_path):
        project = self._project(tmp_path)
        project.set_ignore("001-001", 2, [5, 7])
        project.save()

        reopened = Project()
        reopened.open(project.path)

        assert reopened.is_ignored("001-001", 2, 5) is True
        assert reopened.is_ignored("001-001", 2, 7) is True
        assert reopened.is_ignored("001-001", 2, 6) is False

    def test_kanonik_tur_int(self, isolated_home, tmp_path):
        project = self._project(tmp_path)
        project.set_ignore("001-001", 2, [5])
        assert project.data["ignores"]["001-001"]["2"] == [5]

    def test_eski_metin_bicimi_okunur(self):
        clean = validate_tdp({"ignores": {"001-001": {"2": ["5", "7"]}}})
        assert clean["ignores"]["001-001"]["2"] == [5, 7]

    def test_kaydet_ac_kaydet_turu_kayipsiz(self, isolated_home, tmp_path):
        project = self._project(tmp_path)
        project.set_ignore("001-001", 2, [5])
        project.save()

        reopened = Project()
        reopened.open(project.path)
        reopened.save()

        again = Project()
        again.open(project.path)
        assert again.data["ignores"]["001-001"]["2"] == [5]

    def test_yoksaymayi_geri_alma(self, isolated_home, tmp_path):
        project = self._project(tmp_path)
        project.set_ignore("001-001", 2, [5, 7])
        project.remove_ignore("001-001", 2, [5])
        project.save()

        reopened = Project()
        reopened.open(project.path)
        assert reopened.is_ignored("001-001", 2, 5) is False
        assert reopened.is_ignored("001-001", 2, 7) is True


# ---------------------------------------------------------------------
# Bulgu 7: otomatik kapak proje disina cikamaz
# ---------------------------------------------------------------------

class TestAutoCoverConfinement:

    def _project(self, tmp_path):
        project = Project()
        project.create(name="proje", description="", project_dir=tmp_path)
        return project

    def test_gecerli_auto_cover_kabul_edilir(self, isolated_home, tmp_path):
        project = self._project(tmp_path)
        write_png(project.project_dir / "auto_cover.png")
        assert project.cover_path() is not None

    def test_disari_isaret_eden_symlink_reddedilir(self, isolated_home,
                                                   tmp_path):
        project = self._project(tmp_path)
        outside = tmp_path / "gizli.png"
        write_png(outside)
        (project.project_dir / "auto_cover.png").symlink_to(outside)

        assert project.cover_path() is None

    def test_resim_olmayan_auto_cover_reddedilir(self, isolated_home,
                                                 tmp_path):
        project = self._project(tmp_path)
        (project.project_dir / "auto_cover.png").write_text(
            "bu bir resim degil", encoding="utf-8"
        )
        assert project.cover_path() is None

    def test_kapak_uretimi_symlink_hedefini_ezmez(self, isolated_home,
                                                  tmp_path):
        """Sarkan symlink uzerinden proje disina yazilamaz."""
        from src.utils.cover_generator import generate_cover
        from src.utils.file_utils import get_resource_path

        project = self._project(tmp_path)
        outside = tmp_path / "disarida.txt"
        link = project.project_dir / "auto_cover.png"
        link.symlink_to(outside)

        generate_cover(
            get_resource_path("resources/cover.png"), link, "Baslik"
        )

        assert not outside.exists()
        assert link.is_file() and not link.is_symlink()

    def test_boyut_siniri_asilirsa_reddedilir(self, isolated_home,
                                              tmp_path, monkeypatch):
        import src.core.project as project_module

        project = self._project(tmp_path)
        write_png(project.project_dir / "auto_cover.png")
        monkeypatch.setattr(project_module, "MAX_COVER_BYTES", 8)

        assert project.cover_path() is None


# ---------------------------------------------------------------------
# Bulgu 8 ve 9: sema dogrulamasi ve UI durumu tur-donusu
# ---------------------------------------------------------------------

class TestSchemaValidation:

    def test_var_olmayan_ayet_elenir(self):
        clean = validate_tdp({
            "ayahs": [
                {"surah": 1, "ayah": 7},    # Fatiha 7 ayet
                {"surah": 1, "ayah": 8},    # yok
                {"surah": 114, "ayah": 300}  # yok
            ]
        })
        assert clean["ayahs"] == [{"surah": 1, "ayah": 7}]

    def test_ui_state_tur_donusu(self):
        state = {
            "panels": [{
                "id": "panel-1",
                "orientation": "vertical",
                "tabs": [{
                    "surah": 2, "ayah": 255,
                    "tafsir_id": "001-001", "active": True
                }]
            }],
            "expanded_nodes": ["sure-2", "sure-2/ayet-255"]
        }
        clean = validate_tdp({"ui_state": state})

        assert clean["ui_state"]["panels"][0]["orientation"] == "vertical"
        assert clean["ui_state"]["panels"][0]["tabs"][0]["ayah"] == 255
        assert clean["ui_state"]["expanded_nodes"] == [
            "sure-2", "sure-2/ayet-255"
        ]

    def test_bozuk_panel_elemani_acilisi_bozmaz(self):
        clean = validate_tdp({"ui_state": {"panels": [1, "x", None]}})
        assert clean["ui_state"]["panels"] == []

    def test_bozuk_sekme_elenir_panel_kalir(self):
        clean = validate_tdp({"ui_state": {"panels": [{
            "orientation": "yatay-degil",
            "tabs": [
                {"surah": 2, "ayah": 1, "tafsir_id": "001-001"},
                {"surah": 2, "ayah": 999, "tafsir_id": "001-001"},
                "bozuk",
            ]
        }]}})
        panel = clean["ui_state"]["panels"][0]
        assert panel["orientation"] == "horizontal"
        assert len(panel["tabs"]) == 1

    def test_ui_state_projeyle_birlikte_kaydedilir(self, isolated_home,
                                                   tmp_path):
        project = Project()
        project.create(
            name="proje", description="", project_dir=tmp_path,
            ayahs=[{"surah": 2, "ayah": 255}], tafsirs=["001-001"]
        )
        project.update_ui_state([{
            "id": "panel-1", "orientation": "horizontal",
            "tabs": [{
                "surah": 2, "ayah": 255,
                "tafsir_id": "001-001", "active": True
            }]
        }])
        project.data["ui_state"]["expanded_nodes"] = ["sure-2"]
        project.save()

        reopened = Project()
        reopened.open(project.path)
        ui_state = reopened.data["ui_state"]

        assert len(ui_state["panels"]) == 1
        assert ui_state["panels"][0]["tabs"][0]["tafsir_id"] == "001-001"
        assert ui_state["expanded_nodes"] == ["sure-2"]


# ---------------------------------------------------------------------
# Bulgu 13: atomik yazma ve bozuk dosyadan kurtulma
# ---------------------------------------------------------------------

class TestDurableWrites:

    def test_kayit_gecici_dosya_birakmaz(self, temp_dir):
        target = temp_dir / "veri.json"
        save_json(target, {"a": 1})

        assert json.loads(target.read_text(encoding="utf-8")) == {"a": 1}
        assert [p.name for p in temp_dir.iterdir()] == ["veri.json"]

    def test_bozuk_ayar_dosyasi_varsayilana_doner(self, isolated_home):
        settings_path = (
            isolated_home / ".config" / "tefsir-defteri" / "settings.json"
        )
        settings_path.parent.mkdir(parents=True, exist_ok=True)
        settings_path.write_text("{bozuk", encoding="utf-8")

        settings = load_settings()
        assert settings["theme"] == "dark"

    def test_tdp_yedegi_olusur(self, isolated_home, tmp_path):
        project = Project()
        project.create(name="proje", description="", project_dir=tmp_path)
        project.data["description"] = "ikinci surum"
        project.save()

        backup = Path(str(project.path) + ".bak")
        assert backup.is_file()

    def test_yarim_yazilmis_tdp_yedekten_acilir(self, isolated_home,
                                                tmp_path):
        project = Project()
        project.create(name="proje", description="ilk", project_dir=tmp_path)
        project.data["description"] = "ikinci"
        project.save()

        # Yarim yazma benzetimi: asil dosya kesilmis
        project.path.write_text('{"name": "proj', encoding="utf-8")

        reopened = Project()
        reopened.open(project.path)
        assert reopened.data["name"] == "proje"


# ---------------------------------------------------------------------
# Bulgu 10: hizli dokuman adi secilen dizinin disina cikamaz
# ---------------------------------------------------------------------

class TestQuickDocOutputPath:

    def test_ust_dizine_cikan_ad_engellenir(self, temp_dir):
        save_dir = temp_dir / "cikti"
        save_dir.mkdir()
        target = safe_output_path(save_dir, "../disari", ".epub")

        assert target.parent == save_dir
        assert ".." not in target.name

    def test_yol_ayiraci_iceren_ad_engellenir(self, temp_dir):
        target = safe_output_path(temp_dir, "alt/dizin/dosya", ".html")
        assert target.parent == temp_dir

    def test_mevcut_dosyanin_uzerine_yazilmaz(self, temp_dir):
        first = temp_dir / "belge.epub"
        first.write_text("eski", encoding="utf-8")

        second = unique_output_path(first)

        assert second != first
        assert not second.exists()
        assert first.read_text(encoding="utf-8") == "eski"


# ---------------------------------------------------------------------
# Bulgu 12: --no-toc secenegi cikitiyi gercekten degistirir
# ---------------------------------------------------------------------

class TestExportTocOption:

    def _project(self, tmp_path):
        project = Project()
        project.create(
            name="Ornek", description="aciklama", project_dir=tmp_path,
            ayahs=[{"surah": 1, "ayah": 1}], tafsirs=["001-001"]
        )
        return project

    def _content(self):
        return [{
            "surah": 1, "ayah": 1, "surah_name": "Fatiha",
            "tafsir_id": "001-001", "tafsir_name": "Ornek Tefsir",
            "content": "<p>icerik</p>"
        }]

    def test_html_toc_secenegi_uygulanir(self, isolated_home, tmp_path):
        from src.exporters.html_exporter import HtmlExporter

        project = self._project(tmp_path)
        exporter = HtmlExporter()

        with_toc = tmp_path / "ile.html"
        without_toc = tmp_path / "olmadan.html"
        assert exporter.export(
            project, with_toc, content_list=self._content()
        )
        assert exporter.export(
            project, without_toc, content_list=self._content(),
            include_toc=False
        )

        assert '<div class="toc">' in with_toc.read_text(encoding="utf-8")
        assert '<div class="toc">' not in without_toc.read_text(
            encoding="utf-8"
        )
        # Icerik yine uretilmis olmali, yalnizca icindekiler dusmus
        assert "section_0" in without_toc.read_text(encoding="utf-8")

    def test_html_proje_ayari_secenek_yokken_gecerli(self, isolated_home,
                                                     tmp_path):
        from src.exporters.html_exporter import HtmlExporter

        project = self._project(tmp_path)
        project.set_export_settings("html", {"include_toc": False})
        out = tmp_path / "ayar.html"

        assert HtmlExporter().export(
            project, out, content_list=self._content()
        )
        text = out.read_text(encoding="utf-8")
        assert '<div class="toc">' not in text
        assert "section_0" in text

    def test_epub_toc_okuma_sirasindan_cikar(self, isolated_home, tmp_path):
        import zipfile

        from src.exporters.epub_exporter import EpubExporter

        project = self._project(tmp_path)
        exporter = EpubExporter()

        with_toc = tmp_path / "ile.epub"
        without_toc = tmp_path / "olmadan.epub"
        assert exporter.export(
            project, with_toc, content_list=self._content()
        )
        assert exporter.export(
            project, without_toc, content_list=self._content(),
            include_toc=False
        )

        def spine_of(path):
            with zipfile.ZipFile(path) as zf:
                name = next(
                    n for n in zf.namelist() if n.endswith(".opf")
                )
                return zf.read(name).decode("utf-8")

        assert 'idref="nav"' in spine_of(with_toc)
        assert 'idref="nav"' not in spine_of(without_toc)


# ---------------------------------------------------------------------
# Bulgu 11: indirme dongusundeki istisna sessiz kismi basari uretmez
# ---------------------------------------------------------------------

class TestDownloadErrorBoundary:

    def test_beklenmeyen_istisna_hata_sayilir(self):
        from src.core.downloader import DownloadManager

        class FakeCache:
            def is_cached(self, *args, **kwargs):
                return False

        dm = DownloadManager(FakeCache(), {"001": {}})
        dm.delay_range = (0.0, 0.0)

        calls = {"n": 0}

        def exploding(source_id, tefsir_id, surah, ayah, **kwargs):
            calls["n"] += 1
            if calls["n"] == 1:
                raise ValueError("bozuk onbellek metaverisi")
            return "<p>icerik</p>"

        dm.download_ayah = exploding

        items = [
            {"source_id": "001", "tefsir_id": "1", "surah": 1, "ayah": n,
             "tafsir_name": "T"}
            for n in (1, 2)
        ]
        stats = dm.download_with_progress(items)

        assert stats["errors"] == 1
        assert stats["downloaded"] == 1


# ---------------------------------------------------------------------
# Bulgu 4: iptal edilen ya da hatali is tamamlanmis sayilmaz
# ---------------------------------------------------------------------

class TestBackgroundFinishState:

    def _manager(self):
        from src.gui.background_download_manager import (
            BackgroundDownloadManager
        )
        return BackgroundDownloadManager(download_manager=None)

    def test_iptal_edilen_is_kuyruktaki_ciktiyi_baslatmaz(self):
        manager = self._manager()
        calls = []
        manager.queue_export(lambda: calls.append("export"))

        blocked = []
        manager.queued_export_blocked.connect(
            lambda cancelled, errors: blocked.append((cancelled, errors))
        )

        manager._on_finished({
            "cached": 0, "downloaded": 0, "errors": 0, "cancelled": True
        })

        assert manager.get_status() == "cancelled"
        assert calls == []
        assert blocked == [(True, 0)]
        assert manager.has_queued_export() is True

    def test_hatali_is_onaya_birakilir(self):
        manager = self._manager()
        calls = []
        manager.queue_export(lambda: calls.append("export"))

        manager._on_finished({
            "cached": 0, "downloaded": 3, "errors": 2, "cancelled": False
        })

        assert manager.get_status() == "completed_with_errors"
        assert calls == []

        manager.run_queued_export()
        assert calls == ["export"]
        assert manager.has_queued_export() is False

    def test_eksiksiz_is_ciktiyi_baslatir(self):
        manager = self._manager()
        calls = []
        manager.queue_export(lambda: calls.append("export"))

        manager._on_finished({
            "cached": 5, "downloaded": 5, "errors": 0, "cancelled": False
        })

        assert manager.get_status() == "completed"
        assert calls == ["export"]
        assert manager.has_queued_export() is False

    def test_worker_iptal_bilgisini_tasiyor(self):
        """Worker bitis istatistigi iptal bayragini icerir."""
        from src.gui.background_download_manager import (
            BackgroundDownloadWorker
        )

        class FakeCache:
            def is_cached(self, *args, **kwargs):
                return True

        class FakeManager:
            cache = FakeCache()

        worker = BackgroundDownloadWorker(FakeManager(), [{
            "source_id": "001", "tefsir_id": "1", "surah": 1, "ayah": 1
        }])
        results = []
        worker.finished.connect(results.append)
        worker.cancel()
        worker.run()

        assert results and results[0]["cancelled"] is True
