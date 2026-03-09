"""Önbellek yönetimi testleri."""

import tempfile
from pathlib import Path

import pytest

from src.core.cache import CacheManager, NOT_FOUND_MARKER


@pytest.fixture
def cache_dir():
    """Geçici önbellek dizini."""
    with tempfile.TemporaryDirectory() as d:
        yield Path(d)


@pytest.fixture
def cache_manager(cache_dir):
    """Önbellek yöneticisi örneği."""
    return CacheManager(cache_dir=cache_dir)


class TestCacheManagerInit:
    def test_init_with_custom_dir(self, cache_dir):
        cm = CacheManager(cache_dir=cache_dir)
        assert cm.cache_dir == cache_dir

    def test_init_creates_sources_dir(self, cache_dir):
        cm = CacheManager(cache_dir=cache_dir)
        sources_dir = cache_dir / "sources"
        assert sources_dir.exists()

    def test_cache_path_structure(self, cache_manager):
        path = cache_manager.get_cache_path("source1", 1, "tafsir001", 5)
        expected = cache_manager.cache_dir / "sources" / "source1" / "tefsirs" / "001" / "tafsir001" / "005.html"
        assert str(path).endswith(str(expected.relative_to(cache_manager.cache_dir)))


class TestCacheSaveRetrieve:
    def test_save_and_retrieve_content(self, cache_manager):
        content = "<p>Tefsir metni</p>"
        cache_manager.save_to_cache("source1", 1, "tafsir001", 5, content)
        
        retrieved = cache_manager.get_cached_content("source1", 1, "tafsir001", 5)
        assert retrieved == content

    def test_is_cached(self, cache_manager):
        assert not cache_manager.is_cached("source1", 1, "tafsir001", 5)
        
        cache_manager.save_to_cache("source1", 1, "tafsir001", 5, "İçerik")
        assert cache_manager.is_cached("source1", 1, "tafsir001", 5)

    def test_save_creates_directory_structure(self, cache_manager):
        cache_manager.save_to_cache("source1", 1, "tafsir001", 5, "İçerik")
        
        path = cache_manager.get_cache_path("source1", 1, "tafsir001", 5)
        assert path.exists()
        assert path.parent.exists()

    def test_non_existent_content_returns_none(self, cache_manager):
        content = cache_manager.get_cached_content("nonexistent", 1, "tafsir", 1)
        assert content is None

    def test_htm_extension_fallback(self, cache_manager):
        # .html yerine .htm dosyası oluştur
        path = cache_manager.get_cache_path("source1", 1, "tafsir001", 5)
        path.parent.mkdir(parents=True, exist_ok=True)
        htm_path = path.with_suffix(".htm")
        htm_path.write_text("<p>İçerik</p>", encoding="utf-8")
        
        # .html ile sorgulasak da .htm'yi bulmalı
        retrieved = cache_manager.get_cached_content("source1", 1, "tafsir001", 5)
        assert retrieved == "<p>İçerik</p>"


class TestNotFoundMarker:
    def test_save_not_found_marker(self, cache_manager):
        cache_manager.save_not_found("source1", 2, "tafsir001", 3)
        
        assert cache_manager.is_cached("source1", 2, "tafsir001", 3)
        assert cache_manager.is_not_found("source1", 2, "tafsir001", 3)

    def test_is_not_found_content_static_method(self):
        assert CacheManager.is_not_found_content(NOT_FOUND_MARKER)
        assert not CacheManager.is_not_found_content("<p>Tefsir</p>")
        assert not CacheManager.is_not_found_content(None)

    def test_normal_content_not_marked_as_not_found(self, cache_manager):
        cache_manager.save_to_cache("source1", 1, "tafsir001", 5, "<p>Tefsir</p>")
        assert not cache_manager.is_not_found("source1", 1, "tafsir001", 5)


class TestCacheStats:
    def test_cache_size_calculation(self, cache_manager):
        cache_manager.save_to_cache("source1", 1, "tafsir001", 1, "A" * 1000)
        cache_manager.save_to_cache("source1", 1, "tafsir001", 2, "B" * 500)
        
        size = cache_manager.get_cache_size()
        assert size > 0
        assert size >= 1500

    def test_cached_count(self, cache_manager):
        cache_manager.save_to_cache("source1", 1, "tafsir001", 1, "İçerik 1")
        cache_manager.save_to_cache("source1", 1, "tafsir001", 2, "İçerik 2")
        cache_manager.save_to_cache("source1", 2, "tafsir001", 1, "İçerik 3")
        
        assert cache_manager.get_cached_count() == 3

    def test_empty_cache_stats(self, cache_manager):
        assert cache_manager.get_cache_size() == 0
        assert cache_manager.get_cached_count() == 0


class TestCacheDeletion:
    def test_delete_single_cached_file(self, cache_manager):
        cache_manager.save_to_cache("source1", 1, "tafsir001", 5, "İçerik")
        assert cache_manager.is_cached("source1", 1, "tafsir001", 5)
        
        deleted = cache_manager.delete_cached("source1", 1, "tafsir001", 5)
        assert deleted
        assert not cache_manager.is_cached("source1", 1, "tafsir001", 5)

    def test_delete_non_existent_returns_false(self, cache_manager):
        deleted = cache_manager.delete_cached("source1", 1, "tafsir001", 5)
        assert not deleted

    def test_clear_entire_cache(self, cache_manager):
        cache_manager.save_to_cache("source1", 1, "tafsir001", 1, "İçerik 1")
        cache_manager.save_to_cache("source1", 1, "tafsir001", 2, "İçerik 2")
        cache_manager.save_to_cache("source2", 1, "tafsir002", 1, "İçerik 3")
        
        assert cache_manager.get_cached_count() == 3
        
        cache_manager.clear_cache()
        assert cache_manager.get_cached_count() == 0

    def test_clear_specific_source_cache(self, cache_manager):
        cache_manager.save_to_cache("source1", 1, "tafsir001", 1, "İçerik 1")
        cache_manager.save_to_cache("source1", 1, "tafsir001", 2, "İçerik 2")
        cache_manager.save_to_cache("source2", 1, "tafsir002", 1, "İçerik 3")
        
        cache_manager.clear_source_cache("source1")
        
        assert not cache_manager.is_cached("source1", 1, "tafsir001", 1)
        assert not cache_manager.is_cached("source1", 1, "tafsir001", 2)
        assert cache_manager.is_cached("source2", 1, "tafsir002", 1)


class TestCacheEdgeCases:
    def test_unicode_content_handling(self, cache_manager):
        content = "بسم الله الرحمن الرحيم"  # Arapça
        cache_manager.save_to_cache("source1", 1, "tafsir001", 1, content)
        
        retrieved = cache_manager.get_cached_content("source1", 1, "tafsir001", 1)
        assert retrieved == content

    def test_special_characters_in_paths(self, cache_manager):
        # Tefsir ID'de özel karakterler
        cache_manager.save_to_cache("source1", 1, "tafsir-001_v2", 1, "İçerik")
        
        assert cache_manager.is_cached("source1", 1, "tafsir-001_v2", 1)

    def test_large_html_content(self, cache_manager):
        large_content = "<html>" + ("<p>Paragraf</p>" * 1000) + "</html>"
        cache_manager.save_to_cache("source1", 1, "tafsir001", 1, large_content)
        
        retrieved = cache_manager.get_cached_content("source1", 1, "tafsir001", 1)
        assert retrieved == large_content
        assert len(retrieved) > 10000
