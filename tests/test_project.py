"""Proje yonetimi testleri."""

import json
import tempfile
from pathlib import Path

import pytest

from src.core.project import Project


@pytest.fixture
def temp_dir():
    with tempfile.TemporaryDirectory() as d:
        yield Path(d)


@pytest.fixture
def project(temp_dir):
    p = Project()
    p.create(
        name="Test Projesi",
        description="Test aciklamasi",
        project_dir=temp_dir,
        ayahs=[
            {"surah": 1, "ayah": 1},
            {"surah": 1, "ayah": 2},
        ],
        tafsirs=["001-001", "001-012"]
    )
    return p


class TestProjectCreate:
    def test_create_project(self, temp_dir):
        p = Project()
        tdp_path = p.create(
            name="Fatiha",
            description="Test",
            project_dir=temp_dir,
        )
        assert tdp_path.exists()
        assert p.is_open
        assert p.name == "Fatiha"

    def test_create_project_dir_structure(self, temp_dir):
        p = Project()
        p.create(name="Test", description="", project_dir=temp_dir)
        project_dir = temp_dir / "Test"
        assert project_dir.exists()
        assert (project_dir / "exports").exists()

    def test_create_tdp_content(self, temp_dir):
        p = Project()
        p.create(
            name="Test",
            description="Aciklama",
            project_dir=temp_dir,
            grouping_mode="ayah_based",
            ayahs=[{"surah": 1, "ayah": 1}],
            tafsirs=["001-001"]
        )
        with open(p.path, "r", encoding="utf-8") as f:
            data = json.load(f)
        assert data["name"] == "Test"
        assert data["grouping_mode"] == "ayah_based"
        assert len(data["ayahs"]) == 1
        assert len(data["tafsirs"]) == 1


class TestProjectOpen:
    def test_open_project(self, project):
        path = project.path
        project.close()

        p2 = Project()
        p2.open(path)
        assert p2.is_open
        assert p2.name == "Test Projesi"

    def test_open_nonexistent(self):
        p = Project()
        with pytest.raises(FileNotFoundError):
            p.open(Path("/nonexistent/path.tdp"))


class TestProjectSave:
    def test_save_updates_timestamp(self, project):
        old_time = project.data["updated_at"]
        project.data["name"] = "Degistirildi"
        project.save()

        with open(project.path, "r", encoding="utf-8") as f:
            data = json.load(f)
        assert data["name"] == "Degistirildi"
        assert data["updated_at"] != old_time


class TestAyahManagement:
    def test_add_ayahs(self, project):
        project.add_ayahs([
            {"surah": 1, "ayah": 3},
            {"surah": 1, "ayah": 4}
        ])
        assert len(project.data["ayahs"]) == 4
        assert project.modified

    def test_add_duplicate_ayahs(self, project):
        project.add_ayahs([{"surah": 1, "ayah": 1}])
        assert len(project.data["ayahs"]) == 2

    def test_remove_ayahs(self, project):
        project.remove_ayahs([{"surah": 1, "ayah": 1}])
        assert len(project.data["ayahs"]) == 1
        assert project.data["ayahs"][0]["ayah"] == 2


class TestTafsirManagement:
    def test_add_tafsirs(self, project):
        project.add_tafsirs(["001-002"])
        assert "001-002" in project.data["tafsirs"]
        assert "001-002" in project.data["tafsir_order"]

    def test_add_duplicate_tafsirs(self, project):
        project.add_tafsirs(["001-001"])
        assert project.data["tafsirs"].count("001-001") == 1

    def test_remove_tafsirs(self, project):
        project.remove_tafsirs(["001-001"])
        assert "001-001" not in project.data["tafsirs"]
        assert "001-001" not in project.data["tafsir_order"]


class TestIgnores:
    def test_set_ignore_ayahs(self, project):
        project.set_ignore("001-001", 1, ayahs=[1, 2])
        assert project.is_ignored("001-001", 1, 1)
        assert project.is_ignored("001-001", 1, 2)
        assert not project.is_ignored("001-001", 1, 3)

    def test_set_ignore_whole_surah(self, project):
        project.set_ignore("001-001", 108, whole_surah=True)
        assert project.is_ignored("001-001", 108, 1)
        assert project.is_ignored("001-001", 108, 2)
        assert project.is_ignored("001-001", 108, 3)

    def test_remove_ignore(self, project):
        project.set_ignore("001-001", 1, ayahs=[1, 2])
        project.remove_ignore("001-001", 1, ayahs=[1])
        assert not project.is_ignored("001-001", 1, 1)
        assert project.is_ignored("001-001", 1, 2)

    def test_remove_all_ignores_for_surah(self, project):
        project.set_ignore("001-001", 1, ayahs=[1, 2])
        project.remove_ignore("001-001", 1)
        assert not project.is_ignored("001-001", 1, 1)
        assert not project.is_ignored("001-001", 1, 2)

    def test_is_not_ignored(self, project):
        assert not project.is_ignored("001-001", 1, 1)

    def test_remove_tafsir_cleans_ignores(self, project):
        project.set_ignore("001-001", 1, ayahs=[1])
        project.remove_tafsirs(["001-001"])
        assert "001-001" not in project.data["ignores"]


class TestGroupingMode:
    def test_set_grouping_mode(self, project):
        project.set_grouping_mode("ayah_based")
        assert project.data["grouping_mode"] == "ayah_based"

    def test_invalid_grouping_mode(self, project):
        project.set_grouping_mode("invalid")
        assert project.data["grouping_mode"] == "tafsir_based"


class TestExportSettings:
    def test_get_export_settings(self, project):
        settings = project.get_export_settings("epub")
        assert "include_cover" in settings

    def test_set_export_settings(self, project):
        project.set_export_settings("pdf", {"font_size": 14})
        assert project.data["export_settings"]["pdf"]["font_size"] == 14
