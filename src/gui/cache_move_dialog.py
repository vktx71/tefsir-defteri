"""Önbellek dizini değişikliği dialogu."""

from PyQt6.QtCore import Qt
from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QLabel, QRadioButton,
    QButtonGroup, QPushButton, QHBoxLayout
)

from src.i18n import tr


class CacheMoveDialog(QDialog):
    """Önbellek dizini değiştiğinde kullanıcıya seçenek sunan dialog."""

    MOVE = 1
    DELETE = 2
    KEEP = 3

    def __init__(self, parent=None):
        super().__init__(parent)
        self.setWindowTitle(tr.CACHE_MOVE_DIALOG_TITLE)
        self.setModal(True)
        self._selected_option = None
        self._setup_ui()

    def _setup_ui(self):
        """UI bileşenlerini oluştur."""
        layout = QVBoxLayout(self)

        # Mesaj
        message_label = QLabel(tr.CACHE_MOVE_DIALOG_MESSAGE)
        message_label.setWordWrap(True)
        layout.addWidget(message_label)

        layout.addSpacing(10)

        # Radio button'lar
        self.radio_group = QButtonGroup(self)

        self.radio_move = QRadioButton(tr.CACHE_MOVE_OPTION_MOVE)
        self.radio_move.setChecked(True)  # Varsayılan seçenek
        self.radio_group.addButton(self.radio_move, self.MOVE)
        layout.addWidget(self.radio_move)

        self.radio_delete = QRadioButton(tr.CACHE_MOVE_OPTION_DELETE)
        self.radio_group.addButton(self.radio_delete, self.DELETE)
        layout.addWidget(self.radio_delete)

        self.radio_keep = QRadioButton(tr.CACHE_MOVE_OPTION_KEEP)
        self.radio_group.addButton(self.radio_keep, self.KEEP)
        layout.addWidget(self.radio_keep)

        layout.addSpacing(10)

        # Butonlar
        btn_layout = QHBoxLayout()
        btn_layout.addStretch()

        cancel_btn = QPushButton(tr.BTN_CANCEL)
        cancel_btn.clicked.connect(self.reject)
        btn_layout.addWidget(cancel_btn)

        ok_btn = QPushButton(tr.BTN_OK)
        ok_btn.setDefault(True)
        ok_btn.clicked.connect(self.accept)
        btn_layout.addWidget(ok_btn)

        layout.addLayout(btn_layout)

    def get_selected_option(self) -> int:
        """Seçilen seçeneği döndür."""
        return self.radio_group.checkedId()
