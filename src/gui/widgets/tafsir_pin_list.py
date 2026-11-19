"""Tefsir listesi widget'i: checkbox + pin (sabitleme) butonlu satırlar."""

from collections import OrderedDict

from PyQt6.QtCore import Qt, pyqtSignal
from PyQt6.QtGui import QBrush, QColor, QFont
from PyQt6.QtWidgets import (
    QCheckBox, QComboBox, QHBoxLayout, QLabel, QListWidget,
    QListWidgetItem, QToolButton, QVBoxLayout, QWidget
)

from src.i18n import tr
from src.gui.a11y import buddy_label, accessible_text
from src.utils.file_utils import load_pinned, save_pinned
from src.utils.text_utils import lang_label, mezhep_label


def tafsir_display_label(info: dict, sources_config: dict) -> str:
    """Tefsir için liste/ağaç görüntü etiketi: 'Ad (itikad, amel) (Kaynak Adı)'."""
    src_id = info.get("source_id", "")
    src_name = sources_config.get(src_id, {}).get("name", f"Kaynak {src_id}")
    mezhep = mezhep_label(info)
    if mezhep:
        return f"{info['name']} ({mezhep}) ({src_name})"
    return f"{info['name']} ({src_name})"


class _TafsirRowWidget(QWidget):
    """Bir tefsir satırı: [checkbox] [pin butonu] [etiket]."""

    pin_toggled = pyqtSignal(str, bool)  # tafsir_id, is_pinned

    def __init__(self, tafsir_id: str, label: str, is_checked: bool,
                 is_pinned: bool, indent: bool = False, parent=None):
        super().__init__(parent)
        self.tafsir_id = tafsir_id

        layout = QHBoxLayout(self)
        layout.setContentsMargins(16 if indent else 4, 1, 4, 1)
        layout.setSpacing(4)

        self.checkbox = QCheckBox()
        self.pin_btn = QToolButton()
        self.pin_btn.setCheckable(True)
        self.pin_btn.setChecked(is_pinned)
        self.pin_btn.setStyleSheet("QToolButton { border: none; padding: 0px; }")
        self._update_pin_appearance(is_pinned)
        self.pin_btn.toggled.connect(self._on_pin_toggled)
        layout.addWidget(self.pin_btn)

        self.checkbox.setChecked(is_checked)
        layout.addWidget(self.checkbox)

        self.lbl = QLabel(label)
        layout.addWidget(self.lbl)
        layout.addStretch()

    def _update_pin_appearance(self, pinned: bool):
        self.pin_btn.setText("📌" if pinned else "📍")
        self.pin_btn.setToolTip(
            tr.TAFSIR_UNPIN_TOOLTIP if pinned else tr.TAFSIR_PIN_TOOLTIP
        )

    def _on_pin_toggled(self, checked: bool):
        self._update_pin_appearance(checked)
        self.pin_toggled.emit(self.tafsir_id, checked)


class TafsirPinListWidget(QWidget):
    """Tefsir seçim listesi: sabitleme ve seçim desteğiyle.

    Sabitlenmiş tefsirler listenin en üstünde 'Sabit Tefsirler' bölümünde
    gösterilir ve varsayılan olarak seçili gelir. Diğer tefsirler kaynağa
    göre gruplandırılır.
    """

    def __init__(self, tefsirs_config: dict, sources_config: dict,
                 current_selected: set = None, parent=None):
        """
        Parameters
        ----------
        tefsirs_config  : tefsirler.json içeriği (dict)
        sources_config  : kaynaklar.json içeriği (dict)
        current_selected: Başlangıçta seçili olacak tefsir ID'leri seti.
                          None verilirse sadece sabitliler seçili olur.
        """
        super().__init__(parent)
        self._tefsirs = tefsirs_config
        self._sources = sources_config
        self._pinned: set = load_pinned()

        # Başlangıçta seçili setini belirle
        if current_selected is not None:
            # Mevcut seçililer + sabitliler
            self._initial_checked = set(current_selected) | self._pinned
        else:
            # Sadece sabitliler seçili
            self._initial_checked = set(self._pinned)

        # Filtre disinda kalan (listede gorunmeyen) secili tefsirler
        # burada tutulur; filtre degisince kaybolmazlar
        self._hidden_checked: set = set()
        self._language_filter: str = ""

        layout = QVBoxLayout(self)
        layout.setContentsMargins(0, 0, 0, 0)

        filter_row = QHBoxLayout()
        self.lang_combo = QComboBox()
        filter_row.addWidget(buddy_label(tr.TAFSIR_LANG_FILTER, self.lang_combo))
        self.lang_combo.addItem(tr.TAFSIR_LANG_ALL, "")
        for code in self._available_languages():
            self.lang_combo.addItem(lang_label(code), code)
        self.lang_combo.currentIndexChanged.connect(self._on_language_changed)
        filter_row.addWidget(self.lang_combo)
        filter_row.addStretch()
        layout.addLayout(filter_row)

        self.list_widget = QListWidget()
        layout.addWidget(self.list_widget)

        self._populate(self._initial_checked)

    def _available_languages(self) -> list:
        """Etkin kaynaklardaki tefsirlerin dil kodlari, sabit sirayla."""
        codes = set()
        for info in self._tefsirs.values():
            if info is None or not self._source_enabled(info):
                continue
            code = (info.get("language") or "").strip()
            if code:
                codes.add(code)
        ordered = [c for c in ("tr", "ar", "en") if c in codes]
        ordered += sorted(codes - set(ordered))
        return ordered

    def _passes_filter(self, info: dict) -> bool:
        """Tefsir gecerli dil suzgecinden geciyor mu."""
        if not self._language_filter:
            return True
        return (info.get("language") or "").strip() == self._language_filter

    def _on_language_changed(self, index: int):
        """Dil suzgeci degisti: secimi koruyarak listeyi yeniden kur."""
        checked = self._get_checked_ids()
        self._language_filter = self.lang_combo.itemData(index) or ""
        self._populate(checked)

    # ------------------------------------------------------------------ #
    # Dahili yapı oluşturma
    # ------------------------------------------------------------------ #

    def _make_separator(self, label: str) -> QListWidgetItem:
        sep = QListWidgetItem(label)
        sep.setFlags(Qt.ItemFlag.NoItemFlags)
        sep.setData(Qt.ItemDataRole.UserRole, None)
        f = QFont()
        f.setBold(True)
        sep.setFont(f)
        sep.setForeground(QBrush(QColor("#888888")))
        return sep

    def _make_tafsir_item(self, tid: str, info: dict, is_checked: bool,
                          is_pinned: bool, indent: bool = True) -> QListWidgetItem:
        label = tafsir_display_label(info, self._sources)
        item = QListWidgetItem()
        item.setData(Qt.ItemDataRole.UserRole, tid)
        # Yüksekliği widget'a bırak
        item.setSizeHint(__import__("PyQt6.QtCore", fromlist=["QSize"]).QSize(0, 28))
        widget = _TafsirRowWidget(
            tid, label, is_checked, is_pinned, indent=indent
        )
        widget.pin_toggled.connect(self._on_pin_toggled)
        return item, widget

    def _source_enabled(self, info: dict) -> bool:
        """Tefsirin kaynağı etkin mi (kaynaklar.json 'enabled' alanı)."""
        src = self._sources.get(info.get("source_id", ""), {})
        return src.get("enabled", True)

    def _populate(self, checked_ids: set):
        """Listeyi oluştur.

        checked_ids: secili olacak tefsirler. Dil suzgecine takilanlar
        listeye girmez ama secimleri _hidden_checked icinde saklanir.
        """
        self.list_widget.clear()

        visible = {
            tid for tid, info in self._tefsirs.items()
            if info is not None and self._source_enabled(info)
            and self._passes_filter(info)
        }
        self._hidden_checked = {
            tid for tid in set(checked_ids)
            if tid in self._tefsirs and tid not in visible
        }

        # -- Sabit Tefsirler bölümü --
        pinned_in_config = [
            (tid, self._tefsirs[tid])
            for tid in sorted(self._pinned)
            if tid in self._tefsirs and self._tefsirs[tid] is not None
            and self._source_enabled(self._tefsirs[tid])
            and self._passes_filter(self._tefsirs[tid])
        ]
        if pinned_in_config:
            self.list_widget.addItem(self._make_separator(tr.TAFSIR_PINNED_SECTION))
            for tid, info in pinned_in_config:
                item, widget = self._make_tafsir_item(
                    tid, info, is_checked=(tid in checked_ids),
                    is_pinned=True, indent=False
                )
                self.list_widget.addItem(item)
                self.list_widget.setItemWidget(item, widget)

        # -- Kaynak grupları (sabitliler hariç) --
        groups: OrderedDict = OrderedDict()
        for tid, info in sorted(self._tefsirs.items()):
            if info is None or tid in self._pinned:
                continue
            if not self._source_enabled(info):
                continue
            if not self._passes_filter(info):
                continue
            src_id = info["source_id"]
            if src_id not in groups:
                groups[src_id] = []
            groups[src_id].append((tid, info))

        for src_id, items in groups.items():
            src_name = self._sources.get(src_id, {}).get("name", f"Kaynak {src_id}")
            self.list_widget.addItem(self._make_separator(src_name))
            for tid, info in items:
                item, widget = self._make_tafsir_item(
                    tid, info, is_checked=(tid in checked_ids),
                    is_pinned=False, indent=True
                )
                self.list_widget.addItem(item)
                self.list_widget.setItemWidget(item, widget)

    # ------------------------------------------------------------------ #
    # Sinyal işleyicisi
    # ------------------------------------------------------------------ #

    def _on_pin_toggled(self, tafsir_id: str, is_pinned: bool):
        """Pin durumu değişti: ayarları kaydet, listeyi yeniden oluştur."""
        # Mevcut seçim durumunu koru
        checked_ids = self._get_checked_ids()
        if is_pinned:
            self._pinned.add(tafsir_id)
            checked_ids.add(tafsir_id)   # Sabitlenince otomatik seçili
        else:
            self._pinned.discard(tafsir_id)
        save_pinned(self._pinned)
        self._populate(checked_ids)

    # ------------------------------------------------------------------ #
    # Genel yardımcılar
    # ------------------------------------------------------------------ #

    def _get_checked_ids(self) -> set:
        """Şu an seçili olan tefsir ID'lerini döndür (gizlenenler dahil)."""
        result = set(self._hidden_checked)
        for i in range(self.list_widget.count()):
            item = self.list_widget.item(i)
            tid = item.data(Qt.ItemDataRole.UserRole)
            if tid is None:
                continue
            w = self.list_widget.itemWidget(item)
            if w and w.checkbox.isChecked():
                result.add(tid)
        return result

    def _is_separator(self, item) -> bool:
        return item is not None and item.data(Qt.ItemDataRole.UserRole) is None

    def select_all(self):
        for i in range(self.list_widget.count()):
            item = self.list_widget.item(i)
            if self._is_separator(item):
                continue
            w = self.list_widget.itemWidget(item)
            if w:
                w.checkbox.setChecked(True)

    def deselect_all(self):
        for i in range(self.list_widget.count()):
            item = self.list_widget.item(i)
            if self._is_separator(item):
                continue
            w = self.list_widget.itemWidget(item)
            if w:
                w.checkbox.setChecked(False)

    def get_selected_ordered(self) -> list:
        """Listede göründükleri sırayla seçili tefsir ID'lerini döndür.

        Dil suzgeci yuzunden listede gorunmeyen secili tefsirler sona
        eklenir; suzgec secimi dusurmez.
        """
        result = []
        for i in range(self.list_widget.count()):
            item = self.list_widget.item(i)
            tid = item.data(Qt.ItemDataRole.UserRole)
            if tid is None:
                continue
            w = self.list_widget.itemWidget(item)
            if w and w.checkbox.isChecked():
                result.append(tid)
        result.extend(sorted(self._hidden_checked))
        return result
