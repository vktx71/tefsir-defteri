"""Altafsir'de tefsiri olmayan ayet sayfasi icerik sanilmamali.

Site boyle ayetlerde 200 donup "tefsir yok" cumlesini basar; eski surum
ayiklayamayinca sayfanin tamamini onbellege yaziyordu. Testler hem
indirme aninda hem onbellekten okurken bu kayitlarin isaretciye
cevrildigini dogrular.
"""

from src.core.cache import (
    CacheManager, NOT_FOUND_MARKER, ALTAFSIR_MISSING_PHRASE,
    SUSPICIOUS_CONTENT_SIZE,
)


class TestGecersizIcerik:

    def test_bos_ayet_cumlesi_gecersiz(self):
        icerik = f"<html><body>menu {ALTAFSIR_MISSING_PHRASE}</body></html>"
        assert CacheManager.is_invalid_content("005", icerik) is True

    def test_asiri_buyuk_icerik_gecersiz(self):
        icerik = "x" * (SUSPICIOUS_CONTENT_SIZE + 1)
        assert CacheManager.is_invalid_content("005", icerik) is True

    def test_normal_icerik_gecerli(self):
        assert CacheManager.is_invalid_content("005", "<p>tefsir</p>") is False

    def test_baska_kaynakta_kontrol_yok(self):
        icerik = "x" * (SUSPICIOUS_CONTENT_SIZE + 1)
        assert CacheManager.is_invalid_content("001", icerik) is False

    def test_isaretci_gecersiz_sayilmaz(self):
        assert CacheManager.is_invalid_content("005", NOT_FOUND_MARKER) is False


class TestOnbellekOkuma:

    def test_okurken_isaretciye_cevrilir(self, tmp_path):
        cache = CacheManager(tmp_path)
        cache.save_to_cache("005", 7, "014", 103,
                            f"<div>{ALTAFSIR_MISSING_PHRASE}</div>")

        assert cache.get_cached_content("005", 7, "014", 103) == NOT_FOUND_MARKER
        assert cache.is_not_found_file("005", 7, "014", 103) is True

    def test_toplu_temizlik(self, tmp_path):
        cache = CacheManager(tmp_path)
        cache.save_to_cache("005", 7, "014", 1,
                            f"<div>{ALTAFSIR_MISSING_PHRASE}</div>")
        cache.save_to_cache("005", 7, "014", 2, "y" * 50000)
        cache.save_to_cache("005", 7, "014", 3, "<p>gercek tefsir</p>")
        cache.save_to_cache("001", 7, "1", 1, "y" * 50000)

        assert cache.purge_invalid("005") == 2
        assert cache.is_not_found_file("005", 7, "014", 1)
        assert cache.is_not_found_file("005", 7, "014", 2)
        assert cache.get_cached_content("005", 7, "014", 3) == "<p>gercek tefsir</p>"
        assert cache.purge_invalid("005") == 0
