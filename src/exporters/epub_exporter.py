"""EPUB export modulu."""

import html
from pathlib import Path
from typing import Optional, Callable

from ebooklib import epub

from src.core.cache import CacheManager
from src.exporters.base import BaseExporter, prepare_cover_image
from src.utils.fonts import FONT_MIME, font_face_css, font_paths
from src.i18n import tr
from src.utils.text_utils import section_lang_attrs
from src.utils.arabic_transliterator import transliterate_arabic
from src.utils.html_processor import (
    clean_ayah_markers, fix_encoding_for_language,
    sanitize_html_for_epub, split_large_html
)


class EpubExporter(BaseExporter):
    """EPUB formatinda disa aktarma."""

    @property
    def format_name(self) -> str:
        return "epub"

    @property
    def file_extension(self) -> str:
        return ".epub"

    def export(self, project, output_path: Path,
               content_list: list = None,
               cover_path: Path = None,
               progress_callback: Callable = None,
               **options) -> bool:
        """Projeyi EPUB formatinda disa aktar."""
        if not project.is_open:
            return False

        def report_progress(percent, message=""):
            if progress_callback:
                progress_callback(percent, message)

        report_progress(0, tr.EXPORT_STEP_PREPARING)

        book = epub.EpubBook()

        # Meta bilgiler
        book.set_identifier(f"tefsir-defteri-{project.name}")
        book.set_title(project.name)
        book.set_language("tr")

        description = project.data.get("description", "")
        if description:
            book.add_metadata('DC', 'description', description)

        # Kapak
        epub_settings = project.get_export_settings("epub")
        include_cover = self.resolve_option(
            options, "include_cover",
            epub_settings.get("include_cover"), True
        )
        # EPUB 3 gezinme belgesini zorunlu kılar; include_toc False
        # olduğunda belge korunur ama okuma sırasına konmaz, yani
        # okuyucuda ayrı bir içindekiler sayfası açılmaz
        include_toc = self.resolve_option(
            options, "include_toc", epub_settings.get("include_toc"), True
        )
        cover_page = None
        if include_cover and cover_path and Path(cover_path).exists():
            cover_data, cover_ext, _mime = prepare_cover_image(cover_path)
            cover_name = f"cover{cover_ext}"
            book.set_cover(cover_name, cover_data)

            # Kapak sayfasi xhtml olustur
            cover_page = self._create_cover_page(project.name, cover_name)
            book.add_item(cover_page)

        # Baslik sayfasi (proje adi + aciklama)
        title_page = self._create_title_page(project.name, description)
        book.add_item(title_page)

        report_progress(10, tr.EXPORT_STEP_PROCESSING)

        # CSS
        style = epub.EpubItem(
            uid="style",
            file_name="style/default.css",
            media_type="text/css",
            content=self._get_default_css().encode("utf-8")
        )
        book.add_item(style)

        # Gömülü Arapça yazı tipi: manifestte ve CSS'te
        for font_path in font_paths():
            book.add_item(epub.EpubItem(
                uid=f"font-{font_path.stem}",
                file_name=f"fonts/{font_path.name}",
                media_type=FONT_MIME,
                content=font_path.read_bytes(),
            ))

        # Icerik bolumleri
        chapters = []
        toc = []

        if content_list:
            chapters, toc = self._build_chapters(
                content_list, style, book, report_progress
            )

        report_progress(90, tr.EXPORT_STEP_WRITING)

        # Spine
        spine = []
        if cover_page:
            spine.append(cover_page)
        spine.append(title_page)
        if include_toc:
            spine.append("nav")
        spine.extend(chapters)
        book.spine = spine

        # TOC
        book.toc = toc

        # Navigasyon
        book.add_item(epub.EpubNcx())
        book.add_item(epub.EpubNav())

        # Yaz
        output_path = Path(output_path)
        output_path.parent.mkdir(parents=True, exist_ok=True)
        # Atomik yazma: yarida kalan yazma onceki kitabi bozmaz
        from src.utils.file_utils import atomic_output_path
        with atomic_output_path(output_path) as tmp_path:
            epub.write_epub(str(tmp_path), book, {})

        report_progress(100, tr.EXPORT_COMPLETE)

        return True

    def _create_title_page(self, title: str,
                          description: str) -> epub.EpubHtml:
        """Baslik sayfasi xhtml olustur (proje adi + aciklama)."""
        title_page = epub.EpubHtml(
            title=title,
            file_name="title_page.xhtml",
            lang="tr"
        )

        desc_html = (
            f"<p>{html.escape(description)}</p>" if description else ""
        )
        content = f"""<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE html>
<html xmlns="http://www.w3.org/1999/xhtml" lang="tr">
<head>
    <title>{html.escape(title or "")}</title>
    <style>
        body {{
            margin: 2em;
            text-align: center;
        }}
        h1 {{
            font-size: 1.8em;
            margin-top: 3em;
            margin-bottom: 1em;
        }}
        p {{
            font-size: 1.1em;
            line-height: 1.6;
            text-align: center;
            color: #444;
        }}
    </style>
</head>
<body>
    <h1>{html.escape(title or "")}</h1>
    {desc_html}
</body>
</html>"""

        title_page.content = content.encode("utf-8")
        return title_page

    def _create_cover_page(self, title: str,
                           cover_name: str = "cover.png") -> epub.EpubHtml:
        """Kapak sayfasi xhtml olustur."""
        cover_page = epub.EpubHtml(
            title="Kapak",
            file_name="cover_page.xhtml",
            lang="tr"
        )

        content = f"""<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE html>
<html xmlns="http://www.w3.org/1999/xhtml" lang="tr">
<head>
    <title>{html.escape(title or "")}</title>
    <style>
        body {{
            margin: 0;
            padding: 0;
            text-align: center;
        }}
        .cover-image {{
            max-width: 100%;
            max-height: 100vh;
            display: block;
            margin: 0 auto;
        }}
    </style>
</head>
<body>
    <img src="{html.escape(cover_name)}" alt="Kapak" class="cover-image"/>
</body>
</html>"""

        cover_page.content = content.encode("utf-8")
        return cover_page

    def _build_chapters(self, content_list: list, style, book,
                        report_progress: Callable):
        """Icerik listesinden EPUB bolumleri olustur."""
        chapters = []
        toc = []
        chapter_idx = 0
        total = len(content_list)

        for idx, item in enumerate(content_list):
            surah = item["surah"]
            surah_name = item.get("surah_name", "")
            tafsir_name = item.get("tafsir_name", "")
            content = item.get("content", "")

            if not content or CacheManager.is_not_found_content(content):
                content = f"<p>{tr.READER_NO_CONTENT}</p>"

            title = f"{surah_name} - {self.ayah_label(item)} - {tafsir_name}"

            # Buyuk icerikleri parcala
            parts = split_large_html(content)

            for part_idx, part_content in enumerate(parts):
                chapter_idx += 1
                file_name = f"chapter_{chapter_idx:04d}.xhtml"

                fixed = fix_encoding_for_language(
                    part_content, item.get("language", "")
                )
                cleaned = clean_ayah_markers(fixed)
                cleaned = transliterate_arabic(cleaned)
                sanitized = sanitize_html_for_epub(cleaned)

                chapter = epub.EpubHtml(
                    title=title if part_idx == 0 else f"{title} (devam)",
                    file_name=file_name,
                    lang="tr"
                )

                # Başlık yalnızca ilk parçada; devam parçalarında tekrar etmez
                if part_idx == 0:
                    body = f"<h2>{html.escape(title)}</h2>\n{sanitized}"
                else:
                    body = sanitized
                attrs = section_lang_attrs(item.get("language", ""))
                if attrs:
                    body = f"<div{attrs}>{body}</div>"
                chapter.content = body.encode("utf-8")
                chapter.add_item(style)

                book.add_item(chapter)
                chapters.append(chapter)

                if part_idx == 0:
                    toc.append(epub.Link(
                        file_name, title, f"ch{chapter_idx}"
                    ))

            # Progress (10-90 arasi)
            if total > 0:
                percent = int((idx + 1) / total * 80)
                report_progress(10 + percent, tr.EXPORT_STEP_PROCESSING)

        return chapters, toc

    def _get_default_css(self) -> str:
        """Varsayilan EPUB CSS'i."""
        # CSS style/ altında, yazı tipleri fonts/ altında durur
        return font_face_css(lambda p: f"../fonts/{p.name}") + """
body {
    font-family: serif;
    line-height: 1.6;
    margin: 1em;
}

h2 {
    font-size: 1.2em;
    margin-bottom: 0.5em;
    border-bottom: 1px solid #ccc;
    padding-bottom: 0.3em;
}

[lang="ar"], [dir="rtl"] {
    text-align: right;
    font-family: "Amiri", "Scheherazade New", "Noto Naskh Arabic", "Traditional Arabic", serif;
    font-size: 1.2em;
    line-height: 2;
}

p {
    margin: 0.5em 0;
    text-align: justify;
}
"""
