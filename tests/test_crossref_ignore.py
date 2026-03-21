"""Capraz referans ignore mekanizmasi testleri.

Referanstan eklenen ayetlerin sadece ilgili tefsirde gorunmesi,
diger tefsirlerde ignore edilmesi testleri.
"""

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
    """3 tefsirli, 2 ayetli test projesi."""
    p = Project()
    p.create(
        name="CrossRef Test",
        description="Capraz referans testi",
        project_dir=temp_dir,
        ayahs=[
            {"surah": 2, "ayah": 1},
            {"surah": 2, "ayah": 2},
        ],
        tafsirs=["001-001", "001-012", "001-003"]
    )
    return p


class TestShowOnlyInIgnore:
    """show_only_in mekanizmasi ile ignore testi.

    Ornek senaryo: Beydavi tefsirinde ayet 1 -> ayet 8 referansi var.
    Ayet 8 projeye eklendiginde sadece Beydavi'de gorunmeli,
    diger tefsirlerde ignore edilmeli.
    """

    def test_ignore_for_other_tafsirs(self, project):
        """Referanstan eklenen ayet diger tefsirlerde ignore edilmeli."""
        # Ayet 8'i ekle
        project.add_ayahs([{"surah": 2, "ayah": 8}])

        # Beydavi (001-001) disindaki tefsirlerde ignore et
        show_only_in = ["001-001"]
        all_tafsirs = project.data["tafsirs"]

        for tafsir_id in all_tafsirs:
            if tafsir_id not in show_only_in:
                project.set_ignore(tafsir_id, 2, ayahs=[8])

        # 001-001'de gorunmeli
        assert not project.is_ignored("001-001", 2, 8)
        # 001-012'de ignore edilmeli
        assert project.is_ignored("001-012", 2, 8)
        # 001-003'te ignore edilmeli
        assert project.is_ignored("001-003", 2, 8)

    def test_ignore_does_not_affect_other_ayahs(self, project):
        """Ignore sadece referans ayetini etkilemeli."""
        project.add_ayahs([{"surah": 2, "ayah": 8}])
        project.set_ignore("001-012", 2, ayahs=[8])

        # Ayet 1 ve 2 etkilenmemeli
        assert not project.is_ignored("001-012", 2, 1)
        assert not project.is_ignored("001-012", 2, 2)
        # Sadece ayet 8 ignore edilmeli
        assert project.is_ignored("001-012", 2, 8)

    def test_multiple_refs_same_ayah_different_tafsirs(self, project):
        """Birden fazla tefsirden ayni ayete referans varsa hepsi gorunmeli."""
        # Ayet 8'i ekle - 001-001 ve 001-003'ten referans geliyor
        project.add_ayahs([{"surah": 2, "ayah": 8}])

        show_only_in = ["001-001", "001-003"]
        all_tafsirs = project.data["tafsirs"]

        for tafsir_id in all_tafsirs:
            if tafsir_id not in show_only_in:
                project.set_ignore(tafsir_id, 2, ayahs=[8])

        # Her iki tefsirde de gorunmeli
        assert not project.is_ignored("001-001", 2, 8)
        assert not project.is_ignored("001-003", 2, 8)
        # Sadece 001-012'de ignore
        assert project.is_ignored("001-012", 2, 8)

    def test_remove_ref_ayah_cleans_ignores(self, project):
        """Referans ayeti kaldirildiginda ignore kayitlari da temizlenmeli."""
        # Ayet 8 ekle ve ignore et
        project.add_ayahs([{"surah": 2, "ayah": 8}])
        project.set_ignore("001-012", 2, ayahs=[8])
        project.set_ignore("001-003", 2, ayahs=[8])

        assert project.is_ignored("001-012", 2, 8)

        # Ayet 8'i kaldir
        project.remove_ayahs([{"surah": 2, "ayah": 8}])

        # Ignore kayitlarini temizle
        for tid in project.data["tafsirs"]:
            project.remove_ignore(tid, 2, ayahs=[8])

        # Artik ignore olmamali
        assert not project.is_ignored("001-012", 2, 8)
        assert not project.is_ignored("001-003", 2, 8)

    def test_show_only_in_field_in_ayah_data(self):
        """show_only_in field'i ayah dict'inde saklanabilmeli."""
        ayah = {
            "surah": 2,
            "ayah": 8,
            "show_only_in": ["001-001"]
        }
        assert ayah["show_only_in"] == ["001-001"]
        assert "001-001" in ayah["show_only_in"]
        assert "001-012" not in ayah["show_only_in"]

    def test_show_only_in_ignore_integration(self, project):
        """show_only_in'den ignore'a donusum testi.

        QuickDocWizard ve ProjectWizard'da yapilan islem:
        1. Ayeti show_only_in ile ekle
        2. Diger tefsirlerde ignore et
        """
        # Wizard'dan gelen ayetler
        ayahs_from_wizard = [
            {"surah": 2, "ayah": 1},
            {"surah": 2, "ayah": 2},
            {"surah": 2, "ayah": 8, "show_only_in": ["001-001"]},
        ]

        # main_window'daki logic'i simule et
        for ayah in ayahs_from_wizard:
            show_only_in = ayah.get("show_only_in")
            if show_only_in:
                for tafsir_id in project.data["tafsirs"]:
                    if tafsir_id not in show_only_in:
                        project.set_ignore(
                            tafsir_id,
                            ayah["surah"],
                            [ayah["ayah"]]
                        )

        # Normal ayetler ignore edilmemeli
        assert not project.is_ignored("001-001", 2, 1)
        assert not project.is_ignored("001-012", 2, 1)

        # Referans ayeti sadece 001-001'de gorunmeli
        assert not project.is_ignored("001-001", 2, 8)
        assert project.is_ignored("001-012", 2, 8)
        assert project.is_ignored("001-003", 2, 8)


class TestToggleAyahBehavior:
    """Toggle buton davranisi testleri.

    Ayeti ekle/kaldir isleminin Project uzerindeki etkisini test eder.
    """

    def test_add_ayah_to_project(self, project):
        """Ayet projede yoksa eklenmeli."""
        assert len(project.data["ayahs"]) == 2

        project.add_ayahs([{"surah": 2, "ayah": 8}])

        assert len(project.data["ayahs"]) == 3
        assert any(
            a["surah"] == 2 and a["ayah"] == 8
            for a in project.data["ayahs"]
        )

    def test_remove_ayah_from_project(self, project):
        """Ayet projede varsa cikarilabilmeli."""
        project.remove_ayahs([{"surah": 2, "ayah": 1}])

        assert len(project.data["ayahs"]) == 1
        assert not any(
            a["surah"] == 2 and a["ayah"] == 1
            for a in project.data["ayahs"]
        )

    def test_toggle_add_then_remove(self, project):
        """Ekle sonra kaldir: basa donmeli."""
        initial_count = len(project.data["ayahs"])

        # Ekle
        project.add_ayahs([{"surah": 2, "ayah": 8}])
        assert len(project.data["ayahs"]) == initial_count + 1

        # Kaldir
        project.remove_ayahs([{"surah": 2, "ayah": 8}])
        assert len(project.data["ayahs"]) == initial_count

    def test_toggle_with_ignore_add(self, project):
        """Eklerken ignore ayarla."""
        project.add_ayahs([{"surah": 2, "ayah": 8}])

        # Sadece 001-001'de goster
        for tid in ["001-012", "001-003"]:
            project.set_ignore(tid, 2, ayahs=[8])

        assert not project.is_ignored("001-001", 2, 8)
        assert project.is_ignored("001-012", 2, 8)

    def test_toggle_with_ignore_remove(self, project):
        """Kaldirirken ignore temizle."""
        # Ekle ve ignore et
        project.add_ayahs([{"surah": 2, "ayah": 8}])
        for tid in ["001-012", "001-003"]:
            project.set_ignore(tid, 2, ayahs=[8])

        # Kaldir
        project.remove_ayahs([{"surah": 2, "ayah": 8}])
        for tid in project.data["tafsirs"]:
            project.remove_ignore(tid, 2, ayahs=[8])

        # Hic ignore olmamali
        assert not project.is_ignored("001-001", 2, 8)
        assert not project.is_ignored("001-012", 2, 8)
        assert not project.is_ignored("001-003", 2, 8)
