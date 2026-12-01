"""PDF export modülü (WeasyPrint tabanlı)."""

import base64
import html
from pathlib import Path

from src.core.cache import CacheManager
from src.exporters.base import BaseExporter, prepare_cover_image
from src.utils.fonts import data_uri, font_face_css
from src.i18n import tr
from src.utils.text_utils import section_lang_attrs
from src.utils.color_adjuster import adjust_html_colors
from src.utils.html_processor import (
    clean_ayah_markers, fix_encoding_for_language,
    sanitize_html_for_display, wrap_arabic_text,
)


def _system_has_fonts() -> bool:
    """Fontconfig'in en az bir yazı tipi tanıdığını doğrula."""
    try:
        import ctypes
        import ctypes.util

        lib_name = ctypes.util.find_library("fontconfig")
        if not lib_name:
            # Kütüphane bulunamadıysa engelleme; WeasyPrint kendi
            # hatasını versin
            return True

        fc = ctypes.CDLL(lib_name)
        fc.FcInitLoadConfigAndFonts.restype = ctypes.c_void_p
        config = fc.FcInitLoadConfigAndFonts()
        if not config:
            return True

        # FcConfigGetFonts(config, FcSetSystem=0) -> FcFontSet*
        fc.FcConfigGetFonts.argtypes = [ctypes.c_void_p, ctypes.c_int]
        fc.FcConfigGetFonts.restype = ctypes.c_void_p
        font_set = fc.FcConfigGetFonts(config, 0)
        if not font_set:
            return False

        # FcFontSet yapısının ilk alanı nfont (int)
        return ctypes.cast(
            font_set, ctypes.POINTER(ctypes.c_int)
        ).contents.value > 0
    except Exception:
        return True


def _make_offline_fetcher():
    """WeasyPrint için yalnızca gömülü data: kaynaklarına izin veren getirici.

    WeasyPrint 70 ile default_url_fetcher kaldırıldı; yerine URLFetcher
    alt sınıfı verilir. Kaynaktan gelen içerik uzak sunucuya veya yerel
    dosyalara başvuruyorsa istek yapılmaz, yönlendirme izlenmez.
    """
    from weasyprint.urls import URLFetcher

    class OfflineURLFetcher(URLFetcher):
        def __init__(self):
            super().__init__(
                allowed_protocols={"data"}, allow_redirects=False
            )

        def fetch(self, url, headers=None):
            if not str(url).lower().startswith("data:"):
                raise ValueError(f"Harici kaynak engellendi: {url[:80]}")
            return super().fetch(url, headers)

    return OfflineURLFetcher()


def _offline_url_fetcher(url: str, *args, **kwargs):
    """Tek bir adresi çevrimdışı kurala göre getir (data: dışı engellenir)."""
    if not url.lower().startswith("data:"):
        raise ValueError(f"Harici kaynak engellendi: {url[:80]}")
    return _make_offline_fetcher().fetch(url)


PDF_THEMES = ("light", "dark", "both")
DARK_SUFFIX = "-koyu"

# Koyu PDF renkleri: tam siyah degil, koyu gri zemin; hepsi zemine karsi
# WCAG AA (4.5:1) ustunde karsitlikta
DARK_PDF_COLORS = {
    "background": "#1e1e24",
    "text": "#e6e6ec",
    "heading_rule": "#8a8a9a",
    "link": "#8cb4ff",
    "accent": "#f2c46d",
}


def normalize_pdf_theme(value) -> str:
    """Gecersiz tema degerini 'light' yap."""
    return value if value in PDF_THEMES else "light"


def default_pdf_theme() -> str:
    """Uygulama ayarlarindaki varsayilan PDF temasi."""
    try:
        from src.utils.file_utils import load_settings
        return normalize_pdf_theme(load_settings().get("pdf_theme"))
    except Exception:
        return "light"


def dark_pdf_path(output_path: Path) -> Path:
    """Koyu PDF'in yolu: ad sonuna '-koyu' eklenir."""
    output_path = Path(output_path)
    return output_path.with_name(
        f"{output_path.stem}{DARK_SUFFIX}{output_path.suffix}"
    )


def pdf_theme_outputs(output_path: Path, theme: str) -> list:
    """Temaya gore uretilecek (yol, tema) ciftleri."""
    output_path = Path(output_path)
    theme = normalize_pdf_theme(theme)
    if theme == "light":
        return [(output_path, "light")]
    if theme == "dark":
        return [(dark_pdf_path(output_path), "dark")]
    return [(output_path, "light"), (dark_pdf_path(output_path), "dark")]


class PdfExporter(BaseExporter):
    """PDF formatında dışa aktarma."""

    @property
    def format_name(self) -> str:
        return "pdf"

    @property
    def file_extension(self) -> str:
        return ".pdf"

    def export(self, project, output_path: Path,
               content_list: list = None,
               cover_path: Path = None,
               **options) -> bool:
        """Projeyi PDF formatında dışa aktar."""
        # WeasyPrint, Pango gibi yerel kutuphaneleri ice aktarma aninda
        # yukler. Bunlar yoksa (ozellikle Windows'ta) anlasilmaz bir DLL
        # hatasi duser; kullaniciya ne kurmasi gerektigi soylenir.
        try:
            from weasyprint import HTML
        except (ImportError, OSError) as hata:
            raise RuntimeError(
                tr.ERR_PDF_ENGINE_MISSING.format(hata)
            ) from hata

        if not project.is_open:
            return False

        # Sistemde hic yazi tipi yoksa WeasyPrint cizim asamasinda
        # cokuyor; kullaniciya anlasilir bir hata vermek daha iyi
        if not _system_has_fonts():
            raise RuntimeError(tr.ERR_PDF_NO_FONTS)

        pdf_settings = project.get_export_settings("pdf")
        include_cover = self.resolve_option(
            options, "include_cover",
            pdf_settings.get("include_cover"), True
        )
        include_toc = self.resolve_option(
            options, "include_toc", pdf_settings.get("include_toc"), True
        )
        font_size = pdf_settings.get("font_size", 12)
        # Bellekteki ayar doğrulanmamış olabilir; CSS'e yalnız sayı girer
        if (not isinstance(font_size, (int, float))
                or isinstance(font_size, bool)
                or not 6 <= font_size <= 72):
            font_size = 12

        theme = options.get("pdf_theme")
        theme = (normalize_pdf_theme(theme) if theme
                 else default_pdf_theme())
        output_path = Path(output_path)
        output_path.parent.mkdir(parents=True, exist_ok=True)
        for path, variant in pdf_theme_outputs(output_path, theme):
            self._write_pdf(
                HTML, project, path, content_list, cover_path,
                include_cover, include_toc, font_size, variant
            )
        return True

    def _write_pdf(self, HTML, project, output_path, content_list,
                   cover_path, include_cover, include_toc, font_size,
                   theme: str = "light"):
        """Tek bir temayla PDF yaz."""
        html_parts = []
        html_parts.append(
            self._get_html_header(project.name, font_size, theme)
        )

        description = project.data.get("description", "")

        # Kapak
        if include_cover and cover_path and Path(cover_path).exists():
            html_parts.append(self._build_cover_page(
                project.name, description, cover_path
            ))
        else:
            # Kapak yoksa başlık sayfası ekle
            desc_html = (
                f"<p>{html.escape(description)}</p>" if description else ""
            )
            html_parts.append(
                f'<div class="cover-page">'
                f'<h1>{html.escape(project.name)}</h1>'
                f'{desc_html}'
                f'</div>'
            )

        # İçindekiler
        toc_entries = []

        # İçerik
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
                content = wrap_arabic_text(content)
                if theme == "dark":
                    # Kaynaktaki koyu yazi renkleri koyu zeminde kaybolmasin
                    content = adjust_html_colors(
                        content, min_lightness=0.70, max_bg_lightness=0.22
                    )
                attrs = section_lang_attrs(item.get("language", ""))
                html_parts.append(
                    f'<div class="section" id="{anchor}"{attrs}>'
                    f'<h2>{html.escape(title)}</h2>'
                    f'{content}'
                    f'</div>'
                )

        # TOC ekle
        if include_toc and toc_entries:
            toc_html = self._build_toc(toc_entries)
            # 0: başlık, 1: kapak ya da başlık sayfası; içindekiler ondan
            # sonra gelir
            html_parts.insert(2, toc_html)

        html_parts.append("</body></html>")
        full_html = "\n".join(html_parts)

        # PDF oluştur

        # Yalnizca gomulu data: kaynaklarina izin veren getirici ile
        # PDF motorunun uzak veya yerel dosya cozmesi engellenir
        html_doc = HTML(string=full_html, url_fetcher=_make_offline_fetcher())
        # Atomik yazma: yarida kalan yazma onceki kitabi bozmaz
        from src.utils.file_utils import atomic_output_path
        with atomic_output_path(output_path) as tmp_path:
            html_doc.write_pdf(str(tmp_path))

    @staticmethod
    def _dark_css() -> str:
        """Koyu tema ek CSS'i."""
        c = DARK_PDF_COLORS
        return f"""
@page {{ background: {c["background"]}; }}
html, body {{ background: {c["background"]}; color: {c["text"]}; }}
h2 {{ border-bottom-color: {c["heading_rule"]}; }}
a {{ color: {c["link"]}; }}
sup {{ color: {c["accent"]}; }}
"""

    def _get_html_header(self, title: str, font_size: int,
                         theme: str = "light") -> str:
        """PDF için HTML başlık."""
        # Gömülü Amiri data: URI olarak verilir; çevrimdışı getirici
        # yerel dosyaya izin vermediği için yol değil veri kullanılır.
        font_faces = font_face_css(data_uri)
        return f"""<!DOCTYPE html>
<html lang="tr">
<head>
<meta charset="utf-8">
<title>{html.escape(title or "")}</title>
<style>
{font_faces}
body {{
    font-family: serif;
    font-size: {font_size}pt;
    line-height: 1.6;
    margin: 2cm;
}}
h2 {{
    font-size: 1.3em;
    page-break-after: avoid;
    border-bottom: 1px solid #999;
    padding-bottom: 0.3em;
}}
.section {{
    page-break-before: auto;
    margin-bottom: 2em;
}}
.cover-page {{
    page-break-after: always;
    text-align: center;
    padding-top: 2cm;
}}
.cover-page .cover-image {{
    max-width: 80%;
    max-height: 60vh;
    margin-bottom: 2em;
}}
.cover-page h1 {{
    font-size: 2em;
    margin-top: 1em;
}}
.toc {{
    page-break-after: always;
}}
.toc h2 {{
    border: none;
}}
.toc ul {{
    list-style: none;
    padding: 0;
}}
.toc li {{
    margin: 0.3em 0;
}}
[lang="ar"], [dir="rtl"] {{
    direction: rtl;
    text-align: right;
    font-family: "Amiri", "Amiri Quran", "Scheherazade New", "Noto Naskh Arabic", "Traditional Arabic", "Noto Sans Arabic", serif;
    font-size: 1.2em;
    line-height: 2;
}}
{self._dark_css() if theme == "dark" else ""}
</style>
</head>
<body>"""

    def _build_cover_page(self, title: str, description: str,
                          cover_path: Path = None) -> str:
        """Kapak sayfası HTML'i."""
        cover_img = ""
        if cover_path and Path(cover_path).exists():
            # Kapak küçültülüp JPEG'e çevrilir; özgün PNG projede kalır
            data, _ext, mime = prepare_cover_image(cover_path)
            cover_data = base64.b64encode(data).decode("utf-8")
            cover_img = f'<img src="data:{mime};base64,{cover_data}" class="cover-image" alt="Kapak"/>'

        return f"""
<div class="cover-page">
    {cover_img}
    <h1>{html.escape(title or "")}</h1>
    <p>{html.escape(description or "")}</p>
</div>"""

    def _build_toc(self, entries: list) -> str:
        """Icindekiler HTML'i."""
        items = ""
        for title, anchor in entries:
            items += (
                f'<li><a href="#{anchor}">{html.escape(title)}</a></li>\n'
            )

        return f"""
<div class="toc">
    <h2>Icindekiler</h2>
    <ul>
        {items}
    </ul>
</div>"""
