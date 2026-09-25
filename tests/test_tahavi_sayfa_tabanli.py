"""Sayfa tabanli kaynak (tahavi.com, 004) indirme testleri.

Hata: `cache --tafsirs "004-001" --surahs "114"` her ayet icin sebepsiz
"Indirilemedi" donuyordu. Kok neden: CLI ve ayarlar penceresi
DownloadManager'i sure listesi vermeden kuruyordu; sure slug haritasi bos
kaliyor, `_download_page_based` adres uretemeyip sessizce None donuyordu.
Yalniz surah_url_overrides tanimli sure 4 calisiyordu.

Kapsam:
- Sure listesi verilmese de slug haritasi paketteki sureler.json'dan
  kurulur ve dogru adres uretilir.
- Adres uretilemezse hata sebebi bos kalmaz.
- CLI indirme yoneticisini sure listesiyle kurar.
- Canlı ag testi: tahavi.com'dan en az bir ayet gercekten iner
  (yalniz TEFSIR_AG_TESTI=1 iken kosar).
"""

import json
import os
from pathlib import Path

import pytest

from src.core.cache import CacheManager
from src.core.downloader import DownloadManager
from src.i18n import tr

CONFIG = Path(__file__).parent.parent / "config"


@pytest.fixture(scope="module")
def sources():
    return json.loads((CONFIG / "kaynaklar.json").read_text(encoding="utf-8"))


@pytest.fixture(scope="module")
def surahs():
    return json.loads((CONFIG / "sureler.json").read_text(encoding="utf-8"))


class TestSureSlugHaritasi:

    def test_sure_listesi_verilmeden_slug_bulunur(self, tmp_path, sources):
        """Kurucuya sure listesi verilmese de slug cozulmeli."""
        dm = DownloadManager(CacheManager(tmp_path), sources)
        assert dm._get_surah_slug(114) == "nas"
        assert dm._get_surah_slug(1) == "fatiha"

    def test_sure_listesi_verilince_ayni_slug(self, tmp_path, sources,
                                             surahs):
        dm = DownloadManager(CacheManager(tmp_path), sources, surahs)
        assert dm._get_surah_slug(114) == "nas"

    def test_gecersiz_sure_bos_doner(self, tmp_path, sources):
        dm = DownloadManager(CacheManager(tmp_path), sources)
        assert dm._get_surah_slug(999) == ""


class TestSayfaAdresiUretimi:

    def test_slug_ile_adres_uretilir(self, tmp_path, sources, monkeypatch):
        """Sure listesi verilmeyen yoneticide bile dogru adres istenmeli."""
        dm = DownloadManager(CacheManager(tmp_path), sources)
        istenen = []

        def sahte_fetch(url, source_config, **kwargs):
            istenen.append(url)
            from src.core.cache import NOT_FOUND_MARKER
            return "<p>icerik</p>" if len(istenen) == 1 else NOT_FOUND_MARKER

        monkeypatch.setattr(dm, "_fetch_page_content", sahte_fetch)
        monkeypatch.setattr(dm, "_interruptible_sleep",
                            lambda *a, **k: True)
        sonuc = dm._download_page_based(sources["004"], 114)
        assert sonuc == "<p>icerik</p>"
        assert istenen[0] == "https://www.tahavi.com/nas-suresi/"

    def test_override_tanimli_sure_override_adresini_kullanir(
        self, tmp_path, sources, monkeypatch
    ):
        dm = DownloadManager(CacheManager(tmp_path), sources)
        istenen = []

        def sahte_fetch(url, source_config, **kwargs):
            istenen.append(url)
            from src.core.cache import NOT_FOUND_MARKER
            return "<p>icerik</p>" if len(istenen) == 1 else NOT_FOUND_MARKER

        monkeypatch.setattr(dm, "_fetch_page_content", sahte_fetch)
        monkeypatch.setattr(dm, "_interruptible_sleep",
                            lambda *a, **k: True)
        dm._download_page_based(sources["004"], 4)
        assert istenen[0] == "https://www.tahavi.com/nisa_suresi/"


class TestHataSebebi:

    def test_adres_uretilemezse_sebep_yazilir(self, tmp_path):
        """Slug cozulemeyen sure sessizce basarisiz olmamali."""
        config = {"id": "004", "source_type": "page_based",
                  "url_template": "https://ornek.gecersiz/{slug}-suresi/"}
        dm = DownloadManager(CacheManager(tmp_path), {"004": config})
        # Slug haritasi yuklenmis ama bu numara yok sayilsin
        dm._slug_map_loaded = True
        dm._surah_slug_map = {}
        assert dm._download_page_based(config, 114) is None
        assert dm.take_last_error() == tr.DL_REASON_NO_SURAH_URL

    def test_adres_kalibi_yoksa_sebep_yazilir(self, tmp_path):
        config = {"id": "004", "source_type": "page_based"}
        dm = DownloadManager(CacheManager(tmp_path), {"004": config})
        assert dm._download_page_based(config, 114) is None
        assert dm.take_last_error() == tr.DL_REASON_NO_SOURCE


class TestCliIndirmeYoneticisi:

    def test_cli_sure_listesini_verir(self, monkeypatch, tmp_path):
        """download_items yoneticiyi sure listesiyle kurmali."""
        from src import cli

        kurulan = {}

        class SahteYonetici:
            def __init__(self, cache, sources, sureler=None):
                kurulan["sureler"] = sureler

            def prepare_download_list(self, *a, **k):
                return []

        monkeypatch.setattr(cli, "DownloadManager", SahteYonetici)
        monkeypatch.setattr(cli, "get_cache",
                            lambda: CacheManager(tmp_path))
        cli.download_items([{"surah": 114, "ayah": 1}], ["004-001"],
                           quiet=True)
        assert kurulan["sureler"], "CLI sure listesi vermiyor"
        assert any(s["no"] == 114 for s in kurulan["sureler"])


@pytest.mark.skipif(
    os.environ.get("TEFSIR_AG_TESTI") != "1",
    reason="Canli ag testi; TEFSIR_AG_TESTI=1 ile kosar."
)
class TestCanliIndirme:

    def test_tahavi_nas_suresi_birinci_ayet_iner(self, tmp_path, sources,
                                                surahs):
        dm = DownloadManager(CacheManager(tmp_path), sources, surahs)
        icerik = dm.download_ayah("004", "001", 114, 1, max_retries=2)
        assert icerik, f"indirilemedi: {dm.take_last_error()}"
        assert len(icerik) > 200
        assert "Nas" in icerik or "Bismillâh" in icerik
