"""Erişilebilirlik yardımcıları."""

from PyQt6.QtWidgets import QLabel, QWidget


def accessible_text(text: str) -> str:
    """Etiket metninden erişilebilir ad üret (sondaki iki noktayı at)."""
    return text.strip().rstrip(":").strip()


def buddy_label(text: str, widget: QWidget) -> QLabel:
    """Kutuya bağlı etiket oluştur; kutuya erişilebilir ad ver.

    Ekran okuyucular (Windows UI Automation, Linux AT-SPI) kutunun adını
    bu sayede okur.
    """
    label = QLabel(text)
    label.setBuddy(widget)
    widget.setAccessibleName(accessible_text(text))
    return label
