"""Dosya işlemleri testleri."""

import json
import tempfile
from pathlib import Path

import pytest

from src.utils.file_utils import (
    load_json,
    save_json,
    get_config_dir,
    get_default_project_dir,
    load_settings,
    save_settings,
    load_recent_projects,
    save_recent_projects,
    add_recent_project
)


@pytest.fixture
def temp_dir():
    """Geçici dizin."""
    with tempfile.TemporaryDirectory() as d:
        yield Path(d)


class TestJsonOperations:
    def test_save_and_load_json(self, temp_dir):
        data = {
            "name": "Test",
            "items": [1, 2, 3],
            "nested": {"key": "value"}
        }
        
        json_path = temp_dir / "test.json"
        save_json(json_path, data)
        
        loaded = load_json(json_path)
        assert loaded == data

    def test_json_preserves_unicode(self, temp_dir):
        data = {
            "arapca": "بسم الله الرحمن الرحيم",
            "turkce": "Merhaba Dünya",
            "chinese": "你好"
        }
        
        json_path = temp_dir / "unicode.json"
        save_json(json_path, data)
        
        loaded = load_json(json_path)
        assert loaded == data

    def test_json_indentation(self, temp_dir):
        data = {"key": "value"}
        json_path = temp_dir / "indented.json"
        save_json(json_path, data, indent=4)
        
        content = json_path.read_text(encoding="utf-8")
        # İndente edilmiş olmalı
        assert "    " in content

    def test_create_parent_directories(self, temp_dir):
        json_path = temp_dir / "deep" / "nested" / "path" / "file.json"
        save_json(json_path, {"test": "data"})
        
        assert json_path.exists()
        assert json_path.parent.exists()

    def test_load_nonexistent_json_raises_error(self, temp_dir):
        with pytest.raises(FileNotFoundError):
            load_json(temp_dir / "nonexistent.json")


class TestSettingsManagement:
    def test_default_settings_structure(self):
        """Varsayılan ayarlar doğru yapıya sahip mi?"""
        from unittest.mock import patch
        
        with tempfile.TemporaryDirectory() as tmpdir:
            settings_path = Path(tmpdir) / "settings.json"
            if not settings_path.exists():
                settings = load_settings()
                assert "theme" in settings
                assert "language" in settings
                assert "default_project_dir" in settings
                assert "cache_dir" in settings
                assert "window_geometry" in settings

    def test_save_and_load_custom_settings(self, temp_dir, monkeypatch):
        """Özel ayarları kaydet ve yükle."""
        # Geçici config dizini kullan
        monkeypatch.setenv("HOME", str(temp_dir))
        
        custom_settings = {
            "theme": "light",
            "language": "en",
            "custom_key": "custom_value"
        }
        
        save_settings(custom_settings)
        loaded = load_settings()
        
        assert loaded["theme"] == "light"
        assert loaded["language"] == "en"
        assert loaded["custom_key"] == "custom_value"


class TestRecentProjects:
    def test_default_recent_projects_empty(self, temp_dir, monkeypatch):
        """Başlangıçta son projeler boş."""
        monkeypatch.setenv("HOME", str(temp_dir))
        recent = load_recent_projects()
        
        assert "projects" in recent
        assert isinstance(recent["projects"], list)
        assert len(recent["projects"]) == 0

    def _tdp(self, temp_dir, name):
        """Gerçek bir .tdp dosyası oluştur (süzgeç diskte arar)."""
        path = temp_dir / name
        path.write_text("{}", encoding="utf-8")
        return str(path)

    def test_add_recent_project(self, temp_dir, monkeypatch):
        """Son projelere proje ekle."""
        monkeypatch.setenv("HOME", str(temp_dir))

        path1 = self._tdp(temp_dir, "project1.tdp")
        add_recent_project("Proje 1", path1)
        recent = load_recent_projects()

        assert len(recent["projects"]) == 1
        assert recent["projects"][0]["name"] == "Proje 1"
        assert recent["projects"][0]["path"] == path1

    def test_multiple_recent_projects(self, temp_dir, monkeypatch):
        """Birden fazla proje ekle."""
        monkeypatch.setenv("HOME", str(temp_dir))

        add_recent_project("Proje 1", self._tdp(temp_dir, "path1.tdp"))
        add_recent_project("Proje 2", self._tdp(temp_dir, "path2.tdp"))
        add_recent_project("Proje 3", self._tdp(temp_dir, "path3.tdp"))

        recent = load_recent_projects()
        assert len(recent["projects"]) == 3

    def test_duplicate_project_moves_to_top(self, temp_dir, monkeypatch):
        """Aynı projeyi tekrar ekle - başa taşınır."""
        monkeypatch.setenv("HOME", str(temp_dir))

        path1 = self._tdp(temp_dir, "path1.tdp")
        add_recent_project("Proje 1", path1)
        add_recent_project("Proje 2", self._tdp(temp_dir, "path2.tdp"))
        add_recent_project("Proje 1", path1)  # Tekrar ekle

        recent = load_recent_projects()
        assert len(recent["projects"]) == 2
        assert recent["projects"][0]["path"] == path1

    def test_max_recent_projects_limit(self, temp_dir, monkeypatch):
        """En fazla 10 son proje tutulmalı."""
        monkeypatch.setenv("HOME", str(temp_dir))

        # 15 proje ekle
        for i in range(15):
            add_recent_project(f"Proje {i}", self._tdp(temp_dir, f"p{i}.tdp"))

        recent = load_recent_projects()
        assert len(recent["projects"]) <= 10

    def test_recent_project_timestamp(self, temp_dir, monkeypatch):
        """Proje açılış tarihi kaydedilmeli."""
        monkeypatch.setenv("HOME", str(temp_dir))

        add_recent_project("Test Proje", self._tdp(temp_dir, "test.tdp"))
        recent = load_recent_projects()

        assert "last_opened" in recent["projects"][0]
        assert recent["projects"][0]["last_opened"] is not None

    def test_silinmis_proje_listelenmez(self, temp_dir, monkeypatch):
        """Diskte olmayan projeler yüklenirken süzülmeli."""
        monkeypatch.setenv("HOME", str(temp_dir))

        path1 = self._tdp(temp_dir, "kalan.tdp")
        add_recent_project("Kalan", path1)
        add_recent_project("Silinen", self._tdp(temp_dir, "silinen.tdp"))
        (temp_dir / "silinen.tdp").unlink()

        recent = load_recent_projects()
        assert [p["path"] for p in recent["projects"]] == [path1]


class TestProjectDirectories:
    def test_config_dir_exists(self):
        """Config dizini oluşturulmalı."""
        config_dir = get_config_dir()
        assert config_dir.exists()
        assert "tefsir-defteri" in str(config_dir)

    def test_default_project_dir_exists(self):
        """Varsayılan proje dizini oluşturulmalı."""
        project_dir = get_default_project_dir()
        assert project_dir.exists()
        assert "Tefsir Defteri" in str(project_dir) or "Belgeler" in str(project_dir)


class TestFileUtilsEdgeCases:
    def test_empty_json_object(self, temp_dir):
        """Boş JSON nesnesi işleme."""
        json_path = temp_dir / "empty.json"
        save_json(json_path, {})
        
        loaded = load_json(json_path)
        assert loaded == {}

    def test_json_with_null_values(self, temp_dir):
        """None/null değerleri işleme."""
        data = {
            "key1": None,
            "key2": "value",
            "key3": None
        }
        
        json_path = temp_dir / "nulls.json"
        save_json(json_path, data)
        loaded = load_json(json_path)
        
        assert loaded == data

    def test_json_with_special_characters(self, temp_dir):
        """Özel karakterleri işleme."""
        data = {
            "path": "/home/user/Belgeler/Dosya.txt",
            "emoji": "🎓📚",
            "symbols": "!@#$%^&*()"
        }
        
        json_path = temp_dir / "special.json"
        save_json(json_path, data)
        loaded = load_json(json_path)
        
        assert loaded == data


class TestSafeProjectDelete:
    """Güvenli proje silme testleri (codex rapor bulgu 1)."""

    def _make_project(self, base, name, marker=True):
        from src.utils.file_utils import PROJECT_DIR_MARKER
        project_dir = base / name
        project_dir.mkdir(parents=True)
        tdp = project_dir / f"{name}.tdp"
        tdp.write_text("{}", encoding="utf-8")
        (project_dir / "exports").mkdir()
        if marker:
            (project_dir / PROJECT_DIR_MARKER).touch()
        return tdp

    def test_marker_dir_is_owned(self, temp_dir, monkeypatch):
        from src.utils.file_utils import is_owned_project_dir
        monkeypatch.setenv("HOME", str(temp_dir / "home"))
        tdp = self._make_project(temp_dir, "proje1")
        assert is_owned_project_dir(tdp) is True

    def test_legacy_dir_without_marker_is_owned(self, temp_dir, monkeypatch):
        from src.utils.file_utils import is_owned_project_dir
        monkeypatch.setenv("HOME", str(temp_dir / "home"))
        tdp = self._make_project(temp_dir, "eski", marker=False)
        assert is_owned_project_dir(tdp) is True

    def test_shared_dir_is_not_owned(self, temp_dir, monkeypatch):
        from src.utils.file_utils import is_owned_project_dir
        monkeypatch.setenv("HOME", str(temp_dir / "home"))
        tdp = self._make_project(temp_dir, "ortak", marker=False)
        (tdp.parent / "important.txt").write_text("veri", encoding="utf-8")
        assert is_owned_project_dir(tdp) is False

    def test_home_dir_is_not_owned(self, temp_dir, monkeypatch):
        from src.utils.file_utils import is_owned_project_dir, \
            PROJECT_DIR_MARKER
        home = temp_dir / "home"
        home.mkdir()
        monkeypatch.setenv("HOME", str(home))
        tdp = home / "proje.tdp"
        tdp.write_text("{}", encoding="utf-8")
        (home / PROJECT_DIR_MARKER).touch()
        assert is_owned_project_dir(tdp) is False

    def test_delete_owned_removes_dir(self, temp_dir, monkeypatch):
        from src.utils.file_utils import delete_project
        monkeypatch.setenv("HOME", str(temp_dir / "home"))
        tdp = self._make_project(temp_dir, "silinecek")
        deleted, dir_deleted = delete_project(tdp)
        assert dir_deleted is True
        assert not tdp.parent.exists()

    def test_delete_shared_keeps_siblings(self, temp_dir, monkeypatch):
        from src.utils.file_utils import delete_project
        monkeypatch.setenv("HOME", str(temp_dir / "home"))
        tdp = self._make_project(temp_dir, "ortak2", marker=False)
        sibling = tdp.parent / "important.txt"
        sibling.write_text("veri", encoding="utf-8")
        deleted, dir_deleted = delete_project(tdp)
        assert dir_deleted is False
        assert not tdp.exists()
        assert sibling.exists()
        assert tdp.parent.exists()
