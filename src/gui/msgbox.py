"""Türkçe butonlu QMessageBox yardımcı fonksiyonları."""

from PyQt6.QtWidgets import QMessageBox, QWidget

from src.i18n import tr


def warning(parent: QWidget, title: str, text: str):
    """Türkçe 'Tamam' butonlu uyarı mesajı."""
    msg = QMessageBox(parent)
    msg.setWindowTitle(title)
    msg.setText(text)
    msg.setIcon(QMessageBox.Icon.Warning)
    msg.addButton(tr.BTN_OK, QMessageBox.ButtonRole.AcceptRole)
    msg.setAccessibleName(title)
    msg.setAccessibleDescription(text)
    msg.exec()


def information(parent: QWidget, title: str, text: str):
    """Türkçe 'Tamam' butonlu bilgi mesajı."""
    msg = QMessageBox(parent)
    msg.setWindowTitle(title)
    msg.setText(text)
    msg.setIcon(QMessageBox.Icon.Information)
    msg.addButton(tr.BTN_OK, QMessageBox.ButtonRole.AcceptRole)
    msg.setAccessibleName(title)
    msg.setAccessibleDescription(text)
    msg.exec()


def about(parent: QWidget, title: str, text: str):
    """Türkçe 'Tamam' butonlu hakkında mesajı."""
    msg = QMessageBox(parent)
    msg.setWindowTitle(title)
    msg.setText(text)
    msg.setIcon(QMessageBox.Icon.Information)
    msg.addButton(tr.BTN_OK, QMessageBox.ButtonRole.AcceptRole)
    msg.setAccessibleName(title)
    msg.setAccessibleDescription(text)
    msg.exec()


def question(parent: QWidget, title: str, text: str,
             default_no: bool = False) -> bool:
    """Türkçe Evet/Hayır butonlu soru mesajı. Evet ise True döner.

    default_no=True verilirse Enter tuşu Hayır'ı seçer; geri alınamaz
    işlemlerde kullanılır.
    """
    msg = QMessageBox(parent)
    msg.setWindowTitle(title)
    msg.setText(text)
    msg.setIcon(QMessageBox.Icon.Question)
    btn_yes = msg.addButton(tr.BTN_YES, QMessageBox.ButtonRole.YesRole)
    btn_no = msg.addButton(tr.BTN_NO, QMessageBox.ButtonRole.NoRole)
    msg.setDefaultButton(btn_no if default_no else btn_yes)
    msg.setEscapeButton(btn_no)
    msg.setAccessibleName(title)
    msg.setAccessibleDescription(text)
    msg.exec()
    return msg.clickedButton() == btn_yes
