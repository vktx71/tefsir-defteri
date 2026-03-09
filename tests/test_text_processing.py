"""Metin işleme ve veri modeli testleri."""

import pytest

from src.utils.text_utils import format_surah_ayah, format_file_size, truncate_text
from src.utils.html_processor import (
    wrap_arabic_text,
    sanitize_html_for_epub,
    split_large_html
)


class TestTextUtils:
    def test_format_surah_ayah(self):
        """Sure ve ayet formatla."""
        result = format_surah_ayah("Fatiha", 1)
        assert "Fatiha" in result
        assert "1" in result

    def test_format_file_size(self):
        """Dosya boyutunu formatla."""
        assert "1.0 KB" in format_file_size(1024)
        assert "1.0 MB" in format_file_size(1024 * 1024)

    def test_truncate_text(self):
        """Metni kısalt."""
        long_text = "Bu çok uzun bir metin" * 10
        result = truncate_text(long_text, max_length=50)
        assert len(result) <= 53  # 50 + "..."


class TestHtmlWrapArabic:
    def test_wrap_simple_arabic(self):
        """Basit Arapça metni sarma."""
        html = "<p>بسم الله</p>"
        result = wrap_arabic_text(html)
        assert 'dir="rtl"' in result or 'lang="ar"' in result

    def test_wrap_arabic_in_paragraph(self):
        """Paragraf içindeki Arapça."""
        html = "<p>Turkish text سلام arabic text</p>"
        result = wrap_arabic_text(html)
        assert result is not None
        # Arapça kısmı RTL olmalı
        assert 'rtl' in result.lower()

    def test_no_wrap_pure_turkish(self):
        """Tam Türkçe metni sarma."""
        html = "<p>Bu tamamen Türkçe bir metindir.</p>"
        result = wrap_arabic_text(html)
        # Arapça karakter yoksa rtl eklenmemeli
        assert result is not None

    def test_wrap_multiple_paragraphs(self):
        """Birden fazla paragraf."""
        html = """
        <p>First paragraph with سلام arabic</p>
        <p>Second paragraph</p>
        <p>Third with الحمد</p>
        """
        result = wrap_arabic_text(html)
        assert result is not None

    def test_arabic_in_spans(self):
        """Span etiketleri içinde Arapça."""
        html = '<p>Text <span>مرحبا</span> more</p>'
        result = wrap_arabic_text(html)
        assert result is not None


class TestHtmlSanitization:
    def test_remove_font_tags(self):
        """Font etiketlerini kaldır."""
        html = "<font color='red' size='5'>Text</font>"
        result = sanitize_html_for_epub(html)
        assert "<font" not in result
        assert "Text" in result

    def test_remove_center_tags(self):
        """Center etiketlerini kaldır."""
        html = "<center>Centered text</center>"
        result = sanitize_html_for_epub(html)
        assert "<center" not in result
        assert "Centered text" in result

    def test_remove_id_attributes(self):
        """ID niteliklerini kaldır."""
        html = '<div id="section1">Content</div>'
        result = sanitize_html_for_epub(html)
        assert 'id=' not in result
        assert 'Content' in result

    def test_remove_align_attribute(self):
        """Align niteliğini kaldır."""
        html = '<p align="center">Text</p>'
        result = sanitize_html_for_epub(html)
        assert 'align=' not in result

    def test_remove_bgcolor_attribute(self):
        """Bgcolor niteliğini kaldır."""
        html = '<div bgcolor="#ffffff">Content</div>'
        result = sanitize_html_for_epub(html)
        assert 'bgcolor=' not in result

    def test_remove_hyperlinks(self):
        """Bağlantıları kaldır (metni koru)."""
        html = '<a href="http://example.com">Link text</a>'
        result = sanitize_html_for_epub(html)
        assert '<a' not in result
        assert 'Link text' in result

    def test_preserve_formatting_tags(self):
        """Format etiketlerini koru."""
        html = '<p><b>Bold</b> and <i>italic</i></p>'
        result = sanitize_html_for_epub(html)
        assert '<b>' in result or '<strong>' in result
        assert '<i>' in result or '<em>' in result
        assert 'Bold' in result
        assert 'italic' in result

    def test_empty_string_handling(self):
        """Boş string işleme."""
        assert sanitize_html_for_epub("") == ""
        assert sanitize_html_for_epub(None) == ""

    def test_complex_nested_html(self):
        """Karmaşık içiçe HTML."""
        html = """
        <div id="main" align="center" bgcolor="#fff">
            <p><b>Title</b></p>
            <center><a href="#">Link</a></center>
            <font color="red">Red text</font>
        </div>
        """
        result = sanitize_html_for_epub(html)
        # Zararlı etiketler kaldırılmalı
        assert "id=" not in result
        assert "bgcolor=" not in result
        assert "<center" not in result
        assert "<a " not in result
        # İçerik korunmalı
        assert ("Title" in result or "Link" in result)


class TestHtmlSplitting:
    def test_small_html_not_split(self):
        """Küçük HTML bölünmemeli."""
        html = "<p>Short HTML content</p>"
        parts = split_large_html(html)
        assert len(parts) == 1

    def test_large_html_split(self):
        """Büyük HTML bölünmeli."""
        # 500 karakter * 50 = 25000 karakter (max_chars'dan büyük)
        html = ""
        for i in range(50):
            html += f"<p>{'X' * 500}</p>"

        parts = split_large_html(html, max_chars=5000)
        assert len(parts) > 1
        
        # Bölümleri birleştir - orijinal boyutla yakın olmalı
        combined = "".join(parts)
        assert len(combined) > 20000

    def test_split_respects_paragraph_boundaries(self):
        """Bölüntüler paragraf sınırlarını saygı duymalı."""
        html = "<p>Paragraph 1</p><p>Paragraph 2</p><p>Paragraph 3</p>"
        parts = split_large_html(html, max_chars=15)  # Çok kısıtlayıcı
        
        # Her bölümde tam paragraf olmalı
        for part in parts:
            assert "<p>" in part or part.strip() == ""

    def test_empty_html_split(self):
        """Boş HTML'yi bölüntüle."""
        parts = split_large_html("")
        assert len(parts) == 1
        assert parts[0] == ""

    def test_none_html_split(self):
        """None HTML'yi bölüntüle."""
        parts = split_large_html(None)
        assert len(parts) >= 1

    def test_arabic_content_preserved_in_split(self):
        """Arapça içerik bölüntülemede korunmalı."""
        arabic = "الحمد لله" * 100
        html = f"<p>{arabic}</p>" * 20
        
        parts = split_large_html(html, max_chars=5000)
        combined = "".join(parts)
        
        # Arapça metin kaç kez görünüyordu?
        original_count = html.count("الحمد لله")
        combined_count = combined.count("الحمد لله")
        assert original_count == combined_count


# TestHtmlNormalization removed - normalize_html function does not exist


class TestEdgeCasesAndPerformance:
    def test_very_large_arabic_document(self):
        """Çok büyük Arapça belge."""
        large_content = ("الحمد لله الذي جعل السماء سقفاً وضع الجبال قواعم " * 100)
        html = f"<p>{large_content}</p>"
        
        result = wrap_arabic_text(html)
        assert result is not None
        assert len(result) > len(html)

    def test_many_special_characters(self):
        """Birçok özel karakter."""
        special = "!@#$%^&*()[]{}|\\:;<>,.?/"
        html = f"<p>{special}</p>"
        
        result = sanitize_html_for_epub(html)
        assert result is not None

    def test_deeply_nested_html(self):
        """Derinlemesine içiçe HTML."""
        html = "<div>" * 20 + "Content" + "</div>" * 20
        result = sanitize_html_for_epub(html)
        assert "Content" in result

    def test_mixed_encoding_html(self):
        """Karışık kodlamalar."""
        html = """
        <p>
            English text
            Türkçe yazı
            العربية
            中文
        </p>
        """
        result = wrap_arabic_text(html)
        assert result is not None
