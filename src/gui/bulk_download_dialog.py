"""Topluca tefsir indirme secim penceresi."""

from PyQt6.QtCore import Qt
from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QHBoxLayout, QLabel,
    QListWidget, QListWidgetItem, QPushButton
)

from src.i18n import tr


class BulkDownloadDialog(QDialog):
    """Indirilecek tefsirleri secme penceresi."""

    def __init__(self, tefsirs_config: dict, parent=None):
        super().__init__(parent)
        self.setWindowTitle(tr.BULK_DOWNLOAD_TITLE)
        self.setMinimumSize(400, 400)

        self._tefsirs_config = tefsirs_config
        self._selected_ids = []

        layout = QVBoxLayout(self)
        layout.addWidget(QLabel(tr.BULK_DOWNLOAD_SELECT))

        # Tefsir listesi (checkable)
        self._list = QListWidget()
        for tid, info in tefsirs_config.items():
            item = QListWidgetItem(info.get("name", tid))
            item.setData(Qt.ItemDataRole.UserRole, tid)
            item.setCheckState(Qt.CheckState.Unchecked)
            self._list.addItem(item)
        layout.addWidget(self._list)

        # Sec / Kaldir butonlari
        select_layout = QHBoxLayout()
        select_all_btn = QPushButton(tr.BULK_DOWNLOAD_SELECT_ALL)
        select_all_btn.clicked.connect(self._select_all)
        deselect_all_btn = QPushButton(tr.BULK_DOWNLOAD_DESELECT_ALL)
        deselect_all_btn.clicked.connect(self._deselect_all)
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

    def _select_all(self):
        for i in range(self._list.count()):
            self._list.item(i).setCheckState(Qt.CheckState.Checked)

    def _deselect_all(self):
        for i in range(self._list.count()):
            self._list.item(i).setCheckState(Qt.CheckState.Unchecked)

    def _on_accept(self):
        self._selected_ids = []
        for i in range(self._list.count()):
            item = self._list.item(i)
            if item.checkState() == Qt.CheckState.Checked:
                self._selected_ids.append(
                    item.data(Qt.ItemDataRole.UserRole)
                )
        self.accept()

    def get_selected_ids(self) -> list:
        """Secilen tefsir ID'lerini dondur."""
        return self._selected_ids
