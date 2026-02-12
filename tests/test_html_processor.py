"""HTML islemci testleri."""

import pytest

from src.utils.html_processor import (
    wrap_arabic_text,
    sanitize_html_for_epub,
    split_large_html
)


class TestWrapArabicText:
    def test_wraps_arabic_text(self):
        html = "<p>Bu bir test ve bu Arapca: \u0628\u0633\u0645 \u0627\u0644\u0644\u0647</p>"
        result = wrap_arabic_text(html)
        assert 'lang="ar"' in result
        assert 'dir="rtl"' in result

    def test_no_arabic_text(self):
        html = "<p>Bu sadece Turkce metin.</p>"
        result = wrap_arabic_text(html)
        assert 'lang="ar"' not in result

    def test_mixed_content(self):
        html = "<p>Turkce metin \u0628\u0633\u0645 devam</p>"
        result = wrap_arabic_text(html)
        assert 'lang="ar"' in result
        assert "Turkce metin" in result
        assert "devam" in result

    def test_empty_input(self):
        result = wrap_arabic_text("")
        assert result is not None


class TestSanitizeHtml:
    def test_removes_font_tags(self):
        html = "<font color='red'>Test</font>"
        result = sanitize_html_for_epub(html)
        assert "<font" not in result
        assert "Test" in result

    def test_removes_center_tags(self):
        html = "<center>Ortali metin</center>"
        result = sanitize_html_for_epub(html)
        assert "<center" not in result
        assert "Ortali metin" in result

    def test_removes_forbidden_attrs(self):
        html = '<p align="center" bgcolor="#fff">Test</p>'
        result = sanitize_html_for_epub(html)
        assert "align" not in result
        assert "bgcolor" not in result
        assert "Test" in result

    def test_removes_id_attrs(self):
        html = '<div id="test">Icerik</div>'
        result = sanitize_html_for_epub(html)
        assert 'id=' not in result
        assert "Icerik" in result

    def test_unwraps_links(self):
        html = '<a href="http://example.com">Link</a>'
        result = sanitize_html_for_epub(html)
        assert "<a" not in result
        assert "Link" in result

    def test_empty_input(self):
        assert sanitize_html_for_epub("") == ""
        assert sanitize_html_for_epub(None) == ""


class TestSplitLargeHtml:
    def test_small_html_not_split(self):
        html = "<p>Kisa metin</p>"
        parts = split_large_html(html)
        assert len(parts) == 1
        assert "Kisa metin" in parts[0]

    def test_large_html_split(self):
        # max_chars'dan buyuk HTML olustur
        html = ""
        for i in range(100):
            html += f"<p>{'X' * 500} paragraf {i}</p>"

        parts = split_large_html(html, max_chars=5000)
        assert len(parts) > 1

    def test_empty_input(self):
        parts = split_large_html("")
        assert len(parts) == 1
        assert parts[0] == ""

    def test_none_input(self):
        parts = split_large_html(None)
        assert len(parts) == 1
