"""Tefsir ekle/çıkar dialogu."""

from PyQt6.QtCore import Qt
from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QHBoxLayout,
    QPushButton
)

from src.gui.widgets.tafsir_pin_list import TafsirPinListWidget
from src.i18n import tr


class TafsirManagerDialog(QDialog):
    """Tefsir ekle/çıkar dialogu."""

    def __init__(self, tefsirs_config: dict, current_tafsirs: list,
                 tafsir_order: list = None, sources_config: dict = None,
                 parent=None):
        super().__init__(parent)
        self.setWindowTitle(tr.MANAGER_TAFSIR_TITLE)
        self.setMinimumSize(500, 400)

        self._tefsirs_config = tefsirs_config
        self._current = set(current_tafsirs)
        self._tafsir_order = tafsir_order or list(current_tafsirs)
        self._sources_config = sources_config or {}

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

        # Tefsir listesi — pin + checkbox destekli
        self._pin_list = TafsirPinListWidget(
            tefsirs_config, self._sources_config,
            current_selected=self._current
        )
        self.tafsir_list = self._pin_list.list_widget
        layout.addWidget(self._pin_list)

        # Sıralama butonları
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

    def _is_separator(self, item) -> bool:
        return item is not None and item.data(Qt.ItemDataRole.UserRole) is None

    def _select_all(self):
        self._pin_list.select_all()

    def _deselect_all(self):
        self._pin_list.deselect_all()

    def _move_up(self):
        row = self.tafsir_list.currentRow()
        if row <= 0:
            return
        prev_row = row - 1
        if self._is_separator(self.tafsir_list.item(prev_row)):
            prev_row -= 1
        if prev_row < 0:
            return
        item = self.tafsir_list.takeItem(row)
        self.tafsir_list.insertItem(prev_row, item)
        self.tafsir_list.setCurrentRow(prev_row)

    def _move_down(self):
        row = self.tafsir_list.currentRow()
        count = self.tafsir_list.count()
        if row >= count - 1:
            return
        next_row = row + 1
        if self._is_separator(self.tafsir_list.item(next_row)):
            next_row += 1
        if next_row >= count:
            return
        item = self.tafsir_list.takeItem(row)
        self.tafsir_list.insertItem(next_row, item)
        self.tafsir_list.setCurrentRow(next_row)

    def get_selected(self) -> list:
        """Seçili tefsir ID'lerini döndür.

        Mevcut aktif tefsirler kendi sıralarını korur, yeni eklenenler sona gelir.
        """
        checked = self._pin_list.get_selected_ordered()
        checked_set = set(checked)

        # Mevcut sırayı koru, hâlâ seçili olanları al
        result = [tid for tid in self._tafsir_order if tid in checked_set]
        # Yeni eklenenler (listede göründükleri sırayla) ekle
        existing = set(result)
        for tid in checked:
            if tid not in existing:
                result.append(tid)
        return result

    def get_added(self) -> list:
        """Yeni eklenen tefsir ID'lerini döndür."""
        selected = set(self.get_selected())
        return list(selected - self._current)

    def get_removed(self) -> list:
        """Çıkarılan tefsir ID'lerini döndür."""
        selected = set(self.get_selected())
        return list(self._current - selected)
