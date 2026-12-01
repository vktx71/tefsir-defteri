"""Ekransiz GUI dumani testi (codex raporu bulgu 10).

Gelistirme ortaminin PyQt6 WebEngine calisma zamanini gercekten
sagladigini dogrular. Sistem kutuphaneleri eksikse testler atlanir,
boylece ortam eksikligi sessizce gecmez ama derlemeyi de kirmaz.
"""

import os

import pytest

os.environ.setdefault("QT_QPA_PLATFORM", "offscreen")

qtwebengine = pytest.importorskip(
    "PyQt6.QtWebEngineWidgets",
    reason="PyQt6 WebEngine calisma zamani bu ortamda yok",
    exc_type=ImportError
)


_UYGULAMA = []


@pytest.fixture(scope="module")
def qt_app():
    from PyQt6.QtWidgets import QApplication

    # argv bos birakilirsa Chromium'un base::CommandLine baslatmasi
    # "Argument list is empty" ile SIGABRT uretir; program adi zorunlu
    app = QApplication.instance() or QApplication(["tefsir-defteri-test"])
    # Modul bitince QApplication cop toplanirsa WebEngine yeniden
    # baslatilamaz ve sonraki modulde okuma paneli cokertir; canli tut
    _UYGULAMA.append(app)
    yield app


class TestWebEngineHardening:
    def test_web_engine_imports(self):
        assert hasattr(qtwebengine, "QWebEngineView")

    def test_reader_disables_javascript(self, qt_app):
        """Okuyucu panelinde etkin icerik kapali olmali."""
        from PyQt6.QtWebEngineCore import QWebEngineSettings

        from src.gui.reader_panel import WebReaderWidget

        widget = WebReaderWidget()
        settings = widget._web_view.settings()
        attr = QWebEngineSettings.WebAttribute

        assert settings.testAttribute(attr.JavascriptEnabled) is False
        assert settings.testAttribute(
            attr.LocalContentCanAccessFileUrls
        ) is False
        assert settings.testAttribute(
            attr.LocalContentCanAccessRemoteUrls
        ) is False
