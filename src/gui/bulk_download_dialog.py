"""Topluca tefsir indirme secim penceresi."""

from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QHBoxLayout, QLabel, QPushButton
)

from src.i18n import tr
from src.gui.widgets.tafsir_pin_list import TafsirPinListWidget


class BulkDownloadDialog(QDialog):
    """Indirilecek tefsirleri secme penceresi.

    Sabitlenmis tefsirler listenin en ustunde gosterilir ve varsayilan
    olarak secili gelir; diger tefsirler kaynaga gore gruplanir.
    """

    def __init__(self, tefsirs_config: dict, sources_config: dict,
                 parent=None):
        super().__init__(parent)
        self.setWindowTitle(tr.BULK_DOWNLOAD_TITLE)
        self.setMinimumSize(480, 480)

        self._selected_ids = []

        layout = QVBoxLayout(self)
        layout.addWidget(QLabel(tr.BULK_DOWNLOAD_SELECT))

        # Tefsir listesi: sabitliler ustte, kaynak gruplari altta
        self._list = TafsirPinListWidget(tefsirs_config, sources_config)
        layout.addWidget(self._list)

        # Sec / Kaldir butonlari
        select_layout = QHBoxLayout()
        select_all_btn = QPushButton(tr.BULK_DOWNLOAD_SELECT_ALL)
        select_all_btn.clicked.connect(self._list.select_all)
        deselect_all_btn = QPushButton(tr.BULK_DOWNLOAD_DESELECT_ALL)
        deselect_all_btn.clicked.connect(self._list.deselect_all)
        select_layout.addWidget(select_all_btn)
        select_layout.addWidget(deselect_all_btn)
        select_layout.addStretch()
        layout.addLayout(select_layout)

        # Tamam / Iptal
        btn_layout = QHBoxLayout()
        btn_layout.addStretch()
        ok_btn = QPushButton(tr.BTN_OK)
        ok_btn.clicked.connect(self._on_accept)
        cancel_btn = QPushButton(tr.BTN_CANCEL)
        cancel_btn.clicked.connect(self.reject)
        btn_layout.addWidget(ok_btn)
        btn_layout.addWidget(cancel_btn)
        layout.addLayout(btn_layout)

    def _on_accept(self):
        self._selected_ids = self._list.get_selected_ordered()
        self.accept()

    def get_selected_ids(self) -> list:
        """Secilen tefsir ID'lerini dondur."""
        return self._selected_ids
