"""HTML export modülü."""

import html
from pathlib import Path

from src.core.cache import CacheManager
from src.exporters.base import BaseExporter
from src.utils.fonts import data_uri, font_face_css
from src.i18n import tr
from src.utils.arabic_transliterator import transliterate_arabic
from src.utils.text_utils import section_lang_attrs
from src.utils.html_processor import (
    clean_ayah_markers, fix_encoding_for_language,
    sanitize_html_for_display
)


class HtmlExporter(BaseExporter):
    """Tek HTML dosyası olarak dışa aktarma."""

    @property
    def format_name(self) -> str:
        return "html"

    @property
    def file_extension(self) -> str:
        return ".html"

    def export(self, project, output_path: Path,
               content_list: list = None,
               **options) -> bool:
        """Projeyi HTML formatında dışa aktar."""
        if not project.is_open:
            return False

        html_settings = project.get_export_settings("html")
        include_toc = self.resolve_option(
            options, "include_toc",
            html_settings.get("include_toc"), True
        )

        embed_font = self.resolve_option(
            options, "embed_font",
            html_settings.get("embed_font"), True
        )

        description = project.data.get("description", "")

        parts = []
        parts.append(self._get_html_header(
            project.name, description, embed_font=embed_font
        ))

        # İçerik ve TOC verisi
        toc_entries = []

        if content_list:
            for idx, item in enumerate(content_list):
                surah_name = item.get("surah_name", "")
                tafsir_name = item.get("tafsir_name", "")
                content = item.get("content", "")

                title = f"{surah_name} - {self.ayah_label(item)} - {tafsir_name}"
                anchor = f"section_{idx}"

                if not content or CacheManager.is_not_found_content(
                    content
                ):
                    content = f"<p>{tr.READER_NO_CONTENT}</p>"

                toc_entries.append((title, anchor))

                content = fix_encoding_for_language(
                    content, item.get("language", "")
                )
                content = clean_ayah_markers(content)
                content = sanitize_html_for_display(content)
                content = transliterate_arabic(content)
                attrs = section_lang_attrs(item.get("language", ""))
                parts.append(
                    f'<div class="section" id="{anchor}"{attrs}>'
                    f'<h2>{html.escape(title)}</h2>'
                    f'{content}'
                    f'</div>\n'
                )

        # TOC ekle (içerik öncesine)
        if include_toc and toc_entries:
            toc_html = self._build_toc(toc_entries)
            parts.insert(1, toc_html)

        parts.append("</body>\n</html>")

        # Yaz
        output_path = Path(output_path)
        output_path.parent.mkdir(parents=True, exist_ok=True)

        # Atomik yazma: yarida kalan yazma onceki kitabi bozmaz
        from src.utils.file_utils import atomic_output_path
        with atomic_output_path(output_path) as tmp_path:
            with open(tmp_path, "w", encoding="utf-8") as f:
                f.write("\n".join(parts))

        return True

    def _get_html_header(self, title: str,
                        description: str = "",
                        embed_font: bool = True) -> str:
        """HTML başlık."""
        # Proje adi ve aciklamasi guvenilmez veri olarak kacislanir
        safe_title = html.escape(title or "")
        safe_desc = html.escape(description or "")

        desc_meta = ""
        if safe_desc:
            desc_meta = f'\n<meta name="description" content="{safe_desc}">'
        desc_html = (
            f'\n<p class="description">{safe_desc}</p>' if safe_desc else ""
        )

        # Tek dosya taşınabilir kalsın diye Amiri data: URI olarak gömülür;
        # ayar kapalıysa gömülmez, CSS yazı tipi zinciri olduğu gibi kalır
        font_faces = font_face_css(data_uri) if embed_font else ""

        return f"""<!DOCTYPE html>
<html lang="tr">
<head>
<meta charset="utf-8">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; \
img-src data:; style-src 'unsafe-inline'; font-src data:">
<meta name="viewport" content="width=device-width, initial-scale=1.0">{desc_meta}
<title>{safe_title}</title>
<style>
{font_faces}
body {{
    font-family: Georgia, serif;
    max-width: 800px;
    margin: 0 auto;
    padding: 2em;
    line-height: 1.8;
    color: #333;
    background: #fafafa;
}}
h1 {{
    text-align: center;
    border-bottom: 2px solid #666;
    padding-bottom: 0.5em;
}}
h2 {{
    font-size: 1.2em;
    border-bottom: 1px solid #ccc;
    padding-bottom: 0.3em;
    margin-top: 2em;
}}
.section {{
    margin-bottom: 2em;
}}
.toc {{
    background: #f0f0f0;
    padding: 1em 2em;
    border-radius: 5px;
    margin-bottom: 2em;
}}
.toc ul {{
    list-style: none;
    padding: 0;
}}
.toc li {{
    margin: 0.3em 0;
}}
.toc a {{
    color: #2563eb;
    text-decoration: none;
}}
.toc a:hover {{
    text-decoration: underline;
}}
[lang="ar"], [dir="rtl"] {{
    direction: rtl;
    text-align: right;
    font-family: "Amiri", "Scheherazade New", "Noto Naskh Arabic", "Traditional Arabic", serif;
    font-size: 1.2em;
    line-height: 2;
}}
.description {{
    text-align: center;
    color: #666;
    font-size: 1.1em;
    margin-bottom: 1.5em;
}}
</style>
</head>
<body>
<h1>{safe_title}</h1>{desc_html}"""

    def _build_toc(self, entries: list) -> str:
        """İçindekiler HTML'i."""
        items = ""
        for title, anchor in entries:
            items += (
                f'<li><a href="#{anchor}">{html.escape(title)}</a></li>\n'
            )

        return f"""<div class="toc">
<h2>Icindekiler</h2>
<ul>
{items}
</ul>
</div>"""
