"""Status bar indirme göstergesi widget."""

from PyQt6.QtCore import Qt, pyqtSignal
from PyQt6.QtWidgets import (
    QWidget, QHBoxLayout, QProgressBar, QLabel
)


class DownloadStatusWidget(QWidget):
    """Status bar'da gösterilen tıklanabilir indirme göstergesi."""

    clicked = pyqtSignal()

    def __init__(self, parent=None):
        super().__init__(parent)
        self._setup_ui()
        self.setVisible(False)

    def _setup_ui(self):
        """UI bileşenlerini oluştur."""
        layout = QHBoxLayout(self)
        layout.setContentsMargins(0, 0, 0, 0)
        layout.setSpacing(8)

        # Progress bar (küçük)
        self._progress_bar = QProgressBar()
        self._progress_bar.setFixedWidth(120)
        self._progress_bar.setFixedHeight(16)
        self._progress_bar.setTextVisible(False)
        layout.addWidget(self._progress_bar)

        # Durum etiketi
        self._label = QLabel("İndiriliyor...")
        layout.addWidget(self._label)

        # Tıklanabilir cursor
        self.setCursor(Qt.CursorShape.PointingHandCursor)

        # Tooltip
        self.setToolTip("İndirme durumunu görmek için tıklayın")

        # Klavyeyle ulasilabilsin: Tab ile odaklanir, Enter ya da Bosluk
        # ayrinti penceresini acar. Ekran okuyucu icin ad ve rol verilir.
        self.setFocusPolicy(Qt.FocusPolicy.StrongFocus)
        self.setAccessibleName("İndirme durumu")
        self.setAccessibleDescription(
            "Ayrıntıları açmak için Enter ya da Boşluk tuşuna basın"
        )
        self._progress_bar.setAccessibleName("İndirme ilerlemesi")

    def mousePressEvent(self, event):
        """Tıklama olayı."""
        if event.button() == Qt.MouseButton.LeftButton:
            self.clicked.emit()
        super().mousePressEvent(event)

    def keyPressEvent(self, event):
        """Enter, Return ya da Bosluk tiklama gibi davranir."""
        if event.key() in (Qt.Key.Key_Return, Qt.Key.Key_Enter,
                           Qt.Key.Key_Space):
            self.clicked.emit()
            event.accept()
            return
        super().keyPressEvent(event)

    def update_progress(self, cached: int, downloaded: int, remaining: int):
        """İlerleme güncelle."""
        total = cached + downloaded + remaining
        if total == 0:
            self._progress_bar.setValue(0)
            self._progress_bar.setMaximum(1)
            self._label.setText("İndiriliyor...")
            return

        completed = cached + downloaded
        self._progress_bar.setMaximum(total)
        self._progress_bar.setValue(completed)

        # Metin güncelle
        self._label.setText(
            f"İndiriliyor: {completed}/{total}"
        )

    def update_status(self, status: str):
        """Durum güncelle."""
        if status == "scanning":
            self._label.setText("Taranıyor...")
        elif status == "downloading":
            self._label.setText("İndiriliyor...")
        elif status == "completed":
            self._label.setText("İndirme tamamlandı")
            # 3 saniye sonra gizle
            from PyQt6.QtCore import QTimer
            QTimer.singleShot(3000, self.hide)
        elif status == "completed_with_errors":
            self._label.setText("İndirme bitti, bazı içerikler alınamadı")
        elif status == "all_cached":
            # Tüm ayetler zaten cache'de, widget'ı hemen gizle
            self.hide()
        elif status == "error":
            self._label.setText("İndirme hatası")
        elif status == "cancelled":
            self._label.setText("İndirme iptal edildi")
            self.hide()

    def show_queued_export(self):
        """Export kuyruğa alındı mesajı."""
        self._label.setText("İndirme bitince export yapılacak 📦")
