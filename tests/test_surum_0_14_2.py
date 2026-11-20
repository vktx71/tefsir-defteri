"""0.14.2: açık çıktı dosyasına dışa aktarma (Windows taklidi), geçici
kalıntı temizliği, Latin dışı adlı projede çıktı adı, Windows CI'da PDF
testlerinin Pango'dan sonra koşması."""
import os
import time
from pathlib import Path
from unittest import mock

import pytest

from src.utils import file_utils
from src.utils.file_utils import OutputFileLockedError, atomic_output_path
from src.utils.path_utils import safe_output_path

KOK = Path(__file__).resolve().parent.parent


@pytest.fixture
def kilitli_replace(monkeypatch):
    """Windows'taki davranışı taklit et: hedef açıkken os.replace
    WinError 5 (PermissionError) verir. Bekleme sıfırlanır."""
    cagrilar = []
    gercek = os.replace

    def sahte(src, dst, *a, **k):
        cagrilar.append((src, dst))
        if sahte.kalan_hata is None or sahte.kalan_hata > 0:
            if sahte.kalan_hata is not None:
                sahte.kalan_hata -= 1
            raise PermissionError(13, "Erişim engellendi", str(src), 5, str(dst))
        return gercek(src, dst, *a, **k)

    sahte.kalan_hata = None  # None: hep kilitli
    monkeypatch.setattr(file_utils.os, "replace", sahte)
    bekleme = []
    monkeypatch.setattr(file_utils.time, "sleep", bekleme.append)
    sahte.cagrilar = cagrilar
    sahte.bekleme = bekleme
    return sahte


# --- Açık dosyaya dışa aktarma -------------------------------------------

def test_kilitli_hedef_turkce_ileti_verir(tmp_path, kilitli_replace):
    hedef = tmp_path / "disa-aktarim.pdf"
    hedef.write_bytes(b"eski kitap")
    with pytest.raises(OutputFileLockedError) as bilgi:
        with atomic_output_path(hedef) as tmp:
            tmp.write_bytes(b"yeni kitap")
    assert str(bilgi.value) == (
        "disa-aktarim.pdf başka bir programda açık. Kapatıp yeniden deneyin."
    )
    # PermissionError alt sınıfı: OSError yakalayan yollar (CLI) da tutar
    assert isinstance(bilgi.value, PermissionError)
    # İlk deneme + 5 yeniden deneme, aralarında 200 ms
    assert len(kilitli_replace.cagrilar) == 6
    assert kilitli_replace.bekleme == [0.2] * 5
    # Eski kitap bozulmaz, geçici dosya kalmaz
    assert hedef.read_bytes() == b"eski kitap"
    assert [p.name for p in tmp_path.iterdir()] == ["disa-aktarim.pdf"]


def test_kilit_kisa_surerse_yeniden_deneme_basarir(tmp_path, kilitli_replace):
    kilitli_replace.kalan_hata = 2
    hedef = tmp_path / "kitap.epub"
    hedef.write_bytes(b"eski")
    with atomic_output_path(hedef) as tmp:
        tmp.write_bytes(b"yeni")
    assert hedef.read_bytes() == b"yeni"
    assert len(kilitli_replace.cagrilar) == 3
    assert kilitli_replace.bekleme == [0.2, 0.2]
    assert [p.name for p in tmp_path.iterdir()] == ["kitap.epub"]


def test_html_exporter_kilitli_dosyada_ileti_verir(tmp_path, kilitli_replace):
    from src.exporters.html_exporter import HtmlExporter

    proje = mock.MagicMock(is_open=True)
    proje.name = "Deneme"
    proje.data = {"name": "Deneme", "description": ""}
    proje.get_export_settings.return_value = {}
    hedef = tmp_path / "Deneme.html"
    with pytest.raises(OutputFileLockedError, match="Deneme.html başka bir"):
        HtmlExporter().export(proje, hedef, content_list=[])


def test_cli_kilitli_dosyada_iz_dokumu_basmaz(tmp_path, kilitli_replace,
                                              capsys):
    """CLI üst işleyicisi (run_cli) OSError'u fail() ile "HATA: <ileti>"
    diye yazar; aynı yol burada sınanır."""
    from src import cli

    def handler(_args):
        with atomic_output_path(tmp_path / "a.pdf") as tmp:
            tmp.write_bytes(b"x")

    with pytest.raises(SystemExit) as cikis:
        try:
            handler(None)
        except (RuntimeError, ValueError, OSError) as e:
            cli.fail(str(e))
    assert cikis.value.code == 1
    err = capsys.readouterr().err
    assert err.strip() == (
        "HATA: a.pdf başka bir programda açık. Kapatıp yeniden deneyin."
    )


# --- Arayüz: iletişim penceresi, hata günlüğü yok -----------------------

def _qt():
    os.environ.setdefault("QT_QPA_PLATFORM", "offscreen")
    pytest.importorskip("PyQt6.QtWidgets", exc_type=ImportError)
    from PyQt6.QtWidgets import QApplication
    return QApplication.instance() or QApplication(["tefsir-defteri-test"])


def test_export_worker_kilitli_dosya_kullanici_iletisi(tmp_path):
    _qt()
    from src.gui.export_dialog import ExportWorker

    exporter = mock.MagicMock()
    exporter.export.side_effect = OutputFileLockedError(tmp_path / "k.pdf")
    worker = ExportWorker(exporter, mock.MagicMock(), tmp_path / "k.pdf",
                          [], None)
    sonuc = []
    worker.finished.connect(lambda ok, hata: sonuc.append((ok, hata)))
    worker.run()  # iş parçacığı açmadan aynı akışta
    assert sonuc == [
        (False, "k.pdf başka bir programda açık. Kapatıp yeniden deneyin.")
    ]
    assert worker.user_message is True


def test_dialog_kilitli_dosyayi_oneksiz_pencereyle_gosterir():
    _qt()
    from src.gui import export_dialog as ed
    from src.i18n import tr

    self = mock.MagicMock()
    self._worker.user_message = True
    ileti = "k.pdf başka bir programda açık. Kapatıp yeniden deneyin."
    with mock.patch.object(ed.msgbox, "warning") as uyari, \
            mock.patch("src.main._log_uncaught") as gunluk:
        ed.ExportDialog._on_finished(self, False, ileti, "pdf", Path("k.pdf"))
    uyari.assert_called_once_with(self, tr.EXPORT_TITLE, ileti)
    gunluk.assert_not_called()


def test_dialog_olagan_hata_oneki_korunur():
    _qt()
    from src.gui import export_dialog as ed
    from src.i18n import tr

    self = mock.MagicMock()
    self._worker.user_message = False
    with mock.patch.object(ed.msgbox, "warning") as uyari:
        ed.ExportDialog._on_finished(self, False, "bozuk", "pdf", Path("k"))
    uyari.assert_called_once_with(
        self, tr.EXPORT_TITLE, tr.EXPORT_ERROR.format("bozuk"))


# --- Geçici kalıntı temizliği -------------------------------------------

def _eskit(yol: Path, saniye: float = 7200):
    t = time.time() - saniye
    os.utime(yol, (t, t))


def test_eski_gecici_kalintilar_silinir(tmp_path):
    eski = tmp_path / ".disa-aktarim.97o939qq.pdf"
    eski.write_bytes(b"")
    _eskit(eski)
    yeni = tmp_path / ".disa-aktarim.abcd_123.pdf"  # süren başka iş
    yeni.write_bytes(b"")
    baska_uzanti = tmp_path / ".disa-aktarim.97o939qq.epub"
    baska_uzanti.write_bytes(b"")
    _eskit(baska_uzanti)
    baska_ad = tmp_path / ".baska.97o939qq.pdf"
    baska_ad.write_bytes(b"")
    _eskit(baska_ad)
    kullanici = tmp_path / ".disa-aktarim.notlarim-uzun.pdf"
    kullanici.write_bytes(b"")
    _eskit(kullanici)

    hedef = tmp_path / "disa-aktarim.pdf"
    with atomic_output_path(hedef) as tmp:
        tmp.write_bytes(b"kitap")

    assert not eski.exists()
    assert yeni.exists()
    assert baska_uzanti.exists()
    assert baska_ad.exists()
    assert kullanici.exists()
    assert hedef.read_bytes() == b"kitap"


def test_kalinti_temizligi_baglantiyi_izlemez(tmp_path):
    disari = tmp_path / "disari.pdf"
    disari.write_bytes(b"degerli")
    exports = tmp_path / "exports"
    exports.mkdir()
    bag = exports / ".kitap.abcdefgh.pdf"
    try:
        bag.symlink_to(disari)
    except (OSError, NotImplementedError):
        pytest.skip("Sembolik bağlantı oluşturulamıyor")
    _eskit(disari)
    with atomic_output_path(exports / "kitap.pdf") as tmp:
        tmp.write_bytes(b"x")
    assert disari.read_bytes() == b"degerli"
    assert bag.is_symlink()


# --- Latin dışı adlı projede çıktı adı ----------------------------------

def test_arapca_ad_proje_klasoru_adini_alir(tmp_path):
    exports = tmp_path / "proje" / "exports"
    yol = safe_output_path(exports, "تفسير الفاتحة", ".pdf", fallback="proje")
    assert yol == exports / "proje.pdf"


def test_yedek_ad_verilmezse_eski_davranis(tmp_path):
    assert safe_output_path(tmp_path, "تفسير", ".pdf").name == \
        "disa-aktarim.pdf"


def test_yedek_ad_da_guvenli_hale_gelir(tmp_path):
    yol = safe_output_path(tmp_path, "تفسير", ".pdf", fallback="../kacis")
    assert yol.parent == tmp_path
    assert "/" not in yol.name and ".." not in yol.name


def test_dialog_arapca_projede_klasor_adini_kullanir(tmp_path):
    _qt()
    from src.gui import export_dialog as ed

    proje_dizini = tmp_path / "proje-2"
    exports = proje_dizini / "exports"
    exports.mkdir(parents=True)
    self = mock.MagicMock()
    self._check_missing_before_export.return_value = True
    self._project.project_dir = proje_dizini
    self._project.name = "تفسير"
    exporter = mock.MagicMock(file_extension=".epub")
    self._export_manager.get_exporter.return_value = exporter
    with mock.patch.object(ed, "project_exports_dir", return_value=exports), \
            mock.patch.object(ed, "ExportWorker") as worker:
        ed.ExportDialog._start_export(self)
    assert worker.call_args.args[2] == exports / "proje-2.epub"


def test_cli_arapca_projede_klasor_adi(tmp_path):
    import json
    import subprocess
    import sys

    depo = tmp_path / "depo"
    (depo / "sinama" / "001").mkdir(parents=True)
    (depo / "tefsir-kunye.json").write_text(json.dumps({
        "kaynak_adi": "Sınama", "kodlama": "utf-8",
        "tefsirler": [{"dizin": "sinama", "ad": "Sınama", "dil": "tr",
                       "tam": True}],
    }), encoding="utf-8")
    (depo / "sinama" / "001" / "001.htm").write_text(
        "<p>بسم الله</p>", encoding="utf-8")

    def cli(*args):
        return subprocess.run(
            [sys.executable, "-m", "src.main", *args], cwd=KOK,
            env=dict(os.environ), capture_output=True, text=True, check=True)

    cli("kaynak", "ekle", "--yerel", str(depo))
    cli("new", "--name", "تفسير الفاتحة", "--ayahs", "1:1",
        "--tafsirs", "100-001", "--path", str(tmp_path / "projeler"),
        "--cover", "yok", "--no-download")
    proje = tmp_path / "projeler" / "proje"
    tdp = next(proje.glob("*.tdp"))
    cli("export", "--project", str(tdp), "--format", "html")
    assert (proje / "exports" / "proje.html").is_file()
    assert not (proje / "exports" / "disa-aktarim.html").exists()


# --- Windows CI: PDF testleri Pango'dan sonra ---------------------------

def _windows_adimlari() -> dict:
    """Adım adı -> adımın metni. YAML paketi bağımlılık olmadığından
    (Windows CI'da da koşsun diye) adımlar metinden ayrılır; YAML'ın
    geçerliliği ayrıca yerelde yaml.safe_load ile denetlendi."""
    yml = (KOK / ".github/workflows/windows-yayin.yml").read_text(
        encoding="utf-8")
    adimlar = {}
    for parca in yml.split("\n      - name: ")[1:]:
        ad, _, govde = parca.partition("\n")
        adimlar[ad.strip()] = govde
    return adimlar


def test_ci_msys2_testlerden_once():
    adlar = list(_windows_adimlari())
    assert adlar.index("MSYS2 ve Pango") < adlar.index("Testleri kos")


def test_ci_test_adimi_msys2_kutuphanelerini_kullanir():
    adimlar = _windows_adimlari()
    assert "\n        id: msys2\n" in adimlar["MSYS2 ve Pango"]
    test = adimlar["Testleri kos"]
    konum = "${{ steps.msys2.outputs.msys2-location }}"
    assert f"WEASYPRINT_DLL_DIRECTORIES: {konum}\\mingw64\\bin\n" in test
    assert f"FONTCONFIG_PATH: {konum}\\mingw64\\etc\\fonts\n" in test
    assert "TEFSIR_PDF_TESTLERI_ZORUNLU: '1'" in test
    assert "continue-on-error" not in test


def test_zorunlu_kipte_pango_yoksa_test_duser(monkeypatch):
    import builtins

    from tests.helpers import weasyprint_gerekli

    gercek = builtins.__import__

    def sahte(ad, *a, **k):
        if ad == "weasyprint":
            raise OSError("cannot load library 'libgobject-2.0-0'")
        return gercek(ad, *a, **k)

    monkeypatch.setenv("TEFSIR_PDF_TESTLERI_ZORUNLU", "1")
    monkeypatch.setattr(builtins, "__import__", sahte)
    with pytest.raises(pytest.fail.Exception, match="libgobject"):
        weasyprint_gerekli()
