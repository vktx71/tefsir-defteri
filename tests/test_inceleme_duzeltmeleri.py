"""Üç bağımsız inceleme raporunda doğrulanan hataların regresyon testleri."""

import importlib
import json
import os
import sys
from pathlib import Path

import pytest

from src.core import net_guard, updater
from src.core.net_guard import BlockedRequestError
from src.core.project import Project
from src.utils.html_processor import (
    clean_ayah_markers, fix_encoding_for_language,
    sanitize_html_for_display, sanitize_html_for_epub,
)
from src.utils.path_utils import is_web_url, safe_filename

KOK = Path(__file__).resolve().parents[1]


# --- HTML işleme --------------------------------------------------------

class TestAyetIsaretiTemizligi:

    def test_yalniz_numara_paragrafi_silinir(self):
        out = clean_ayah_markers("<p>Tefsir metni</p><p>\uFD3F٢\uFD3E</p>")
        assert "Tefsir metni" in out
        assert "\uFD3F" not in out

    def test_ayet_alintili_paragraf_korunur(self):
        html = ("<p>Allah buyurur: \uFD3Fذلك الكتاب لا ريب فيه\uFD3E "
                "Bu ayette...</p>")
        out = clean_ayah_markers(html)
        assert "Bu ayette" in out
        assert "ذلك الكتاب" in out


class TestKodlamaDuzeltmesiDileGore:

    def test_ingilizce_metin_bozulmaz(self):
        text = "Sahih (Bukhari)\u200e and Muslim\u200e narrated\u200f."
        assert fix_encoding_for_language(text, "en") == text

    def test_arapca_metin_bozulmaz(self):
        text = "\u0627bc"
        assert fix_encoding_for_language(text, "ar") == text

    def test_turkce_metin_duzeltilir(self):
        assert fix_encoding_for_language("Muslim\u200e", "tr") == "Muslimı"

    def test_dil_bilinmiyorsa_eski_davranis(self):
        assert fix_encoding_for_language("Muslim\u200e", "") == "Muslimı"


class TestGoruntulemeTemizleyicisi:

    def test_svg_math_template_silinir(self):
        out = sanitize_html_for_display(
            '<p>a</p><svg><animate attributeName="href" '
            'values="javascript:alert(1)"/></svg><math><mi>x</mi></math>'
            '<template><img src="https://x/y.png"></template>'
        )
        low = out.lower()
        assert "<svg" not in low and "<math" not in low
        assert "<template" not in low and "animate" not in low

    def test_svg_data_uri_kabul_edilmez(self):
        out = sanitize_html_for_display(
            '<img src="data:image/svg+xml;base64,PHN2Zy8+">'
        )
        assert "svg+xml" not in out

    def test_png_data_uri_korunur(self):
        out = sanitize_html_for_display('<img src="data:image/png;base64,AA==">')
        assert "data:image/png" in out

    @pytest.mark.parametrize("style", [
        'background: image-set("https://x/y.png" 1x)',
        'background: \\75rl(https://x/y.png)',
    ])
    def test_css_atlatmalari(self, style):
        out = sanitize_html_for_display(f'<p style=\'{style}\'>a</p>')
        assert "style" not in out


class TestEpubTemizleyicisi:

    def test_meta_link_base_silinir(self):
        out = sanitize_html_for_epub(
            '<meta http-equiv="refresh" content="0;url=https://x">'
            '<link rel="stylesheet" href="https://x/a.css">'
            '<base href="https://x/"><p>metin</p>'
        )
        low = out.lower()
        assert "<meta" not in low and "<link" not in low
        assert "<base" not in low and "metin" in out

    def test_kalan_css_url_dusurulur(self):
        out = sanitize_html_for_epub(
            '<p style="color: red; background: #fff url(https://x/a.png)">a</p>'
            '<div style="list-style-image: url(https://x/b.png)">b</div>'
        )
        assert "url(" not in out

    def test_url_ozellikleri_silinir(self):
        out = sanitize_html_for_epub(
            '<div xlink:href="https://x" ping="https://x" data="https://x">a</div>'
        )
        assert "https://x" not in out

    def test_zararsiz_stil_korunur(self):
        out = sanitize_html_for_epub('<p style="color: red">a</p>')
        assert 'style="color: red"' in out


# --- Proje --------------------------------------------------------------

def _proje(tmp_path, **kw):
    p = Project()
    p.create("Deneme", "", tmp_path / "p", **kw)
    return p


class TestProje:

    def test_tum_sure_yoksaymasindan_ayet_geri_alinir(self, tmp_path):
        p = _proje(tmp_path)
        p.set_ignore("001-001", 1, whole_surah=True)
        p.remove_ignore("001-001", 1, ayahs=[2])
        assert p.is_ignored("001-001", 1, 1)
        assert not p.is_ignored("001-001", 1, 2)
        assert p.data["ignores"]["001-001"]["1"] == [1, 3, 4, 5, 6, 7]

    def test_gecersiz_ayet_eklenmez(self, tmp_path):
        p = _proje(tmp_path)
        p.add_ayahs([{"surah": 1, "ayah": 0}, {"surah": 1, "ayah": 8},
                     {"surah": 1, "ayah": 7}])
        assert [(a["surah"], a["ayah"]) for a in p.data["ayahs"]] == [(1, 7)]

    def test_sema_disi_ana_dosyada_yedek_acilir(self, tmp_path):
        p = _proje(tmp_path)
        tdp = p.path
        p.data["description"] = "ilk"
        p.modified = True
        p.save()  # .bak yazılır
        tdp.write_text("[]", encoding="utf-8")
        q = Project()
        q.open(tdp)
        assert q.name == "Deneme"


class TestCaprazAtif:

    def _detector(self):
        from src.core.crossref_detector import CrossRefDetector
        return CrossRefDetector(None, {}, {})

    @pytest.mark.parametrize("kw", ["   ", ":", "."])
    def test_bos_anahtar_kelime_eslesmez(self, kw):
        assert self._detector()._find_refs("bkz: 12 ve 15", kw) == []


# --- Ağ ve güncelleme ---------------------------------------------------

def test_gecersiz_port_engellenir():
    with pytest.raises(BlockedRequestError):
        net_guard.check_url("https://github.com:99999/x", ("github.com",))


class _Yanit:
    def __init__(self, status=200, data=None, text=""):
        self.status_code = status
        self._data = data
        self.text = text

    def json(self):
        if self._data is None:
            raise ValueError("json yok")
        return self._data


class TestGuncelleyici:

    def test_hata_yaniti_guncel_sayilmaz(self, monkeypatch):
        monkeypatch.setattr(
            updater, "safe_get",
            lambda *a, **k: (_Yanit(403, {"message": "rate limit"}), ""),
        )
        with pytest.raises(RuntimeError):
            updater.fetch_latest_release(session=_Oturum())

    def test_html_hata_govdesi(self, monkeypatch):
        monkeypatch.setattr(
            updater, "safe_get", lambda *a, **k: (_Yanit(200, None), "")
        )
        with pytest.raises(RuntimeError):
            updater.fetch_latest_release(session=_Oturum())

    def test_bos_ozet_dosyasi(self, tmp_path, monkeypatch):
        monkeypatch.setattr(
            updater, "safe_get", lambda *a, **k: (_Yanit(text="  "), "")
        )
        info = updater.UpdateInfo(
            "9.9.9", "https://github.com/x", "https://github.com/x.sha256", ""
        )
        with pytest.raises(RuntimeError):
            updater.download_installer(info, dest_dir=tmp_path,
                                       session=_Oturum())

    def test_http_guncelleme_adresi_reddedilir(self, tmp_path):
        info = updater.UpdateInfo(
            "9.9.9", "https://github.com/x", "http://github.com/x.sha256", ""
        )
        with pytest.raises(BlockedRequestError):
            updater.download_installer(info, dest_dir=tmp_path,
                                       session=_Oturum())

    def test_yarim_dosya_temizlenir(self, tmp_path, monkeypatch):
        monkeypatch.setattr(
            updater, "safe_get",
            lambda *a, **k: (_Yanit(text="0" * 64), ""),
        )

        def kesik(session, url, dest, progress=None, cancel_check=None):
            dest.write_bytes(b"yarim")
            raise InterruptedError("iptal")

        monkeypatch.setattr(updater, "_stream_to_file", kesik)
        info = updater.UpdateInfo(
            "9.9.9", "https://github.com/x", "https://github.com/x.sha256", ""
        )
        with pytest.raises(InterruptedError):
            updater.download_installer(info, dest_dir=tmp_path,
                                       session=_Oturum())
        assert not list((tmp_path / "tefsir-defteri-guncelleme").iterdir())

    def test_ozet_kurulum_adiyla_eslesmeli(self):
        data = {
            "tag_name": "v9.9.9",
            "assets": [
                {"name": "TefsirDefteri-9.9.8-Kurulum.exe",
                 "browser_download_url": "https://github.com/a.exe"},
                {"name": "TefsirDefteri-9.9.9-Kurulum.exe",
                 "browser_download_url": "https://github.com/b.exe"},
                {"name": "TefsirDefteri-9.9.8-Kurulum.exe.sha256",
                 "browser_download_url": "https://github.com/a.sha256"},
            ],
        }
        info = updater.parse_release(data, current="0.1.0")
        assert info.installer_url == "https://github.com/b.exe"
        assert info.checksum_url is None


class _Oturum:
    headers = {}


# --- Yollar ve Windows ---------------------------------------------------

def test_bosluklu_ayrilmis_aygit_adi():
    assert safe_filename("CON .txt").startswith("_")


@pytest.mark.parametrize("url,beklenen", [
    ("https://example.com/a", True),
    ("http://example.com", True),
    ("file:///C:/Windows/system32/calc.exe", False),
    ("C:\\Windows\\calc.exe", False),
    ("ms-settings:", False),
    ("javascript:alert(1)", False),
])
def test_web_adresi_denetimi(url, beklenen):
    assert is_web_url(url) is beklenen


def test_ayah_splitter_paket_kaynak_yolu(tmp_path, monkeypatch):
    import src.utils.ayah_splitter as modul
    monkeypatch.setattr(sys, "_MEIPASS", str(tmp_path), raising=False)
    try:
        importlib.reload(modul)
        assert modul._CONFIG_PATH == tmp_path / "config" / "kaynaklar.json"
    finally:
        monkeypatch.delattr(sys, "_MEIPASS", raising=False)
        importlib.reload(modul)


def test_kapak_fontu_gomulu_amiri(monkeypatch):
    from src.utils import cover_generator
    monkeypatch.setattr(cover_generator, "FONT_DIRS", [])
    yol = cover_generator.find_font()
    assert yol and Path(yol).name == "Amiri-Regular.ttf"


def test_karsilama_kapagi_proje_disina_cikmaz(tmp_path):
    pytest.importorskip("PyQt6.QtWidgets", exc_type=ImportError)
    from src.gui.welcome_widget import _safe_project_file
    proje = tmp_path / "proje"
    proje.mkdir()
    (tmp_path / "gizli.png").write_bytes(b"x")
    (proje / "kapak.png").write_bytes(b"x")
    assert _safe_project_file(proje, "../gizli.png") is None
    assert _safe_project_file(proje, "\\\\sunucu\\pay\\gizli.png") is None
    assert _safe_project_file(proje, "kapak.png") == (proje / "kapak.png").resolve()


def test_install_sh_hayir_onay_sayilmaz():
    metin = (KOK / "install.sh").read_text(encoding="utf-8")
    assert "|h|H|" not in metin


def test_paket_ortami_kullanici_degiskenini_ezer(tmp_path, monkeypatch):
    import src.main as main
    fonts = tmp_path / "gtk" / "etc" / "fonts"
    fonts.mkdir(parents=True)
    (fonts / "fonts.conf").write_text("<fontconfig/>")
    (tmp_path / "gtk" / "bin").mkdir()
    monkeypatch.setattr(sys, "_MEIPASS", str(tmp_path), raising=False)
    monkeypatch.setenv("WEASYPRINT_DLL_DIRECTORIES", "C:\\GTK\\bin")
    monkeypatch.setenv("FONTCONFIG_FILE", "C:\\GIMP\\fonts.conf")
    cagrilar = []
    monkeypatch.setattr(main, "_set_native_env",
                        lambda a, d: cagrilar.append((a, d)) or [])
    if hasattr(os, "add_dll_directory"):
        monkeypatch.setattr(os, "add_dll_directory", lambda p: None)
    main._prepare_frozen_environment()
    assert os.environ["WEASYPRINT_DLL_DIRECTORIES"] == str(tmp_path / "gtk" / "bin")
    assert ("FONTCONFIG_FILE", str(fonts / "fonts.conf")) in cagrilar


# --- İndirici -----------------------------------------------------------

def test_iframe_alinamazsa_sarmalayici_onbellege_girmez(monkeypatch):
    from src.core import downloader as dl_mod
    dm = dl_mod.DownloadManager(None, {})

    def hata(*a, **k):
        raise dl_mod.requests.ConnectionError("yok")

    monkeypatch.setattr(dl_mod, "safe_get", hata)
    html = '<html><body><iframe src="/ic.asp"></iframe></body></html>'
    cfg = {"id": "001", "url_pattern": "http://www.tefsirsitesi.com/x"}
    assert dm._extract_iframe_content(html, cfg) is None
    # iframe yoksa sayfa olduğu gibi döner (eski davranış)
    assert dm._extract_iframe_content("<p>a</p>", cfg) == "<p>a</p>"


def test_onbellekten_gelen_ogede_bekleme_yok(monkeypatch):
    from src.core.downloader import DownloadManager

    class Onbellek:
        pass

    dm = DownloadManager(Onbellek(), {"004": {"request_delay": [50, 50]}})
    dm.download_ayah = lambda *a, **k: "<p>x</p>"
    beklemeler = []
    monkeypatch.setattr(
        dm, "_interruptible_sleep",
        lambda d, c=None: beklemeler.append(d) or True,
    )
    items = [{"source_id": "004", "tefsir_id": "1", "surah": 2,
              "ayah": a} for a in (1, 2, 3, 4)]
    calls = {"n": 0}

    def sayan(self, s, su, t, a):
        calls["n"] += 1
        # İlk 4 çağrı ön tarama; sonrası işçi denetimi
        return calls["n"] > 4 and a > 1

    monkeypatch.setattr(Onbellek, "is_cached", sayan, raising=False)
    dm.download_with_progress(items)
    # Yalnız ilk (gerçekten indirilen) öğeden sonra beklenir
    assert beklemeler == [50]


# --- PDF ----------------------------------------------------------------

def _pdf_html(tmp_path, monkeypatch, **options):
    import types
    from src.exporters import pdf_exporter

    yakalanan = {}

    class SahteHTML:
        def __init__(self, string, url_fetcher=None):
            yakalanan["html"] = string

        def write_pdf(self, path):
            Path(path).write_bytes(b"%PDF")

    monkeypatch.setitem(sys.modules, "weasyprint",
                        types.SimpleNamespace(HTML=SahteHTML))
    monkeypatch.setattr(pdf_exporter, "_system_has_fonts", lambda: True)
    monkeypatch.setattr(pdf_exporter, "_make_offline_fetcher", lambda: None)
    p = _proje(tmp_path)
    icerik = [{"surah": 1, "surah_name": "Fatiha", "ayah": 1,
               "tafsir_name": "T", "language": "en",
               "content": "<p>Muslim‎ narrated</p>"}]
    pdf_exporter.PdfExporter().export(
        p, tmp_path / "c.pdf", content_list=icerik, **options
    )
    return yakalanan["html"], p


def test_pdf_kapaksiz_icindekiler_baslik_sayfasindan_sonra(tmp_path,
                                                             monkeypatch):
    html, _ = _pdf_html(tmp_path, monkeypatch,
                        include_cover=False, include_toc=True)
    assert html.index('class="cover-page"') < html.index('class="toc')


def test_pdf_ingilizce_metin_bozulmaz_ve_font_boyutu_sayi(tmp_path,
                                                          monkeypatch):
    from src.exporters import pdf_exporter
    gercek = Project.get_export_settings

    def zehirli(self, fmt):
        ayar = dict(gercek(self, fmt))
        ayar["font_size"] = "12pt;}</style><script>x</script>"
        return ayar

    monkeypatch.setattr(Project, "get_export_settings", zehirli)
    html, _ = _pdf_html(tmp_path, monkeypatch)
    assert "Muslimı" not in html
    assert "<script>x" not in html
    assert "font-size: 12pt;" in html
    assert pdf_exporter  # modül yüklendi
