"""Turkce butonlu QMessageBox yardimci fonksiyonlari."""

from PyQt6.QtWidgets import QMessageBox, QWidget

from src.i18n import tr


def warning(parent: QWidget, title: str, text: str):
    """Turkce 'Tamam' butonlu uyari mesaji."""
    msg = QMessageBox(parent)
    msg.setWindowTitle(title)
    msg.setText(text)
    msg.setIcon(QMessageBox.Icon.Warning)
    msg.addButton(tr.BTN_OK, QMessageBox.ButtonRole.AcceptRole)
    msg.exec()


def information(parent: QWidget, title: str, text: str):
    """Turkce 'Tamam' butonlu bilgi mesaji."""
    msg = QMessageBox(parent)
    msg.setWindowTitle(title)
    msg.setText(text)
    msg.setIcon(QMessageBox.Icon.Information)
    msg.addButton(tr.BTN_OK, QMessageBox.ButtonRole.AcceptRole)
    msg.exec()


def about(parent: QWidget, title: str, text: str):
    """Turkce 'Tamam' butonlu hakkinda mesaji."""
    msg = QMessageBox(parent)
    msg.setWindowTitle(title)
    msg.setText(text)
    msg.setIcon(QMessageBox.Icon.Information)
    msg.addButton(tr.BTN_OK, QMessageBox.ButtonRole.AcceptRole)
    msg.exec()


def question(parent: QWidget, title: str, text: str) -> bool:
    """Turkce Evet/Hayir butonlu soru mesaji. Evet ise True doner."""
    msg = QMessageBox(parent)
    msg.setWindowTitle(title)
    msg.setText(text)
    msg.setIcon(QMessageBox.Icon.Question)
    btn_yes = msg.addButton(tr.BTN_YES, QMessageBox.ButtonRole.YesRole)
    msg.addButton(tr.BTN_NO, QMessageBox.ButtonRole.NoRole)
    msg.exec()
    return msg.clickedButton() == btn_yes
