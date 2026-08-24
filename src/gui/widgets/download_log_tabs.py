"""Indirme kutugunu uc sekmede gosteren widget.

Indirme uc farkli sonuc uretir ve bunlar tek bir listede karisirsa
kullanici neyin neden eksik kaldigini goremez:

- indirilenler: icerigi alinmis ayet tefsirleri
- bulunamayanlar: kaynagin o ayet icin tefsiri yok, yeniden denemek
  sonucu degistirmez
- hatalar: aga, sunucuya ya da ayiklamaya takilanlar, yeniden denenebilir
"""

from PyQt6.QtWidgets import (
    QWidget, QVBoxLayout, QTabWidget, QListWidget, QLabel
)

from src.i18n import tr


class DownloadLogTabs(QWidget):
    """Indirilenler / bulunamayanlar / hatalar sekmeleri."""

    DONE = 0
    MISSING = 1
    ERRORS = 2

    def __init__(self, parent=None):
        super().__init__(parent)

        layout = QVBoxLayout(self)
        layout.setContentsMargins(0, 0, 0, 0)

        self.tabs = QTabWidget()
        layout.addWidget(self.tabs)

        self.done_list = self._add_tab(tr.DOWNLOAD_TAB_DONE, "")
        self.missing_list = self._add_tab(
            tr.DOWNLOAD_TAB_MISSING, tr.DOWNLOAD_MISSING_HINT
        )
        self.error_list = self._add_tab(
            tr.DOWNLOAD_TAB_ERRORS, tr.DOWNLOAD_ERRORS_HINT
        )

        self._refresh_titles()

    def _add_tab(self, title_template: str, hint: str) -> QListWidget:
        """Bir sekme olustur ve liste widget'ini dondur."""
        page = QWidget()
        page_layout = QVBoxLayout(page)
        page_layout.setContentsMargins(4, 4, 4, 4)

        if hint:
            hint_label = QLabel(hint)
            hint_label.setWordWrap(True)
            page_layout.addWidget(hint_label)

        listem = QListWidget()
        page_layout.addWidget(listem)

        self.tabs.addTab(page, title_template.format(0))
        return listem

    # -----------------------------------------------------------------
    # Kayit ekleme
    # -----------------------------------------------------------------

    def add_done(self, lines):
        self._append(self.done_list, lines)

    def add_missing(self, lines):
        self._append(self.missing_list, lines)

    def add_errors(self, lines):
        self._append(self.error_list, lines)

    def _append(self, listem: QListWidget, lines):
        if not lines:
            return
        for line in lines:
            listem.addItem(line)
        listem.scrollToBottom()
        self._refresh_titles()

    def clear(self):
        """Tum sekmeleri bosalt (sayfa yeniden acildiginda)."""
        self.done_list.clear()
        self.missing_list.clear()
        self.error_list.clear()
        self.tabs.setCurrentIndex(self.DONE)
        self._refresh_titles()

    def _refresh_titles(self):
        self.tabs.setTabText(
            self.DONE, tr.DOWNLOAD_TAB_DONE.format(self.done_list.count())
        )
        self.tabs.setTabText(
            self.MISSING,
            tr.DOWNLOAD_TAB_MISSING.format(self.missing_list.count())
        )
        self.tabs.setTabText(
            self.ERRORS,
            tr.DOWNLOAD_TAB_ERRORS.format(self.error_list.count())
        )

    # -----------------------------------------------------------------
    # Durum
    # -----------------------------------------------------------------

    def problem_count(self) -> int:
        """Bulunamayan ve hatalarin toplami."""
        return self.missing_list.count() + self.error_list.count()

    def show_first_problem(self):
        """Dolu olan ilk sorun sekmesine gec.

        Hatalar bulunamayanlardan once gelir: hata giderilebilir bir
        durumdur, bulunamayan degildir.
        """
        if self.error_list.count():
            self.tabs.setCurrentIndex(self.ERRORS)
        elif self.missing_list.count():
            self.tabs.setCurrentIndex(self.MISSING)
