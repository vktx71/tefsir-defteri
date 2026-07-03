"""ayah_splitter modülü testleri."""

import unittest

from src.utils.ayah_splitter import (
    DEFAULT_HEADING_PATTERN, split_surah_html, split_for_source,
    reset_pattern_cache
)


def _make_surah_html(headings):
    """Verilen başlık metinleriyle örnek sure HTML'i üret."""
    parts = ["<p><strong>Örnek Sure Meal ve Tefsiri</strong></p>"]
    for i, h in enumerate(headings, start=1):
        parts.append(f"<h2>{h}</h2>")
        parts.append(f"<p>{i}. ayetin tefsir metni burada.</p>")
    return "\n".join(parts)


class TestSplitSurahHtml(unittest.TestCase):

    def test_temel_bolme(self):
        html = _make_surah_html([
            "Secde Suresi 1. Ayet Meal ve Tefsiri",
            "Secde Suresi 2. Ayet Meal ve Tefsiri",
            "Secde Suresi 3. Ayet Meal ve Tefsiri",
        ])
        sections = split_surah_html(html)
        self.assertEqual(sorted(sections.keys()), [1, 2, 3])
        self.assertIn("2. ayetin tefsir metni", sections[2])
        self.assertNotIn("3. ayetin tefsir metni", sections[2])

    def test_giris_metni_ilk_bolume_eklenir(self):
        html = _make_surah_html([
            "1. Ayet Meal ve Tefsiri",
            "2. Ayet Meal ve Tefsiri",
        ])
        sections = split_surah_html(html)
        self.assertIn("Örnek Sure Meal ve Tefsiri", sections[1])
        self.assertNotIn("Örnek Sure Meal ve Tefsiri", sections[2])

    def test_baslik_yazim_hatasi_duzeltilir(self):
        # tahavi.com Secde suresinde 8. ayet başlığı "81. Ayet" yazılmış
        html = _make_surah_html([
            "Secde Suresi 7. Ayet Meal ve Tefsiri",
            "Secde Suresi 81. Ayet Meal ve Tefsiri",
            "Secde Suresi 9. Ayet Meal ve Tefsiri",
        ])
        # Bölüm metinleri sırayla 1., 2., 3. diye numaralandı;
        # gerçekçi olması için 8. ayet metnini elle kur
        html = html.replace("2. ayetin tefsir metni burada.",
                            "8. Sonra onun zürriyetini yaptı.")
        # İlk bölümün sıra doğrulamasını sağlamak için 7'den başlat
        html = html.replace("1. ayetin tefsir metni burada.",
                            "7. O ki, herşeyi güzel kıldı.")
        sections = split_surah_html(html)
        self.assertNotIn(81, sections)
        self.assertIn(8, sections)
        self.assertIn("zürriyetini", sections[8])

    def test_aralikli_baslik(self):
        html = _make_surah_html([
            "1. Ayet Tefsiri",
            "2-4. Ayet Tefsiri",
            "5. Ayet Tefsiri",
        ])
        sections = split_surah_html(html)
        self.assertEqual(sorted(sections.keys()), [1, 2, 3, 4, 5])
        # Aralıktaki ayetler aynı bölümü paylaşır
        self.assertEqual(sections[2], sections[3])
        self.assertEqual(sections[3], sections[4])

    def test_tek_ayetlik_icerik_bolunmez(self):
        html = "<h2>Secde Suresi 7. Ayet Meal ve Tefsiri</h2><p>Metin</p>"
        self.assertIsNone(split_surah_html(html))

    def test_bos_ve_basliksiz_icerik(self):
        self.assertIsNone(split_surah_html(""))
        self.assertIsNone(split_surah_html("<p>Başlıksız içerik</p>"))


class TestSplitForSource(unittest.TestCase):

    def setUp(self):
        reset_pattern_cache()

    def test_tahavi_kaynagi_bolme_acik(self):
        html = _make_surah_html([
            "1. Ayet Meal ve Tefsiri",
            "2. Ayet Meal ve Tefsiri",
        ])
        sections = split_for_source("004", html)
        self.assertIsNotNone(sections)
        self.assertEqual(sorted(sections.keys()), [1, 2])

    def test_diger_kaynaklarda_bolme_kapali(self):
        html = _make_surah_html([
            "1. Ayet Meal ve Tefsiri",
            "2. Ayet Meal ve Tefsiri",
        ])
        self.assertIsNone(split_for_source("001", html))


class TestCacheResplit(unittest.TestCase):
    """Eski önbellekteki çok ayetli içeriğin okuma anında bölünmesi."""

    def setUp(self):
        reset_pattern_cache()
        import tempfile
        from pathlib import Path
        from src.core.cache import CacheManager
        self._tmp = tempfile.TemporaryDirectory()
        self.cache = CacheManager(Path(self._tmp.name))

    def tearDown(self):
        self._tmp.cleanup()

    def test_eski_tum_sure_icerigi_bolunur(self):
        html = _make_surah_html([
            "1. Ayet Meal ve Tefsiri",
            "2. Ayet Meal ve Tefsiri",
            "3. Ayet Meal ve Tefsiri",
        ])
        # Eski davranış: her ayet dosyasına tüm sure yazılmış
        self.cache.save_to_cache("004", 32, "001", 2, html)

        content = self.cache.get_cached_content("004", 32, "001", 2)
        self.assertIn("2. ayetin tefsir metni", content)
        self.assertNotIn("3. ayetin tefsir metni", content)

        # Diğer ayetler de önbelleğe yazılmış olmalı
        self.assertTrue(self.cache.is_cached("004", 32, "001", 1))
        self.assertTrue(self.cache.is_cached("004", 32, "001", 3))

    def test_bolme_kapali_kaynak_oldugu_gibi_doner(self):
        html = _make_surah_html([
            "1. Ayet Meal ve Tefsiri",
            "2. Ayet Meal ve Tefsiri",
        ])
        self.cache.save_to_cache("001", 32, "001", 2, html)
        content = self.cache.get_cached_content("001", 32, "001", 2)
        self.assertEqual(content, html)


if __name__ == "__main__":
    unittest.main()


class TestDownloadCancel(unittest.TestCase):
    """download_ayah cancel_check ile erken çıkmalı (ağa hiç çıkmadan)."""

    def test_iptal_edilmis_indirme_none_doner(self):
        import tempfile
        from pathlib import Path
        from src.core.cache import CacheManager
        from src.core.downloader import DownloadManager

        with tempfile.TemporaryDirectory() as tmp:
            cache = CacheManager(Path(tmp))
            manager = DownloadManager(cache, {
                "004": {"id": "004", "source_type": "page_based",
                        "url_template": "https://example.invalid/{slug}/"}
            })
            result = manager.download_ayah(
                "004", "001", 32, 7, cancel_check=lambda: True
            )
            self.assertIsNone(result)

    def test_interruptible_sleep_iptalde_kesilir(self):
        import time
        from src.core.downloader import DownloadManager
        start = time.monotonic()
        ok = DownloadManager._interruptible_sleep(10.0, lambda: True)
        elapsed = time.monotonic() - start
        self.assertFalse(ok)
        self.assertLess(elapsed, 1.0)
