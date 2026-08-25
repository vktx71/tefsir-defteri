"""Testlerin gercek ev dizinine dokunmadigini dogrular.

Yalitim conftest.py icindeki autouse fixture ile saglanir. Bozulursa
bunu, bir kullanicinin ayarlari test kosusuyla silinerek degil, burada
ogrenmek isteriz.
"""

import os
from pathlib import Path


class TestOrtamYalitimi:

    def test_ayar_dizini_gecici_evin_altinda(self, yalitilmis_ortam):
        from src.utils.file_utils import get_config_dir

        assert Path(yalitilmis_ortam) in get_config_dir().parents

    def test_veri_ve_onbellek_dizinleri_gecici_evin_altinda(
        self, yalitilmis_ortam
    ):
        from src.utils.file_utils import get_data_dir, get_default_project_dir

        ev = Path(yalitilmis_ortam)
        assert ev in get_data_dir().parents
        assert ev in get_default_project_dir().parents

    def test_xdg_degiskenleri_temizlenmis(self):
        """Tanimli bir XDG degiskeni yalitimi delip gecer."""
        from tests.conftest import XDG_DEGISKENLERI

        for ad in XDG_DEGISKENLERI:
            assert ad not in os.environ, f"{ad} temizlenmemis"
