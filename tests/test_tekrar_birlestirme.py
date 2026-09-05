"""Gruplu ayetlerde tekrar eden tefsir metninin tek bolumde toplanmasi."""

from src.core.cache import NOT_FOUND_MARKER
from src.core.exporter import merge_repeated_content
from src.exporters.base import BaseExporter


def oge(ayah, content, tafsir="t1", surah=3):
    return {"surah": surah, "surah_name": "Al-i Imran", "ayah": ayah,
            "tafsir_id": tafsir, "tafsir_name": "Ibn Kesir",
            "content": content}


class TestBirlestirme:

    def test_ardisik_ozdes_metin_tek_bolum(self):
        sonuc = merge_repeated_content(
            [oge(38, "a"), oge(39, "a"), oge(40, "a"), oge(41, "b")]
        )
        assert [(o["ayah"], o["ayah_end"]) for o in sonuc] == [(38, 40), (41, 41)]

    def test_ayet_atlaniyorsa_birlesmez(self):
        sonuc = merge_repeated_content([oge(1, "a"), oge(3, "a")])
        assert len(sonuc) == 2

    def test_farkli_tefsir_birlesmez(self):
        sonuc = merge_repeated_content([oge(1, "a"), oge(2, "a", tafsir="t2")])
        assert len(sonuc) == 2

    def test_farkli_sure_birlesmez(self):
        sonuc = merge_repeated_content([oge(7, "a", surah=1), oge(8, "a", surah=1),
                                        oge(1, "a", surah=2)])
        assert [(o["surah"], o["ayah"], o["ayah_end"]) for o in sonuc] == [
            (1, 7, 8), (2, 1, 1)]

    def test_bos_ve_isaretci_birlesmez(self):
        sonuc = merge_repeated_content(
            [oge(1, ""), oge(2, ""), oge(3, NOT_FOUND_MARKER),
             oge(4, NOT_FOUND_MARKER)]
        )
        assert len(sonuc) == 4

    def test_girdi_degismez(self):
        girdi = [oge(1, "a"), oge(2, "a")]
        merge_repeated_content(girdi)
        assert "ayah_end" not in girdi[0]


class TestBaslik:

    def test_tek_ayet(self):
        assert BaseExporter.ayah_label({"ayah": 5}) == "Ayet 5"
        assert BaseExporter.ayah_label({"ayah": 5, "ayah_end": 5}) == "Ayet 5"

    def test_aralik(self):
        assert BaseExporter.ayah_label({"ayah": 38, "ayah_end": 40}) == "Ayet 38-40"
