"""Yayin oncesi inceleme (Astra ve Fable raporlari) duzeltme testleri.

Bulgu numaralari ai-box/yayin-oncesi-rapor-birlesik.md dosyasindaki
siraya gore verilmistir.
"""

import os
from pathlib import Path

import pytest

os.environ.setdefault("QT_QPA_PLATFORM", "offscreen")

# Ana pencere modulu WebEngine'e baglidir; WebEngine QApplication'dan
# once yuklenmelidir
try:
    import PyQt6.QtWebEngineWidgets  # noqa: F401,E402
except ImportError:
    pass

from src.core.cache import CacheManager, NOT_FOUND_MARKER  # noqa: E402


@pytest.fixture(scope="module")
def qt_app():
    pytest.importorskip("PyQt6.QtWidgets", exc_type=ImportError)
    from PyQt6.QtWidgets import QApplication
    app = QApplication.instance() or QApplication(["tefsir-defteri-test"])
    yield app


# ---------------------------------------------------------------------------
# Onbellek silme yabanci dosyalari korur
# ---------------------------------------------------------------------------

class TestOnbellekSilme:
    def _cached(self, cm, ayah=1):
        cm.save_to_cache("001", 1, "001-001", ayah, "<p>metin</p>")
        return cm.get_cache_path("001", 1, "001-001", ayah)

    def test_clear_cache_yabanci_dosyayi_korur(self, tmp_path):
        cm = CacheManager(tmp_path)
        cached = self._cached(cm)
        foreign = tmp_path / "sources" / "taslak.txt"
        foreign.write_text("kisisel", encoding="utf-8")
        foreign_dir = tmp_path / "sources" / "notlarim"
        foreign_dir.mkdir()
        (foreign_dir / "a.html").write_text("kisisel", encoding="utf-8")

        cm.clear_cache()

        assert not cached.exists()
        assert foreign.read_text(encoding="utf-8") == "kisisel"
        # tefsirs/ altinda olmayan html dosyasi da korunur
        assert (foreign_dir / "a.html").exists()
        assert (tmp_path / "sources").is_dir()

    def test_clear_cache_sembolik_baglanti_izlenmez(self, tmp_path):
        outside = tmp_path / "disari"
        outside.mkdir()
        (outside / "x.html").write_text("dokunma", encoding="utf-8")
        cache_root = tmp_path / "onbellek"
        cm = CacheManager(cache_root)
        link_parent = cache_root / "sources" / "001"
        link_parent.mkdir(parents=True)
        (link_parent / "tefsirs").symlink_to(outside, target_is_directory=True)

        cm.clear_cache()

        assert (outside / "x.html").exists()

    def test_clear_source_cache_yabanci_dosyayi_korur(self, tmp_path):
        cm = CacheManager(tmp_path)
        cached = self._cached(cm)
        foreign = tmp_path / "sources" / "001" / "benim.txt"
        foreign.write_text("kisisel", encoding="utf-8")

        cm.clear_source_cache("001")

        assert not cached.exists()
        assert foreign.exists()

    def test_ayarlar_kaydedilmemis_yolu_silmez(self, qt_app, tmp_path,
                                              monkeypatch):
        from src.gui import msgbox
        from src.gui.settings_dialog import SettingsDialog

        saved = tmp_path / "kayitli"
        typed = tmp_path / "yazilan"
        (typed / "sources").mkdir(parents=True)
        victim = typed / "sources" / "taslak.html"
        victim.write_text("kisisel", encoding="utf-8")
        typed_tefsir = typed / "sources" / "001" / "tefsirs" / "001"
        typed_tefsir.mkdir(parents=True)
        (typed_tefsir / "001.html").write_text("x", encoding="utf-8")

        cm = CacheManager(saved)
        cm.save_to_cache("001", 1, "001-001", 1, "<p>metin</p>")

        from src.utils.file_utils import save_settings
        save_settings({"cache_dir": str(saved)})

        asked = []
        monkeypatch.setattr(
            msgbox, "question", lambda p, t, m: asked.append(m) or True
        )
        dlg = SettingsDialog()
        dlg.cache_edit.setText(str(typed))
        dlg._delete_cache()

        assert str(saved / "sources") in asked[0]
        assert not cm.is_cached("001", 1, "001-001", 1)
        assert victim.exists()
        assert (typed_tefsir / "001.html").exists()
        dlg.deleteLater()


# ---------------------------------------------------------------------------
# Bos ya da yarim onbellek dosyasi "indirildi" sayilmaz
# ---------------------------------------------------------------------------

class TestBosOnbellek:
    def test_bos_dosya_onbellekte_sayilmaz(self, tmp_path):
        cm = CacheManager(tmp_path)
        path = cm.get_cache_path("001", 1, "001-001", 1)
        path.parent.mkdir(parents=True)
        path.write_bytes(b"")
        assert not cm.is_cached("001", 1, "001-001", 1)
        assert cm.get_cached_content("001", 1, "001-001", 1) is None

    def test_yalniz_bosluk_iceren_dosya_sayilmaz(self, tmp_path):
        cm = CacheManager(tmp_path)
        path = cm.get_cache_path("001", 1, "001-001", 1).with_suffix(".htm")
        path.parent.mkdir(parents=True)
        path.write_text("  \n", encoding="utf-8")
        assert not cm.is_cached("001", 1, "001-001", 1)

    def test_isaretci_hala_onbellekte(self, tmp_path):
        cm = CacheManager(tmp_path)
        cm.save_not_found("001", 1, "001-001", 1)
        assert cm.is_cached("001", 1, "001-001", 1)
        assert cm.is_not_found("001", 1, "001-001", 1)

    def test_kayit_atomik_gecici_dosya_kalmaz(self, tmp_path, monkeypatch):
        cm = CacheManager(tmp_path)
        cm.save_to_cache("001", 1, "001-001", 1, "<p>eski</p>")
        path = cm.get_cache_path("001", 1, "001-001", 1)

        def boom(*a, **k):
            raise OSError("disk dolu")
        monkeypatch.setattr(os, "replace", boom)
        with pytest.raises(OSError):
            cm.save_to_cache("001", 1, "001-001", 1, "<p>yeni</p>")
        assert path.read_text(encoding="utf-8") == "<p>eski</p>"
        assert [p.name for p in path.parent.iterdir()] == [path.name]


# ---------------------------------------------------------------------------
# Tefsir sirasini degistirmek secimi dusurmez
# ---------------------------------------------------------------------------

def _tefsirs_cfg():
    return {
        f"001-00{i}": {"name": f"Tefsir {i}", "source_id": "001",
                       "language": "tr"}
        for i in range(1, 5)
    }


_SOURCES_CFG = {"001": {"name": "Kaynak", "enabled": True}}


def _row_of(lw, tid):
    from PyQt6.QtCore import Qt
    for i in range(lw.count()):
        if lw.item(i).data(Qt.ItemDataRole.UserRole) == tid:
            return i
    raise AssertionError(tid)


class TestTefsirSiralama:
    def test_yonetici_yukari_tasima_tefsiri_cikarmaz(self, qt_app):
        from src.gui.tafsir_manager_dialog import TafsirManagerDialog
        current = ["001-001", "001-002", "001-003"]
        dlg = TafsirManagerDialog(_tefsirs_cfg(), current, list(current),
                                  _SOURCES_CFG)
        lw = dlg.tafsir_list
        lw.setCurrentRow(_row_of(lw, "001-002"))
        dlg._move_up()
        dlg._move_up()  # baslik atlanir, en ustte durur

        assert dlg.get_removed() == []
        assert dlg.get_added() == []
        assert sorted(dlg.get_selected()) == current
        assert _row_of(lw, "001-002") < _row_of(lw, "001-001")
        dlg.deleteLater()

    def test_asagi_tasima_secilmemisi_secmez(self, qt_app):
        from src.gui.tafsir_manager_dialog import TafsirManagerDialog
        dlg = TafsirManagerDialog(_tefsirs_cfg(), ["001-001"], None,
                                  _SOURCES_CFG)
        lw = dlg.tafsir_list
        lw.setCurrentRow(_row_of(lw, "001-001"))
        dlg._move_down()
        assert dlg.get_selected() == ["001-001"]
        lw.setCurrentRow(_row_of(lw, "001-004"))
        dlg._move_down()  # son satir, yerinde kalir
        assert dlg.get_selected() == ["001-001"]
        dlg.deleteLater()

    def test_sihirbaz_sirasi_secimi_korur(self, qt_app):
        from src.gui.widgets.tafsir_pin_list import TafsirPinListWidget
        w = TafsirPinListWidget(_tefsirs_cfg(), _SOURCES_CFG,
                                current_selected={"001-001", "001-003"})
        lw = w.list_widget
        lw.setCurrentRow(_row_of(lw, "001-003"))
        assert w.move_current(-1)
        assert w.move_current(-1)
        assert w.get_selected_ordered() == ["001-003", "001-001"]
        w.deleteLater()


# ---------------------------------------------------------------------------
# Ikinci pencere birincinin kaydini geri almaz
# ---------------------------------------------------------------------------

def _proje(tmp_path):
    from src.core.project import Project
    p = Project()
    p.create("Cakisma", "", tmp_path, ayahs=[{"surah": 1, "ayah": 1}],
             tafsirs=["001-001"])
    return p


class TestProjeCakismasi:
    def test_ikinci_nesne_ilkinin_kaydini_ezmez(self, tmp_path):
        from src.core.project import Project, ProjectConflictError
        a = _proje(tmp_path)
        b = Project()
        b.open(a.path)

        a.add_ayahs([{"surah": 1, "ayah": 2}])
        a.save()

        b.update_ui_state([{"tabs": []}])
        with pytest.raises(ProjectConflictError):
            b.save()

        c = Project()
        c.open(a.path)
        assert {"surah": 1, "ayah": 2} in [
            {"surah": x["surah"], "ayah": x["ayah"]}
            for x in c.data["ayahs"]
        ]

    def test_zorla_kayit_uzerine_yazar(self, tmp_path):
        from src.core.project import Project
        a = _proje(tmp_path)
        b = Project()
        b.open(a.path)
        a.data["description"] = "a"
        a.save()
        b.data["description"] = "b"
        b.save(force=True)
        c = Project()
        c.open(a.path)
        assert c.data["description"] == "b"

    def test_ardisik_kayitlar_cakisma_saymaz(self, tmp_path):
        a = _proje(tmp_path)
        for i in range(3):
            a.data["description"] = str(i)
            a.save()

    def test_adopt_ozeti_tasir(self, tmp_path):
        from src.core.project import Project, ProjectConflictError
        a = _proje(tmp_path)
        b = Project()
        b.open(a.path)
        target = Project()
        target.adopt(b)
        a.data["description"] = "degisti"
        a.save()
        with pytest.raises(ProjectConflictError):
            target.save()

    def test_kapanis_sorusu_hayirsa_dosyaya_dokunmaz(self, monkeypatch,
                                                     tmp_path):
        mw = pytest.importorskip("src.gui.main_window", exc_type=ImportError)
        from src.core.project import Project
        a = _proje(tmp_path)
        b = Project()
        b.open(a.path)
        a.data["description"] = "ilk pencere"
        a.save()
        b.data["description"] = "ikinci pencere"
        b.modified = True

        sorular = []
        monkeypatch.setattr(
            mw.msgbox, "question",
            lambda *a, **k: sorular.append(k.get("default_no")) or False
        )
        sahte = type("Pencere", (), {})()
        sahte._project = b
        assert mw.MainWindow._try_save_project(sahte, closing=True) is True
        assert mw.MainWindow._try_save_project(sahte, closing=False) is False
        assert sorular == [True, True]
        c = Project()
        c.open(a.path)
        assert c.data["description"] == "ilk pencere"

    def test_kaydetme_hatasi_yakalanir(self, monkeypatch):
        mw = pytest.importorskip("src.gui.main_window", exc_type=ImportError)
        uyarilar = []
        monkeypatch.setattr(mw.msgbox, "warning",
                            lambda *a, **k: uyarilar.append(a[2]))

        class Bozuk:
            path = "x"

            def save(self, force=False):
                raise RuntimeError("disk dolu")
        sahte = type("Pencere", (), {})()
        sahte._project = Bozuk()
        assert mw.MainWindow._try_save_project(sahte) is False
        assert uyarilar == ["disk dolu"]


# ---------------------------------------------------------------------------
# Arapca sarma kacislanmis etiketi gercek etikete cevirmez
# ---------------------------------------------------------------------------

class TestArapcaSarma:
    def test_kacislanmis_script_metin_kalir(self):
        from src.utils.html_processor import wrap_arabic_text
        html = "<p>بسم &lt;script&gt;alert(1)&lt;/script&gt; x&lt;y ise</p>"
        out = wrap_arabic_text(html)
        assert "<script" not in out
        assert "&lt;script&gt;" in out
        assert "x&lt;y ise" in out
        assert '<span dir="rtl" lang="ar">بسم</span>' in out or \
            '<span lang="ar" dir="rtl">بسم</span>' in out

    def test_img_onerror_uretmez(self):
        from src.utils.html_processor import wrap_arabic_text
        out = wrap_arabic_text(
            "<p>الله &lt;img src=x onerror=alert(1)&gt;</p>"
        )
        assert "<img" not in out

    def test_yorum_icindeki_arapca_sarilmaz(self):
        from src.utils.html_processor import wrap_arabic_text
        out = wrap_arabic_text("<p>a<!-- الله --></p>")
        assert "<!-- الله -->" in out

    def test_karisik_metin_sirasi_korunur(self):
        from bs4 import BeautifulSoup
        from src.utils.html_processor import wrap_arabic_text
        out = wrap_arabic_text("<p>önce الله sonra</p>")
        assert BeautifulSoup(out, "lxml").get_text() == "önce الله sonra"


# ---------------------------------------------------------------------------
# EPUB bolmede metin, baslik ve yon kaybolmaz
# ---------------------------------------------------------------------------

class TestBuyukHtmlBolme:
    def _text(self, html):
        from bs4 import BeautifulSoup
        return "".join(BeautifulSoup(html, "lxml").get_text().split())

    def test_baslik_ve_ciplak_metin_korunur(self):
        from src.utils.html_processor import split_large_html
        para = "<p>" + "a" * 900 + "</p>"
        html = ("<h2>Baslik</h2>ciplak metin<br/><span>yayilim</span>"
                + para * 10)
        parts = split_large_html(html, max_chars=2000, min_chars=10)
        assert len(parts) > 1
        joined = "".join(parts)
        assert "<h2>Baslik</h2>" in joined
        assert self._text(joined) == self._text(html)

    def test_rtl_kapsayici_her_parcada(self):
        from bs4 import BeautifulSoup
        from src.utils.html_processor import split_large_html
        para = "<p>" + "ب" * 900 + "</p>"
        html = '<div dir="rtl" lang="ar"><h3>عنوان</h3>' + para * 10 + "</div>"
        parts = split_large_html(html, max_chars=2000, min_chars=10)
        assert len(parts) > 1
        for part in parts:
            div = BeautifulSoup(part, "lxml").find("div")
            assert div is not None and div.get("dir") == "rtl"
            assert div.get("lang") == "ar"
        assert self._text("".join(parts)) == self._text(html)

    def test_kucuk_icerik_bolunmez(self):
        from src.utils.html_processor import split_large_html
        assert split_large_html("<p>kisa</p>") == ["<p>kisa</p>"]


# ---------------------------------------------------------------------------
# Klavye: Enter ayet acar, indirme gostergesine Tab ile ulasilir
# ---------------------------------------------------------------------------

class TestKlavye:
    def test_enter_yapraktaki_ayeti_acar(self, qt_app):
        from PyQt6.QtCore import Qt
        from PyQt6.QtTest import QTest
        from PyQt6.QtWidgets import QTreeWidgetItem
        from src.gui.tree_view import DraggableTreeWidget

        tree = DraggableTreeWidget()
        parent = QTreeWidgetItem(tree, ["Sure"])
        leaf = QTreeWidgetItem(parent, ["Ayet 1"])
        tree.expandAll()
        got = []
        tree.enter_pressed.connect(got.append)

        tree.setCurrentItem(parent)
        QTest.keyClick(tree, Qt.Key.Key_Return)
        assert got == []  # ust dugum acilir/kapanir, ayet acmaz

        tree.setCurrentItem(leaf)
        QTest.keyClick(tree, Qt.Key.Key_Return)
        QTest.keyClick(tree, Qt.Key.Key_Enter)
        assert got == [leaf, leaf]
        tree.deleteLater()

    def test_agac_paneli_enter_ile_sinyal_uretir(self, qt_app):
        from PyQt6.QtCore import Qt
        from PyQt6.QtTest import QTest
        from PyQt6.QtWidgets import QTreeWidgetItem
        from src.gui.tree_view import TreeViewPanel

        panel = TreeViewPanel()
        panel._grouping_mode = "tafsir_based"
        tree = panel._tree
        leaf = QTreeWidgetItem(tree, ["Ayet"])
        leaf.setData(0, Qt.ItemDataRole.UserRole, {
            "type": "ayah", "surah": 2, "ayah": 255, "tafsir_id": "001-001"
        })
        got = []
        panel.item_double_clicked.connect(lambda *a: got.append(a))
        tree.setCurrentItem(leaf)
        QTest.keyClick(tree, Qt.Key.Key_Return)
        assert got == [(2, 255, "001-001")]
        panel.deleteLater()

    def test_indirme_gostergesi_odaklanir_ve_enter_ile_acar(self, qt_app):
        from PyQt6.QtCore import Qt
        from PyQt6.QtTest import QTest
        from src.gui.download_status_widget import DownloadStatusWidget

        w = DownloadStatusWidget()
        assert w.focusPolicy() & Qt.FocusPolicy.TabFocus
        assert w.accessibleName()
        got = []
        w.clicked.connect(lambda: got.append(1))
        QTest.keyClick(w, Qt.Key.Key_Return)
        QTest.keyClick(w, Qt.Key.Key_Space)
        assert got == [1, 1]
        w.deleteLater()


# ---------------------------------------------------------------------------
# Genel istisna yakalayici ve olmayan msgbox.error
# ---------------------------------------------------------------------------

class TestIstisnaYakalayici:
    def test_kanca_gunluge_yazar_ve_gosterir(self, qt_app, monkeypatch):
        from src import main as giris
        from src.gui import msgbox
        gosterilen = []
        monkeypatch.setattr(msgbox, "warning",
                            lambda *a, **k: gosterilen.append(a[2]))
        try:
            raise ValueError("deneme hatasi")
        except ValueError:
            import sys
            giris._handle_uncaught(*sys.exc_info())
        assert gosterilen and "deneme hatasi" in gosterilen[0]
        from src.utils.file_utils import get_data_dir
        gunluk = get_data_dir() / "hata-gunlugu.txt"
        assert "ValueError: deneme hatasi" in gunluk.read_text(
            encoding="utf-8"
        )

    def test_msgbox_error_cagrisi_kalmadi(self):
        src = Path(__file__).resolve().parents[1] / "src"
        from src.gui import msgbox
        for path in src.rglob("*.py"):
            text = path.read_text(encoding="utf-8")
            for name in ("error", "critical"):
                if f"msgbox.{name}(" in text:
                    assert hasattr(msgbox, name), f"{path}: msgbox.{name}"

    def test_soru_varsayilan_hayir(self, qt_app, monkeypatch):
        from PyQt6.QtWidgets import QMessageBox
        from src.gui import msgbox
        seen = {}

        def fake_exec(self):
            seen["default"] = self.defaultButton().text()
            return 0
        monkeypatch.setattr(QMessageBox, "exec", fake_exec)
        from src.i18n import tr
        msgbox.question(None, "t", "m", default_no=True)
        assert seen["default"] == tr.BTN_NO
        msgbox.question(None, "t", "m")
        assert seen["default"] == tr.BTN_YES


# ---------------------------------------------------------------------------
# install.sh baslaticisi calisma dizinini degistirmez
# ---------------------------------------------------------------------------

@pytest.mark.skipif(os.name == "nt", reason="bash betigi")
def test_baslatici_calisma_dizinini_korur(tmp_path):
    import re
    import shutil
    import subprocess
    import sys
    if not shutil.which("bash"):
        pytest.skip("bash yok")
    root = Path(__file__).resolve().parents[1]
    script = (root / "install.sh").read_text(encoding="utf-8")
    func = re.search(r"^install_launcher\(\) \{.*?^\}", script,
                     re.S | re.M).group(0)
    launcher = tmp_path / "baslatici"
    venv = tmp_path / "venv"
    (venv / "bin").mkdir(parents=True)
    # Sembolik bag venv paketlerini kaybettirir; sarmalayici betik kullan
    py = venv / "bin" / "python"
    py.write_text(f'#!/bin/sh\nexec "{sys.executable}" "$@"\n')
    py.chmod(0o755)
    stub = (
        'info(){ :; }; ok(){ :; }; run_root(){ "$@"; }\n'
        f'APP_NAME=x; APP_ID=x; INSTALL_DIR="{root}"; '
        f'VENV_DIR="{venv}"; LAUNCHER="{launcher}"\n'
        + func + "\ninstall_launcher\n"
    )
    subprocess.run(["bash", "-c", stub], check=True)
    text = launcher.read_text(encoding="utf-8")
    assert "\ncd " not in text

    # Calisma dizininde sahte bir src paketi olsa bile uygulama yuklenir
    work = tmp_path / "is"
    (work / "src").mkdir(parents=True)
    (work / "src" / "__init__.py").write_text("raise SystemExit(7)\n")
    out = subprocess.run(
        ["bash", str(launcher), "--version"], cwd=work,
        capture_output=True, text=True, timeout=60
    )
    assert out.returncode == 0, out.stderr
    from src import __version__
    assert __version__ in out.stdout


# ---------------------------------------------------------------------------
# Yeniden indirme eski metni yeni kopya gelmeden silmez
# ---------------------------------------------------------------------------

class TestYenidenIndirme:
    def test_inmeyen_metin_geri_konur(self, tmp_path):
        cm = CacheManager(tmp_path)
        cm.save_to_cache("001", 1, "001-001", 1, "<p>eski</p>")
        pairs = cm.stash_cached("001", 1, "001-001", 1)
        assert not cm.is_cached("001", 1, "001-001", 1)
        assert cm.restore_stashed(pairs) == 1
        assert cm.get_cached_content("001", 1, "001-001", 1) == "<p>eski</p>"

    def test_inen_metin_korunur_yedek_silinir(self, tmp_path):
        cm = CacheManager(tmp_path)
        cm.save_to_cache("001", 1, "001-001", 1, "<p>eski</p>")
        pairs = cm.stash_cached("001", 1, "001-001", 1)
        cm.save_to_cache("001", 1, "001-001", 1, "<p>yeni</p>")
        assert cm.restore_stashed(pairs) == 0
        assert cm.get_cached_content("001", 1, "001-001", 1) == "<p>yeni</p>"
        assert not pairs[0][1].exists()

    def test_temizlik_bekleyen_kopyayi_da_siler(self, tmp_path):
        cm = CacheManager(tmp_path)
        cm.save_to_cache("001", 1, "001-001", 1, "<p>eski</p>")
        pairs = cm.stash_cached("001", 1, "001-001", 1)
        cm.clear_cache()
        assert not pairs[0][1].exists()

    def test_tek_ayet_yeniden_indirme_iptalde_geri_koyar(
            self, qt_app, tmp_path, monkeypatch):
        mw = pytest.importorskip("src.gui.main_window", exc_type=ImportError)
        cm = CacheManager(tmp_path)
        cm.save_to_cache("001", 1, "001-001", 1, "<p>eski</p>")

        class SahteDialog:
            def __init__(self, *a, **k):
                pass

            def exec(self):
                # indirme basarisiz: hicbir sey yazilmadi
                assert not cm.is_cached("001", 1, "001-001", 1)
                return 0
        monkeypatch.setattr(mw, "DownloadDialog", SahteDialog)
        sahte = type("Pencere", (), {})()
        sahte._cache = cm
        sahte._download_manager = None
        sahte._tefsirs_config = {"x": {"source_id": "001",
                                       "source_tefsir_id": "001-001"}}
        mw.MainWindow._redownload_ayah(sahte, 1, 1, "x")
        assert cm.get_cached_content("001", 1, "001-001", 1) == "<p>eski</p>"

    def test_altafsir_buyuk_metin_okumada_ezilmez(self, tmp_path):
        from src.core.cache import SUSPICIOUS_CONTENT_SIZE
        cm = CacheManager(tmp_path)
        big = "<p>" + "ا" * SUSPICIOUS_CONTENT_SIZE + "</p>"
        cm.save_to_cache("005", 1, "t", 1, big)
        assert cm.get_cached_content("005", 1, "t", 1) == NOT_FOUND_MARKER
        path = cm.get_cache_path("005", 1, "t", 1)
        assert path.read_text(encoding="utf-8") == big


# ---------------------------------------------------------------------------
# Guncelleyici ve PDF getirici
# ---------------------------------------------------------------------------

class TestGuncelleyiciVePdf:
    def test_yol_iceren_etiket_reddedilir(self):
        from src.core.updater import parse_release
        data = {"tag_name": "v99.0/../../x", "assets": [{
            "name": "TefsirDefteri-99.0-Kurulum.exe",
            "browser_download_url": "https://github.com/x", "size": 1}]}
        assert parse_release(data, "0.13.3") is None

    def test_sondaki_sifir_yeni_sayilmaz(self):
        from src.core.updater import is_newer
        assert not is_newer("0.13.0", "0.13")
        assert not is_newer("0.13", "0.13.0")
        assert is_newer("0.13.1", "0.13")

    def test_pdf_getirici_dosya_ve_ag_adresini_engeller(self):
        from src.exporters.pdf_exporter import _make_offline_fetcher
        f = _make_offline_fetcher()
        for url in ("file:///etc/passwd", "https://example.com/x.png",
                    "http://127.0.0.1/"):
            with pytest.raises(ValueError):
                f.fetch(url)
        assert f.fetch("data:text/plain;base64,YQ==") is not None


# ---------------------------------------------------------------------------
# Disa aktarma: kuyruk acik projeyi izlemez, indirme iptali kitabi durdurur
# ---------------------------------------------------------------------------

class TestDisaAktarma:
    def _dialog(self, tmp_path, parent=None):
        from src.core.cache import CacheManager as CM
        from src.core.exporter import ExportManager
        from src.gui.export_dialog import ExportDialog
        p = _proje(tmp_path)
        em = ExportManager(p, CM(tmp_path / "onbellek"))
        dlg = ExportDialog(p, em, {}, [], parent=parent)
        return p, dlg

    def test_kuyruk_bagimsiz_kopya_kullanir(self, qt_app, tmp_path):
        p, dlg = self._dialog(tmp_path)
        dlg._detach_project()
        assert dlg._project is not p
        assert dlg._export_manager.project is dlg._project
        path = p.path
        p.data["name"] = "Baska Proje"
        p.close()
        assert dlg._project.data["name"] == "Cakisma"
        assert dlg._project.path == path
        assert dlg._project.project_dir == path.parent
        dlg.deleteLater()

    def test_indirme_iptali_disa_aktarmayi_durdurur(self, qt_app, tmp_path,
                                                    monkeypatch):
        from PyQt6.QtWidgets import QDialog, QWidget
        from src.gui import export_dialog as ed
        import src.gui.download_dialog as dd

        class Ana(QWidget):
            pass
        ana = Ana()
        ana._cache = object()

        class DM:
            def prepare_download_list(self, *a):
                return [{"x": 1}]
        ana._download_manager = DM()

        class Kontrol:
            def __init__(self, *a):
                pass

            def exec(self):
                return 0

            def get_missing(self):
                return [{"x": 1}]
        monkeypatch.setattr(ed, "CacheCheckDialog", Kontrol)

        sonuc = {"kod": QDialog.DialogCode.Rejected}

        class Indir:
            DialogCode = QDialog.DialogCode

            def __init__(self, *a):
                pass

            def exec(self):
                return sonuc["kod"]
        monkeypatch.setattr(dd, "DownloadDialog", Indir)

        _, dlg = self._dialog(tmp_path, parent=ana)
        assert dlg._check_missing_before_export() is False
        sonuc["kod"] = QDialog.DialogCode.Accepted
        assert dlg._check_missing_before_export() is True
        dlg.deleteLater()
        ana.deleteLater()


# ---------------------------------------------------------------------------
# Atomik disa aktarma ve proje disina yazmama
# ---------------------------------------------------------------------------

class TestCiktiGuvenligi:
    def test_hata_onceki_kitabi_korur(self, tmp_path):
        from src.utils.file_utils import atomic_output_path
        hedef = tmp_path / "kitap.epub"
        hedef.write_bytes(b"saglam")
        with pytest.raises(RuntimeError):
            with atomic_output_path(hedef) as tmp:
                tmp.write_bytes(b"yarim")
                raise RuntimeError("disk dolu")
        assert hedef.read_bytes() == b"saglam"
        assert [p.name for p in tmp_path.iterdir()] == ["kitap.epub"]

    def test_html_disa_aktarma_baglantiyi_izlemez(self, tmp_path):
        from src.utils.file_utils import atomic_output_path
        disari = tmp_path / "disari.txt"
        disari.write_text("dokunma", encoding="utf-8")
        hedef = tmp_path / "kitap.html"
        hedef.symlink_to(disari)
        with atomic_output_path(hedef) as tmp:
            tmp.write_text("yeni", encoding="utf-8")
        assert disari.read_text(encoding="utf-8") == "dokunma"
        assert not hedef.is_symlink()

    def test_baglantili_exports_reddedilir(self, tmp_path):
        from src.utils.path_utils import project_exports_dir
        proje = tmp_path / "proje"
        proje.mkdir()
        disari = tmp_path / "disari"
        disari.mkdir()
        (proje / "exports").symlink_to(disari, target_is_directory=True)
        with pytest.raises(RuntimeError):
            project_exports_dir(proje)
        temiz = tmp_path / "temiz"
        temiz.mkdir()
        assert project_exports_dir(temiz) == temiz / "exports"

    def test_ozel_kapak_baglantiyi_izlemez(self, tmp_path):
        from tests.helpers import write_png
        p = _proje(tmp_path)
        disari = tmp_path / "disari.png"
        disari.write_bytes(b"dokunma")
        (p.project_dir / "custom_cover.png").symlink_to(disari)
        kaynak = write_png(tmp_path / "kapak.png")
        dest = p.set_custom_cover(kaynak)
        assert disari.read_bytes() == b"dokunma"
        assert not dest.is_symlink()
        assert dest.read_bytes() == kaynak.read_bytes()


class TestProjeGecisiSekmeler:
    def test_clear_tabs_paneli_bosaltir(self, qt_app):
        from PyQt6.QtWidgets import QWidget
        from src.gui.reader_panel import ReaderPanel
        panel = ReaderPanel()
        for i in range(3):
            w = QWidget()
            w.tab_data = {"surah": 1, "ayah": i + 1, "tafsir_id": "001-001"}
            panel._tab_widget.add_reader_tab(w, f"s{i}")
        kapandi = []
        panel.panel_empty.connect(lambda p: kapandi.append(p))
        assert len(panel.get_tab_states()) == 3
        panel.clear_tabs()
        assert panel.tab_count == 0
        assert panel.get_tab_states() == []
        assert kapandi == []  # karsilama/kapatma zinciri tetiklenmez
        panel.deleteLater()

    def test_proje_acilisi_sekmeleri_temizler(self):
        root = Path(__file__).resolve().parents[1]
        text = (root / "src/gui/main_window.py").read_text(encoding="utf-8")
        assert text.count("self._reader_area.clear_all_tabs()") >= 2


# ---------------------------------------------------------------------------
# Komut satiri: hata kodu ve iz dokumu yerine HATA iletisi
# ---------------------------------------------------------------------------

def _cli(*args, cwd=None):
    import subprocess
    import sys
    root = Path(__file__).resolve().parents[1]
    return subprocess.run(
        [sys.executable, "-m", "src.main", *args], cwd=cwd or root,
        capture_output=True, text=True, timeout=120,
        env={**os.environ, "PYTHONPATH": str(root)}
    )


class TestKomutSatiri:
    def test_gecersiz_sure_listesi_hata_verir(self):
        out = _cli("cache", "--tafsirs", "001-001", "--surahs", "abc")
        assert out.returncode == 1
        assert "HATA:" in out.stderr
        assert "Traceback" not in out.stderr

    def test_sinir_disi_sure_sessiz_gecmez(self):
        out = _cli("cache", "--tafsirs", "001-001", "--surahs", "200")
        assert out.returncode == 1
        assert "HATA:" in out.stderr

    def test_bozuk_proje_iz_dokumu_basmaz(self, tmp_path):
        bozuk = tmp_path / "bozuk.tdp"
        bozuk.write_text("{bozuk", encoding="utf-8")
        out = _cli("project", "info", str(bozuk))
        assert out.returncode != 0
        assert "Traceback" not in out.stderr

    def test_indirme_hatasi_cikis_kodu(self, monkeypatch):
        from src import cli
        monkeypatch.setattr(cli, "get_configs", lambda: (
            {}, {"001-001": {}}, [{"no": 1, "ayah_count": 7}]))
        monkeypatch.setattr(cli, "get_cache", lambda: None)
        monkeypatch.setattr(cli, "resolve_tafsir_ids", lambda a, t: ["001-001"])
        monkeypatch.setattr(cli, "download_items",
                            lambda *a, **k: {"errors": 3, "not_found": 0})
        args = cli.create_parser().parse_args(
            ["cache", "--tafsirs", "001-001", "--surahs", "1"])
        with pytest.raises(SystemExit) as e:
            cli.cmd_cache(args)
        assert e.value.code == cli.EXIT_DOWNLOAD_ERRORS

    def test_yalniz_kaynakta_yok_basarili(self, monkeypatch):
        from src import cli
        monkeypatch.setattr(cli, "get_configs", lambda: (
            {}, {"001-001": {}}, [{"no": 1, "ayah_count": 7}]))
        monkeypatch.setattr(cli, "get_cache", lambda: None)
        monkeypatch.setattr(cli, "resolve_tafsir_ids", lambda a, t: ["001-001"])
        monkeypatch.setattr(cli, "download_items",
                            lambda *a, **k: {"errors": 0, "not_found": 2})
        args = cli.create_parser().parse_args(
            ["cache", "--tafsirs", "001-001", "--surahs", "1"])
        cli.cmd_cache(args)


class TestTefsirListesiErisilebilirlik:
    def test_satir_adlari_ve_bosluk(self, qt_app):
        from PyQt6.QtCore import Qt
        from PyQt6.QtTest import QTest
        from src.gui.widgets.tafsir_pin_list import TafsirPinListWidget
        w = TafsirPinListWidget(_tefsirs_cfg(), _SOURCES_CFG,
                                current_selected=set())
        lw = w.list_widget
        row = _row_of(lw, "001-002")
        item = lw.item(row)
        assert "Tefsir 2" in item.data(Qt.ItemDataRole.AccessibleTextRole)
        rw = lw.itemWidget(item)
        assert "Tefsir 2" in rw.checkbox.accessibleName()
        assert "Tefsir 2" in rw.pin_btn.accessibleName()
        lw.setCurrentRow(row)
        QTest.keyClick(lw, Qt.Key.Key_Space)
        assert w.get_selected_ordered() == ["001-002"]
        QTest.keyClick(lw, Qt.Key.Key_Space)
        assert w.get_selected_ordered() == []
        w.deleteLater()


def test_kaldirilan_yerel_kaynak_kimligi_yeniden_verilmez(tmp_path):
    import json
    import shutil
    from src.core import local_sources
    a = tmp_path / "a"
    (a / "x").mkdir(parents=True)
    (a / local_sources.KUNYE_DOSYASI).write_text(json.dumps({
        "kaynak_adi": "A", "tefsirler": [{"dizin": "x", "ad": "Kitap A"}]
    }), encoding="utf-8")
    b = tmp_path / "b"
    shutil.copytree(a, b)
    sid_a, _ = local_sources.add_local_source(a)
    assert local_sources.remove_local_source(sid_a)
    sid_b, _ = local_sources.add_local_source(b)
    assert sid_b != sid_a


def test_yeni_semali_proje_ezilmez(tmp_path):
    import json
    from src.core.project import Project
    p = _proje(tmp_path)
    raw = json.loads(p.path.read_text(encoding="utf-8"))
    raw["version"] = "2.0"
    raw["gelecek_alan"] = {"x": 1}
    p.path.write_text(json.dumps(raw), encoding="utf-8")
    once = p.path.read_bytes()

    q = Project()
    q.open(p.path)
    assert q.read_only
    q.data["description"] = "degisti"
    with pytest.raises(RuntimeError):
        q.save()
    with pytest.raises(RuntimeError):
        q.save(force=True)
    assert p.path.read_bytes() == once


def test_aciklama_satir_sonlari_korunur(tmp_path):
    from src.core.project import Project, MAX_DESCRIPTION_LENGTH
    p = _proje(tmp_path)
    p.data["description"] = "birinci satir\nikinci satir\r\nucuncu"
    p.save()
    q = Project()
    q.open(p.path)
    assert q.data["description"] == "birinci satir\nikinci satir\nucuncu"
    p.data["description"] = "x" * (MAX_DESCRIPTION_LENGTH + 50)
    p.save()
    q.open(p.path)
    assert len(q.data["description"]) == MAX_DESCRIPTION_LENGTH


def test_aciklama_kutusu_siniri_uygular(qt_app):
    from PyQt6.QtWidgets import QTextEdit
    from src.core.project import MAX_DESCRIPTION_LENGTH
    from src.gui.project_settings_dialog import _cap_description
    e = QTextEdit()
    e.textChanged.connect(lambda: _cap_description(e))
    e.setPlainText("a" * (MAX_DESCRIPTION_LENGTH + 10))
    assert len(e.toPlainText()) == MAX_DESCRIPTION_LENGTH
    e.deleteLater()


def test_tema_degisince_acik_sekmeler_yeniden_cizilir(qt_app):
    from PyQt6.QtWidgets import QWidget
    from src.gui.reader_panel import ReaderPanel

    class Sahte(QWidget):
        def __init__(self):
            super().__init__()
            self.tab_data = {"surah": 1, "ayah": 1, "tafsir_id": "x"}
            self.temalar = []

        def reapply_theme(self, theme):
            self.temalar.append(theme)
    panel = ReaderPanel(theme="dark")
    w = Sahte()
    panel._tab_widget.add_reader_tab(w, "s")
    panel.set_theme("light")
    panel.set_theme("light")
    assert w.temalar == ["light"]
    panel.deleteLater()


# ---------------------------------------------------------------------------
# Orta duzey bulgular: kodlama, temizleyici, yon isaretleri, kunye, proje adi
# ---------------------------------------------------------------------------

class TestOrtaDuzey:
    def test_utf8_emoji_ve_kiril_utf8_sayilir(self):
        from src.core.downloader import detect_encoding
        raw = "Привет şey 😀 中文".encode("utf-8")
        assert detect_encoding(raw) == "utf-8"
        assert detect_encoding("ağaç".encode("windows-1254")) == "windows-1254"

    @pytest.mark.parametrize("href", [
        "java\tscript:alert(1)", "\x01javascript:alert(1)",
        "ms-msdt:/id", "https:evil.example", "\\\\host\\pay",
        "vbscript:x",
    ])
    def test_temizleyici_atlatma_girdileri(self, href):
        from src.utils.html_processor import sanitize_html_for_display
        out = sanitize_html_for_display(f'<a href="{href}">x</a>')
        assert "href" not in out

    def test_temizleyici_guvenli_adresleri_birakir(self):
        from src.utils.html_processor import sanitize_html_for_display
        out = sanitize_html_for_display(
            '<a href="#a1" ping="https://x">a</a><a href="mailto:a@b">m</a>')
        assert 'href="#a1"' in out and "mailto:a@b" in out
        assert "ping" not in out

    def test_arapca_yon_isareti_korunur(self):
        from src.utils.html_processor import fix_encoding_artifacts
        arapca = "قال‏ الله"
        assert fix_encoding_artifacts(arapca) == arapca
        assert fix_encoding_artifacts("ba‏ka") == "başka"
        assert fix_encoding_artifacts("‎slak") == "ıslak"

    def test_kunye_yanlis_kodlama_ve_kalip_reddedilir(self, tmp_path):
        import json
        from src.core.local_sources import LocalSourceError, read_kunye
        (tmp_path / "t").mkdir()
        def yaz(**ek):
            d = {"tefsirler": [{"dizin": "t", "ad": "T"}], **ek}
            (tmp_path / "tefsir-kunye.json").write_text(json.dumps(d))
        for ek in ({"kodlama": "yok-boyle"}, {"dosya_kalibi": "{x}.htm"},
                   {"dosya_kalibi": "../{sure_no}.htm"}):
            yaz(**ek)
            with pytest.raises(LocalSourceError):
                read_kunye(tmp_path)
        yaz(kodlama="windows-1254")
        read_kunye(tmp_path)

    def test_arapca_adli_iki_proje_olusur(self, tmp_path):
        from src.core.project import Project
        a = Project().create("تفسير", "", tmp_path)
        b = Project().create("سورة", "", tmp_path)
        assert a.parent != b.parent
        assert b.parent.name == "proje-2"


def test_hizli_dokuman_iptali_indirmeyi_durdurur(qt_app):
    from src.gui.project_wizard import QuickDocWizard

    class SahteIsci:
        durduruldu = False
        def isRunning(self): return True
        def cancel(self): SahteIsci.durduruldu = True
        def wait(self, *a): return True

    w = QuickDocWizard([], {}, cache=None, sources_config={})
    w.download_page._worker = SahteIsci()
    w.reject()
    assert SahteIsci.durduruldu
    assert w.download_page._worker is None
    assert w._iptal_edildi
