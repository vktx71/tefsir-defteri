"""Ayet ekle/çıkar dialogu."""

from PyQt6.QtCore import Qt
from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QHBoxLayout,
    QComboBox, QListWidget, QListWidgetItem,
    QPushButton, QLabel, QGroupBox
)

from src.i18n import tr
from src.gui.a11y import buddy_label, accessible_text


class AyahManagerDialog(QDialog):
    """Ayet ekle/çıkar dialogu."""

    def __init__(self, surahs_config: list, current_ayahs: list,
                 ignores: dict = None, tefsirs_config: dict = None,
                 parent=None):
        super().__init__(parent)
        self.setWindowTitle(tr.MANAGER_AYAH_TITLE)
        self.setMinimumSize(600, 500)

        self._surahs = surahs_config
        self._current_ayahs = list(current_ayahs)
        self._ignores = ignores or {}
        self._tefsirs_config = tefsirs_config or {}
        self._removed_ignores = []  # Geri alınan yoksaymalar

        layout = QVBoxLayout(self)

        # Süre seçimi
        surah_layout = QHBoxLayout()
        self.surah_combo = QComboBox()
        surah_layout.addWidget(buddy_label(tr.WIZARD_SELECT_SURAH, self.surah_combo))
        for s in surahs_config:
            self.surah_combo.addItem(f"{s['no']}. {s['name']}", s)
        self.surah_combo.currentIndexChanged.connect(
            self._on_surah_changed
        )
        surah_layout.addWidget(self.surah_combo, 1)
        layout.addLayout(surah_layout)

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

        # Ayet listesi
        self.ayah_list = QListWidget()
        layout.addWidget(self.ayah_list)

        # Yoksayilan ayetler
        ignore_group = QGroupBox(tr.MANAGER_IGNORED_AYAHS)
        ignore_layout = QVBoxLayout()
        self.ignore_list = QListWidget()
        ignore_layout.addWidget(self.ignore_list)

        ignore_btn_layout = QHBoxLayout()
        ignore_select_all = QPushButton(tr.WIZARD_SELECT_ALL)
        ignore_select_all.clicked.connect(self._select_all_ignored)
        ignore_deselect_all = QPushButton(tr.WIZARD_DESELECT_ALL)
        ignore_deselect_all.clicked.connect(self._deselect_all_ignored)
        restore_btn = QPushButton(tr.MANAGER_RESTORE)
        restore_btn.clicked.connect(self._restore_ignored)
        ignore_btn_layout.addWidget(ignore_select_all)
        ignore_btn_layout.addWidget(ignore_deselect_all)
        ignore_btn_layout.addStretch()
        ignore_btn_layout.addWidget(restore_btn)
        ignore_layout.addLayout(ignore_btn_layout)

        ignore_group.setLayout(ignore_layout)
        layout.addWidget(ignore_group)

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

        # İlk süreyi göster
        if surahs_config:
            self._on_surah_changed(0)

    def _on_surah_changed(self, index: int):
        """Süre değiştiğinde ayet listesini güncelle."""
        # Önceki sürenin seçimlerini kaydet
        self._save_current_selections()

        self.ayah_list.clear()
        self.ignore_list.clear()

        data = self.surah_combo.currentData()
        if not data:
            return

        surah_no = data["no"]
        ayah_count = data["ayah_count"]

        for i in range(1, ayah_count + 1):
            item = QListWidgetItem(f"Ayet {i}")
            item.setData(Qt.ItemDataRole.UserRole, {
                "surah": surah_no, "ayah": i
            })

            is_selected = any(
                a["surah"] == surah_no and a["ayah"] == i
                for a in self._current_ayahs
            )
            item.setCheckState(
                Qt.CheckState.Checked
                if is_selected
                else Qt.CheckState.Unchecked
            )
            self.ayah_list.addItem(item)

        # Yoksayılan ayetleri göster
        for tafsir_id, surah_ignores in self._ignores.items():
            surah_key = str(surah_no)
            if surah_key in surah_ignores:
                value = surah_ignores[surah_key]
                tafsir_name = self._tefsirs_config.get(
                    tafsir_id, {}
                ).get("name", tafsir_id)

                if value == "*":
                    ignore_item = QListWidgetItem(
                        f"Tum sure - {tafsir_name}"
                    )
                    ignore_item.setData(Qt.ItemDataRole.UserRole, {
                        "tafsir_id": tafsir_id,
                        "surah": surah_no,
                        "type": "whole"
                    })
                    ignore_item.setCheckState(Qt.CheckState.Unchecked)
                    self.ignore_list.addItem(ignore_item)
                elif isinstance(value, list):
                    for ayah_str in value:
                        ignore_item = QListWidgetItem(
                            f"Ayet {ayah_str} - {tafsir_name}"
                        )
                        ignore_item.setData(Qt.ItemDataRole.UserRole, {
                            "tafsir_id": tafsir_id,
                            "surah": surah_no,
                            "ayah": int(ayah_str),
                            "type": "ayah"
                        })
                        ignore_item.setCheckState(Qt.CheckState.Unchecked)
                        self.ignore_list.addItem(ignore_item)

    def _select_all(self):
        for i in range(self.ayah_list.count()):
            self.ayah_list.item(i).setCheckState(Qt.CheckState.Checked)

    def _deselect_all(self):
        for i in range(self.ayah_list.count()):
            self.ayah_list.item(i).setCheckState(Qt.CheckState.Unchecked)

    def _select_all_ignored(self):
        """Tüm yoksayılan ayetleri seç."""
        for i in range(self.ignore_list.count()):
            self.ignore_list.item(i).setCheckState(Qt.CheckState.Checked)

    def _deselect_all_ignored(self):
        """Tüm yoksayılan ayetlerin seçimini kaldır."""
        for i in range(self.ignore_list.count()):
            self.ignore_list.item(i).setCheckState(Qt.CheckState.Unchecked)

    def _restore_ignored(self):
        """İşaretli yoksaymaları toplu geri al."""
        to_remove = []
        for i in range(self.ignore_list.count()):
            item = self.ignore_list.item(i)
            if item.checkState() == Qt.CheckState.Checked:
                data = item.data(Qt.ItemDataRole.UserRole)
                if data:
                    self._removed_ignores.append(data)
                to_remove.append(i)

        # Sondan başa sil (indeks kayması olmasın)
        for i in reversed(to_remove):
            self.ignore_list.takeItem(i)

    def _save_current_selections(self):
        """Mevcut sürenin seçimlerini _current_ayahs'a kaydet."""
        if self.ayah_list.count() == 0:
            return

        # İlk item'dan süre numarasını al
        first_item = self.ayah_list.item(0)
        if not first_item:
            return
        first_data = first_item.data(Qt.ItemDataRole.UserRole)
        if not first_data:
            return
        current_surah = first_data["surah"]

        # Bu süredeki seçimleri kaldır
        self._current_ayahs = [
            a for a in self._current_ayahs
            if a["surah"] != current_surah
        ]

        # Yeni seçimleri ekle
        for i in range(self.ayah_list.count()):
            item = self.ayah_list.item(i)
            if item.checkState() == Qt.CheckState.Checked:
                data = item.data(Qt.ItemDataRole.UserRole)
                if data:
                    self._current_ayahs.append(data)

    def get_selected_ayahs(self) -> list:
        """Seçili ayetleri döndür."""
        # Önce mevcut sürenin seçimlerini kaydet
        self._save_current_selections()

        # Sıralayarak döndür
        return sorted(
            self._current_ayahs,
            key=lambda a: (a["surah"], a["ayah"])
        )

    def get_removed_ignores(self) -> list:
        """Geri alınan yoksaymaları döndür."""
        return self._removed_ignores
