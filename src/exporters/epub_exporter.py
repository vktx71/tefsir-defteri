"""EPUB export modulu."""

from pathlib import Path
from typing import Optional

from ebooklib import epub

from src.exporters.base import BaseExporter
from src.i18n import tr
from src.utils.html_processor import sanitize_html_for_epub, split_large_html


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
               **options) -> bool:
        """Projeyi EPUB formatinda disa aktar."""
        if not project.is_open:
            return False

        book = epub.EpubBook()

        # Meta bilgiler
        book.set_identifier(f"tefsir-dizini-{project.name}")
        book.set_title(project.name)
        book.set_language("tr")
        book.add_author(project.data.get("description", ""))

        # Kapak
        include_cover = project.get_export_settings("epub").get(
            "include_cover", True
        )
        if include_cover and cover_path and Path(cover_path).exists():
            with open(cover_path, "rb") as f:
                cover_data = f.read()
            book.set_cover("cover.png", cover_data)

        # CSS
        style = epub.EpubItem(
            uid="style",
            file_name="style/default.css",
            media_type="text/css",
            content=self._get_default_css().encode("utf-8")
        )
        book.add_item(style)

        # Icerik bolumleri
        chapters = []
        toc = []

        if content_list:
            chapters, toc = self._build_chapters(
                content_list, style, book
            )

        # Spine
        spine = ["nav"]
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
        epub.write_epub(str(output_path), book, {})

        return True

    def _build_chapters(self, content_list: list, style, book):
        """Icerik listesinden EPUB bolumleri olustur."""
        chapters = []
        toc = []
        chapter_idx = 0

        for item in content_list:
            surah = item["surah"]
            surah_name = item.get("surah_name", "")
            ayah = item["ayah"]
            tafsir_name = item.get("tafsir_name", "")
            content = item.get("content", "")

            if not content:
                content = f"<p>{tr.READER_NO_CONTENT}</p>"

            title = f"{surah_name} - Ayet {ayah} - {tafsir_name}"

            # Buyuk icerikleri parcala
            parts = split_large_html(content)

            for part_idx, part_content in enumerate(parts):
                chapter_idx += 1
                file_name = f"chapter_{chapter_idx:04d}.xhtml"

                sanitized = sanitize_html_for_epub(part_content)

                chapter = epub.EpubHtml(
                    title=title if part_idx == 0 else f"{title} (devam)",
                    file_name=file_name,
                    lang="tr"
                )

                body = f"<h2>{title}</h2>\n{sanitized}"
                chapter.content = body.encode("utf-8")
                chapter.add_item(style)

                book.add_item(chapter)
                chapters.append(chapter)

                if part_idx == 0:
                    toc.append(epub.Link(
                        file_name, title, f"ch{chapter_idx}"
                    ))

        return chapters, toc

    def _get_default_css(self) -> str:
        """Varsayilan EPUB CSS'i."""
        return """
body {
    font-family: serif;
    line-height: 1.6;
    margin: 1em;
    direction: ltr;
}

h2 {
    font-size: 1.2em;
    margin-bottom: 0.5em;
    border-bottom: 1px solid #ccc;
    padding-bottom: 0.3em;
}

[lang="ar"], [dir="rtl"] {
    direction: rtl;
    text-align: right;
    font-family: "Amiri", "Traditional Arabic", serif;
    font-size: 1.2em;
    line-height: 2;
}

p {
    margin: 0.5em 0;
    text-align: justify;
}
"""
