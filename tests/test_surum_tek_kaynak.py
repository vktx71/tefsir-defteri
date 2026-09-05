"""Uygulama ici surum paket surumuyle ayni olmali."""

from src import __version__
from src.i18n import tr


def test_hakkinda_surumu_paket_surumu():
    assert tr.APP_VERSION == __version__
