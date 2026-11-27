"""Proje olusturma ve hizli dokuman olusturma sihirbazlari."""

import tempfile
from pathlib import Path
from typing import Optional

from PyQt6.QtCore import Qt, QTimer, pyqtSignal
from PyQt6.QtWidgets import (
    QWizard, QWizardPage, QVBoxLayout, QHBoxLayout,
    QLabel, QLineEdit, QTextEdit, QPushButton, QRadioButton,
    QGroupBox, QComboBox, QCheckBox, QListWidget, QListWidgetItem,
    QFileDialog, QProgressBar, QButtonGroup, QScrollArea, QWidget
)
from PyQt6.QtGui import QPixmap

from src.i18n import tr
from src.gui.a11y import buddy_label, accessible_text
from src.utils.file_utils import get_default_project_dir, get_resource_path
from src.utils.text_utils import crossref_status_text
from src.utils.cover_generator import generate_cover
from src.gui.download_dialog import DownloadWorker
from src.gui.widgets.download_log_tabs import DownloadLogTabs



def _cap_description(edit):
    """Açıklama kutusunu kayıt sınırında tut; sınır ilk kayıttan önce
    uygulanır, yeniden açılışta metin kısalmaz."""
    from src.core.project import MAX_DESCRIPTION_LENGTH
    text = edit.toPlainText()
    if len(text) <= MAX_DESCRIPTION_LENGTH:
        return
    edit.blockSignals(True)
    edit.setPlainText(text[:MAX_DESCRIPTION_LENGTH])
    cursor = edit.textCursor()
    cursor.movePosition(cursor.MoveOperation.End)
    edit.setTextCursor(cursor)
    edit.blockSignals(False)

class SettingsPage(QWizardPage):
    """Adim 1: Proje ayarlari."""

    def __init__(self, surahs_config: list, parent=None):
        super().__init__(parent)
        self.setTitle(tr.WIZARD_STEP_SETTINGS)

        # Ebeveyn: pencere kapanınca zamanlayıcı da silinir, kapanmış
        # widget üzerinde önizleme üretilmez
        self._cover_timer = QTimer(self)
        self._cover_timer.setSingleShot(True)
        self._cover_timer.setInterval(3000)
        self._cover_timer.timeout.connect(self._generate_cover_preview)
        self._temp_cover_path = None

        layout = QHBoxLayout(self)

        # Sol: Form alanlari
        form_widget = QWidget()
        form_layout = QVBoxLayout(form_widget)

        # Proje adi
        self.name_edit = QLineEdit()
        form_layout.addWidget(buddy_label(tr.WIZARD_PROJECT_NAME, self.name_edit))
        self.name_edit.textChanged.connect(self._on_text_changed)
        form_layout.addWidget(self.name_edit)

        # Proje aciklamasi
        self.desc_edit = QTextEdit()
        form_layout.addWidget(buddy_label(tr.WIZARD_PROJECT_DESC, self.desc_edit))
        self.desc_edit.setMaximumHeight(80)
        self.desc_edit.textChanged.connect(
            lambda: _cap_description(self.desc_edit)
        )
        self.desc_edit.textChanged.connect(self._on_text_changed)
        form_layout.addWidget(self.desc_edit)

        # Proje yolu
        path_layout = QHBoxLayout()
        self.path_edit = QLineEdit(str(get_default_project_dir()))
        form_layout.addWidget(buddy_label(tr.WIZARD_PROJECT_PATH, self.path_edit))
        path_layout.addWidget(self.path_edit)
        browse_btn = QPushButton(tr.BTN_BROWSE)
        browse_btn.clicked.connect(self._browse_path)
        path_layout.addWidget(browse_btn)
        form_layout.addLayout(path_layout)

        # Gruplama modu
        grouping_group = QGroupBox(tr.WIZARD_GROUPING_MODE)
        grouping_layout = QVBoxLayout()

        self._grouping_buttons = QButtonGroup(self)
        self.radio_tafsir = QRadioButton(tr.WIZARD_GROUPING_TAFSIR)
        self.radio_tafsir.setChecked(True)
        tafsir_desc = QLabel(tr.WIZARD_GROUPING_TAFSIR_DESC)
        tafsir_desc.setStyleSheet("color: gray; font-size: 11px;")

        self.radio_ayah = QRadioButton(tr.WIZARD_GROUPING_AYAH)
        ayah_desc = QLabel(tr.WIZARD_GROUPING_AYAH_DESC)
        ayah_desc.setStyleSheet("color: gray; font-size: 11px;")

        self._grouping_buttons.addButton(self.radio_tafsir)
        self._grouping_buttons.addButton(self.radio_ayah)

        grouping_layout.addWidget(self.radio_tafsir)
        grouping_layout.addWidget(tafsir_desc)
        grouping_layout.addWidget(self.radio_ayah)
        grouping_layout.addWidget(ayah_desc)
        grouping_group.setLayout(grouping_layout)
        form_layout.addWidget(grouping_group)

        # Kapak ayari
        cover_group = QGroupBox(tr.WIZARD_COVER_SETTING)
        cover_layout = QVBoxLayout()

        self._cover_buttons = QButtonGroup(self)
        self.radio_auto = QRadioButton(tr.WIZARD_COVER_AUTO)
        self.radio_auto.setChecked(True)
        self.radio_custom = QRadioButton(tr.WIZARD_COVER_CUSTOM)
        self.radio_none = QRadioButton(tr.WIZARD_COVER_NONE)
        self.radio_none.setAccessibleName(
            accessible_text(tr.WIZARD_COVER_NONE)
        )

        self._cover_buttons.addButton(self.radio_auto)
        self._cover_buttons.addButton(self.radio_custom)
        self._cover_buttons.addButton(self.radio_none)

        cover_layout.addWidget(self.radio_auto)
        cover_layout.addWidget(self.radio_custom)
        cover_layout.addWidget(self.radio_none)

        # Elle yuklenen kapagin dosyasi
        cover_file_row = QHBoxLayout()
        self.cover_file_edit = QLineEdit()
        self.cover_file_edit.setReadOnly(True)
        self.cover_file_edit.setAccessibleName(
            accessible_text(tr.WIZARD_COVER_FILE)
        )
        self.cover_file_btn = QPushButton(tr.WIZARD_COVER_BROWSE)
        self.cover_file_btn.setAccessibleName(
            accessible_text(tr.WIZARD_COVER_BROWSE)
        )
        self.cover_file_btn.clicked.connect(self._browse_cover)
        cover_file_row.addWidget(
            buddy_label(tr.WIZARD_COVER_FILE, self.cover_file_edit)
        )
        cover_file_row.addWidget(self.cover_file_edit, 1)
        cover_file_row.addWidget(self.cover_file_btn)
        cover_layout.addLayout(cover_file_row)
        self._update_cover_file_enabled()
        self.radio_custom.toggled.connect(self._update_cover_file_enabled)
        self._cover_buttons.buttonToggled.connect(self._on_cover_type_toggled)

        cover_group.setLayout(cover_layout)
        form_layout.addWidget(cover_group)

        form_layout.addStretch()
        layout.addWidget(form_widget, 2)

        # Sag: Kapak onizleme
        preview_widget = QWidget()
        preview_layout = QVBoxLayout(preview_widget)
        preview_layout.addWidget(QLabel(tr.COVER_PREVIEW))
        self.cover_label = QLabel()
        self.cover_label.setAlignment(Qt.AlignmentFlag.AlignCenter)
        self.cover_label.setScaledContents(True)
        # Kapak en/boy oranina uygun sabit boyut
        preview_w = 220
        preview_h = int(preview_w / 0.671)  # kapak oranina gore
        self.cover_label.setFixedSize(preview_w, preview_h)
        preview_layout.addWidget(self.cover_label)
        preview_layout.addStretch()
        layout.addWidget(preview_widget, 1)

        self.registerField("project_name*", self.name_edit)

        # Basta bos sablonu goster
        self._show_blank_template()

    def _browse_path(self):
        """Dizin secici ac."""
        path = QFileDialog.getExistingDirectory(
            self, tr.WIZARD_PROJECT_PATH,
            self.path_edit.text()
        )
        if path:
            self.path_edit.setText(path)

    def _update_cover_file_enabled(self, *_):
        """Kapak dosyasi secimi yalnizca 'Elle Yukle' seciliyken etkin."""
        enabled = self.radio_custom.isChecked()
        self.cover_file_edit.setEnabled(enabled)
        self.cover_file_btn.setEnabled(enabled)

    def _on_cover_type_toggled(self, button, checked):
        """Kapak turu degisince onizlemeyi guncelle."""
        if not checked:
            return
        self._cover_timer.stop()
        if self.radio_none.isChecked():
            self.cover_label.clear()
            self.cover_label.setText(tr.COVER_PREVIEW_NONE)
        elif self.radio_auto.isChecked():
            self.cover_label.setText("")
            self._generate_cover_preview()
        else:
            self.cover_label.setText("")
            self._show_blank_template()

    def _browse_cover(self):
        """Kapak resmi secici ac."""
        path, _ = QFileDialog.getOpenFileName(
            self, tr.WIZARD_COVER_FILE, str(Path.home()),
            tr.WIZARD_COVER_FILTER
        )
        if path:
            self.cover_file_edit.setText(path)

    def validatePage(self) -> bool:
        """Elle yukle secildiyse kapak dosyasi secilmis olmali."""
        if (self.radio_custom.isChecked()
                and not self.cover_file_edit.text().strip()):
            from src.gui import msgbox
            msgbox.warning(self, tr.WARNING, tr.WIZARD_COVER_FILE_MISSING)
            self.cover_file_btn.setFocus()
            return False
        return True

    def _show_blank_template(self):
        """Bos sablon kapagi goster."""
        template_path = get_resource_path("resources/cover.png")
        if template_path.exists():
            pixmap = QPixmap(str(template_path))
            self.cover_label.setPixmap(pixmap)

    def _on_text_changed(self):
        """Metin degistiginde kapak onizleme zamanlayicisini baslat."""
        if self.radio_auto.isChecked():
            self._cover_timer.start()

    def _generate_cover_preview(self):
        """Kapak onizlemesi olustur ve goster."""
        name = self.name_edit.text().strip()
        if not name:
            self._show_blank_template()
            return

        description = self.desc_edit.toPlainText().strip()

        # Gecici dosyaya olustur
        temp_dir = Path(tempfile.gettempdir()) / "tefsir-defteri-preview"
        temp_dir.mkdir(parents=True, exist_ok=True)
        preview_path = temp_dir / "preview_cover.png"

        template_path = get_resource_path("resources/cover.png")

        try:
            generate_cover(
                template_path, preview_path,
                name, description
            )

            if preview_path.exists():
                pixmap = QPixmap(str(preview_path))
                self.cover_label.setPixmap(pixmap)
                self._temp_cover_path = preview_path
        except Exception:
            pass

    def get_settings(self) -> dict:
        """Ayarlari dondur."""
        return {
            "name": self.name_edit.text(),
            "description": self.desc_edit.toPlainText(),
            "path": self.path_edit.text(),
            "grouping_mode": (
                "tafsir_based"
                if self.radio_tafsir.isChecked()
                else "ayah_based"
            ),
            "cover_type": (
                "none" if self.radio_none.isChecked()
                else "custom" if self.radio_custom.isChecked()
                else "auto"
            ),
            "custom_cover_path": (
                self.cover_file_edit.text().strip()
                if self.radio_custom.isChecked() else ""
            )
        }


class AyahSelectionPage(QWizardPage):
    """Adim 2: Ayet secimi."""

    def __init__(self, surahs_config: list, parent=None):
        super().__init__(parent)
        self.setTitle(tr.WIZARD_STEP_AYAHS)
        self._surahs = surahs_config
        self._selected_ayahs = []

        layout = QVBoxLayout(self)

        # Sure secimi
        surah_layout = QHBoxLayout()
        self.surah_combo = QComboBox()
        surah_layout.addWidget(buddy_label(tr.WIZARD_SELECT_SURAH, self.surah_combo))
        self.surah_combo.addItem("Seçin...", "placeholder")
        self.surah_combo.addItem(tr.WIZARD_ALL_SURAHS, None)
        for s in surahs_config:
            self.surah_combo.addItem(
                f"{s['no']}. {s['name']}", s
            )
        self.surah_combo.currentIndexChanged.connect(self._on_surah_changed)
        surah_layout.addWidget(self.surah_combo, 1)
        layout.addLayout(surah_layout)

        # Ayet listesi
        ayah_layout = QHBoxLayout()

        # Sol: Mevcut ayetler
        left_widget = QWidget()
        left_layout = QVBoxLayout(left_widget)
        left_layout.setContentsMargins(0, 0, 0, 0)

        # Butonlar
        btn_layout = QHBoxLayout()
        select_all_btn = QPushButton(tr.WIZARD_SELECT_ALL)
        select_all_btn.clicked.connect(self._select_all)
        deselect_all_btn = QPushButton(tr.WIZARD_DESELECT_ALL)
        deselect_all_btn.clicked.connect(self._deselect_all)
        btn_layout.addWidget(select_all_btn)
        btn_layout.addWidget(deselect_all_btn)
        left_layout.addLayout(btn_layout)

        # Aralık girişi (sadece textbox + ikonlu butonlar)
        range_layout = QHBoxLayout()
        self.range_input = QLineEdit()
        self.range_input.setPlaceholderText(tr.AYAH_RANGE_PLACEHOLDER)
        self.range_input.setAccessibleName(tr.AYAH_RANGE_PLACEHOLDER)
        range_layout.addWidget(self.range_input)

        # Uygula butonu (sadece ✓ ikonu)
        apply_btn = QPushButton("✓")
        apply_btn.setFixedSize(28, 28)
        apply_btn.setStyleSheet("font-size: 14px; font-weight: bold;")
        apply_btn.setToolTip("Girilen ayet numaralarını uygula")
        apply_btn.clicked.connect(self._apply_range)
        range_layout.addWidget(apply_btn)

        # Yardım butonu (sadece ? ikonu)
        help_btn = QPushButton("?")
        help_btn.setFixedSize(28, 28)
        help_btn.setStyleSheet("font-size: 14px; font-weight: bold;")
        help_btn.setToolTip("Kullanım örneklerini göster")
        help_btn.clicked.connect(self._show_range_help)
        range_layout.addWidget(help_btn)

        left_layout.addLayout(range_layout)

        # Ayet listesi
        self.ayah_list = QListWidget()
        self.ayah_list.itemChanged.connect(self._on_item_changed)
        left_layout.addWidget(self.ayah_list)
        ayah_layout.addWidget(left_widget)

        # Sag: Secili ayetler (sadece görüntü)
        right_widget = QWidget()
        right_layout = QVBoxLayout(right_widget)
        right_layout.setContentsMargins(0, 0, 0, 0)

        # Başlık ve Tümünü Kaldır butonu
        header_layout = QHBoxLayout()
        header_layout.addWidget(QLabel(tr.SELECTED_AYAHS))
        clear_all_btn = QPushButton(tr.AYAH_CLEAR_ALL)
        clear_all_btn.clicked.connect(self._clear_all_selected)
        header_layout.addWidget(clear_all_btn)
        right_layout.addLayout(header_layout)

        # Seçili ayetler listesi (checkbox YOK)
        self.selected_list = QListWidget()
        right_layout.addWidget(self.selected_list)

        ayah_layout.addWidget(right_widget)
        layout.addLayout(ayah_layout)

    def _on_surah_changed(self, index: int):
        """Sure degistiginde ayet listesini guncelle."""
        # itemChanged signal'ini geçici olarak engelle
        self.ayah_list.itemChanged.disconnect(self._on_item_changed)
        self.ayah_list.clear()

        data = self.surah_combo.currentData()

        # Placeholder seciliyse hicbir sey yapma
        if data == "placeholder":
            self.ayah_list.itemChanged.connect(self._on_item_changed)
            return

        if data is None:
            # Tumu secildi - tum ayetleri listele (sure adlariyla)
            for s in self._surahs:
                surah_no = s["no"]
                surah_name = s["name"]
                ayah_count = s["ayah_count"]

                for i in range(1, ayah_count + 1):
                    item = QListWidgetItem(f"{surah_name} - Ayet {i}")
                    item.setCheckState(Qt.CheckState.Unchecked)
                    item.setData(Qt.ItemDataRole.UserRole, {
                        "surah": surah_no, "ayah": i
                    })

                    # Zaten secili mi?
                    if any(
                        a["surah"] == surah_no and a["ayah"] == i
                        for a in self._selected_ayahs
                    ):
                        item.setCheckState(Qt.CheckState.Checked)

                    self.ayah_list.addItem(item)
        else:
            # Tek sure secildi
            ayah_count = data["ayah_count"]
            for i in range(1, ayah_count + 1):
                item = QListWidgetItem(f"Ayet {i}")
                item.setCheckState(Qt.CheckState.Unchecked)
                item.setData(Qt.ItemDataRole.UserRole, {
                    "surah": data["no"], "ayah": i
                })

                # Zaten secili mi?
                if any(
                    a["surah"] == data["no"] and a["ayah"] == i
                    for a in self._selected_ayahs
                ):
                    item.setCheckState(Qt.CheckState.Checked)

                self.ayah_list.addItem(item)

        # Signal'i tekrar bağla
        self.ayah_list.itemChanged.connect(self._on_item_changed)

    def _on_item_changed(self, item):
        """Checkbox değiştiğinde direkt ekle/çıkar."""
        ayah_data = item.data(Qt.ItemDataRole.UserRole)
        if not ayah_data:
            return

        if item.checkState() == Qt.CheckState.Checked:
            # Ekle (eğer yoksa)
            if not any(
                a["surah"] == ayah_data["surah"]
                and a["ayah"] == ayah_data["ayah"]
                for a in self._selected_ayahs
            ):
                self._selected_ayahs.append(ayah_data)
        else:
            # Çıkar
            self._selected_ayahs = [
                a for a in self._selected_ayahs
                if not (a["surah"] == ayah_data["surah"]
                        and a["ayah"] == ayah_data["ayah"])
            ]

        self._update_selected_list()

    def _select_all(self):
        """Tum ayetleri sec."""
        data = self.surah_combo.currentData()
        if data == "placeholder":
            return

        # Signal'i geçici engelle
        self.ayah_list.itemChanged.disconnect(self._on_item_changed)

        for i in range(self.ayah_list.count()):
            item = self.ayah_list.item(i)
            item.setCheckState(Qt.CheckState.Checked)
            ayah_data = item.data(Qt.ItemDataRole.UserRole)
            if ayah_data and not any(
                a["surah"] == ayah_data["surah"]
                and a["ayah"] == ayah_data["ayah"]
                for a in self._selected_ayahs
            ):
                self._selected_ayahs.append(ayah_data)

        # Signal'i tekrar bağla
        self.ayah_list.itemChanged.connect(self._on_item_changed)
        self._update_selected_list()

    def _deselect_all(self):
        """Tum secimleri kaldir."""
        data = self.surah_combo.currentData()
        if data == "placeholder":
            return

        # Signal'i geçici engelle
        self.ayah_list.itemChanged.disconnect(self._on_item_changed)

        for i in range(self.ayah_list.count()):
            item = self.ayah_list.item(i)
            item.setCheckState(Qt.CheckState.Unchecked)
            ayah_data = item.data(Qt.ItemDataRole.UserRole)
            if ayah_data:
                self._selected_ayahs = [
                    a for a in self._selected_ayahs
                    if not (a["surah"] == ayah_data["surah"]
                            and a["ayah"] == ayah_data["ayah"])
                ]

        # Signal'i tekrar bağla
        self.ayah_list.itemChanged.connect(self._on_item_changed)
        self._update_selected_list()

    def _clear_all_selected(self):
        """Tüm seçili ayetleri temizle."""
        # Signal'i geçici engelle
        self.ayah_list.itemChanged.disconnect(self._on_item_changed)

        # Tüm checkbox'ları kaldır
        for i in range(self.ayah_list.count()):
            item = self.ayah_list.item(i)
            item.setCheckState(Qt.CheckState.Unchecked)

        # Seçili listeyi temizle
        self._selected_ayahs.clear()

        # Signal'i tekrar bağla
        self.ayah_list.itemChanged.connect(self._on_item_changed)
        self._update_selected_list()

    def _apply_range(self):
        """Aralık girişini uygula."""
        data = self.surah_combo.currentData()
        if data == "placeholder" or data is None:
            return

        range_text = self.range_input.text().strip()
        if not range_text:
            return

        surah_no = data["no"]
        ayah_count = data["ayah_count"]

        # Aralığı parse et
        try:
            # --4-8 gibi kaldırma mı?
            remove_mode = range_text.startswith("--")
            if remove_mode:
                range_text = range_text[2:]

            ayah_numbers = self._parse_range(range_text, ayah_count)

            # Signal'i geçici engelle
            self.ayah_list.itemChanged.disconnect(self._on_item_changed)

            # İlgili checkbox'ları işaretle/kaldır
            for i in range(self.ayah_list.count()):
                item = self.ayah_list.item(i)
                ayah_data = item.data(Qt.ItemDataRole.UserRole)
                if not ayah_data or ayah_data["surah"] != surah_no:
                    continue

                if ayah_data["ayah"] in ayah_numbers:
                    if remove_mode:
                        # Kaldır
                        item.setCheckState(Qt.CheckState.Unchecked)
                        self._selected_ayahs = [
                            a for a in self._selected_ayahs
                            if not (a["surah"] == surah_no
                                    and a["ayah"] == ayah_data["ayah"])
                        ]
                    else:
                        # Ekle
                        item.setCheckState(Qt.CheckState.Checked)
                        if not any(
                            a["surah"] == surah_no
                            and a["ayah"] == ayah_data["ayah"]
                            for a in self._selected_ayahs
                        ):
                            self._selected_ayahs.append({
                                "surah": surah_no,
                                "ayah": ayah_data["ayah"]
                            })

            # Signal'i tekrar bağla
            self.ayah_list.itemChanged.connect(self._on_item_changed)
            self._update_selected_list()
            self.range_input.clear()

        except Exception:
            from src.gui import msgbox
            msgbox.warning(self, tr.WARNING, tr.AYAH_RANGE_ERROR)

    def _show_range_help(self):
        """Aralık girişi yardım dialogunu göster."""
        from src.gui import msgbox
        msgbox.information(
            self,
            tr.AYAH_RANGE_HELP_TITLE,
            tr.AYAH_RANGE_HELP_TEXT
        )

    def _parse_range(self, range_text: str, max_ayah: int) -> set:
        """Aralık metnini parse et. Örn: 1,3,4-8 → {1, 3, 4, 5, 6, 7, 8}"""
        ayah_numbers = set()

        for part in range_text.split(","):
            part = part.strip()
            if not part:
                continue

            if "-" in part:
                # Aralık: 4-8
                start, end = part.split("-", 1)
                start = int(start.strip())
                end = int(end.strip())
                for num in range(start, end + 1):
                    if 1 <= num <= max_ayah:
                        ayah_numbers.add(num)
            else:
                # Tek numara: 3
                num = int(part)
                if 1 <= num <= max_ayah:
                    ayah_numbers.add(num)

        return ayah_numbers

    def _update_selected_list(self):
        """Secili ayet listesini guncelle."""
        self.selected_list.clear()
        self._selected_ayahs.sort(
            key=lambda a: (a["surah"], a["ayah"])
        )
        for s in self._surahs:
            surah_ayahs = [
                a for a in self._selected_ayahs
                if a["surah"] == s["no"]
            ]
            if surah_ayahs:
                for a in surah_ayahs:
                    self.selected_list.addItem(
                        f"{s['name']} - Ayet {a['ayah']}"
                    )

    def get_selected_ayahs(self) -> list:
        """Secili ayetleri dondur."""
        return self._selected_ayahs

    def validatePage(self) -> bool:
        """Sayfa dogrulamasi - en az bir ayet secilmis olmali."""
        if not self._selected_ayahs:
            from src.gui import msgbox
            msgbox.warning(
                self,
                tr.WARNING,
                "Lütfen en az bir ayet seçin!"
            )
            return False
        return True


class TafsirSelectionPage(QWizardPage):
    """Adim 3: Tefsir secimi."""

    def __init__(self, tefsirs_config: dict, cache, sources_config: dict,
                 surahs_config: list, parent=None):
        super().__init__(parent)
        self.setTitle(tr.WIZARD_STEP_TAFSIRS)
        self._tefsirs = tefsirs_config
        self._cache = cache
        self._sources_config = sources_config
        self._surahs_config = surahs_config
        self._crossref_results = []

        layout = QVBoxLayout(self)

        # Butonlar
        btn_layout = QHBoxLayout()
        select_all_btn = QPushButton(tr.WIZARD_SELECT_ALL)
        select_all_btn.clicked.connect(self._select_all)
        deselect_all_btn = QPushButton(tr.WIZARD_DESELECT_ALL)
        deselect_all_btn.clicked.connect(self._deselect_all)
        btn_layout.addWidget(select_all_btn)
        btn_layout.addWidget(deselect_all_btn)
        btn_layout.addStretch()
        layout.addLayout(btn_layout)

        # Tefsir listesi — pin + checkbox destekli
        from src.gui.widgets.tafsir_pin_list import TafsirPinListWidget
        self._pin_list = TafsirPinListWidget(
            tefsirs_config, sources_config, current_selected=None
        )
        self.tafsir_list = self._pin_list.list_widget
        layout.addWidget(self._pin_list)

        # Siralama butonlari
        order_layout = QHBoxLayout()
        up_btn = QPushButton(tr.BTN_UP)
        up_btn.clicked.connect(self._move_up)
        down_btn = QPushButton(tr.BTN_DOWN)
        down_btn.clicked.connect(self._move_down)
        order_layout.addStretch()
        order_layout.addWidget(up_btn)
        order_layout.addWidget(down_btn)
        layout.addLayout(order_layout)

        layout.addSpacing(20)

        # Capraz referans bolumu
        crossref_label = QLabel(tr.CROSSREF_SECTION_TITLE)
        crossref_label.setStyleSheet("font-weight: bold; font-size: 13px;")
        layout.addWidget(crossref_label)

        # Kontrol butonu
        self._check_btn = QPushButton(tr.CROSSREF_CHECK_BUTTON)
        self._check_btn.clicked.connect(self._check_crossrefs)
        layout.addWidget(self._check_btn)

        # Durum etiketi
        self._status_label = QLabel("")
        layout.addWidget(self._status_label)

        # Sonuc tablosu
        from PyQt6.QtWidgets import QTreeWidget, QTreeWidgetItem
        self._result_tree = QTreeWidget()
        self._result_tree.setHeaderLabels([
            tr.CROSSREF_COL_LOCATION,
            tr.CROSSREF_COL_REF,
            tr.CROSSREF_COL_STATUS,
            ""  # Buton kolonu
        ])
        self._result_tree.setColumnWidth(0, 280)
        self._result_tree.setColumnWidth(1, 80)
        self._result_tree.setColumnWidth(2, 100)
        self._result_tree.setColumnWidth(3, 80)
        self._result_tree.currentItemChanged.connect(self._on_item_selected)
        self._result_tree.setVisible(False)
        layout.addWidget(self._result_tree)

        # Snippet onizleme
        self._snippet_view = QTextEdit()
        self._snippet_label = buddy_label(tr.CROSSREF_SNIPPET_LABEL, self._snippet_view)
        self._snippet_label.setVisible(False)
        layout.addWidget(self._snippet_label)

        self._snippet_view.setReadOnly(True)
        self._snippet_view.setMaximumHeight(60)
        self._snippet_view.setVisible(False)
        layout.addWidget(self._snippet_view)

    def _is_separator(self, item) -> bool:
        return item is not None and item.data(Qt.ItemDataRole.UserRole) is None

    def _select_all(self):
        self._pin_list.select_all()

    def _deselect_all(self):
        self._pin_list.deselect_all()

    def _move_up(self):
        self._pin_list.move_current(-1)

    def _move_down(self):
        self._pin_list.move_current(1)

    def get_selected_tafsirs(self) -> list:
        """Secili tefsirleri sirasiyla dondur."""
        return self._pin_list.get_selected_ordered()

    def _check_crossrefs(self):
        """Capraz referanslari kontrol et."""
        from PyQt6.QtCore import QThread
        from src.core.crossref_detector import CrossRefDetector

        # Secili ayetleri ve tefsirleri al
        wizard = self.wizard()
        ayah_page = wizard.ayah_page
        ayahs = ayah_page.get_selected_ayahs()
        tafsirs = self.get_selected_tafsirs()

        if not ayahs:
            from src.gui import msgbox
            msgbox.warning(
                self,
                tr.WARNING,
                "Lütfen önce ayet seçin!"
            )
            return

        if not tafsirs:
            from src.gui import msgbox
            msgbox.warning(
                self,
                tr.WARNING,
                "Lütfen en az bir tefsir seçin!"
            )
            return

        # UI hazirla
        self._check_btn.setEnabled(False)
        self._result_tree.clear()
        self._result_tree.setVisible(False)
        self._snippet_view.clear()
        self._snippet_view.setVisible(False)
        self._snippet_label.setVisible(False)
        self._status_label.setText(tr.CROSSREF_CHECKING.format(0, len(ayahs) * len(tafsirs)))

        # Detector olustur ve tara
        detector = CrossRefDetector(self._cache, self._tefsirs, self._sources_config)

        def progress_cb(scanned, total):
            self._status_label.setText(tr.CROSSREF_CHECKING.format(scanned, total))

        # Direkt tara (thread gerekli degil, cunku onceden indirilmis)
        results = detector.scan(
            ayahs, tafsirs,
            progress_callback=progress_cb,
            extended_scan=False  # Sadece kisa icerikler
        )

        self._crossref_results = results
        self._check_btn.setEnabled(True)

        if not results:
            self._status_label.setText(tr.CROSSREF_NO_RESULT)
            return

        # Sonuclari tabloya ekle
        from PyQt6.QtWidgets import QTreeWidgetItem
        selected_ayahs_set = {(a["surah"], a["ayah"]) for a in ayahs}

        for ref in results:
            surah_name = self._get_surah_name(ref.surah)
            location = f"{ref.tafsir_name} / {surah_name} / Ayet {ref.ayah}"
            ref_text = f"Ayet {ref.ref_ayah}"

            # Durum: Secili ayetlerde var mi? (supheli isareti korunur)
            status = crossref_status_text(
                ref, (ref.surah, ref.ref_ayah) in selected_ayahs_set
            )

            item = QTreeWidgetItem([location, ref_text, status, ""])
            item.setData(0, Qt.ItemDataRole.UserRole, ref)
            if getattr(ref, "suspicious", False):
                item.setToolTip(2, tr.CROSSREF_SUSPECT_REASONS.get(
                    ref.suspicion_reason, ref.suspicion_reason
                ))
            self._result_tree.addTopLevelItem(item)

            # Buton her zaman ekle (toggle davranışı)
            is_selected = (ref.surah, ref.ref_ayah) in selected_ayahs_set
            btn = QPushButton(
                tr.CROSSREF_REMOVE_AYAH if is_selected else tr.CROSSREF_ADD_AYAH
            )
            btn.clicked.connect(
                lambda checked, r=ref, b=btn: self._toggle_ayah_in_wizard(r, b)
            )
            self._result_tree.setItemWidget(item, 3, btn)

        self._result_tree.setVisible(True)
        self._snippet_label.setVisible(True)
        self._snippet_view.setVisible(True)
        self._status_label.setText(
            tr.CROSSREF_FOUND.format(len(results), sum(
                1 for r in results
                if (r.surah, r.ref_ayah) not in selected_ayahs_set
            ))
        )

    def _get_surah_name(self, surah_no: int) -> str:
        """Sure adini getir."""
        for s in self._surahs_config:
            if s["no"] == surah_no:
                return s["name"]
        return f"Sure {surah_no}"

    def _on_item_selected(self, current, previous):
        """Secilen sonucun snippet onizlemesini goster."""
        if not current:
            self._snippet_view.clear()
            return
        ref = current.data(0, Qt.ItemDataRole.UserRole)
        # Kitap kunyesi ile ayet atfini ayirmak icin genis baglam gosterilir
        metin = (getattr(ref, "context", "") or ref.snippet) if ref else ""
        if metin:
            self._snippet_view.setPlainText(metin)
        else:
            self._snippet_view.clear()

    def _toggle_ayah_in_wizard(self, ref, button):
        """Ayeti wizard'da ekle/kaldır (toggle)."""
        wizard = self.wizard()
        ayah_page = wizard.ayah_page

        # Ayet zaten var mı?
        existing_ayah = None
        for a in ayah_page._selected_ayahs:
            if a["surah"] == ref.surah and a["ayah"] == ref.ref_ayah:
                existing_ayah = a
                break

        if existing_ayah:
            # Kaldır
            ayah_page._selected_ayahs.remove(existing_ayah)
            button.setText(tr.CROSSREF_ADD_AYAH)
        else:
            # Ekle - referans veren tefsirde gösterilecek şekilde
            ayah_page._selected_ayahs.append({
                "surah": ref.surah,
                "ayah": ref.ref_ayah,
                "show_only_in": [ref.tafsir_id]  # Sadece bu tefsirde göster
            })
            button.setText(tr.CROSSREF_REMOVE_AYAH)

        # Ayet listesini güncelle
        ayah_page._update_selected_list()

        # Aynı referans ayetini gösteren diğer butonları da güncelle
        self._update_all_buttons_for_ayah(ref.surah, ref.ref_ayah, existing_ayah is None)

    def _update_all_buttons_for_ayah(self, surah: int, ayah: int, is_added: bool):
        """Aynı ayete referans veren tüm butonları güncelle."""
        for i in range(self._result_tree.topLevelItemCount()):
            item = self._result_tree.topLevelItem(i)
            ref = item.data(0, Qt.ItemDataRole.UserRole)
            if ref and ref.surah == surah and ref.ref_ayah == ayah:
                # Buton metnini güncelle
                btn = self._result_tree.itemWidget(item, 3)
                if btn:
                    btn.setText(
                        tr.CROSSREF_REMOVE_AYAH if is_added
                        else tr.CROSSREF_ADD_AYAH
                    )
                # Durum kolonunu güncelle (şüpheli işareti korunur)
                item.setText(2, crossref_status_text(ref, is_added))


class DownloadPage(QWizardPage):
    """Adim 4: Indirme."""

    def __init__(self, download_manager, tefsirs_config: dict,
                 parent=None):
        super().__init__(parent)
        self.setTitle(tr.WIZARD_STEP_DOWNLOAD)
        self._is_complete = False
        self._download_manager = download_manager
        self._tefsirs_config = tefsirs_config
        self._worker = None

        layout = QVBoxLayout(self)

        # Bilgi
        self.info_label = QLabel("")
        layout.addWidget(self.info_label)

        # Progress bar
        self.progress_bar = QProgressBar()
        self.progress_bar.setMinimum(0)
        layout.addWidget(self.progress_bar)

        # Durum
        self.status_label = QLabel("")
        layout.addWidget(self.status_label)

        # Kutuk sekmeleri: indirilenler / bulunamayanlar / hatalar
        self.log_tabs = DownloadLogTabs()
        layout.addWidget(self.log_tabs)

    def initializePage(self):
        """Sayfa gosterildiginde indirmeyi otomatik baslat."""
        wizard = self.wizard()
        ayahs = wizard.ayah_page.get_selected_ayahs()
        tafsirs = wizard.tafsir_page.get_selected_tafsirs()

        items = self._download_manager.prepare_download_list(
            ayahs, tafsirs, self._tefsirs_config
        )

        if not items:
            self.status_label.setText(tr.DOWNLOAD_COMPLETE)
            self._is_complete = True
            self.completeChanged.emit()
            return

        self.progress_bar.setMaximum(len(items))
        self.progress_bar.setValue(0)
        self.info_label.setText(
            f"{tr.DOWNLOAD_CACHED.format(0)} / "
            f"{tr.DOWNLOAD_DOWNLOADED.format(0)} / "
            f"{tr.DOWNLOAD_REMAINING.format(len(items))}"
        )

        self._worker = DownloadWorker(self._download_manager, items)
        self._worker.finished.connect(self._on_finished)
        self._worker.start()

        # UI guncelleme timer'i (100ms aralik)
        self._timer = QTimer(self)
        self._timer.timeout.connect(self._poll_progress)
        self._timer.start(100)

    def _poll_progress(self):
        """Worker durumunu oku ve UI'yi guncelle."""
        if not self._worker:
            return

        state = self._worker.take_state()

        if state["phase"] == "scan":
            self.status_label.setText(tr.DOWNLOAD_SCAN_PHASE)
            self.progress_bar.setMaximum(state["scan_total"])
            self.progress_bar.setValue(state["scanned"])
            self.info_label.setText(
                f"{tr.DOWNLOAD_SCANNED.format(state['scanned'], state['scan_total'])} / "
                f"{tr.DOWNLOAD_CACHED.format(state['cached'])}"
            )
        else:
            self.status_label.setText(tr.DOWNLOAD_DL_PHASE)
            islenen = (
                state["downloaded"] + state["not_found"] + state["errors"]
            )
            total_to_dl = islenen + state["remaining"]
            self.progress_bar.setMaximum(
                total_to_dl if total_to_dl > 0 else 1
            )
            self.progress_bar.setValue(islenen)
            self.info_label.setText(
                tr.DOWNLOAD_SUMMARY.format(
                    state["cached"], state["downloaded"],
                    state["not_found"], state["errors"]
                )
                + f" / {tr.DOWNLOAD_REMAINING.format(state['remaining'])}"
            )

        self.log_tabs.add_done(state["done_logs"])
        self.log_tabs.add_missing(state["missing_logs"])
        self.log_tabs.add_errors(state["error_logs"])

    def _on_finished(self, stats):
        """Indirme tamamlandi."""
        self._timer.stop()
        self._poll_progress()  # son durumu goster
        self.status_label.setText(tr.DOWNLOAD_COMPLETE)
        self._is_complete = True
        self.completeChanged.emit()

        # Bulunamayan ya da hata varsa sayfa otomatik gecmez; kullanici
        # hangi ayetlerin eksik kaldigini gorup kendisi ilerlesin
        if self.log_tabs.problem_count():
            self.log_tabs.show_first_problem()
            return

        # Son sayfa ise sihirbazi otomatik kapat, degilse sonrakine gec
        wizard = self.wizard()
        # Kullanici bu arada Iptal derse gecikmeli ilerleme calismasin
        def _ilerle():
            if getattr(wizard, "_iptal_edildi", False):
                return
            if wizard.currentId() == wizard.pageIds()[-1]:
                wizard.accept()
            else:
                wizard.next()
        QTimer.singleShot(500, _ilerle)

    def stop_worker(self):
        """Indirmeyi durdur ve is parcacigi bitene kadar bekle."""
        if hasattr(self, '_timer'):
            self._timer.stop()
        if self._worker and self._worker.isRunning():
            self._worker.cancel()
            self._worker.wait()
        self._worker = None

    def cleanupPage(self):
        """Sayfa terk edilirken worker'i durdur."""
        self.stop_worker()
        self._is_complete = False
        self.log_tabs.clear()
        self.progress_bar.setValue(0)
        self.info_label.setText("")
        self.status_label.setText("")

    def isComplete(self) -> bool:
        return self._is_complete


class ProjectWizard(QWizard):
    """Proje olusturma sihirbazi."""

    project_created = pyqtSignal(str)  # TDP dosya yolu

    def __init__(self, surahs_config: list, tefsirs_config: dict,
                 cache=None, sources_config: dict = None,
                 download_manager=None, parent=None):
        super().__init__(parent)
        self.setWindowTitle(tr.WIZARD_TITLE)
        self.setMinimumSize(800, 600)

        self._surahs = surahs_config
        self._tefsirs = tefsirs_config

        # Sayfalar
        self.settings_page = SettingsPage(surahs_config)
        self.ayah_page = AyahSelectionPage(surahs_config)
        self.tafsir_page = TafsirSelectionPage(
            tefsirs_config, cache, sources_config or {}, surahs_config
        )

        self.addPage(self.settings_page)
        self.addPage(self.ayah_page)
        self.addPage(self.tafsir_page)

        # Wizard butonlarini Turkcelesir
        self.setButtonText(QWizard.WizardButton.NextButton, tr.WIZARD_NEXT)
        self.setButtonText(QWizard.WizardButton.BackButton, tr.WIZARD_PREVIOUS)
        self.setButtonText(QWizard.WizardButton.CancelButton, tr.WIZARD_CANCEL)
        self.setButtonText(QWizard.WizardButton.FinishButton, tr.WIZARD_START_PROJECT)

    def get_project_settings(self) -> dict:
        """Sihirbaz ayarlarini dondur."""
        settings = self.settings_page.get_settings()
        settings["ayahs"] = self.ayah_page.get_selected_ayahs()
        settings["tafsirs"] = self.tafsir_page.get_selected_tafsirs()
        return settings


# ────────────────────────────────────────────────────────────
# Hızlı Döküman Oluşturma Sihirbazı
# ────────────────────────────────────────────────────────────

class ExportFormatPage(QWizardPage):
    """Döküman format ve kayıt yeri seçimi."""

    def __init__(self, parent=None):
        super().__init__(parent)
        self.setTitle(tr.QUICK_DOC_STEP_EXPORT)

        layout = QVBoxLayout(self)

        # Ad ve açıklama
        info_group = QGroupBox(tr.QUICK_DOC_INFO)
        info_layout = QVBoxLayout(info_group)
        self._name_input = QLineEdit()
        self._name_input.setPlaceholderText(tr.QUICK_DOC_NAME)
        info_layout.addWidget(buddy_label(tr.QUICK_DOC_NAME, self._name_input))
        info_layout.addWidget(self._name_input)
        self._desc_input = QLineEdit()
        self._desc_input.setPlaceholderText(tr.QUICK_DOC_DESC)
        info_layout.addWidget(buddy_label(tr.QUICK_DOC_DESC, self._desc_input))
        info_layout.addWidget(self._desc_input)
        layout.addWidget(info_group)

        # Format seçimi (çoklu)
        format_group = QGroupBox(tr.QUICK_DOC_FORMAT)
        format_layout = QHBoxLayout(format_group)
        self._epub_cb = QCheckBox("EPUB")
        self._epub_cb.setChecked(True)
        self._pdf_cb = QCheckBox("PDF")
        self._html_cb = QCheckBox("HTML")
        format_layout.addWidget(self._epub_cb)
        format_layout.addWidget(self._pdf_cb)
        format_layout.addWidget(self._html_cb)
        format_layout.addStretch()
        layout.addWidget(format_group)

        # Gruplama modu
        grouping_group = QGroupBox(tr.WIZARD_GROUPING_MODE)
        grouping_layout = QVBoxLayout(grouping_group)

        self._grouping_btn_group = QButtonGroup(self)
        self._tafsir_radio = QRadioButton(tr.WIZARD_GROUPING_TAFSIR)
        self._ayah_radio = QRadioButton(tr.WIZARD_GROUPING_AYAH)
        self._tafsir_radio.setChecked(True)
        self._grouping_btn_group.addButton(self._tafsir_radio)
        self._grouping_btn_group.addButton(self._ayah_radio)

        tafsir_desc = QLabel(tr.WIZARD_GROUPING_TAFSIR_DESC)
        tafsir_desc.setWordWrap(True)
        ayah_desc = QLabel(tr.WIZARD_GROUPING_AYAH_DESC)
        ayah_desc.setWordWrap(True)

        grouping_layout.addWidget(self._tafsir_radio)
        grouping_layout.addWidget(tafsir_desc)
        grouping_layout.addWidget(self._ayah_radio)
        grouping_layout.addWidget(ayah_desc)
        layout.addWidget(grouping_group)

        # Kayıt yeri
        save_group = QGroupBox(tr.QUICK_DOC_SAVE_PATH)
        save_layout = QHBoxLayout(save_group)
        self._save_path = QLineEdit()
        self._save_path.setReadOnly(True)
        self._save_path.setAccessibleName(accessible_text(tr.QUICK_DOC_SAVE_PATH))
        save_layout.addWidget(self._save_path)
        browse_btn = QPushButton(tr.BTN_BROWSE)
        browse_btn.clicked.connect(self._browse_save_path)
        save_layout.addWidget(browse_btn)
        layout.addWidget(save_group)

        layout.addStretch()

        # Varsayılan kayıt yeri: uygulama ayarlarındaki proje dizini
        from src.utils.file_utils import load_settings
        settings = load_settings()
        default_dir = Path(settings.get(
            "default_project_dir",
            str(get_default_project_dir())
        ))
        if not default_dir.exists():
            default_dir = Path.home()
        self._save_path.setText(str(default_dir))

    def _browse_save_path(self):
        """Kayıt dizini seç."""
        path = QFileDialog.getExistingDirectory(
            self, tr.QUICK_DOC_SAVE_PATH, self._save_path.text()
        )
        if path:
            self._save_path.setText(path)

    def get_settings(self) -> dict:
        """Döküman ayarlarını döndür."""
        formats = []
        if self._epub_cb.isChecked():
            formats.append("epub")
        if self._pdf_cb.isChecked():
            formats.append("pdf")
        if self._html_cb.isChecked():
            formats.append("html")

        return {
            "name": self._name_input.text().strip() or tr.QUICK_DOC_TITLE,
            "description": self._desc_input.text().strip(),
            "formats": formats,
            "grouping_mode": (
                "tafsir_based" if self._tafsir_radio.isChecked()
                else "ayah_based"
            ),
            "save_dir": self._save_path.text()
        }

    def validatePage(self) -> bool:
        """En az bir format ve kayıt yeri seçilmiş olmalı."""
        from src.gui import msgbox
        if not self._save_path.text():
            msgbox.warning(self, tr.WARNING, tr.QUICK_DOC_SAVE_PATH)
            return False
        if not (self._epub_cb.isChecked() or self._pdf_cb.isChecked()
                or self._html_cb.isChecked()):
            msgbox.warning(
                self, tr.WARNING, tr.QUICK_DOC_NO_FORMAT
            )
            return False
        return True


class QuickDocWizard(QWizard):
    """Proje oluşturmadan hızlı döküman oluşturma sihirbazı."""

    def __init__(self, surahs_config: list, tefsirs_config: dict,
                 cache=None, sources_config: dict = None,
                 download_manager=None, parent=None):
        super().__init__(parent)
        self.setWindowTitle(tr.QUICK_DOC_TITLE)
        self.setMinimumSize(800, 600)

        self._surahs = surahs_config
        self._tefsirs = tefsirs_config

        # Sayfalar
        self.export_page = ExportFormatPage()
        self.ayah_page = AyahSelectionPage(surahs_config)
        self.tafsir_page = TafsirSelectionPage(
            tefsirs_config, cache, sources_config or {}, surahs_config
        )
        self.download_page = DownloadPage(
            download_manager, tefsirs_config
        )

        self.addPage(self.export_page)
        self.addPage(self.ayah_page)
        self.addPage(self.tafsir_page)
        self.addPage(self.download_page)

        # Wizard butonlarini Turkcelestir
        self.setButtonText(QWizard.WizardButton.NextButton, tr.WIZARD_NEXT)
        self.setButtonText(QWizard.WizardButton.BackButton, tr.WIZARD_PREVIOUS)
        self.setButtonText(QWizard.WizardButton.CancelButton, tr.WIZARD_CANCEL)
        self.setButtonText(QWizard.WizardButton.FinishButton, tr.WIZARD_FINISH)

    def reject(self):
        """Iptal: QWizard sayfanin cleanupPage'ini cagirmaz; indirme
        surer ve sihirbaz yok edilince calisan is parcacigi sahipsiz
        kalirdi. Once indirme durdurulur."""
        self._iptal_edildi = True
        self.download_page.stop_worker()
        super().reject()

    def get_quick_doc_settings(self) -> dict:
        """Hızlı döküman ayarlarını döndür."""
        export_settings = self.export_page.get_settings()
        return {
            "ayahs": self.ayah_page.get_selected_ayahs(),
            "tafsirs": self.tafsir_page.get_selected_tafsirs(),
            "name": export_settings["name"],
            "description": export_settings["description"],
            "formats": export_settings["formats"],
            "grouping_mode": export_settings["grouping_mode"],
            "save_dir": export_settings["save_dir"],
        }
