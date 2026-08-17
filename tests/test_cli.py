"""CLI testleri."""

import json

import pytest

from src.cli import create_parser, parse_ayah_spec, run_cli
from src.utils import file_utils


@pytest.fixture
def surahs():
    from src.cli import get_configs
    _, _, surahs = get_configs()
    return surahs


@pytest.fixture
def isolated_config(tmp_path, monkeypatch):
    """Ayarları geçici dizine yönlendir (gerçek config bozulmasın)."""
    config_dir = tmp_path / "config"
    config_dir.mkdir()
    monkeypatch.setattr(file_utils, "get_config_dir", lambda: config_dir)
    return config_dir


class TestCLIParser:
    def test_version_flag(self):
        parser = create_parser()
        with pytest.raises(SystemExit) as exc_info:
            parser.parse_args(["--version"])
        assert exc_info.value.code == 0

    def test_new_command(self):
        parser = create_parser()
        args = parser.parse_args([
            "new",
            "--name", "Test Proje",
            "--surah", "1",
            "--ayahs", "*",
            "--tafsirs", "001-001,001-012"
        ])
        assert args.command == "new"
        assert args.name == "Test Proje"
        assert args.surah == 1
        assert args.ayahs == "*"
        assert args.tafsirs == "001-001,001-012"

    def test_new_command_yeni_bicim(self):
        parser = create_parser()
        args = parser.parse_args([
            "new", "--name", "X", "--ayahs", "1;2:255",
            "--grouping", "ayet", "--cover", "yok", "--no-download"
        ])
        assert args.grouping == "ayet"
        assert args.cover == "yok"
        assert args.no_download is True
        assert args.surah is None

    def test_export_command(self):
        parser = create_parser()
        args = parser.parse_args([
            "export",
            "--project", "/path/to/project.tdp",
            "--format", "epub"
        ])
        assert args.command == "export"
        assert args.format == "epub"

    def test_export_output_ve_bayraklar(self):
        parser = create_parser()
        args = parser.parse_args([
            "export", "--project", "p.tdp", "--format", "pdf",
            "--output", "/tmp/cikti.pdf", "--no-toc", "--no-cover"
        ])
        assert args.output == "/tmp/cikti.pdf"
        assert args.no_toc is True
        assert args.no_cover is True

    def test_cache_info(self):
        parser = create_parser()
        args = parser.parse_args(["cache", "--info"])
        assert args.command == "cache"
        assert args.info is True

    def test_cache_clear(self):
        parser = create_parser()
        args = parser.parse_args(["cache", "--clear"])
        assert args.command == "cache"
        assert args.clear is True

    def test_cache_all(self):
        parser = create_parser()
        args = parser.parse_args(["cache", "--all"])
        assert args.command == "cache"
        assert args.all is True

    def test_cli_flag(self):
        parser = create_parser()
        args = parser.parse_args(["--cli"])
        assert args.cli is True

    def test_no_command(self):
        parser = create_parser()
        args = parser.parse_args([])
        assert args.command is None
        assert args.cli is False

    def test_liste_komutlari(self):
        parser = create_parser()
        for cmd in ("sources", "tafsirs", "surahs"):
            args = parser.parse_args([cmd, "--json"])
            assert args.command == cmd
            assert args.json is True

    def test_pin_komutlari(self):
        parser = create_parser()
        args = parser.parse_args(["pin", "add", "001-001,001-002"])
        assert args.pin_command == "add"
        assert args.ids == "001-001,001-002"
        args = parser.parse_args(["pin", "list"])
        assert args.pin_command == "list"

    def test_project_komutlari(self):
        parser = create_parser()
        args = parser.parse_args([
            "project", "add-ayahs", "--project", "p.tdp",
            "--ayahs", "2:1-5"
        ])
        assert args.project_command == "add-ayahs"
        assert args.ayahs == "2:1-5"

        args = parser.parse_args([
            "project", "ignore", "--project", "p.tdp",
            "--tafsir", "001-001", "--ayahs", "2:5"
        ])
        assert args.project_command == "ignore"
        assert args.tafsir == "001-001"

    def test_crossref_komutu(self):
        parser = create_parser()
        args = parser.parse_args([
            "crossref", "--project", "p.tdp", "--apply", "--json"
        ])
        assert args.command == "crossref"
        assert args.apply is True

    def test_manual_komutu(self):
        parser = create_parser()
        args = parser.parse_args(["manual"])
        assert args.command == "manual"


class TestAyahSpec:
    def test_tek_sure_tamami(self, surahs):
        ayahs = parse_ayah_spec("1", surahs)
        assert len(ayahs) == 7
        assert ayahs[0] == {"surah": 1, "ayah": 1}

    def test_yildiz_ile_tamami(self, surahs):
        assert len(parse_ayah_spec("112:*", surahs)) == 4

    def test_tek_ayet(self, surahs):
        assert parse_ayah_spec("2:255", surahs) == [
            {"surah": 2, "ayah": 255}
        ]

    def test_aralik_ve_liste(self, surahs):
        ayahs = parse_ayah_spec("2:1-3,255", surahs)
        numbers = [a["ayah"] for a in ayahs]
        assert numbers == [1, 2, 3, 255]

    def test_coklu_sure(self, surahs):
        ayahs = parse_ayah_spec("1;2:255;112", surahs)
        assert len(ayahs) == 7 + 1 + 4

    def test_tekrarlar_ayiklanir(self, surahs):
        ayahs = parse_ayah_spec("2:1-3;2:2-4", surahs)
        numbers = [a["ayah"] for a in ayahs]
        assert numbers == [1, 2, 3, 4]

    def test_gecersiz_sure(self, surahs):
        with pytest.raises(ValueError):
            parse_ayah_spec("115", surahs)

    def test_gecersiz_ayet(self, surahs):
        with pytest.raises(ValueError):
            parse_ayah_spec("1:8", surahs)  # Fâtiha 7 ayettir

    def test_bos_spec(self, surahs):
        with pytest.raises(ValueError):
            parse_ayah_spec(" ; ", surahs)

    def test_gecersiz_metin(self, surahs):
        with pytest.raises(ValueError):
            parse_ayah_spec("abc", surahs)


class TestPinKomutu:
    def test_pin_add_list_remove(self, isolated_config, monkeypatch, capsys):
        monkeypatch.setattr(
            "sys.argv", ["tefsir-defteri", "pin", "add", "001-001"]
        )
        run_cli()
        assert file_utils.load_pinned() == {"001-001"}

        monkeypatch.setattr(
            "sys.argv", ["tefsir-defteri", "pin", "list", "--json"]
        )
        run_cli()
        out = capsys.readouterr().out
        assert '"001-001"' in out

        monkeypatch.setattr(
            "sys.argv", ["tefsir-defteri", "pin", "remove", "001-001"]
        )
        run_cli()
        assert file_utils.load_pinned() == set()

    def test_pin_bilinmeyen_id(self, isolated_config, monkeypatch, capsys):
        monkeypatch.setattr(
            "sys.argv", ["tefsir-defteri", "pin", "add", "999-999"]
        )
        with pytest.raises(SystemExit) as exc_info:
            run_cli()
        assert exc_info.value.code == 1


class TestProjeAkisi:
    """new → project alt komutları → info uçtan uca (indirme yok)."""

    @pytest.fixture
    def project_path(self, tmp_path, isolated_config, monkeypatch):
        monkeypatch.setattr("sys.argv", [
            "tefsir-defteri", "new", "--name", "TestProje",
            "--ayahs", "112", "--tafsirs", "001-001,001-006",
            "--path", str(tmp_path), "--cover", "yok", "--no-download"
        ])
        run_cli()
        return tmp_path / "TestProje" / "TestProje.tdp"

    def test_new_proje_olusur(self, project_path):
        assert project_path.exists()
        data = json.loads(project_path.read_text(encoding="utf-8"))
        assert data["name"] == "TestProje"
        assert len(data["ayahs"]) == 4
        assert data["tafsir_order"] == ["001-001", "001-006"]
        assert data["cover_settings"]["type"] == "none"

    def test_new_son_projelere_eklenir(self, project_path):
        data = file_utils.load_recent_projects()
        paths = [p["path"] for p in data["projects"]]
        assert str(project_path) in paths
        assert data["projects"][0]["name"] == "TestProje"

    def test_recent_komutu(self, project_path, monkeypatch, capsys):
        monkeypatch.setattr("sys.argv", ["tefsir-defteri", "recent"])
        run_cli()
        out = capsys.readouterr().out
        assert "TestProje" in out
        assert str(project_path) in out

    def test_recent_komutu_json(self, project_path, monkeypatch, capsys):
        monkeypatch.setattr(
            "sys.argv", ["tefsir-defteri", "recent", "--json"]
        )
        run_cli()
        projects = json.loads(capsys.readouterr().out)
        assert projects[0]["path"] == str(project_path)

    def test_recent_bos_liste(self, isolated_config, monkeypatch, capsys):
        monkeypatch.setattr("sys.argv", ["tefsir-defteri", "recent"])
        run_cli()
        assert "Son proje kaydı yok" in capsys.readouterr().out

    def test_ayet_ekle_cikar(self, project_path, monkeypatch):
        monkeypatch.setattr("sys.argv", [
            "tefsir-defteri", "project", "add-ayahs",
            "--project", str(project_path),
            "--ayahs", "1:1-3", "--no-download"
        ])
        run_cli()
        data = json.loads(project_path.read_text(encoding="utf-8"))
        assert len(data["ayahs"]) == 7

        monkeypatch.setattr("sys.argv", [
            "tefsir-defteri", "project", "remove-ayahs",
            "--project", str(project_path), "--ayahs", "1:1-3"
        ])
        run_cli()
        data = json.loads(project_path.read_text(encoding="utf-8"))
        assert len(data["ayahs"]) == 4

    def test_tefsir_ekle_cikar_ve_sirala(self, project_path, monkeypatch):
        monkeypatch.setattr("sys.argv", [
            "tefsir-defteri", "project", "add-tafsirs",
            "--project", str(project_path),
            "--tafsirs", "001-011", "--no-download"
        ])
        run_cli()
        data = json.loads(project_path.read_text(encoding="utf-8"))
        assert "001-011" in data["tafsir_order"]

        monkeypatch.setattr("sys.argv", [
            "tefsir-defteri", "project", "order",
            "--project", str(project_path),
            "--tafsirs", "001-011,001-006,001-001"
        ])
        run_cli()
        data = json.loads(project_path.read_text(encoding="utf-8"))
        assert data["tafsir_order"] == ["001-011", "001-006", "001-001"]

        monkeypatch.setattr("sys.argv", [
            "tefsir-defteri", "project", "remove-tafsirs",
            "--project", str(project_path), "--tafsirs", "001-011"
        ])
        run_cli()
        data = json.loads(project_path.read_text(encoding="utf-8"))
        assert "001-011" not in data["tafsir_order"]

    def test_ignore_unignore(self, project_path, monkeypatch):
        monkeypatch.setattr("sys.argv", [
            "tefsir-defteri", "project", "ignore",
            "--project", str(project_path),
            "--tafsir", "001-001", "--ayahs", "112:1-2"
        ])
        run_cli()
        data = json.loads(project_path.read_text(encoding="utf-8"))
        assert "001-001" in data["ignores"]

        monkeypatch.setattr("sys.argv", [
            "tefsir-defteri", "project", "unignore",
            "--project", str(project_path),
            "--tafsir", "001-001", "--ayahs", "112:1-2"
        ])
        run_cli()
        data = json.loads(project_path.read_text(encoding="utf-8"))
        assert not data["ignores"].get("001-001")

    def test_set_ayarlari(self, project_path, monkeypatch):
        monkeypatch.setattr("sys.argv", [
            "tefsir-defteri", "project", "set",
            "--project", str(project_path),
            "--name", "YeniAd", "--grouping", "ayet"
        ])
        run_cli()
        data = json.loads(project_path.read_text(encoding="utf-8"))
        assert data["name"] == "YeniAd"
        assert data["grouping_mode"] == "ayah_based"

    def test_info_json(self, project_path, monkeypatch, capsys):
        monkeypatch.setattr("sys.argv", [
            "tefsir-defteri", "project", "info",
            "--project", str(project_path), "--json"
        ])
        run_cli()
        out = capsys.readouterr().out
        info = json.loads(out)
        assert info["name"] == "TestProje"
        assert info["ayah_count"] == 4

    def test_proje_dizini_ile_acma(self, project_path, monkeypatch, capsys):
        """--project olarak dizin verilirse .tdp otomatik bulunur."""
        monkeypatch.setattr("sys.argv", [
            "tefsir-defteri", "project", "info",
            "--project", str(project_path.parent), "--json"
        ])
        run_cli()
        info = json.loads(capsys.readouterr().out)
        assert info["name"] == "TestProje"

    def test_delete_yes_ile_siler(self, project_path, monkeypatch):
        file_utils.add_recent_project("TestProje", str(project_path))
        monkeypatch.setattr("sys.argv", [
            "tefsir-defteri", "project", "delete",
            "--project", str(project_path), "--yes"
        ])
        run_cli()
        assert not project_path.parent.exists()
        recent = file_utils.load_recent_projects()
        assert recent["projects"] == []

    def test_delete_onay_reddedilirse_silmez(self, project_path,
                                             monkeypatch):
        monkeypatch.setattr("sys.argv", [
            "tefsir-defteri", "project", "delete",
            "--project", str(project_path)
        ])
        monkeypatch.setattr("builtins.input", lambda _: "h")
        run_cli()
        assert project_path.exists()

    def test_delete_onay_evet_ile_siler(self, project_path, monkeypatch):
        monkeypatch.setattr("sys.argv", [
            "tefsir-defteri", "project", "delete",
            "--project", str(project_path)
        ])
        monkeypatch.setattr("builtins.input", lambda _: "e")
        run_cli()
        assert not project_path.parent.exists()


class TestSonProjeler:
    """load_recent_projects diskte olmayan projeleri süzmeli."""

    def test_var_olmayan_proje_listelenmez(self, tmp_path,
                                           isolated_config):
        mevcut = tmp_path / "Mevcut.tdp"
        mevcut.write_text("{}", encoding="utf-8")
        file_utils.add_recent_project("Silinmis", str(tmp_path / "Yok.tdp"))
        file_utils.add_recent_project("Mevcut", str(mevcut))
        projects = file_utils.load_recent_projects()["projects"]
        assert [p["name"] for p in projects] == ["Mevcut"]

    def test_remove_recent_yolu_cozerek_kaldirir(self, tmp_path,
                                                 isolated_config):
        mevcut = tmp_path / "Mevcut.tdp"
        mevcut.write_text("{}", encoding="utf-8")
        file_utils.add_recent_project("Mevcut", str(mevcut))
        # Aynı dosya, farklı yazılmış yol
        file_utils.remove_recent_project(str(tmp_path / "." / "Mevcut.tdp"))
        assert file_utils.load_recent_projects()["projects"] == []


class TestManuel:
    def test_manual_dosyasi_var(self):
        from src.utils.file_utils import get_resource_path
        assert get_resource_path("docs/cli-manual.md").exists()

    def test_manual_komutu_calisir(self, monkeypatch, capsys):
        monkeypatch.setattr("sys.argv", ["tefsir-defteri", "manual"])
        run_cli()
        out = capsys.readouterr().out
        assert "Komut Satırı Kılavuzu" in out
