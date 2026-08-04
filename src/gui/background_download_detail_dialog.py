"""Arka plan indirme detay dialogu."""

from PyQt6.QtCore import Qt, QTimer
from PyQt6.QtWidgets import (
    QDialog, QVBoxLayout, QHBoxLayout, QLabel,
    QProgressBar, QListWidget, QPushButton
)

from src.i18n import tr


class BackgroundDownloadDetailDialog(QDialog):
    """Arka plan indirme durumunu gösteren modeless dialog."""

    LIVE_POLL_MSECS = 100
    FINAL_POLL_MSECS = 1000

    # Isin bittigini gosterebilecek durumlar; nihai sayilmalari icin
    # yoneticinin sonuc sayaclarini yazmis olmasi da gerekir
    _NIHAI_DURUMLAR = ("completed", "completed_with_errors", "cancelled")

    def __init__(self, bg_download_manager, parent=None):
        super().__init__(parent)
        self.setWindowTitle(tr.DOWNLOAD_TITLE)
        self.setMinimumSize(500, 400)

        # Modeless yap
        self.setWindowModality(Qt.WindowModality.NonModal)

        self._bg_manager = bg_download_manager
        self._showing_final_state = False

        self._setup_ui()

        # Polling timer
        self._timer = QTimer(self)
        self._timer.timeout.connect(self._update_progress)
        self._timer.start(self.LIVE_POLL_MSECS)
        self.finished.connect(self._cleanup)

        # İlk güncelleme
        self._update_progress()

    def _setup_ui(self):
        """UI bileşenlerini oluştur."""
        layout = QVBoxLayout(self)

        # Durum etiketi
        self.status_label = QLabel("")
        layout.addWidget(self.status_label)

        # Bilgi etiketi
        self.info_label = QLabel("")
        layout.addWidget(self.info_label)

        # Progress bar
        self.progress_bar = QProgressBar()
        self.progress_bar.setMinimum(0)
        layout.addWidget(self.progress_bar)

        # Log listesi
        self.log_list = QListWidget()
        layout.addWidget(self.log_list)

        # Bağlantı: item_downloaded sinyali
        self._bg_manager.item_downloaded.connect(self._on_item_downloaded)

        # Butonlar
        btn_layout = QHBoxLayout()
        btn_layout.addStretch()

        self.close_btn = QPushButton(tr.BTN_CLOSE)
        self.close_btn.clicked.connect(self.close)
        btn_layout.addWidget(self.close_btn)

        layout.addLayout(btn_layout)

    def _update_progress(self):
        """İlerlemeyi güncelle."""
        durum = self._bg_manager.get_status()

        if self._nihai_sonuc_hazir(durum):
            if durum == "completed":
                # Eksiksiz biten isten sonra pencereyi kapatmak guvenli
                self.close()
            else:
                # Is eksik bitti: kullanici hata sayisini ve indirme
                # gunlugunu inceleyebilsin diye pencere acik kalir,
                # kapatmayi kullanici secer
                self._show_final_state(durum)
            return

        # Is henuz bitmedi (iptal bekleniyor da olabilir): sayaclar
        # canli kalir, yoklama surer
        self._show_live_state(durum)

    def _nihai_sonuc_hazir(self, durum: str) -> bool:
        """Isin bittigi ve sayaclarin nihai oldugu kesin mi?

        Iptal istegi worker'i aninda durdurmaz. Yalnizca duruma bakip
        pencereyi dondurmak, devam eden isin sayaclarini ya da onceki
        ise ait degerleri nihai sonuc gibi gosterir. Bu yuzden hem isin
        aktif olmamasi hem de yoneticinin nihai sayaclari yazmis olmasi
        aranir.
        """
        if durum not in self._NIHAI_DURUMLAR:
            return False
        if self._bg_manager.is_active():
            return False
        kontrol = getattr(self._bg_manager, "has_final_stats", None)
        if kontrol is None:
            # Bu bilgiyi vermeyen yonetici: eski davranis korunur
            return True
        return bool(kontrol())

    def _show_live_state(self, durum: str):
        """Suren isin (ya da iptal beklemesinin) sayaclarini goster."""
        if durum == "idle":
            return

        # Nihai gorunumden sonra baslayan is onceki isin cubugunu ve
        # gunlugunu tasimamali. Sifir maksimum tarama boyunca belirsiz
        # ilerleme gorunumu verir; toplam bilindiginde asagida guncellenir.
        self._prepare_new_job_view()

        # Nihai durumda yavaslatilan yoklamayi yeni is icin hizlandir.
        if self._timer.interval() != self.LIVE_POLL_MSECS:
            self._timer.setInterval(self.LIVE_POLL_MSECS)
        if not self._timer.isActive():
            self._timer.start()

        progress = self._bg_manager.get_progress()
        cached = progress.get("cached", 0)
        downloaded = progress.get("downloaded", 0)
        remaining = progress.get("remaining", 0)

        total = cached + downloaded + remaining
        completed = cached + downloaded

        if total > 0:
            self.progress_bar.setMaximum(total)
            self.progress_bar.setValue(completed)

        # Durum
        if durum == "scanning":
            self.status_label.setText(tr.DOWNLOAD_SCAN_PHASE)
        elif durum == "downloading":
            self.status_label.setText(tr.DOWNLOAD_DL_PHASE)
        elif durum == "cancelling":
            self.status_label.setText(tr.DOWNLOAD_CANCELLING)

        # Bilgi
        self.info_label.setText(
            f"{tr.DOWNLOAD_CACHED.format(cached)} / "
            f"{tr.DOWNLOAD_DOWNLOADED.format(downloaded)} / "
            f"{tr.DOWNLOAD_REMAINING.format(remaining)}"
        )

    def _show_final_state(self, durum: str):
        """Eksik biten isin nihai sayaclarini goster, pencereyi acik tut."""
        self._showing_final_state = True

        # Yeni bir indirme ayni pencere acikken baslayabilir. Durumu
        # tamamen dondurmak yerine seyrek yokla; yeni is gorulunce canli
        # araliga geri donulur.
        if self._timer.interval() != self.FINAL_POLL_MSECS:
            self._timer.setInterval(self.FINAL_POLL_MSECS)
        if not self._timer.isActive():
            self._timer.start()

        self.status_label.setText(
            tr.BG_DOWNLOAD_CANCELLED if durum == "cancelled"
            else tr.BG_DOWNLOAD_ERROR
        )

        stats = {}
        if hasattr(self._bg_manager, "get_last_stats"):
            stats = self._bg_manager.get_last_stats() or {}
        cached = stats.get("cached", 0)
        downloaded = stats.get("downloaded", 0)
        errors = stats.get("errors", 0)

        self.info_label.setText(
            f"{tr.DOWNLOAD_CACHED.format(cached)} / "
            f"{tr.DOWNLOAD_DOWNLOADED.format(downloaded)} / "
            f"{tr.DOWNLOAD_FAILED.format(errors)}"
        )

        toplam = cached + downloaded + errors
        if toplam > 0:
            self.progress_bar.setMaximum(toplam)
            self.progress_bar.setValue(cached + downloaded)

    def _prepare_new_job_view(self):
        """Nihai gorunumden yeni ise yalnizca bir kez gec."""
        if not self._showing_final_state:
            return
        self._showing_final_state = False
        self.progress_bar.setMaximum(0)
        self.progress_bar.setValue(0)
        self.log_list.clear()

    def _on_item_downloaded(self, log_msg: str):
        """İndirilen öğeyi logla."""
        # Yeni isin ilk satiri, yavas nihai yoklamadan once gelebilir.
        # Eski gunlugu satiri eklemeden once temizle ki yeni kayit kalici olsun.
        if self._bg_manager.get_status() in (
            "scanning", "downloading", "cancelling"
        ):
            self._prepare_new_job_view()
        self.log_list.addItem(f"✓ {log_msg}")
        self.log_list.scrollToBottom()

    def _cleanup(self, _result=None):
        """Biten dialogun kaynaklarini butun kapanis yollarinda birak."""
        self._timer.stop()
        try:
            self._bg_manager.item_downloaded.disconnect(
                self._on_item_downloaded
            )
        except (TypeError, RuntimeError):
            # Yonetici yok edilmis veya baglanti daha once kesilmis olabilir.
            pass
        self.deleteLater()

    def closeEvent(self, event):
        """Varsayilan QDialog kapanis ve finished akisini koru."""
        # İndirmeyi iptal etme, sadece dialog'u kapat
        # QDialog'un varsayilan closeEvent'i reject/finished sinyallerini
        # uretir; _cleanup kaynaklari, ana pencere de asili referansi temizler.
        super().closeEvent(event)
