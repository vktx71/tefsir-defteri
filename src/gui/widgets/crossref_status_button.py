"""Durum cubugunda cozulmemis capraz referans sayaci."""

from PyQt6.QtCore import Qt
from PyQt6.QtWidgets import QToolButton, QStyle

from src.i18n import tr


class CrossRefStatusButton(QToolButton):
    """Simge ve yaninda yalniz sayi; tiklaninca pencere acilir.

    Ekran okuyucu icin ad ve ipucu sayiyi ve tarama durumunu tasir;
    Tab ile odaklanir, Enter/Return/Bosluk ile tiklanir.
    """

    def __init__(self, parent=None):
        super().__init__(parent)
        self.setIcon(self.style().standardIcon(
            QStyle.StandardPixmap.SP_FileDialogContentsView
        ))
        self.setToolButtonStyle(Qt.ToolButtonStyle.ToolButtonTextBesideIcon)
        self.setAutoRaise(True)
        self.setFocusPolicy(Qt.FocusPolicy.StrongFocus)
        self.setCursor(Qt.CursorShape.PointingHandCursor)
        self.setAccessibleDescription(tr.CROSSREF_STATUS_DESC)
        self._count = 0
        self._state = "idle"  # idle, scanning, waiting
        self._refresh()

    @property
    def count(self) -> int:
        return self._count

    @property
    def state(self) -> str:
        return self._state

    def set_count(self, count: int):
        self._count = max(0, int(count))
        self._refresh()

    def set_state(self, state: str):
        self._state = state
        self._refresh()

    def _refresh(self):
        self.setText(str(self._count))
        if self._state == "scanning":
            tip = tr.CROSSREF_STATUS_TOOLTIP_SCANNING.format(self._count)
        elif self._state == "waiting":
            tip = tr.CROSSREF_STATUS_TOOLTIP_WAITING.format(self._count)
        else:
            tip = tr.CROSSREF_STATUS_TOOLTIP.format(self._count)
        self.setToolTip(tip)
        self.setAccessibleName(tip)

    def keyPressEvent(self, event):
        if event.key() in (Qt.Key.Key_Return, Qt.Key.Key_Enter):
            self.click()
            event.accept()
            return
        super().keyPressEvent(event)
