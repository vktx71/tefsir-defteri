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

    def test_yedek_bolme_numarali_paragraflar(self):
        # Eski şablon (tahavi.com Taha gibi): ayet başlığı yok,
        # her ayet "N. meal" paragrafı ile başlar
        html = (
            "<p>Bismillâhirrahmânirrahîm</p>"
            "<p>Bu mübarek sûre Mekke'de nâzil olmuştur.</p>"
            "<p>1. Tâ, Hâ.</p>"
            "<p>1. Bu mübarek âyetler Kur'an'ın hikmetini beyan eder.</p>"
            "<p>2. Kur'an'ı sana meşakkate düşesin diye indirmedik.</p>"
            "<p>2. Hak Teâlâ Hazretleri buyuruyor ki.</p>"
            "<p>3. Ancak korkar kimseler için bir öğüt olarak indirdik.</p>"
            "<p>3. Evet, buyuruluyor ki.</p>"
            "<p>4. Yeri ve gökleri yaratan zat tarafından indirilmiştir.</p>"
            "<p>4. Evet, Kur'an-ı Kerim bir mukaddes kitaptır.</p>"
        )
        sections = split_surah_html(html)
        self.assertEqual(sorted(sections.keys()), [1, 2, 3, 4])
        self.assertIn("Bismillâhirrahmânirrahîm", sections[1])
        self.assertIn("Tâ, Hâ", sections[1])
        self.assertIn("meşakkate", sections[2])
        self.assertNotIn("meşakkate", sections[1])
        self.assertIn("öğüt", sections[3])
        self.assertNotIn("öğüt", sections[2])

    def test_yedek_bolme_giris_ozeti_elenir(self):
        # Giriş bölümündeki "1. ... 2. ..." özet maddeleri ayet
        # sınırı sanılmamalı (Müzzemmil girişindeki gibi)
        html = (
            "<p>Bu sûrenin içeriğinin özeti şöyledir:</p>"
            "<p>1. Namaz kılmasını emretmek.</p>"
            "<p>2. Tevekkül edilmesini bildirmek.</p>"
            "<p>1. Ey örtüsüne bürünüp örtünen!</p>"
            "<p>1. Bu mübârek âyetler iltifat içerir.</p>"
            "<p>2. Geceleyin kalk, birazı müstesnâ.</p>"
            "<p>2. İbâdete, namaza devam et.</p>"
            "<p>3. Onun yarısı kalk veya ondan biraz eksilt.</p>"
            "<p>4. Veya onun üzerine artır ve Kur'an'ı tane tane oku.</p>"
        )
        sections = split_surah_html(html)
        self.assertEqual(sorted(sections.keys()), [1, 2, 3, 4])
        # Özet maddeleri girişle birlikte ilk bölümde kalır
        self.assertIn("örtüsüne bürünüp", sections[1])
        self.assertIn("Geceleyin kalk", sections[2])
        self.assertNotIn("Geceleyin kalk", sections[1])
        self.assertIn("yarısı kalk", sections[3])

    def test_yedek_bolme_kisa_zincir_bolunmez(self):
        # Tek ayetlik bölüm içinde kısa bir özet listesi (1., 2., 3.)
        # yeniden bölmeye yol açmamalı
        html = (
            "<p>Bu sûrenin içeriğinin özeti şöyledir:</p>"
            "<p>1. Namaz kılmasını emretmek.</p>"
            "<p>2. Tevekkül edilmesini bildirmek.</p>"
            "<p>3. Kolaylık gösterilmesini bildirmek.</p>"
            "<p>Ey örtüsüne bürünüp örtünen! Tefsir metni burada.</p>"
        )
        self.assertIsNone(split_surah_html(html))

    def test_yedek_bolme_araliklar(self):
        html = (
            "<p>1. Birinci ayet meali.</p>"
            "<p>Tefsir metni.</p>"
            "<p>2-4. İkiden dörde ayetlerin meali.</p>"
            "<p>Tefsir metni.</p>"
            "<p>5. Beşinci ayet meali.</p>"
        )
        sections = split_surah_html(html)
        self.assertEqual(sorted(sections.keys()), [1, 2, 3, 4, 5])
        self.assertEqual(sections[2], sections[3])

    def test_numarali_baslik_bolme(self):
        # Bakara şablonu: mealler "Ayet" kelimesi olmadan h2 başlığında,
        # araya sosyal paylaşım SVG'leri (<path>) girer
        html = (
            "<h1>2-BAKARA SÛRESİ</h1>"
            "<p>Bu mübârek sûre Medine'de inmiştir.</p>"
            "<h2><strong>1. Elm = Elif, lâm, mîm.</strong></h2>"
            "<p>1. Bu âyeti kerime hakkında tefsir metni.</p>"
            "<h2><strong>2. İşte bu kitap ki, bunda bir kuşku yoktur.</strong></h2>"
            "<p>2. Tefsir metni devam eder.</p>"
            '<svg><path d="M504 256C504 119 393 8 256 8S8 119 8 256"></path></svg>'
            "<h2><strong>3. O müttakiler ki, gayba inanırlar.</strong></h2>"
            "<p>3. Üçüncü ayetin tefsiri.</p>"
        )
        sections = split_surah_html(html)
        self.assertEqual(sorted(sections.keys()), [1, 2, 3])
        self.assertIn("BAKARA", sections[1])
        self.assertIn("kuşku yoktur", sections[2])
        self.assertNotIn("kuşku yoktur", sections[1])
        self.assertIn("müttakiler", sections[3])

    def test_bolunmus_icerik_tekrar_bolunmez(self):
        # Bölümler işaretlenir; işaretli içerik ikinci kez bölünmez
        html = _make_surah_html([
            "1. Ayet Meal ve Tefsiri",
            "2. Ayet Meal ve Tefsiri",
        ])
        sections = split_surah_html(html)
        self.assertIsNotNone(sections)
        for sec in sections.values():
            self.assertIsNone(split_surah_html(sec))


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
