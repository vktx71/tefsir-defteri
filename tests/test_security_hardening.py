"""Güvenlik sertleştirme testleri (codex raporu bulgu 2-6, 8)."""

import json
import tempfile
from pathlib import Path

import pytest

from src.core.net_guard import (
    BlockedRequestError, allowed_hosts_from_pattern, check_url, host_matches
)
from src.core.project import Project, validate_tdp, MAX_TDP_BYTES
from src.utils.html_processor import sanitize_html_for_display
from src.utils.path_utils import (
    is_within, resolve_within, safe_filename, safe_output_path
)
from tests.helpers import weasyprint_gerekli, write_png


@pytest.fixture
def temp_dir():
    with tempfile.TemporaryDirectory() as d:
        yield Path(d)


class TestSafeFilename:
    """Bulgu 6: proje adı dosya yollarında kaçış yapamamalı."""

    def test_parent_traversal_removed(self):
        assert "/" not in safe_filename("../escaped")
        assert ".." not in safe_filename("../escaped")

    def test_absolute_path_becomes_single_segment(self):
        result = safe_filename("/etc/passwd")
        assert "/" not in result

    def test_windows_separators_removed(self):
        result = safe_filename(r"..\..\windows\system32")
        assert "\\" not in result and ".." not in result

    def test_turkish_characters_preserved_as_ascii(self):
        assert safe_filename("Bakara Sûresi Çalışması")

    def test_reserved_device_name_prefixed(self):
        assert safe_filename("CON") != "CON"
        assert safe_filename("con.txt") != "con.txt"

    def test_empty_name_uses_fallback(self):
        assert safe_filename("") == "proje"
        assert safe_filename("...") == "proje"
        assert safe_filename(None) == "proje"

    def test_length_is_capped(self):
        assert len(safe_filename("a" * 500)) <= 80


class TestPathConfinement:
    def test_is_within_true_for_child(self, temp_dir):
        assert is_within(temp_dir, temp_dir / "alt" / "dosya.txt")

    def test_is_within_false_for_sibling(self, temp_dir):
        assert not is_within(temp_dir / "a", temp_dir / "b")

    def test_resolve_within_rejects_absolute(self, temp_dir):
        assert resolve_within(temp_dir, "/etc/passwd") is None

    def test_resolve_within_rejects_traversal(self, temp_dir):
        assert resolve_within(temp_dir, "../../etc/passwd") is None

    def test_resolve_within_accepts_child(self, temp_dir):
        result = resolve_within(temp_dir, "kapak.png")
        assert result == temp_dir / "kapak.png"

    def test_safe_output_path_stays_in_dir(self, temp_dir):
        out = safe_output_path(temp_dir, "../../kacis", ".epub")
        assert is_within(temp_dir, out)
        assert out.suffix == ".epub"


class TestProjectCreateConfinement:
    """Bulgu 6: proje oluşturma hedef dizinin dışına yazmamalı."""

    def test_traversal_name_stays_in_base(self, temp_dir):
        project = Project()
        tdp = project.create(
            name="../escaped", description="", project_dir=temp_dir
        )
        assert is_within(temp_dir, tdp)
        assert not (temp_dir.parent / "escaped").exists()

    def test_display_name_preserved_in_tdp(self, temp_dir):
        project = Project()
        project.create(
            name="Bakara / Çalışma", description="", project_dir=temp_dir
        )
        assert project.data["name"] == "Bakara / Çalışma"


class TestTdpValidation:
    """Bulgu 2 ve 8: paylaşılan TDP verisi doğrulanmalı."""

    def _write(self, path, data):
        path.write_text(json.dumps(data), encoding="utf-8")
        return path

    def test_non_dict_rejected(self, temp_dir):
        path = self._write(temp_dir / "a.tdp", ["liste"])
        with pytest.raises(RuntimeError):
            Project().open(path)

    def test_unknown_fields_dropped(self):
        clean = validate_tdp({"name": "X", "zararli_alan": "deger"})
        assert "zararli_alan" not in clean

    def test_wrong_types_fall_back(self):
        clean = validate_tdp({"name": 42, "description": ["liste"]})
        assert clean["name"] == ""
        assert clean["description"] == ""

    def test_long_text_truncated(self):
        clean = validate_tdp({"name": "a" * 5000})
        assert len(clean["name"]) <= 500

    def test_invalid_surah_numbers_dropped(self):
        clean = validate_tdp({"ayahs": [
            {"surah": 2, "ayah": 255},
            {"surah": 999, "ayah": 1},
            {"surah": 0, "ayah": 1},
            {"surah": 2, "ayah": -5},
            {"surah": "2", "ayah": 1},
            "bozuk",
        ]})
        assert clean["ayahs"] == [{"surah": 2, "ayah": 255}]

    def test_duplicate_ayahs_removed(self):
        clean = validate_tdp({"ayahs": [
            {"surah": 1, "ayah": 1}, {"surah": 1, "ayah": 1}
        ]})
        assert len(clean["ayahs"]) == 1

    def test_grouping_mode_restricted(self):
        assert validate_tdp(
            {"grouping_mode": "zararli"}
        )["grouping_mode"] == "tafsir_based"

    def test_cover_type_restricted(self):
        clean = validate_tdp({"cover_settings": {"type": "zararli"}})
        assert clean["cover_settings"]["type"] == "auto"

    def test_oversized_file_rejected(self, temp_dir):
        path = temp_dir / "buyuk.tdp"
        payload = {"name": "x", "description": "y" * (MAX_TDP_BYTES + 1000)}
        path.write_text(json.dumps(payload), encoding="utf-8")
        with pytest.raises(RuntimeError):
            Project().open(path)

    def test_tafsir_order_matches_tafsirs(self):
        clean = validate_tdp({
            "tafsirs": ["001", "002"],
            "tafsir_order": ["002", "bilinmeyen"],
        })
        assert clean["tafsir_order"] == ["002", "001"]


class TestCoverConfinement:
    """Bulgu 5: kapak proje dizini dışındaki dosyayı gösterememeli."""

    def _project_with_cover(self, temp_dir, custom_path):
        project = Project()
        project.create(name="proje", description="", project_dir=temp_dir)
        project.data["cover_settings"] = {
            "type": "custom", "custom_path": custom_path
        }
        return project

    def test_absolute_outside_path_rejected(self, temp_dir):
        outside = temp_dir / "gizli.png"
        outside.write_bytes(b"\x89PNG\r\n\x1a\n")
        project = self._project_with_cover(temp_dir, str(outside))
        assert project.cover_path() is None

    def test_traversal_path_rejected(self, temp_dir):
        outside = temp_dir / "gizli.png"
        outside.write_bytes(b"\x89PNG\r\n\x1a\n")
        project = self._project_with_cover(temp_dir, "../gizli.png")
        assert project.cover_path() is None

    def test_in_project_cover_accepted(self, temp_dir):
        project = self._project_with_cover(temp_dir, "custom_cover.png")
        write_png(project.project_dir / "custom_cover.png")
        assert project.cover_path() is not None

    def test_cover_type_none_returns_nothing(self, temp_dir):
        project = Project()
        project.create(name="p2", description="", project_dir=temp_dir)
        project.data["cover_settings"] = {"type": "none", "custom_path": None}
        assert project.cover_path() is None

    def test_non_image_rejected(self, temp_dir):
        project = Project()
        project.create(name="p3", description="", project_dir=temp_dir)
        fake = temp_dir / "sahte.png"
        fake.write_text("bu bir resim degil", encoding="utf-8")
        with pytest.raises(RuntimeError):
            project.set_custom_cover(fake)


class TestHtmlSanitizer:
    """Bulgu 3: etkin içerik okuyucuya ve çıktılara taşınmamalı."""

    def test_script_removed(self):
        out = sanitize_html_for_display(
            "<p>metin</p><script>alert(1)</script>"
        )
        assert "script" not in out.lower()
        assert "metin" in out

    def test_event_handler_removed(self):
        out = sanitize_html_for_display('<p onclick="bad()">metin</p>')
        assert "onclick" not in out.lower()

    def test_onerror_on_image_removed(self):
        out = sanitize_html_for_display('<img src="x" onerror="bad()">')
        assert "onerror" not in out.lower()

    def test_iframe_removed(self):
        out = sanitize_html_for_display('<iframe src="http://x/"></iframe>')
        assert "iframe" not in out.lower()

    def test_javascript_url_removed(self):
        out = sanitize_html_for_display('<a href="javascript:bad()">bag</a>')
        assert "javascript:" not in out.lower()
        assert "bag" in out

    def test_remote_image_removed_by_default(self):
        out = sanitize_html_for_display('<img src="http://uzak/x.png">')
        assert "uzak" not in out

    def test_inline_data_image_kept(self):
        out = sanitize_html_for_display(
            '<img src="data:image/png;base64,iVBORw0KGgo=">'
        )
        assert "data:image/png" in out

    def test_style_url_removed(self):
        out = sanitize_html_for_display(
            '<div style="background:url(http://uzak/x.png)">m</div>'
        )
        assert "uzak" not in out

    def test_plain_content_preserved(self):
        out = sanitize_html_for_display(
            "<p>Bakara <b>suresi</b> tefsiri</p>"
        )
        assert "Bakara" in out and "<b>" in out

    def test_empty_input(self):
        assert sanitize_html_for_display("") == ""

    def test_style_block_removed(self):
        out = sanitize_html_for_display(
            '<style>@import url("http://uzak/x.css");</style><p>m</p>'
        )
        assert "uzak" not in out
        assert "@import" not in out
        assert "m" in out

    def test_srcset_removed_from_inline_image(self):
        out = sanitize_html_for_display(
            '<img src="data:image/png;base64,iVBORw0KGgo=" '
            'srcset="http://uzak/x.png 2x">'
        )
        assert "uzak" not in out
        assert "srcset" not in out.lower()
        assert "data:image/png" in out

    def test_remote_link_address_removed_text_kept(self):
        out = sanitize_html_for_display('<a href="http://uzak/x">bag</a>')
        assert "uzak" not in out
        assert "bag" in out

    def test_fragment_link_kept(self):
        out = sanitize_html_for_display('<a href="#bolum-1">bolum</a>')
        assert "#bolum-1" in out


class TestNetGuard:
    """Bulgu 4: yerel ağa istek atılmamalı."""

    ALLOWED = ("example.com",)

    def test_loopback_ip_blocked(self):
        with pytest.raises(BlockedRequestError):
            check_url("http://127.0.0.1:8080/x", None)

    def test_private_ip_blocked(self):
        with pytest.raises(BlockedRequestError):
            check_url("http://192.168.1.5/x", None)

    def test_link_local_metadata_blocked(self):
        with pytest.raises(BlockedRequestError):
            check_url("http://169.254.169.254/latest/meta-data/", None)

    def test_ipv6_loopback_blocked(self):
        with pytest.raises(BlockedRequestError):
            check_url("http://[::1]/x", None)

    def test_file_scheme_blocked(self):
        with pytest.raises(BlockedRequestError):
            check_url("file:///etc/passwd", None)

    def test_unexpected_port_blocked(self):
        with pytest.raises(BlockedRequestError):
            check_url("http://example.com:9000/x", self.ALLOWED)

    def test_foreign_domain_blocked(self):
        with pytest.raises(BlockedRequestError):
            check_url("http://kotu.example.net/x", self.ALLOWED)

    def test_host_matches_subdomain(self):
        assert host_matches("www.example.com", "example.com")
        assert not host_matches("example.com.kotu.net", "example.com")

    def test_allowed_hosts_from_pattern(self):
        hosts = allowed_hosts_from_pattern(
            "http://www.tefsirsitesi.com/Veri/{sure_no}.htm"
        )
        assert hosts == ("www.tefsirsitesi.com",)

    def test_pattern_without_host(self):
        assert allowed_hosts_from_pattern("") == ()


class TestPdfOfflineFetcher:
    """Bulgu 3: PDF motoru uzak veya yerel kaynak cozmemeli."""

    def test_remote_url_blocked(self):
        from src.exporters.pdf_exporter import _offline_url_fetcher

        with pytest.raises(ValueError):
            _offline_url_fetcher("http://uzak.example.com/x.png")

    def test_file_url_blocked(self):
        from src.exporters.pdf_exporter import _offline_url_fetcher

        with pytest.raises(ValueError):
            _offline_url_fetcher("file:///etc/passwd")

    def test_data_uri_allowed(self):
        weasyprint_gerekli()
        from src.exporters.pdf_exporter import _offline_url_fetcher

        result = _offline_url_fetcher(
            "data:image/png;base64,iVBORw0KGgo="
        )
        assert result is not None


class TestPdfFontGuard:
    """Yazi tipi olmayan sistemde PDF cokme yerine hata vermeli."""

    def test_missing_fonts_raise_runtime_error(self, temp_dir, monkeypatch):
        weasyprint_gerekli()
        from src.exporters import pdf_exporter

        monkeypatch.setattr(
            pdf_exporter, "_system_has_fonts", lambda: False
        )

        project = Project()
        project.create(name="pdf-test", description="", project_dir=temp_dir)

        exporter = pdf_exporter.PdfExporter()
        with pytest.raises(RuntimeError, match="yazı tipi"):
            exporter.export(
                project, temp_dir / "cikti.pdf", content_list=[]
            )


def test_weasyprint_gerekli_oserror_atlar(monkeypatch):
    """Pango yoksa (OSError) yardımcı testi atlamalı, kırmamalı."""
    import builtins

    gercek = builtins.__import__

    def sahte(ad, *a, **k):
        if ad == "weasyprint":
            raise OSError("cannot load library 'libgobject-2.0-0'")
        return gercek(ad, *a, **k)

    monkeypatch.delenv("TEFSIR_PDF_TESTLERI_ZORUNLU", raising=False)
    monkeypatch.setattr(builtins, "__import__", sahte)
    with pytest.raises(pytest.skip.Exception, match="libgobject"):
        weasyprint_gerekli()
