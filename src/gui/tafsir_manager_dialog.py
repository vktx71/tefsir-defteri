"""Tefsir ekle/çıkar dialogu."""

from collections import OrderedDict

from PyQt6.QtCore import Qt
from PyQt6.QtGui import QFont, QColor, QBrush
from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QHBoxLayout,
    QListWidget, QListWidgetItem,
    QPushButton
)

from src.i18n import tr


_LANG_LABELS = {"tr": "Türkçe", "ar": "Arapça", "en": "İngilizce"}


def _tafsir_label(info: dict) -> str:
    """Tefsir için görüntü etiketi oluştur."""
    lang = info.get('language', '')
    lang_label = _LANG_LABELS.get(lang, lang)
    return f"{info['name']} ({info.get('author', '')}) [{lang_label}]"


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

        # Tefsir listesi
        self.tafsir_list = QListWidget()
        self._build_list(tefsirs_config)
        layout.addWidget(self.tafsir_list)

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

    def _make_separator(self, label: str) -> QListWidgetItem:
        """Kaynak ayracı öğesi oluştur."""
        sep = QListWidgetItem(label)
        sep.setFlags(Qt.ItemFlag.NoItemFlags)
        sep.setData(Qt.ItemDataRole.UserRole, None)
        font = QFont()
        font.setBold(True)
        sep.setFont(font)
        sep.setForeground(QBrush(QColor("#888888")))
        return sep

    def _is_separator(self, item) -> bool:
        return item is not None and item.data(Qt.ItemDataRole.UserRole) is None

    def _build_list(self, tefsirs_config: dict):
        """Listeyi oluştur: aktif tefsirler, ardından kaynağa göre gruplanmış diğerleri."""
        # Aktif tefsirler (mevcut sırayla)
        added_ids = set()
        for tid in self._tafsir_order:
            if tid in tefsirs_config and tefsirs_config[tid] is not None:
                info = tefsirs_config[tid]
                item = QListWidgetItem(_tafsir_label(info))
                item.setCheckState(Qt.CheckState.Checked)
                item.setData(Qt.ItemDataRole.UserRole, tid)
                self.tafsir_list.addItem(item)
                added_ids.add(tid)

        # Kalan tefsirler kaynağa göre gruplandırılmış
        groups = OrderedDict()
        for tid, info in sorted(tefsirs_config.items()):
            if info is None or tid in added_ids:
                continue
            src_id = info['source_id']
            if src_id not in groups:
                groups[src_id] = []
            groups[src_id].append((tid, info))

        if not groups:
            return

        # Ayraç: "Diğer Tefsirler"
        self.tafsir_list.addItem(self._make_separator(tr.MANAGER_OTHER_TAFSIRS))

        for src_id, items in groups.items():
            src_name = self._sources_config.get(src_id, {}).get('name', f'Kaynak {src_id}')
            self.tafsir_list.addItem(self._make_separator(src_name))
            for tid, info in items:
                item = QListWidgetItem(f"  {_tafsir_label(info)}")
                item.setCheckState(Qt.CheckState.Unchecked)
                item.setData(Qt.ItemDataRole.UserRole, tid)
                self.tafsir_list.addItem(item)

    def _select_all(self):
        for i in range(self.tafsir_list.count()):
            item = self.tafsir_list.item(i)
            if not self._is_separator(item):
                item.setCheckState(Qt.CheckState.Checked)

    def _deselect_all(self):
        for i in range(self.tafsir_list.count()):
            item = self.tafsir_list.item(i)
            if not self._is_separator(item):
                item.setCheckState(Qt.CheckState.Unchecked)

    def _move_up(self):
        """Seçili tefsiri yukarı taşı."""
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
        """Seçili tefsiri aşağı taşı."""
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
        """Seçili tefsir ID'lerini döndür."""
        result = []
        for i in range(self.tafsir_list.count()):
            item = self.tafsir_list.item(i)
            tid = item.data(Qt.ItemDataRole.UserRole)
            if tid is not None and item.checkState() == Qt.CheckState.Checked:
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
