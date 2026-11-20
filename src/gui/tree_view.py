"""Sol panel: Treeview ve toolbar."""

import json

from PyQt6.QtCore import Qt, QSize, pyqtSignal, QMimeData
from PyQt6.QtWidgets import (
    QWidget, QVBoxLayout, QHBoxLayout, QTreeWidget, QTreeWidgetItem,
    QToolBar, QMenu, QToolButton, QSizePolicy
)
from PyQt6.QtGui import QAction, QIcon, QActionGroup, QBrush, QColor, QDrag

from src.i18n import tr
from src.utils.text_utils import mezhep_label


class DraggableTreeWidget(QTreeWidget):
    """Yaprak dugumlerden surukleme destekli agac widget'i."""

    # Enter ya da Return ile secili oge etkinlestirildi. Ayet acmak
    # yalniz cift tiklamaya bagli oldugundan klavyeyle acilamiyordu.
    enter_pressed = pyqtSignal(object)

    def keyPressEvent(self, event):
        if event.key() in (Qt.Key.Key_Return, Qt.Key.Key_Enter):
            item = self.currentItem()
            if item is not None and item.childCount() == 0:
                self.enter_pressed.emit(item)
                event.accept()
                return
        super().keyPressEvent(event)

    def startDrag(self, supportedActions):
        item = self.currentItem()
        if not item or item.childCount() > 0:
            return

        data = item.data(0, Qt.ItemDataRole.UserRole)
        if not data or "tafsir_id" not in data:
            return

        surah = data.get("surah")
        ayah = data.get("ayah")
        tafsir_id = data.get("tafsir_id")
        if surah is None or ayah is None:
            return

        drag = QDrag(self)
        mime = QMimeData()
        payload = json.dumps({
            "surah": surah,
            "ayah": ayah,
            "tafsir_id": tafsir_id
        }).encode()
        mime.setData("application/x-tefsir-tree-item", payload)
        drag.setMimeData(mime)
        drag.exec(Qt.DropAction.CopyAction)


class TreeViewPanel(QWidget):
    """Sol panel: Tefsir/ayet agac yapisi ve toolbar."""

    item_double_clicked = pyqtSignal(int, int, str)  # surah, ayah, tafsir_id
    open_in_new_tab_requested = pyqtSignal(int, int, str)  # surah, ayah, tafsir_id
    remove_ayah_requested = pyqtSignal(int, int)  # surah, ayah
    remove_surah_requested = pyqtSignal(int)  # surah
    grouping_mode_changed = pyqtSignal(str)
    add_tafsir_requested = pyqtSignal()
    add_ayah_requested = pyqtSignal()
    ignore_surah_requested = pyqtSignal(str, int)  # tafsir_id, surah
    ignore_ayah_requested = pyqtSignal(str, int, int)  # tafsir_id, surah, ayah
    remove_tafsir_requested = pyqtSignal(str)  # tafsir_id
    view_source_requested = pyqtSignal(int, int, str)  # surah, ayah, tafsir_id
    redownload_requested = pyqtSignal(int, int, str)  # surah, ayah, tafsir_id
    ignore_ayah_except_requested = pyqtSignal(str, int, int)  # tafsir_id, surah, ayah

    def __init__(self, parent=None):
        super().__init__(parent)
        self._grouping_mode = "tafsir_based"
        self._project_data = None
        self._tefsirs_config = {}
        self._surahs_config = []
        self._sources_config = {}
        self._not_found_checker = None

        self._setup_ui()

    def _setup_ui(self):
        layout = QVBoxLayout(self)
        layout.setContentsMargins(0, 0, 0, 0)
        layout.setSpacing(0)

        # Toolbar
        toolbar_layout = QHBoxLayout()
        toolbar_layout.setContentsMargins(4, 4, 4, 4)
        toolbar_layout.setSpacing(4)

        # Sol taraf: Gruplama butonlari
        self._btn_tafsir_based = QToolButton()
        self._btn_tafsir_based.setText("📚")
        self._btn_tafsir_based.setToolTip(tr.TREE_GROUPING_TAFSIR)
        self._btn_tafsir_based.setAccessibleName(tr.TREE_GROUPING_TAFSIR)
        self._btn_tafsir_based.setCheckable(True)
        self._btn_tafsir_based.setChecked(True)
        self._btn_tafsir_based.clicked.connect(
            lambda: self._set_grouping("tafsir_based")
        )
        toolbar_layout.addWidget(self._btn_tafsir_based)

        self._btn_ayah_based = QToolButton()
        self._btn_ayah_based.setText("📜")
        self._btn_ayah_based.setToolTip(tr.TREE_GROUPING_AYAH)
        self._btn_ayah_based.setAccessibleName(tr.TREE_GROUPING_AYAH)
        self._btn_ayah_based.setCheckable(True)
        self._btn_ayah_based.clicked.connect(
            lambda: self._set_grouping("ayah_based")
        )
        toolbar_layout.addWidget(self._btn_ayah_based)

        # Spacer
        spacer = QWidget()
        spacer.setSizePolicy(
            QSizePolicy.Policy.Expanding, QSizePolicy.Policy.Preferred
        )
        toolbar_layout.addWidget(spacer)

        # Sag taraf: Ekle butonlari
        self._btn_add_ayah = QToolButton()
        self._btn_add_ayah.setText("🔖")
        self._btn_add_ayah.setToolTip(tr.TREE_ADD_AYAH)
        self._btn_add_ayah.setAccessibleName(tr.TREE_ADD_AYAH)
        self._btn_add_ayah.clicked.connect(self.add_ayah_requested.emit)
        toolbar_layout.addWidget(self._btn_add_ayah)

        self._btn_add_tafsir = QToolButton()
        self._btn_add_tafsir.setText("📖")
        self._btn_add_tafsir.setToolTip(tr.TREE_ADD_TAFSIR)
        self._btn_add_tafsir.setAccessibleName(tr.TREE_ADD_TAFSIR)
        self._btn_add_tafsir.clicked.connect(self.add_tafsir_requested.emit)
        toolbar_layout.addWidget(self._btn_add_tafsir)

        layout.addLayout(toolbar_layout)

        # Tree widget (suruklenebilir)
        self._tree = DraggableTreeWidget()
        self._tree.setHeaderHidden(True)
        self._tree.setDragEnabled(True)
        self._tree.setDragDropMode(
            QTreeWidget.DragDropMode.DragOnly
        )
        self._tree.setContextMenuPolicy(
            Qt.ContextMenuPolicy.CustomContextMenu
        )
        self._tree.customContextMenuRequested.connect(
            self._show_context_menu
        )
        self._tree.itemDoubleClicked.connect(self._on_item_double_clicked)
        self._tree.enter_pressed.connect(
            lambda item: self._on_item_double_clicked(item, 0)
        )

        layout.addWidget(self._tree)

    def set_config(self, tefsirs_config: dict, surahs_config: list,
                   sources_config: dict = None):
        """Yapilandirma verilerini ayarla."""
        self._tefsirs_config = tefsirs_config
        self._surahs_config = surahs_config
        self._sources_config = sources_config or {}

    def set_not_found_checker(self, checker):
        """Tefsir bulunamadi kontrol fonksiyonunu ayarla.

        checker: fn(tafsir_id, surah, ayah) -> bool
        """
        self._not_found_checker = checker

    def _get_item_key(self, item: QTreeWidgetItem) -> str:
        """Dugum icin benzersiz anahtar olustur."""
        data = item.data(0, Qt.ItemDataRole.UserRole)
        if not data:
            return ""
        parts = [data.get("type", "")]
        for k in ("tafsir_id", "surah", "ayah"):
            if k in data:
                parts.append(str(data[k]))
        return "|".join(parts)

    def _save_expanded_state(self) -> set:
        """Genisletilmis dugumlerin anahtarlarini kaydet."""
        expanded = set()

        def _collect(item):
            if item.isExpanded():
                key = self._get_item_key(item)
                if key:
                    expanded.add(key)
            for i in range(item.childCount()):
                _collect(item.child(i))

        for i in range(self._tree.topLevelItemCount()):
            _collect(self._tree.topLevelItem(i))
        return expanded

    def _restore_expanded_state(self, expanded: set):
        """Kaydedilmis genisletme durumunu geri yukle."""
        if not expanded:
            return

        def _apply(item):
            key = self._get_item_key(item)
            if key and key in expanded:
                item.setExpanded(True)
            for i in range(item.childCount()):
                _apply(item.child(i))

        for i in range(self._tree.topLevelItemCount()):
            _apply(self._tree.topLevelItem(i))

    def get_expanded_keys(self) -> list:
        """Genisletilmis dugumlerin anahtarlarini dondur (TDP kaydi icin)."""
        return sorted(self._save_expanded_state())

    def restore_expanded_keys(self, keys: list):
        """Kaydedilmis genisletme anahtarlarini geri yukle."""
        if keys:
            self._restore_expanded_state(set(keys))

    def update_tree(self, project_data: dict):
        """Agac yapisini guncelle."""
        # Genisletme durumunu kaydet
        expanded = self._save_expanded_state()

        self._project_data = project_data
        self._grouping_mode = project_data.get(
            "grouping_mode", "tafsir_based"
        )
        self._update_grouping_buttons()
        self._tree.clear()

        if self._grouping_mode == "tafsir_based":
            self._build_tafsir_based_tree()
        else:
            self._build_ayah_based_tree()

        # Genisletme durumunu geri yukle
        self._restore_expanded_state(expanded)

    def _get_surah_name(self, surah_no: int) -> str:
        """Sure adini getir."""
        for s in self._surahs_config:
            if s["no"] == surah_no:
                return s["name"]
        return f"Sure {surah_no}"

    def _build_tafsir_based_tree(self):
        """Tefsir bazli agac yapisi olustur."""
        if not self._project_data:
            return

        tafsir_order = self._project_data.get("tafsir_order", [])
        ayahs = self._project_data.get("ayahs", [])

        # Surelere gore grupla
        surahs = {}
        for a in ayahs:
            s = a["surah"]
            if s not in surahs:
                surahs[s] = []
            surahs[s].append(a["ayah"])

        for tafsir_id in tafsir_order:
            tafsir_info = self._tefsirs_config.get(tafsir_id, {})
            tafsir_name = self._tafsir_label(tafsir_info, tafsir_id)

            tafsir_item = QTreeWidgetItem([tafsir_name])
            tafsir_item.setData(0, Qt.ItemDataRole.UserRole, {
                "type": "tafsir", "tafsir_id": tafsir_id
            })
            self._tree.addTopLevelItem(tafsir_item)

            for surah_no in sorted(surahs.keys()):
                # Once bu surede goruntulenecek ayet var mi kontrol et
                visible_ayahs = [
                    ayah_no for ayah_no in surahs[surah_no]
                    if not self._is_ignored(tafsir_id, surah_no, ayah_no)
                ]
                if not visible_ayahs:
                    continue

                surah_name = self._get_surah_name(surah_no)
                surah_item = QTreeWidgetItem([surah_name])
                surah_item.setData(0, Qt.ItemDataRole.UserRole, {
                    "type": "surah",
                    "tafsir_id": tafsir_id,
                    "surah": surah_no
                })
                tafsir_item.addChild(surah_item)

                for ayah_no in sorted(visible_ayahs):
                    label = f"Ayet {ayah_no}"
                    not_found = (
                        self._not_found_checker
                        and self._not_found_checker(
                            tafsir_id, surah_no, ayah_no
                        )
                    )
                    if not_found:
                        label += tr.TREE_NOT_FOUND_MARK
                    ayah_item = QTreeWidgetItem([label])
                    ayah_item.setData(0, Qt.ItemDataRole.UserRole, {
                        "type": "ayah",
                        "tafsir_id": tafsir_id,
                        "surah": surah_no,
                        "ayah": ayah_no
                    })
                    if not_found:
                        ayah_item.setForeground(
                            0, QBrush(QColor(128, 128, 128))
                        )
                    surah_item.addChild(ayah_item)

    def _build_ayah_based_tree(self):
        """Ayet bazli agac yapisi olustur."""
        if not self._project_data:
            return

        tafsir_order = self._project_data.get("tafsir_order", [])
        ayahs = self._project_data.get("ayahs", [])

        # Surelere gore grupla
        surahs = {}
        for a in ayahs:
            s = a["surah"]
            if s not in surahs:
                surahs[s] = []
            surahs[s].append(a["ayah"])

        for surah_no in sorted(surahs.keys()):
            surah_name = self._get_surah_name(surah_no)
            surah_item = QTreeWidgetItem([surah_name])
            surah_item.setData(0, Qt.ItemDataRole.UserRole, {
                "type": "surah", "surah": surah_no
            })

            surah_has_content = False

            for ayah_no in sorted(surahs[surah_no]):
                # Bu ayet icin goruntulenecek tefsir var mi?
                visible_tafsirs = [
                    tid for tid in tafsir_order
                    if not self._is_ignored(tid, surah_no, ayah_no)
                ]
                if not visible_tafsirs:
                    continue

                ayah_item = QTreeWidgetItem([f"Ayet {ayah_no}"])
                ayah_item.setData(0, Qt.ItemDataRole.UserRole, {
                    "type": "ayah", "surah": surah_no, "ayah": ayah_no
                })
                surah_item.addChild(ayah_item)
                surah_has_content = True

                for tafsir_id in visible_tafsirs:
                    tafsir_info = self._tefsirs_config.get(tafsir_id, {})
                    not_found = (
                        self._not_found_checker
                        and self._not_found_checker(
                            tafsir_id, surah_no, ayah_no
                        )
                    )
                    label = self._tafsir_label(tafsir_info, tafsir_id)
                    if not_found:
                        label += tr.TREE_NOT_FOUND_MARK

                    tafsir_item = QTreeWidgetItem([label])
                    tafsir_item.setData(0, Qt.ItemDataRole.UserRole, {
                        "type": "leaf",
                        "tafsir_id": tafsir_id,
                        "surah": surah_no,
                        "ayah": ayah_no
                    })
                    if not_found:
                        tafsir_item.setForeground(
                            0, QBrush(QColor(128, 128, 128))
                        )
                    ayah_item.addChild(tafsir_item)

            # Sure sadece icerik varsa ekle
            if surah_has_content:
                self._tree.addTopLevelItem(surah_item)

    def _tafsir_label(self, info: dict, tafsir_id: str) -> str:
        """Ağaçta görüntülenecek tefsir etiketi: 'Ad (itikad, amel) (Kaynak)'."""
        name = info.get("name", tafsir_id)
        src_id = info.get("source_id", "")
        src_name = self._sources_config.get(src_id, {}).get("name", "")
        mezhep = mezhep_label(info)
        if mezhep:
            name = f"{name} ({mezhep})"
        if src_name:
            return f"{name} ({src_name})"
        return name

    def _is_ignored(self, tafsir_id: str, surah: int, ayah: int) -> bool:
        """Yoksayilmis mi kontrol et."""
        ignores = self._project_data.get("ignores", {}).get(tafsir_id, {})
        surah_key = str(surah)
        if surah_key not in ignores:
            return False
        value = ignores[surah_key]
        if value == "*":
            return True
        if isinstance(value, list):
            return str(ayah) in value
        return False

    def _get_unique_surah_count(self) -> int:
        """Projedeki benzersiz sure sayisini dondur."""
        if not self._project_data:
            return 0
        ayahs = self._project_data.get("ayahs", [])
        unique_surahs = set(a["surah"] for a in ayahs)
        return len(unique_surahs)

    def _on_item_double_clicked(self, item: QTreeWidgetItem, column: int):
        """Yaprak elemana cift tiklandiginda tetiklenir."""
        data = item.data(0, Qt.ItemDataRole.UserRole)
        if not data:
            return

        # Sadece yaprak elemanlar
        if item.childCount() > 0:
            return

        if self._grouping_mode == "tafsir_based":
            if data.get("type") == "ayah":
                self.item_double_clicked.emit(
                    data["surah"], data["ayah"], data["tafsir_id"]
                )
        else:
            if data.get("type") == "leaf":
                self.item_double_clicked.emit(
                    data["surah"], data["ayah"], data["tafsir_id"]
                )

    def _show_context_menu(self, position):
        """Sag tik menusunu goster."""
        item = self._tree.itemAt(position)
        if not item:
            return

        data = item.data(0, Qt.ItemDataRole.UserRole)
        if not data:
            return

        menu = QMenu(self)

        if self._grouping_mode == "tafsir_based":
            if data.get("type") == "tafsir":
                tafsir_id = data["tafsir_id"]
                tafsir_name = self._tefsirs_config.get(
                    tafsir_id, {}
                ).get("name", tafsir_id)
                action = menu.addAction(
                    tr.CONTEXT_REMOVE_TAFSIR.format(tafsir_name)
                )
                action.triggered.connect(
                    lambda: self.remove_tafsir_requested.emit(tafsir_id)
                )
            elif data.get("type") == "surah":
                tafsir_id = data["tafsir_id"]
                surah = data["surah"]
                tafsir_name = self._tefsirs_config.get(
                    tafsir_id, {}
                ).get("name", tafsir_id)
                action = menu.addAction(
                    tr.CONTEXT_IGNORE_SURAH.format(tafsir_name)
                )
                action.triggered.connect(
                    lambda: self.ignore_surah_requested.emit(
                        tafsir_id, surah
                    )
                )

                menu.addSeparator()

                remove_surah_action = menu.addAction(
                    tr.CONTEXT_REMOVE_SURAH
                )
                remove_surah_action.triggered.connect(
                    lambda checked, s=surah: (
                        self.remove_surah_requested.emit(s)
                    )
                )
                if self._get_unique_surah_count() <= 1:
                    remove_surah_action.setEnabled(False)
            elif data.get("type") == "ayah":
                tafsir_id = data["tafsir_id"]
                surah = data["surah"]
                ayah = data["ayah"]
                tafsir_name = self._tefsirs_config.get(
                    tafsir_id, {}
                ).get("name", tafsir_id)

                new_tab_action = menu.addAction(
                    tr.CONTEXT_OPEN_NEW_TAB
                )
                new_tab_action.triggered.connect(
                    lambda: self.open_in_new_tab_requested.emit(
                        surah, ayah, tafsir_id
                    )
                )

                menu.addSeparator()

                ignore_action = menu.addAction(
                    tr.CONTEXT_IGNORE_AYAH.format(tafsir_name)
                )
                ignore_action.triggered.connect(
                    lambda: self.ignore_ayah_requested.emit(
                        tafsir_id, surah, ayah
                    )
                )

                ignore_except_action = menu.addAction(
                    tr.CONTEXT_IGNORE_AYAH_EXCEPT.format(tafsir_name)
                )
                ignore_except_action.triggered.connect(
                    lambda checked, t=tafsir_id, s=surah, a=ayah: (
                        self.ignore_ayah_except_requested.emit(
                            t, s, a
                        )
                    )
                )

                remove_action = menu.addAction(
                    tr.CONTEXT_REMOVE_AYAH
                )
                remove_action.triggered.connect(
                    lambda: self.remove_ayah_requested.emit(
                        surah, ayah
                    )
                )

                menu.addSeparator()

                view_source_action = menu.addAction(
                    tr.CONTEXT_VIEW_SOURCE_PAGE
                )
                view_source_action.triggered.connect(
                    lambda checked, s=surah, a=ayah, t=tafsir_id: (
                        self.view_source_requested.emit(s, a, t)
                    )
                )

                redownload_action = menu.addAction(
                    tr.CONTEXT_REDOWNLOAD
                )
                redownload_action.triggered.connect(
                    lambda checked, s=surah, a=ayah, t=tafsir_id: (
                        self.redownload_requested.emit(s, a, t)
                    )
                )
        else:  # ayah_based
            if data.get("type") == "surah":
                surah = data["surah"]
                action = menu.addAction(
                    tr.CONTEXT_REMOVE_SURAH
                )
                action.triggered.connect(
                    lambda checked, s=surah: (
                        self.remove_surah_requested.emit(s)
                    )
                )
                if self._get_unique_surah_count() <= 1:
                    action.setEnabled(False)
            elif data.get("type") == "ayah":
                surah = data["surah"]
                ayah = data["ayah"]
                tafsir_order = self._project_data.get("tafsir_order", [])

                remove_action = menu.addAction(
                    tr.CONTEXT_REMOVE_AYAH
                )
                remove_action.triggered.connect(
                    lambda: self.remove_ayah_requested.emit(
                        surah, ayah
                    )
                )

                menu.addSeparator()

                ignore_menu = menu.addMenu(tr.CONTEXT_IGNORE_AYAH_SUBMENU)
                for tid in tafsir_order:
                    tname = self._tefsirs_config.get(
                        tid, {}
                    ).get("name", tid)
                    act = ignore_menu.addAction(tname)
                    act.triggered.connect(
                        lambda checked, t=tid: (
                            self.ignore_ayah_requested.emit(
                                t, surah, ayah
                            )
                        )
                    )
            elif data.get("type") == "leaf":
                tafsir_id = data["tafsir_id"]
                surah = data["surah"]
                ayah = data["ayah"]
                tafsir_name = self._tefsirs_config.get(
                    tafsir_id, {}
                ).get("name", tafsir_id)

                new_tab_action = menu.addAction(
                    tr.CONTEXT_OPEN_NEW_TAB
                )
                new_tab_action.triggered.connect(
                    lambda: self.open_in_new_tab_requested.emit(
                        surah, ayah, tafsir_id
                    )
                )

                menu.addSeparator()

                # Bu ayeti bu tefsir icin yoksay
                ignore_ayah_action = menu.addAction(
                    tr.CONTEXT_IGNORE_AYAH.format(tafsir_name)
                )
                ignore_ayah_action.triggered.connect(
                    lambda checked, t=tafsir_id, s=surah, a=ayah: (
                        self.ignore_ayah_requested.emit(t, s, a)
                    )
                )

                # Bu ayeti bu tefsir disindakilerde yoksay
                ignore_except_action = menu.addAction(
                    tr.CONTEXT_IGNORE_AYAH_EXCEPT.format(tafsir_name)
                )
                ignore_except_action.triggered.connect(
                    lambda checked, t=tafsir_id, s=surah, a=ayah: (
                        self.ignore_ayah_except_requested.emit(
                            t, s, a
                        )
                    )
                )

                # Bu sureyi bu tefsir icin yoksay
                ignore_surah_action = menu.addAction(
                    tr.CONTEXT_IGNORE_SURAH.format(tafsir_name)
                )
                ignore_surah_action.triggered.connect(
                    lambda checked, t=tafsir_id, s=surah: (
                        self.ignore_surah_requested.emit(t, s)
                    )
                )

                menu.addSeparator()

                # Tefsiri projeden cikar
                remove_tafsir_action = menu.addAction(
                    tr.CONTEXT_REMOVE_TAFSIR.format(tafsir_name)
                )
                remove_tafsir_action.triggered.connect(
                    lambda checked, t=tafsir_id: (
                        self.remove_tafsir_requested.emit(t)
                    )
                )

                menu.addSeparator()

                view_source_action = menu.addAction(
                    tr.CONTEXT_VIEW_SOURCE_PAGE
                )
                view_source_action.triggered.connect(
                    lambda checked, s=surah, a=ayah, t=tafsir_id: (
                        self.view_source_requested.emit(s, a, t)
                    )
                )

                redownload_action = menu.addAction(
                    tr.CONTEXT_REDOWNLOAD
                )
                redownload_action.triggered.connect(
                    lambda checked, s=surah, a=ayah, t=tafsir_id: (
                        self.redownload_requested.emit(s, a, t)
                    )
                )

        if menu.actions():
            menu.exec(self._tree.viewport().mapToGlobal(position))

    def _set_grouping(self, mode: str):
        """Gruplama modunu ayarla."""
        if self._grouping_mode == mode:
            # Ayni mod, buton durumunu geri al
            self._update_grouping_buttons()
            return

        self._grouping_mode = mode
        self._update_grouping_buttons()

        self.grouping_mode_changed.emit(self._grouping_mode)

        if self._project_data:
            self._project_data["grouping_mode"] = self._grouping_mode
            self.update_tree(self._project_data)

    def _update_grouping_buttons(self):
        """Gruplama butonlarinin durumunu guncelle."""
        self._btn_tafsir_based.setChecked(
            self._grouping_mode == "tafsir_based"
        )
        self._btn_ayah_based.setChecked(
            self._grouping_mode == "ayah_based"
        )
