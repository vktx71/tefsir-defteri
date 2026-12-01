"""0.17.1: quran.com kayık ayet grupları ve Tefsir Kütüphanesi'nin yeni adresi.

- quran.com (006) bazı tefsirlerde ayet gruplarını bir ayet kaydırır:
  112:1 istenince anahtarları ['111:5', '112:1', ...] olan Tebbet metni
  döner. İndirici kayık grubu tanır, doğru metni komşu yanıttan alır ya
  da "kaynakta hizasız" diyip yanlış metni kaydetmez.
- Önbellekte kalmış yanlış kayıtlar audit_alignment ile düzeltilir.
- Tefsir Kütüphanesi (008) tefsir.tevessum.com adresine taşındı; yeni
  sitede sure başına bölümlü JSON dosyaları var (section_json).

Ağ çağrıları taklit edilir.
"""

import json
from pathlib import Path

import pytest

from src.cli import create_parser
from src.core.cache import CacheManager, NOT_FOUND_MARKER
from src.core.downloader import (
    DownloadManager, RESULT_DOWNLOADED, RESULT_ERROR
)
from src.core.net_guard import allowed_hosts_from_pattern
from src.i18n import tr

KOK = Path(__file__).resolve().parent.parent
SURELER = json.loads((KOK / "config" / "sureler.json").read_text("utf-8"))

QURAN_CFG = {
    "id": "006",
    "url_pattern": "https://api.ornek.test/tafsirs/{tefsir_no}/by_ayah/{sure_no}:{ayet_no}",
    "source_type": "json_api",
    "json_content_path": "tafsir.text",
    "json_verses_path": "tafsir.verses",
    "request_delay": [0, 0],
}


def qc_yanit(keys, text):
    return json.dumps({"tafsir": {
        "text": text, "verses": {k: {"id": 1} for k in keys}
    }}).encode()


class SahteAg:
    """URL -> yanıt eşlemesi; istenen adresleri sayar."""

    def __init__(self, yanitlar):
        self.yanitlar = yanitlar
        self.istekler = []

    def __call__(self, url, **kw):
        self.istekler.append(url)
        yanit = self.yanitlar.get(url)
        if yanit is None:
            return None, True  # 404
        if yanit == "AG_HATASI":
            return None, False
        return yanit, False


def qc_url(no, ref):
    return f"https://api.ornek.test/tafsirs/{no}/by_ayah/{ref}"


@pytest.fixture
def dm_qc(tmp_path):
    return DownloadManager(CacheManager(tmp_path), {"006": QURAN_CFG}, SURELER)


# Rusça Sa'di (170) verisinin taklidi: her grup bir ayet kayık
KAYIK = {
    qc_url(170, "112:1"): qc_yanit(["111:5", "112:1", "112:2", "112:3"], "Ebu Leheb"),
    qc_url(170, "112:2"): qc_yanit(["111:5", "112:1", "112:2", "112:3"], "Ebu Leheb"),
    qc_url(170, "112:4"): qc_yanit(["112:4", "113:1", "113:2"], "Ihlas"),
    qc_url(170, "111:1"): qc_yanit(["110:3", "111:1", "111:2", "111:3", "111:4"], "Nasr"),
    qc_url(170, "111:5"): qc_yanit(["111:5", "112:1", "112:2", "112:3"], "Ebu Leheb"),
}


class TestQuranComHiza:
    def test_duz_grup_kabul(self, dm_qc, monkeypatch):
        ag = SahteAg({qc_url(14, "2:6"): qc_yanit(["2:6", "2:7"], "Kafirler")})
        monkeypatch.setattr(dm_qc, "_download_raw", ag)
        assert dm_qc.download_ayah("006", "14", 2, 6) == "Kafirler"
        assert len(ag.istekler) == 1

    def test_grubun_ikinci_ayeti_sure_icinde_kabul(self, dm_qc, monkeypatch):
        ag = SahteAg({qc_url(14, "2:7"): qc_yanit(["2:6", "2:7"], "Kafirler")})
        monkeypatch.setattr(dm_qc, "_download_raw", ag)
        assert dm_qc.download_ayah("006", "14", 2, 7) == "Kafirler"

    def test_kayik_grupta_dogru_metin_komsudan(self, dm_qc, monkeypatch):
        ag = SahteAg(KAYIK)
        monkeypatch.setattr(dm_qc, "_download_raw", ag)
        assert dm_qc.download_ayah("006", "170", 112, 1) == "Ihlas"
        assert ag.istekler == [qc_url(170, "112:1"), qc_url(170, "112:4")]
        assert dm_qc.cache.get_cached_content("006", 112, "170", 1) == "Ihlas"

    def test_kayik_grubun_ilk_ayeti_kendi_metni(self, dm_qc, monkeypatch):
        ag = SahteAg(KAYIK)
        monkeypatch.setattr(dm_qc, "_download_raw", ag)
        # 112:4 ile başlayan yanıt İhlas'ın (112:1-4) metnini taşır
        assert dm_qc.download_ayah("006", "170", 112, 4) == "Ihlas"
        assert len(ag.istekler) == 1

    def test_kayik_sure_ici_ayet(self, dm_qc, monkeypatch):
        ag = SahteAg(KAYIK)
        monkeypatch.setattr(dm_qc, "_download_raw", ag)
        assert dm_qc.download_ayah("006", "170", 111, 1) == "Ebu Leheb"

    def test_kayma_surmuyorsa_hizasiz(self, dm_qc, monkeypatch):
        # Urduca Beyanü'l-Kur'an (159) deseni: sonraki grup tek ayet
        ag = SahteAg({
            qc_url(159, "111:1"): qc_yanit(["110:3", "111:1", "111:2"], "Nasr 3"),
            qc_url(159, "111:3"): qc_yanit(["111:3"], "Tebbet 3"),
        })
        monkeypatch.setattr(dm_qc, "_download_raw", ag)
        sonuc, icerik, sebep = dm_qc.download_ayah_detailed("006", "159", 111, 1)
        assert sonuc == RESULT_ERROR and icerik is None
        assert sebep == tr.DL_REASON_MISALIGNED
        assert not dm_qc.cache.is_cached("006", 111, "159", 1)

    def test_istenen_ayet_anahtarlarda_yoksa_hizasiz(self, dm_qc, monkeypatch):
        ag = SahteAg({qc_url(818, "97:1"): qc_yanit(["96:1", "96:2"], "Kadir")})
        monkeypatch.setattr(dm_qc, "_download_raw", ag)
        sonuc, _, sebep = dm_qc.download_ayah_detailed("006", "818", 97, 1)
        assert sonuc == RESULT_ERROR and sebep == tr.DL_REASON_MISALIGNED
        assert len(ag.istekler) == 1  # yeniden denenmez

    def test_birlesik_serh_kayik_sayilmaz(self, dm_qc, monkeypatch):
        # Felak ile Nas'ı birlikte açıklayan eser: grup 113:1'den başlar
        keys = [f"113:{i}" for i in range(1, 6)] + [f"114:{i}" for i in range(1, 7)]
        ag = SahteAg({qc_url(157, "114:1"): qc_yanit(keys, "Muavvizeteyn")})
        monkeypatch.setattr(dm_qc, "_download_raw", ag)
        assert dm_qc.download_ayah("006", "157", 114, 1) == "Muavvizeteyn"

    def test_anahtarsiz_yanit_eskisi_gibi(self, dm_qc, monkeypatch):
        ag = SahteAg({qc_url(14, "1:1"): json.dumps(
            {"tafsir": {"text": "Besmele"}}).encode()})
        monkeypatch.setattr(dm_qc, "_download_raw", ag)
        assert dm_qc.download_ayah("006", "14", 1, 1) == "Besmele"

    def test_komsu_istegi_ag_hatasi_yeniden_dener(self, dm_qc, monkeypatch):
        yanitlar = dict(KAYIK)
        yanitlar[qc_url(170, "112:4")] = "AG_HATASI"
        ag = SahteAg(yanitlar)
        monkeypatch.setattr(dm_qc, "_download_raw", ag)
        monkeypatch.setattr("src.core.downloader.time.sleep", lambda s: None)
        assert dm_qc.download_ayah("006", "170", 112, 1, max_retries=2) is None
        assert not dm_qc.cache.is_cached("006", 112, "170", 1)
        assert len(ag.istekler) == 4

    def test_gercek_yapilandirmada_ayet_yolu(self):
        sources = json.loads((KOK / "config" / "kaynaklar.json").read_text("utf-8"))
        assert sources["006"]["json_verses_path"] == "tafsir.verses"


class TestHizaDenetimi:
    def test_eski_yanlis_kayit_duzelir(self, dm_qc, monkeypatch):
        dm_qc.cache.save_to_cache("006", 112, "170", 1, "Ebu Leheb")
        dm_qc.cache.save_to_cache("006", 112, "170", 4, "Ihlas")
        monkeypatch.setattr(dm_qc, "_download_raw", SahteAg(KAYIK))
        stats = dm_qc.audit_alignment("006", delay=False)
        assert stats["checked"] == 2
        assert stats["fixed"] == 1 and stats["unchanged"] == 1
        assert stats["fixed_items"] == [("170", 112, 1)]
        assert dm_qc.cache.get_cached_content("006", 112, "170", 1) == "Ihlas"

    def test_hizasiz_kayit_silinir(self, dm_qc, monkeypatch):
        dm_qc.cache.save_to_cache("006", 111, "159", 1, "Nasr 3")
        monkeypatch.setattr(dm_qc, "_download_raw", SahteAg({
            qc_url(159, "111:1"): qc_yanit(["110:3", "111:1", "111:2"], "Nasr 3"),
            qc_url(159, "111:3"): qc_yanit(["111:3"], "Tebbet 3"),
        }))
        stats = dm_qc.audit_alignment("006", delay=False)
        assert stats["removed"] == 1
        assert not dm_qc.cache.is_cached("006", 111, "159", 1)
        assert not list(dm_qc.cache.cache_dir.rglob("*.yedek"))

    def test_ag_hatasinda_eski_metin_geri_gelir(self, dm_qc, monkeypatch):
        dm_qc.cache.save_to_cache("006", 112, "170", 1, "Eski")
        monkeypatch.setattr(dm_qc, "_download_raw",
                            SahteAg({qc_url(170, "112:1"): "AG_HATASI"}))
        monkeypatch.setattr("src.core.downloader.time.sleep", lambda s: None)
        stats = dm_qc.audit_alignment("006", delay=False)
        assert stats["errors"] == 1
        assert dm_qc.cache.get_cached_content("006", 112, "170", 1) == "Eski"

    def test_tefsir_suzgeci_ve_isaretci_atlanir(self, dm_qc):
        dm_qc.cache.save_to_cache("006", 1, "14", 1, "a")
        dm_qc.cache.save_to_cache("006", 1, "170", 1, "b")
        dm_qc.cache.save_not_found("006", 1, "170", 2)
        assert dm_qc.cached_entries("006", ["170"]) == [("170", 1, 1)]

    def test_cli_secenegi(self):
        args = create_parser().parse_args(["cache", "--hiza-denetle"])
        assert args.hiza_denetle is True


# --- Tefsir Kütüphanesi (008) ---

TK_CFG = {
    "id": "008",
    "url_pattern": "https://tefsir.ornek.test/data/{tefsir_no}/{sure_no:03d}.json",
    "source_type": "section_json",
    "book_slugs": {"15": "ibn-kesir-tefsiri", "14": "besairul-kuran"},
    "request_delay": [0, 0],
}
UZUN = "<p>" + "tefsir metni " * 50 + "</p>"


def tk_url(slug, sure, part=None):
    ek = f".p{part}" if part else ""
    return f"https://tefsir.ornek.test/data/{slug}/{sure:03d}{ek}.json"


@pytest.fixture
def dm_tk(tmp_path):
    return DownloadManager(CacheManager(tmp_path), {"008": TK_CFG}, SURELER)


class TestTefsirKutuphanesi:
    IHLAS = json.dumps({"surah": 112, "sections": [
        {"ayah_start": 1, "ayah_end": 1, "content": "1. De ki: O Allah birdir."},
        {"ayah_start": 2, "ayah_end": 4, "content": UZUN},
    ]}).encode()

    def test_bolum_son_ayete_yazilir(self, dm_tk, monkeypatch):
        ag = SahteAg({tk_url("ibn-kesir-tefsiri", 112): self.IHLAS})
        monkeypatch.setattr(dm_tk, "_download_raw", ag)
        assert dm_tk.download_ayah("008", "15", 112, 4) == UZUN
        assert dm_tk.download_ayah("008", "15", 112, 2) == NOT_FOUND_MARKER
        assert dm_tk.download_ayah("008", "15", 112, 3) == NOT_FOUND_MARKER
        # Yalnız meal satırı olan bölüm "kaynakta yok"
        assert dm_tk.download_ayah("008", "15", 112, 1) == NOT_FOUND_MARKER
        # Sure dosyası bir kez indirilir
        assert len(ag.istekler) == 1

    def test_bolumu_olmayan_ayet_yok(self, dm_tk, monkeypatch):
        veri = json.dumps({"sections": [
            {"ayah_start": 4, "ayah_end": 4, "content": UZUN}]}).encode()
        monkeypatch.setattr(dm_tk, "_download_raw",
                            SahteAg({tk_url("ibn-kesir-tefsiri", 112): veri}))
        assert dm_tk.download_ayah("008", "15", 112, 1) == NOT_FOUND_MARKER
        assert dm_tk.cache.is_not_found_file("008", 112, "15", 1)

    def test_parca_dosyasi_aralik_anahtari(self, dm_tk, monkeypatch):
        ana = json.dumps({"sections": [
            {"ayah_start": 1, "ayah_end": 1, "part": 1},
            {"ayah_start": 65, "ayah_end": 66, "part": 3},
        ]}).encode()
        ag = SahteAg({
            tk_url("besairul-kuran", 2): ana,
            tk_url("besairul-kuran", 2, 1): json.dumps({"1": UZUN}).encode(),
            tk_url("besairul-kuran", 2, 3): json.dumps({"65-66": "<p>65-66</p>"}).encode(),
        })
        monkeypatch.setattr(dm_tk, "_download_raw", ag)
        assert dm_tk.download_ayah("008", "14", 2, 1) == UZUN
        assert dm_tk.download_ayah("008", "14", 2, 66) == "<p>65-66</p>"
        assert dm_tk.download_ayah("008", "14", 2, 65) == NOT_FOUND_MARKER

    def test_sure_dosyasi_404_kaynakta_yok(self, dm_tk, monkeypatch):
        monkeypatch.setattr(dm_tk, "_download_raw", SahteAg({}))
        assert dm_tk.download_ayah("008", "15", 112, 1) == NOT_FOUND_MARKER

    def test_ag_hatasi_kaydedilmez(self, dm_tk, monkeypatch):
        monkeypatch.setattr(dm_tk, "_download_raw", SahteAg(
            {tk_url("ibn-kesir-tefsiri", 112): "AG_HATASI"}))
        sonuc, _, _ = dm_tk.download_ayah_detailed("008", "15", 112, 4)
        assert sonuc == RESULT_ERROR
        assert not dm_tk.cache.is_cached("008", 112, "15", 4)

    def test_gercek_yapilandirma(self):
        sources = json.loads((KOK / "config" / "kaynaklar.json").read_text("utf-8"))
        tefsirs = json.loads((KOK / "config" / "tefsirler.json").read_text("utf-8"))
        cfg = sources["008"]
        assert cfg["source_type"] == "section_json"
        # Eski adres ana sayfaya yönlendiriyordu; yeni adres izinli alan
        assert allowed_hosts_from_pattern(cfg["url_pattern"]) == ("tefsir.tevessum.com",)
        for tid, info in tefsirs.items():
            if info["source_id"] == "008":
                assert info["source_tefsir_id"] in cfg["book_slugs"], tid
        url = cfg["url_pattern"].format(
            tefsir_no=cfg["book_slugs"]["15"], sure_no=112, ayet_no=1)
        assert url == "https://tefsir.tevessum.com/data/ibn-kesir-tefsiri/112.json"

    def test_indirme_basarili_sonuc(self, dm_tk, monkeypatch):
        monkeypatch.setattr(dm_tk, "_download_raw", SahteAg(
            {tk_url("ibn-kesir-tefsiri", 112): self.IHLAS}))
        sonuc, icerik, _ = dm_tk.download_ayah_detailed("008", "15", 112, 4)
        assert sonuc == RESULT_DOWNLOADED and icerik == UZUN


class TestOrnekKitaplar:
    DOSYALAR = ("ihlas-ornek.pdf", "ihlas-ornek-koyu.pdf", "ihlas-ornek.epub")

    @pytest.mark.parametrize("sayfa,onek", [
        ("docs/index.html", "ornekler/"),
        ("docs/nasil/e-kitap.html", "../ornekler/"),
    ])
    def test_sayfada_ornek_bolumu(self, sayfa, onek):
        html = (KOK / sayfa).read_text("utf-8")
        assert 'id="ornekler"' in html
        assert "metinlerin hakları kaynaklarına aittir" in html
        for ad in self.DOSYALAR:
            assert f'href="{onek}{ad}"' in html
            assert (KOK / "docs" / "ornekler" / ad).is_file()
