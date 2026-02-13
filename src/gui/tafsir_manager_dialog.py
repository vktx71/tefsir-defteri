"""Tefsir ekle/cikar dialogu."""

from PyQt6.QtCore import Qt
from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QHBoxLayout,
    QListWidget, QListWidgetItem,
    QPushButton
)

from src.i18n import tr


class TafsirManagerDialog(QDialog):
    """Tefsir ekle/cikar dialogu."""

    def __init__(self, tefsirs_config: dict, current_tafsirs: list,
                 tafsir_order: list = None, parent=None):
        super().__init__(parent)
        self.setWindowTitle(tr.MANAGER_TAFSIR_TITLE)
        self.setMinimumSize(500, 400)

        self._tefsirs_config = tefsirs_config
        self._current = set(current_tafsirs)
        self._tafsir_order = tafsir_order or list(current_tafsirs)

        layout = QVBoxLayout(self)

        # Butonlar
        btn_layout = QHBoxLayout()
        select_all = QPushButton(tr.WIZARD_SELECT_ALL)
        select_all.clicked.connect(self._select_all)
        deselect_all = QPushButton(tr.WIZARD_DESELECT_ALL)
        deselect_all.clicked.connect(self._deselect_all)
        btn_layout.addWidget(select_all)
        btn_layout.addWidget(deselect_all)
        btn_layout.addStretch()
        layout.addLayout(btn_layout)

        # Tefsir listesi
        self.tafsir_list = QListWidget()

        # Once mevcut siradaki tefsirleri ekle
        added_ids = set()
        for tid in self._tafsir_order:
            if tid in tefsirs_config:
                info = tefsirs_config[tid]
                item = QListWidgetItem(
                    f"{info['name']} ({info.get('author', '')})"
                )
                item.setCheckState(Qt.CheckState.Checked)
                item.setData(Qt.ItemDataRole.UserRole, tid)
                self.tafsir_list.addItem(item)
                added_ids.add(tid)

        # Sonra diger tefsirleri ekle
        for tid, info in sorted(tefsirs_config.items()):
            if tid not in added_ids:
                item = QListWidgetItem(
                    f"{info['name']} ({info.get('author', '')})"
                )
                item.setCheckState(Qt.CheckState.Unchecked)
                item.setData(Qt.ItemDataRole.UserRole, tid)
                self.tafsir_list.addItem(item)

        layout.addWidget(self.tafsir_list)

        # Siralama butonlari
        order_layout = QHBoxLayout()
        order_layout.addStretch()
        up_btn = QPushButton(tr.BTN_UP)
        up_btn.clicked.connect(self._move_up)
        down_btn = QPushButton(tr.BTN_DOWN)
        down_btn.clicked.connect(self._move_down)
        order_layout.addWidget(up_btn)
        order_layout.addWidget(down_btn)
        layout.addLayout(order_layout)

        # OK/Cancel
        ok_layout = QHBoxLayout()
        ok_layout.addStretch()
        ok_btn = QPushButton(tr.BTN_OK)
        ok_btn.clicked.connect(self.accept)
        cancel_btn = QPushButton(tr.BTN_CANCEL)
        cancel_btn.clicked.connect(self.reject)
        ok_layout.addWidget(ok_btn)
        ok_layout.addWidget(cancel_btn)
        layout.addLayout(ok_layout)

    def _select_all(self):
        for i in range(self.tafsir_list.count()):
            self.tafsir_list.item(i).setCheckState(Qt.CheckState.Checked)

    def _deselect_all(self):
        for i in range(self.tafsir_list.count()):
            self.tafsir_list.item(i).setCheckState(Qt.CheckState.Unchecked)

    def _move_up(self):
        """Secili tefsiri yukari tasi."""
        row = self.tafsir_list.currentRow()
        if row > 0:
            item = self.tafsir_list.takeItem(row)
            self.tafsir_list.insertItem(row - 1, item)
            self.tafsir_list.setCurrentRow(row - 1)

    def _move_down(self):
        """Secili tefsiri asagi tasi."""
        row = self.tafsir_list.currentRow()
        if row < self.tafsir_list.count() - 1:
            item = self.tafsir_list.takeItem(row)
            self.tafsir_list.insertItem(row + 1, item)
            self.tafsir_list.setCurrentRow(row + 1)

    def get_selected(self) -> list:
        """Secili tefsir ID'lerini dondur."""
        result = []
        for i in range(self.tafsir_list.count()):
            item = self.tafsir_list.item(i)
            if item.checkState() == Qt.CheckState.Checked:
                result.append(item.data(Qt.ItemDataRole.UserRole))
        return result

    def get_added(self) -> list:
        """Yeni eklenen tefsir ID'lerini dondur."""
        selected = set(self.get_selected())
        return list(selected - self._current)

    def get_removed(self) -> list:
        """Cikarilan tefsir ID'lerini dondur."""
        selected = set(self.get_selected())
        return list(self._current - selected)
