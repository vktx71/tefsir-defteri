"""Indirme sonuclarinin ayrilmasi: indi / kaynakta yok / hata.

Kaynakta olmayan tefsir ile indirilemeyen tefsir ayni sey degildir:
birincisi yeniden denemekle duzelmez, ikincisi duzelebilir. Bu testler
ayrimin cekirdekte, istatistiklerde ve CLI ciktisinda korundugunu
dogrular.
"""

from src.core import downloader
from src.core.cache import CacheManager, NOT_FOUND_MARKER
from src.core.downloader import DownloadManager


class SahteOnbellek:
    """Verilen anahtarlari onbellekte sayan, digerlerini saymayan onbellek."""

    def __init__(self, isaretciler=None, icerikler=None):
        # (source_id, surah, tefsir_id, ayah) demetleri
        self.isaretciler = set(isaretciler or [])
        self.icerikler = set(icerikler or [])

    def is_cached(self, source_id, surah, tefsir_id, ayah):
        anahtar = (source_id, surah, tefsir_id, ayah)
        return anahtar in self.isaretciler or anahtar in self.icerikler

    def is_not_found_file(self, source_id, surah, tefsir_id, ayah):
        return (source_id, surah, tefsir_id, ayah) in self.isaretciler


def ogeler(sayi=3, source_id="001"):
    return [
        {"source_id": source_id, "tefsir_id": "1", "surah": 1, "ayah": n,
         "tafsir_name": "Ornek Tefsir"}
        for n in range(1, sayi + 1)
    ]


# ---------------------------------------------------------------------
# Onbellek: ucuz isaretci kontrolu
# ---------------------------------------------------------------------

class TestIsaretciKontrolu:

    def test_isaretci_dosyasi_taninir(self, tmp_path):
        cache = CacheManager(tmp_path)
        cache.save_not_found("001", 1, "1", 1)

        assert cache.is_not_found_file("001", 1, "1", 1) is True

    def test_gercek_icerik_isaretci_sayilmaz(self, tmp_path):
        cache = CacheManager(tmp_path)
        cache.save_to_cache("001", 1, "1", 1, "<p>tefsir metni</p>")

        assert cache.is_not_found_file("001", 1, "1", 1) is False

    def test_buyuk_dosya_okunmadan_elenir(self, tmp_path):
        """Isaretci boyutunu asan dosya icerigi okunmadan elenmeli."""
        cache = CacheManager(tmp_path)
        cache.save_to_cache("001", 1, "1", 1, NOT_FOUND_MARKER + "x" * 500)

        assert cache.is_not_found_file("001", 1, "1", 1) is False

    def test_olmayan_dosya(self, tmp_path):
        cache = CacheManager(tmp_path)

        assert cache.is_not_found_file("001", 1, "1", 1) is False


# ---------------------------------------------------------------------
# download_ayah_detailed: sonuc siniflandirmasi
# ---------------------------------------------------------------------

class TestSonucSiniflandirmasi:

    def _yonetici(self):
        dm = DownloadManager(SahteOnbellek(), {"001": {}})
        dm.delay_range = (0.0, 0.0)
        return dm

    def test_icerik_indirildi(self):
        dm = self._yonetici()
        dm.download_ayah = lambda *a, **k: "<p>icerik</p>"

        sonuc, icerik, sebep = dm.download_ayah_detailed("001", "1", 1, 1)

        assert sonuc == downloader.RESULT_DOWNLOADED
        assert icerik == "<p>icerik</p>"
        assert sebep == ""

    def test_kaynakta_yok(self):
        dm = self._yonetici()
        dm.download_ayah = lambda *a, **k: NOT_FOUND_MARKER

        sonuc, _icerik, sebep = dm.download_ayah_detailed("001", "1", 1, 1)

        assert sonuc == downloader.RESULT_NOT_FOUND
        assert sebep

    def test_hata_sebebi_tasinir(self):
        """download_ayah'in kaydettigi sebep cagirana ulasmali."""
        dm = self._yonetici()

        def basarisiz(*args, **kwargs):
            dm._set_error("sunucu yanit vermedi")
            return None

        dm.download_ayah = basarisiz

        sonuc, _icerik, sebep = dm.download_ayah_detailed("001", "1", 1, 1)

        assert sonuc == downloader.RESULT_ERROR
        assert sebep == "sunucu yanit vermedi"

    def test_sebepsiz_hata_bos_birakilmaz(self):
        dm = self._yonetici()
        dm.download_ayah = lambda *a, **k: None

        sonuc, _icerik, sebep = dm.download_ayah_detailed("001", "1", 1, 1)

        assert sonuc == downloader.RESULT_ERROR
        assert sebep

    def test_istisna_hata_sayilir(self):
        dm = self._yonetici()

        def patlayan(*args, **kwargs):
            raise ValueError("bozuk yanit")

        dm.download_ayah = patlayan

        sonuc, _icerik, sebep = dm.download_ayah_detailed("001", "1", 1, 1)

        assert sonuc == downloader.RESULT_ERROR
        assert "bozuk yanit" in sebep

    def test_iptal_hata_sayilmaz(self):
        dm = self._yonetici()
        dm.download_ayah = lambda *a, **k: None

        sonuc, _icerik, _sebep = dm.download_ayah_detailed(
            "001", "1", 1, 1, cancel_check=lambda: True
        )

        assert sonuc == downloader.RESULT_CANCELLED

    def test_onceki_hata_sonrakine_bulasmaz(self):
        """Basarili indirmeden sonra eski sebep temizlenmis olmali."""
        dm = self._yonetici()
        cagri = {"n": 0}

        def degisken(*args, **kwargs):
            cagri["n"] += 1
            if cagri["n"] == 1:
                dm._set_error("ilk hata")
                return None
            return None

        dm.download_ayah = degisken

        dm.download_ayah_detailed("001", "1", 1, 1)
        _sonuc, _icerik, sebep = dm.download_ayah_detailed("001", "1", 1, 2)

        assert sebep != "ilk hata"


# ---------------------------------------------------------------------
# download_with_progress: sayaclar ve listeler
# ---------------------------------------------------------------------

class TestToplullIndirme:

    def test_uc_sonuc_ayri_sayilir(self):
        dm = DownloadManager(SahteOnbellek(), {"001": {}})
        dm.delay_range = (0.0, 0.0)

        def karisik(source_id, tefsir_id, surah, ayah, **kwargs):
            if ayah == 1:
                return "<p>icerik</p>"
            if ayah == 2:
                return NOT_FOUND_MARKER
            dm._set_error("sunucu 500 verdi")
            return None

        dm.download_ayah = karisik

        stats = dm.download_with_progress(ogeler(3))

        assert stats["downloaded"] == 1
        assert stats["not_found"] == 1
        assert stats["errors"] == 1
        assert len(stats["not_found_items"]) == 1
        assert len(stats["error_items"]) == 1
        assert stats["error_items"][0]["reason"] == "sunucu 500 verdi"
        assert "Ayet 3" in stats["error_items"][0]["label"]

    def test_onbellekteki_isaretci_bulunamayan_sayilir(self):
        """Ikinci kosuda da eksik ayetler raporlanmali.

        Isaretci dosyasi onbellekte oldugu icin yeniden indirilmez;
        yalnizca "onbellekte" diye sayilirsa kullanici o ayetlerin
        neden bos oldugunu hicbir zaman ogrenemez.
        """
        onbellek = SahteOnbellek(
            isaretciler={("001", 1, "1", 2)},
            icerikler={("001", 1, "1", 1)},
        )
        dm = DownloadManager(onbellek, {"001": {}})
        dm.delay_range = (0.0, 0.0)
        dm.download_ayah = lambda *a, **k: "<p>icerik</p>"

        stats = dm.download_with_progress(ogeler(3))

        assert stats["cached"] == 1
        assert stats["not_found"] == 1
        assert stats["downloaded"] == 1
        assert "Ayet 2" in stats["not_found_items"][0]["label"]

    def test_item_callback_her_ogeyi_bildirir(self):
        onbellek = SahteOnbellek(isaretciler={("001", 1, "1", 3)})
        dm = DownloadManager(onbellek, {"001": {}})
        dm.delay_range = (0.0, 0.0)

        def karisik(source_id, tefsir_id, surah, ayah, **kwargs):
            return "<p>icerik</p>" if ayah == 1 else None

        dm.download_ayah = karisik

        gorulen = []
        dm.download_with_progress(
            ogeler(3),
            item_callback=lambda sonuc, item, sebep: gorulen.append(
                (sonuc, item["ayah"])
            ),
        )

        assert sorted(gorulen) == sorted([
            (downloader.RESULT_DOWNLOADED, 1),
            (downloader.RESULT_ERROR, 2),
            (downloader.RESULT_NOT_FOUND, 3),
        ])


# ---------------------------------------------------------------------
# CLI ciktisi
# ---------------------------------------------------------------------

class TestCliCiktisi:

    def test_bulunamayan_ve_hata_dokumu_basilir(self, monkeypatch, capsys):
        from src import cli

        monkeypatch.setattr(
            cli, "get_configs", lambda: ({"001": {}}, {"001-001": {}}, [])
        )
        monkeypatch.setattr(cli, "get_cache", lambda: SahteOnbellek())

        hazir = ogeler(3)
        monkeypatch.setattr(
            DownloadManager, "prepare_download_list",
            lambda self, a, t, c: hazir
        )

        def karisik(self, source_id, tefsir_id, surah, ayah, **kwargs):
            if ayah == 1:
                return "<p>icerik</p>"
            if ayah == 2:
                return NOT_FOUND_MARKER
            self._set_error("baglanti koptu")
            return None

        monkeypatch.setattr(DownloadManager, "download_ayah", karisik)

        cli.download_items([{"surah": 1, "ayah": 1}], ["001-001"])

        cikti = capsys.readouterr().out

        assert "1 indirildi" in cikti
        assert "1 kaynakta yok" in cikti
        assert "1 hata" in cikti
        assert "Kaynakta bulunamayanlar (1):" in cikti
        assert "İndirilemeyenler (1):" in cikti
        assert "baglanti koptu" in cikti
